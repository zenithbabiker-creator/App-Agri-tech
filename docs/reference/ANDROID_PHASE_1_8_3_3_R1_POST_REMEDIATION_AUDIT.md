# Android Phase 1.8.3.3 — Independent Post-Remediation R1 Audit

- **Path:** `docs/reference/ANDROID_PHASE_1_8_3_3_R1_POST_REMEDIATION_AUDIT.md`
- **Mode:** **STRICT READ-ONLY** independent audit of the actual current Android source after Phase 1.8.3.2.
- **Room Version:** **`5`** (`android/app/src/main/java/sd/potato/ews/fieldapp/data/local/AppDatabase.kt:71`).
- **Final Verdict:** **`PARTIALLY PASS — Major defects appear fixed, but specific source-level issues or verification gaps remain.`**

---

## 1. Reference Document Check

All 5 required reference reports exist and were verified via `ls -la`:

| Document | Size (bytes) | Status |
| --- | ---: | --- |
| `docs/reference/ANDROID_PHASE_1_8_3_1_R1_POST_IMPLEMENTATION_AUDIT.md` | 19,018 | Verified present |
| `docs/reference/ANDROID_PHASE_1_8_3_1_R1_VERIFICATION_GAPS.md` | 8,790 | Verified present |
| `docs/reference/ANDROID_PHASE_1_8_3_2_R1_DEFECT_REMEDIATION_REPORT.md` | 10,154 | Verified present |
| `docs/reference/ANDROID_PHASE_1_8_3_2_R1_TEST_REPORT.md` | 6,684 | Verified present |
| `docs/reference/ANDROID_PHASE_1_8_3_2_COMPLETION_REPORT.md` | 4,254 | Verified present |

---

## 2. Independent Audit Findings by Item

### 2.1 M1 — Single-Item Retry (`FIXED IN SOURCE` with minor nuances)

**Inspected directly from source:**
- `RetryQueueItemResult` (`domain/model/SyncModels.kt:42-48`)
- `SyncRepository.retryQueueItem()` (`domain/repository/SyncRepository.kt:17-20`)
- `OfflineFirstSyncRepository.retryQueueItem()` (`data/sync/OfflineFirstSyncRepository.kt:116-155`)
- `SyncCenterViewModel.retryItem()` (`ui/viewmodel/SyncCenterViewModel.kt:152-216`)

**Verification:**
1. **All repository outcomes represented & handled:** `Requeued(linkedEntityUpdated)`, `NotFound`, `NotEligible`, `ConfirmationRequired`, and `ConcurrentModification` are all handled exhaustively in `SyncCenterViewModel.retryItem()` (`:160-206`). *(Verified directly from source.)*
2. **Success only after actual queue row update:** `OfflineFirstSyncRepository.retryQueueItem()` checks `if (updatedRows != 1) return@withTransaction RetryQueueItemResult.ConcurrentModification` (`:143-145`) before returning `Requeued` (`:153`). ViewModel sets success `statusMessage` solely inside `is RetryQueueItemResult.Requeued` (`:161-173`). *(Verified directly from source.)*
3. **Missing / ineligible rows cannot produce false success:** Missing → `NotFound` (`:122-123`); status not `FAILED`/`CONFLICT` → `NotEligible` (`:124-126`). Both set `statusMessage = null` and an Arabic `errorMessage`. *(Verified directly from source.)*
4. **Confirmation requirement at repository boundary:** `if (requiresConfirmation && !confirmPermanentOrConflict) return@withTransaction RetryQueueItemResult.ConfirmationRequired` (`:131-133`). *(Verified directly from source; direct DAO callers remain outside repository boundary — pre-existing L5.)*
5. **Concurrent changes:** Handled via `database.withTransaction` (`:121`) + SQL `WHERE` guards + `updatedRows != 1` check returning `ConcurrentModification`. *(Logically inferred; SQLite concurrency NOT runtime-tested.)*
6. **Subtle nuance on `linkedEntityUpdated`:** For `VISIT_PHOTO`, `ATTACHMENT`, and `FOLLOWUP_PHOTO`, `updateLinkedEntitySyncStatus()` returns SQLite's actual affected row count from `updateUploadStatus()` (`0` or `1`). For non-media entities (`OfflineFirstSyncRepository.kt:529-556, 611-629`), existing `Unit`-returning DAOs are called and `1` is hardcoded, so a missing non-media entity would report `linkedEntityUpdated = true`. *(Minor; consistent with L1's restriction against unrelated DAO refactoring.)*
7. **Signature compatibility:** Verified via `grep` across `android/app/src/`; no stale `Unit`-expecting callers remain. *(Static check only; NOT compiled.)*

---

