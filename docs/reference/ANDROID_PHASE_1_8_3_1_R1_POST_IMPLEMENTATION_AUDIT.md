# Android Phase 1.8.3.1 — Post-Implementation R1 Code Review (`R1` Audit)

- **Path:** `docs/reference/ANDROID_PHASE_1_8_3_1_R1_POST_IMPLEMENTATION_AUDIT.md`
- **Mode:** **STRICT READ-ONLY** post-implementation review of existing R1 source changes in `android/`.
- **Scope:** `R1` (`Queue Integrity`: `R1-A`, `R1-B`, `R1-C`, `R1-D`) and Phase 1.8.3 reports only. No source, test, Gradle, Manifest, Room, `API_CONTRACT.md`, or prior report was modified. No R2–R8 work was started.
- **Final Verdict:** **`FAIL — material implementation defects or incorrect behavior found.`**

> **Why `FAIL` (not `PARTIALLY PASS`):** Although `R1-A`, `R1-D`, the SQLite 3-valued guard predicates in `R1-C`, and `AppDatabase.version = 5` preservation are structurally sound, **three material implementation defects** were directly confirmed in the current R1 code (plus one minor `AC-R1-05` filter gap):
> 1. **`SyncCenterViewModel.retryItem()` unconditionally reports success** even when `OfflineFirstSyncRepository.retryQueueItem()` silently rejects/skips a stale, missing, concurrently changed, or unconfirmed row (`Unit` return type).
> 2. **`SyncCenterViewModel.retryAllFailed()` discards the actual affected row count** and reports a stale cached UI count (`_uiState.value.summary.retryableFailedCount`).
> 3. **`OfflineFirstSyncRepository.updateLinkedEntitySyncStatus()` (`UPLOADED` branch)** still overwrites a valid non-empty `remote_file_ref` with `""` or whitespace-only `"   "` via `remoteRef ?: ...` (and `SyncApiClient` does not reject blank `remoteRef`), which also defeats the new `R1-C` SQL guard on subsequent updates.

---

## 1. Mandatory Reference Verification

All 6 mandatory reference documents exist and were inspected directly (sizes confirmed via `ls -la`):

| File | Size (bytes) | Status |
| --- | ---: | --- |
| `docs/reference/ANDROID_PHASE_1_8_3_R1_IMPLEMENTATION_REPORT.md` | 7,584 | Verified present |
| `docs/reference/ANDROID_PHASE_1_8_3_R1_TEST_REPORT.md` | 6,159 | Verified present |
| `docs/reference/ANDROID_PHASE_1_8_3_COMPLETION_REPORT.md` | 3,937 | Verified present |
| `docs/reference/ANDROID_PHASE_1_8_1_CRITICAL_SAFEGUARDS_REVIEW.md` | 33,472 | Verified present |
| `docs/reference/ANDROID_PHASE_1_8_1_ACCEPTANCE_CRITERIA.md` | 19,347 | Verified present |
| `docs/reference/ANDROID_PHASE_1_8_2_R1_R3_IMPLEMENTATION_SEQUENCE.md` | 16,176 | Verified present |

---

## 2. Static Source / Compile-Time Risk Review

**Evidence class:** *Verified directly from current source (NOT compiled with `kotlinc`/KSP/Gradle).*

- **Stale references removed:** `grep -rnIE 'resetAllFailedForRetry|resetItemForManualRetry' android/app/src/` returned **`NONE`**.
- **Room schema untouched:** `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/AppDatabase.kt:71` remains `version = 5`, `exportSchema = true`.
- **Room `@Query` parameter bindings:**
  - `AuditAndSyncDao.kt:74-83`: `:maxRetries`, `:limit` match method params (`limit: Int, maxRetries: Int`); no default parameters on `@Query` (safe for Room/KSP).
  - `AuditAndSyncDao.kt:85-99`: `:maxRetries` matches `observePermanentlyFailedCount(maxRetries: Int)` and `getRetryableFailedItemsOnce(maxRetries: Int)`.
  - `AuditAndSyncDao.kt:122-162`: `:queueId`, `:maxRetries`, `:updatedAt` match all 3 reset query signatures; return types are `Int`.
  - `VisitDao.kt:132-140`, `ReviewDao.kt:99-107`, `TreatmentDao.kt:94-102`: `:status`, `:updatedAt`, `:photoId` / `:attachmentId` match. Return types are `Unit` (see Defect M3 note).
