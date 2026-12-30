# Android Phase 1.8.3.2 — R1 Material Defect Remediation Report

- **Path:** `docs/reference/ANDROID_PHASE_1_8_3_2_R1_DEFECT_REMEDIATION_REPORT.md`
- **Scope:** Remediation of material defects **M1**, **M2**, **M3** and gaps **L1**, **L2** identified by `docs/reference/ANDROID_PHASE_1_8_3_1_R1_POST_IMPLEMENTATION_AUDIT.md`.
- **Room Database Version:** **`5`** *(unchanged; no migration added)*.
- **Final Verdict:** **`PARTIALLY COMPLETE — Defects remediated in source, but operational verification remains blocked.`**

---

## 1. Exact Changed File Paths

| # | File Path | Defect(s) | Summary of Changes |
| --- | --- | --- | --- |
| 1 | `android/app/src/main/java/sd/potato/ews/fieldapp/domain/model/SyncModels.kt` | **M1, M3, L2** | Added `RetryQueueItemResult` sealed interface (`:42-48`); added `SyncPolicy.normalizeRemoteRef()` (`:124-126`) and `SyncPolicy.resolveRemoteFileRef()` (`:131-135`); added `RETRYABLE_FAILED` and `PERMANENTLY_FAILED` to `SyncQueueFilterMode` (`:146-154`) and `SyncQueueFilters.filter()` (`:156-179`). |
| 2 | `android/app/src/main/java/sd/potato/ews/fieldapp/domain/repository/SyncRepository.kt` | **M1, M2** | Changed `retryQueueItem(queueId, confirmPermanentOrConflict = false)` return type from `Unit` to `RetryQueueItemResult` (`:17-20`); changed `retryAllFailedItems()` return type from `Unit` to `Int` (`:22`). |
| 3 | `android/app/src/main/java/sd/potato/ews/fieldapp/data/remote/SyncApiClient.kt` | **M3** | Normalized parsed `remoteRef` via `SyncPolicy.normalizeRemoteRef(parsed?.remoteRef)` in both `pushEntity()` (`:171`) and `uploadMediaFile()` (`:242`). |
| 4 | `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/dao/VisitDao.kt` | **L1** | Changed guarded `updateUploadStatus()` return type from `Unit` to `Int` (`:140`). Existing R1-C SQL guard preserved unchanged. |
| 5 | `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/dao/ReviewDao.kt` | **L1** | Changed guarded `AttachmentDao.updateUploadStatus()` return type from `Unit` to `Int` (`:107`). Existing R1-C SQL guard preserved unchanged. |
| 6 | `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/dao/TreatmentDao.kt` | **L1** | Changed guarded `FollowUpPhotoDao.updateUploadStatus()` return type from `Unit` to `Int` (`:102`). Existing R1-C SQL guard preserved unchanged. |
| 7 | `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/OfflineFirstSyncRepository.kt` | **M1, M2, M3, L1** | Returned explicit `RetryQueueItemResult` outcomes inside `database.withTransaction` (`:116-155`); returned actual `updatedCount` from `resetRetryableFailedForRetry()` in `retryAllFailedItems()` (`:157-177`); changed `updateLinkedEntitySyncStatus()` to return `Int`, track blocked media status downgrades (`guardedMediaSkips`) in `runSyncOnce()` and surface them in `summaryMessage`, and replace `remoteRef ?: existing` with `SyncPolicy.resolveRemoteFileRef()` across `VISIT_PHOTO` (`:563`), `ATTACHMENT` (`:581`), and `FOLLOWUP_PHOTO` (`:599`). |
| 8 | `android/app/src/main/java/sd/potato/ews/fieldapp/ui/viewmodel/SyncCenterViewModel.kt` | **M1, M2** | Updated `retryItem()` (`:152-214`) to exhaustively handle `RetryQueueItemResult` and report success only on `Requeued` (noting when linked entity status remained unchanged); updated `retryAllFailed()` (`:216-240`) to execute the repository call directly and display the actual returned `Int` count (or an accurate zero-updated message). Both wrap repository calls in `runCatching`. |
| 9 | `android/app/src/test/java/sd/potato/ews/fieldapp/QueueIntegrityR1Test.kt` | **M1, M3, L2** | Added 4 new pure-JVM `@Test` methods (file total: `8` `@Test` methods; project total across `14` files: `57`). |

