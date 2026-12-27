# App-Agri-tech — Phase 1.4: CI Evidence Closure Report

- **Project:** `App-Agri-tech` (SYSTEM A — Android Field Representative App ONLY)
- **Repository:** `https://github.com/zenithbabiker-creator/App-Agri-tech`
- **Branch:** `main`
- **Target Commit SHA (Owner-Reported):** `30dac24a19f7a7bcfb3ca2135088b8e5f3792a0f`
- **Target GitHub Actions Run (Owner-Reported):** `51591189816`
- **Mode:** `AUDIT AND DOCUMENTATION ONLY` (no source, test, Gradle, Room schema, migration, or workflow files modified)
- **Production Readiness Claim:** **NONE — NOT production ready**
- **Phase 2 Started:** **NO**
- **Backend / Dashboard Modified:** **NO**

---

## 1. Evidence Provenance & Critical Artifact Gap

To maintain strict engineering integrity, every item in this report is tagged with its exact evidence source:

| Evidence Tag | Meaning |
| --- | --- |
| `VERIFIED_IN_WORKSPACE` | Directly read and verified from local repository files in this workspace. |
| `OWNER_REPORTED_RUN_51591189816` | Stated in the Phase 1.4 task request for GitHub Actions run `51591189816` / commit `30dac24a19f7a7bcfb3ca2135088b8e5f3792a0f`; **NOT independently verifiable inside this workspace**. |
| `MISSING_FROM_WORKSPACE` | Artifact file is not present in this workspace and cannot be retrieved (no `.git` directory, no GitHub API access, no JDK/Gradle/Android SDK). |

### Workspace Artifact Inspection Result
- No `.git` directory exists in this workspace, so commit SHA `30dac24a19f7a7bcfb3ca2135088b8e5f3792a0f` cannot be verified via Git locally.
- The **only** CI archive files present in this workspace are:
  - `public/assets/aistudio/ci-report_fa5dc93c.json`
  - `public/assets/aistudio/ci-report_001da3e9.md`
  - Both belong to the **earlier failed run `51552466430`** (commit `dbfd875819f7ebf35a5347e2b990b8fccb20b5e4`, generated `2026-12-24T09:09:54.181113+00:00`, all build/test steps `SKIPPED`, `0` tests executed).
- **Zero** artifact files from run `51591189816` are present locally (`ci-report.json`, `ci-report.md`, `TEST-*.xml`, `lint-results-debug.xml`, `lint-results-debug.html`, `gradle-test.log`, `gradle-debug.log`, `gradle-release.log`, `gradle-lint.log`, `android/app/schemas/.../5.json`, Debug/Release APK/AAB).
- Therefore, this report **does not fabricate** artifact filenames, file sizes, SHA-256 checksums, test durations, lint rule breakdowns, or Room `5.json` hashes.

---

## 2. CI Run `51591189816` Evidence Record (Task 1)

