# Phase 1 — Dependency Remediation & Toolchain Audit

## 1. Verified Dependency Fix

- **File Modified:** `android/gradle/libs.versions.toml` (line 36)
- **Before (invalid Maven group):**
  ```toml
  androidx-material-icons-extended = { group = "androidx.compose.material.icons", name = "material-icons-extended" }
  ```
- **After (valid Maven group managed by `compose-bom:2024.12.01`):**
  ```toml
  androidx-material-icons-extended = { group = "androidx.compose.material", name = "material-icons-extended" }
  ```
- **Why kept (not removed):** Static scan confirmed **47 unique `Icons.*` references** across Compose screens, `CommonComponents.kt`, and `CameraXCaptureDialog.kt`, including extended icons (`Agriculture`, `AssignmentLate`, `CalendarMonth`, `CloudDone`, `CloudOff`, `Healing`, `MedicalServices`, `MyLocation`, `PhotoCamera`, `Schedule`, `Shield`, `Sync`, `WarningAmber`, `HelpOutline`, `ListAlt`, etc.).
- **No arbitrary version added:** Relies on existing `platform(libs.androidx.compose.bom)` (`2024.12.01`) in `android/app/build.gradle.kts:66`, preserving the exact Compose stack.
- **Residual occurrence check:** `grep 'material\.icons'` across all Gradle/TOML files returned only `implementation(libs.androidx.material.icons.extended)` in `android/app/build.gradle.kts:71` (the valid catalog alias).

---

## 2. Full Version Catalog Audit (`android/gradle/libs.versions.toml`)

| Alias / Plugin | Coordinate | Version | Managed By | Static Audit |
| --- | --- | --- | --- | --- |
| `agp` (plugin) | `com.android.application` | `8.7.3` | explicit | Valid |
| `kotlin` (plugins) | `org.jetbrains.kotlin.{android,plugin.compose,plugin.serialization}` | `2.0.21` | explicit | Valid |
| `ksp` (plugin) | `com.google.devtools.ksp` | `2.0.21-1.0.28` | explicit | Matches Kotlin `2.0.21` |
| `androidx-core-ktx` | `androidx.core:core-ktx` | `1.15.0` | explicit | Valid |
| `androidx-lifecycle-*` | `androidx.lifecycle:lifecycle-runtime-{ktx,compose}`, `lifecycle-viewmodel-compose` | `2.8.7` | explicit | Valid |
| `androidx-activity-compose` | `androidx.activity:activity-compose` | `1.9.3` | explicit | Valid |
| `androidx-compose-bom` | `androidx.compose:compose-bom` | `2024.12.01` | explicit | Valid |
| `androidx-ui*` | `androidx.compose.ui:{ui,ui-graphics,ui-tooling,ui-tooling-preview,ui-test-manifest,ui-test-junit4}` | BOM | Compose BOM | Valid |
| `androidx-material3` | `androidx.compose.material3:material3` | BOM | Compose BOM | Valid |
| `androidx-material-icons-extended` | `androidx.compose.material:material-icons-extended` | BOM | Compose BOM | **FIXED** |
| `androidx-navigation-compose` | `androidx.navigation:navigation-compose` | `2.8.5` | explicit | Valid |
| `androidx-room-*` | `androidx.room:room-{runtime,ktx,compiler,testing}` | `2.6.1` | explicit | Valid |
| `androidx-datastore-preferences` | `androidx.datastore:datastore-preferences` | `1.1.1` | explicit | Valid |
| `androidx-work-runtime-ktx` | `androidx.work:work-runtime-ktx` | `2.10.0` | explicit | Valid |
| `androidx-camera-*` | `androidx.camera:camera-{core,camera2,lifecycle,view}` | `1.4.1` | explicit | Valid |
| `androidx-exifinterface` | `androidx.exifinterface:exifinterface` | `1.3.7` | explicit | Valid |
| `kotlinx-coroutines-*` | `org.jetbrains.kotlinx:kotlinx-coroutines-{android,test}` | `1.9.0` | explicit | Valid |
| `kotlinx-serialization-json` | `org.jetbrains.kotlinx:kotlinx-serialization-json` | `1.7.3` | explicit | Valid |
| `junit` | `junit:junit` | `4.13.2` | explicit | Valid |
| `androidx-junit` | `androidx.test.ext:junit` | `1.2.1` | explicit | Valid |
| `androidx-espresso-core` | `androidx.test.espresso:espresso-core` | `3.6.1` | explicit | Valid |

No Retrofit or OkHttp is used; networking uses standard JDK `HttpURLConnection`.

---

## 3. Verification Status & Additional Remediation in Phase 1

- **Gradle resolution verification:** **NOT VERIFIED** locally (container lacks JDK/Gradle/Android SDK). Must be verified by pushing to GitHub Actions (`.github/workflows/android.yml`).
- **Additional confirmed defects remediated in Phase 1:**
  1. `android/app/src/main/java/sd/potato/ews/fieldapp/data/remote/SyncApiClient.kt`: added optional `originalSha256Checksum` → `X-Original-SHA256` header and URL-encoded `installationId` query parameter in `pullExpertReviews`.
  2. `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/OfflineFirstSyncRepository.kt`: fixed `X-Content-SHA256` mismatch by computing SHA-256 on the actual uploaded file bytes (compressed JPEG when selected) while preserving `photo.sha256Checksum` in `X-Original-SHA256`.
  3. `.github/workflows/android.yml`: added explicit `total_tests > 0` enforcement guard (zero executed tests can never report `PASS`) and optional `lintDebug` log capture.
  4. Earlier local static audit also fixed constructor mismatches in `CsvAndFilterTest.kt` (`VisitPhoto`) and `FarmGeoJsonExporterTest.kt` (`FarmBoundary`, `AffectedArea`).
