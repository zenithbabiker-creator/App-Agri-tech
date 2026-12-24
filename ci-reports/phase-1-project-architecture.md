# Phase 1 — Project Architecture & Three-System Boundary Inventory

- **Project:** `App-Agri-tech`
- **Repository:** `https://github.com/zenithbabiker-creator/App-Agri-tech` (branch `main`)
- **System Audited:** SYSTEM A — Android Field Representative Application (`sd.potato.ews.fieldapp`)
- **Audit Scope:** Android repository only. Zero Backend or Admin Dashboard code created here.
- **Evidence Classification:** All entries below marked `VERIFIED FACT` were read directly from disk inside this workspace container. Items marked `NOT VERIFIED` require JDK/Gradle/Android SDK execution on GitHub Actions or Android Studio.

---

## 1. Three-System Isolation Boundaries (VERIFIED REQUIREMENT)

| System | Role | Repository / Workspace | Status in Phase 1 |
| --- | --- | --- | --- |
| **SYSTEM A** | Android Field Representative Application (`sd.potato.ews.fieldapp`) | This repository (`android/`) | Audited & remediated locally; awaiting CI/Gradle verification |
| **SYSTEM B** | New Central Backend | Separate repository (isolated workspace) | **NOT IMPLEMENTED** — handoff spec in `ci-reports/phase-1-backend-handoff.md` |
| **SYSTEM C** | New Admin Dashboard | Separate repository (isolated workspace) | **NOT IMPLEMENTED** — handoff spec in `ci-reports/phase-1-dashboard-handoff.md` |

No code, contracts, credentials, or deployment configs from any earlier project are imported or referenced.

---

## 2. Verified Application Baseline

