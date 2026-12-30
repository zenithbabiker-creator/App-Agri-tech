# APP-AGRI-TECH — ANDROID PHASE 1.8
# مصفوفة الاعتماديات والفصل بين الإصلاحات المحلية والتغييرات العقدية

- **المسار:** `docs/reference/ANDROID_PHASE_1_8_DEPENDENCY_MATRIX.md`
- **مرتبط بـ:** `docs/reference/ANDROID_PHASE_1_8_IMPLEMENTATION_READINESS_PLAN.md`
- **الوضع:** `READ-ONLY PLANNING — NO CODE CHANGES`
- **ملاحظة:** لا تفترض هذه المصفوفة أي موافقة من Backend أو Dashboard أو المالك لم ترد صراحةً، ولا تفترض وجود JDK/SDK/Git/CI في مساحة العمل الحالية.

---

## 1. مصفوفة الفصل بين التنفيذ المحلي والتنسيق الخارجي

| المرحلة | البند | النطاق | الملفات المتأثرة مستقبلاً (دون تعديل الآن) | يعتمد على مرحلة سابقة؟ | ترحيل Room؟ | قرار مالك؟ | عقد/موافقة Backend؟ | عائق بيئة/أدلة؟ | الجاهزية |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| **R1** | **C** — SQL exclusion ومنع Queue Starvation | محلي بالكامل (`SYSTEM A`) | `AuditAndSyncDao.kt`, `OfflineFirstSyncRepository.kt`, `SyncModels.kt`, `SyncCenterViewModel.kt`, اختبارات جديدة | لا | لا | لا *(اختياري: عرض تنبيه UI)* | لا | JDK/Gradle/wrapper + أداة اختبار Room | **جاهزة للتصميم والتنفيذ المحلي** |
| **R2** | **F1** — تحقق وجود `visitId` وتطابق `farmId` | محلي بالكامل (`SYSTEM A`) | `OfflineFirstSpatialRepository.kt`, اختبارات `F1` جديدة | لا | لا | لا | لا | JDK/Gradle/wrapper + أداة اختبار Room | **جاهزة للتصميم والتنفيذ المحلي** |
| **R3** | **D1** (إبلاغ فشل Pull) + **E1a** (فصل `retryable` عن `permanent` + قراءة `Retry-After`) | محلي بالكامل (`SYSTEM A`) | `SyncModels.kt`, `SyncApiClient.kt`, `OfflineFirstSyncRepository.kt`, `SyncWorker.kt`, `SyncCenterViewModel.kt`, اختبارات Unit/`MockWebServer` | يفضَّل بعد **R1** | لا | لا *(اختياري: حد سقف `Retry-After`)* | لا *(اختياري: إرسال `Retry-After` من الخادم)* | JDK/Gradle/wrapper + `mockwebserver` + `work-testing` | **جاهزة للتصميم والتنفيذ المحلي** |
| **R4** | **B** — بروتوكول `Claim → Network → Conditional Commit` + `Mutex` + استرداد `UPLOADING` العالق + حماية `deleteLocalPhotoBeforeUpload` | محلي (`SYSTEM A`) مع قرار سياسة واحد | `AuditAndSyncDao.kt`, `VisitDao.kt`, `ReviewDao.kt`, `TreatmentDao.kt`, `OfflineFirstSyncRepository.kt`, `OfflineFirstVisitRepository.kt`, `SyncModels.kt`, اختبارات تزامن | يفضَّل بعد **R1** و**R3** | لا *(مؤقتاً باستخدام `updated_at`)* | **نعم (جزئياً):** سياسة `RETAKE_PHOTO` (`cancel` مقابل `archive`)، وحذف صف `sync_queue` مقابل إضافة `CANCELLED` إلى `SyncStatus` | **لا للحماية الداخلية**؛ **نعم** لسياسة الخادم مع `isActive=false` و`Idempotency-Key` | JDK/Gradle/wrapper + أداة اختبار Room/التزامن | **جاهزة جزئياً** *(الحماية الأساسية غير محجوبة بالباكند؛ سياسة `RETAKE_PHOTO` معلّقة)* |
| **R5** | **F2** (`FOREIGN KEY(visit_id)`) + **E2** (`next_retry_at`) + **D2** (`pending_server_records`) | محلي مع ترحيل مخطط (`v5 → v6`) | `AppDatabase.kt`, `DatabaseMigrations.kt`, `SpatialEntities.kt`, `SyncQueueEntity.kt`, كيان/DAO جديد لـ `pending_server_records`, `AuditAndSyncDao.kt`, `OfflineFirstSyncRepository.kt`, `AppPreferencesDataStore.kt` | **R1**, **R2**, **R3**, **R4** | **نعم (`v5 → v6`)** | **نعم:** سياسة `onDelete` (`RESTRICT` vs `SET_NULL`)، معالجة يتامى الأجهزة الحية، سقف/احتفاظ `pending_server_records`، تضمينه في التصدير المحلي، مهلة `ORPHAN_PERMANENT` | لا للترحيل المحلي؛ يتكامل لاحقاً مع **R7** | **نعم:** مخططات Room `1.json`–`5.json` مفقودة + JDK/SDK لـ `MigrationTestHelper` | **محجوبة (`BLOCKED`)** |
| **R6** | **E1b** — مصادقة فعلية + فصل `401` و`403` | مشترك (`SYSTEM A` ↔ `SYSTEM B`) | `SyncModels.kt`, `SyncApiClient.kt`, `OfflineFirstSyncRepository.kt`, طبقة تخزين توكن/شاشة دخول مستقبلية، `SyncPolicyTest.kt:58-59`, `API_CONTRACT.md` | **R3** | غالباً لا *(تخزين مشفّر منفصل)* | **نعم:** نموذج الحساب/الدخول/إعادة المصادقة للمندوب | **نعم:** عقد المصادقة (JWT/Session/Refresh/Device)، دلالات `401` و`403`، مخطط أخطاء `fieldErrors` | JDK/Gradle + `mockwebserver` + Git | **محجوبة (`BLOCKED`)** |
| **R7** | **D3** — Pull مرحّل (`cursor`, `limit`, `hasMore`, `tie-breaker`, `ack`) | مشترك (`SYSTEM A` ↔ `SYSTEM B`) | `SyncApiClient.kt` (`ServerPullResponseDto`), `OfflineFirstSyncRepository.kt`, `AppPreferencesDataStore.kt`, `API_CONTRACT.md` | **R3**, **R5** | ربما *(لتخزين `cursor` نصي)* | لا *(مرتبط بسياسة احتفاظ `D2`)* | **نعم:** عقد Pull الجديد، دلالات `since`/التوقيت، صلاحية النطاق لكل `installationId` | JDK/Gradle + `mockwebserver` | **محجوبة (`BLOCKED`)** |
| **R8** | **A** — عقد رفع الوسائط والبيانات الوصفية | مشترك (`SYSTEM A` ↔ `SYSTEM B`) | `SyncApiClient.kt`, `OfflineFirstSyncRepository.kt`, `API_CONTRACT.md` *(وربما مappers/DAOs حسب الخيار المعتمد)* | **R4** | **لا غالباً** *(حسب الخيار المعتمد)* | **نعم:** الملف المضغوط مقابل الأصلي، `isActive=false`، سقف الحجم | **نعم:** اختيار البروتوكول (بدون تفضيل مسبق)، الحقول الإلزامية، `X-Original-SHA256`، `remoteFileRef`، ترتيب الأب، فشل `SHA-256` | JDK/Gradle + `mockwebserver` + Git | **محجوبة (`BLOCKED`)** |

