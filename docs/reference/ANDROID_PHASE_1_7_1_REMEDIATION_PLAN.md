# APP-AGRI-TECH — ANDROID PHASE 1.7.1
# خطة الإصلاح المقترحة والمرتَّبة حسب الأولوية (بدون تنفيذ)

- **المسار:** `docs/reference/ANDROID_PHASE_1_7_1_REMEDIATION_PLAN.md`
- **الوضع:** `DOCUMENTATION ONLY — NO SOURCE MODIFICATIONS`
- **ملاحظة الفصل بين التصنيفات:**
  - `Verified from source` — حقيقة مثبتة من الكود الحالي.
  - `Inferred` — أثر متوقع مبني على تحليل المسار البرمجي.
  - `Proposed remediation` — حل هندسي مقترح للمراحل القادمة المصرَّح بها فقط.
  - `Requires owner decision` — قرار منتج/حوكمة يتطلبه المالك.
  - `Requires Backend coordination` — تغيير يمس عقد الـ REST API أو الخادم المركزي (`SYSTEM B`).

> لا يبدأ أي تنفيذ من هذه الخطة قبل اعتمادها صراحةً، ولا توجد أي موافقة مدّعاة من الباكند أو لوحة التحكم.

---

## ملخص ترتيب الأولويات

| الأولوية | المعرّف | المشكلة | يتطلب تنسيق Backend؟ | يتطلب ترحيل Room؟ |
| --- | --- | --- | --- | --- |
| **P0 — حرج** | **A** | فقدان البيانات الوصفية للوسائط عند `uploadMediaFile()` | **نعم** | لا |
| **P0 — حرج** | **D** | الإسقاط الصامت لسجلات Pull وتقدم `lastServerPullAtEpochMs` + عدم إظهار فشل Pull | جزئياً (لآلية إعادة الجلب/الصفحات) | لا |
| **P0 — حرج** | **C** | تجويع قائمة الانتظار (`LIMIT 50`) بسبب `FAILED` ذات `retry_count >= 5` | لا | اختياري (مُوصى به لـ `next_retry_at` / حالة دائمة) |
| **P1 — عالٍ** | **B** | بقاء الصور المحذوفة/المستبدَلة في `sync_queue` + سباق `deleteLocalPhotoBeforeUpload` | جزئياً (لسياسة `isActive=false`) | لا |
| **P1 — عالٍ** | **E** | `computeBackoffMinutes()` غير مفعّل + جدولة إعادة محاولة عند `PermanentError` فقط + تجاهل `Retry-After` | اختياري (`Retry-After`) | نعم إن أُضيف `next_retry_at` |
| **P2 — متوسط** | **F** | غياب `ForeignKey` على `affected_areas.visit_id` وغياب تحقق وجود الزيارة في المستودع | لا | **نعم (`v5 → v6`)** |

---

## 1. [P0] المشكلة A — فقدان البيانات الوصفية للوسائط عند الرفع

- **السبب الجذري (`Verified from source`):** `OfflineFirstSyncRepository.processQueueItem()` (`:364-412`) لا يمرّر `item.payloadJson` عند استدعاء `HttpSyncApiClient.uploadMediaFile()` (`SyncApiClient.kt:183-250`) الذي يرسل بايتات الملف الخام فقط.
- **السلوك الحالي (`Verified from source`):** تُحفظ حمولات `VisitPhotoSyncPayload` و`AttachmentSyncPayload` و`FollowUpPhotoSyncPayload` كاملة في `sync_queue.payload_json` لكنها لا تغادر الجهاز؛ لا يصل للخادم سوى 7–8 رؤوس HTTP أساسية (`Content-Type`, `Accept`, `Idempotency-Key`, `X-Installation-Id`, `X-Entity-Type`, `X-Entity-Id`, `X-Content-SHA256`, وأحياناً `X-Original-SHA256`).
- **السلوك المطلوب (`Proposed remediation`):** ضمان وصول كل من الملف الثنائي **و**البيانات الوصفية المرتبطة به (`farmId`, `visitId`, `slotType`, `capturedAtEpochMs`, الإحداثيات، `notes`, `capturedBy`, `requestId`, `treatmentId`, `followUpId`, `isActive`, `sha256Checksum`, `fileSizeBytes`) إلى الخادم المركزي بشكل ذري أو قابل للمطابقة عبر `entityId` و`Idempotency-Key`.
- **خيارات الحل المقترحة (`Requires Backend coordination`):**
  1. *(مُوصى به غالباً)* تحويل عقد الوسائط إلى `multipart/form-data` (جزء JSON `metadata` + جزء الملف) أو إرسال Metadata JSON إلى `POST /api/v1/field/sync/push` وربطه بـ `remoteFileRef` لاحقاً.
  2. قراءة أحدث نسخة للكيان من DAO عند تجهيز البيانات الوصفية (بدلاً من الاعتماد على لقطة قديمة فقط في `payload_json`) بحيث تنعكس أي تعديلات لاحقة.
