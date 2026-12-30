# APP-AGRI-TECH — ANDROID PHASE 1.7.1
# تقرير التحليل السببي التفصيلي لعيوب المزامنة والوسائط والسلامة المرجعية

- **المسار:** `docs/reference/ANDROID_PHASE_1_7_1_ROOT_CAUSE_REPORT.md`
- **النطاق:** مشروع أندرويد المندوب الزراعي فقط (`SYSTEM A`)
- **الوضع:** `READ-ONLY SOURCE REVIEW — DOCUMENTATION ONLY` (لم يُعدَّل أي ملف مصدر أو قاعدة بيانات أو Gradle أو Manifest أو `API_CONTRACT.md`)
- **المرجع الأساسي:**
  - `docs/reference/ANDROID_API_AUDIT.md`
  - `docs/reference/ANDROID_API_AUDIT_COMPLETION_REPORT.md`
- **تصنيف الأدلة المستخدم في هذا التقرير:**
  - `[Verified from source]` — مُثبَت مباشرة من قراءة ملفات المصدر الحالية مع المسار والسطر.
  - `[Inferred]` — استنتاج منطقي مبني على الكود المقرؤ دون تنفيذ تشغيلي فعلي.
  - `[Requires owner decision]` — يحتاج قراراً من مالك المشروع.
  - `[Requires Backend coordination]` — يحتاج تنسيقاً أو اعتماداً من فريق الباكند (`SYSTEM B`).
- **إقرار عدم الادعاء:** لا يدّعي هذا التقرير وجود أي موافقة من الباكند أو لوحة التحكم، ولا يدّعي نجاح أي اختبار تشغيلي.

---

## A. فقدان البيانات الوصفية للوسائط (Media Metadata Loss)

### 1. أين تُنشأ البيانات الوصفية وأين تُحفظ؟ `[Verified from source]`

| نوع الوسائط | دالة الإنشاء وموضعها | نموذج البيانات الوصفية (`*SyncPayload`) | موضع الحفظ المحلي |
| --- | --- | --- | --- |
| `VISIT_PHOTO` | `OfflineFirstVisitRepository.kt:297-380` | `VisitPhotoSyncPayload` (`VisitEntityMapper.kt:52-72`, التحويل `toSyncPayload()` في `:243-263`) | 1) جدول `visit_photos`، 2) `sync_queue.payload_json` بالسطر `:373` (`operation = "UPLOAD_VISIT_PHOTO"`) |
| `ATTACHMENT` | `OfflineFirstReviewRepository.kt:207-266` | `AttachmentSyncPayload` (`ReviewEntityMapper.kt:29-47`, التحويل `toSyncPayload()` في `:165-183`) | 1) جدول `attachments`، 2) `sync_queue.payload_json` بالسطر `:258` (`operation = "UPLOAD_REQUEST_ATTACHMENT"`) |
| `FOLLOWUP_PHOTO` | `OfflineFirstTreatmentRepository.kt:300-362` | `FollowUpPhotoSyncPayload` (`TreatmentEntityMapper.kt:61-78`, التحويل `toSyncPayload()` في `:267-284`) | 1) جدول `followup_photos`، 2) `sync_queue.payload_json` بالسطر `:354` (`operation = "UPLOAD_FOLLOWUP_PHOTO"`) |

*(تُضمَّن هذه الحمولات أيضاً في التصدير المحلي عبر `LocalBackupExporter.kt:87,90`، أي أن البيانات محفوظة محلياً ولا تضيع على الجهاز نفسه `[Verified from source]`.)*

### 2. أين تضيع البيانات الوصفية؟ `[Verified from source]`