---

## 2. سجل القرارات المعلَّقة (`Open Decisions Register`)

| المعرّف | القرار المطلوب | صاحب القرار | المراحل المحجوبة به |
| --- | --- | --- | --- |
| **OD-01** | مصير صف `sync_queue` للصورة السابقة عند `RETAKE_PHOTO` قبل الرفع: إلغاء الرفع أم رفعها كأرشيف علمي `is_active = false`؟ | مالك المشروع + Backend | **R4** (الجزء الخاص بـ `RETAKE_PHOTO`)، **R8** |
| **OD-02** | عند إلغاء رفع صورة محذوفة محلياً: حذف صف `sync_queue` مع توثيق `audit_log` أم إضافة حالة `CANCELLED` إلى `enum class SyncStatus`؟ | مالك المشروع (+ Backend إن تغيّرت القيم المتوقعة) | **R4** |
| **OD-03** | سياسة `onDelete` لمفتاح `affected_areas.visit_id` (`RESTRICT` أم `SET_NULL`) وكيفية معالجة أي صفوف يتيمة موجودة على أجهزة حية قبل الترحيل. | مالك المشروع | **R5 (F2)** |
| **OD-04** | سياسة جدول `pending_server_records`: الحد الأقصى للحجم/الصفوف، مدة الاحتفاظ بصفوف `RESOLVED`، عدد محاولات إعادة الربط قبل `ORPHAN_PERMANENT`، وتضمينه في التصدير المحلي (`LocalBackupExporter`). | مالك المشروع | **R5 (D2)** |
| **OD-05** | نموذج المصادقة الميداني: نوع التوكن/الجلسة، هل يوجد `refresh token`، مدة صلاحية الجلسة، وتجربة إعادة الدخول دون فقد بيانات أو حرق `retry_count`. | مالك المشروع + Backend | **R6 (E1b)** |
| **OD-06** | سياسة حل تعارضات `HTTP 409` (`CONFLICT`) بعد عزلها محلياً (إعادة فتح للمراجعة، قبول نسخة الخادم، أو دمج يدوي). | مالك المشروع + Backend | لا تحجب `R1–R4`؛ تحجب إغلاق **R6** الكامل |
| **OD-07** | بروتوكول رفع الوسائط النهائي (مقارنة محايدة لـ 3 خيارات) + قائمة الحقول الإلزامية لكل نوع من الأنواع الثلاثة + اعتماد `X-Original-SHA256` + دلالة الملف المضغوط مقابل الأصلي + رمز خطأ عدم تطابق `SHA-256` + ترتيب الكيان الأب. | مالك المشروع + Backend | **R8 (A)** |
| **OD-08** | عقد Pull المرحّل: صيغة `cursor`، حجم الصفحة `limit`، حقل `hasMore`، مفتاح كسر التعادل، ودلالات `since` وآلية `ack`. | Backend (+ مالك المشروع) | **R7 (D3)** |
| **OD-09** | سياسة الحد الأقصى لقبول `Retry-After` (مثلاً `24` ساعة) والتعامل مع قفزات ساعة الجهاز للخلف (`Stale UPLOADING` و`next_retry_at`). | مالك المشروع | جزء اختياري من **R3/R4/R5** |

