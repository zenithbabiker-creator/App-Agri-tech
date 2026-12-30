# App-Agri-tech — Android Phase 1.7 Audit Completion Report

- **Document:** `docs/reference/ANDROID_API_AUDIT_COMPLETION_REPORT.md`
- **Detailed Companion Audit:** `docs/reference/ANDROID_API_AUDIT.md`
- **Target:** Employee Android project workspace ONLY (`SYSTEM A`)
- **Mode:** `READ-ONLY SOURCE AUDIT + DOCUMENTATION OUTPUT`
- **Backend B0 Reference Commit:** `30dac24a19f7a7bcfb3ca2135088b8e5f3792a0f`
- **Backend Approval Claimed:** **NO**
- **Dashboard Approval Claimed:** **NO**
- **Final Verdict:** **`PARTIALLY COMPLETE — EVIDENCE MISSING`**

---

## 1. Verdict Rationale

| Verdict Option | Selected? | Reason |
| --- | --- | --- |
| `COMPLETE — CURRENT SOURCE AUDIT VERIFIED` | No | Missing `.git` history to prove byte-for-byte identity with commit `30dac24a19f7a7bcfb3ca2135088b8e5f3792a0f`, missing exported Room schema `5.json`, missing historical schemas `1.json`–`4.json`, and missing CI run `51591189816` artifacts (`ci-report.json`, `TEST-*.xml`, `lint-results-debug.xml`). |
| **`PARTIALLY COMPLETE — EVIDENCE MISSING`** | **YES** | The complete Android Kotlin source tree (`94` main `.kt` files + `13` unit test `.kt` files / `49` `@Test` methods) **was** directly audited read-only with exact paths, line numbers, schemas, payloads, headers, and sync behaviors documented in `ANDROID_API_AUDIT.md`. However, external/build/Git artifacts listed above remain missing from this workspace. |
| `BLOCKED — CURRENT SOURCE BASELINE UNAVAILABLE` | No | Full current Android source code is present and readable in this workspace. |

---

## 2. Comparison Against B0 Reference (`30dac24a19f7a7bcfb3ca2135088b8e5f3792a0f`)

> **Caveat:** Because no `.git` directory exists in this workspace, `git diff 30dac24a19f7a7bcfb3ca2135088b8e5f3792a0f..HEAD` could **not** be executed. The comparison below distinguishes verified current workspace code against previously documented Phase 1 / B0 baseline findings.

### A. Fixed Issues (Confirmed Present in Current Source)
1. **`FarmEntityMapper.kt:57` compile fix:** `locationCapturedAtEpochMs = locationCapturedAt,` (matches `FarmEntity.kt:58`, `FarmModels.kt:24`, `VisitEntityMapper.kt:84`), with regression test in `FarmEntityMapperTest.kt`.
2. **Compose icon dependency group (`android/gradle/libs.versions.toml:36`):** Fixed to `androidx.compose.material:material-icons-extended` (previously failed CI resolution as `androidx.compose.material.icons`).
3. **Media upload SHA-256 integrity (`OfflineFirstSyncRepository.kt:438-461`, `SyncApiClient.kt:220-223`):** `X-Content-SHA256` computes SHA-256 on the actual uploaded file bytes (compressed JPEG when present) while passing `originalSha256Checksum` via `X-Original-SHA256`.
4. **Query parameter URL encoding (`SyncApiClient.kt:262`):** `installationId` encoded with `URLEncoder.encode(..., "UTF-8")`.
5. **CI workflow hardening (`.github/workflows/android.yml`):** Pre-installed Android SDK detection, `lintDebug` step, Room schema upload path, and zero-test gate.
6. **Unit test constructor alignment:** `CsvAndFilterTest.kt` and `FarmGeoJsonExporterTest.kt` updated to match current domain models.

