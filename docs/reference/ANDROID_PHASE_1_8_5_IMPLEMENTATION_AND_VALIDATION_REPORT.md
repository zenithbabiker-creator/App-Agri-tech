# Android Phase 1.8.5 — Implementation and Validation Report

**Scope:** Cancellation Safety (P0) and Synchronization Queue State-Transition Remediation (P1)  
**Project:** App-Agri-tech (`sd.potato.ews.fieldapp`, `Room version = 5`)  
**Date:** 2026-12-29

---

## A. Final Verdict

**`CONDITIONAL PASS`**

### Basis for Verdict (Actual Evidence)
- **Implemented and statically reviewed:**
  - **P0 (Cancellation safety):** Replaced all 4 suspending bare `runCatching` call sites across `SyncWorker.kt` (`doWork`) and `SyncApiClient.kt` (`HttpSyncApiClient.pushEntity`, `uploadMediaFile`, `pullExpertReviews`) with the existing shared `runCatchingPreservingCancellation()` helper (`SyncModels.kt:97-105`), preserving non-suspending JSON parsing `runCatching` blocks and all ordinary error mappings.
  - **P1 (Queue state transitions):** Completed full call-site inventory and transition matrix across all `sync_queue` writers. Replaced all 5 active unconditional `updateQueueItemStatus()` call sites in `OfflineFirstSyncRepository.runSyncOnce()` with two new compare-and-set Room DAO methods in `AuditAndSyncDao.kt` (`claimQueueItemForUpload` and `finalizeUploadingQueueItem`), explicitly handling rejected transitions (`affectedRows != 1`) inside/around transactions so stale operations cannot claim an already-claimed row, mutate linked entities, emit `SYNC_CONFLICT` audit logs, or increment outcome counters.
  - **Focused tests added:** Added `CancellationSafetyPhase185Test.kt` (`4` pure-JVM `@Test` methods; workspace now has `15` test files / `64` `@Test` annotations) using only existing project test dependencies.
  - **Static hygiene:** Re-grepped all affected cancellation patterns and queue update call sites; verified balanced `{}`/`()` across all 5 modified/added Kotlin files; confirmed strict exclusions untouched.
- **Why not `PASS`:**
  - This workspace has **no** `java`, `javac`, `kotlinc`, `gradle`, `android/gradlew`, Android SDK, or `adb`. Therefore `compileDebugKotlin`, `testDebugUnitTest`, `lintDebug`, and Debug build are **`BLOCKED`** (not executed).
  - No Room/SQLite/WorkManager/instrumentation integration test infrastructure exists (`android/app/src/androidTest/` missing; no `robolectric`, `mockwebserver`, or `work-testing`), so SQL compare-and-set queries and runtime cancellation remain unverified against SQLite/WorkManager.
  - Known architectural concurrency limitations (stale `UPLOADING` recovery/lease on crash or cancellation, ABA ownership token, and absence of an in-process `Mutex` between manual `runSyncNow()` and `SyncWorker`) cannot be eliminated without schema/coordination changes outside Phase 1.8.5 scope and are documented explicitly below.

---

## B. Workspace and Baseline

- **Workspace:** Independent Android workspace inside Google AI Studio (isolated from Backend and Dashboard).
- **Git metadata:** **NOT AVAILABLE** (`.git` directory does not exist). No commit SHA, branch, or GitHub match is claimed.
- **Build tooling observed:**
  - `java`: MISSING
  - `javac`: MISSING
  - `kotlinc`: MISSING
  - `gradle`: MISSING
  - `android/gradlew` / `android/gradlew.bat`: MISSING
  - `adb`: MISSING
  - `JAVA_HOME`: `UNSET`, `ANDROID_HOME`: `UNSET`, `ANDROID_SDK_ROOT`: `UNSET`