عند معالجة عنصر المزامنة في `OfflineFirstSyncRepository.processQueueItem()` (`OfflineFirstSyncRepository.kt:357-428`):
- العناصر غير الوسائط (`else`، السطور `:413-426`) تمرّر `payloadJson = item.payloadJson` داخل `SyncPushEnvelope` إلى `apiClient.pushEntity()`.
- **أما وسائط الصور والمرفقات فتُعالَج بثلاثة فروع منفصلة لا تقرأ `item.payloadJson` إطلاقاً:**
  - `VISIT_PHOTO` (`OfflineFirstSyncRepository.kt:364-379`): يستدعي `apiClient.uploadMediaFile(...)` دون تمرير `item.payloadJson`.
  - `ATTACHMENT` (`OfflineFirstSyncRepository.kt:380-396`): يستدعي `apiClient.uploadMediaFile(...)` دون تمرير `item.payloadJson`.
  - `FOLLOWUP_PHOTO` (`OfflineFirstSyncRepository.kt:397-412`): يستدعي `apiClient.uploadMediaFile(...)` دون تمرير `item.payloadJson`.
- في `HttpSyncApiClient.uploadMediaFile()` (`SyncApiClient.kt:183-250`)، جسم الطلب هو بايتات الملف الخام فقط (`FileInputStream(file).copyTo(conn.outputStream)` بالسطور `:227-231`)، ولا يحتوي توقيع الدالة (`SyncApiClient.kt:103-113`) على أي معامل للبيانات الوصفية.

### 3. ما يصل فعلياً إلى الخادم حالياً مقابل ما يُفقد `[Verified from source]`

- **يصل فعلياً عبر رؤوس HTTP الموجودة في المصدر (`SyncApiClient.kt:214-223`):**
  - `Content-Type` (`image/jpeg` افتراضياً، أو `attachment.mimeType` للمرفقات)
  - `Accept` (`application/json`)
  - `Idempotency-Key` (`queueId`)
  - `X-Installation-Id` (`installationId`)
  - `X-Entity-Type` (`VISIT_PHOTO` / `ATTACHMENT` / `FOLLOWUP_PHOTO`)
  - `X-Entity-Id` (`photoId` / `attachmentId`)
  - `X-Content-SHA256` (بصمة SHA-256 للملف المرفوع فعلياً — المضغوط إن وُجد)
  - `X-Original-SHA256` (عند توفر `originalSha256Checksum` غير الفارغ؛ غير موثّق في `API_CONTRACT.md`)
- **لا يصل إطلاقاً عبر `uploadMediaFile()`:**
  - `VisitPhotoSyncPayload`: `farmId`, `visitId`, `slotType`, `fileSizeBytes`, `capturedAtEpochMs`, `latitude`, `longitude`, `gpsAccuracyMeters`, `notes`, `capturedBy`, `uploadStatus`, `remoteFileRef`, `isActive`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
  - `AttachmentSyncPayload`: `farmId`, `visitId`, `requestId`, `fileSizeBytes`, `mimeType` *(يصل فقط في `Content-Type`)*, `notes`, `capturedAtEpochMs`, `capturedBy`, `uploadStatus`, `remoteFileRef`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
  - `FollowUpPhotoSyncPayload`: `farmId`, `treatmentId`, `followUpId`, `fileSizeBytes`, `notes`, `capturedAtEpochMs`, `capturedBy`, `uploadStatus`, `remoteFileRef`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.