### 2.2 M2 — Bulk Retry (`FIXED IN SOURCE` with minor L1 nuance)

**Inspected directly from source:**
- `SyncRepository.retryAllFailedItems(): Int` (`domain/repository/SyncRepository.kt:22`)
- `OfflineFirstSyncRepository.retryAllFailedItems(): Int` (`data/sync/OfflineFirstSyncRepository.kt:157-179`)
- `SyncCenterViewModel.retryAllFailed()` (`ui/viewmodel/SyncCenterViewModel.kt:218-242`)

**Verification:**
1. **Actual affected-row count returned:** Returns `0` when `retryableItems.isEmpty()` (`:161`), otherwise returns `updatedCount` directly from `syncQueueDao.resetRetryableFailedForRetry(maxRetries = SyncPolicy.MAX_AUTO_RETRIES, updatedAt = now)` (`:162-165, 177`). *(Verified directly from source.)*
2. **ViewModel displays actual returned count:** No longer pre-gates on or interpolates cached `_uiState.value.summary.retryableFailedCount`; uses `updatedCount` directly (`:222-231`). *(Verified directly from source.)*
3. **Zero-update message:** When `updatedCount == 0`, displays `"لم يُعد أي عنصر — لا توجد عناصر فاشلة قابلة لإعادة المحاولة الجماعية حالياً، والعناصر المتوقفة نهائياً تُراجع يدوياً."` (`:229`). *(Verified directly from source.)*
4. **Permanent `FAILED` and `CONFLICT` untouched:** SQL `WHERE sync_status = 'FAILED' AND retry_count < :maxRetries` (`AuditAndSyncDao.kt:152-162`). *(Verified directly from source; NOT SQLite-executed.)*
5. **Concurrent state changes:** Transaction wraps both read and update (`:159-178`), returning the actual updated row count rather than any cached UI count. *(Logically inferred; NOT runtime-tested.)*
6. **Caller signatures:** No caller assumes `Unit`. *(Static grep check; NOT compiled.)*
7. **Minor L1 nuance:** Inside `retryableItems.forEach` (`:167-175`), the `Int` returned by `updateLinkedEntitySyncStatus(...)` is discarded — so if a retryable media queue item's linked media record was already `UPLOADED` with a valid `remote_file_ref`, the guard still protects it, but the bulk retry message does not mention the skipped linked-media update. *(Verified directly from source.)*

---

### 2.3 M3 — Remote Media Reference Integrity (`FIXED IN SOURCE`)

**Inspected directly from source:**
- `SyncPolicy.normalizeRemoteRef()` (`domain/model/SyncModels.kt:124-126`)
- `SyncPolicy.resolveRemoteFileRef()` (`domain/model/SyncModels.kt:131-135`)
- `HttpSyncApiClient.pushEntity()` (`data/remote/SyncApiClient.kt:169-174`)
- `HttpSyncApiClient.uploadMediaFile()` (`data/remote/SyncApiClient.kt:240-245`)
- `OfflineFirstSyncRepository.updateLinkedEntitySyncStatus()` (`data/sync/OfflineFirstSyncRepository.kt:557-610`)
- All `remoteFileRef =` / `remoteRef =` assignments across `android/app/src/main/` via `grep`.

**Logical verification across all 8 input cases (inferred from source; NOT executed):**

| Existing `remote_file_ref` | Incoming `remoteRef` | `normalizeRemoteRef(incoming)` | `resolveRemoteFileRef(existing, incoming)` |
| --- | --- | --- | --- |
| `null` | `null` | `null` | `null` |
| `null` | `""` | `null` | `null` |
| `null` | `"   "` | `null` | `null` |
| `null` | `"srv-1"` | `"srv-1"` | `"srv-1"` |
| `null` | `"  srv-1  "` | `"srv-1"` | `"srv-1"` |
| `"old-1"` | `null` / `""` / `"   "` | `null` | `"old-1"` (preserved) |
| `"   "` | `null` / `""` / `"   "` | `null` | `null` |
| `"old-1"` | `"  new-2  "` | `"new-2"` | `"new-2"` (trimmed valid replacement) |

**Per-media-type verification (`OfflineFirstSyncRepository.kt`):**
- **`VISIT_PHOTO` (`:557-574`):** Calls `SyncPolicy.resolveRemoteFileRef(existingRef = photo.remoteFileRef, incomingRef = remoteRef)` on `UPLOADED`; calls guarded `visitPhotoDao.updateUploadStatus()` otherwise.
- **`ATTACHMENT` (`:575-592`):** Calls `SyncPolicy.resolveRemoteFileRef(existingRef = attachment.remoteFileRef, incomingRef = remoteRef)` on `UPLOADED`; calls guarded `attachmentDao.updateUploadStatus()` otherwise.
- **`FOLLOWUP_PHOTO` (`:593-610`):** Calls `SyncPolicy.resolveRemoteFileRef(existingRef = photo.remoteFileRef, incomingRef = remoteRef)` on `UPLOADED`; calls guarded `followUpPhotoDao.updateUploadStatus()` otherwise.

