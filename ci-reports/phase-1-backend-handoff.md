# Phase 1 — SYSTEM B (New Central Backend) Handoff Specification

> **Isolation Rule:** Build SYSTEM B in a **separate repository and isolated workspace**. Do NOT write Backend code inside the Android repository. Do NOT import code or contracts from any earlier project.

---

## 1. Role of SYSTEM B

SYSTEM B is the **authoritative central source of truth** for `App-Agri-tech`, serving:
- **SYSTEM A** (Android Field Representative App — offline-first mobile sync)
- **SYSTEM C** (New Admin Dashboard — monitoring, reporting, expert oversight)
- Future Agricultural Expert workflow (authoring `diagnoses`, `expert_reviews`, and `review_requests`).

---

## 2. Required API Endpoints (Exact Client Compatibility)

| Method | Path | Headers | Key Behavior |
| --- | --- | --- | --- |
| `POST` | `/api/v1/field/sync/push` | `Content-Type: application/json; charset=UTF-8`, `Idempotency-Key`, `X-Installation-Id` | Accept `SyncPushEnvelope`; enforce idempotency by `queueId` (`Idempotency-Key`); return `200–299` (`SyncPushResponseDto`), `409` on conflict, `408`/`429`/`5xx` retryable |
| `POST` | `/api/v1/field/media/upload` | `Content-Type`, `Idempotency-Key`, `X-Installation-Id`, `X-Entity-Type`, `X-Entity-Id`, `X-Content-SHA256`, `X-Original-SHA256` (optional) | Stream binary body; verify `SHA-256(body) == X-Content-SHA256`; store `X-Original-SHA256` alongside object ref; return `remoteRef` in `SyncPushResponseDto` |
| `GET` | `/api/v1/field/reviews/pull` | `Accept: application/json`, `X-Installation-Id` | Query params `installationId`, optional `since` (epoch ms); return `ServerPullResponseDto` (`serverTimeEpochMs`, `diagnoses`, `expertReviews`, `reviewRequests`) |

### Exact `entityType` & `operation` Matrix

- JSON push (`POST /api/v1/field/sync/push`):
  - `FARM`: `CREATE_FARM`, `UPDATE_FARM`
  - `FARM_BOUNDARY`: `CREATE_FARM_BOUNDARY`
  - `AFFECTED_AREA`: `CREATE_AFFECTED_AREA`
  - `VISIT`: `CREATE_VISIT`, `UPDATE_VISIT`
  - `VISIT_SYMPTOM`: `CREATE_VISIT_SYMPTOM`
  - `REVIEW_REQUEST_RESPONSE`: `SUBMIT_REVIEW_REQUEST_RESPONSE`
  - `TREATMENT`: `CREATE_TREATMENT`, `UPDATE_TREATMENT`
  - `TREATMENT_FOLLOWUP`: `CREATE_TREATMENT_FOLLOWUP`
- Binary media (`POST /api/v1/field/media/upload`):
  - `VISIT_PHOTO`: `UPLOAD_VISIT_PHOTO`
  - `ATTACHMENT`: `UPLOAD_REQUEST_ATTACHMENT`
  - `FOLLOWUP_PHOTO`: `UPLOAD_FOLLOWUP_PHOTO`

---

## 3. Core Database Schema Expectations (PostgreSQL / PostGIS Recommended — Proposed)

Mirror all 16 Room tables conceptually (see `phase-1-database-integrity.md` and export `android/app/schemas/.../5.json` after first CI build):
- Root & audit: `farms`, `devices`, `audit_log`, `sync_idempotency_keys` (server equivalent of `sync_queue`)
- Spatial (store RFC 7946 `[longitude, latitude]` as PostGIS `geometry(Geometry, 4326)`): `farm_boundaries`, `affected_areas`
- Field visits: `visits`, `visit_symptoms`, `visit_photos`
- Expert review (authoritative on server; read-only for Field Rep): `diagnoses`, `expert_reviews`, `review_requests`, `attachments`
- Interventions: `treatments`, `treatment_followups`, `followup_photos`

---

## 4. Non-Negotiable Agricultural & Integrity Rules

1. **Preserve all 22 enum string values exactly** (see `FieldEnums.kt` / `phase-1-final-results.json`). Note especially: `LocationQuality` uses **`WEAK_APPROXIMATE`** (not `POOR_APPROXIMATE`).
2. **Immutable UUID v7 IDs:** Never regenerate `farmId`, `visitId`, `boundaryId`, `areaId`, `symptomId`, `photoId`, `treatmentId`, `followUpId`, `attachmentId`.
3. **Separate `installationId` (UUID v4) from `farmId` (UUID v7) and `shortCode` (`SD-XXXX-XXXX`).**
4. **Scientific separation:** Field Rep role (`FIELD_REPRESENTATIVE`) must be forbidden (`403 Forbidden`) from creating/updating/confirming `diagnoses` or `expert_reviews`.
5. **No fabricated defaults:** Keep unknown optional fields `null`; never coerce missing coordinates to `(0.0, 0.0)`; never treat `UNEXAMINED` as healthy; never treat `APPARENT_IMPROVEMENT` as pathogen eradication.
6. **Conservative conflict handling:** Never silently overwrite newer scientific records; return `HTTP 409 Conflict` with an Arabic diagnostic `message`.
7. **Media integrity:** Verify `X-Content-SHA256` against uploaded bytes; retain `X-Original-SHA256` for provenance.

---

## 5. Unresolved Items Requiring Joint Backend + Android Phase 2 Decision

- Auth mechanism (recommended: OAuth2/JWT with `Authorization: Bearer <token>`, device registration, RBAC for `FIELD_REPRESENTATIVE`, `AGRICULTURAL_EXPERT`, `ADMINISTRATOR`).
- Pull pagination (`cursor`, `limit`, `hasMore`).
- Server-side conflict resolution & merge endpoint for `HTTP 409` cases.
- Admin Dashboard read/filter/analytics API endpoints (`/api/v1/admin/*`, `/api/v1/expert/*`).
- Upload size limits, allowed MIME types, virus/content scanning, and object-storage retention policy.
- Room schema JSON commit (`5.json`) once CI succeeds.
