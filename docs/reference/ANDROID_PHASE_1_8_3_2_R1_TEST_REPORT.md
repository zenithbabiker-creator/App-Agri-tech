# Android Phase 1.8.3.2 — R1 Remediation Test Report

- **Path:** `docs/reference/ANDROID_PHASE_1_8_3_2_R1_TEST_REPORT.md`
- **Actual Execution Status:** **NO builds, compilations, lint checks, or unit/integration tests were executed** because the Android/JVM build toolchain remains absent in this workspace.
- **Test Inventory (Verified Directly):** **`14`** test files in `android/app/src/test/java/sd/potato/ews/fieldapp/` containing **`57`** `@Test` annotations (`8` in `QueueIntegrityR1Test.kt`, up from `4`).

---

## 1. Environment Blockers (Verified Directly in Phase 1.8.3.2)

| Tool / Dependency | Status | Blocked Verification |
| --- | --- | --- |
| `java` / `javac` (JDK 17) | **`MISSING`** | Blocks Gradle, Kotlin compilation, KSP, JVM unit tests, lint. |
| `gradle` (`8.9`) / `android/gradlew` | **`MISSING`** | Blocks reproducible build/test execution. |
| `kotlinc` | **`MISSING`** | Blocks standalone Kotlin compile verification. |
| Android SDK 35 / `sdkmanager` / `adb` | **`MISSING`** | Blocks Android compilation, `lintDebug`, and `androidTest`. |
| `android/app/schemas/` | **`MISSING`** | Blocks Room schema export verification (`exportSchema = true`). |
| `android/app/src/androidTest/` | **`MISSING`** | No instrumented Room/UI test suite exists. |
| `org.robolectric:robolectric` | **`MISSING`** from `build.gradle.kts` | Blocks in-memory Room/SQLite DAO tests and ViewModel tests using `AppPreferencesDataStore` without an emulator. |
| `androidx.work:work-testing` | **`MISSING`** from `build.gradle.kts` | Blocks `SyncWorker` `TestListenableWorkerBuilder` tests. |
| `okhttp3:mockwebserver` | **`MISSING`** from `build.gradle.kts` | Blocks local HTTP `HttpSyncApiClient` parsing tests. |

*(No Gradle files were modified and no dependencies were installed.)*

---

## 2. Tests Added in `QueueIntegrityR1Test.kt` (Pure JVM — NOT Executed)

Existing 4 `@Test` methods were preserved unchanged, and 4 focused `@Test` methods were added:

| # | Test Method | Covers | Execution Status |
| --- | --- | --- | --- |
| 1–4 | *(Existing Phase 1.8.3 tests)* `retryBoundary_fourIsRetryableAndFiveIsPermanentlyFailed`, `requiresManualConfirmation_coversConflictAndExhaustedFailureOnly`, `shouldScheduleAutoRetry_isFalseWhenOnlyPermanentFailuresOccurred`, `syncQueueSummary_separatesSixtyPermanentFailuresFromPendingAndRetryable` | R1-A/B/D policy boundaries and summary math | **NOT EXECUTED (`BLOCKED`)** |
| 5 | `retryQueueItemResult_distinguishesSuccessAndAllRejectionReasons` | **M1** — Verifies `RetryQueueItemResult` represents `Requeued(true)`, `Requeued(false)`, `NotFound`, `NotEligible`, `ConfirmationRequired`, and `ConcurrentModification` as distinct outcomes. | **NOT EXECUTED (`BLOCKED`)** |
| 6 | `normalizeRemoteRef_rejectsNullBlankAndWhitespaceAndTrimsValid` | **M3** — Tests `null`, `""`, `"   "`, `"\t\n  "`, valid `"srv-media-123"`, and padded `"  srv-media-123  "`. | **NOT EXECUTED (`BLOCKED`)** |
| 7 | `resolveRemoteFileRef_preservesExistingValidRefAgainstInvalidIncomingAcrossMediaTypes` | **M3** — Tests preserving existing valid `remote_file_ref` against `null`/`""`/`"   \t\n"`, accepting valid trimmed replacement, both-blank returning `null`, and `VisitRules.canDeleteLocalPhoto()` remaining `false` across `VISIT_PHOTO`, `ATTACHMENT`, and `FOLLOWUP_PHOTO`. | **NOT EXECUTED (`BLOCKED`)** |
| 8 | `syncQueueFilters_separatesRetryableAndPermanentlyFailedWithoutBreakingLegacyModes` | **L2** — Tests `ALL`, `PENDING`, `FAILED`, `RETRYABLE_FAILED` (`retry_count = 0, 4`), `PERMANENTLY_FAILED` (`retry_count = 5, 7`), `CONFLICT`, and `UPLOADED` modes. | **NOT EXECUTED (`BLOCKED`)** |