- **الملفات المتوقع تأثرها:**
  - `data/remote/SyncApiClient.kt`
  - `data/sync/OfflineFirstSyncRepository.kt`
  - `android/docs/API_CONTRACT.md` *(تحديث توثيق `X-Original-SHA256` والعقد المتفق عليه)*
  - اختبارات وحدة وتكامل للعميل (`MockWebServer` أو fake `SyncApiClient`).
- **الاختبارات المطلوبة:** اختبار يثبت إرسال جميع الحقول الوصفية الثلاثة (`VISIT_PHOTO`, `ATTACHMENT`, `FOLLOWUP_PHOTO`) مع البايتات، واختبار استرداد العناصر التي أُنشئت مسبقاً في `sync_queue`، واختبار تطابق `X-Content-SHA256` للملف المضغوط و`X-Original-SHA256` للأصلي.
- **مخاطر التعديل والترحيل:** عدم توافق عكسي إذا فُعِّل عقد جديد قبل تحديث الباكند. لا يتطلب ترحيل Room محلياً.
- **أثر على API contract / Backend (`Requires Backend coordination`):** يتطلب قراراً مشتركاً وتوثيقاً رسمياً قبل كتابة أي كود.

---

## 2. [P0] المشكلة D — الإخفاقات الصامتة في عملية السحب (Pull)

- **السبب الجذري (`Verified from source`):**
  1. `OfflineFirstSyncRepository.kt:299-319` يُسقط أي سجل `diagnoses`/`expertReviews`/`reviewRequests` لا يجد `farmId` و`visitId` محلياً دون تسجيل أو عداد، ويقدّم `lastServerPullAtEpochMs` في `:326-329`.
  2. `pullResult.isFailure` (`:338-340`) لا يزيد `failedCount`، ما يجعل `SyncWorker.kt:42` يعيد `Result.success()` ويجعل `SyncCenterViewModel.kt:116-117` يعرض الفشل ضمن `statusMessage` لا `errorMessage`.
  3. `SyncApiClient.kt:279-281` لا يميّز رمز HTTP (`401`/`403`/`429`/`5xx`).
- **السلوك الحالي (`Verified from source`):** قد تنجح Push وتفشل Pull بينما تظهر العملية كمزامنة مكتملة بدون إعادة جدولة، وقد تُفقد سجلات يتيمة للأبد بعد تقدم مؤشر `since`.
- **السلوك المطلوب (`Proposed remediation`):**
  - فصل نتائج `push` و`pull` داخل `SyncRunReport` (إضافة `pullSucceeded: Boolean`, `pullError: String?`, `droppedOrphanCount: Int`, `pullHttpCode: Int?`).
  - عدم تقديم `lastServerPullAtEpochMs` إذا سقطت سجلات يتيمة (أو تخزينها في جدول `quarantine`/مؤشر منفصل — `Requires owner decision`).
  - إرجاع `Result.retry()` من `SyncWorker` عند فشل Pull قابل للإعادة (`408`/`429`/`5xx`/شبكة) فقط، وعرض خطأ Pull بوضوح في `errorMessage` في الواجهة.
