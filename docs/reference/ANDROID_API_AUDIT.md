# App-Agri-tech — Android API & Persistence Source Audit (Phase 1.7)

- **Document:** `docs/reference/ANDROID_API_AUDIT.md`
- **Project:** `App-Agri-tech` (`SYSTEM A` — Employee Android Field Representative App ONLY)
- **Mode:** `READ-ONLY SOURCE AUDIT + DOCUMENTATION OUTPUT`
- **Purpose:** Authoritative source-code evidence for Central Backend (`SYSTEM B`) contract reconciliation following Backend B1.2 documentation review.
- **Reference Commit Cited by Backend B0:** `30dac24a19f7a7bcfb3ca2135088b8e5f3792a0f` *(NOT independently verifiable locally — no `.git` directory exists in this workspace)*
- **Approval Claims:** This document claims **NO** Backend approval and **NO** Dashboard approval.

---

## 1. Current Source Baseline

### 1.1 Application & Toolchain Metadata (Verified Locally)
| Property | Verified Value | Source Path & Line |
| --- | --- | --- |
| `namespace` / `applicationId` | `sd.potato.ews.fieldapp` | `android/app/build.gradle.kts:10,14` |
| `versionName` | `0.6.0-phase6` | `android/app/build.gradle.kts:18` |
| `versionCode` | `6` | `android/app/build.gradle.kts:17` |
| `minSdk` / `targetSdk` / `compileSdk` | `26` / `35` / `35` | `android/app/build.gradle.kts:11,15-16` |
| Java / Kotlin JVM Target | `17` | `android/app/build.gradle.kts:34-35,39` |
| AGP / Kotlin / KSP | `8.7.3` / `2.0.21` / `2.0.21-1.0.28` | `android/gradle/libs.versions.toml:2-4` |
| Gradle Wrapper Config | `8.9` (`gradle-wrapper.properties` only; `gradlew`, `gradlew.bat`, `gradle-wrapper.jar` missing) | `android/gradle/wrapper/gradle-wrapper.properties` |
| Room / WorkManager / CameraX | `2.6.1` / `2.10.0` / `1.4.1` | `android/gradle/libs.versions.toml:10,14-15` |
| `kotlinx-serialization-json` | `1.7.3` | `android/gradle/libs.versions.toml:13` |
| Release `isMinifyEnabled` | `false` (no `signingConfigs` block) | `android/app/build.gradle.kts:23-31` |
| Kotlin Source File Counts | `94` main `.kt` files, `13` unit test `.kt` files (`49` `@Test` methods), `0` `androidTest` files | `android/app/src/` |
| Git Connection | **Unavailable** (`NO .git` directory) | Workspace root |
| Changes After B0 Commit? | **UNVERIFIABLE** byte-for-byte against `30dac24a19f7a7bcfb3ca2135088b8e5f3792a0f` because `.git` is absent | See Section 5 |

### 1.2 Relevant Kotlin Source Paths
- **Networking / Sync Client:** `android/app/src/main/java/sd/potato/ews/fieldapp/data/remote/SyncApiClient.kt`
- **Sync Engine & Worker:**
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/OfflineFirstSyncRepository.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/SyncWorker.kt`
- **Sync Policy & Models:** `android/app/src/main/java/sd/potato/ews/fieldapp/domain/model/SyncModels.kt`
- **Local Preferences / Device ID:** `android/app/src/main/java/sd/potato/ews/fieldapp/core/datastore/AppPreferencesDataStore.kt`
- **Repositories (Write + `sync_queue` Producers):**
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/repository/OfflineFirstFarmRepository.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/repository/OfflineFirstSpatialRepository.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/repository/OfflineFirstVisitRepository.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/repository/OfflineFirstReviewRepository.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/repository/OfflineFirstTreatmentRepository.kt`
- **Mappers & `*SyncPayload` DTOs:**
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/mapper/FarmEntityMapper.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/mapper/SpatialEntityMapper.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/mapper/VisitEntityMapper.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/mapper/ReviewEntityMapper.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/mapper/TreatmentEntityMapper.kt`
- **Room Database, Migrations, Entities, DAOs, Converters:**
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/AppDatabase.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/DatabaseMigrations.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/converter/RoomTypeConverters.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/entity/*.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/dao/*.kt`
- **Domain Enums & Spatial Policy:**
  - `android/app/src/main/java/sd/potato/ews/fieldapp/domain/model/FieldEnums.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/domain/model/SpatialModels.kt`
