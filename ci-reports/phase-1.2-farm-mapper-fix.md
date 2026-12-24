# Phase 1.2 — FarmEntityMapper Targeted Fix

## 1. Evidence Separation
- **Static inspection:** Completed directly on workspace files.
- **Local execution (Gradle/JUnit):** **NOT EXECUTED** (JDK, Gradle, and Android SDK are unavailable in this container).
- **GitHub Actions execution:** **NOT EXECUTED YET** (this container has no `.git` remote connection and cannot push to GitHub).

## 2. Exact Source Correction
- **File:** `android/app/src/main/java/sd/potato/ews/fieldapp/data/mapper/FarmEntityMapper.kt` (line 57, inside `FarmEntity.toDomain()`).
- **Before (unresolved reference):**
  ```kotlin
  locationCapturedAtEpochMs = locationCapturedAtEpochMs,
  ```
- **After (corrected to match `FarmEntity.locationCapturedAt`):**
  ```kotlin
  locationCapturedAtEpochMs = locationCapturedAt,
  ```

## 3. Consistency Verification (Static Inspection)
- `FarmEntity.kt:58`: `val locationCapturedAt: Long?` (`@ColumnInfo(name = "location_captured_at")`).
- `FarmModels.kt:24`: `val locationCapturedAtEpochMs: Long? = null`.
- `FarmEntityMapper.kt:91` (`Farm.toEntity()`): already correctly uses `locationCapturedAt = locationCapturedAtEpochMs`.
- `VisitEntityMapper.kt:84` (`VisitEntity.toDomain()`): already correctly uses `locationCapturedAtEpochMs = locationCapturedAt`.
- Nullable `Long?` semantics preserved. No unrelated mappers, entities, Room schemas, or database versions were modified.

## 4. Regression Test Added
- **File:** `android/app/src/test/java/sd/potato/ews/fieldapp/FarmEntityMapperTest.kt`
- Updated existing round-trip test to assert `locationCapturedAtEpochMs`.
- Added focused test `` `maps nullable locationCapturedAt accurately in both directions` `` verifying both `null` and non-null `Long` values across `Farm.toEntity()` and `FarmEntity.toDomain()`.
- **Execution status:** Static syntax/constructor check only (`49` total static `@Test` methods across `13` suites; `0` executed locally).