- **الملفات المتوقع تأثرها:** `domain/model/SyncModels.kt`, `data/remote/SyncApiClient.kt`, `data/sync/OfflineFirstSyncRepository.kt`, `data/sync/SyncWorker.kt`, `ui/viewmodel/SyncCenterViewModel.kt`.
- **الاختبارات المطلوبة:** اختبار محاكاة Push ناجح + Pull فاشل (`500`، `401`، انقطاع شبكة) يثبت عدم ضياع مؤشر `since` وعرض الخطأ الصحيح وإعادة المحاولة للأخطاء المؤقتة فقط؛ واختبار وصول DTO لـ `farmId`/`visitId` غير موجودين محلياً.
- **مخاطر التعديل والترحيل:** احتمال إعادة جلب نفس السجلات في حال ثبات `since`؛ يخفف ذلك كون `upsertFromServerSync` idempotent.
- **أثر على API contract / Backend (`Requires Backend coordination`):** يتقاطع مباشرة مع إضافة `cursor`/`limit`/`hasMore` و`updatedAt` tie-breaker وعقد `401`/`403`.

---

## 3. [P0] المشكلة C — تجويع قائمة الانتظار بسبب الفشل الدائم

- **السبب الجذري (`Verified from source`):** `SyncQueueDao.getActionableItemsOnce(limit = 50)` (`AuditAndSyncDao.kt:74-82`) يجلب صفوف `FAILED` دون شرط `retry_count < :maxRetries`، ولا توجد حالة مستقلة للفشل الدائم في `SyncStatus`.
- **السلوك الحالي (`Verified from source`):** العناصر ذات `retry_count >= 5` تستهلك نافذة الـ `50` الأقدم زمنياً وتُتخطّى في الذاكرة فقط (`OfflineFirstSyncRepository.kt:170-173`)، ما يسبّب تجويع العناصر الأحدث إذا بلغت الفاشلة 50 صفاً.
- **السلوك المطلوب (`Proposed remediation`):**
  - استبعاد العناصر التي بلغت الحد الأقصى من استعلام SQL نفسه: `WHERE sync_status = 'PENDING_UPLOAD' OR (sync_status = 'FAILED' AND retry_count < :maxRetries)`.
  - التمييز بوضوح بين الفشل المؤقت (`retryable`) والفشل الدائم (`PERMANENT_FAILURE` / `retry_count >= 5`) في الواجهة و`SyncQueueSummary` و`resetAllFailedForRetry` (`Requires owner decision` حول إضافة قيمة جديدة إلى `SyncStatus` أو الاكتفاء بحقل/استعلام منفصل لتجنّب تغيير enum المشترك مع الباكند).
  - إظهار `skippedCount` للمستخدم أو تفكيكه في `SyncRunReport`.
- **الملفات المتوقع تأثرها:** `data/local/dao/AuditAndSyncDao.kt`, `data/sync/OfflineFirstSyncRepository.kt`, `domain/model/SyncModels.kt`, `ui/viewmodel/SyncCenterViewModel.kt`, `ui/screens/SyncCenterScreen.kt`.
- **الاختبارات المطلوبة:** اختبار إدخال `60` عنصر `FAILED` (`retry_count = 5`) متبوعاً بـ `5` عناصر `PENDING_UPLOAD` وإثبات معالجة العناصر الخمسة الجديدة فوراً دون تجويع.
- **مخاطر التعديل والترحيل:** إن لم يُعدَّل `SyncStatus` enum فلا يوجد ترحيل Room ولا تأثير على Backend. أما إذا أُضيفت حالة `PERMANENT_FAILURE` إلى `SyncStatus` فيتطلب تنسيقاً مع الباكند والـ TypeConverters.
- **أثر على API contract / Backend:** لا يوجد أثر ما لم يتغير `SyncStatus`.

---

## 4. [P1] المشكلة B — الصور المحذوفة/المستبدَلة في `sync_queue` وسباق الحذف

- **السبب الجذري (`Verified from source`):**
  1. `deleteLocalPhotoBeforeUpload()` (`OfflineFirstVisitRepository.kt:386-430`) و`addPhoto()` (`RETAKE_PHOTO`, `:328-336`) يضبطان `isActive = false` دون تحديث/إلغاء عنصر `sync_queue`.
  2. `deleteLocalPhotoBeforeUpload()` يفحص `VisitRules.canDeleteLocalPhoto()` خارج `withTransaction` (`:394-409`).
  3. `OfflineFirstSyncRepository.kt:364-379` يقرأ عبر `getPhotoByIdOnce()` ولا يفحص `photo.isActive`.