- **API Contract Doc (Unmodified):** `android/docs/API_CONTRACT.md`

---

## 2. Room Database & Entity Relationship Baseline (v5)

### 2.1 Database Configuration (`AppDatabase.kt:52-119`)
- **Database name:** `sudan_potato_ews_field.db`
- **Version:** `5`
- **`exportSchema`:** `true` (KSP arg `room.schemaLocation = "$projectDir/schemas"` in `android/app/build.gradle.kts:55`)
- **Journal mode:** `JournalMode.WRITE_AHEAD_LOGGING`
- **Registered migrations:** `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`, `MIGRATION_4_5` (`DatabaseMigrations.kt`)
- **Destructive fallback:** **None** (`fallbackToDestructiveMigration` absent across `android/`)
- **Total entities / tables:** **`16`** (`16` DAOs)

### 2.2 Entities, Primary Keys & Foreign Key Relationships
| # | Table | Entity Class | Version | Primary Key | Foreign Keys (`ON DELETE`) | Notable Notes |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `farms` | `FarmEntity` | v1 | `farm_id` | None | Root aggregate; `short_code` indexed |
| 2 | `devices` | `DeviceEntity` | v1 | `installation_id` | None | Local device profile |
| 3 | `audit_log` | `AuditLogEntity` | v1 | `audit_id` | None | Composite index `(entity_type, entity_id)` |
| 4 | `sync_queue` | `SyncQueueEntity` | v1 | `queue_id` | None | Composite index `(entity_type, entity_id)`, `sync_status`, `created_at` |
| 5 | `farm_boundaries` | `FarmBoundaryEntity` | v2 | `boundary_id` | `farm_id → farms(farm_id)` (`RESTRICT`) | GeoJSON `[lon, lat]`, `is_current` |
| 6 | `affected_areas` | `AffectedAreaEntity` | v2 | `area_id` | `farm_id → farms(farm_id)` (`RESTRICT`) | **Finding:** nullable `visit_id` is **indexed** (`SpatialEntities.kt:100`) but has **NO `ForeignKey` constraint** to `visits` |
| 7 | `visits` | `VisitEntity` | v3 | `visit_id` | `farm_id → farms(farm_id)` (`RESTRICT`) | Includes `expert_review_status` |
| 8 | `visit_symptoms` | `VisitSymptomEntity` | v3 | `symptom_id` | `farm_id → farms`, `visit_id → visits` (`RESTRICT`) | Structured observations |
| 9 | `visit_photos` | `VisitPhotoEntity` | v3 | `photo_id` | `farm_id → farms`, `visit_id → visits` (`RESTRICT`) | `upload_status`, `remote_file_ref`, `is_active`, `sha256_checksum` |
| 10 | `diagnoses` | `DiagnosisEntity` | v4 | `diagnosis_id` | `farm_id → farms`, `visit_id → visits` (`RESTRICT`) | Read-only for Field Rep UI; written only by `upsertFromServerSync` (`ReviewDao.kt:31`) |
| 11 | `expert_reviews` | `ExpertReviewEntity` | v4 | `review_id` | `farm_id → farms`, `visit_id → visits` (`RESTRICT`) | Read-only for Field Rep UI; written only by `upsertFromServerSync` (`ReviewDao.kt:46`) |
| 12 | `review_requests` | `ReviewRequestEntity` | v4 | `request_id` | `farm_id → farms`, `visit_id → visits` (`RESTRICT`) | Pulled from server; rep can submit response |
| 13 | `attachments` | `AttachmentEntity` | v4 | `attachment_id` | `farm_id → farms`, `visit_id → visits`, nullable `request_id → review_requests` (`RESTRICT`) | `mime_type`, `upload_status`, `remote_file_ref` |
| 14 | `treatments` | `TreatmentEntity` | v5 | `treatment_id` | `farm_id → farms`, nullable `visit_id → visits`, nullable `diagnosis_id → diagnoses` (`RESTRICT`) | `cost_sdg`, `planned_at`, `applied_at` |
| 15 | `treatment_followups` | `TreatmentFollowUpEntity` | v5 | `followup_id` | `farm_id → farms`, `treatment_id → treatments` (`RESTRICT`) | `next_followup_due_at`, `outcome` |
| 16 | `followup_photos` | `FollowUpPhotoEntity` | v5 | `photo_id` | `farm_id → farms`, `treatment_id → treatments`, `followup_id → treatment_followups` (`RESTRICT`) | `upload_status`, `remote_file_ref` |

