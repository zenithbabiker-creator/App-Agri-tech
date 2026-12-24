# تقرير بناء تطبيق المندوب الزراعي ونتائج الاختبارات (تسليم للباكند ولوحة التحكم)

## 1. ملخص سير العمل والتطبيق

| البند | القيمة |
| --- | --- |
| المعرّف (`applicationId`) | `sd.potato.ews.fieldapp` |
| الإصدار | `0.6.0-phase6` (`versionCode = 6`) |
| إصدارات SDK | `minSdk=26` • `targetSdk=35` • `compileSdk=35` |
| البيئة | JDK `17` • Gradle `8.9` |
| الفرع / الـ Commit | `main` / `dbfd875819f7` |
| المشغّل / رقم التشغيل | `push` / `51552466430` |
| وقت التوليد (UTC) | `2026-12-24T09:09:54.181113+00:00` |
| حالة اختبارات الوحدة | **SKIPPED** (`exit=n/a`) |
| حالة بناء Debug APK/AAB | **SKIPPED** |
| حالة بناء Release APK/AAB | **SKIPPED** |

## 2. مخرجات البناء (APK & AAB)

| الحزمة | الحالة | التوقيع | الحجم (MB) | الملف | SHA-256 |
| --- | --- | --- | --- | --- | --- |
| Debug APK | غير متوفر | `debug-signed` | 0.0 | — | — |
| Debug AAB | غير متوفر | `debug-signed` | 0.0 | — | — |
| Release APK | غير متوفر | `unsigned` | 0.0 | — | — |
| Release AAB | غير متوفر | `unsigned` | 0.0 | — | — |

> ملاحظة: حزم `Release` مبنية بدون توقيع (`unsigned`) لعدم ضبط أسرار التوقيع (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) في إعدادات المستودع. لنشرها على Google Play أضف الأسرار الأربعة وسيُوقَّع تلقائياً.

## 3. ملخص نتائج الاختبارات (Unit Tests)

- إجمالي مجموعات الاختبار (Test Suites): **0**
- إجمالي حالات الاختبار (Test Cases): **0**
- الناجحة (Passed): **0**
- الفاشلة (Failed): **0**
- الأخطاء (Errors): **0**
- المتخطّاة (Skipped): **0**
- نسبة النجاح: **0.0%**
- الزمن الكلي: **0.0 s**

## 4. تفاصيل كل اختبار (مهم لوكيل الباكند ولوحة التحكم)

لم يُعثر على ملفات JUnit XML في `android/app/build/test-results/testDebugUnitTest/`.

## 5. مرجع تسليم الباكند ولوحة التحكم (Backend & Admin Dashboard Handoff)

- ملف عقد الـ REST API الكامل: **`android/docs/API_CONTRACT.md`**
- إصدار قاعدة بيانات Room: **`v5`** • الهجرات المسجلة: `MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5`
- جداول SQLite (`16`): `affected_areas, attachments, audit_log, devices, diagnoses, expert_reviews, farm_boundaries, farms, followup_photos, review_requests, sync_queue, treatment_followups, treatments, visit_photos, visit_symptoms, visits`
- التقرير البرمجي القابل للقراءة الآلية: **`ci-reports/ci-report.json`** (داخل أرتيفاكت التقارير).

### نقاط الاتصال المطلوب تنفيذها في الباكند

| Method | Endpoint | الوظيفة |
| --- | --- | --- |
| `POST` | `/api/v1/field/sync/push` | Idempotent JSON record push (uses Idempotency-Key, X-Installation-Id, returns 409 on conflict) |
| `POST` | `/api/v1/field/media/upload` | Binary image/attachment upload (uses X-Entity-Type, X-Entity-Id, X-Content-SHA256) |
| `GET` | `/api/v1/field/reviews/pull` | Read-only pull of diagnoses, expertReviews, and reviewRequests filtered by installationId & since |

### القيم الثابتة (Domain Enums) المستخرجة من `FieldEnums.kt`

