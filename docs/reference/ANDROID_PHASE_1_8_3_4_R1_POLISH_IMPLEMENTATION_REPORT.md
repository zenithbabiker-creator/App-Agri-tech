# Android Phase 1.8.3.4 — R1 Source-Level Polish Implementation Report

- **Path:** `docs/reference/ANDROID_PHASE_1_8_3_4_R1_POLISH_IMPLEMENTATION_REPORT.md`
- **Mode:** Authorized narrow implementation covering **S1–S5** only.
- **Room Database Version:** **`5`** (`AppDatabase.kt:71`; unchanged, no migrations).
- **Final Verdict:** **`PARTIALLY COMPLETE — source-level work completed or mostly completed, but runtime verification remains blocked.`**

---

## 1. Exact Modified Files

| # | File Path | Issue(s) | Summary of Changes |
| --- | --- | --- | --- |
| 1 | `android/app/src/main/java/sd/potato/ews/fieldapp/domain/model/SyncModels.kt` | **S1, S2, S3, S4, S5** | Added `LinkedEntityUpdateOutcome` enum (`UPDATED`, `GUARDED_PROTECTED`, `MISSING`, `UNVERIFIED_NON_MEDIA`), `LinkedEntityUpdateCounts`, `BulkRetryResult`, and pure suspend helper `runCatchingPreservingCancellation()`; changed `RetryQueueItemResult.Requeued` field from `linkedEntityUpdated: Boolean` to `linkedEntityUpdate: LinkedEntityUpdateOutcome`; added `SyncPolicy.classifyMediaStatusUpdateResult()` and `SyncPolicy.formatBulkRetryMessage()`. |
| 2 | `android/app/src/main/java/sd/potato/ews/fieldapp/domain/repository/SyncRepository.kt` | **S2** | Added backwards-compatible default method `retryAllFailedItemsDetailed(): BulkRetryResult` delegating to `retryAllFailedItems(): Int` (existing M2 contract preserved). |
| 3 | `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/OfflineFirstSyncRepository.kt` | **S2, S3, S4, S5** | Implemented `retryAllFailedItemsDetailed(): BulkRetryResult` and delegated `retryAllFailedItems()` to it; replaced `guardedMediaSkips` with `LinkedEntityUpdateCounts` across all `runSyncOnce()` branches **including `Success`**; changed `updateLinkedEntitySyncStatus()` to return `LinkedEntityUpdateOutcome` using existing `get*ByIdOnce` checks where available, `classifyMediaStatusUpdateResult()` for the 3 media DAOs, and `UNVERIFIED_NON_MEDIA` for the 3 DAOs lacking `get*ByIdOnce` (`FARM_BOUNDARY`, `AFFECTED_AREA`, `VISIT_SYMPTOM`). |
| 4 | `android/app/src/main/java/sd/potato/ews/fieldapp/ui/viewmodel/SyncCenterViewModel.kt` | **S1, S2, S4, S5** | Replaced all 3 `runCatching` calls (`runSyncNow :108`, `retryItem :156`, `retryAllFailed :227`) with `runCatchingPreservingCancellation`; updated `retryItem()` to report all 4 `LinkedEntityUpdateOutcome` variants distinctly; updated `retryAllFailed()` to call `retryAllFailedItemsDetailed()` and display `SyncPolicy.formatBulkRetryMessage(result)`. |
| 5 | `android/app/src/test/java/sd/potato/ews/fieldapp/QueueIntegrityR1Test.kt` | **S1–S5** | Updated M1 contract test for `LinkedEntityUpdateOutcome` and added 3 meaningful pure-JVM tests (`runCatchingPreservingCancellation`, `classifyMediaStatusUpdateResult` + `LinkedEntityUpdateCounts`, and `formatBulkRetryMessage`). Clarified helper-only scope comments. |

*(Zero unrelated DAOs, Gradle files, Manifest, `API_CONTRACT.md`, Backend, Dashboard, or R2–R8 files were modified.)*

---

## 2. Issue-by-Issue Resolution