### 2.3 Exported Room Schema Version 5 Status
- **Does `android/app/schemas/.../5.json` exist in this workspace?** **NO (`SCHEMAS_DIR=MISSING`).**
- **Historical schemas `1.json`–`4.json`:** **NO (missing).**
- **Exact Reason:** `android/app/schemas/` is generated at compile time by KSP (`room.schemaLocation`). This container has no JDK 17, Gradle, or Android SDK, and the exported `5.json` from GitHub Actions run `51591189816` was not committed or attached to this workspace. **No schema JSON was fabricated.**

---

## 3. Detailed API & Sync Implementation Audit

### 3.1 Authentication & Token Handling
- **Login flow:** **NOT IMPLEMENTED.** Zero login screen, ViewModel, repository method, or auth endpoint.
- **Token storage:** **NOT IMPLEMENTED.** `AppPreferencesDataStore.kt:40-49` stores only `installation_id`, `representative_name`, `default_state`, `user_role`, `api_base_url`, `auto_sync_enabled`, `last_sync_at_epoch_ms`, and `last_server_pull_at_epoch_ms` in standard unencrypted DataStore Preferences (`al_mandoob_preferences`). No Android Keystore or encrypted storage is used.
- **Bearer token injection:** **NOT IMPLEMENTED.** `HttpSyncApiClient` sends **zero** `Authorization` headers on any of the three endpoints (`SyncApiClient.kt:153-156`, `:214-223`, `:273-274`). Only unauthenticated `X-Installation-Id` (client-generated UUID v4) is transmitted.
- **Token refresh:** **NOT IMPLEMENTED.** Zero refresh token fields, interceptors, or `/auth/refresh` calls.
- **Transport security:** `SyncPolicy.validateServerBaseUrl()` (`SyncModels.kt:45-60`) enforces `https://` for remote URLs; `http://` is allowed only for `localhost`, `127.0.0.1`, and `10.0.2.2`. `AndroidManifest.xml:18` sets `android:allowBackup="false"` and `data_extraction_rules.xml` excludes `database`, `file`, and `sharedpref`.
- **RBAC:** Local UI policy only (`RolePermissionPolicy` in `ReviewModels.kt:97`; `saveOperatorProfile()` forces `UserRole.FIELD_REPRESENTATIVE`). No server-verified identity or authorization exists.

### 3.2 Complete Inventory of Emitted Sync Operations (`14` Total)
Every repository enqueues `SyncQueueEntity` inside `database.withTransaction` with `queueId = UuidGenerator.generateUuidV7(now)`, `syncStatus = SyncStatus.PENDING_UPLOAD`, `retryCount = 0`, `lastError = null`.

