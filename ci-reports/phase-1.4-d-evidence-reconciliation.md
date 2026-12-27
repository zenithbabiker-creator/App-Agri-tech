# App-Agri-tech — Phase 1.4-D: External CI Evidence Reconciliation

- **Project:** `App-Agri-tech` (`SYSTEM A` — Android Field Representative App ONLY)
- **Repository:** `https://github.com/zenithbabiker-creator/App-Agri-tech`
- **Branch:** `main`
- **Target Commit SHA (Owner-Reported):** `30dac24a19f7a7bcfb3ca2135088b8e5f3792a0f`
- **Target GitHub Actions Run (Owner-Reported):** `51591189816`
- **Mode:** `STRICT READ-ONLY` (no source, test, Gradle, workflow, Room schema, migration, Backend, or Dashboard changes)
- **Phase 2 Started:** `NO`
- **Final Verdict:** **`BLOCKED`** *(Actual CI artifacts for run `51591189816` are inaccessible in this workspace)*

---

## 1. Evidence Gap & Provenance Matrix (Task 1)

Three strictly separate evidence categories are preserved throughout this report:

| Evidence Category | Definition | Status in This Workspace |
| --- | --- | --- |
| **A. Source Code Verified Locally** | Directly inspected in workspace files (`android/`, `.github/workflows/android.yml`). | **COMPLETE** (read-only static inspection performed) |
| **B. CI Results Reported by Owner** | Summary values stated in Phase 1.4 / 1.4-D task requests for run `51591189816` / commit `30dac24a19f7a7bcfb3ca2135088b8e5f3792a0f`. | **RECORDED AS UNVERIFIED EXTERNAL CLAIMS** (`49/49` tests, Debug/Release APK & AAB, `lintDebug` `69` warnings + `1` info, Room schema `v5`) |
| **C. CI Artifacts Independently Inspected** | Direct parsing of downloaded artifact files from GitHub Actions run `51591189816`. | **BLOCKED — `0` artifacts present locally** |

### Why Category C Is Blocked
- No `.git` directory exists in this workspace (`NO_GIT`).
- No GitHub API access or remote artifact fetch capability is available in this container.
- Recursive workspace search for `*51591189816*`, `TEST-*.xml`, `lint-results*`, `5.json`, `*.apk`, `*.aab`, `ci-report.json`, and `ci-report.md` returned **zero matches**.
- The **only** CI report files present in this workspace are `public/assets/aistudio/ci-report_fa5dc93c.json` and `public/assets/aistudio/ci-report_001da3e9.md`, which belong to the **older skipped run `51552466430`** (commit `dbfd875819f7ebf35a5347e2b990b8fccb20b5e4`, `0` tests executed).

---

## 2. Artifact Inspection Stop Decision (Task 2)

Because **no CI artifact archive from run `51591189816` has been made available inside this workspace**, artifact inspection was **halted** in compliance with Task 2. No artifact contents, checksums, test timings, lint rule breakdowns, or Room schema JSON structures were fabricated or inferred from the older run `51552466430`.

---

## 3. Required Run `51591189816` Artifact Verification Checklist (Task 3)

All six required items remain `UNVERIFIED — NOT AVAILABLE LOCALLY` until the artifact bundle from run `51591189816` (`field-rep-ci-and-backend-handoff-reports` plus build output metadata) is explicitly provided to this workspace:

| Required Artifact | Expected Path / Source | Independently Inspected? | Verification Status |
| --- | --- | --- | --- |
| `ci-report.json` | `ci-reports/ci-report.json` (run `51591189816`) | **NO** | `BLOCKED_MISSING` |
| `ci-report.md` | `ci-reports/ci-report.md` (run `51591189816`) | **NO** | `BLOCKED_MISSING` |
| All `TEST-*.xml` files | `android/app/build/test-results/testDebugUnitTest/TEST-*.xml` (`13` suites expected) | **NO** | `BLOCKED_MISSING` |
| `lint-results-debug.xml` | `android/app/build/reports/lint-results-debug.xml` | **NO** | `BLOCKED_MISSING` |
| Room schema v5 JSON | `android/app/schemas/sd.potato.ews.fieldapp.data.local.AppDatabase/5.json` | **NO** | `BLOCKED_MISSING` |
| APK / AAB checksums & file sizes | Debug APK, Debug AAB, Release APK, Release AAB (`sha256`, `sizeBytes`) | **NO** | `BLOCKED_MISSING` |

---

## 4. Authentication Readiness Audit — Source Verified Locally (Task 4)