| Item | Value | Evidence Source | Local Artifact Status |
| --- | --- | --- | --- |
| Application ID | `sd.potato.ews.fieldapp` | `VERIFIED_IN_WORKSPACE` (`android/app/build.gradle.kts:14`) | Confirmed |
| Version | `0.6.0-phase6` (`versionCode = 6`) | `VERIFIED_IN_WORKSPACE` (`android/app/build.gradle.kts:17-18`) | Confirmed |
| SDK Levels | `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35` | `VERIFIED_IN_WORKSPACE` (`android/app/build.gradle.kts:11,15-16`) | Confirmed |
| Toolchain | JDK `17`, Gradle `8.9`, AGP `8.7.3`, Kotlin `2.0.21`, KSP `2.0.21-1.0.28` | `VERIFIED_IN_WORKSPACE` (`libs.versions.toml`, `gradle-wrapper.properties`, `android.yml`) | Confirmed |
| Verified Commit SHA | `30dac24a19f7a7bcfb3ca2135088b8e5f3792a0f` | `OWNER_REPORTED_RUN_51591189816` | `MISSING_FROM_WORKSPACE` (no `.git`) |
| CI Run ID | `51591189816` | `OWNER_REPORTED_RUN_51591189816` | `MISSING_FROM_WORKSPACE` |
| Static Unit Test Inventory | `13` test suites, `49` `@Test` methods | `VERIFIED_IN_WORKSPACE` (`android/app/src/test/`) | Confirmed |
| Executed Unit Tests | `49` executed, `49` passed, `0` failed, `0` errors, `0` skipped | `OWNER_REPORTED_RUN_51591189816` | `MISSING_FROM_WORKSPACE` (`TEST-*.xml` absent) |
| Debug APK / AAB | Built (`PASSED`, debug-signed) | `OWNER_REPORTED_RUN_51591189816` | `MISSING_FROM_WORKSPACE` (no APK/AAB/SHA-256) |
| Release APK / AAB | Built (`PASSED`, **unsigned**) | `OWNER_REPORTED_RUN_51591189816` + signing gap `VERIFIED_IN_WORKSPACE` | `MISSING_FROM_WORKSPACE` (no APK/AAB/SHA-256) |
| Android Lint (`lintDebug`) | Completed (`0` errors, `69` warnings, `1` informational issue) | `OWNER_REPORTED_RUN_51591189816` | `MISSING_FROM_WORKSPACE` (`lint-results-debug.xml` absent) |
| Room Database Version | `version = 5`, `exportSchema = true` | `VERIFIED_IN_WORKSPACE` (`AppDatabase.kt:71-72`) | Confirmed |
| Registered Room Entities | `16` entities / SQLite tables (`16` DAOs) | `VERIFIED_IN_WORKSPACE` (`AppDatabase.kt:53-92`, `entity/*.kt`) | Confirmed |
| Generated Room Schema `5.json` | Reported generated in CI run `51591189816` | `OWNER_REPORTED_RUN_51591189816` | `MISSING_FROM_WORKSPACE` (`android/app/schemas/` absent) |
| Phase 1.2 Mapper Fix | `locationCapturedAtEpochMs = locationCapturedAt,` | `VERIFIED_IN_WORKSPACE` (`FarmEntityMapper.kt:57`) | Confirmed |

### Static Unit Test Suite Breakdown (`android/app/src/test/java/sd/potato/ews/fieldapp/`)
Verified directly from source (`13` files, `49` `@Test` annotations; no `androidTest/` directory exists):

1. `CsvAndFilterTest.kt` — `7` `@Test` methods
2. `SyncPolicyTest.kt` — `7` `@Test` methods
3. `ExpertReviewContractTest.kt` — `5` `@Test` methods
4. `DueFollowUpPolicyTest.kt` — `4` `@Test` methods
5. `GeoJsonCodecTest.kt` — `4` `@Test` methods
6. `TreatmentRulesTest.kt` — `4` `@Test` methods
7. `FarmValidatorTest.kt` — `3` `@Test` methods
8. `SpatialContractTest.kt` — `3` `@Test` methods
9. `UuidGeneratorTest.kt` — `3` `@Test` methods
10. `VisitRulesTest.kt` — `3` `@Test` methods
11. `FarmEntityMapperTest.kt` — `2` `@Test` methods (includes Phase 1.2 regression test)
12. `FarmGeoJsonExporterTest.kt` — `2` `@Test` methods
13. `NumericInputNormalizerTest.kt` — `2` `@Test` methods

---

## 3. Room Migration & Historical Schema Evidence (Task 4)

### Registered Database & Migrations (`VERIFIED_IN_WORKSPACE`)
- File: `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/AppDatabase.kt`
  - `version = 5`
  - `exportSchema = true`
  - Journal mode: `WRITE_AHEAD_LOGGING`
  - Destructive migration fallback (`fallbackToDestructiveMigration`): **NOT used** (`0` occurrences across `android/`)
  - KSP schema location (`android/app/build.gradle.kts:55`): `arg("room.schemaLocation", "$projectDir/schemas")`
- File: `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/DatabaseMigrations.kt`
  - `MIGRATION_1_2` (line `11`): creates `farm_boundaries`, `affected_areas` + `9` indexes (`ON DELETE RESTRICT` to `farms`)
  - `MIGRATION_2_3` (line `79`): creates `visits`, `visit_symptoms`, `visit_photos` + `13` indexes (`ON DELETE RESTRICT`)
  - `MIGRATION_3_4` (line `181`): creates `diagnoses`, `expert_reviews`, `review_requests`, `attachments` + `16` indexes (`ON DELETE RESTRICT`)
  - `MIGRATION_4_5` (line `309`): creates `treatments`, `treatment_followups`, `followup_photos` + `16` indexes (`ON DELETE RESTRICT`)
- All `16` registered tables:
  - **v1 base (`4`):** `farms`, `devices`, `audit_log`, `sync_queue`
  - **v2 (`+2`):** `farm_boundaries`, `affected_areas`
  - **v3 (`+3`):** `visits`, `visit_symptoms`, `visit_photos`
  - **v4 (`+4`):** `diagnoses`, `expert_reviews`, `review_requests`, `attachments`
  - **v5 (`+3`):** `treatments`, `treatment_followups`, `followup_photos`