| Entity Type | Emitted `operation` | Transport Route | Payload Class (`payloadJson`) | Producer Path & Line |
| --- | --- | --- | --- | --- |
| `FARM` | `CREATE_FARM` / `UPDATE_FARM` | `POST /api/v1/field/sync/push` | `FarmSyncPayload` | `OfflineFirstFarmRepository.kt:198,221` |
| `FARM_BOUNDARY` | `CREATE_FARM_BOUNDARY` | `POST /api/v1/field/sync/push` | `FarmBoundarySyncPayload` | `OfflineFirstSpatialRepository.kt:169` |
| `AFFECTED_AREA` | `CREATE_AFFECTED_AREA` | `POST /api/v1/field/sync/push` | `AffectedAreaSyncPayload` | `OfflineFirstSpatialRepository.kt:257` |
| `VISIT` | `CREATE_VISIT` / `UPDATE_VISIT` | `POST /api/v1/field/sync/push` | `VisitSyncPayload` | `OfflineFirstVisitRepository.kt:166,188` |
| `VISIT_SYMPTOM` | `CREATE_VISIT_SYMPTOM` | `POST /api/v1/field/sync/push` | `VisitSymptomSyncPayload` | `OfflineFirstVisitRepository.kt:259` |
| `VISIT_PHOTO` | `UPLOAD_VISIT_PHOTO` | `POST /api/v1/field/media/upload` | `VisitPhotoSyncPayload` *(NOT sent on wire!)* | `OfflineFirstVisitRepository.kt:368` |
| `REVIEW_REQUEST_RESPONSE` | `SUBMIT_REVIEW_REQUEST_RESPONSE` | `POST /api/v1/field/sync/push` | `ReviewRequestResponseSyncPayload` | `OfflineFirstReviewRepository.kt:156` |
| `ATTACHMENT` | `UPLOAD_REQUEST_ATTACHMENT` | `POST /api/v1/field/media/upload` | `AttachmentSyncPayload` *(NOT sent on wire!)* | `OfflineFirstReviewRepository.kt:253` |
| `TREATMENT` | `CREATE_TREATMENT` / `UPDATE_TREATMENT` | `POST /api/v1/field/sync/push` | `TreatmentSyncPayload` | `OfflineFirstTreatmentRepository.kt:159,181` |
| `TREATMENT_FOLLOWUP` | `CREATE_TREATMENT_FOLLOWUP` | `POST /api/v1/field/sync/push` | `TreatmentFollowUpSyncPayload` | `OfflineFirstTreatmentRepository.kt:263` |
| `FOLLOWUP_PHOTO` | `UPLOAD_FOLLOWUP_PHOTO` | `POST /api/v1/field/media/upload` | `FollowUpPhotoSyncPayload` *(NOT sent on wire!)* | `OfflineFirstTreatmentRepository.kt:349` |

**Contract Drift:** `android/docs/API_CONTRACT.md:23` states `"operation": "CREATE | UPDATE | RESPOND"`, whereas the actual codebase emits the **14 entity-specific operation names** above. Additionally, `OfflineFirstSyncRepository.kt:523` contains an unused `"REVIEW_REQUEST"` branch in `updateLinkedEntitySyncStatus`. No `DELETE_*` operation exists for any entity.

### 3.3 `SyncPushEnvelope` Serialization (`SyncApiClient.kt:14-23,127-130,159`)
Serialized via `kotlinx.serialization.json.Json { encodeDefaults = true; ignoreUnknownKeys = true }`:
```json
{
  "queueId": "String (UUID v7, also sent as Idempotency-Key)",
  "entityType": "String",
  "entityId": "String (immutable entity UUID v7)",
  "operation": "String (one of 14 emitted operation strings)",
  "installationId": "String (UUID v4, also sent as X-Installation-Id)",
  "payloadJson": "String (double-encoded JSON string from *SyncPayload)",
  "sentAtEpochMs": "Long (epoch ms when queued item is dispatched)"
}
```
- **Headers on `POST /api/v1/field/sync/push`:** `Content-Type: application/json; charset=UTF-8`, `Accept: application/json`, `Idempotency-Key: <queueId>`, `X-Installation-Id: <installationId>`.
- **Expected response (`SyncPushResponseDto`, `SyncApiClient.kt:26-30`):** `{ accepted: Boolean = true, remoteRef: String? = null, message: String? = null }`.