---

## 3. سجل عوائق البيئة والأدلة (`Toolchain & Evidence Blockers`)

| المعرّف | العائق | التأثير الفعلي | المطلوب لإزالته |
| --- | --- | --- | --- |
| **EB-01** | غياب `android/gradlew` و`gradlew.bat` و`gradle-wrapper.jar` *(يوجد `gradle-wrapper.properties` فقط لـ Gradle `8.9`)*. | لا يمكن تشغيل أي بناء أو اختبار Gradle محلياً داخل هذه المساحة. | استعادة wrapper من المستودع الأصلي أو تشغيل البناء في بيئة CI / جهاز مطور مكتمل. |
| **EB-02** | غياب JDK 17 وGradle 8.9 وAndroid SDK 35 و`adb` في مساحة العمل الحالية. | لا يمكن التحقق التشغيلي من التجميع أو الاختبارات أو Lint. | تنفيذ المراحل البرمجية داخل بيئة Android SDK مكتملة أو التحقق عبر GitHub Actions. |
| **EB-03** | غياب ملفات مخططات Room المصدَّرة `android/app/schemas/1.json` إلى `5.json`. | يحجب اختبارات `MigrationTestHelper` والتحقق الرسمي من ترقية `v5 → v6`. | استعادة المخططات من مخرجات CI المعتمدة أو إعادة توليد/أرشفة المخطط لكل إصدار. |
| **EB-04** | غياب تبعيات الاختبار `mockwebserver` و`work-testing` (و`robolectric` إن أُريد تشغيل اختبارات Room على JVM). | يحجب اختبارات تكامل HTTP و`WorkManager` حتى إضافتها في `libs.versions.toml` و`build.gradle.kts`. | موافقة التعديل على Gradle عند بدء **R3**. |
| **EB-05** | غياب `.git` وعدم وجود صلاحية وصول إلى GitHub Actions أو مخرجات Run `51591189816` في هذه المساحة. | لا يمكن التحقق من الفروق البرمجية أو سجل commits أو ربط خطط الترحيل ببصمة commit حية. | العمل من المستودع الأصلي المرتبط بـ Git/CI عند بدء التنفيذ. |
| **EB-06** | عدم وجود جرد لبيانات الأجهزة الميدانية الحية (إن كانت هناك صفوف `affected_areas` يتيمة أو `UPLOADING` عالقة). | يمنع الافتراض الأعمى عند تصميم منطق ترحيل `F2` (`RESTRICT` مقابل `SET_NULL`). | استعلام/فحص قرائي على الأجهزة التجريبية قبل اعتماد `R5`. |

---

## 4. الرسم التسلسلي المختصر للتنفيذ المقترح

```text
[المحلي المستقل — لا يحتاج Backend أو ترحيل Room]
   R1 (C: SQL exclusion) ──┬──> R3 (D1 + E1a: Pull errors + Permanent vs Retryable + Retry-After)
   R2 (F1: visitId check)  │           │
                           └───────────┴──> R4 (B: 3-phase Claim/IO/Commit + Mutex + Stale recovery)
                                                  ▲ (ينتظر OD-01/OD-02 لجزء RETAKE/CANCELLED فقط)

[تغييرات محجوبة بقرارات ومخططات/عقود]
   OD-03 + OD-04 + EB-03 (schemas 1..5) ──> R5 (Room v5->v6: F2 + E2 + D2)
   OD-05 + Backend Auth Contract        ──> R6 (E1b: 401/403 + Auth)
   OD-08 + Backend Pull Contract        ──> R7 (D3: Cursor/Pagination/Ack)
   OD-07 + Backend Media Contract       ──> R8 (A: Media Metadata Upload)
```