*(No edit required in `AppNavigation.kt` or `SyncCenterScreen.kt`: `SyncCenterViewModel.retryItem()` and `retryAllFailed()` keep their `Unit` signatures, and `SyncCenterScreen.kt:417` already iterates `SyncQueueFilterMode.entries` dynamically.)*

---

## 2. Method / Signature Changes

| Class / Interface | Previous Signature | New Signature |
| --- | --- | --- |
| `SyncModels.kt` | *(none)* | `sealed interface RetryQueueItemResult` (`Requeued(linkedEntityUpdated: Boolean = true)`, `NotFound`, `NotEligible`, `ConfirmationRequired`, `ConcurrentModification`) |
| `SyncPolicy` | *(none)* | `fun normalizeRemoteRef(rawRef: String?): String?` |
| `SyncPolicy` | *(none)* | `fun resolveRemoteFileRef(existingRef: String?, incomingRef: String?): String?` |
| `SyncQueueFilterMode` | `ALL`, `PENDING`, `FAILED`, `CONFLICT`, `UPLOADED` | Added `RETRYABLE_FAILED("قابلة للإعادة")`, `PERMANENTLY_FAILED("متوقفة نهائياً")` |
| `SyncRepository` & `OfflineFirstSyncRepository` | `suspend fun retryQueueItem(queueId: String, confirmPermanentOrConflict: Boolean = false)` | `suspend fun retryQueueItem(queueId: String, confirmPermanentOrConflict: Boolean = false): RetryQueueItemResult` |
| `SyncRepository` & `OfflineFirstSyncRepository` | `suspend fun retryAllFailedItems()` | `suspend fun retryAllFailedItems(): Int` |
| `VisitPhotoDao` | `suspend fun updateUploadStatus(photoId: String, status: SyncStatus, updatedAt: Long)` | `suspend fun updateUploadStatus(photoId: String, status: SyncStatus, updatedAt: Long): Int` |
| `AttachmentDao` | `suspend fun updateUploadStatus(attachmentId: String, status: SyncStatus, updatedAt: Long)` | `suspend fun updateUploadStatus(attachmentId: String, status: SyncStatus, updatedAt: Long): Int` |
| `FollowUpPhotoDao` | `suspend fun updateUploadStatus(photoId: String, status: SyncStatus, updatedAt: Long)` | `suspend fun updateUploadStatus(photoId: String, status: SyncStatus, updatedAt: Long): Int` |
| `OfflineFirstSyncRepository` (private) | `private suspend fun updateLinkedEntitySyncStatus(...): Unit` | `private suspend fun updateLinkedEntitySyncStatus(...): Int` |

---

## 3. Inspection of All `UPLOADED` Entity-Copy Update Paths (M3 Requirement 8)

All occurrences of `updatePhoto(`, `updateAttachment(`, `remoteRef ?:`, and `SyncStatus.UPLOADED` in `android/app/src/main/` were inspected via `grep`:

1. `OfflineFirstSyncRepository.kt` — `VISIT_PHOTO` (`UPLOADED`): updated to use `SyncPolicy.resolveRemoteFileRef(existingRef = photo.remoteFileRef, incomingRef = remoteRef)`.
2. `OfflineFirstSyncRepository.kt` — `ATTACHMENT` (`UPLOADED`): updated to use `SyncPolicy.resolveRemoteFileRef(existingRef = attachment.remoteFileRef, incomingRef = remoteRef)`.
3. `OfflineFirstSyncRepository.kt` — `FOLLOWUP_PHOTO` (`UPLOADED`): updated to use `SyncPolicy.resolveRemoteFileRef(existingRef = photo.remoteFileRef, incomingRef = remoteRef)`.
4. `OfflineFirstSyncRepository.kt` — `REVIEW_REQUEST_RESPONSE` (`UPLOADED`): `ReviewRequestEntity` has no `remoteFileRef` field.
5. `OfflineFirstVisitRepository.kt:330` (`capturePhoto` retake) and `:403` (`deleteLocalPhotoBeforeUpload`): only modify `isActive = false`, `updatedAt`, `updatedBy`; neither modifies `uploadStatus` or `remoteFileRef`, and deletion protection via `VisitRules.canDeleteLocalPhoto()` (`VisitModels.kt:129-133`) remains untouched.
6. Remaining `remoteRef ?:` matches in `android/app/src/`: **`NONE`**.