### 4. هل يمكن استعادة البيانات من `sync_queue.payload_json` دون تغيير نموذج البيانات المحلي؟
- **نعم `[Verified from source]`.** كل صف في `sync_queue` لعمليات `UPLOAD_VISIT_PHOTO` و`UPLOAD_REQUEST_ATTACHMENT` و`UPLOAD_FOLLOWUP_PHOTO` يحتوي بالفعل على `payload_json` كامل ومشفَّر بـ `kotlinx.serialization` لحظة الإنشاء، كما تبقى الجداول الأصلية (`visit_photos`، `attachments`، `followup_photos`) محفوظة بالكامل محلياً.
- **ملاحظة مهمة `[Inferred]`:** إذا تغيّرت حقول مثل `isActive` أو `notes` بعد إدراج عنصر `sync_queue`، فإن `sync_queue.payload_json` سيحمل لقطة لحظة الإنشاء القديمة ما لم يُقرأ الكيان الحالي من DAO وقت الرفع.
- **ما يحتاجه الباكند / تعديلات API contract `[Requires Backend coordination]`:** يحتاج الخادم المركزي لتخزين الصورة وربطها بالكيان الصحيح إلى معرفة `farmId` والكيان الأب (`visitId` أو `requestId` أو `treatmentId` + `followUpId`) و`slotType` وبيانات الالتقاط والموقع والملاحظات. **لا يمكن حالياً إرسال هذه الحقول عبر `POST /api/v1/field/media/upload` دون تعديل العقد المستقبلي** (إما اعتماد رفع متعدد الأجزاء `multipart`، أو إرسال بيانات وصفية إضافية إلى `POST /api/v1/field/sync/push`، أو تصميم عقد مزدوج الخطوة مع ربط `remoteFileRef` — وكل ذلك قرار معماري يتطلب `[Requires Backend coordination]`).

---

## B. بقاء الصور المحذوفة محلياً أو المستبدَلة داخل قائمة الانتظار

### 1. كيف تتعامل عملية الحذف والاستبدال مع `sync_queue`؟ `[Verified from source]`
- **مسار الحذف قبل الرفع (`deleteLocalPhotoBeforeUpload`):** في `OfflineFirstVisitRepository.kt:386-430`:
  1. يقرأ `target = photoDao.getPhotoByIdOnce(photoId)` **خارج** `database.withTransaction` (السطر `:394`).
  2. يتحقق من `VisitRules.canDeleteLocalPhoto(target.uploadStatus, target.remoteFileRef)` (`VisitModels.kt:129-133`: يسمح فقط عندما `remoteFileRef.isNullOrBlank() && uploadStatus != UPLOADING && uploadStatus != UPLOADED`).
  3. داخل المعاملة (`:402-430`) يحدّث `visit_photos.is_active = false` ويسجل في `audit_log` (`action = "DELETE_LOCAL_PHOTO_BEFORE_UPLOAD"`، مع `entityId = target.farmId`).
  4. **لا ينفّذ أي استعلام على `syncQueueDao`** (لا حذف ولا إلغاء ولا تحديث حالة).
- **مسار إعادة الالتقاط (`RETAKE_PHOTO` داخل `addPhoto`):** في `OfflineFirstVisitRepository.kt:328-336`:
  - عند وجود `previousActive` لنفس `slotType`، يضبط `isActive = false` على الصورة السابقة داخل المعاملة، **دون إلغاء عنصرها القائم في `sync_queue`**.
  - يضيف صفاً جديداً في `visit_photos` وصفاً جديداً في `sync_queue` للصورة الجديدة (`:344-380`).
- **لا توجد واجهة لحذف `attachments` أو `followup_photos`** في المستودعات الحالية `[Verified from source]`.

### 2. هل يمكن رفع صورة بعد إلغاء تفعيلها (`is_active = false`)؟
- **نعم `[Verified from source]`.**
- جميع استعلامات اختيار الصور في العرض تستثني غير النشطة (`WHERE ... AND is_active = 1` في `VisitDao.kt:80,92,101,109,117`).
- **لكن مسار الرفع لا يستثنيها:**
  - `VisitDao.getPhotoByIdOnce(photoId)` (`VisitDao.kt:123-124`) ينفّذ `SELECT * FROM visit_photos WHERE photo_id = :photoId LIMIT 1` **دون شرط `is_active = 1`**.
  - `OfflineFirstSyncRepository.processQueueItem()` لنوع `VISIT_PHOTO` (`:364-379`) يقرأ عبر `getPhotoByIdOnce(item.entityId)` ولا يفحص `photo.isActive`.
  - يظل عنصر `sync_queue` في حالة `PENDING_UPLOAD`، لذلك عند تشغيل المزامنة تُختار الصورة وتُرفع ملفاتها فعلياً إلى الخادم، ثم يحدّث `updateLinkedEntitySyncStatus()` (`:478-492`) حالتها إلى `UPLOADED` ويحفظ `remoteFileRef`!

