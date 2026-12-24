# Phase 1 — SYSTEM C (New Admin Dashboard) Handoff Specification

> **Isolation Rule:** Build SYSTEM C in a **separate repository and isolated workspace**. Do NOT write Dashboard code inside the Android repository. Consume data solely from SYSTEM B (New Central Backend).

---

## 1. Domain Modules & Mapping to Android Source Models

| Dashboard Module | Source Android Model / Table | Key Fields | Relationships | Required Display Rules | Field Sync Endpoint Available? | Missing Backend Operation | Auth Role (Proposed) |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **Farms** | `Farm` / `farms` | `farmId`, `shortCode`, `farmNameOrCode`, `state`, `locality`, `areaName`, `latitude`, `longitude`, `locationQuality`, `potatoVariety`, `plantingDatePrecision`, `diagnosisSummaryStatus`, `syncStatus` | Root of visits, boundaries, areas, treatments | Show `"لم يفحص"` distinctly from healthy; never plot `0.0, 0.0` | Push only (`CREATE_FARM`, `UPDATE_FARM`) | `GET /api/v1/admin/farms`, search/filter, export | `ADMINISTRATOR`, `AGRICULTURAL_EXPERT` (RO) |
| **Farm Boundaries** | `FarmBoundary` / `farm_boundaries` | `boundaryId`, `geometryType`, `geometryGeoJson`, `computedAreaHectares`, `source`, `quality`, `isCurrent` | Belongs to `farms` | Render GeoJSON `[lon, lat]` on map; badge `quality` (`EXACT`, `GOOD_APPROXIMATE`, `WEAK_APPROXIMATE`, `APPROXIMATE_ONLY`) | Push only (`CREATE_FARM_BOUNDARY`) | `GET /api/v1/admin/farms/:id/boundaries` | `ADMIN`, `EXPERT` (RO) |
| **Affected Areas** | `AffectedArea` / `affected_areas` | `areaId`, `areaType`, `geometryGeoJson`, `drawingQuality`, `recordedAtEpochMs` | Belongs to `farms`, optional `visits` | Visually distinguish `SYMPTOMATIC`, `SUSPECTED`, `APPARENTLY_IMPROVED`, `NEEDS_FOLLOWUP` | Push only (`CREATE_AFFECTED_AREA`) | `GET /api/v1/admin/affected-areas` | `ADMIN`, `EXPERT` (RO) |
| **Field Visits** | `Visit` / `visits` | `visitId`, `visitedAtEpochMs`, `growthStage`, `symptomStatus`, `symptomSeverity`, `firstSymptomObservedAtEpochMs`, `expertReviewStatus` | Belongs to `farms`; has symptoms, photos, diagnoses | Never conflate `symptomStatus` with `diagnosisStatus`; show photo completeness `X/6` | Push only (`CREATE_VISIT`, `UPDATE_VISIT`) | `GET /api/v1/admin/visits` | `ADMIN`, `EXPERT` |
| **Symptoms** | `VisitSymptom` / `visit_symptoms` | `symptomId`, `category`, `description`, `affectedPart` | Belongs to `farms`, `visits` | Show as raw field observations | Push only (`CREATE_VISIT_SYMPTOM`) | Nested under visit detail | `ADMIN`, `EXPERT` (RO) |
| **Photos (Visit & Follow-up)** | `VisitPhoto`, `FollowUpPhoto` | `photoId`, `slotType`, `sha256Checksum`, `remoteFileRef`, `uploadStatus`, `isActive` | Belongs to `visits` / `treatment_followups` | 6-slot standardized grid; show original vs compressed SHA-256 status | Upload only (`POST /media/upload`) | Signed media read URLs | `ADMIN`, `EXPERT` (RO) |
| **Diagnoses** | `Diagnosis` / `diagnoses` | `diagnosisId`, `diagnosisStatus`, `diseaseOrStressName`, `conditionCategory`, `expertName`, `diagnosisMethod`, `confidenceLevel`, `diagnosisConfirmedAtEpochMs` | Belongs to `farms`, `visits` | **STRICT:** Separate `UNEXAMINED`, `SUSPECTED`, `CONFIRMED`, `NO_CONFIRMED_DISEASE`, `INSUFFICIENT_DATA` | Pull only (RO to Android) | Expert CRUD (`POST`/`PATCH /api/v1/expert/diagnoses`) | `AGRICULTURAL_EXPERT` (RW), `ADMIN` (RO/audit) |
| **Expert Reviews** | `ExpertReview` / `expert_reviews` | `reviewId`, `workflowStatus` (11 states), `expertName`, `reviewedAtEpochMs`, `summaryNotes` | Belongs to `farms`, `visits` | Full 11-state review pipeline tracker | Pull only (RO to Android) | Expert transition endpoints | `EXPERT` (RW), `ADMIN` |
| **Review Requests & Attachments** | `ReviewRequest`, `Attachment` | `requestId`, `requestNumber`, `status`, `requestedDetails`, `repResponseText`, `mimeType`, `sha256Checksum` | Belongs to `farms`, `visits` | Highlight `OPEN_AWAITING_REP` vs `RESPONDED_PENDING_SYNC` vs `SENT_TO_EXPERT` vs `CLOSED` | Response push + pull + attachment upload | Expert create/close request endpoints | `EXPERT`, `ADMIN` |
| **Treatments** | `Treatment` / `treatments` | `treatmentId`, `treatmentType`, `status`, `source`, `productName`, `activeIngredient`, `dosage`, `appliedAtEpochMs`, `costSdg` | Belongs to `farms`, opt `visits`, opt `diagnoses` | Show source (`EXPERT_RECOMMENDATION` vs `FARMER_DECISION`); separate `PLANNED` / `APPLIED` / `IN_PROGRESS` / `COMPLETED` / `CANCELLED` | Push only (`CREATE_TREATMENT`, `UPDATE_TREATMENT`) | `GET /api/v1/admin/treatments` | `ADMIN`, `EXPERT` (RO) |
| **Follow-Ups** | `TreatmentFollowUp` / `treatment_followups` | `followUpId`, `followedUpAtEpochMs`, `outcome`, `symptomStatusAfter`, `nextFollowUpDueAtEpochMs` | Belongs to `farms`, `treatments` | Compute overdue/due-soon (≤48h) from **latest round per active treatment only**; never label `APPARENT_IMPROVEMENT` as eradicated | Push only (`CREATE_TREATMENT_FOLLOWUP`) | `GET /api/v1/admin/followups/due` | `ADMIN`, `EXPERT` (RO) |
| **Sync Status & Conflicts** | `SyncQueueItem` / `sync_queue` | `queueId`, `entityType`, `entityId`, `operation`, `syncStatus`, `retryCount`, `lastError` | Cross-entity | Dedicated queue/conflict monitor for `HTTP 409 CONFLICT` & `FAILED` items | Not pushed directly | `GET /api/v1/admin/sync/conflicts` + resolution API | `ADMINISTRATOR` |
| **Devices & Installation ID** | `DeviceEntity` / `devices` | `installationId`, `operatorName`, `operatorRole`, `deviceModel`, `androidSdkInt` | Links to submitted records via `installationId` | Device inventory & last-seen timestamp (no hardware IMEI) | Not pushed yet | Device registration + admin list API | `ADMINISTRATOR` |
| **Audit Logs** | `AuditLogEntity` / `audit_log` | `auditId`, `entityType`, `entityId`, `action`, `actorName`, `actorRole`, `installationId`, `detailsJson` | Cross-entity | Immutable chronological audit trail (Arabic RTL) | Not pushed yet | Server audit stream API | `ADMINISTRATOR` |