- **Interface & signature alignment:**
  - `SyncRepository.kt:16`: `retryQueueItem(queueId: String, confirmPermanentOrConflict: Boolean = false)` matches `OfflineFirstSyncRepository.kt:115`.
  - `SyncCenterScreen.kt:65, 90`: imports `SyncPolicy`; `onRetryItem: (String, Boolean) -> Unit` matches `AppNavigation.kt:488-490`.
  - `SyncWorker.kt:17, 44`: imports `SyncPolicy`; calls `SyncPolicy.shouldScheduleAutoRetry(report.failedCount, report.permanentFailedCount)`.
  - `SyncModels.kt:21`: `SyncRunReport.permanentFailedCount: Int = 0` preserves compatibility with existing named constructors (`OfflineFirstSyncRepository.kt:177, 185, 377`).
  - `QueueIntegrityR1Test.kt`: pure JVM imports (`org.junit.*`, `SyncPolicy`, `SyncQueueSummary`, `SyncStatus`).
- **Scope isolation check:** No R2/R3/R4 logic added inside R1 files inspected; `SyncPolicy.classifyHttpStatus` (`SyncModels.kt:82-85`) still classifies `401`/`403` as `PermanentError` (R6), and `pullResult.isFailure` (`OfflineFirstSyncRepository.kt:328-375`) still does not influence `failedCount`/`permanentFailedCount` or block `recordSyncTimestamp` (R3).
- **Caveat:** Manual inspection cannot replace `compileDebugKotlin`, `compileReleaseKotlin`, or Room KSP schema/query verification (all `BLOCKED`).

---

## 3. Detailed Audit by Sub-Requirement

### 3.1 R1-A — Queue Selection & Starvation Prevention

**Evidence class:** *Verified directly from current source; SQL execution NOT runtime-tested.*

- **SQL predicate (`AuditAndSyncDao.kt:74-83`):**
  ```sql
  SELECT * FROM sync_queue
  WHERE sync_status = 'PENDING_UPLOAD'
     OR (sync_status = 'FAILED' AND retry_count < :maxRetries)
  ORDER BY created_at ASC
  LIMIT :limit
  ```
- **Logical grouping:** Correctly parenthesized. `AND` binds tighter than `OR`, and explicit parentheses make precedence unambiguous.
- **Parameter binding:** `OfflineFirstSyncRepository.kt:197-200` passes `limit = 50, maxRetries = SyncPolicy.MAX_AUTO_RETRIES` (`5`, defined at `SyncModels.kt:44`).
- **Inferred behavior (not SQLite-executed):**
  - `FAILED` with `retry_count = 4`: `4 < 5` → **included**.
  - `FAILED` with `retry_count = 5` (or `> 5`): `5 < 5` → **excluded**.
  - `60 FAILED (retry_count = 5) + 5 PENDING_UPLOAD`: only the 5 `PENDING_UPLOAD` rows qualify and fit well under `LIMIT 50`.
  - `CONFLICT`, `UPLOADED`, `LOCAL_ONLY`, `UPLOADING`: **excluded**.
- **Adjacent observation (Low / Pre-existing):** `observePendingCount()` (`AuditAndSyncDao.kt:66-72`) still counts `('LOCAL_ONLY', 'PENDING_UPLOAD', 'FAILED', 'CONFLICT')` without excluding permanent failures. It is called by `OfflineFirstFarmRepository.observeDatabaseStats()` (`OfflineFirstFarmRepository.kt:66`), so overall DB stats still count permanently failed items as pending.

**R1-A Source Assessment:** **Structurally sound in source (runtime SQLite test blocked).**

---

### 3.2 R1-B — Manual Retry Safeguards & Bulk Retry Isolation

**Evidence class:** *Verified directly from current source; runtime concurrency/DB behavior NOT tested.*

- **Bulk retry SQL (`AuditAndSyncDao.kt:152-162`):**
  `WHERE sync_status = 'FAILED' AND retry_count < :maxRetries` — cannot reactivate permanently failed rows (`retry_count >= 5`) or `CONFLICT` rows.
- **Single retry SQL (`AuditAndSyncDao.kt:122-150`):**
  - `resetRetryableItemForManualRetry`: `WHERE queue_id = :queueId AND sync_status = 'FAILED' AND retry_count < :maxRetries` (guarded in SQL).
  - `resetConfirmedItemForManualRetry`: `WHERE queue_id = :queueId AND sync_status IN ('FAILED', 'CONFLICT')` (cannot reactivate `UPLOADED`/`PENDING_UPLOAD`/`UPLOADING`; confirmation check enforced at repository boundary `:122-128`).