### 3. حالات السباق وفقدان البيانات المحتملة
- **سباق تزامن (TOCTOU Race Condition) `[Verified from source / Inferred impact]`:**
  - في `deleteLocalPhotoBeforeUpload()` (`OfflineFirstVisitRepository.kt:394-409`)، يُقرأ `target` وتُفحص دالة `VisitRules.canDeleteLocalPhoto()` **قبل** الدخول في `database.withTransaction`.
  - إذا بدأت `SyncWorker` رفع الصورة وحوّلت `upload_status` إلى `UPLOADING` أو `UPLOADED` بين السطر `:394` والسطر `:402`، فسيكتب `photoDao.updatePhoto(target.copy(isActive = false, ...))` فوق حالة `upload_status` و`remote_file_ref` بالنسخة القديمة (`target`) التي قُرئت سابقاً!
  - **النتيجة `[Inferred]`:** لا يُحذف الملف من القرص (لأن الحذف منطقي `isActive = false` فقط)، **لكن يمكن الكتابة فوق `remoteFileRef = null` و`uploadStatus = PENDING_UPLOAD`** لصورة اكتمل رفعها للتو، مما يؤدي لفقدان المرجع البعيد محلياً وتكرار الحالة غير المتسقة.
- **ملاحظة سلامة ملف القرص `[Verified from source]`:** لا تستدعي `deleteLocalPhotoBeforeUpload()` دالة `File.delete()`، وبالتالي لا يوجد حذف فيزيائي مباشر للملف الأصلي في هذا المسار.
- **حالة الصورة المحذوفة مقابل المستبدَلة `[Requires owner decision]`:** عند إعادة التقاط صورة (`RETAKE_PHOTO`) لخانة لم تُرفع بعد، يجب تحديد هل تبقى الصورة السابقة كأرشيف علمي يُرفع مع `isActive = false` أم تُلغى من طابور الرفع مع الاحتفاظ بنسختها المحلية فقط.

---

## C. العناصر الفاشلة نهائياً وتجويع قائمة الانتظار (Queue Permanent Failures)

### 1. كيف تُعامل العناصر التي بلغت 5 محاولات؟ `[Verified from source]`
- `SyncPolicy.MAX_AUTO_RETRIES = 5` (`SyncModels.kt:39`).
- **لا توجد حالة مستقلة للفشل الدائم** داخل `enum class SyncStatus` (`FieldEnums.kt:27-34`: القيم فقط `LOCAL_ONLY`, `PENDING_UPLOAD`, `UPLOADING`, `UPLOADED`, `FAILED`, `CONFLICT`).
- **الأخطاء القابلة لإعادة المحاولة (`408`, `429`, `>=500`, أخطاء الشبكة):** يضبط `OfflineFirstSyncRepository.kt:241-260` الحالة إلى `SyncStatus.FAILED` ويزيد `retry_count = item.retryCount + 1`.
- **الأخطاء الدائمة (`400`, `401`, `403`, `404`, `422` وبقية `4xx` ما عدا `409` و`408` و`429`، أو ملف محلي مفقود):** يضبط `OfflineFirstSyncRepository.kt:261-280` الحالة إلى `SyncStatus.FAILED` ويثبّت `retry_count = SyncPolicy.MAX_AUTO_RETRIES` (أي `5`) لإيقاف الإعادة التلقائية.
- **قاعدة المنع في الذاكرة:** `SyncPolicy.shouldAutoRetry(itemStatus, retryCount)` (`SyncModels.kt:84-87`) يُرجع `false` عندما `retryCount >= 5` (أو عند `CONFLICT` أو `UPLOADED`).