### Historical Schema JSON Availability
| Schema Version | Expected Path | Present in Workspace? | Status |
| --- | --- | --- | --- |
| `1.json` | `android/app/schemas/sd.potato.ews.fieldapp.data.local.AppDatabase/1.json` | **NO** | `MISSING` (not fabricated) |
| `2.json` | `android/app/schemas/sd.potato.ews.fieldapp.data.local.AppDatabase/2.json` | **NO** | `MISSING` (not fabricated) |
| `3.json` | `android/app/schemas/sd.potato.ews.fieldapp.data.local.AppDatabase/3.json` | **NO** | `MISSING` (not fabricated) |
| `4.json` | `android/app/schemas/sd.potato.ews.fieldapp.data.local.AppDatabase/4.json` | **NO** | `MISSING` (not fabricated) |
| `5.json` | `android/app/schemas/sd.potato.ews.fieldapp.data.local.AppDatabase/5.json` | **NO** locally (`OWNER_REPORTED_RUN_51591189816` in CI artifact) | `MISSING_FROM_WORKSPACE` (not fabricated) |

### Migration Verification Gaps
- No `android/app/src/androidTest/` directory exists, so automated Room `MigrationTestHelper` tests (`1→2`, `2→3`, `3→4`, `4→5`) are **NOT implemented**.
- Historical schemas `1.json`–`4.json` are absent and **must NOT be fabricated**. They would need to be exported from historical commits (if available in Git history) or reconstructed under explicit review before running `MigrationTestHelper`.
- Also note: `MIGRATION_1_2`–`MIGRATION_4_5` match the exact `CREATE TABLE` definitions in `DatabaseMigrations.kt`, and `AppDatabase` registers all four migrations without destructive fallback.

---

## 4. Android Lint Classification (Task 5)

### Status of Raw Lint Report
- Owner reports `lintDebug` in run `51591189816` produced **`0` errors, `69` warnings, and `1` informational issue** (`PASSED` with exit code `0`, since AGP default does not fail on warnings/info unless `warningsAsErrors = true`).
- **BLOCKER FOR ITEMIZED CLASSIFICATION:** `android/app/build/reports/lint-results-debug.xml` (and `lint-results-debug.html` / `ci-reports/gradle-lint.log`) from run `51591189816` are **NOT present in this workspace**.
- Per strict evidence rules, **no synthetic or guessed counts summing to 69 are fabricated here**.

### Required Classification Matrix (Awaiting `lint-results-debug.xml` from Run `51591189816`)

| Severity | Category | Type | Rule IDs | Count | Status |
| --- | --- | --- | --- | --- | --- |
| `Fatal` / `Error` | Build/Correctness | Blocking defects | *(from XML)* | `0` *(owner-reported)* | `PENDING_XML_VERIFICATION` |
| `Warning` | **Dependency / Toolchain Updates** | `GradleDependency`, `NewerVersionAvailable`, `AndroidGradlePluginVersion` (non-code maintenance) | *(unverified without XML)* | `TBD` | `MISSING_FROM_WORKSPACE` |
| `Warning` | **Actual Code / Compose / API Issues** | Deprecation, Kotlin/Compose usage, API level compatibility, unused imports/code, nullability, etc. | *(unverified without XML)* | `TBD` | `MISSING_FROM_WORKSPACE` |
| `Warning` | **Resources / Localization / Accessibility** | `HardcodedText`, `ContentDescription`, `UnusedResources`, `IconMissingDensityFolder`, RTL/i18n | *(unverified without XML)* | `TBD` | `MISSING_FROM_WORKSPACE` |
| `Warning` | **Manifest / Security / Backup / Exported** | `DataExtractionRules`, `AllowBackup`, `UnusedAttribute`, `SetTextI18n`, `ObsoleteSdkInt` | *(unverified without XML)* | `TBD` | `MISSING_FROM_WORKSPACE` |
| `Informational` | Informational | Likely build/dependency/style hint (`1` reported) | *(unverified without XML)* | `1` *(owner-reported)* | `PENDING_XML_VERIFICATION` |
| **Total** | | | | **`69` warnings + `1` info** *(owner-reported)* | **Exact breakdown pending XML** |