### 3.4 Exact `*SyncPayload` Field Inventory (All 11 Classes in `data/mapper/*`)
- **`FarmSyncPayload`:** `farmId`, `shortCode`, `farmNameOrCode`, `farmerNameOrIdentifier?`, `state`, `locality`, `areaName`, `latitude?`, `longitude?`, `gpsAccuracyMeters?`, `locationQuality?`, `locationCapturedAtEpochMs?`, `registeredAtEpochMs`, `registeredByName`, `farmAreaHectares?`, `boundaryGeoJson?`, `boundarySource?`, `boundaryQuality?`, `plantingDateEpochMs?`, `plantingDatePrecision?`, `plantingDateSource?`, `cropType`, `potatoVariety?`, `notes?`, `diagnosisSummaryStatus`, `installationId`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
- **`FarmBoundarySyncPayload`:** `boundaryId`, `farmId`, `label?`, `geometryType`, `geometryGeoJson`, `centroidLat`, `centroidLon`, `computedAreaHectares?`, `source`, `quality`, `notes?`, `isCurrent`, `installationId`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
- **`AffectedAreaSyncPayload`:** `areaId`, `farmId`, `visitId?`, `areaType`, `geometryType`, `geometryGeoJson`, `centroidLat`, `centroidLon`, `computedAreaHectares?`, `drawingQuality`, `description?`, `notes?`, `recordedAtEpochMs`, `installationId`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
- **`VisitSyncPayload`:** `visitId`, `farmId`, `visitedAtEpochMs`, `recordedByName`, `latitude?`, `longitude?`, `gpsAccuracyMeters?`, `locationQuality?`, `locationCapturedAtEpochMs?`, `growthStage`, `symptomStatus`, `symptomSeverity?`, `firstSymptomObservedAtEpochMs?`, `notes?`, `expertReviewStatus`, `installationId`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
- **`VisitSymptomSyncPayload`:** `symptomId`, `farmId`, `visitId`, `category`, `description`, `affectedPart?`, `notes?`, `installationId`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
- **`VisitPhotoSyncPayload`** *(stored in `sync_queue`, NOT sent by `uploadMediaFile`)*: `photoId`, `farmId`, `visitId`, `slotType`, `fileSizeBytes`, `sha256Checksum`, `capturedAtEpochMs`, `latitude?`, `longitude?`, `gpsAccuracyMeters?`, `notes?`, `capturedBy`, `uploadStatus`, `remoteFileRef?`, `isActive`, `installationId`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
- **`ReviewRequestResponseSyncPayload`:** `requestId`, `requestNumber`, `farmId`, `visitId`, `status`, `repResponseText`, `respondedAtEpochMs`, `respondedBy`, `installationId`, `updatedAtEpochMs`, `updatedBy`.
- **`AttachmentSyncPayload`** *(stored in `sync_queue`, NOT sent by `uploadMediaFile`)*: `attachmentId`, `farmId`, `visitId`, `requestId?`, `fileSizeBytes`, `sha256Checksum`, `mimeType`, `notes?`, `capturedAtEpochMs`, `capturedBy`, `uploadStatus`, `remoteFileRef?`, `installationId`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
- **`TreatmentSyncPayload`:** `treatmentId`, `farmId`, `visitId?`, `diagnosisId?`, `treatmentType`, `status`, `source`, `productName?`, `activeIngredient?`, `dosage?`, `dosageUnit?`, `applicationMethod?`, `waterVolumeLiters?`, `targetAreaDescription?`, `appliedByName?`, `costSdg?`, `weatherCondition?`, `plannedAtEpochMs?`, `appliedAtEpochMs?`, `notes?`, `installationId`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
- **`TreatmentFollowUpSyncPayload`:** `followUpId`, `farmId`, `treatmentId`, `followedUpAtEpochMs`, `outcome`, `symptomStatusAfter`, `symptomSeverityAfter?`, `observations`, `sideEffectsObserved?`, `nextFollowUpDueAtEpochMs?`, `recordedByName`, `installationId`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
- **`FollowUpPhotoSyncPayload`** *(stored in `sync_queue`, NOT sent by `uploadMediaFile`)*: `photoId`, `farmId`, `treatmentId`, `followUpId`, `fileSizeBytes`, `sha256Checksum`, `notes?`, `capturedAtEpochMs`, `capturedBy`, `uploadStatus`, `remoteFileRef?`, `installationId`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.

### 3.5 Media Upload Headers & Metadata Gap (`SyncApiClient.kt:183-250`, `OfflineFirstSyncRepository.kt:364-461`)
- **Endpoint:** `POST /api/v1/field/media/upload`
- **File chosen:** `compressedFilePath` if non-blank, exists, and `length() > 0`; otherwise `localFilePath`.
- **Body:** Raw streaming binary file bytes (`setFixedLengthStreamingMode(file.length())`, `16 KB` buffer, `60s` read timeout).
- **Headers actually sent:**
  - `Content-Type: <mimeType>` (defaults to `"image/jpeg"`; `ATTACHMENT` passes `attachment.mimeType`)
  - `Accept: application/json`
  - `Idempotency-Key: <queueId>`
  - `X-Installation-Id: <installationId>`
  - `X-Entity-Type: VISIT_PHOTO | ATTACHMENT | FOLLOWUP_PHOTO`
  - `X-Entity-Id: <photoId | attachmentId>`
  - `X-Content-SHA256: <hex SHA-256 computed on the actual uploaded file bytes>` (`resolveUploadSha256`)
  - `X-Original-SHA256: <original photo/attachment sha256Checksum>` *(sent when non-blank; **undocumented** in `API_CONTRACT.md`)*