| Field | Value (Verified from Source) | Source File |
| --- | --- | --- |
| `applicationId` / `namespace` | `sd.potato.ews.fieldapp` | `android/app/build.gradle.kts` |
| `versionCode` | `6` | `android/app/build.gradle.kts` |
| `versionName` | `0.6.0-phase6` | `android/app/build.gradle.kts` |
| `minSdk` / `targetSdk` / `compileSdk` | `26` / `35` / `35` | `android/app/build.gradle.kts` |
| Java / Kotlin JVM Target | `17` | `android/app/build.gradle.kts` |
| Gradle Modules | `:app` (single module) | `android/settings.gradle.kts` |
| Root Project Name | `AlMandoobAlZiraei` | `android/settings.gradle.kts` |
| Gradle Distribution (Wrapper props) | `gradle-8.9-bin.zip` | `android/gradle/wrapper/gradle-wrapper.properties` |
| Gradle Wrapper Scripts (`gradlew`, `gradle-wrapper.jar`) | **MISSING** | Only `gradle-wrapper.properties` exists |
| Entry Point (`Application`) | `FieldAppApplication` | `android/app/src/main/AndroidManifest.xml` |
| Entry Point (`Activity`) | `MainActivity` | `android/app/src/main/AndroidManifest.xml` |
| UI Architecture | Jetpack Compose + Material 3 + RTL Arabic (`supportsRtl="true"`) | `AndroidManifest.xml`, `ui/` |
| State Management | MVVM (`ViewModel` + `StateFlow` + `ViewModelFactory`) | `ui/viewmodel/` |
| DI Container | Manual constructor DI (`AppContainer`) | `core/di/AppContainer.kt` |
| Local DB | Room `2.6.1`, SQLite WAL, `version = 5`, `exportSchema = true` | `data/local/AppDatabase.kt` |
| Preferences | DataStore Preferences `1.1.1` (`al_mandoob_preferences`) | `core/datastore/AppPreferencesDataStore.kt` |
| Background Work | WorkManager `2.10.0` (6h periodic + immediate one-time) | `data/sync/SyncWorker.kt` |
| Networking | JDK `HttpURLConnection` (no Retrofit/OkHttp) | `data/remote/SyncApiClient.kt` |
| Serialization | `kotlinx-serialization-json` `1.7.3` | `gradle/libs.versions.toml` |
| Camera / EXIF | CameraX `1.4.1`, ExifInterface `1.3.7` | `gradle/libs.versions.toml` |
| Backup Security | `allowBackup="false"` + `data_extraction_rules.xml` | `AndroidManifest.xml` |
| File Sharing | `FileProvider` (`${applicationId}.fileprovider`, `filesDir/exports/`) | `AndroidManifest.xml`, `res/xml/file_paths.xml` |
| Permissions | `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `CAMERA`, `INTERNET`, `ACCESS_NETWORK_STATE` | `AndroidManifest.xml` |

---

## 3. Source Code Inventory (`android/app/src/main/java/sd/potato/ews/fieldapp/`)

| Layer | Exact Path | `.kt` Files | Purpose | Implementation Status | Verification Status |
| --- | --- | --- | --- | --- | --- |
| Entry & DI | `core/di/AppContainer.kt`, `FieldAppApplication.kt`, `MainActivity.kt` | — | App bootstrap and lazy dependency wiring | `IMPLEMENTED` | `NOT VERIFIED` (no JDK/Gradle) |
| Identity & Prefs | `core/id/UuidGenerator.kt`, `core/datastore/AppPreferencesDataStore.kt` | 2 | RFC 9562 UUID v7, UUID v4 `installationId`, `SD-XXXX-XXXX` code, prefs | `IMPLEMENTED` | `NOT VERIFIED` |
| Location & GeoJSON | `core/location/*.kt`, `core/geo/GeoJsonCodec.kt`, `FarmGeoJsonExporter.kt` | 4 | Android Location API offline GPS, RFC 7946 GeoJSON codec & export | `IMPLEMENTED` | `NOT VERIFIED` |
| Media & Storage | `core/media/PhotoStorageManager.kt` | 1 | App-private durable originals + compressed JPEG copies + SHA-256 + safe cache clear | `IMPLEMENTED` | `NOT VERIFIED` |
| Export & Utils | `core/export/CsvReportExporter.kt`, `LocalBackupExporter.kt`, `LocalFileSharer.kt`, `core/util/*.kt` | 5 | UTF-8 BOM CSV, JSON backup, `FileProvider` sharing, Arabic-Indic numeral normalization | `IMPLEMENTED` | `NOT VERIFIED` |
| Room Database | `data/local/AppDatabase.kt`, `DatabaseMigrations.kt`, `converter/RoomTypeConverters.kt` | 3 | Room `v5`, 16 entities, 4 migrations (`1→5`), `exportSchema = true` | `IMPLEMENTED` | `NOT VERIFIED` |
| Room Entities | `data/local/entity/*.kt` | 8 | 16 `@Entity` classes across farms, spatial, visits, reviews, treatments, sync/audit/devices | `IMPLEMENTED` | `NOT VERIFIED` |
| Room DAOs | `data/local/dao/*.kt` | 6 | 16 DAO interfaces (`DiagnosisDao` & `ExpertReviewDao` read-only for UI) | `IMPLEMENTED` | `NOT VERIFIED` |
| Mappers & Sync DTOs | `data/mapper/*.kt` | 5 | Room ↔ Domain mapping + 11 `@Serializable` `*SyncPayload` DTOs | `IMPLEMENTED` | `NOT VERIFIED` |
| Network Client | `data/remote/SyncApiClient.kt` | 1 | `HttpURLConnection` REST client (3 endpoints, zero hardcoded secrets/URLs) | `PARTIALLY IMPLEMENTED` (no auth header, no pull pagination) | `NOT VERIFIED` |
| Repositories | `data/repository/*.kt` | 5 | Offline-first CRUD + atomic `audit_log` + `sync_queue` writes | `IMPLEMENTED` | `NOT VERIFIED` |
| Sync Engine | `data/sync/OfflineFirstSyncRepository.kt`, `SyncWorker.kt` | 2 | Idempotent push, media upload (remediated SHA-256), read-only expert pull, WorkManager | `PARTIALLY IMPLEMENTED` (no auth/conflict resolution UI merge) | `NOT VERIFIED` |
| Domain Models & Rules | `domain/model/*.kt`, `domain/repository/*.kt` | 15 | 22 enums, validation rules, `LocationQualityPolicy`, `DueFollowUpPolicy`, `FieldListFilters` | `IMPLEMENTED` | `NOT VERIFIED` |
| Navigation & Theme | `ui/navigation/AppNavigation.kt`, `ui/theme/*.kt` | 4 | Compose Navigation routes, RTL Arabic Material 3 theme | `IMPLEMENTED` | `NOT VERIFIED` |
| UI Components / Media / Map | `ui/components/CommonComponents.kt`, `ui/camera/CameraXCaptureDialog.kt`, `ui/map/OfflineFieldMapCanvas.kt` | 3 | Shared badges, CameraX capture dialog, offline canvas field map | `IMPLEMENTED` | `NOT VERIFIED` |
| Compose Screens | `ui/screens/*.kt` | 15 | Home, FarmList/Detail/Register, FarmMap, VisitList/Detail, ExpertRequests, ReviewRequestResponse, TreatmentList/Detail, DueFollowUps, SyncCenter, Settings, FieldGuide | `IMPLEMENTED` | `NOT VERIFIED` |
| ViewModels | `ui/viewmodel/*.kt` | 12 | 14 `ViewModel` classes + `ViewModelFactory` | `IMPLEMENTED` | `NOT VERIFIED` |
| Unit Tests | `android/app/src/test/java/sd/potato/ews/fieldapp/*.kt` | 13 | 48 `@Test` methods across 13 suites | `IMPLEMENTED` | `NOT VERIFIED` (0 executed in CI so far) |
| Instrumented / Migration Tests | `android/app/src/androidTest/` | 0 | **MISSING** — no Room migration or Compose UI tests | `NOT IMPLEMENTED` | — |
| Authentication | Login / token refresh / `Authorization` header | 0 | **MISSING** — only `X-Installation-Id` exists locally | `NOT IMPLEMENTED` | — |

---

## 4. Commit & Report Identity Discrepancy (VERIFIED)

- Local container has **no `.git` directory**, **no `java`/`gradle`/`sdkmanager`**, and **no GitHub API access**.
- Archived `ci-report.json` supplied earlier reported `runId = 51556003075`, `commitSha = 02cb75f4e21a99eeba571bb90549823a7ea8db29` (branch `main`).
- Separate GitHub Actions URL supplied in Phase 1 prompt references `runId = 51581598918`.
- **UNRESOLVED:** Cannot confirm from disk alone which exact commit triggered `runId = 51581598918` or whether it already included the `libs.versions.toml` fix. Evidence from `51556003075` and `51581598918` must NOT be conflated.

---

## 5. Toolchain Versions (Verified from Project Files)

| Component | Version | Source |
| --- | --- | --- |
| Gradle (CI & wrapper props) | `8.9` | `gradle-wrapper.properties`, `.github/workflows/android.yml` |
| Android Gradle Plugin (AGP) | `8.7.3` | `android/gradle/libs.versions.toml` |
| Kotlin Gradle Plugin | `2.0.21` | `android/gradle/libs.versions.toml` |
| KSP | `2.0.21-1.0.28` | `android/gradle/libs.versions.toml` |
| Compose BOM | `2024.12.01` | `android/gradle/libs.versions.toml` |
| Navigation Compose | `2.8.5` | `android/gradle/libs.versions.toml` |
| Room | `2.6.1` | `android/gradle/libs.versions.toml` |
| WorkManager | `2.10.0` | `android/gradle/libs.versions.toml` |
| CameraX | `1.4.1` | `android/gradle/libs.versions.toml` |
| ExifInterface | `1.3.7` | `android/gradle/libs.versions.toml` |
| DataStore Preferences | `1.1.1` | `android/gradle/libs.versions.toml` |
| Coroutines | `1.9.0` | `android/gradle/libs.versions.toml` |
| `kotlinx-serialization-json` | `1.7.3` | `android/gradle/libs.versions.toml` |
| JUnit | `4.13.2` | `android/gradle/libs.versions.toml` |
| JDK (configured in CI) | `17` (Temurin; embedded report cited `17.0.21.1`) | `.github/workflows/android.yml` |
| Gradle Embedded Kotlin | `1.9.23` (per owner's `env-check.log` — distinct from project KGP `2.0.21`) | Owner-supplied report (inference: not re-run locally) |