- **السلوك الحالي (`Verified from source`):** يمكن رفع صور أُلغي تفعيلها محلياً، كما قد يكتب الحذف المنطقي فوق `uploadStatus = UPLOADING/UPLOADED` و`remoteFileRef` إذا تزامن مع `SyncWorker`.
- **السلوك المطلوب (`Proposed remediation`):**
  - نقل قراءة `target` وفحص `VisitRules.canDeleteLocalPhoto()` **إلى داخل** `database.withTransaction`.
  - اتخاذ قرار واضح (`Requires owner decision`):
    - للحذف قبل الرفع (`deleteLocalPhotoBeforeUpload`): إلغاء/حذف صف `PENDING_UPLOAD` في `sync_queue` داخل نفس المعاملة، مع الإبقاء على سجل `audit_log` والملف المحلي (أو سياسة تنظيف منفصلة).
    - لإعادة الالتقاط (`RETAKE_PHOTO`): تحديد هل تُلغى الصورة السابقة غير المرفوعة من `sync_queue` أم تُرفع كمرفق تاريخي `isActive = false`.
  - إضافة فحص دفاعي داخل `OfflineFirstSyncRepository.processQueueItem()` قبل الرفع (رفض رفع `photo.isActive == false` إذا كان القرار إلغاء رفعها، أو تحديث الحالة بوضوح).
- **الملفات المتوقع تأثرها:** `data/repository/OfflineFirstVisitRepository.kt`, `data/local/dao/AuditAndSyncDao.kt`, `data/local/dao/VisitDao.kt`, `data/sync/OfflineFirstSyncRepository.kt`.
- **الاختبارات المطلوبة:** اختبار حذف صورة قبل الرفع والتحقق من عدم رفعها في `runSyncOnce()`؛ واختبار سباق بين حذف متزامن وبدء رفع؛ واختبار `RETAKE_PHOTO` قبل وبعد رفع الصورة السابقة.
- **مخاطر التعديل والترحيل:** لا يتطلب ترحيل Room؛ يقلل من استهلاك الشبكة لصور غير مرغوبة ويمنع فقدان `remoteFileRef`.
- **أثر على API contract / Backend (`Requires Backend coordination`):** إن تقرر رفع الصور السابقة المؤرشفة فسيحتاج الخادم لدعم `isActive = false` ضمن Metadata (مرتبط بالمشكلة **A**).

---

## 5. [P1] المشكلة E — سياسة التراجع (`computeBackoffMinutes`) وإعادة المحاولة

- **السبب الجذري (`Verified from source`):** `SyncPolicy.computeBackoffMinutes()` غير مستدعى خارج الاختبارات؛ لا يوجد `next_retry_at` في `sync_queue`؛ `SyncWorker` يعيد المحاولة عند `PermanentError`؛ ورأس `Retry-After` لحالتي `429`/`503` غير مقروء.
- **السلوك الحالي (`Verified from source`):** العناصر `FAILED` القابلة لإعادة المحاولة تُضرب فوراً في كل تشغيل دون احترام التراجع الأسي لكل عنصر، كما تُعاد جدولة Worker لخطأ دائم لن يُعالَج.
- **السلوك المطلوب (`Proposed remediation`):**
  - التمييز داخل `SyncRunReport` بين `retryableFailedCount` و`permanentFailedCount` و`pullFailed`.
  - إرجاع `Result.retry()` من `SyncWorker` فقط عندما `retryableFailedCount > 0 || pullRetryableFailed`.
  - إضافة عمود `next_retry_at: Long?` في `sync_queue` (أو عبر ترحيل `v5 → v6` مدمج مع **F**) وتطبيق `SyncPolicy.computeBackoffMinutes(retryCount)` واحترام رأس `Retry-After` عند وجوده في استجابات `429`/`503`.
