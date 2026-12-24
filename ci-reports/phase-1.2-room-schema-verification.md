# Phase 1.2 — Room Schema Verification

## 1. Evidence Separation
- **Static inspection:** Completed directly on `AppDatabase.kt`, `DatabaseMigrations.kt`, and `android/app/build.gradle.kts`.
- **Local execution (KSP schema generation):** **NOT EXECUTED** (missing JDK/Gradle/Android SDK).
- **GitHub Actions execution:** **NOT EXECUTED YET** (pending push to GitHub).

## 2. Configuration Verification (Static Inspection)
- `AppDatabase.kt`:
  - `version = 5`
  - `exportSchema = true`
  - `JournalMode.WRITE_AHEAD_LOGGING`
  - 16 registered entities; zero `fallbackToDestructiveMigration()` calls.
  - Explicit migrations registered: `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`, `MIGRATION_4_5`.
- `android/app/build.gradle.kts`:
  - `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`
  - `ksp { arg("room.incremental", "true") }`
- Database version and migrations were **NOT** modified in Phase 1.2.

## 3. Exported Schema Files Status
- `android/app/schemas/` currently: **MISSING (`0` files)**.
- No schema JSON was fabricated; no historical `1.json`–`4.json` schemas were invented.
- **Exact missing requirement:** A successful Gradle/KSP compilation (`testDebugUnitTest` or `assembleDebug`) on GitHub Actions or Android Studio to emit `android/app/schemas/sd.potato.ews.fieldapp.data.local.AppDatabase/5.json`.
- `.github/workflows/android.yml` automatically uploads `android/app/schemas/` inside the `field-rep-ci-and-backend-handoff-reports` artifact so the real `5.json` file can be downloaded and committed to the repository.
