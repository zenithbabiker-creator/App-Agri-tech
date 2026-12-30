# Android Phase 1.8.3.1 — R1 Verification Gaps and Environment Blockers

- **Path:** `docs/reference/ANDROID_PHASE_1_8_3_1_R1_VERIFICATION_GAPS.md`
- **Mode:** **STRICT READ-ONLY** verification gap audit. No tools or dependencies were installed; no builds or tests were run.
- **Verdict reference:** `FAIL — material implementation defects or incorrect behavior found.` (see `docs/reference/ANDROID_PHASE_1_8_3_1_R1_POST_IMPLEMENTATION_AUDIT.md`).

---

## 1. Environment Check (Freshly Verified in Phase 1.8.3.1)

| Requirement / Tool | Current Workspace Status | Impact |
| --- | --- | --- |
| `java` / `javac` (JDK 17) | **`MISSING`** | Blocks Gradle, `kotlinc`, Room KSP, unit tests, lint. |
| `gradle` (8.9) | **`MISSING`** | Blocks all builds and test tasks. |
| `android/gradlew` (`gradle-wrapper.jar`) | **`MISSING`** | Blocks reproducible Gradle execution. |
| `kotlinc` | **`MISSING`** | Blocks Kotlin compilation verification. |
| `sdkmanager` / Android SDK 35 | **`MISSING`** | Blocks Android compilation, lint, and instrumented tests. |
| `adb` | **`MISSING`** | Blocks emulator/device `androidTest` execution. |
| `android/app/schemas/` (`1.json`–`5.json`) | **`MISSING`** | Blocks Room migration schema inspection (`exportSchema = true`). |
| `android/app/src/androidTest/` | **`MISSING`** | No instrumented Room/UI test suite exists. |
| `.git/` | **`MISSING`** | No local Git diff/history/commit verification inside workspace. |
| `org.robolectric:robolectric` | **`MISSING`** from `android/app/build.gradle.kts` | Blocks JVM Room/SQLite DAO tests without emulator. |
| `androidx.work:work-testing` | **`MISSING`** from `android/app/build.gradle.kts` | Blocks `SyncWorker` `TestListenableWorkerBuilder` tests. |
| `okhttp3:mockwebserver` | Not present in `android/app/build.gradle.kts` | Blocks local HTTP sync integration tests (primarily R3+). |

*(Test inventory verified directly: **`14`** test files in `android/app/src/test/java/sd/potato/ews/fieldapp/` containing **`53`** `@Test` annotations, including `4` pure-JVM `@Test` methods in `QueueIntegrityR1Test.kt`.)*

---

## 2. Executed vs. Blocked Verification

- **Actually executed builds/tests:** **NONE (`0` compiled, `0` executed, `0` linted).**
  - `:app:compileDebugKotlin` — **BLOCKED**
  - `:app:compileReleaseKotlin` — **BLOCKED**
  - `:app:testDebugUnitTest` (all 53 `@Test` methods including `QueueIntegrityR1Test.kt`) — **BLOCKED**
  - `:app:lintDebug` — **BLOCKED**
  - Room DAO/SQLite tests & `androidTest` — **BLOCKED**
  - `SyncWorker` / `WorkManager` tests — **BLOCKED**
- **Actually executed read-only checks:**
  - `grep` confirming zero stale references to `resetAllFailedForRetry` / `resetItemForManualRetry` in `android/app/src/`.
  - `grep` confirming all callers/usages of R1 APIs, `SyncRunReport`, `SyncQueueSummary`, `updateUploadStatus`, `observePendingCount`, and `remoteRef`/`remoteFileRef`.
  - Test file/annotation count (`14` files, `53` `@Test` methods).
  - Tooling/directory presence checks above.

---

## 3. Existing Test Coverage Audit (`QueueIntegrityR1Test.kt`)

**What `QueueIntegrityR1Test.kt` covers (pure JVM only; NOT executed):**
1. `retryBoundary_fourIsRetryableAndFiveIsPermanentlyFailed` (`:21-36`) — `SyncPolicy` boundary at `retry_count = 4` vs. `5`.
2. `requiresManualConfirmation_coversConflictAndExhaustedFailureOnly` (`:39-45`) — `SyncPolicy` confirmation rules for `CONFLICT`, `FAILED >= 5`, `FAILED = 0`, `PENDING_UPLOAD`.
3. `shouldScheduleAutoRetry_isFalseWhenOnlyPermanentFailuresOccurred` (`:48-53`) — `SyncPolicy.shouldScheduleAutoRetry` for `(0,0)`, `(3,3)`, `(3,2)`, `(1,0)`.
4. `syncQueueSummary_separatesSixtyPermanentFailuresFromPendingAndRetryable` (`:56-72`) — `SyncQueueSummary` arithmetic for `(pending=5, failed=60, perm=60)` and `(pending=5, failed=63, perm=60)`.