- **الملفات المتوقع تأثرها:** `data/local/entity/SyncQueueEntity.kt`, `data/local/dao/AuditAndSyncDao.kt`, `data/local/DatabaseMigrations.kt`, `data/remote/SyncApiClient.kt`, `data/sync/OfflineFirstSyncRepository.kt`, `data/sync/SyncWorker.kt`, `domain/model/SyncModels.kt`, `ui/viewmodel/SyncCenterViewModel.kt`.
- **الاختبارات المطلوبة:** اختبارات وحدة تؤكد عدم إعادة جدولة `Worker` عند `PermanentError` فقط، وتؤكد احترام `next_retry_at` و`Retry-After` لحالتي `429`/`503` وعدم حجز `408`/`5xx` نهائياً قبل المحاولة الخامسة.
- **مخاطر التعديل والترحيل:** يتطلب ترحيل Room (`ALTER TABLE sync_queue ADD COLUMN next_retry_at INTEGER` — ترحيل آمن وغير تدميري) وتجميعه مع **F** لتجنب تعدد أرقام النسخ.
- **أثر على API contract / Backend:** مستحسن أن يُرجع الخادم `Retry-After` مع `429`/`503` `[Requires Backend coordination]`.

---

## 6. [P2] المشكلة F — السلامة المرجعية لـ `AffectedAreaEntity.visit_id`

- **السبب الجذري (`Verified from source`):** أُنشئ `affected_areas` في `MIGRATION_1_2` قبل إنشاء `visits` في `MIGRATION_2_3` (`DatabaseMigrations.kt:46-108`)، فبقي `visit_id` مفهرَساً بلا `ForeignKey`، ولا تتحقق `saveAffectedArea()` من وجود الزيارة (`OfflineFirstSpatialRepository.kt:228-233`).
- **السلوك الحالي (`Verified from source`):** يمكن تخزين `visit_id` يشير إلى زيارة غير موجودة محلياً (أو تابعة لمزرعة مختلفة).
- **السلوك المطلوب (`Proposed remediation`):**
  - تحقق فوري في المستودع (`OfflineFirstSpatialRepository.saveAffectedArea`): إذا `draft.visitId != null` يُفحص `visitDao.getVisitByIdOnce(draft.visitId)` ويُطابق `visit.farmId == draft.farmId`.
  - إضافة `ForeignKey(entity = VisitEntity::class, parentColumns = ["visit_id"], childColumns = ["visit_id"], onDelete = ForeignKey.RESTRICT)` ضمن ترحيل Room مستقبلي (`MIGRATION_5_6`) مع إعادة بناء الجدول والفهارس الخمسة (`Requires owner decision` على سياسة تنظيف أي صفوف يتيمة إن وُجدت، و`RESTRICT` مقابل `SET_NULL`).
- **الملفات المتوقع تأثرها:** `data/repository/OfflineFirstSpatialRepository.kt`, `data/local/entity/SpatialEntities.kt`, `data/local/AppDatabase.kt`, `data/local/DatabaseMigrations.kt`, و`android/app/schemas/.../6.json` + اختبارات `MigrationTestHelper`.
- **الاختبارات المطلوبة:** اختبار رفض `visit_id` غير موجود أو تابع لمزرعة أخرى؛ واختبار `MigrationTestHelper` من `v5` إلى `v6` ببيانات صحيحة وبيانات تحتوي `visit_id` يتيم (مع تأكيد حفظ البيانات وعدم فقدان أي `area_id`).
- **مخاطر التعديل والترحيل:** متوسط إلى مرتفع في حال عدم فحص الصفوف اليتيمة قبل `INSERT INTO affected_areas_new` (قد يفشل الترحيل بـ `FOREIGN KEY constraint failed`).
- **أثر على API contract / Backend:** لا يتغير شكل Payload؛ بل يتحسن اتساق البيانات المرفوعة إلى PostGIS/PostgreSQL.

---

## ملاحظات جانبية موثّقة من التدقيق (تُعالَج في نفس المسار المستقبلي)
- إزالة الفرع غير المستخدم `"REVIEW_REQUEST"` من `OfflineFirstSyncRepository.kt:523` (أو توثيق الغرض منه).
- توحيد قيمة `audit_log.entity_id` (`ATTACHMENT` و`DELETE_LOCAL_PHOTO_BEFORE_UPLOAD` يسجلان `farmId` حالياً بدلاً من معرّف السجل الفرعي — `Requires owner decision`).
- تصحيح التعليق القديم `POOR_APPROXIMATE` في `.github/workflows/android.yml:507` إلى `WEAK_APPROXIMATE`.
- معالجة ملفات المصادقة/Authorization وPagination ضمن مرحلة التكامل المعتمدة منفصلةً.
