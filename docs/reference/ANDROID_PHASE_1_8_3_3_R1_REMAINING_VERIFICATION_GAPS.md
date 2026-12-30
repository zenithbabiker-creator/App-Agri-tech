# Android Phase 1.8.3.3 — Remaining R1 Verification Gaps

- **Path:** `docs/reference/ANDROID_PHASE_1_8_3_3_R1_REMAINING_VERIFICATION_GAPS.md`
- **Mode:** **STRICT READ-ONLY** verification gap inventory.
- **Actual Test/Build Execution:** **`0`** builds, **`0`** lint runs, **`0`** of **`57`** `@Test` methods executed (`14` test files; `8` `@Test` in `QueueIntegrityR1Test.kt`).

---

## 1. Environment & Toolchain Blockers (Re-verified in Phase 1.8.3.3)

| Tool / Requirement | Workspace Status | Blocked Check |
| --- | --- | --- |
| `java` / `javac` (JDK 17) | **`MISSING`** | Gradle, `kotlinc`, KSP, JVM unit tests, lint. |
| `gradle` (`8.9`) / `android/gradlew` | **`MISSING`** | Reproducible Gradle build/test execution. |
| `kotlinc` | **`MISSING`** | Standalone Kotlin compile check. |
| Android SDK 35 / `sdkmanager` / `adb` | **`MISSING`** | Android compilation, `lintDebug`, emulator `androidTest`. |
| `android/app/schemas/` | **`MISSING`** | Room exported schema validation (`exportSchema = true`). |
| `android/app/src/androidTest/` | **`MISSING`** | Instrumented Room/Compose UI test suite. |
| `org.robolectric:robolectric` | **`MISSING`** from `build.gradle.kts` | JVM Room/SQLite DAO tests and `SyncCenterViewModel` tests requiring `AppPreferencesDataStore`. |
| `androidx.work:work-testing` | **`MISSING`** from `build.gradle.kts` | `SyncWorker.doWork()` `TestListenableWorkerBuilder` tests. |
| `okhttp3:mockwebserver` | **`MISSING`** from `build.gradle.kts` | `HttpSyncApiClient` HTTP response parsing tests. |

---

## 2. Source-Level Issues & Non-Blocking Gaps Discovered Independently

| ID | Area | Severity | Location | Description |
| --- | --- | --- | --- | --- |
| **S1** | Coroutine safety | **LOW-MED** | `SyncCenterViewModel.kt:106, 154, 220` | `runCatching` wraps `suspend` repository calls without rethrowing `CancellationException`, swallowing cancellation and writing an error message on coroutine cancellation. |
| **S2** | L1 / M2 observability | **LOW** | `OfflineFirstSyncRepository.kt:168-174` | `retryAllFailedItems()` discards `updateLinkedEntitySyncStatus()`'s `Int` return value in its `forEach` loop; blocked media updates are not surfaced in the bulk retry result/message. |
| **S3** | L1 observability | **LOW** | `OfflineFirstSyncRepository.kt:240-246` | `runSyncOnce()` `Success` branch ignores `updateLinkedEntitySyncStatus()` returning `0` (missing media row). |
| **S4** | L1 wording precision | **LOW** | `OfflineFirstSyncRepository.kt:267, 305, 329, 392-394` | `guardedMediaSkips` increments whenever `linkedUpdated == 0` for a media entity type, conflating missing/deleted media rows with R1-C guard-blocked `UPLOADED` rows. |
| **S5** | M1 non-media return | **LOW** | `OfflineFirstSyncRepository.kt:529-556, 611-629` | Non-media DAO branches return hardcoded `1` (`Unit` DAOs), so `linkedEntityUpdated` only reflects true DB row counts for the 3 media DAOs. |
| **S6** | Pre-existing L3–L6 | **LOW** | `AuditAndSyncDao.kt:66-72, 101-102, 150`, `SyncModels.kt:117-119` | `observePendingCount()` includes permanent failures; unused `getFailedItemsOnce()` remains; `resetConfirmedItemForManualRetry` relies on repository check; `shouldScheduleAutoRetry` lacks negative/invariant clamping. |

---

## 3. Functional & Test Coverage Gaps

1. **No M1 repository/ViewModel test:** `QueueIntegrityR1Test.kt:81-98` only tests `RetryQueueItemResult` class distinctness, not `OfflineFirstSyncRepository.retryQueueItem()` or `SyncCenterViewModel.retryItem()`.
2. **No M2 test at all:** No unit or integration test covers `retryAllFailedItems()` returning actual updated count or `0`, or `SyncCenterViewModel.retryAllFailed()` using the returned count.
3. **No M3 end-to-end wiring test:** `QueueIntegrityR1Test.kt:111-148` loops over media type names without invoking `OfflineFirstSyncRepository.updateLinkedEntitySyncStatus()` or `HttpSyncApiClient` (`MockWebServer`).
4. **No L1 Room DAO return-count test:** No SQLite test verifies `updateUploadStatus()` returns `0` for `UPLOADED` rows with valid `remote_file_ref` and `1` for `NULL`/blank/`FAILED` rows across `visit_photos`, `attachments`, and `followup_photos`.
5. **No R1-A SQLite starvation test:** `60 FAILED (retry_count = 5) + 5 PENDING_UPLOAD` has never executed against Room `getActionableItemsOnce(limit = 50, maxRetries = 5)`.
6. **No R1-D `WorkManager` test:** `SyncWorker.doWork()` (`Result.success()` vs `Result.retry()`) has not been executed with `work-testing`.
7. **No Compose UI test:** `SyncCenterScreen` filter chips (`RETRYABLE_FAILED`, `PERMANENTLY_FAILED`), confirmation dialogs, and empty filtered card state are untested at runtime.
8. **No compile/KSP/lint gate:** `compileDebugKotlin`, `compileReleaseKotlin`, `testDebugUnitTest`, and `lintDebug` remain unexecuted.