- **CRITICAL METADATA GAP:** `item.payloadJson` is **NEVER transmitted** for `VISIT_PHOTO`, `ATTACHMENT`, or `FOLLOWUP_PHOTO`. Therefore `farmId`, `visitId`, `slotType`, `capturedAtEpochMs`, `latitude`, `longitude`, `gpsAccuracyMeters`, `notes`, `capturedBy`, `requestId`, `treatmentId`, `followUpId`, and `isActive` do **not** reach the Backend via `uploadMediaFile`.
- **SOFT-DELETE QUEUE GAP:** `OfflineFirstVisitRepository.deleteLocalPhotoBeforeUpload()` (`:386-430`) sets `visit_photos.is_active = false` and writes an audit log entry, **but does NOT cancel/remove the pending `sync_queue` row**, and `OfflineFirstSyncRepository.kt:364-379` does **NOT** check `photo.isActive` before uploading.

### 3.6 Review Request Pull & Response Push
- **Pull Endpoint:** `GET /api/v1/field/reviews/pull?installationId=<URLEncoded>&since=<lastServerPullAtEpochMs?>`
- **Headers:** `Accept: application/json`, `X-Installation-Id: <installationId>` (no `Authorization` header).
- **Response (`ServerPullResponseDto`, `SyncApiClient.kt:90-95`):**
  - `serverTimeEpochMs: Long`
  - `diagnoses: List<ServerDiagnosisDto>`
  - `expertReviews: List<ServerExpertReviewDto>`
  - `reviewRequests: List<ServerReviewRequestDto>`
- **Local Ingestion (`OfflineFirstSyncRepository.kt:295-323`):**
  - Uses `OnConflictStrategy.REPLACE` via `upsertFromServerSync` on `diagnoses`, `expert_reviews`, and `review_requests` (`ReviewDao.kt:30-31,45-46,78-79`), setting `syncStatus = SyncStatus.UPLOADED`.
  - Unknown enum strings safely fall back (`UNEXAMINED`, `UNKNOWN`, `PENDING_EXPERT_REVIEW`, `OPEN_AWAITING_REP`) via `parseEnum()` (`:599-601`).
  - **Orphan drop risk:** Each DTO is inserted **only if** `farmDao.getFarmByIdOnce(dto.farmId) != null && visitDao.getVisitByIdOnce(dto.visitId) != null`. Records failing that check are **silently skipped** with no error, counter, or audit log — yet `lastServerPullAtEpochMs` still advances to `response.serverTimeEpochMs` (`:296,326-329`), potentially losing them permanently on subsequent incremental pulls.
- **Response Push:** `OfflineFirstReviewRepository.kt:156-168` enqueues `entityType = "REVIEW_REQUEST_RESPONSE"`, `operation = "SUBMIT_REVIEW_REQUEST_RESPONSE"`, `payloadJson = ReviewRequestResponseSyncPayload`. On `2xx`, `OfflineFirstSyncRepository.kt:524-538` sets `review_requests.status = ReviewRequestStatus.SENT_TO_EXPERT` and `sync_status = SyncStatus.UPLOADED`.

### 3.7 Idempotency, Retry, Queue Ordering & HTTP Error Handling
- **Idempotency key:** Each save generates a **new** `queueId = UuidGenerator.generateUuidV7(now)` and sends it as `Idempotency-Key`. Retries of the same `sync_queue` row reuse the same `queueId`. Rapid local edits create **multiple distinct queue rows** (no coalescing/deduplication); processed `ORDER BY created_at ASC` (`AuditAndSyncDao.kt:78`).
- **HTTP Status Classification (`SyncModels.kt:66-82`):**
  - `200..299` → `SyncHttpOutcome.Success` → queue & entity marked `UPLOADED` (`remoteFileRef` updated for media).
  - `409` → `SyncHttpOutcome.Conflict` → queue & entity marked `CONFLICT`, `audit_log` row inserted (`action = "SYNC_CONFLICT"`), excluded from auto-retry.
  - `408`, `429`, `>=500` → `SyncHttpOutcome.RetryableError` → marked `FAILED`, `retryCount + 1`.
  - All other codes (including **`401`, `403`, `400`, `404`, `422`**) → `SyncHttpOutcome.PermanentError` (explicitly asserted for `401`/`403` in `SyncPolicyTest.kt:58-59`) → marked `FAILED` with `retryCount = SyncPolicy.MAX_AUTO_RETRIES (5)` to halt auto-retry.
  - Network/I/O exceptions on push/upload → `RetryableError` (note: `httpCode = null`).