---

## 3. Required Integration / Runtime Tests Still Blocked by Toolchain & Dependencies

These tests **could not** be added as runnable tests without modifying Gradle (`Robolectric`, `work-testing`, `MockWebServer`) or running on an Android emulator/SDK:

- **M1 (Room + Repository + ViewModel):**
  - `OfflineFirstSyncRepository.retryQueueItem()` against in-memory Room returning `Requeued(true)`, `Requeued(false)` (when linked media row is guarded by R1-C), `NotFound`, `NotEligible` (`UPLOADED`/`UPLOADING`/`PENDING_UPLOAD`), `ConfirmationRequired` (permanent `FAILED` / `CONFLICT` with `confirmPermanentOrConflict = false`), and `ConcurrentModification` when the row changes between read and update.
  - `SyncCenterViewModel.retryItem()` verifying no success message appears for any non-`Requeued` outcome (note: `SyncCenterViewModel` depends on concrete `AppPreferencesDataStore` requiring Android `Context`/Robolectric or MockK).
- **M2 (Room + Repository + ViewModel):**
  - `OfflineFirstSyncRepository.retryAllFailedItems()` returning the exact count of updated retryable `FAILED` rows (leaving permanent `FAILED` and `CONFLICT` untouched), and returning `0` when no eligible rows remain.
  - `SyncCenterViewModel.retryAllFailed()` reporting the returned count (not a stale cached summary count) and showing the zero-updated message when `0` is returned.
- **M3 (HTTP + Room + Repository):**
  - `HttpSyncApiClient.pushEntity()` and `uploadMediaFile()` with `MockWebServer` returning `{"remoteRef": ""}`, `{"remoteRef": "   "}`, `{"remoteRef": null}`, and `{"remoteRef": " srv-1 "}`.
  - `OfflineFirstSyncRepository.updateLinkedEntitySyncStatus()` against Room for `VISIT_PHOTO`, `ATTACHMENT`, and `FOLLOWUP_PHOTO` preserving existing valid `remote_file_ref`.
- **L1 (Room):**
  - `VisitPhotoDao.updateUploadStatus()`, `AttachmentDao.updateUploadStatus()`, and `FollowUpPhotoDao.updateUploadStatus()` returning `0` when `upload_status = 'UPLOADED'` and `remote_file_ref` is non-blank, and `1` otherwise.
  - `OfflineFirstSyncRepository.runSyncOnce()` appending the guarded media skip notice when a downgrade attempt returns `0`.
- **R1-A & R1-D (Room + WorkManager):**
  - `60 FAILED (retry_count = 5) + 5 PENDING_UPLOAD` on `SyncQueueDao.getActionableItemsOnce(limit = 50, maxRetries = 5)`.
  - `SyncWorker.doWork()` returning `Result.success()` for permanent-only failures and `Result.retry()` for retryable/mixed failures.

---

## 4. Static Read-Only Checks Actually Executed

- Confirmed via `grep` across `android/app/src/`:
  - Zero remaining `remoteRef ?:` unguarded assignments.
  - All `retryQueueItem`, `retryAllFailedItems`, `updateUploadStatus`, `SyncQueueFilterMode`, `SyncQueueFilters`, `RetryQueueItemResult`, `normalizeRemoteRef`, and `resolveRemoteFileRef` references are consistent.
  - `AppDatabase.kt:71` remains `version = 5`.
  - Test file count = `14`, total `@Test` count = `57`, `QueueIntegrityR1Test.kt` `@Test` count = `8`.
- Confirmed missing toolchain binaries and directories listed in Section 1.