### 2. هل تعود العناصر الفاشلة نهائياً إلى الاستعلام؟ `[Verified from source]`
- **نعم — تعود في كل دورة مزامنة!**
- الاستعلام في `AuditAndSyncDao.kt:74-82`:
  ```sql
  SELECT * FROM sync_queue
  WHERE sync_status IN ('PENDING_UPLOAD', 'FAILED')
  ORDER BY created_at ASC
  LIMIT :limit
  ```
- المعامل الافتراضي `limit = 50` (ممرَّر في `OfflineFirstSyncRepository.kt:168`).
- **لا يوجد شرط `AND retry_count < 5`** في SQL.
- **الأثر `[Verified from source / Inferred impact]`:**
  - تُجلَب العناصر الفاشلة نهائياً (الأقدم `created_at ASC`) ضمن نافذة الـ `50` صفاً في كل تشغيل، ثم تُتخطَّى في حلقة Kotlin (`OfflineFirstSyncRepository.kt:170-173`) مع زيادة العداد `skipped++` فقط.
  - عند تراكم **`50` عنصراً أو أكثر** بحالة `FAILED` و`retry_count >= 5` (وهي الأقدم)، **لن يصل أي عنصر `PENDING_UPLOAD` جديد إلى حلقة المزامنة إطلاقاً** → **تجويع كامل لطابور الرفع (Queue Starvation)**!
  - **ملاحظة إضافية حول `SyncRunReport.skippedCount`:** العداد `skipped` يُخزَّن في `SyncRunReport.skippedCount` (`OfflineFirstSyncRepository.kt:347`) لكن لا يظهر في نص `summaryMessage` (`:331-341`).
  - **إعادة التعيين اليدوية (`AuditAndSyncDao.kt:105-128`):** `resetAllFailedForRetry()` يعيد **كل** صفوف `FAILED` (بما فيها التي وصلت لفشل دائم كـ `400`/`401`/`403` أو ملف محلي مفقود) إلى `PENDING_UPLOAD` و`retry_count = 0` دون تمييز سبب الفشل.

---

## D. الإخفاقات الصامتة في عملية السحب (Silent Pull Failures)

### 1. إسقاط السجلات اليتيمة بصمت مع تقديم المؤشر الزمني `[Verified from source]`
في `OfflineFirstSyncRepository.kt:290-329`:
- عند نجاح استجابة `GET /api/v1/field/reviews/pull`، يُضبط فوراً:
  `pullTime = response.serverTimeEpochMs` (`:296`).
- ولكل قائمة من القوائم الثلاث (`diagnoses`, `expertReviews`, `reviewRequests`):
  ```kotlin
  if (farmDao.getFarmByIdOnce(dto.farmId) != null &&
      visitDao.getVisitByIdOnce(dto.visitId) != null) { ... }
  ```
- **إذا لم تكن المزرعة أو الزيارة موجودة محلياً** (مثلاً جهاز جديد، أو سجل قادم من جهاز آخر/تثبيت آخر، أو وصول `pull` قبل إتمام رفع المزرعة/الزيارة):
  - **يُسقط السجل بصمت** بدون `audit_log`، بدون عداد `dropped/skipped`، وبدون رسالة خطأ!
  - **الأخطر:** السطر `:326-329` يحدّث `lastServerPullAtEpochMs = pullTime` (أي `response.serverTimeEpochMs`) رغم إسقاط سجلات لم تُحفظ محلياً.
  - **النتيجة `[Inferred]`:** في عمليات السحب اللاحقة التي تعتمد `since = lastServerPullAtEpochMs`، **لن يعيد الخادم إرسال تلك السجلات غالباً** فتضيع نهائياً من هذا الجهاز دون علم المندوب.

