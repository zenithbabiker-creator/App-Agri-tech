# Android Phase 1.8.3.4 — R1 Polish Test Report

- **Path:** `docs/reference/ANDROID_PHASE_1_8_3_4_R1_POLISH_TEST_REPORT.md`
- **Test File Modified:** `android/app/src/test/java/sd/potato/ews/fieldapp/QueueIntegrityR1Test.kt` (`11` `@Test` methods total; **`60`** `@Test` methods across **`14`** test files in `android/app/src/test/`).
- **Dependencies Added:** **NONE** (uses only existing `junit:4.13.2` and `kotlinx-coroutines-test:1.9.0`).

---

## 1. Tests Added / Updated (Pure JVM — NOT Executed)

| # | Test Method | Issue(s) | What It Asserts | Status |
| --- | --- | --- | --- | --- |
| 1–4 | *(Existing Phase 1.8.3 tests)* | R1-A/B/D | `retry_count = 4/5` boundaries, manual confirmation rules, `shouldScheduleAutoRetry`, and `SyncQueueSummary` arithmetic. | **NOT EXECUTED (`BLOCKED`)** |
| 5 | `retryQueueItemResult_distinguishesRequeuedOutcomesAndRejections` *(updated)* | **M1, S5** | Domain contract only: distinguishes `Requeued(UPDATED)`, `Requeued(GUARDED_PROTECTED)`, `Requeued(MISSING)`, `Requeued(UNVERIFIED_NON_MEDIA)`, and all 4 rejection objects. Explicitly documented as **not** testing Room/repository execution. | **NOT EXECUTED (`BLOCKED`)** |
| 6 | `runCatchingPreservingCancellation_rethrowsCancellationAndCapturesRegularFailures` *(new)* | **S1** | Uses `runTest` to verify `CancellationException` is rethrown, `IllegalStateException` is captured as `Result.failure`, and normal returns are `Result.success`. | **NOT EXECUTED (`BLOCKED`)** |
| 7 | `classifyMediaStatusUpdateResult_separatesUpdatedGuardedAndMissingRows` *(new)* | **S3, S4** | Verifies `(1, true/false) -> UPDATED`, `(0, true) -> GUARDED_PROTECTED`, `(0, false) -> MISSING`, and `LinkedEntityUpdateCounts.record(...)` tallies all 4 outcomes independently. | **NOT EXECUTED (`BLOCKED`)** |
| 8 | `formatBulkRetryMessage_reportsZeroCleanAndMixedLinkedOutcomesAccurately` *(new)* | **S2, M2** | Verifies `SyncPolicy.formatBulkRetryMessage()` for `requeuedCount = 0`, clean `requeuedCount = 3`, and mixed `BulkRetryResult(4, guardedMediaCount = 1, missingLinkedCount = 2, unverifiedLinkedCount = 1)`. | **NOT EXECUTED (`BLOCKED`)** |
| 9 | `normalizeRemoteRef_rejectsNullBlankAndWhitespaceAndTrimsValid` *(preserved)* | **M3** | Rejects `null`, `""`, `"   "`, `"\t\n  "` and trims valid references. | **NOT EXECUTED (`BLOCKED`)** |
| 10 | `resolveRemoteFileRef_preservesExistingValidRefAgainstInvalidIncomingAcrossMediaTypes` *(preserved, comment clarified)* | **M3** | Tests pure `SyncPolicy.resolveRemoteFileRef()` and `VisitRules.canDeleteLocalPhoto()` (explicitly documented as helper-only, not Room wiring). | **NOT EXECUTED (`BLOCKED`)** |
| 11 | `syncQueueFilters_separatesRetryableAndPermanentlyFailedWithoutBreakingLegacyModes` *(preserved)* | **L2** | Verifies disjoint `RETRYABLE_FAILED` (`0, 4`) vs `PERMANENTLY_FAILED` (`5, 7`), `FAILED` union, and all 5 legacy modes. | **NOT EXECUTED (`BLOCKED`)** |

---

## 2. Tests Actually Executed vs. Blocked

### Executed Static Checks (Read-Only Commands)
| Command / Check | Exact Result |
| --- | --- |
| `grep -rnIE 'linkedEntityUpdated\|guardedMediaSkips' android/app/src/` | `NONE` (zero stale references). |
| `grep -rnIE 'runCatching' .../SyncCenterViewModel.kt` | Only `runCatchingPreservingCancellation` import (`:22`) and 3 call sites (`:108`, `:156`, `:227`). |
| `grep -rnIE 'LinkedEntityUpdateOutcome\|...\|runCatchingPreservingCancellation' android/app/src/` | All references consistent across `SyncModels.kt`, `SyncRepository.kt`, `OfflineFirstSyncRepository.kt`, `SyncCenterViewModel.kt`, and `QueueIntegrityR1Test.kt`. |
| `grep -n 'version =' .../AppDatabase.kt` | `71:    version = 5,` |
| Test file / `@Test` counts | `14` test files, `60` total `@Test`, `11` in `QueueIntegrityR1Test.kt`. |
| Toolchain presence checks (`java`, `javac`, `gradle`, `kotlinc`, `adb`, `sdkmanager`, `android/gradlew`) | All **`MISSING`**. |

### Blocked Build / Runtime Verification
- `:app:compileDebugKotlin`, `:app:compileReleaseKotlin`, `:app:testDebugUnitTest`, `:app:lintDebug`: **NOT ATTEMPTED / `BLOCKED`** (`java`, `javac`, `gradle`, `gradlew`, `kotlinc`, Android SDK 35 missing).
- Room/SQLite DAO & repository tests (`OfflineFirstSyncRepository.retryQueueItem()`, `retryAllFailedItemsDetailed()`, `runSyncOnce()` `Success` missing-row and `Conflict`/`Error` guarded-row paths, `60 FAILED + 5 PENDING_UPLOAD`, media `updateUploadStatus(): Int`): **BLOCKED** (`robolectric` and emulator/`androidTest` missing).
- `SyncCenterViewModel` end-to-end tests (`viewModelScope` cancellation + UI state assertions): **BLOCKED** (`AppPreferencesDataStore` requires Android `Context`/Robolectric or MockK).
- `HttpSyncApiClient` JSON parsing tests: **BLOCKED** (`mockwebserver` missing).
- `SyncWorker.doWork()` tests: **BLOCKED** (`work-testing` missing).
