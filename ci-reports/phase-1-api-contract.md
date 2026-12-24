# Phase 1 — Verified API Contract Specification (Source-Audited)

- **Source of Truth Audited:**
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/remote/SyncApiClient.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/OfflineFirstSyncRepository.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/repository/*.kt`
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/mapper/*.kt`
  - `android/docs/API_CONTRACT.md` (existing doc — discrepancies noted below!)
- **Transport Security:** `SyncPolicy.validateServerBaseUrl` enforces `https://` for all remote hosts; `http://` is permitted only for `localhost`, `127.0.0.1`, and `10.0.2.2` during local development. No hardcoded server URL or credentials exist in the Android client.

---

## 1. Endpoints Implemented in Android (`HttpSyncApiClient`)

### A. Idempotent JSON Record Push

- **Method & Path:** `POST /api/v1/field/sync/push`
- **Headers Sent by Client:**
  - `Content-Type: application/json; charset=UTF-8`
  - `Accept: application/json`
  - `Idempotency-Key: <queueId>` (UUID v7 generated at enqueue time)
  - `X-Installation-Id: <installationId>` (UUID v4 per app install; never used as `farmId`)
- **Authentication Header:** **NOT IMPLEMENTED** in Android client (**UNRESOLVED** — see Section 4).
- **Request Body (`SyncPushEnvelope`):**
  ```json
  {
    "queueId": "string (uuid-v7)",
    "entityType": "FARM | FARM_BOUNDARY | AFFECTED_AREA | VISIT | VISIT_SYMPTOM | REVIEW_REQUEST_RESPONSE | TREATMENT | TREATMENT_FOLLOWUP",
    "entityId": "string (immutable uuid-v7)",
    "operation": "string (exact values below)",
    "installationId": "string (uuid-v4)",
    "payloadJson": "string (JSON-encoded *SyncPayload)",
    "sentAtEpochMs": 0
  }
  ```
- **EXACT `entityType` & `operation` Values Emitted by Android Repositories (VERIFIED DISCREPANCY vs `API_CONTRACT.md`):**

  | `entityType` | Exact `operation` Value(s) | Payload DTO (`data/mapper/*`) |
  | --- | --- | --- |
  | `FARM` | `CREATE_FARM`, `UPDATE_FARM` | `FarmSyncPayload` |
  | `FARM_BOUNDARY` | `CREATE_FARM_BOUNDARY` | `FarmBoundarySyncPayload` |
  | `AFFECTED_AREA` | `CREATE_AFFECTED_AREA` | `AffectedAreaSyncPayload` |
  | `VISIT` | `CREATE_VISIT`, `UPDATE_VISIT` | `VisitSyncPayload` |
  | `VISIT_SYMPTOM` | `CREATE_VISIT_SYMPTOM` | `VisitSymptomSyncPayload` |
  | `REVIEW_REQUEST_RESPONSE` | `SUBMIT_REVIEW_REQUEST_RESPONSE` | `ReviewRequestResponseSyncPayload` |
  | `TREATMENT` | `CREATE_TREATMENT`, `UPDATE_TREATMENT` | `TreatmentSyncPayload` |
  | `TREATMENT_FOLLOWUP` | `CREATE_TREATMENT_FOLLOWUP` | `TreatmentFollowUpSyncPayload` |

  > **NOTE:** `android/docs/API_CONTRACT.md` previously documented `"operation": "CREATE | UPDATE | RESPOND"`, which does **NOT** match the actual strings emitted by the repositories above. System B (Backend) must accept the actual emitted operations listed here.

- **Response Body (`SyncPushResponseDto`):**
  ```json
  { "accepted": true, "remoteRef": "string|null", "message": "string|null" }
  ```
- **HTTP Status Handling (`SyncPolicy.classifyHttpStatus`):**
  - `200–299`: `Success` → queue item & linked local entity marked `UPLOADED`.
  - `409 Conflict`: `Conflict` → isolated to `CONFLICT`, recorded in `audit_log` (`SYNC_CONFLICT`), never auto-retried, never silently overwritten.
  - `408`, `429`, `5xx`: `RetryableError` → `FAILED`, `retryCount++`, exponential backoff (max 5 auto retries).
  - Other `4xx`: `PermanentError` → `FAILED`, `retryCount = MAX_AUTO_RETRIES` (5), auto-retry halted.

---

### B. Binary Media Upload

- **Method & Path:** `POST /api/v1/field/media/upload`
- **Headers Sent by Client (after Phase 1 SHA-256 remediation):**
  - `Content-Type: <mimeType>` (defaults to `image/jpeg`; `attachment.mimeType` for `ATTACHMENT`)
  - `Accept: application/json`
  - `Idempotency-Key: <queueId>`
  - `X-Installation-Id: <installationId>`
  - `X-Entity-Type: VISIT_PHOTO | ATTACHMENT | FOLLOWUP_PHOTO`
  - `X-Entity-Id: <photoId | attachmentId>`
  - `X-Content-SHA256: <hex-sha256-of-uploaded-HTTP-body>` *(remediated in Phase 1)*
  - `X-Original-SHA256: <hex-sha256-of-original-full-res-file>` *(added in Phase 1)*
- **Emitted `operation` Values:** `UPLOAD_VISIT_PHOTO`, `UPLOAD_REQUEST_ATTACHMENT`, `UPLOAD_FOLLOWUP_PHOTO`.
- **Body:** Raw bytes of compressed JPEG (max 1600px, quality 78%) when available, falling back to full-res original JPEG.
- **Integrity Rule:** Original local files are **NEVER** deleted automatically before or after upload.
- **Response Body:** `SyncPushResponseDto` (with `remoteRef` stored locally on the media entity).

---

### C. Read-Only Expert Review Pull

- **Method & Path:** `GET /api/v1/field/reviews/pull?installationId=<url-encoded-uuid-v4>&since=<epochMsOptional>`
- **Headers Sent by Client:**
  - `Accept: application/json`
  - `X-Installation-Id: <installationId>`
- **Response Body (`ServerPullResponseDto`):**
  ```json
  {
    "serverTimeEpochMs": 0,
    "diagnoses": [ /* ServerDiagnosisDto[] */ ],
    "expertReviews": [ /* ServerExpertReviewDto[] */ ],
    "reviewRequests": [ /* ServerReviewRequestDto[] */ ]
  }
  ```
- **Exact DTO Fields Verified from `SyncApiClient.kt`:**
  - `ServerDiagnosisDto`: `diagnosisId`, `farmId`, `visitId`, `diagnosisStatus`, `diseaseOrStressName?`, `conditionCategory`, `expertName?`, `expertExaminedAtEpochMs?`, `diagnosisConfirmedAtEpochMs?`, `diagnosisMethod`, `confidenceLevel`, `expertNotes?`, `installationId`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
  - `ServerExpertReviewDto`: `reviewId`, `farmId`, `visitId`, `workflowStatus`, `expertName?`, `reviewedAtEpochMs`, `summaryNotes?`, `installationId`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
  - `ServerReviewRequestDto`: `requestId`, `requestNumber`, `farmId`, `visitId`, `expertName?`, `requestedAtEpochMs`, `requestedDetails`, `status`, `repResponseText?`, `respondedAtEpochMs?`, `respondedBy?`, `installationId`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
- **Local Acceptance Rule:** Records are upserted into SQLite **only** when matching local `farmId` and `visitId` exist (prevents orphan FK failures).
- **Error Handling Limitation:** Client currently treats any non-`2xx` on pull generically (`HTTP <code>`); does not separately handle `401`/`403`/`429`.

---

## 2. Unresolved Contract Gaps (Must Be Finalized Before System B Production)

1. **Authentication & Authorization (`CRITICAL / UNRESOLVED`):** No login endpoint, JWT/Bearer token header, token refresh, or role verification exists in Android `HttpSyncApiClient` yet.
2. **Pagination on Pull (`UNRESOLVED`):** `GET /api/v1/field/reviews/pull` has no `limit`, `cursor`, or `hasMore` fields.
3. **Sync Push Payload Field Details (`VERIFY WITH MAPPER SOURCE`):** `payloadJson` wraps the `*SyncPayload` classes in `data/mapper/*.kt`; Backend validators must be derived directly from those exact Kotlin classes (see `phase-1-backend-handoff.md`).
4. **Conflict Resolution Endpoint (`NOT IMPLEMENTED`):** Client isolates `HTTP 409` to `CONFLICT` and allows manual retry with warning dialog; there is no server-side merge/diff endpoint yet.
5. **Rate Limiting / Max Upload Size (`UNRESOLVED`):** Not yet specified in server contract.
6. **Device Registration Endpoint (`NOT IMPLEMENTED`):** `devices` table exists locally, but no push operation sends `DeviceEntity` yet.