### 2. فشل طلب Pull لا يظهر كفشل في `SyncRunReport` أو `SyncWorker` أو الواجهة `[Verified from source]`
- `apiClient.pullExpertReviews(...)` (`SyncApiClient.kt:252-287`) يعيد `Result<ServerPullResponseDto>`، وفي السطر `:279-281` يحوّل أي رمز HTTP خارج `200..299` (بما في ذلك **`401`, `403`, `429`, `500`**) إلى استثناء عام داخل `runCatching` يحمل نصاً فقط دون رمز حالة منظّم.
- في `OfflineFirstSyncRepository.kt:338-340`:
  ```kotlin
  if (pullResult.isFailure) {
      append(" — تعذر جلب تحديثات الخبير حالياً")
  }
  ```
- **لكن `failed` (`SyncRunReport.failedCount`) لا يُزاد إطلاقاً عند فشل Pull!** (`:343-354`).
- **الأثر على `SyncWorker.kt:42-46`:**
  ```kotlin
  return if (report.failedCount > 0 && runAttemptCount < 3) Result.retry() else Result.success()
  ```
  - إذا نجح Push (أو كانت قائمة الانتظار فارغة) بينما فشل Pull، يُرجع `SyncWorker` القيمة **`Result.success()`** ولا يعيد المحاولة!
- **الأثر على `SyncCenterViewModel.kt:109-119`:**
  - `statusMessage = if (report.wasConfigured) report.message else null`
  - `errorMessage = if (!report.wasConfigured) report.message else null`
  - **النتيجة:** يظهر فشل Pull داخل **رسالة الحالة العادية (نجاح/ملخص)** وليس في شريط الخطأ `errorMessage`، ولا تُجدوَل إعادة محاولة فورية في السطر `:110` لأن `report.failedCount == 0`.
- **حماية جزئية موجودة `[Verified from source]`:** عند فشل Pull، يبقى `pullTime = null`، فلا يكتب `recordSyncTimestamp()` فوق `lastServerPullAtEpochMs` السابق (`AppPreferencesDataStore.kt:115-117`).

---

## E. سياسة التراجع وإعادة المحاولة (Backoff and Retry Policy)

### 1. الفجوة بين السياسة الموثّقة والسلوك الفعلي `[Verified from source]`