Inspected directly from `SyncApiClient.kt`, `OfflineFirstSyncRepository.kt`, `SyncModels.kt`, `AppPreferencesDataStore.kt`, `SettingsScreen.kt`, `SyncCenterScreen.kt`, and `SyncPolicyTest.kt`. Nothing was implemented.

| Capability | Status in Actual Source | Exact Source Evidence |
| --- | --- | --- |
| **Login implementation** | **NOT IMPLEMENTED** | Zero login screen, activity, ViewModel, repository method, or `/auth/login` endpoint in `android/app/src/`. |
| **Token storage** | **NOT IMPLEMENTED** | `AppPreferencesDataStore.kt` stores only `installation_id`, `representative_name`, `default_state`, `user_role`, `api_base_url`, `auto_sync_enabled`, `last_sync_at_epoch_ms`, `last_server_pull_at_epoch_ms` in standard unencrypted DataStore Preferences (`al_mandoob_preferences`). No access/refresh token keys, Android Keystore, or encrypted storage exist. |
| **Bearer token injection** | **NOT IMPLEMENTED** | `HttpSyncApiClient` (`SyncApiClient.kt:153-156`, `:214-223`, `:273-274`) sets NO `Authorization` header on `POST /api/v1/field/sync/push`, `POST /api/v1/field/media/upload`, or `GET /api/v1/field/reviews/pull`. Only unauthenticated `X-Installation-Id` (UUID v4) is transmitted. |
| **Token refresh** | **NOT IMPLEMENTED** | Zero refresh token fields, `/auth/refresh` endpoint calls, interceptors, or token expiry tracking anywhere in `android/`. |
| **Unauthorized (`401` / `403`) response handling** | **TREATED AS PERMANENT FAILURE (NO AUTH RECOVERY)** | **Push/Upload:** `SyncPolicy.classifyHttpStatus()` (`SyncModels.kt:77-80`) maps `401` and `403` into `SyncHttpOutcome.PermanentError` (explicitly locked by unit tests `SyncPolicyTest.kt:58-59`). `OfflineFirstSyncRepository.kt:261-279` marks the item `FAILED` with `retryCount = MAX_AUTO_RETRIES (5)` and halts auto-retry with no re-auth or refresh flow. **Pull:** `SyncApiClient.kt:279-281` throws `IllegalStateException` via `check(code in 200..299)` inside `runCatching`; `OfflineFirstSyncRepository.kt:338-340` only appends a generic failure suffix without distinguishing `401`/`403` from network or `5xx` errors. |

*(Security baseline preserved locally: `SyncPolicy.validateServerBaseUrl()` enforces HTTPS for remote URLs, `android:allowBackup="false"`, and `data_extraction_rules.xml` excludes app data from cloud backup/device transfer. Local `RolePermissionPolicy` restricts diagnosis authoring in the UI only—not server-enforced authorization.)*

---

## 5. Enum Contract Audit: `POOR_APPROXIMATE` vs. `WEAK_APPROXIMATE` (Task 5)

Nothing was renamed or modified.

### Canonical Source-Code Value
- **`WEAK_APPROXIMATE`** is the sole canonical `LocationQuality` value for `accuracyMeters <= 35f`.
- **`POOR_APPROXIMATE`** has **`0` declarations and `0` references** anywhere inside `android/app/src/`.

### Every Code, Workflow & Archived Report Occurrence

| File | Line | Exact Token | Role / Impact |
| --- | --- | --- | --- |
| `android/app/src/main/java/sd/potato/ews/fieldapp/domain/model/FieldEnums.kt` | `6` | `WEAK_APPROXIMATE("تقريبية ضعيفة")` | **Canonical enum declaration** |
| `android/app/src/main/java/sd/potato/ews/fieldapp/domain/model/SpatialModels.kt` | `142` | `accuracyMeters <= 35f -> LocationQuality.WEAK_APPROXIMATE` | **Canonical threshold mapping** |
| `android/app/src/test/java/sd/potato/ews/fieldapp/SpatialContractTest.kt` | `22` | `assertEquals(LocationQuality.WEAK_APPROXIMATE, LocationQualityPolicy.suggestConservativeQuality(20.0f))` | **Canonical unit test** |
| `.github/workflows/android.yml` | `507` | `"SpatialContractTest": "... <=35m POOR_APPROXIMATE ..."` | **Stale prose comment in Python report script** (source of confusion) |
| `public/assets/aistudio/ci-report_fa5dc93c.json` | `128` | `"WEAK_APPROXIMATE"` | Extracted from `FieldEnums.kt` (run `51552466430`) |
| `public/assets/aistudio/ci-report_fa5dc93c.json` | `292` | `"SpatialContractTest": "... <=35m POOR_APPROXIMATE ..."` | Copied from stale workflow line `507` (contradicts line `128` in same file) |
| `public/assets/aistudio/ci-report_001da3e9.md` | `70` | `WEAK_APPROXIMATE` | Extracted from `FieldEnums.kt` (run `51552466430`) |