---

## 2. Mandatory Dashboard KPI & Classification Separations

The Admin Dashboard **MUST** keep these categories visually distinct (never collapsed into a single "Sick vs Healthy" counter):
1. Unexamined observations (`UNEXAMINED`)
2. Suspected diagnoses (`SUSPECTED`)
3. Confirmed diagnoses (`CONFIRMED` — expert-attributed with method & date)
4. Expert-reviewed non-confirmed / insufficient data (`NO_CONFIRMED_DISEASE`, `INSUFFICIENT_DATA`)
5. Pending review requests (`OPEN_AWAITING_REP`, `RESPONDED_PENDING_SYNC`)
6. Active vs completed vs cancelled treatments
7. Overdue vs due-soon (≤48h) vs upcoming follow-ups (latest round per active treatment)
8. Unsynchronized / conflicted records (`PENDING_UPLOAD`, `FAILED`, `CONFLICT`)

---

## 3. UI / Localization Requirements (Proposed)

- Primary language: Arabic **RTL** (`dir="rtl"`), with optional English technical identifiers on audit/developer views.
- CSV exports must mirror Android's RFC 4180 UTF-8 BOM + formula-injection neutralization rules.
- Map views must consume RFC 7946 GeoJSON (`[longitude, latitude]`) and display location quality badges explicitly.