| العنصر | السياسة / الوثيقة | السلوك الفعلي في المصدر | الدليل |
| --- | --- | --- | --- |
| `SyncPolicy.computeBackoffMinutes(retryCount)` | تأخير أسي بالدقائق (1، 2، 4، 8، 16، 32، سقف 60 دقيقة) | **كود غير مستدعى إطلاقاً في وقت التشغيل (Dead Code)** — مُستدعى فقط داخل اختبار الوحدة `SyncPolicyTest.kt:73-82` | `SyncModels.kt:92-95` + بحث `grep` على `android/app/src/main/` (`0` استدعاءات) |
| وقت المحاولة القادمة لكل عنصر | مؤجل حسب `retry_count` | **لا يوجد عمود `next_retry_at`** في جدول `sync_queue` (`SyncQueueEntity.kt:17-48`)؛ كل عنصر `FAILED` بـ `retry_count < 5` يُعاد فوراً في كل تشغيل للمزامنة | `SyncQueueEntity.kt`, `AuditAndSyncDao.kt:74-82` |
| `WorkManager` الدوري | كل 6 ساعات مع `BackoffPolicy.EXPONENTIAL` بأساس 15 دقيقة | يعمل على مستوى **المهمة كلها** وليس لكل عنصر؛ ويتوقف عن `Result.retry()` بعد `runAttemptCount >= 3` | `SyncWorker.kt:42,65-68` |
| `WorkManager` الفوري | `BackoffPolicy.EXPONENTIAL` بأساس 1 دقيقة | يُجدوَل مع `ExistingWorkPolicy.KEEP` عند وجود `report.failedCount > 0` من الواجهة فقط | `SyncWorker.kt:77-88`, `SyncCenterViewModel.kt:110-112` |
| استجابة HTTP `408` / `429` / `5xx` | مؤقتة — إعادة محاولة أسية | تُعلَّم `FAILED` مع `retry_count + 1`، **ولا يُقرأ رأس `Retry-After`** لحالة `429`/`503`، وتُعاد في الدورة التالية مباشرة دون انتظار الدقائق المحسوبة | `SyncModels.kt:73-76`, `OfflineFirstSyncRepository.kt:241-260` |
| استجابة HTTP `401` / `403` | تتطلب مصادقة/صلاحية | تُصنَّف `PermanentError` وتُثبَّت عند `retry_count = 5` (مؤكدة باختبار `SyncPolicyTest.kt:58-59`)؛ ولا يوجد refresh أو إعادة تسجيل دخول | `SyncModels.kt:77-80`, `OfflineFirstSyncRepository.kt:261-280` |
| استجابة HTTP `409` | تعارض — عزل يدوي | تُعلَّم `CONFLICT` وتُكتب في `audit_log` (`SYNC_CONFLICT`) وتُستبعد من `getActionableItemsOnce` — لكن `SyncCenterScreen` يسمح بإعادة تعيينها يدوياً إلى `PENDING_UPLOAD` عبر `resetItemForManualRetry` | `OfflineFirstSyncRepository.kt:206-240`, `AuditAndSyncDao.kt:112` |
| خطأ دائم + وجود عناصر `FAILED` | لا تُعاد المحاولة | **تأثير جانبي:** عند وقوع `PermanentError` فقط في تشغيل ما، يزداد `failed++` (`OfflineFirstSyncRepository.kt:262`) فيُرجع `SyncWorker` (`:42`) `Result.retry()` وتُجدوَل إعادة تشغيل غير ضرورية 3 مرات رغم أن العنصر لن يُعاد تلقائياً! | `OfflineFirstSyncRepository.kt:262`, `SyncWorker.kt:42`, `SyncCenterViewModel.kt:110` |

*(كما لا توجد إمكانية التحقق التشغيلي من توقيت `WorkManager` الفعلي على جهاز أندرويد في هذه البيئة — يحتاج اختباراً تشغيلياً `[Inferred]`.)*

---

## F. السلامة المرجعية في Room (`AffectedAreaEntity.visit_id`)

### 1. الحقائق المثبتة من المصدر `[Verified from source]`
- في `SpatialEntities.kt:88-116`:
  - جدول `affected_areas` يحتوي `ForeignKey` واحد فقط: `farm_id → farms(farm_id)` مع `onDelete = ForeignKey.RESTRICT`.
  - العمود `visit_id: String?` مُفهرَس (`Index(value = ["visit_id"])` بالسطر `:100`) **بدون `ForeignKey` إلى `visits(visit_id)`**.
- **السبب الجذري التاريخي الموثّق في `DatabaseMigrations.kt`:**
  - أُنشئ جدول `affected_areas` في **`MIGRATION_1_2`** (`DatabaseMigrations.kt:46-75`).
  - أُنشئ جدول `visits` لاحقاً في **`MIGRATION_2_3`** (`DatabaseMigrations.kt:83-108`).
  - أي أن جدول `visits` **لم يكن موجوداً بعد** وقت كتابة `MIGRATION_1_2`، فتعذّر إضافة `FOREIGN KEY(visit_id) REFERENCES visits(visit_id)` آنذاك، ولم تُضَف علاقة مرجعية لاحقاً في `MIGRATION_2_3` أو `3_4` أو `4_5`.
- **غياب التحقق البرمجي في المستودع (`OfflineFirstSpatialRepository.kt:228-233`):**
  - تتحقق `saveAffectedArea()` من وجود `farmDao.getFarmByIdOnce(draft.farmId)` داخل المعاملة، **لكنها لا تتحقق من وجود `visitDao.getVisitByIdOnce(draft.visitId)` عندما `draft.visitId != null`**.