*(Prior read-only audit reports under `ci-reports/phase-1-*` and `ci-reports/phase-1.4-*` also cite both strings strictly to document this same discrepancy.)*

---

## 6. Room Migration Testing Assessment & Safe Strategy (Task 6)

### Current Verified State (`android/`)
- `AppDatabase.kt`: `version = 5`, `exportSchema = true`, WAL journaling, `16` entities / `16` DAOs, `fallbackToDestructiveMigration` absent.
- `DatabaseMigrations.kt`: implements `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`, and `MIGRATION_4_5` (`ON DELETE RESTRICT` foreign keys and explicit indexes).
- **`MigrationTestHelper` Coverage:** **MISSING (`0` tests).**
  - No `android/app/src/androidTest/` directory exists.
  - Note in `android/app/build.gradle.kts:91`: `androidx.room:room-testing` is declared under `testImplementation` only—NOT `androidTestImplementation`—so Android instrumentation `MigrationTestHelper` is not wired for on-device/emulator SQLite migration validation.
- **Schema JSON Files Present Locally:** **`0` files** (`android/app/schemas/` does not exist locally). Historical `1.json`, `2.json`, `3.json`, `4.json` are missing and were **NOT fabricated**.

### Recommended Safe Migration Test Strategy (For a Future Authorized Phase)
1. **Preserve Authentic Baseline Schemas (Never Fabricate):**
   - Commit the CI-generated `5.json` from run `51591189816` into `android/app/schemas/sd.potato.ews.fieldapp.data.local.AppDatabase/5.json` after review.
   - Check Git history for earlier phase commits (v1–v4) to export genuine `1.json`–`4.json` via Room/KSP.
   - If historical commits do not exist, **do not fabricate fake `1.json`–`4.json`**. Instead, write standalone SQLite fixture-upgrade tests executing real v1 `CREATE TABLE` DDL (captured from the earliest genuine commit or documented v1 spec) and running `MIGRATION_1_2 → 2_3 → 3_4 → 4_5`, then comparing the resulting `PRAGMA table_info` / `PRAGMA index_list` / `PRAGMA foreign_key_list` against a freshly created Room v5 database.
2. **Add Dedicated `androidTest` Migration Suite:**
   - Move/add `androidTestImplementation(libs.androidx.room.testing)` in a future authorized change.
   - Create `android/app/src/androidTest/java/sd/potato/ews/fieldapp/AppDatabaseMigrationTest.kt` using `MigrationTestHelper` to validate:
     - Sequential upgrades (`1→2`, `2→3`, `3→4`, `4→5`) and full jump (`1→5`).
     - Preservation of existing `farms`, `devices`, `audit_log`, and `sync_queue` rows, UUIDs, and timestamps.
     - Enforcement of `PRAGMA foreign_keys = ON` and `ON DELETE RESTRICT`.
3. **Run in CI with Strict Gate:**
   - Use JVM/Robolectric SQLite validation if no emulator is available in standard runners, plus scheduled/PR instrumentation tests on an Android emulator API 26 & API 35 matrix.
   - Require every future Room version bump (`v6+`) to commit its exported `N.json` and an accompanying `MIGRATION_(N-1)_N` test in the same PR.

---

## 7. Final Verdict & Decision Rationale

- **Possible Verdicts:**
  - `PASS` — *Not met:* required CI artifacts from run `51591189816` were NOT independently inspected.
  - `PASS WITH CONDITIONS` — *Not met:* missing run `51591189816` artifacts (`ci-report.json`, `ci-report.md`, `TEST-*.xml`, `lint-results-debug.xml`, `5.json`, APK/AAB checksums) constitute **critical required CI evidence**, not merely non-critical evidence.
  - **`BLOCKED`** — ***APPLIED:*** actual CI artifacts from target run `51591189816` are inaccessible in this workspace.

### What Unblocks Reconciliation
1. Explicitly attach or place the downloaded artifact bundle from GitHub Actions run `51591189816` (`30dac24a19f7a7bcfb3ca2135088b8e5f3792a0f`) into this workspace (or connect the GitHub checkout), containing `ci-report.json`, `ci-report.md`, `TEST-*.xml`, `lint-results-debug.xml`, `5.json`, and APK/AAB checksum/size metadata.
2. Re-run Phase 1.4-D reconciliation strictly against those real files.