- **Transaction atomicity (`OfflineFirstSyncRepository.kt:117-147, 152-168`):** Read, check, queue update, and linked entity status update occur inside `database.withTransaction`.
- **UI confirmation dialogs (`SyncCenterScreen.kt:469-480, 560-628`):** Both `CONFLICT` (`:560-593`) and permanently failed `FAILED` (`:595-628`) display explicit `AlertDialog` warnings before passing `confirmPermanentOrConflict = true`. Dialog copy at `:608` accurately warns that retry resets `retry_count` and clears `last_error`.

#### Material Defect M1 (HIGH — R1-B): False success reported on rejected, missing, or stale single-item retry
- **Where:**
  - `SyncRepository.kt:16` (`retryQueueItem` returns `Unit`).
  - `OfflineFirstSyncRepository.kt:115-148` (silently `return@withTransaction` when row is missing `:118`, status is neither `FAILED` nor `CONFLICT` `:119-121`, `requiresConfirmation && !confirmPermanentOrConflict` `:126-128`, or `updatedRows != 1` `:138`).
  - `SyncCenterViewModel.kt:151-164` (unconditionally sets `statusMessage = "أُعيد العنصر إلى قائمة انتظار الرفع."` at `:160`).
- **Impact:** Directly violates the R1-B requirement that *"a stale or concurrently changed row does not get reported as successfully retried."* Example scenarios:
  1. Item rendered at `retryCount = 4`, concurrently transitions to `retryCount = 5` before user taps Retry → UI sends `confirmPermanentOrConflict = false` → DB correctly refuses reactivation → **UI falsely tells the operator it was re-queued**.
  2. Item concurrently becomes `UPLOADED` or `UPLOADING` or is deleted → DB correctly leaves it unchanged → **UI falsely reports success**.
  3. Another caller invokes `retryQueueItem(id, confirmPermanentOrConflict = false)` on a permanent `FAILED`/`CONFLICT` item → DB is safe, but caller receives a silent no-op indistinguishable from success (no `Boolean`/sealed result/exception).

#### Material Defect M2 (MEDIUM-HIGH — R1-B): Bulk retry discards actual updated row count and displays stale UI count
- **Where:**
  - `SyncRepository.kt:18` (`retryAllFailedItems` returns `Unit`).
  - `OfflineFirstSyncRepository.kt:155-158` (discards the `Int` return value of `resetRetryableFailedForRetry`).
  - `SyncCenterViewModel.kt:166-186` (captures cached `_uiState.value.summary.retryableFailedCount` at `:167` and reports `"أُعيدت العناصر الفاشلة القابلة للمحاولة فقط ($retryableCount)..."` at `:182`).
- **Impact:** If a concurrent sync cycle changes retryable rows between UI render and transaction execution (e.g., all became `UPLOADED` or hit `retry_count = 5`), the UI still reports the stale cached count as successfully re-queued (including when `0` rows were actually updated).

#### Additional R1-B Observations (Low / Hygiene)
- **Dead unguarded DAO helper:** `SyncQueueDao.getFailedItemsOnce()` (`AuditAndSyncDao.kt:101-102`) remains unused in `android/app/src/` (confirmed by grep).
- **Public DAO surface:** `resetConfirmedItemForManualRetry` (`AuditAndSyncDao.kt:150`) does not take a confirmation parameter in SQL; enforcement lives in `OfflineFirstSyncRepository.kt:126-128`. Internal callers using the DAO directly could bypass the repository check.
- **Discrepancy with Phase 1.8.3 report:** `ANDROID_PHASE_1_8_3_R1_IMPLEMENTATION_REPORT.md:20` notes that `retryQueueItem()` checks `updatedRows == 1`, without disclosing that `retryQueueItem()` returns `Unit`, that `SyncCenterViewModel.retryItem()` unconditionally displays success, or that `retryAllFailed()` discards `resetRetryableFailedForRetry()`'s return count and displays a cached count.

**R1-B Source Assessment:** **FAIL (Defects M1 and M2).**

---

### 3.3 R1-C — Media `updateUploadStatus()` Guards & Entity-Copy Overwrite Risk

**Evidence class:** *Verified directly from current source; SQLite execution NOT runtime-tested.*

- **SQL guards in all 3 media DAOs:**
  - `VisitDao.kt:132-140` (`visit_photos`)
  - `ReviewDao.kt:99-107` (`attachments`)
  - `TreatmentDao.kt:94-102` (`followup_photos`)
  - Predicate: `AND NOT (upload_status = 'UPLOADED' AND remote_file_ref IS NOT NULL AND TRIM(remote_file_ref) != '')`