### Ground-Truth Source Context (Verified Without Upgrading Anything)
- **No mass dependency upgrades performed** (strictly out of scope for Phase 1.4).
- Pinned versions in `android/gradle/libs.versions.toml` that typically trigger `GradleDependency`/`NewerVersionAvailable` checks include AGP `8.7.3`, Kotlin `2.0.21`, KSP `2.0.21-1.0.28`, `core-ktx:1.15.0`, `lifecycle:2.8.7`, `activity-compose:1.9.3`, `compose-bom:2024.12.01`, `navigation-compose:2.8.5`, `room:2.6.1`, `datastore:1.1.1`, `work-manager:2.10.0`, `cameraX:1.4.1`, `exifinterface:1.3.7`, `coroutines:1.9.0`, `kotlinx-serialization-json:1.7.3`, `junit:4.13.2`, `androidx.test.ext:junit:1.2.1`, `espresso-core:3.6.1`.
- No `lint { ... }` block or `lint-baseline.xml` is configured in `android/app/build.gradle.kts`.
- Resources present under `android/app/src/main/res/` are minimal (`mipmap-anydpi-v26/` adaptive icon only, `values/strings.xml`, `values/themes.xml`, `xml/data_extraction_rules.xml`, `xml/file_paths.xml`, `drawable/ic_launcher_*.xml`); Arabic UI copy is largely inline in Compose screens.

---

## 5. Release Signing Analysis (Task 6)

### Why Release Artifacts Are Unsigned (`VERIFIED_IN_WORKSPACE`)
1. **`android/app/build.gradle.kts:23-31` has NO `signingConfigs` block:**
   ```kotlin
   buildTypes {
       release {
           isMinifyEnabled = false
           proguardFiles(
               getDefaultProguardFile("proguard-android-optimize.txt"),
               "proguard-rules.pro"
           )
       }
   }
   ```
   Neither `signingConfigs.create("release")` nor `signingConfig = signingConfigs.getByName("release")` is configured.
2. **`.github/workflows/android.yml:124-142` and `:180-209` gracefully fall back to unsigned builds:**
   When any of the four GitHub Secrets is missing, step `signing` outputs `signed=false`, and step `build_release` runs plain `gradle -p android assembleRelease bundleRelease` without `-Pandroid.injected.signing.*` properties.
3. **Additional Release Hardening Gap (non-signing):**
   `isMinifyEnabled = false` (and `isShrinkResources` not enabled) in `buildTypes.release`. Even once signed, R8 shrinking/obfuscation should be evaluated and tested with `proguard-rules.pro` before any production release.

### Required Signing Configuration (Secret-Free Checklist)
Configure the following **four repository secrets** in GitHub (`Settings → Secrets and variables → Actions`) without committing any `.jks`/`.keystore` file or credential to Git:

1. `KEYSTORE_BASE64` — Base64-encoded production upload keystore (`.jks` or `.keystore`) generated offline and backed up securely outside the repo.
2. `KEYSTORE_PASSWORD` — Password for the keystore file.
3. `KEY_ALIAS` — Alias of the signing key inside the keystore.
4. `KEY_PASSWORD` — Password for that signing key alias.

**Operational Notes:**
- Keep the workflow's existing behavior of decoding `KEYSTORE_BASE64` to `$RUNNER_TEMP/release.keystore` only during the CI job and injecting credentials via `-Pandroid.injected.signing.*`.
- Optionally enable Google Play App Signing when publishing `.aab` bundles so the repository key serves strictly as an upload key.
- Never print secret values in CI logs or store them in `gradle.properties`, `local.properties`, or source control.

---

## 6. Evidence Closure Actions Required to Fully Close Phase 1.4

To close the remaining local artifact gap for run `51591189816`:
1. Download the `field-rep-ci-and-backend-handoff-reports` artifact from GitHub Actions run `51591189816` (`30dac24a19f7a7bcfb3ca2135088b8e5f3792a0f`).
2. Inspect and archive (or attach):
   - `ci-reports/ci-report.json` & `ci-reports/ci-report.md`
   - `android/app/build/reports/lint-results-debug.xml` (for exact rule-by-rule breakdown of the `69` warnings + `1` info)
   - `android/app/build/test-results/testDebugUnitTest/TEST-*.xml` (for per-case timestamps & pass evidence)
   - `android/app/schemas/sd.potato.ews.fieldapp.data.local.AppDatabase/5.json`
   - SHA-256 checksums and file sizes of the Debug & Release APK/AAB artifacts.
3. Commit `5.json` to the Android repository under `android/app/schemas/` (in an authorized commit) once reviewed, and plan a strategy for historical schema/migration testing.