- **Source files actually inspected:**
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/SyncWorker.kt` (full file)
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/remote/SyncApiClient.kt` (full file)
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/dao/AuditAndSyncDao.kt` (full file)
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/OfflineFirstSyncRepository.kt` (full file)
  - `android/app/src/main/java/sd/potato/ews/fieldapp/domain/model/SyncModels.kt` (full file, verified `runCatchingPreservingCancellation` signature/visibility)
  - `android/app/src/main/java/sd/potato/ews/fieldapp/ui/viewmodel/SyncCenterViewModel.kt` (full file, verified existing `runCatchingPreservingCancellation` call sites)
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/AppDatabase.kt` (full file, confirmed `version = 5`)
  - All `upsertQueueItem` callers across `OfflineFirstFarmRepository.kt`, `OfflineFirstSpatialRepository.kt`, `OfflineFirstVisitRepository.kt`, `OfflineFirstReviewRepository.kt`, `OfflineFirstTreatmentRepository.kt` (targeted inspection)
  - `android/app/src/test/java/sd/potato/ews/fieldapp/QueueIntegrityR1Test.kt` (confirmed existing test imports/patterns)

---

## C. P0 — Cancellation Safety Remediation

### Reused Helper Verification
- `sd.potato.ews.fieldapp.domain.model.runCatchingPreservingCancellation` (`SyncModels.kt:97-105`):
  - Visibility: `public` top-level function.
  - Signature: `suspend fun <T> runCatchingPreservingCancellation(block: suspend () -> T): Result<T>`.
  - Uses `kotlin.coroutines.cancellation.CancellationException`, rethrowing it unchanged before catching ordinary `Throwable` into `Result.failure(err)`.
  - Safely reusable without modification in `SyncWorker.doWork()` and all three `suspend` methods of `HttpSyncApiClient` (no non-local `return` inside any lambda).

### Per-Function Summary

| File & Function | Previous Behavior | Implemented Correction | Cancellation Propagation | Ordinary Error Handling |
| :--- | :--- | :--- | :--- | :--- |
| `SyncWorker.kt` — `doWork()` (formerly line 30; now line 31) | Bare `runCatching` wrapped `withContext(Dispatchers.IO) { app.container.syncRepository.runSyncOnce() }`; caught `CancellationException` and returned `Result.retry()` (`runAttemptCount < 5`) or `Result.failure()`. | Replaced `runCatching` with `runCatchingPreservingCancellation`. | `CancellationException` propagates out of `doWork()` unchanged without entering `getOrElse`. | Unchanged: non-cancellation exceptions still map to `if (runAttemptCount < 5) Result.retry() else Result.failure()`. |
| `SyncApiClient.kt` — `HttpSyncApiClient.pushEntity()` (formerly line 147; now line 148) | Bare `runCatching` wrapped the entire HTTP call; caught `CancellationException` and mapped it to `SyncHttpOutcome.RetryableError`. | Replaced outer `runCatching` with `runCatchingPreservingCancellation`. Inner JSON-parse `runCatching` (now line 166) intentionally left unchanged (non-suspending). | `CancellationException` runs `finally { conn.disconnect() }` and propagates unchanged without entering `getOrElse`. | Unchanged: ordinary exceptions still map to `SyncHttpOutcome.RetryableError("تعذر الاتصال بالخادم المركزي: ...")`. |
| `SyncApiClient.kt` — `HttpSyncApiClient.uploadMediaFile()` (formerly line 210; now line 211) | Bare `runCatching` wrapped the entire media upload HTTP call; caught `CancellationException` and mapped it to `SyncHttpOutcome.RetryableError`. | Replaced outer `runCatching` with `runCatchingPreservingCancellation`. Inner JSON-parse `runCatching` (now line 237) intentionally left unchanged (non-suspending). | `CancellationException` runs `finally { conn.disconnect() }` and propagates unchanged without entering `getOrElse`. | Unchanged: ordinary exceptions still map to `SyncHttpOutcome.RetryableError("تعذر رفع الصورة: ...")`. |
| `SyncApiClient.kt` — `HttpSyncApiClient.pullExpertReviews()` (formerly line 260; now line 261) | `= runCatching { ... }` caught `CancellationException` and returned `Result.failure(ce)`. | Replaced with `= runCatchingPreservingCancellation { ... }`. | `CancellationException` runs `finally { conn.disconnect() }` and propagates unchanged. | Unchanged: `require`, `check`, I/O, and decode errors still return `Result.failure(err)`. |

**Note on blocking I/O:** `HttpURLConnection` calls are synchronous blocking Java I/O; `runCatchingPreservingCancellation` guarantees any `CancellationException` raised at suspension points or inside the block is not swallowed, but it does not abort an in-flight blocking socket read mid-call (which would require a transport-level cancellation hook outside Phase 1.8.5 scope).

**Tests added (pure JVM — not executed in this workspace):**
- `CancellationSafetyPhase185Test.cancellationException_propagatesSameInstanceWithoutInvokingGetOrElseFallback`
- `CancellationSafetyPhase185Test.nestedCancellationPreservingCalls_rethrowCancellationAllTheWayToCaller`
- `CancellationSafetyPhase185Test.ordinaryIoException_isCapturedAndMapsThroughGetOrElseAsBefore`
- `CancellationSafetyPhase185Test.syncPolicy_httpAndRetryRulesRemainUnchanged`

---

## D. P1 — Queue State-Transition Audit and Remediation

### 1. Complete Call-Site Inventory (Before Remediation)

#### Active `sync_queue` writers modifying existing rows (`AuditAndSyncDao.kt`)

| Caller | Current Status Expected | Target Status | Trigger | Concurrency Risk | Result Handling (Before → After) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `OfflineFirstSyncRepository.runSyncOnce()` (was `:233`, now `:234`) | `PENDING_UPLOAD`, or `FAILED` (`retry_count < 5`) | `UPLOADING` | Background (`SyncWorker`) or manual (`runSyncNow`) | **CONFIRMED:** Both paths can read the same item at `:222` and race to claim/upload it; `ExistingWorkPolicy.KEEP` does not block manual `runSyncNow()`. | **Before:** Unconditional `updateQueueItemStatus()` (`Unit`). **After:** `claimQueueItemForUpload()` returns `Int`; if `!= 1`, increments `concurrentlyChanged`/`skipped` and `continue` (no upload executed). |
| `OfflineFirstSyncRepository.runSyncOnce()` — `Success` (was `:247`, now `:252`) | `UPLOADING` (same `retry_count`) | `UPLOADED` | Upload HTTP 2xx | **CONFIRMED:** Row could have changed status or `retry_count` while network call ran; previously overwrote unconditionally and updated linked entity. | **Before:** Unconditional `Unit`; incremented `succeeded++` before DB write. **After:** `finalizeUploadingQueueItem()` inside `withTransaction`; returns `null` if `!= 1` (no linked update, no `succeeded++`). |
| `OfflineFirstSyncRepository.runSyncOnce()` — `Conflict` (was `:268`, now `:280`) | `UPLOADING` (same `retry_count`) | `CONFLICT` | Upload HTTP 409 | **CONFIRMED:** Same stale-finalization race; also wrote `SYNC_CONFLICT` audit log and updated linked entity unconditionally. | **Before:** Unconditional `Unit`; incremented `conflicts++` before DB write. **After:** `finalizeUploadingQueueItem()` inside `withTransaction`; skips linked update, audit log, and `conflicts++` if `!= 1`. |
| `OfflineFirstSyncRepository.runSyncOnce()` — `RetryableError` (was `:304`, now `:324`) | `UPLOADING` (same `retry_count`) | `FAILED` (`retry_count + 1`) | Upload transient error / 408 / 429 / 5xx | **CONFIRMED:** Same stale-finalization race; could clobber newer status or increment `retry_count` on wrong state. | **Before:** Unconditional `Unit`; incremented `failed++` before DB write. **After:** `finalizeUploadingQueueItem()` inside `withTransaction`; skips linked update and `failed++` if `!= 1`. |
| `OfflineFirstSyncRepository.runSyncOnce()` — `PermanentError` (was `:326`, now `:352`) | `UPLOADING` (same `retry_count`) | `FAILED` (`retry_count = MAX_AUTO_RETRIES`) | Upload 4xx / missing local file | **CONFIRMED:** Same stale-finalization race. | **Before:** Unconditional `Unit`; incremented `failed++`/`permanentFailed++` before DB write. **After:** `finalizeUploadingQueueItem()` inside `withTransaction`; skips linked update and counters if `!= 1`. |
| `OfflineFirstSyncRepository.retryQueueItem()` (`:138`, `:140`) | `FAILED` (`retry_count < 5`), or confirmed `FAILED`/`CONFLICT` | `PENDING_UPLOAD` (`retry_count = 0`) | Manual single-item retry | Protected by conditional SQL + `withTransaction`. | Already checks `if (updatedRows != 1) return ConcurrentModification` — **unchanged**. |
| `OfflineFirstSyncRepository.retryAllFailedItemsDetailed()` (`:169`) | `FAILED` (`retry_count < 5`) | `PENDING_UPLOAD` (`retry_count = 0`) | Manual bulk retry | Protected by conditional SQL + `withTransaction`. | Already returns actual `Int` `updatedCount` — **unchanged**. |

#### New-item enqueue call sites (`syncQueueDao.upsertQueueItem`, all using fresh `UuidGenerator.generateUuidV7(now)`)
These insert new rows rather than transitioning existing rows:
- `OfflineFirstFarmRepository.kt:220` (`FARM`, `PENDING_UPLOAD`)
- `OfflineFirstSpatialRepository.kt:168` (`FARM_BOUNDARY`, `PENDING_UPLOAD`)
- `OfflineFirstSpatialRepository.kt:256` (`AFFECTED_AREA`, `PENDING_UPLOAD`)
- `OfflineFirstVisitRepository.kt:187` (`VISIT`, `PENDING_UPLOAD` or `LOCAL_ONLY`)
- `OfflineFirstVisitRepository.kt:258` (`VISIT_SYMPTOM`, `PENDING_UPLOAD`)
- `OfflineFirstVisitRepository.kt:367` (`VISIT_PHOTO`, `PENDING_UPLOAD`)
- `OfflineFirstReviewRepository.kt:155` (`REVIEW_REQUEST_RESPONSE`, `PENDING_UPLOAD`)
- `OfflineFirstReviewRepository.kt:252` (`ATTACHMENT`, `PENDING_UPLOAD`)
- `OfflineFirstTreatmentRepository.kt:180` (`TREATMENT`, `PENDING_UPLOAD`)
- `OfflineFirstTreatmentRepository.kt:262` (`TREATMENT_FOLLOWUP`, `PENDING_UPLOAD`)
- `OfflineFirstTreatmentRepository.kt:348` (`FOLLOWUP_PHOTO`, `PENDING_UPLOAD`)

### 2. Legal Queue Transition Matrix

| From Status | Guard / Precondition | To Status | DAO Method | Active? |
| :--- | :--- | :--- | :--- | :--- |
| *(new row)* | Fresh UUIDv7 `queue_id` | `LOCAL_ONLY` or `PENDING_UPLOAD` | `upsertQueueItem` | Yes |
| `PENDING_UPLOAD` | Exact `queue_id`, `sync_status = 'PENDING_UPLOAD'`, exact `retry_count` | `UPLOADING` | `claimQueueItemForUpload` | Yes (new CAS) |
| `FAILED` | Exact `queue_id`, `sync_status = 'FAILED'`, exact `retry_count < :maxRetries` | `UPLOADING` | `claimQueueItemForUpload` | Yes (new CAS) |
| `UPLOADING` | Exact `queue_id`, `sync_status = 'UPLOADING'`, exact `retry_count` | `UPLOADED` | `finalizeUploadingQueueItem` | Yes (new CAS) |
| `UPLOADING` | Exact `queue_id`, `sync_status = 'UPLOADING'`, exact `retry_count` | `CONFLICT` | `finalizeUploadingQueueItem` | Yes (new CAS) |
| `UPLOADING` | Exact `queue_id`, `sync_status = 'UPLOADING'`, exact `retry_count` | `FAILED` (`retry_count + 1` or `MAX_AUTO_RETRIES`) | `finalizeUploadingQueueItem` | Yes (new CAS) |
| `FAILED` (`retry_count < 5`) | Single-item manual retry | `PENDING_UPLOAD` (`retry_count = 0`) | `resetRetryableItemForManualRetry` | Yes (existing CAS) |
| `FAILED` / `CONFLICT` | Confirmed manual retry | `PENDING_UPLOAD` (`retry_count = 0`) | `resetConfirmedItemForManualRetry` | Yes (existing CAS) |
| `FAILED` (`retry_count < 5`) | Bulk manual retry | `PENDING_UPLOAD` (`retry_count = 0`) | `resetRetryableFailedForRetry` | Yes (existing CAS) |

### 3. Implemented Conditional SQL (`AuditAndSyncDao.kt`)
- `updateQueueItemStatus()` was retained for signature compatibility only (with KDoc noting it must not be used for active transitions); **0 active call sites remain** in `android/app/src/`.
- Added `claimQueueItemForUpload(queueId, expectedStatus, expectedRetryCount, maxRetries, updatedAt): Int`.
- Added `finalizeUploadingQueueItem(queueId, expectedRetryCount, newStatus, newRetryCount, lastError, updatedAt): Int`.
- In `OfflineFirstSyncRepository.runSyncOnce()`:
  - If `claimQueueItemForUpload(...) != 1`: skips `processQueueItem()`, increments `concurrentlyChanged` and `skipped`.
  - In all 4 post-upload outcomes (`Success`, `Conflict`, `RetryableError`, `PermanentError`): `database.withTransaction` calls `finalizeUploadingQueueItem(...)` first and returns `null` if `updatedRows != 1`. Outcome counters (`succeeded`, `conflicts`, `failed`, `permanentFailed`) and `linkedCounts` are incremented **only after** the transaction commits with a non-null `LinkedEntityUpdateOutcome`.
  - Appends `، وتُخطّي $concurrentlyChanged عنصر لتغيّر حالته أثناء المزامنة` to `summaryMessage` when `concurrentlyChanged > 0` (without changing `SyncRunReport`).

### 4. Remaining Concurrency Limitations (Outside Phase 1.8.5 Scope)
1. **Stuck `UPLOADING` rows on crash or cancellation:** If the process is killed or `CancellationException` propagates after `claimQueueItemForUpload()` succeeds (now possible with P0 preserving cancellation!) and before `finalizeUploadingQueueItem()` runs, the row stays in `UPLOADING` until a future recovery/lease-expiration sweep is added. Fixing this requires an owner-approved lease/timeout column or recovery policy.
2. **ABA attempt disambiguation:** Matching `(queue_id, sync_status, retry_count)` prevents ordinary overlapping claims and stale updates, but cannot distinguish two separate upload attempts if a future feature resets an `UPLOADING` item and re-claims it with the exact same `retry_count` while an older HTTP call is still in flight. Fully eliminating ABA requires an ownership token / attempt UUID column (schema change, excluded here).
3. **No shared in-process `Mutex` between `SyncWorker` and `runSyncNow()`:** Two `runSyncOnce()` invocations can still run concurrently against different queue items or overlap on `pullExpertReviews()`.

---

## E. Modified and Created Files

### Modified Source Files (4)
1. `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/SyncWorker.kt` — imported and used `runCatchingPreservingCancellation` in `doWork()`.
2. `android/app/src/main/java/sd/potato/ews/fieldapp/data/remote/SyncApiClient.kt` — imported and used `runCatchingPreservingCancellation` in `pushEntity()`, `uploadMediaFile()`, and `pullExpertReviews()`; left the 2 non-suspending JSON-parse `runCatching` blocks untouched.
3. `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/dao/AuditAndSyncDao.kt` — added KDoc note on unused `updateQueueItemStatus()`; added `claimQueueItemForUpload(): Int` and `finalizeUploadingQueueItem(): Int`.
4. `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/OfflineFirstSyncRepository.kt` — updated `runSyncOnce()` to use `claimQueueItemForUpload()` and `finalizeUploadingQueueItem()` with atomic post-commit counter updates, skipped-transition tracking (`concurrentlyChanged`), and Arabic summary reporting.

### Newly Created Files (2)
1. `android/app/src/test/java/sd/potato/ews/fieldapp/CancellationSafetyPhase185Test.kt` — 4 pure-JVM unit tests covering cancellation propagation and unchanged `SyncPolicy` rules.
2. `docs/reference/ANDROID_PHASE_1_8_5_IMPLEMENTATION_AND_VALIDATION_REPORT.md` — this report.

### Strict Exclusion Confirmations
- **Room schema or database version changed?** **NO** (`AppDatabase.kt:71` remains `version = 5`).
- **Migrations added or modified?** **NO**.
- **Gradle dependencies or plugin versions changed?** **NO**.
- **API contract (`API_CONTRACT.md` or endpoints) changed?** **NO**.
- **Retry limits or queue-selection policy changed?** **NO** (`MAX_AUTO_RETRIES = 5`, `getActionableItemsOnce` untouched).
- **Media deletion behavior (`deleteLocalPhotoBeforeUpload`) changed?** **NO** (deferred to R4).
- **Backend / Dashboard touched?** **NO**.

---

## F. Test and Build Evidence

| Validation | Result | Evidence / reason |
| :--- | :--- | :--- |
| Focused tests (`CancellationSafetyPhase185Test`) | **BLOCKED** | File created (`4` `@Test` methods; `15` files / `64` `@Test` total), but `java`, `javac`, `kotlinc`, `gradle`, and `android/gradlew` are missing in this workspace. |
| `testDebugUnitTest` | **BLOCKED** | Command cannot execute: no JDK (`JAVA_HOME=UNSET`), no Gradle, no `android/gradlew`, no Android SDK (`ANDROID_HOME=UNSET`, `ANDROID_SDK_ROOT=UNSET`). |
| `lintDebug` | **BLOCKED** | Same missing JDK/Gradle/Android SDK prerequisites. |
| Debug build | **BLOCKED** | Same missing JDK/Gradle/Android SDK prerequisites. |
| Room/SQLite integration tests | **NOT AVAILABLE** | No `android/app/src/androidTest/`, no `robolectric`, no `mockwebserver`, no `work-testing`, and no `android/app/schemas/` directory exist in this workspace. |

---

## G. Remaining Issues

### 1. Blocking Defects
- None identified in source inspection for the authorized Phase 1.8.5 scope. (Build/test execution is environment-blocked inside Google AI Studio.)

### 2. Non-Blocking Verification Gaps
- `CancellationSafetyPhase185Test` and existing `60` unit tests have not been compiled or executed against the Phase 1.8.5 source yet (must be run in a JDK 17 / Gradle 8.9 / Android SDK 35 environment).
- No DAO/SQLite test executes `claimQueueItemForUpload()` or `finalizeUploadingQueueItem()` (allowed transition, unexpected status rejection, wrong `retry_count` rejection, competing claim race).
- No `SyncWorker` / `WorkManager` integration test executes cancellation propagation or stuck-`UPLOADING` behavior.
- No `HttpSyncApiClient` integration test (`MockWebServer` or equivalent) verifies cancellation and non-cancellation HTTP responses end-to-end.
- No Room `schemas/` JSON files exist locally for future `MigrationTestHelper` verification.

### 3. Deferred R4 Work (Untouched)
- `OfflineFirstVisitRepository.deleteLocalPhotoBeforeUpload()` (`:394-409`) still reads and validates `target` outside `database.withTransaction` before calling `photoDao.updatePhoto(target.copy(...))`.

### 4. Additional Work Requiring Explicit Owner Decision
- **Stale `UPLOADING` recovery / lease mechanism** (especially important when cancellation or process death interrupts an upload between claim and finalization) and **ownership token / attempt UUID** to fully eliminate ABA races (requires Room schema change).
- **Shared in-process synchronization lock (`Mutex`)** between `SyncWorker.doWork()` and manual `SyncCenterViewModel.runSyncNow()`.
- **Adding `robolectric` / `mockwebserver` / `work-testing` or `androidTest` coverage** to verify DAO CAS queries, `HttpSyncApiClient`, and `SyncWorker`.
- **Transport-level socket abort on cancellation** for `HttpURLConnection` blocking I/O.
- **Removing unused legacy methods** (`updateQueueItemStatus()` and `getFailedItemsOnce()` in `AuditAndSyncDao.kt`) once external callers are confirmed absent.

---

## H. Handoff Recommendation

**Phase 1.8.5 is ready for owner review** (to transfer the 4 modified source files, 1 new test file, and this report to a full JDK 17 / Gradle 8.9 / Android SDK 35 environment for `testDebugUnitTest`, `lintDebug`, and Debug build validation).

No R2, R4, schema, or unrelated work has been started. Stopped as required.