- **Inferred SQLite 3-valued logic (not executed):**
  - `upload_status = 'UPLOADED'`, `remote_file_ref = 'srv-123'` → `NOT (1 AND 1 AND 1)` → `0` (**protected, 0 rows updated**).
  - `upload_status = 'UPLOADED'`, `remote_file_ref = NULL` → `IS NOT NULL` is `0` → `NOT 0` → `1` (row updated — intentional per R1-C).
  - `upload_status = 'UPLOADED'`, `remote_file_ref = ''` or `'   '` → `TRIM(...) != ''` is `0` → `NOT 0` → `1` (row updated — intentional per R1-C).
  - `upload_status != 'UPLOADED'` → `NOT 0` → `1` (row updated).

#### Material Defect M3 (HIGH — R1-C): Entity-copy `UPLOADED` update path overwrites valid `remote_file_ref` with blank/whitespace string
- **Where:**
  - `OfflineFirstSyncRepository.kt:519` (`VISIT_PHOTO`): `remoteFileRef = remoteRef ?: photo.remoteFileRef`
  - `OfflineFirstSyncRepository.kt:534` (`ATTACHMENT`): `remoteFileRef = remoteRef ?: attachment.remoteFileRef`
  - `OfflineFirstSyncRepository.kt:549` (`FOLLOWUP_PHOTO`): `remoteFileRef = remoteRef ?: photo.remoteFileRef`
  - Upstream source: `SyncApiClient.kt:170, 239` returns `SyncHttpOutcome.Success(remoteRef = parsed?.remoteRef)` without trimming or converting blank strings to `null`.
- **Impact:** All three `UPLOADED` branches call `updatePhoto(...)` / `updateAttachment(...)` directly instead of a guarded SQL update. Because Kotlin's `?:` only guards against `null`, a server response carrying `remoteRef = ""` or `"   "` **silently overwrites an existing valid non-empty `remote_file_ref`**. Once overwritten, the new `R1-C` SQL guard (`TRIM(remote_file_ref) != ''`) ceases to protect that row, and `VisitRules.canDeleteLocalPhoto()` (`VisitModels.kt:129-130`) treats blank `remoteFileRef` as deletable. (Previously flagged in Phase 1.8.1 and left unfixed in R1.)
- **Discrepancy with Phase 1.8.3 report:** `ANDROID_PHASE_1_8_3_R1_IMPLEMENTATION_REPORT.md` does not disclose this unguarded entity-copy overwrite path.

#### Additional R1-C Observation (Medium — Return Values)
- All three `updateUploadStatus()` DAO methods (`VisitDao.kt:140`, `ReviewDao.kt:107`, `TreatmentDao.kt:102`) return `Unit` rather than `Int`. Callers cannot detect or log when a guarded status downgrade was blocked (`0` rows affected).

**R1-C Source Assessment:** **FAIL (Defect M3; plus `Unit` return values on guarded DAOs).**

---

### 3.4 R1-D — Failure Reporting & Auto-Retry Scheduling

**Evidence class:** *Verified directly from current source; WorkManager/ViewModel execution NOT tested.*

- **`SyncRunReport` (`SyncModels.kt:18-30`):** Adds `permanentFailedCount: Int = 0` with default `0`. Default `SyncRunReport()` produces `shouldScheduleAutoRetry(0, 0) == false`.
- **Policy helper (`SyncModels.kt:106-108`):** `shouldScheduleAutoRetry(failedCount, permanentFailedCount) = (failedCount - permanentFailedCount) > 0`.
  - `(0, 0)` → `false`
  - `(2, 2)` (permanent-only) → `false`
  - `(2, 0)` (retryable-only) → `true`
  - `(3, 2)` (mixed) → `true`
- **Repository counting (`OfflineFirstSyncRepository.kt:191-195, 273-295, 377-389`):**
  - `RetryableError` increments `failed++` only.
  - `PermanentError` increments both `failed++` and `permanentFailed++`, sets `retryCount = SyncPolicy.MAX_AUTO_RETRIES` (`:301`).
  - `skippedCount` (`:202-204`) increments without touching `failed` or `permanentFailed`.
- **Call sites:**
  - `SyncWorker.kt:43-50`: uses `SyncPolicy.shouldScheduleAutoRetry(report.failedCount, report.permanentFailedCount) && runAttemptCount < 3`.
  - `SyncCenterViewModel.kt:110-115`: uses `report.wasConfigured && SyncPolicy.shouldScheduleAutoRetry(report.failedCount, report.permanentFailedCount)`.
