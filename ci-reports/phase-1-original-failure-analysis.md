# Phase 1 — Original Build Failure Analysis

## 1. Evidence Scope & Discrepancy Tracking

| Evidence Source | `runId` | `commitSha` | Status |
| --- | --- | --- | --- |
| First archived report (user upload `ci-report_fa5dc93c.json`) | `51552466430` | `dbfd875819f7ebf35a5347e2b990b8fccb20b5e4` | All build/test steps `SKIPPED` (`exit=n/a`) due to earlier setup failure (`android-actions/setup-android@v3`) |
| Second archived report (owner paste) | `51556003075` | `02cb75f4e21a99eeba571bb90549823a7ea8db29` | Environment setup `SUCCESS/SUCCESS/SUCCESS/SUCCESS`; `unitTests`, `debugBuild`, `releaseBuild` ALL `FAILED (exit=1)` on dependency resolution |
| GitHub Actions URL cited in Phase 1 prompt | `51581598918` | **UNRESOLVED (no GitHub API / `.git` access locally)** | Cannot inspect directly from this container |

> **Strict Separation Rule:** Facts from `51552466430`, `51556003075`, and `51581598918` are tracked separately and never merged.

---

## 2. Verified Root Cause (`runId = 51556003075`, `commitSha = 02cb75f4e21a...`)

- **Classification:** **Gradle dependency resolution failure** — **NOT** a Kotlin source compilation error.
- **Exact Error Message:**
  ```text
  Caused by: org.gradle.internal.resolve.ModuleVersionNotFoundException:
  Could not find androidx.compose.material.icons:material-icons-extended:.
  Required by:
      project :app
  ```
- **Why the version string was empty (`:.`):**
  1. `android/app/build.gradle.kts:66` imports `implementation(platform(libs.androidx.compose.bom))` (`androidx.compose:compose-bom:2024.12.01`).
  2. `android/app/build.gradle.kts:71` declares `implementation(libs.androidx.material.icons.extended)`.
  3. Previously, `android/gradle/libs.versions.toml:36` declared:
     ```toml
     androidx-material-icons-extended = { group = "androidx.compose.material.icons", name = "material-icons-extended" }
     ```
  4. The Maven group `androidx.compose.material.icons` does **not** exist in Google Maven and is **not** constrained by `compose-bom`. The valid Maven coordinate managed by `compose-bom:2024.12.01` is:
     `androidx.compose.material:material-icons-extended`.
  5. Because the version was omitted (expected from the BOM) and the wrong group matched no BOM entry, Gradle resolved the version as empty (`""`), causing immediate failure in `:app:checkDebugAarMetadata`, `:app:checkReleaseAarMetadata`, and `testDebugUnitTest` dependency resolution before Kotlin compilation, KSP, Room schema export, or unit tests could execute.

---

## 3. Impact on Test & Artifact Evidence

Because dependency resolution failed first:
- Executed JUnit suites: **0**
- Executed test cases: **0**
- Kotlin compilation: **NOT REACHED**
- KSP / Room schema generation: **NOT REACHED**
- Debug APK / AAB: **NOT BUILT**
- Release APK / AAB: **NOT BUILT**

Prior static Python checks performed locally are **syntax/structural checks only** and do NOT substitute for Gradle/JUnit execution.

---

## 4. Secondary Verified Technical Findings Discovered During Phase 1 Audit

1. **Media upload SHA-256 mismatch (FIXED in this phase):**
   - `PhotoStorageManager.kt` computes `sha256Checksum` on the **original full-resolution JPEG**.
   - `OfflineFirstSyncRepository.kt` previously uploaded the **compressed JPEG** (when present) while sending `X-Content-SHA256: photo.sha256Checksum` (the original file hash).
   - Fixed by computing the SHA-256 of the actual uploaded file bytes for `X-Content-SHA256` and also sending `X-Original-SHA256` with the original full-res hash.
2. **Gradle Wrapper scripts missing:**
   - `android/gradlew`, `android/gradlew.bat`, and `android/gradle/wrapper/gradle-wrapper.jar` do not exist; only `gradle-wrapper.properties` exists. CI uses `gradle/actions/setup-gradle@v4` with `gradle-version: "8.9"`.
3. **Authentication header missing:**
   - `HttpSyncApiClient` sends no `Authorization` header (only `X-Installation-Id` and `Idempotency-Key`).
4. **Pull endpoint lacks pagination:**
   - `GET /api/v1/field/reviews/pull` has no `limit`/`cursor`/`hasMore` handling.
5. **No Room migration tests / `androidTest/`:**
   - `android/app/src/androidTest/` does not exist yet.
6. **Documentation discrepancy in `android/docs/API_CONTRACT.md`:**
   - Lists `"operation": "CREATE | UPDATE | RESPOND"`, whereas actual emitted operations are entity-specific (e.g., `CREATE_FARM`, `UPDATE_FARM`, `CREATE_VISIT_SYMPTOM`, `UPLOAD_VISIT_PHOTO`, `SUBMIT_REVIEW_REQUEST_RESPONSE`).
7. **Nomenclature discrepancy in Phase 1 prompt:**
   - Prompt cited `POOR_APPROXIMATE` for `<=35m`; actual source (`FieldEnums.kt`, `SpatialModels.kt`, `SpatialContractTest.kt`) uses **`WEAK_APPROXIMATE`**.