**All remaining assignments inspected (`grep` across `android/app/src/main/`):**
- Entity mappers (`TreatmentEntityMapper.kt:238, 259, 278`, `ReviewEntityMapper.kt:120, 142, 177`, `VisitEntityMapper.kt:209, 234, 257`): pass-through only.
- Initial entity creation (`OfflineFirstTreatmentRepository.kt:313`, `OfflineFirstVisitRepository.kt:313`, `OfflineFirstReviewRepository.kt:221`): `remoteFileRef = null`.
- `OfflineFirstSyncRepository.kt:150, 172, 264, 302, 326`: `remoteRef = null` on non-`UPLOADED` paths (routed to guarded `updateUploadStatus()`).
- `OfflineFirstSyncRepository.kt:244`: `remoteRef = outcome.remoteRef` on `SyncHttpOutcome.Success` (defended by `resolveRemoteFileRef()` even if a non-`HttpSyncApiClient` implementation returns blank/whitespace).
- `HttpSyncApiClient.kt:171, 242`: both pass `parsed?.remoteRef` through `SyncPolicy.normalizeRemoteRef()`.
- `OfflineFirstVisitRepository.kt:330, 403`: only modify `isActive = false`, `updatedAt`, `updatedBy`; `VisitRules.canDeleteLocalPhoto()` remains intact.
- **Note (pre-existing R3 contract issue, out of scope):** `SyncPushResponseDto.accepted` defaults to `true`, and HTTP 2xx is classified as `Success` regardless of `accepted = false`.

---

### 2.4 L1 — Guarded DAO Update Counts (`SUBSTANTIALLY FIXED` with minor nuances)

- **Signatures verified directly from source:**
  - `VisitDao.kt:140`: `updateUploadStatus(...): Int`
  - `ReviewDao.kt:107`: `updateUploadStatus(...): Int`
  - `TreatmentDao.kt:102`: `updateUploadStatus(...): Int`
- **SQL guard intact on all 3:** `AND NOT (upload_status = 'UPLOADED' AND remote_file_ref IS NOT NULL AND TRIM(remote_file_ref) != '')`.
- **Caller handling nuances:**
  - `OfflineFirstSyncRepository.retryQueueItem()` (`:146-153`): **Handled** (`linkedEntityUpdated = linkedUpdated > 0`).
  - `OfflineFirstSyncRepository.runSyncOnce()` (`Conflict :260-269`, `RetryableError :298-307`, `PermanentError :322-331`): **Handled** via `guardedMediaSkips++` and appended to `summaryMessage` (`:392-394`). *Minor wording inaccuracy:* `linkedUpdated == 0` is also true if the media row is deleted/missing, not only when the R1-C guard blocked a downgrade, though the message states `"حُمي $guardedMediaSkips سجل وسائط مرفوع من تغيير الحالة"`.
  - `OfflineFirstSyncRepository.retryAllFailedItems()` (`:168-174`): **Ignored** (`Int` return discarded in `forEach`).
  - `OfflineFirstSyncRepository.runSyncOnce()` `Success` branch (`:240-246`): **Ignored** (`0` for a missing media row is not surfaced; `succeeded++` still increments).

---

### 2.5 L2 — Queue Filters (`FIXED IN SOURCE`)

- `SyncQueueFilterMode` (`SyncModels.kt:146-154`): `ALL`, `PENDING`, `FAILED`, `RETRYABLE_FAILED("قابلة للإعادة")`, `PERMANENTLY_FAILED("متوقفة نهائياً")`, `CONFLICT`, `UPLOADED`.
- `SyncQueueFilters.filter()` (`SyncModels.kt:156-179`):
  - `RETRYABLE_FAILED`: `syncStatus == FAILED && retryCount < 5`.
  - `PERMANENTLY_FAILED`: `syncStatus == FAILED && retryCount >= 5`.
  - Disjoint (`< 5` vs `>= 5`); union equals `FAILED` (`syncStatus == FAILED`).
  - Existing modes (`ALL`, `PENDING`, `FAILED`, `CONFLICT`, `UPLOADED`) preserved identically.
- UI (`SyncCenterScreen.kt:408, 414-427, 445-460`):
  - `LazyRow` renders all `SyncQueueFilterMode.entries` with live counts (`SyncQueueFilters.filter(uiState.queueItems, mode).size`).
  - Header count shows `(${filteredQueueItems.size} / ${uiState.queueItems.size})`.
  - Empty filtered state card displays `"لا توجد عناصر ضمن التصنيف المحدد حالياً."`.