- **S1 (`CancellationException` propagation):** `runCatchingPreservingCancellation()` (`SyncModels.kt:97-105`) rethrows `kotlin.coroutines.cancellation.CancellationException` and captures other `Throwable`s as `Result.failure`. All 3 `suspend` call sites in `SyncCenterViewModel.kt` (`:108`, `:156`, `:227`) now use it; zero bare `runCatching` calls remain in `SyncCenterViewModel.kt`.
- **S2 (Ignored linked-media update counts in `retryAllFailedItems()`):** `OfflineFirstSyncRepository.retryAllFailedItemsDetailed()` (`:164-192`) records every `LinkedEntityUpdateOutcome` returned by `updateLinkedEntitySyncStatus()` inside `database.withTransaction` and returns `BulkRetryResult(requeuedCount, guardedMediaCount, missingLinkedCount, unverifiedLinkedCount)`. `retryAllFailedItems(): Int` remains source-compatible by delegating to `.requeuedCount` (`:161`). `SyncCenterViewModel.retryAllFailed()` displays `SyncPolicy.formatBulkRetryMessage(result)`.
- **S3 (Zero-row result on `runSyncOnce()` `Success` branch):** `runSyncOnce()` now captures `linkedOutcome` on `SyncHttpOutcome.Success` as well (`OfflineFirstSyncRepository.kt:242-249`) and records it in `linkedCounts`, appending `"، لم يُعثر على X سجل مرتبط محلياً"` to `summaryMessage` when `missingCount > 0`.
- **S4 (`guardedMediaSkips` conflating missing vs. guard-protected rows):** Removed `guardedMediaSkips`. For `VISIT_PHOTO`, `ATTACHMENT`, and `FOLLOWUP_PHOTO` non-`UPLOADED` updates, `updateUploadStatus()` returns `Int`; when `rows == 0`, the repository checks `get*ByIdOnce(entityId) != null` inside the same transaction and classifies via `SyncPolicy.classifyMediaStatusUpdateResult()` (`UPDATED` vs `GUARDED_PROTECTED` vs `MISSING`). Missing rows are never reported as guard-protected uploaded rows.
- **S5 (Hardcoded `linkedEntityUpdated = 1` for non-media entities):** Existing `get*ByIdOnce` methods are now checked before updating `FARM`, `VISIT`, `TREATMENT`, `TREATMENT_FOLLOWUP`, `REVIEW_REQUEST`, and `REVIEW_REQUEST_RESPONSE` (`UPDATED` vs `MISSING`). For `FARM_BOUNDARY`, `AFFECTED_AREA`, and `VISIT_SYMPTOM` (whose DAOs lack `get*ByIdOnce` and return `Unit`), `updateLinkedEntitySyncStatus()` returns `UNVERIFIED_NON_MEDIA` instead of falsely claiming verified update.

---

## 3. Preserved Behaviors & Deferred Items

- **Preserved intact:** M1 (`RetryQueueItemResult`), M2 (exact SQLite `updatedCount` and zero-row message), M3 (`normalizeRemoteRef`, `resolveRemoteFileRef`, R1-C SQL guards, `VisitRules.canDeleteLocalPhoto`), L1 (media DAOs returning `Int`), L2 (`RETRYABLE_FAILED` and `PERMANENTLY_FAILED` disjoint filters), R1-A (`getActionableItemsOnce` starvation guard), and R1-D (`shouldScheduleAutoRetry`).
- **Deferred (unchanged / out of scope):**
  - Adding `get*ByIdOnce` or `Int` return types to `SpatialDao` (`FARM_BOUNDARY`, `AFFECTED_AREA`) and `VisitSymptomDao` (`VISIT_SYMPTOM`) — deferred to avoid unrelated DAO refactoring (reported honestly as `UNVERIFIED_NON_MEDIA`).
  - Pre-existing low-priority items **L3–L6** (`observePendingCount()`, unused `getFailedItemsOnce()`, repository-only confirmation check on `resetConfirmedItemForManualRetry`, negative-input clamping on `shouldScheduleAutoRetry`).
  - Pre-existing `runCatching` wrappers around blocking `HttpURLConnection` I/O in `SyncApiClient.kt:147, 210, 260`.
  - All R2–R8 work and backend contract topics.

---

## 4. Remaining Risks

- **Unverified compilation/runtime risk:** Because JDK 17, Gradle 8.9/`gradlew`, `kotlinc`, and Android SDK 35 are absent, no compiler, Room KSP processor, lint, or runtime test has verified these changes.
- **No `SyncRunReport` schema change:** `missingCount` and `guardedProtectedCount` are surfaced through `summaryMessage` and `BulkRetryResult` without altering `SyncRunReport`.