**What `QueueIntegrityR1Test.kt` does NOT cover (critical R1 gaps):**
- No SQL/Room execution of `SyncQueueDao.getActionableItemsOnce(limit = 50, maxRetries = 5)` with `retry_count = 4`, `5`, `CONFLICT`, `UPLOADED`, `LOCAL_ONLY`, `UPLOADING`, or **`60 FAILED (retry_count = 5) + 5 PENDING_UPLOAD`**.
- No repository/DAO test of `retryQueueItem()` returning a rejected/stale outcome when called with `confirmPermanentOrConflict = false` on permanent `FAILED`/`CONFLICT`, or when the row concurrently transitioned (would have exposed **Defect M1**).
- No ViewModel test of `SyncCenterViewModel.retryItem()` verifying error/no-op messaging when 0 rows update (would have exposed **Defect M1**).
- No repository/ViewModel test of `SyncCenterViewModel.retryAllFailed()` verifying reported count matches actual updated rows from `resetRetryableFailedForRetry()` (would have exposed **Defect M2**).
- No SQL/Room test of `resetRetryableFailedForRetry()` preserving `FAILED (retry_count >= 5)` and their `last_error`.
- No SQL/Room test of `updateUploadStatus()` in `visit_photos`, `attachments`, and `followup_photos` for valid non-empty `remote_file_ref`, `NULL`, `""`, and `"   "`.
- No repository test of `updateLinkedEntitySyncStatus()` with `SyncHttpOutcome.Success(remoteRef = "")` / `"   "` on an already-referenced media row (would have exposed **Defect M3**).
- No `SyncWorker.doWork()` (`TestListenableWorkerBuilder`) or `SyncCenterViewModel.runSyncNow()` test verifying permanent-only vs. retryable vs. mixed cycles.
- No Compose UI test for confirmation dialogs (`CONFLICT` and permanent `FAILED`) or filter behavior (`AC-R1-05`).

---

## 4. Acceptance Criteria Verification Matrix (`AC-R1-01` .. `AC-R1-06`)

| AC ID | Requirement (from Phase 1.8.1) | Source Review Status | Runtime Verification Status | Combined Status |
| --- | --- | --- | --- | --- |
| **AC-R1-01** | Exclude `FAILED` rows with `retry_count >= 5` inside SQL `getActionableItemsOnce()`. | Implemented soundly (`AuditAndSyncDao.kt:74-83`). | **BLOCKED** (no Room/SQLite execution). | **`BLOCKED`** |
| **AC-R1-02** | `60` exhausted `FAILED` + `5 PENDING_UPLOAD` do not starve the `5` new rows. | SQL predicate sound; summary math covered only by unexecuted JVM test. | **BLOCKED** (no Room/repo test run). | **`BLOCKED`** |
| **AC-R1-03** | Bulk retry does not silently reactivate permanently failed rows. | SQL guarded (`AuditAndSyncDao.kt:152-162`), **but Defect M2** reports stale cached count instead of actual updated rows. | **BLOCKED** (no Room/VM test run). | **`FAIL` (Defect M2) + `BLOCKED`** |
| **AC-R1-04** | Manual retry of permanent `FAILED` requires explicit confirmation; `UPLOADED` media with valid `remote_file_ref` must not regress. | Dialogs & repo guard exist, **but Defect M1** misreports rejected/stale retries as success **and Defect M3** lets blank `remoteRef` overwrite valid `remote_file_ref` via entity-copy update. | **BLOCKED** (no Room/repo/VM/UI test run). | **`FAIL` (Defects M1, M3) + `BLOCKED`** |
| **AC-R1-05** | Clear distinction between `retryable FAILED` and `permanent FAILED` in summary, report, and UI (counter, badge, filter). | Counter, warning, card badge, and `summaryMessage` implemented; **minor gap L2**: no dedicated filter chip distinguishing permanent vs. retryable `FAILED`. | **BLOCKED** (no UI/unit test run). | **`PARTIAL` (L2) + `BLOCKED`** |
| **AC-R1-06** | `SyncWorker` and `SyncCenterViewModel` do not schedule auto-retry for permanent-only failures. | Implemented soundly (`SyncModels.kt:106-108`, `SyncWorker.kt:44`, `SyncCenterViewModel.kt:112`). | **BLOCKED** (no `work-testing`/VM test run). | **`BLOCKED`** |

---

## 5. Required Actions Before R1 Can Be Re-Audited / Passed (NOT Executed Here)

1. **Fix material defects in a future authorized R1.x patch (outside this read-only phase):**
   - Return explicit outcome (`Boolean`/sealed result) from `retryQueueItem()` and `Int` updated row count from `retryAllFailedItems()`, and update `SyncCenterViewModel` to report actual outcomes (resolves **M1**, **M2**).
   - Reject blank/whitespace `remoteRef` (`takeIf { it.isNotBlank() }`) in `updateLinkedEntitySyncStatus()` and `SyncApiClient` (resolves **M3**), and consider returning `Int` from media `updateUploadStatus()` DAOs (**L1**).
   - Optionally address **L2** (filter chip for permanently failed items) and **L4** (remove unused `getFailedItemsOnce()`).
2. **Provision build/test environment (outside this workspace or when authorized):**
   - JDK 17, Gradle 8.9 wrapper (`gradlew` + `gradle-wrapper.jar`), Android SDK 35, and test dependencies (`robolectric`, `androidx.work:work-testing`) or an emulator/`androidTest` runner.
3. **Execute verification gate:**
   - `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin :app:testDebugUnitTest :app:lintDebug`
   - Plus Room/SQLite DAO, repository, ViewModel, and `SyncWorker` tests covering `AC-R1-01..06` and regressions for **M1–M3**.