---

## 3. Additional Safety Review — `CancellationException` in `runCatching`

**CONFIRMED SOURCE-LEVEL ISSUE (reported separately; not modified):**
- `SyncCenterViewModel.retryItem()` (`:154`), `SyncCenterViewModel.retryAllFailed()` (`:220`), and pre-existing `runSyncNow()` (`:106`) all wrap `suspend` repository calls in Kotlin's `runCatching { ... }`.
- `kotlin.runCatching` catches `Throwable`, including `kotlinx.coroutines.CancellationException`.
- If `viewModelScope` is cancelled while a retry coroutine is suspended, `CancellationException` is swallowed instead of propagating, and `.onFailure` updates `_uiState` with an error banner for a cancelled call.
- *(Pre-existing note: `SyncApiClient.kt:147, 210, 260` also wrap `suspend` functions in `runCatching`, though blocking `HttpURLConnection` calls do not throw `CancellationException` directly.)*
- Recommended in a future authorized cleanup: rethrow `CancellationException` explicitly (e.g., `if (err is CancellationException) throw err`) inside `onFailure` or use `try/catch`.

---

## 4. Test Source Audit Summary (`QueueIntegrityR1Test.kt`)

**All 8 `@Test` methods inspected directly (`0` executed):**

| # | Test Method | Pure JVM? | Genuine Coverage Assessment | What Remains Untested |
| --- | --- | --- | --- | --- |
| 1–4 | *(Phase 1.8.3 existing tests)* | Yes | Covers `SyncPolicy` `retry_count = 4/5` boundaries, confirmation rules, `shouldScheduleAutoRetry`, and `SyncQueueSummary` arithmetic. | Actual SQLite/Room execution and `SyncWorker` behavior. |
| 5 | `retryQueueItemResult_distinguishesSuccessAndAllRejectionReasons` (`:81-98`) | Yes | **Weak for M1:** Only instantiates `RetryQueueItemResult` values and checks distinctness / `is Requeued`. | Does **not** test `OfflineFirstSyncRepository.retryQueueItem()` or `SyncCenterViewModel.retryItem()`. |
| 6 | `normalizeRemoteRef_rejectsNullBlankAndWhitespaceAndTrimsValid` (`:101-108`) | Yes | **Strong for pure helper:** Exercises `null`, `""`, `"   "`, `"\t\n  "`, valid, and padded valid. | `HttpSyncApiClient` JSON response decoding (`MockWebServer` missing). |
| 7 | `resolveRemoteFileRef_preservesExistingValidRefAgainstInvalidIncomingAcrossMediaTypes` (`:111-148`) | Yes | **Good for pure helper, weak for wiring:** Tests `resolveRemoteFileRef` and `VisitRules.canDeleteLocalPhoto()`, **but** its `mediaTypes` loop never calls `OfflineFirstSyncRepository.updateLinkedEntitySyncStatus()` — it repeats the same helper call 3 times. | Actual Room `updatePhoto` / `updateAttachment` paths for `VISIT_PHOTO`, `ATTACHMENT`, and `FOLLOWUP_PHOTO`. |
| 8 | `syncQueueFilters_separatesRetryableAndPermanentlyFailedWithoutBreakingLegacyModes` (`:151-198`) | Yes | **Strong for L2:** Verifies disjoint `RETRYABLE_FAILED` (`0, 4`) vs `PERMANENTLY_FAILED` (`5, 7`), `FAILED` union, and all 5 legacy modes. | Compose `SyncCenterScreen` chip rendering and empty-state display. |
| — | *(Missing)* **M2 tests** | — | **NONE added in `QueueIntegrityR1Test.kt`.** | `retryAllFailedItems()` returning actual count or `0`, and `SyncCenterViewModel.retryAllFailed()` messaging. |

---

## 5. Evidence Classification

- **Verified directly from source:** All file paths, line numbers, signatures, `grep` checks, `AppDatabase.version = 5`, `SyncQueueFilterMode` / `SyncQueueFilters`, `runCatching` `CancellationException` issue, and `QueueIntegrityR1Test.kt` contents.
- **Logically inferred (not runtime-tested):** SQLite transaction/concurrency behavior, SQL 3-valued guard logic, and the 8 `resolveRemoteFileRef` logical test cases.
- **Actually executed:** Static `grep`, `ls`, and file/test counting only (**`0`** compilations, **`0`** lint runs, **`0`** of **`57`** `@Test` methods executed).
- **Blocked:** Detailed in `docs/reference/ANDROID_PHASE_1_8_3_3_R1_REMAINING_VERIFICATION_GAPS.md`.