---

## 4. Defect Closure & Remaining Minor Items

| ID | Status | Notes |
| --- | --- | --- |
| **M1** | **Remediated in source** *(verification blocked)* | `RetryQueueItemResult` returned and exhaustively handled in `SyncCenterViewModel.retryItem()`. Missing, ineligible, unconfirmed, and concurrently modified rows set `statusMessage = null` and an explicit Arabic `errorMessage`. |
| **M2** | **Remediated in source** *(verification blocked)* | `retryAllFailedItems()` returns SQLite affected-row count `Int`; ViewModel displays the actual returned count or an accurate zero-updated message. SQL predicate `sync_status = 'FAILED' AND retry_count < :maxRetries` preserved. |
| **M3** | **Remediated in source** *(verification blocked)* | `SyncPolicy.normalizeRemoteRef()` rejects null/blank/whitespace at `SyncApiClient` parsing boundaries (`pushEntity`, `uploadMediaFile`), and `SyncPolicy.resolveRemoteFileRef()` preserves existing valid `remote_file_ref` values across all 3 media entity types. R1-C SQL guards and `VisitRules.canDeleteLocalPhoto()` preserved. |
| **L1** | **Remediated in source** *(verification blocked)* | All 3 guarded `updateUploadStatus()` methods return `Int`. `retryQueueItem()` surfaces `linkedEntityUpdated = linkedUpdated > 0`, and `runSyncOnce()` tracks blocked media status downgrades in `guardedMediaSkips` and appends a notice to `summaryMessage` when `> 0`. |
| **L2** | **Remediated in source** *(verification blocked)* | `SyncQueueFilterMode.RETRYABLE_FAILED` (`syncStatus == FAILED && retryCount < MAX_AUTO_RETRIES`) and `SyncQueueFilterMode.PERMANENTLY_FAILED` (`syncStatus == FAILED && retryCount >= MAX_AUTO_RETRIES`) are strictly disjoint and their union equals `FAILED`. All 5 legacy modes preserved. |
| **L3–L6** | **Unchanged (out of R1 material defect scope)** | `observePendingCount()` (`AuditAndSyncDao.kt:66-72`), unused `getFailedItemsOnce()` (`AuditAndSyncDao.kt:101-102`), repository-boundary-only confirmation check on `resetConfirmedItemForManualRetry` (`AuditAndSyncDao.kt:150`), and negative-input clamping on `shouldScheduleAutoRetry` (`SyncModels.kt:106-108`) were intentionally left unchanged to avoid scope creep. |
| **Minor note** | **Pre-existing pattern** | `SyncCenterViewModel.retryItem()` / `retryAllFailed()` follow `runSyncNow()` (`:105`) in using `runCatching` inside `viewModelScope.launch`; `CancellationException` rethrowing is not added here. |

---

## 5. Out-of-Scope Confirmation

- **Room database version:** Kept at **`5`** (`AppDatabase.kt:71`); no schema or migration changes.
- **No R2, R3, or R4–R8 changes** made (`OfflineFirstSpatialRepository.kt`, `OfflineFirstVisitRepository.kt`, pull reporting, `Retry-After`, `Atomic Claim`, `401`/`403` auth handling untouched).
- **No changes** to `API_CONTRACT.md`, Gradle build files, `libs.versions.toml`, `AndroidManifest.xml`, Backend, Dashboard, or prior Phase 1.8.3 / 1.8.3.1 reports.
- **No Firebase, Firestore, GCS, or external database dependencies** added. No packages installed.