- **`AffectedAreaType`**: `SYMPTOMATIC, SUSPECTED, APPARENTLY_IMPROVED, NEEDS_FOLLOWUP`
- **`BoundarySource`**: `GPS_WALK, MAP_DRAW, FARMER_ESTIMATE, APPROXIMATE_POINT_ONLY, IMPORTED, UNKNOWN`
- **`ConditionCategory`**: `DISEASE, PEST, NUTRIENT_DEFICIENCY, WATER_STRESS, ENVIRONMENTAL_STRESS, OTHER, UNKNOWN`
- **`ConfidenceLevel`**: `HIGH, MEDIUM, LOW, UNKNOWN`
- **`DiagnosisMethod`**: `IMAGE_AND_FIELD_REVIEW, FIELD_INSPECTION, LAB_ANALYSIS, OTHER, UNKNOWN`
- **`DiagnosisStatus`**: `UNEXAMINED, SUSPECTED, CONFIRMED, NO_CONFIRMED_DISEASE, INSUFFICIENT_DATA`
- **`ExpertReviewWorkflowStatus`**: `LOCAL_DRAFT, READY_TO_SEND, PENDING_SYNC, RECEIVED_BY_SERVER, PENDING_EXPERT_REVIEW, UNDER_REVIEW, EXPERT_REQUESTED_MORE_INFO, RETURNED_TO_REP, REVIEWED_UNCONFIRMED, DIAGNOSIS_CONFIRMED, CLOSED`
- **`FollowUpOutcome`**: `APPARENT_IMPROVEMENT, PARTIAL_RECOVERY, NO_CHANGE, WORSENING, UNKNOWN`
- **`GeometryType`**: `POINT, POLYGON`
- **`LocationQuality`**: `EXACT, GOOD_APPROXIMATE, WEAK_APPROXIMATE, APPROXIMATE_ONLY`
- **`PhotoSlotType`**: `FIELD_OVERVIEW, WHOLE_PLANT, LEAF, STEM, TUBER, ADDITIONAL_DETAIL`
- **`PlantingDatePrecision`**: `EXACT_DAY, WEEK_ESTIMATE, MONTH_ESTIMATE, SEASON_ESTIMATE, UNKNOWN`
- **`PotatoGrowthStage`**: `EMERGENCE, VEGETATIVE, TUBER_INITIATION, TUBER_BULKING, MATURATION, HARVEST, UNKNOWN`
- **`ReviewRequestStatus`**: `OPEN_AWAITING_REP, RESPONDED_PENDING_SYNC, SENT_TO_EXPERT, CLOSED`
- **`SymptomCategory`**: `LEAF, STEM, TUBER, CANOPY, SOIL_OR_WATER, NUTRIENT, OTHER`
- **`SymptomSeverity`**: `LOW, MODERATE, HIGH, UNKNOWN`
- **`SymptomStatus`**: `NO_VISIBLE_SYMPTOMS, EARLY_SYMPTOMS, CLEAR_SYMPTOMS, APPARENT_RECOVERY, UNKNOWN`
- **`SyncStatus`**: `LOCAL_ONLY, PENDING_UPLOAD, UPLOADING, UPLOADED, FAILED, CONFLICT`
- **`TreatmentSource`**: `EXPERT_RECOMMENDATION, LOCAL_EXTENSION, FARMER_DECISION, UNKNOWN`
- **`TreatmentStatus`**: `PLANNED, APPLIED, IN_PROGRESS, COMPLETED, CANCELLED`
- **`TreatmentType`**: `FUNGICIDE, BACTERICIDE, INSECTICIDE, BIOLOGICAL, FERTILIZER_OR_NUTRIENT, IRRIGATION_ADJUSTMENT, CULTURAL_PRACTICE, OTHER`
- **`UserRole`**: `FIELD_REPRESENTATIVE, AGRICULTURAL_EXPERT, ADMINISTRATOR`