- **Minor observations (Low / Non-blocking / Out of R1 scope):**
  - `shouldScheduleAutoRetry` does not validate/clamp negative inputs (`failedCount < 0` or `permanentFailedCount > failedCount`); safe under `runSyncOnce()` invariants where `permanentFailed++` is always paired with `failed++`.
  - **Pre-existing R3 gap:** `pullResult.isFailure` (`OfflineFirstSyncRepository.kt:328-375`) does not affect `failedCount` / `permanentFailedCount` or scheduling, and `recordSyncTimestamp` runs unconditionally.
  - **Pre-existing R6 gap:** `401`/`403` remain classified as `PermanentError` (`SyncModels.kt:82-85`).

**R1-D Source Assessment:** **Structurally sound in source (WorkManager/ViewModel tests blocked).**

---

### 3.5 Additional Minor Gap — `AC-R1-05` Filter Mode

- `SyncQueueFilterMode` (`SyncModels.kt:119-125`) and `SyncQueueFilters.filter()` (`:127-144`) contain only `ALL`, `PENDING`, `FAILED`, `CONFLICT`, `UPLOADED`.
- While the summary tile (`SyncCenterScreen.kt:289-294`), warning note (`:390-396`), card badge/text (`:700-709`), and `summaryMessage` (`OfflineFirstSyncRepository.kt:367`) distinguish permanently failed items from retryable ones, **there is no separate filter chip for permanently failed vs. retryable failed items** (referenced in `AC-R1-05` in `ANDROID_PHASE_1_8_1_ACCEPTANCE_CRITERIA.md:24`).

---

## 4. Defect Summary Table

| ID | Area | Severity | Location | Summary |
| --- | --- | --- | --- | --- |
| **M1** | R1-B | **HIGH** | `SyncRepository.kt:16`, `OfflineFirstSyncRepository.kt:115-148`, `SyncCenterViewModel.kt:151-164` | Single-item retry returns `Unit`; missing/stale/concurrently-changed/unconfirmed rows silently return early yet ViewModel unconditionally reports success. |
| **M2** | R1-B | **MEDIUM-HIGH** | `SyncRepository.kt:18`, `OfflineFirstSyncRepository.kt:155-158`, `SyncCenterViewModel.kt:166-186` | Bulk retry discards actual `Int` affected row count and reports stale cached `summary.retryableFailedCount`. |
| **M3** | R1-C | **HIGH** | `OfflineFirstSyncRepository.kt:519, 534, 549`, `SyncApiClient.kt:170, 239` | `UPLOADED` entity-copy update uses `remoteRef ?: existing` without rejecting blank/whitespace strings, risking overwrite of a valid `remote_file_ref` and bypassing the R1-C SQL guard. |
| **L1** | R1-C | LOW-MED | `VisitDao.kt:140`, `ReviewDao.kt:107`, `TreatmentDao.kt:102` | `updateUploadStatus()` returns `Unit` instead of `Int`; callers cannot observe blocked downgrades. |
| **L2** | R1-B/AC-R1-05 | LOW | `SyncModels.kt:119-144`, `SyncCenterScreen.kt:414-427` | No dedicated filter chip separating permanently failed vs. retryable failed queue items. |
| **L3** | R1-A adj. | LOW | `AuditAndSyncDao.kt:66-72`, `OfflineFirstFarmRepository.kt:66` | `observePendingCount()` still includes permanently failed items (pre-existing). |
| **L4** | R1-B hygiene | LOW | `AuditAndSyncDao.kt:101-102` | Unused unguarded `getFailedItemsOnce()` remains in `SyncQueueDao`. |
| **L5** | R1-B hygiene | LOW | `AuditAndSyncDao.kt:150` | `resetConfirmedItemForManualRetry` relies solely on repository boundary confirmation check. |
| **L6** | R1-D hygiene | LOW | `SyncModels.kt:106-108` | `shouldScheduleAutoRetry` lacks negative/invariant clamping (safe under current `runSyncOnce()`). |

---

## 5. Evidence Classification Statement

- **Verified directly from current source:** All code snippets, line numbers, signatures, imports, Room `@Query` bindings, stale-ref grep (`NONE`), `AppDatabase.version = 5`, `SyncQueueFilterMode`, and Defects M1–M3 / L1–L6.
- **Inferred from source (not runtime-tested):** SQLite operator precedence and 3-valued logic for `getActionableItemsOnce` and `updateUploadStatus` guards; runtime race interleavings for M1/M2; `remoteRef` blank overwrite path for M3; `SyncPolicy.shouldScheduleAutoRetry` outcomes.
- **Actually executed tests:** **NONE** (`0` of `53` `@Test` methods executed).
- **Blocked verification:** Detailed in `docs/reference/ANDROID_PHASE_1_8_3_1_R1_VERIFICATION_GAPS.md`.