- **Manual Retry (`AuditAndSyncDao.kt:105-128`):**
  - `resetItemForManualRetry(queueId)` resets `FAILED` **or** `CONFLICT` to `PENDING_UPLOAD`, `retryCount = 0`, `lastError = NULL`.
  - `resetAllFailedForRetry()` resets all `FAILED` (NOT `CONFLICT`) to `PENDING_UPLOAD`, `retryCount = 0`, `lastError = NULL`.
- **Queue Starvation Risk (`AuditAndSyncDao.kt:74-82` & `OfflineFirstSyncRepository.kt:168-173`):** `getActionableItemsOnce(limit = 50)` selects `WHERE sync_status IN ('PENDING_UPLOAD', 'FAILED') ORDER BY created_at ASC LIMIT 50` **without excluding `retry_count >= 5`**. Those rows are skipped only in Kotlin memory, so 50 permanently-failed rows can starve newer pending rows indefinitely.
- **Unused Backoff Helper:** `SyncPolicy.computeBackoffMinutes(retryCount)` (`SyncModels.kt:92-95`) is unit-tested (`SyncPolicyTest.kt:73-82`) but **never called** by `OfflineFirstSyncRepository` or `SyncWorker`. Only WorkManager exponential backoff (`15m` periodic / `6h` interval; `1m` immediate) runs (`SyncWorker.kt:65-88`).

### 3.8 Pull Pagination & Cursor Behavior
- **Pagination:** **NOT IMPLEMENTED.** Zero `cursor`, `limit`, `page`, `offset`, `nextCursor`, or `hasMore` parameters in `SyncApiClient.kt` or `ServerPullResponseDto`.
- **Incremental watermark:** Only `since=<lastServerPullAtEpochMs>` (epoch ms `Long?`) is supported, updated to `response.serverTimeEpochMs` on pull success. No tie-breaker exists for records sharing identical `updated_at` timestamps.

### 3.9 Sync Failure Reporting
- **Per-item errors:** Saved to `sync_queue.last_error` (Arabic text from server `message` or client fallback). Only `CONFLICT` writes an `audit_log` row (`SYNC_CONFLICT`).
- **Pull failures:** `pullExpertReviews` catches exceptions via `runCatching`; `OfflineFirstSyncRepository.kt:338-340` **only appends** `" — تعذر جلب تحديثات الخبير حالياً"` to `SyncRunReport.message` without incrementing `SyncRunReport.failedCount` or surfacing HTTP status code (`401`/`403`/`5xx`).
- **WorkManager retry blind spot:** `SyncWorker.kt:42-46` retries only when `report.failedCount > 0 && runAttemptCount < 3`. Therefore, if all pushes succeed (or the queue is empty) and `pullExpertReviews` fails, `SyncWorker` returns **`Result.success()`**.
- **AuditLog `entityId` inconsistency:** Most entities log their own PK as `audit_log.entity_id`, but `ATTACHMENT` (`OfflineFirstReviewRepository.kt:235`) and `DELETE_LOCAL_PHOTO_BEFORE_UPLOAD` (`OfflineFirstVisitRepository.kt:415`) log `farmId`.

### 3.10 Canonical Domain Enums Check
- `30` total `enum class` declarations (`22` canonical domain enums in `FieldEnums.kt`, all mapped in `RoomTypeConverters.kt`, plus `8` UI/filter/policy enums).
- `LocationQuality` canonical value for `accuracyMeters <= 35f` is **`WEAK_APPROXIMATE`** (`FieldEnums.kt:6`, `SpatialModels.kt:142`, `SpatialContractTest.kt:22`). `POOR_APPROXIMATE` has **`0`** Kotlin source occurrences and appears only in the stale prose comment at `.github/workflows/android.yml:507` (and derived old archive `ci-report_fa5dc93c.json:292`).