- **الوضع مقارنة ببقية الجداول (`ReviewEntities.kt`, `VisitEntities.kt`, `TreatmentEntities.kt`):** كل الجداول المضافة بدءاً من v3 (`visit_symptoms`, `visit_photos`, `diagnoses`, `expert_reviews`, `review_requests`, `attachments`, `treatments`) تُلزم `ForeignKey` على `visit_id → visits(visit_id)` بسياسة `ON DELETE RESTRICT` (حتى لو كان `visit_id` يقبل `NULL` مثل `treatments`).

### 2. هل يحتاج `visit_id` إلى Foreign Key وما سياسة `onDelete` المناسبة؟
- **نعم — يُوصى بشدة `[Proposed / Requires owner decision]`** باتساق مع بقية مخطط قاعدة البيانات.
- **سياسة `onDelete` الأنسب:** **`ForeignKey.RESTRICT`** (مطابقة لبقية جداول التطبيق الـ `10` الأخرى ذات المفاتيح الأجنبية، بما فيها `treatments.visit_id` القابل لـ `NULL`، وتمنع حذف زيارة مرتبطة بمنطقة إصابة موثّقة علمياً). البديل `SET_NULL` متاح نظرياً إن أراد المالك السماح بحذف الزيارة دون مسح المنطقة `[Requires owner decision]`.

### 3. هل توجد بيانات حالية قد تتأثر؟ وما أثر ذلك على Room v5؟
- **دليل مفقود لا يمكن الجزم به:** لا توجد قاعدة بيانات أجهزة حقيقية أو بيانات إنتاجية في مساحة العمل لمعرفة ما إذا كانت هناك صفوف `affected_areas` حالية تحمل `visit_id` غير موجود في `visits` (يتيم) أو من مزرعة مختلفة.
- **الأثر على Room v5 والترحيلات المستقبلية `[Verified from source]`:**
  - **لا يمكن** تعديل `AffectedAreaEntity` داخل `version = 5` دون كسر التحقق من المخطط (schema identity hash) للتركيبات المثبّتة مسبقاً على v5.
  - إضافة `FOREIGN KEY` في SQLite تتطلب **ترحيلاً جديداً (`v5 → v6` أو أعلى)** وإعادة بناء الجدول (`CREATE TABLE affected_areas_new ...` → `INSERT INTO ... SELECT ...` → `DROP TABLE affected_areas` → `ALTER TABLE RENAME` + إعادة إنشاء الـ 5 فهارس) لأن SQLite لا يدعم `ALTER TABLE ADD CONSTRAINT`.
  - قبل تفعيل القيد في الترحيل، يجب فحص ومعالجة أي صفوف يتيمة (مثلاً تحويلها إلى `NULL` مع توثيق في `audit_log` بعد موافقة المالك) حتى لا يفشل الترحيل `[Requires owner decision]`.
  - يتطلب أيضاً الحفاظ على `5.json` الأصلي (المفقود حالياً من مساحة العمل) وتوفير اختبارات `MigrationTestHelper`.

---

## 4. ملخص الأدلة المفقودة (لم تُخمَّن)
1. ملفات `android/app/schemas/.../5.json` و`1.json`–`4.json` غير موجودة محلياً.
2. لا توجد بيئة JDK 17 / Gradle / Android SDK أو `.git` أو بيانات أجهزة فعلية للتحقق التشغيلي من:
   - توقيت إعادة المحاولة الفعلي لـ `WorkManager`.
   - وجود صفوف `affected_areas.visit_id` يتيمة أو صفوف `sync_queue` فاشلة نهائياً على أجهزة المندوبين.
   - سباق التزامن الفعلي بين `deleteLocalPhotoBeforeUpload` و`SyncWorker`.
3. لا يوجد عقد رسمي معتمَد بعد من فريق الباكند لكيفية استقبال البيانات الوصفية للوسائط، أو آلية `pagination`/`cursor`، أو المصادقة (`Authorization`).