### B. New Issues Discovered by This Phase 1.7 Deep Source Audit
1. **Media metadata dropped on upload (`OfflineFirstSyncRepository.kt:364-412`):** `VisitPhotoSyncPayload`, `AttachmentSyncPayload`, and `FollowUpPhotoSyncPayload` are serialized into `sync_queue.payload_json` but **never sent** by `HttpSyncApiClient.uploadMediaFile()`. Fields such as `slotType`, `farmId`, `visitId`, `capturedAtEpochMs`, GPS coordinates, `notes`, `capturedBy`, `requestId`, `treatmentId`, `followUpId`, and `isActive` do not reach the Backend.
2. **Soft-deleted visit photo remains queued (`OfflineFirstVisitRepository.kt:386-430`, `OfflineFirstSyncRepository.kt:364-379`):** `deleteLocalPhotoBeforeUpload()` sets `isActive = false` without cancelling its `sync_queue` entry, and the sync worker does not check `isActive` before uploading.
3. **Permanently-failed queue rows can starve `LIMIT 50` (`AuditAndSyncDao.kt:74-82`, `OfflineFirstSyncRepository.kt:168-173`):** Rows with `sync_status = 'FAILED'` and `retry_count >= 5` are still fetched in the oldest-50 query and skipped only in memory.
4. **Orphaned pull records silently dropped while advancing `since` (`OfflineFirstSyncRepository.kt:295-329`):** Server DTOs referencing a missing local `farmId` or `visitId` are silently ignored without logging or metrics, yet `lastServerPullAtEpochMs` still advances to `serverTimeEpochMs`.
5. **Pull failures omitted from `SyncRunReport.failedCount` (`OfflineFirstSyncRepository.kt:338-354`, `SyncWorker.kt:42-46`):** `SyncWorker` returns `Result.success()` even when `pullExpertReviews` fails if pushes had zero failures.
6. **Unused `SyncPolicy.computeBackoffMinutes()` (`SyncModels.kt:92-95`):** Tested in `SyncPolicyTest.kt`, never invoked by `OfflineFirstSyncRepository` or `SyncWorker`.
7. **`AffectedAreaEntity.visit_id` missing FK constraint (`SpatialEntities.kt:88-116`):** Indexed column with no `ForeignKey` to `visits(visit_id)` (unlike `visit_symptoms`, `visit_photos`, `diagnoses`, `expert_reviews`, `review_requests`, `attachments`, `treatments`).
8. **No `sync_queue` coalescing on rapid edits:** Each save inserts a new `queueId` (UUID v7), ordered `created_at ASC`.
9. **Unused `"REVIEW_REQUEST"` branch (`OfflineFirstSyncRepository.kt:523`):** Repositories emit `"REVIEW_REQUEST_RESPONSE"`, never `"REVIEW_REQUEST"`.
10. **Inconsistent `audit_log.entity_id` convention:** `ATTACHMENT` (`OfflineFirstReviewRepository.kt:235`) and `DELETE_LOCAL_PHOTO_BEFORE_UPLOAD` (`OfflineFirstVisitRepository.kt:415`) store `farmId` rather than the child entity PK.

### C. Unchanged Issues (Confirmed Still Open)
1. **Authentication & Authorization absent:** No login flow, token storage, `Authorization: Bearer` header, token refresh, or encrypted credential store; only unauthenticated `X-Installation-Id` (UUID v4).
2. **`401`/`403` mapped to `PermanentError` (`SyncModels.kt:77-80`, `SyncPolicyTest.kt:58-59`):** Halts auto-retry (`retryCount = 5`) on push/upload; throws generically on pull.
3. **`API_CONTRACT.md` drift:** Lists `operation=CREATE|UPDATE|RESPOND` instead of the `14` emitted entity-specific operation strings; omits `X-Original-SHA256`; omits pull pagination and auth/error schemas.
4. **Pull pagination absent:** Only `since` epoch-ms watermark exists (no `cursor`, `limit`, `hasMore`, or tie-breaker).
5. **Stale `POOR_APPROXIMATE` comment:** `.github/workflows/android.yml:507` (canonical code value is **`WEAK_APPROXIMATE`** in `FieldEnums.kt:6`, `SpatialModels.kt:142`, `SpatialContractTest.kt:22`).
6. **Room migration test coverage missing:** No `androidTest/` directory or `MigrationTestHelper` tests (`room-testing` is scoped to `testImplementation` only at `android/app/build.gradle.kts:91`).
7. **Release signing & shrinking absent:** No `signingConfigs` block and `isMinifyEnabled = false` in `android/app/build.gradle.kts:23-31`.
8. **Gradle wrapper executables missing:** `android/gradlew`, `android/gradlew.bat`, and `android/gradle/wrapper/gradle-wrapper.jar` absent locally.

### D. Unverified Issues (Evidence Missing in Workspace)
1. Byte-for-byte identity between current workspace files and Git commit `30dac24a19f7a7bcfb3ca2135088b8e5f3792a0f` (no `.git`).
2. Exported Room schema `android/app/schemas/.../AppDatabase/5.json` and historical schemas `1.json`–`4.json` (no `android/app/schemas/` directory; no JDK/Gradle/SDK to generate).
3. GitHub Actions run `51591189816` artifacts (`ci-report.json`, `ci-report.md`, `13` `TEST-*.xml` files, `lint-results-debug.xml`, APK/AAB metadata & binaries).
4. Runtime execution of the `49` static unit tests in this workspace (no JDK 17 / Gradle / Android SDK).

---

## 3. Strict Restrictions Compliance Checklist
- Application source code modified? **NO**
- API implementation modified? **NO**
- Room entities or migrations modified? **NO**
- Gradle or dependencies modified? **NO**
- `android/docs/API_CONTRACT.md` modified? **NO**
- Authentication implemented? **NO**
- Pagination implemented? **NO**
- Committed or pushed to Git? **NO**
- Room schema JSON fabricated? **NO**
- Backend or Dashboard approval claimed? **NO**
- Files created in Phase 1.7:
  1. `docs/reference/ANDROID_API_AUDIT.md`
  2. `docs/reference/ANDROID_API_AUDIT_COMPLETION_REPORT.md`
