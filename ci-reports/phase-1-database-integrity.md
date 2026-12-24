# Phase 1 — Database & Room Integrity Report

- **Database Class:** `sd.potato.ews.fieldapp.data.local.AppDatabase` (`android/app/src/main/java/sd/potato/ews/fieldapp/data/local/AppDatabase.kt`)
- **Database Name:** `sudan_potato_ews_field.db`
- **Journal Mode:** `JournalMode.WRITE_AHEAD_LOGGING`
- **Room Version:** `5`
- **Schema Export:** `exportSchema = true` (**CONFIGURED**)
- **KSP Schema Location:** `arg("room.schemaLocation", "$projectDir/schemas")` (`android/app/build.gradle.kts:55`) (**CONFIGURED**)
- **Destructive Migrations:** **NONE** (`fallbackToDestructiveMigration()` is NOT used anywhere in source)
- **Exported Schema Files on Disk:** **0** (`android/app/schemas/` does not exist yet solely because KSP/Gradle has never completed a successful compilation yet — **NOT** a missing config defect).

---

## 1. Migrations Inventory (`android/app/src/main/java/sd/potato/ews/fieldapp/data/local/DatabaseMigrations.kt`)

All four migrations are explicitly registered in `AppDatabase.getInstance(...)`:
- `MIGRATION_1_2` (Phase 1 → Phase 2): adds `farm_boundaries`, `affected_areas` + indices + `ON DELETE RESTRICT` FK to `farms`.
- `MIGRATION_2_3` (Phase 2 → Phase 3): adds `visits`, `visit_symptoms`, `visit_photos` + indices + `ON DELETE RESTRICT` FKs.
- `MIGRATION_3_4` (Phase 3 → Phase 4): adds `diagnoses`, `expert_reviews`, `review_requests`, `attachments` + indices + `ON DELETE RESTRICT` FKs.
- `MIGRATION_4_5` (Phase 4 → Phase 5): adds `treatments`, `treatment_followups`, `followup_photos` + indices + `ON DELETE RESTRICT` FKs.

**Historical Schema Recoverability (UNRESOLVED until first build):**
- Because v1–v4 builds never committed exported JSON schema files (`1.json`–`4.json`), Room's automated `MigrationTestHelper` cannot automatically validate historical v1→v4 schemas until snapshots are created. Going forward, once CI builds v5 successfully, commit `android/app/schemas/.../5.json` from the CI report artifact (`field-rep-ci-and-backend-handoff-reports`).

---

## 2. Complete Table & Relationship Inventory (16 Tables, 16 DAOs)

| # | Table | Entity Class | File | Indices | Foreign Keys (`ON DELETE RESTRICT`) | DAO |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | `farms` | `FarmEntity` | `FarmEntity.kt` | 4 | — (root entity) | `FarmDao` |
| 2 | `devices` | `DeviceEntity` | `DeviceEntity.kt` | 0 | — | `DeviceDao` |
| 3 | `audit_log` | `AuditLogEntity` | `AuditLogEntity.kt` | 2 | — | `AuditLogDao` |
| 4 | `sync_queue` | `SyncQueueEntity` | `SyncQueueEntity.kt` | 3 | — | `SyncQueueDao` |
| 5 | `farm_boundaries` | `FarmBoundaryEntity` | `SpatialEntities.kt` | 4 | `farms` | `FarmBoundaryDao` |
| 6 | `affected_areas` | `AffectedAreaEntity` | `SpatialEntities.kt` | 5 | `farms` | `AffectedAreaDao` |
| 7 | `visits` | `VisitEntity` | `VisitEntities.kt` | 4 | `farms` | `VisitDao` |
| 8 | `visit_symptoms` | `VisitSymptomEntity` | `VisitEntities.kt` | 4 | `farms`, `visits` | `VisitSymptomDao` |
| 9 | `visit_photos` | `VisitPhotoEntity` | `VisitEntities.kt` | 5 | `farms`, `visits` | `VisitPhotoDao` |
| 10 | `diagnoses` | `DiagnosisEntity` | `ReviewEntities.kt` | 4 | `farms`, `visits` | `DiagnosisDao` (**read-only for UI; `upsertFromServerSync` only**) |
| 11 | `expert_reviews` | `ExpertReviewEntity` | `ReviewEntities.kt` | 4 | `farms`, `visits` | `ExpertReviewDao` (**read-only for UI; `upsertFromServerSync` only**) |
| 12 | `review_requests` | `ReviewRequestEntity` | `ReviewEntities.kt` | 4 | `farms`, `visits` | `ReviewRequestDao` |
| 13 | `attachments` | `AttachmentEntity` | `ReviewEntities.kt` | 4 | `farms`, `visits`, `review_requests` | `AttachmentDao` |
| 14 | `treatments` | `TreatmentEntity` | `TreatmentEntities.kt` | 7 | `farms`, `visits`, `diagnoses` | `TreatmentDao` |
| 15 | `treatment_followups` | `TreatmentFollowUpEntity` | `TreatmentEntities.kt` | 5 | `farms`, `treatments` | `TreatmentFollowUpDao` |
| 16 | `followup_photos` | `FollowUpPhotoEntity` | `TreatmentEntities.kt` | 4 | `farms`, `treatments`, `treatment_followups` | `FollowUpPhotoDao` |

---

## 3. Domain Enums & Thresholds Verified Against Source

- All 22 enums in `android/app/src/main/java/sd/potato/ews/fieldapp/domain/model/FieldEnums.kt` match the archived JSON report identically.
- **CRITICAL NOMENCLATURE VERIFICATION (`LocationQuality`):**
  - `LocationQualityPolicy.suggestConservativeQuality(accuracyMeters)` (`SpatialModels.kt:136-145`):
    - `null` / non-finite / `< 0f` → `APPROXIMATE_ONLY`
    - `<= 12f` → `GOOD_APPROXIMATE`
    - `<= 35f` → **`WEAK_APPROXIMATE`** *(NOT `POOR_APPROXIMATE`!)*
    - `> 35f` → `APPROXIMATE_ONLY`
    - Never auto-promotes any GPS fix to `EXACT`.
- **Scientific Separation Preserved:**
  - `SymptomStatus` (`NO_VISIBLE_SYMPTOMS`, `EARLY_SYMPTOMS`, `CLEAR_SYMPTOMS`, `APPARENT_RECOVERY`, `UNKNOWN`) is strictly separate from `DiagnosisStatus` (`UNEXAMINED`, `SUSPECTED`, `CONFIRMED`, `NO_CONFIRMED_DISEASE`, `INSUFFICIENT_DATA`).
  - `FollowUpOutcome.APPARENT_IMPROVEMENT` / `PARTIAL_RECOVERY` never imply confirmed pathogen eradication.
  - `DiagnosisDao` and `ExpertReviewDao` expose read-only queries to UI; mutations arrive solely via `upsertFromServerSync` from the central server.

---

## 4. Database Gaps / Follow-Up Recommendations

- **Migration Tests (`NOT IMPLEMENTED`):** No `androidTest/` Room migration tests exist yet. Add instrumented migration tests once a JDK/Android SDK CI or emulator environment runs `5.json` export.
- **Do NOT bump DB version:** Keep `version = 5` until an explicit schema change is required.
