# APP-AGRI-TECH — ANDROID PHASE 1.8
# خطة الجاهزية للتنفيذ المرحلي لإصلاحات أندرويد (READ-ONLY PLANNING — NO CODE CHANGES)

- **المسار:** `docs/reference/ANDROID_PHASE_1_8_IMPLEMENTATION_READINESS_PLAN.md`
- **النطاق:** مشروع أندرويد المندوب الزراعي فقط (`SYSTEM A` — `android/`, `sd.potato.ews.fieldapp`, `versionName = "0.6.0-phase6"`, `versionCode = 6`, Room `v5`).
- **المرجع المعتمد:**
  - `docs/reference/ANDROID_API_AUDIT.md`
  - `docs/reference/ANDROID_PHASE_1_7_1_ROOT_CAUSE_REPORT.md`
  - `docs/reference/ANDROID_PHASE_1_7_2_REVISED_REMEDIATION_PLAN.md`
  - `docs/reference/ANDROID_PHASE_1_7_2_COMPLETION_REPORT.md` *(مكتملة توثيقياً — لم يُعدَّل أي ملف من ملفاتها)*
- **الوضع:** `READ-ONLY PLANNING — NO CODE CHANGES` (لم يُعدَّل أي Kotlin أو Room أو Gradle أو Manifest أو `API_CONTRACT.md` أو Backend أو Dashboard).
- **وسوم الأدلة المستخدمة:** `[Verified from source]` | `[Proposed implementation]` | `[Requires owner decision]` | `[Requires Backend coordination]` | `[Blocked by toolchain/evidence]`
- **ملاحظة تصحيحية رُصدت أثناء التحقق المباشر من المصدر في هذه المرحلة:** خلافاً لما ورد بإيجاز في `ANDROID_PHASE_1_7_1_ROOT_CAUSE_REPORT.md:90` *(ولم يُعدَّل التقرير القديم التزاماً بقيود القراءة فقط)*، فإن `OfflineFirstVisitRepository.deleteLocalPhotoBeforeUpload()` **يستدعي فعلياً** `photoStorageManager.deleteFileSafely(target.compressedFilePath)` و`photoStorageManager.deleteFileSafely(target.localFilePath)` عند السطرين `:433-434` بعد إغلاق المعاملة `[Verified from source]`. لذلك لا يقتصر خطر السباق على الكتابة فوق `remote_file_ref` فحسب، بل يشمل **احتمال حذف الملف المحلي الفيزيائي** لصورة بدأ أو اكتمل رفعها.

---

## 0. تقسيم التنفيذ إلى مراحل صغيرة قابلة للاختبار (Micro-Phases)

| المرحلة التنفيذية | البنود | يحتاج ترحيل Room؟ | يحتاج موافقة مالك / Backend؟ | الحالة الحالية للبدء |
| --- | --- | --- | --- | --- |
| **R1 — سلامة الطابور (محلي بالكامل)** | **C** | **لا** | لا | **جاهزة للتنفيذ** *(مقيّدة ببيئة البناء والاختبار)* |
| **R2 — التحقق المكاني البرمجي (محلي بالكامل)** | **F1** | **لا** | لا | **جاهزة للتنفيذ** *(مقيّدة ببيئة البناء والاختبار)* |
| **R3 — تقارير السحب وتصنيف الأخطاء غير المصادقوية** | **D1** (إظهار الفشل وعدم إخفائه) + **E1a** (فصل `failedRetryable` عن `permanentFailed`) | **لا** | لا (داخل العميل) | **جاهزة للتنفيذ** *(مع إبقاء `401`/`403` معلّقة على E1b)* |
| **R4 — دورة حياة الوسائط والتزامن والاسترداد** | **B** | **لا** *(مؤقتاً عبر `updated_at`)* | **جزئياً** (سياسة `RETAKE_PHOTO` للصور غير المرفوعة) | **جاهزة جزئياً** *(الحماية الأساسية جاهزة؛ قرار `RETAKE_PHOTO` معلَّق)* |
| **R5 — حزمة ترحيل Room الموحَّدة (`v5 → v6`)** | **F2** + **E2** (`next_retry_at`) + **D2** (`pending_server_records`) | **نعم (`v5 → v6`)** | **نعم** (قرارات `onDelete` والاحتفاظ والـ orphans + مخططات `1.json`–`5.json`) | **محجوبة (`BLOCKED`)** |
| **R6 — عقد المصادقة والأخطاء والـ `Retry-After`** | **E1b** (`401`/`403` + Auth) | ربما (لا لتخزين التوكن المشفّر) | **نعم** (عقد المصادقة من Backend + قرار المالك) | **محجوبة (`BLOCKED`)** |
| **R7 — عقد السحب المرحّل (`Cursor / Pagination / Ack`)** | **D3** | ربما | **نعم** (عقد Pull جديد من Backend) | **محجوبة (`BLOCKED`)** |
| **R8 — عقد رفع الوسائط والبيانات الوصفية** | **A** | **لا** (محتملة حسب الخيار) | **نعم** (اختيار العقد بين المالك وBackend) | **محجوبة (`BLOCKED`)** |

> **لماذا دمج `F2` و`E2` و`D2` كمقترح في `R5`؟** لتجنّب تعدد ترحيلات Room المتتالية على الأجهزة الميدانية دون حاجة — على أن يُنفَّذ كل منها باختبار ترحيل مستقل، ولا يبدأ أي ترحيل قبل استعادة مخططات `1.json`–`5.json` ووجود SDK/Gradle لتشغيل `MigrationTestHelper`.

---

## 1. خطة تنفيذ سلامة الطابور (`C` — المرحلة `R1`)

### الوضع الحالي `[Verified from source]`
- `AuditAndSyncDao.kt:74-82`:
  ```sql
  SELECT * FROM sync_queue
  WHERE sync_status IN ('PENDING_UPLOAD', 'FAILED')
  ORDER BY created_at ASC
  LIMIT :limit
  ```
- `OfflineFirstSyncRepository.kt:168-173`: يمرّر `limit = 50` ثم يتخطى الصفوف التي `retryCount >= 5` في الذاكرة عبر `SyncPolicy.shouldAutoRetry()`.
- `OfflineFirstSyncRepository.kt:331-347`: يحسب `skipped` ويخزّنه في `SyncRunReport.skippedCount` لكنه لا يظهره في `summaryMessage`.
- `SyncCenterViewModel.kt:110-112` و`SyncWorker.kt:42`: يُعيدان جدولة المزامنة متى كان `report.failedCount > 0`.
- `AuditAndSyncDao.kt:117-127`: `resetAllFailedForRetry()` يعيد **كل** صفوف `FAILED` بما فيها التي وصلت لفشل دائم (`retry_count = 5`) إلى `PENDING_UPLOAD`.

### خطوات التنفيذ الصغيرة المقترحة `[Proposed implementation]`
1. **R1.1 — استبعاد المستنفدة من استعلام SQL (`AuditAndSyncDao.kt`):**
   - تعديل `getActionableItemsOnce` ليقبل `maxRetries: Int = SyncPolicy.MAX_AUTO_RETRIES` ويضيف الشرط:
     ```sql
     WHERE (sync_status = 'PENDING_UPLOAD')
        OR (sync_status = 'FAILED' AND retry_count < :maxRetries)
     ORDER BY created_at ASC
     LIMIT :limit
     ```
   - *(ملاحظة: لا يُغيَّر مخطط Room في `R1`. يمكن لاحقاً تقييم فهرس مركب `(sync_status, retry_count, created_at)` ضمن `R5` إن تضخم الطابور ميدانياً.)*
2. **R1.2 — الحفاظ على قابلية مراجعة الفشل الدائم:**
   - **عدم حذف** أي صف بلغ `MAX_AUTO_RETRIES`، والإبقاء عليه مرئياً في `observeAllQueueItems()` و`observeCountByStatus(SyncStatus.FAILED)` وفلتر `SyncQueueFilterMode.FAILED`.
   - إضافة استعلامات قراءة فقط في `SyncQueueDao`:
     - `observePermanentlyFailedCount(maxRetries: Int): Flow<Int>` (`WHERE sync_status = 'FAILED' AND retry_count >= :maxRetries`)
     - `getRetryableFailedItemsOnce(maxRetries: Int): List<SyncQueueEntity>`
   - إظهار عدد العناصر المتوقفة نهائياً في `SyncQueueSummary` و`summaryMessage` (مع عرض سبب `last_error`) حتى يراها المندوب بدلاً من اختفائها الصامت.
   - قصر زر "إعادة المحاولة للكل" الافتراضي على `retry_count < :maxRetries` (أو إظهار تأكيد صريح قبل إعادة محاولة الفشل الدائم).
3. **R1.3 — فصل `skippedCount` وإزالة فحص التخطي غير الضروري كحاجز نافذة:**
   - إبقاء `SyncPolicy.shouldAutoRetry()` كطبقة حماية دفاعية داخلية فقط، مع ضمان أن استعلام SQL هو الذي يختار العناصر القابلة للتنفيذ فعلياً.

### معايير القبول والاختبار الإلزامي لـ `R1`
- **اختبار تجويع الطابور الإلزامي:** إدخال **`60` صفاً بحالة `FAILED` و`retry_count = 5`** (أقدم زمنياً) + **`5` صفوف بحالة `PENDING_UPLOAD`** (أحدث زمنياً):
  - استدعاء `getActionableItemsOnce(limit = 50, maxRetries = 5)` يجب أن يُرجع الصفوف الـ `5` `PENDING_UPLOAD` فقط.
  - تنفيذ دورة `runSyncOnce()` يجب أن يرفع الـ `5` `PENDING_UPLOAD` كاملةً في دورة واحدة.
  - الصفوف الـ `60` الفاشلة نهائياً تبقى في `sync_queue` بحالتها و`last_error` دون حذف أو تعديل.
- اختبار حدودي: `FAILED` بـ `retry_count = 4` **يدخل** الاستعلام؛ `FAILED` بـ `retry_count = 5` **يُستبعد**؛ `CONFLICT` و`UPLOADED` و`LOCAL_ONLY` و`UPLOADING` **لا تدخل** الاستعلام.
- اختبار عدّاد `observePermanentlyFailedCount(5)` يعيد `60`.

---

## 2. خطة تنفيذ دورة حياة الوسائط والتزامن (`B` — المرحلة `R4`)

### الوضع الحالي والاختلافات بين أنواع الوسائط الثلاثة `[Verified from source]`

| النوع | الجدول والملف | يمتلك `is_active`؟ | مسار حذف محلي؟ | فجوة التزامن الحالية |
| --- | --- | --- | --- | --- |
| `VISIT_PHOTO` | `visit_photos` (`VisitEntities.kt:166-256`) | **نعم** | نعم (`OfflineFirstVisitRepository.kt:386-435`؛ يحذف الملفات فعلياً في `:433-434`!) | لا يُضبط `upload_status='UPLOADING'` قبل الشبكة؛ `getPhotoByIdOnce()` لا يفحص `is_active`؛ `deleteLocalPhotoBeforeUpload()` يقرأ خارج المعاملة ويكتب `target.copy(...)` دون إلغاء `sync_queue`؛ `RETAKE_PHOTO` (`:328-336`) لا يراجع `sync_queue`؛ `updateLinkedEntitySyncStatus()` (`:478-492`) يستخدم `photo.copy(...)`. |
| `ATTACHMENT` | `attachments` (`ReviewEntities.kt:239-325`) | **لا** | لا | لا يُضبط `upload_status='UPLOADING'` قبل الشبكة؛ `updateLinkedEntitySyncStatus()` (`:493-507`) يستخدم `attachment.copy(...)`؛ `retryAllFailedItems()` قد يغيّر حالة مرفق سبق رفعه. |
| `FOLLOWUP_PHOTO` | `followup_photos` (`TreatmentEntities.kt:208-291`) | **لا** | لا | لا يُضبط `upload_status='UPLOADING'` قبل الشبكة؛ `updateLinkedEntitySyncStatus()` (`:508-522`) يستخدم `photo.copy(...)`؛ `retryAllFailedItems()` قد يغيّر حالة صورة سبق رفعها. |

### بروتوكول المراحل الثلاث (`Claim → Network I/O → Conditional Commit`) `[Proposed implementation]`

> **قاعدة صارمة:** لا تُفتح أي معاملة Room (`database.withTransaction`) أثناء طلب الشبكة HTTP.

1. **المرحلة 1 — `Claim` (داخل `withTransaction` قصيرة قبل الشبكة):**
   - تحديث `sync_queue` شرطياً وإرجاع `rowsAffected`:
     ```sql
     UPDATE sync_queue
     SET sync_status = 'UPLOADING', updated_at = :now
     WHERE queue_id = :queueId
       AND (sync_status = 'PENDING_UPLOAD' OR (sync_status = 'FAILED' AND retry_count < :maxRetries))
     ```
     إن كان `rowsAffected == 0` تُتخطى عملية الرفع.
   - **للوسائط الثلاثة داخل نفس المعاملة:**
     - `VISIT_PHOTO`: `UPDATE visit_photos SET upload_status = 'UPLOADING', updated_at = :now WHERE photo_id = :id AND is_active = 1 AND (remote_file_ref IS NULL OR remote_file_ref = '') AND upload_status IN ('PENDING_UPLOAD', 'FAILED')`.
       - *ملاحظة:* إن كان `remote_file_ref` موجوداً بالفعل (`IS NOT NULL AND != ''`) → لا يُعاد رفع الملف؛ يُعلَّم عنصر الطابور `UPLOADED` مباشرةً!
       - *ملاحظة:* إن كان `is_active = 0` → يُطبَّق قرار السياسة المعتمدة (`[Requires owner decision]`: افتراضياً في غياب قرار الأرشيف، لا يُرفع السجل المحذوف محلياً ويُخرج من الطابور بحالة غير قابلة لإعادة المحاولة مع تسجيل سبب في `last_error` و`audit_log`؛ أما سلوك `RETAKE_PHOTO` فينتظر قرار المالك).
     - `ATTACHMENT`: `UPDATE attachments SET upload_status = 'UPLOADING', updated_at = :now WHERE attachment_id = :id AND (remote_file_ref IS NULL OR remote_file_ref = '') AND upload_status IN ('PENDING_UPLOAD', 'FAILED')`.
     - `FOLLOWUP_PHOTO`: `UPDATE followup_photos SET upload_status = 'UPLOADING', updated_at = :now WHERE photo_id = :id AND (remote_file_ref IS NULL OR remote_file_ref = '') AND upload_status IN ('PENDING_UPLOAD', 'FAILED')`.
   - قراءة مسار الملف وبصمة `SHA-256` من الكيان الحالي داخل `Claim` قبل تحرير المعاملة.
2. **المرحلة 2 — `Network I/O` (خارج أي معاملة DB):**
   - تنفيذ `uploadMediaFile()` مع `Idempotency-Key = queueId` و`X-Content-SHA256` و`X-Original-SHA256`.
   - عدم إجراء أي كتابة على قاعدة البيانات أثناء البثّ.
3. **المرحلة 3 — `Conditional Commit` (داخل `withTransaction` قصيرة بعد الشبكة):**
   - استبدال `updatePhoto(copy)` و`updateAttachment(copy)` باستعلامات أعمدة ضيقة **لجميع الوسائط الثلاثة**:
     - **عند النجاح (`Success`):**
       ```sql
       UPDATE <media_table>
       SET upload_status = 'UPLOADED',
           remote_file_ref = COALESCE(NULLIF(:remoteRef, ''), remote_file_ref),
           updated_at = :now
       WHERE <pk> = :id
       ```
       *(لا يلمس `is_active` في `visit_photos`، ولا يستبدل `remote_file_ref` موجوداً بقيمة `NULL` أو نص فارغ!)*
     - **عند الفشل (`RetryableError` / `PermanentError` / `Conflict`):**
       ```sql
       UPDATE <media_table>
       SET upload_status = :newStatus,
           updated_at = :now
       WHERE <pk> = :id
         AND upload_status = 'UPLOADING'
         AND (remote_file_ref IS NULL OR remote_file_ref = '')
       ```
       *(يمنع تماماً إرجاع صورة/مرفق سبق رفعه إلى `FAILED` أو `PENDING_UPLOAD`!)*
   - تحديث `sync_queue` شرطياً `WHERE queue_id = :queueId AND sync_status = 'UPLOADING'` لمنع الكتابة فوق صف أُلغي أو أُعيد تعيينه.

### حماية الحذف المحلي (`deleteLocalPhotoBeforeUpload()`) والاستبدال (`RETAKE_PHOTO`)
- **`deleteLocalPhotoBeforeUpload()`:**
  - نقل كل التحقق والتحديث إلى داخل `database.withTransaction`:
    1. `UPDATE visit_photos SET is_active = 0, updated_at = :now, updated_by = :actor WHERE photo_id = :id AND is_active = 1 AND (remote_file_ref IS NULL OR remote_file_ref = '') AND upload_status NOT IN ('UPLOADING', 'UPLOADED')`.
    2. فحص `rowsAffected == 1`. إذا كان `0`، تُرفض العملية فوراً **ولا تُستدعى `deleteFileSafely()` مطلقاً** (فحص وجود الصورة أولاً لإعطاء رسالة عربية واضحة إن لم توجد مقابل كونها قيد الرفع/مرفوعة).
    3. في نفس المعاملة: تحديث/إلغاء صف `sync_queue` الخاص بها (`WHERE entity_type = 'VISIT_PHOTO' AND entity_id = :id AND sync_status IN ('PENDING_UPLOAD', 'FAILED')`) وتسجيل `audit_log` (`DELETE_LOCAL_PHOTO_BEFORE_UPLOAD`).
    4. **فقط بعد نجاح التزام (`commit`) المعاملة بـ `rowsAffected == 1`**، تُستدعى `photoStorageManager.deleteFileSafely(...)`.
- **`RETAKE_PHOTO` (`OfflineFirstVisitRepository.kt:328-336`):**
  - استبدال `previousActive.copy(isActive = false)` بـ `UPDATE visit_photos SET is_active = 0, updated_at = :now, updated_by = :actor WHERE photo_id = :prevId AND is_active = 1` حتى لا تُمسّ `upload_status` أو `remote_file_ref` مطلقاً.
  - **`[Requires owner decision]`:** حسم مصير صف `sync_queue` للصورة السابقة إذا كانت `PENDING_UPLOAD`/`FAILED` بلا `remote_file_ref`: إلغاؤها من الرفع أم رفعها كأرشيف `is_active = false`.
- **حماية `retryQueueItem()` و`retryAllFailedItems()` (`OfflineFirstSyncRepository.kt:111-141`):**
  - عند إعادة محاولة عنصر وسائط يدوياً، يُحدَّث `upload_status` فقط `WHERE (remote_file_ref IS NULL OR remote_file_ref = '') AND upload_status != 'UPLOADED'`.

### قفل `Mutex` وحدود ضمانه
- إضافة `private val syncMutex = Mutex()` داخل `OfflineFirstSyncRepository.runSyncOnce()` باستخدام `syncMutex.tryLock()` (إذا كانت هناك دورة نشطة تعيد `SyncRunReport` يوضح أن مزامنة أخرى قيد التشغيل دون بدء دورة متوازية) أو `withLock` حسب قرار تجربة المستخدم.
- **ما يضمنه `Mutex`:** منع التداخل المتوازي داخل **العملية نفسها (Single Process)** بين `SyncWorker` الدوري و`SyncWorker` الفوري و`SyncCenterViewModel.runSyncNow()`.
- **ما لا يضمنه `Mutex` (حدود واضحة):**
  1. **تعدد العمليات (`Multi-process`):** لا ينسّق بين عمليتَي OS منفصلتَين (مع العلم أن التطبيق الحالي أحادي العملية افتراضياً).
  2. **وفاة العملية / إعادة تشغيل الجهاز (`Process Death / Crash`):** يضيع القفل في الذاكرة وتبقى الصفوف في حالة `UPLOADING` على القرص.
  3. **الاتساق مع الخادم (`Server-side duplicates`):** إذا انقطع الاتصال بعد وصول البايتات وقبل قراءة `200 OK`، فإن `Mutex` لا يمنع تكرار المحاولة لاحقاً — يعتمد المنع هنا على `Idempotency-Key` و`X-Content-SHA256` في Backend.

### استعادة `UPLOADING` العالق بعد إعادة تشغيل التطبيق (`Stale UPLOADING Recovery`)
- في بداية `runSyncOnce()` **داخل `syncMutex`** (وبحد أدنى مرة عند بدء التطبيق/أول تشغيل للمزامنة):
  - تعريف عتبة مهلة زمنية آمنة `STALE_UPLOADING_THRESHOLD_MS` أكبر بوضوح من أطول `readTimeout` (`60_000 ms`) — مثلاً **`10` دقائق (`600_000 ms`)** قابلة للضبط في `SyncPolicy`.
  - داخل `withTransaction`:
    1. استرداد صفوف `sync_queue` التي `sync_status = 'UPLOADING' AND updated_at < :cutoff` → إرجاعها إلى `PENDING_UPLOAD` (دون المساس بـ `retry_count` أو `queue_id` للحفاظ على نفس `Idempotency-Key`!).
    2. استرداد صفوف `visit_photos` و`attachments` و`followup_photos` التي `upload_status = 'UPLOADING' AND (remote_file_ref IS NULL OR remote_file_ref = '') AND updated_at < :cutoff` → إرجاعها إلى `PENDING_UPLOAD` فقط.
    3. تسجيل حدث `STALE_UPLOADING_RECOVERED` في `audit_log` لأغراض التتبع.
  - **ملاحظة حافة (`Edge case`):** إذا غيّر المستخدم ساعة الجهاز للخلف، قد لا يمر شرط `updated_at < cutoff` مؤقتاً — يُستكشف هذا مستقبلاً إن لزم باستخدام `elapsedRealtime` للجلسة الحالية أو `boot_count` أو فحص `WorkManager` لعدم وجود مهمة نشطة فعلياً (بدون افتراض تغيير مخطط Room في `R4`).

### ملاحظة `audit_log` والأنواع الأخرى
- لتفادي توسيع نطاق `R4`، تُعالج عدم اتساق `audit_log.entity_id` (تسجيل `farmId` بدلاً من `photoId`/`attachmentId`) كتحسين لاحق أو مع توثيق `detailsJson` الذي يحتوي بالفعل على المعرفات الدقيقة.
- سياسة منع حذف/استبدال `sync_queue` تُعالج وفق حقيقة أنه لا يوجد `CANCELLED` في `enum class SyncStatus` (`FieldEnums.kt:27-34`): إما حذف صف `sync_queue` غير المرفوع مع تسجيل `audit_log` (بلا ترحيل Room، **يتطلب قرار المالك حول سجل التدقيق**) أو إضافة `CANCELLED` إلى `SyncStatus` (يغيّر القيم المتوقعة في الواجهة والتصدير والباكند).

### اختبارات التزامن وإعادة المحاولة المطلوبة لـ `R4`
- سباق `deleteLocalPhotoBeforeUpload()` أثناء `UPLOADING` (يجب رفض الحذف وعدم استدعاء `deleteFileSafely()`).
- سباق `deleteLocalPhotoBeforeUpload()` بعد `UPLOADED` ووجود `remote_file_ref` (يجب بقاء `remote_file_ref` و`UPLOADED` والملف المحلي).
- `Conditional Commit` عند فشل متأخر لصورة اكتمل رفعها (لا ترجع من `UPLOADED` إلى `FAILED`).
- `Conditional Commit` عند نجاح مع `remoteRef = null` لا يمسح `remote_file_ref` سابقاً موجوداً.
- تشغيل `runSyncOnce()` مرتين بالتوازي (`async` + `async`) → دورة واحدة فقط تعالج الطابور بفضل `Mutex`.
- استرداد صف `UPLOADING` عالق أقدم من `STALE_UPLOADING_THRESHOLD_MS` مع الحفاظ على نفس `queue_id` (`Idempotency-Key`)، وعدم لمس صف `UPLOADING` حديث أو صف لديه `remote_file_ref`.
- تغطية الأنواع الثلاثة جميعها (`VISIT_PHOTO`, `ATTACHMENT`, `FOLLOWUP_PHOTO`).
- `RETAKE_PHOTO` أثناء كون الصورة السابقة `UPLOADED` لا يمسح `remote_file_ref` أو `upload_status`.

---

## 3. خطة تنفيذ السلامة المكانية (`F1` منفصلة عن `F2` — المراحل `R2` و`R5`)

### أ) `F1` — التحقق البرمجي بدون ترحيل Room (`R2` — جاهزة للتنفيذ)
- **الموضع الحالي `[Verified from source]`:** `OfflineFirstSpatialRepository.kt:39-43, 228-233` لا يحتوي حقلاً لـ `visitDao` ولا يفحص `draft.visitId` إطلاقاً.
- **الدالة الموجودة مسبقاً `[Verified from source]`:** `VisitDao.getVisitByIdOnce(visitId: String): VisitEntity?` (`VisitDao.kt:33-34`).
- **التعديل المقترح `[Proposed implementation]`:**
  1. إضافة `private val visitDao = database.visitDao()` في `OfflineFirstSpatialRepository.kt`.
  2. داخل `database.withTransaction` في `saveAffectedArea()` بعد التحقق من وجود `farmDao.getFarmByIdOnce(draft.farmId)`:
     ```kotlin
     val linkedVisitId = draft.visitId
     if (linkedVisitId != null) {
         val visit = requireNotNull(visitDao.getVisitByIdOnce(linkedVisitId)) {
             "تعذر العثور على الزيارة المرتبطة بمنطقة الإصابة"
         }
         require(visit.farmId == draft.farmId) {
             "الزيارة المختارة لا تنتمي إلى هذه المزرعة"
         }
     }
     ```
  3. **ملاحظة:** لا يغيّر `F1` أي جدول أو فهرس أو نسخة قاعدة بيانات، ولا يلمس `FarmBoundary` أو أي كيان آخر.
- **اختبارات `F1` الإلزامية:**
  1. `draft.visitId == null` لمزرعة موجودة → **ينجح**.
  2. `draft.visitId` موجود وينتمي لنفس `draft.farmId` → **ينجح**.
  3. `draft.visitId` **غير موجود** في `visits` → **يفشل** (`Result.isFailure`) ولا يُدرج صف في `affected_areas` أو `audit_log` أو `sync_queue`.
  4. `draft.visitId` موجود لكنه يتبع **مزرعة أخرى** (`visit.farmId != draft.farmId`) → **يفشل** (`Result.isFailure`) ولا يُدرج أي صف.

### ب) `F2` — ترحيل Room لإضافة `FOREIGN KEY(visit_id)` (`R5` — منفصلة ومحجوبة)
- **التصحيح المعتمد من Phase 1.7.2:** SQLite يسمح بـ Forward-Referenced `FOREIGN KEY`؛ السبب المثبت هو غياب القيد من `MIGRATION_1_2` (`DatabaseMigrations.kt:46-75`) و`SpatialEntities.kt:88-116` والترحيلات اللاحقة (`2_3`, `3_4`, `4_5`).
- **متطلبات ما قبل البدء في `F2` (حاجبات صريحة):**
  1. `[Requires owner decision]`: سياسة `onDelete` (`RESTRICT` اتساقاً مع باقي الجداول أم `SET_NULL`).
  2. `[Requires owner decision]`: استراتيجية التعامل مع أي صفوف `affected_areas` يتيمة قائمة مسبقاً على أجهزة ميدانية حية (عدم حذف أي بيانات بصمت).
  3. `[Blocked by toolchain/evidence]`: استعادة مخططات Room `1.json`–`5.json` وتوفر JDK/Gradle/SDK لتشغيل `MigrationTestHelper` للتحقق من حفظ كل الأعمدة والفهارس والبيانات (`affected_areas` table rebuild).
- **قاعدة الفصل:** يُمنع تأخير `F1` انتظاراً لـ `F2`؛ يُنفَّذ `F1` أولاً في `R2`.

---

## 4. خطة تنفيذ إعادة المحاولة والمصادقة (`E` — المراحل `R3`, `R5`, `R6`)

### الوضع الحالي `[Verified from source]`
- `SyncModels.kt:27-32, 66-82`: أربع نتائج فقط (`Success`, `Conflict`, `RetryableError`, `PermanentError`)؛ `401` و`403` كلاهما `PermanentError` (`SyncPolicyTest.kt:58-59` يثبّت ذلك حالياً).
- `OfflineFirstSyncRepository.kt:261-280`: `PermanentError` يزيد **`failed++`** أيضاً، مما يجعل **`SyncWorker.kt:42`** و**`SyncCenterViewModel.kt:110-112`** يُعيدان جدولة المزامنة بلا فائدة!
- `SyncModels.kt:92-95`: `computeBackoffMinutes()` غير مستدعاة في التشغيل الفعلي.
- `SyncApiClient.kt:163-172, 232-241`: لا تقرأ ترويسة `Retry-After`.
- لا يوجد في التطبيق الحالي: شاشة login، تخزين token، `Authorization: Bearer`، refresh token، أو تخزين مشفر (Keystore/EncryptedSharedPreferences).

### التصنيف المستهدف `[Proposed implementation]`

| الفئة | رموز HTTP | نوع `SyncHttpOutcome` المقترح | زيادة `retry_count`؟ | `Result.retry()`؟ | يعتمد على Backend/Auth؟ |
| --- | --- | --- | --- | --- | --- |
| **`AuthRequired`** | `401` | `AuthRequired(message, httpCode = 401)` | **لا** (يبقى `PENDING_UPLOAD` ولا يُحرق `retry_count = 5`) | **لا** (يُوقف دورة المزامنة فوراً ويعرض طلب إعادة مصادقة) | **نعم (`R6`)** |
| **`PermissionDenied`** | `403` | `PermissionDenied(message, httpCode = 403)` | **لا** يُعاد تلقائياً (يُعلَّم فشل صلاحية دائم + `audit_log`) | **لا** | **نعم (`R6`)** لرموز/رسائل الرفض |
| **`PermanentError`** (تحقق/عقد) | `400`, `404`, `422` وبقية `4xx` غير (`401`/`403`/`408`/`409`/`429`) | `PermanentError(message, httpCode)` | يثبَّت عند `MAX_AUTO_RETRIES` أو حالة مستقلة | **لا** | جزئياً (مخطط `fieldErrors`) |
| **`Conflict`** | `409` | `Conflict(message)` | لا (يُعزل في `CONFLICT` + `audit_log`) | **لا** | `[Requires owner decision]` لسياسة الحل |
| **`RetryableError`** | `408`, `429`, `500–599`, أخطاء الشبكة/I/O | `RetryableError(message, httpCode, retryAfterSeconds)` | **نعم** (`+1`) | **نعم** | اختياري (`Retry-After`) |

### التفصيل المرحلي
- **`R3` (محلي — بدون Auth أو ترحيل Room):**
  - فصل عداد `retryableFailedCount` عن `permanentFailedCount` في `SyncRunReport` حتى **لا** يُعيد `SyncWorker.kt:42` أو `SyncCenterViewModel.kt:110` جدولة إعادة محاولة بسبب `PermanentError` وحده!
  - تحليل ترويسة `Retry-After` (صيغتا delta-seconds وHTTP-date) داخل `HttpSyncApiClient` مع تثبيت حد أدنى `0` وحد أقصى آمن (مثلاً `24` ساعة) وتمريرها ضمن `RetryableError`.
  - دالة مساعدة نقية في `SyncPolicy.computeNextRetryDelayMillis(retryCount, retryAfterSeconds)` تحترم `Retry-After` إن وُجد وإلا `computeBackoffMinutes(retryCount)`.
- **`R5` (مع ترحيل Room `v5 → v6`):**
  - إضافة عمود `next_retry_at: Long? = null` إلى `sync_queue` وتصفية `getActionableItemsOnce` بشرط `AND (next_retry_at IS NULL OR next_retry_at <= :nowEpochMs)` (مع حفظ القيمة من `computeNextRetryDelayMillis`).
  - استخدام jitter اختياري لمنع تزامن ضربات الأجهزة عند عودة الخادم.
- **`R6` (محجوبة على قرار المصادقة وعقد Backend):**
  - تفعيل `AuthRequired` (`401`) و`PermissionDenied` (`403`) **وتحديث `SyncPolicyTest.kt:58-59`** عند اعتماد العقد فقط.
  - لا يُفترض أي نوع مصادقة (JWT / OAuth / Session / Device token) أو وجود refresh token حتى يصدر قرار مكتوب من مالك المشروع وفريق Backend.
  - معالجة فشل Pull بـ `401`/`403` بنفس التصنيف بدلاً من الاستثناء النصي العام في `SyncApiClient.kt:279-281`.

---

## 5. خطة تنفيذ سلامة السحب (`D` — المراحل `R3`, `R5`, `R7`)

### الوضع الحالي `[Verified from source]`
- `OfflineFirstSyncRepository.kt:295-329`: يضبط `pullTime = response.serverTimeEpochMs` حتى لو أُسقطت سجلات يتيمة (`farmDao.getFarmByIdOnce` أو `visitDao.getVisitByIdOnce` يساوي `null`).
- `OfflineFirstSyncRepository.kt:338-354`: `pullResult.isFailure` يُلحِق نصاً بـ `summaryMessage` فقط ولا يزيد `failedCount` → `SyncWorker.kt:42` يعيد `Result.success()` و`SyncCenterViewModel.kt:116-117` يعرض الخطأ في `statusMessage` لا `errorMessage`.
- `ServerPullResponseDto` (`SyncApiClient.kt:90-95`): لا يحتوي `cursor` أو `limit` أو `hasMore`.

### التفصيل المرحلي
- **`R3` — إصلاح الإبلاغ الفوري (`D1` — بدون ترحيل Room):**
  - إضافة الحقول التالية إلى `SyncRunReport`: `pullSucceeded: Boolean`, `pullHttpCode: Int?`, `pullErrorMessage: String?`, `droppedOrphanCount: Int`.
  - إرجاع `Result.retry()` من `SyncWorker` إذا فشل Pull بخطأ مؤقت (`408`/`429`/`5xx`/شبكة).
  - عرض فشل Pull في `SyncCenterViewModel.errorMessage` (وليس `statusMessage`).
- **`R5` — حماية `lastServerPullAtEpochMs` + جدول `pending_server_records` (`D2` — ترحيل Room `v5 → v6`):**
  - **القاعدة الذهبية:** لا يُقدَّم `lastServerPullAtEpochMs` إلا بعد أن يُثبَّت كل سجل في الاستجابة محلياً داخل `withTransaction` (إما بـ `upsert` في جدوله أو بالعزل في `pending_server_records`).
  - **مخطط `pending_server_records` المقترح `[Proposed implementation]`:**
    | العمود | النوع / القيد | الغرض |
    | --- | --- | --- |
    | `record_id` | `TEXT PRIMARY KEY` | معرّف داخلي أو مفتاح مركّب فريد |
    | `entity_type` | `TEXT NOT NULL` | `DIAGNOSIS` / `EXPERT_REVIEW` / `REVIEW_REQUEST` |
    | `entity_id` | `TEXT NOT NULL` | معرّف السجل الأصلي على الخادم *(UNIQUE مع `entity_type` لمنع التكرار عند إعادة الجلب)* |
    | `farm_id` | `TEXT NOT NULL` | لربط/فحص توفر المزرعة |
    | `visit_id` | `TEXT NOT NULL` | لربط/فحص توفر الزيارة |
    | `raw_json` | `TEXT NOT NULL` | الحمولة الأصلية كما وصلت دون فقد أي حقل |
    | `missing_parent_ids` | `TEXT NOT NULL` | قائمة المعرفات المفقودة (`farmId` و/أو `visitId`) |
    | `server_updated_at` | `INTEGER NOT NULL` | طابع آخر تحديث على الخادم (لتجنب استبدال نسخة أحدث بأقدم!) |
    | `received_at` | `INTEGER NOT NULL` | وقت الاستلام محلياً |
    | `last_attempt_at` | `INTEGER NULL` | آخر محاولة لإعادة الربط |
    | `attempt_count` | `INTEGER NOT NULL DEFAULT 0` | عدد محاولات إعادة الربط |
    | `resolution_status` | `TEXT NOT NULL` | `PENDING_PARENT` / `RESOLVED` / `ORPHAN_PERMANENT` |
    | `last_error` | `TEXT NULL` | سبب تعذر الربط/التحويل |
  - **سياسة الاحتفاظ والحجم والحماية وإعادة المعالجة:**
    - **إعادة المعالجة المؤجلة (`Deferred Resolution`):** في نهاية كل `sync` (وبعد استلام/رفع مزرعة أو زيارة)، تُفحص صفوف `PENDING_PARENT` فقط. عند توفر الأبوين يُنقل السجل بـ `upsertFromServerSync` ثم يُعلَّم `RESOLVED` (أو يُحذف بعد مهلة تدقيق يقرّرها المالك).
    - **منع الدوران اللانهائي:** بعد حد محاولات أو مدة انتظار يقررها المالك `[Requires owner decision]`، يُحوَّل إلى `ORPHAN_PERMANENT` ويُعرض للتدخل اليدوي بدلاً من إعادة الفحص للأبد.
    - **الحد الأقصى للحجم والاحتفاظ:** تحديد سقف لعدد الصفوف أو حجم التخزين (مثلاً سياسة احتفاظ/تنظيف لصفوف `RESOLVED` فقط بعد N يوماً؛ **يُمنع الحذف الصامت** لأي صف `PENDING_PARENT` أو `ORPHAN_PERMANENT` — عند بلوغ السقف يُسجَّل تنبيه واضح للمستخدم/التدقيق).
    - **الحماية والخصوصية:** عدم تضمين أي توكنات أو أسرار داخل `raw_json`؛ إبقاء الجدول داخل قاعدة بيانات التطبيق الخاصة؛ حسم تضمينه في التصدير المحلي (`LocalBackupExporter`) `[Requires owner decision]`.
    - **ملاحظة:** عدم حفظ أي صف عند فشل `upsert` لنسخة أقدم (`server_updated_at < existing.updatedAt`).
- **`R7` — ما يتطلب عقد Backend جديداً (`D3`):**
  - `cursor` مبهم + `limit` + `hasMore` + مفتاح كسر التعادل (`updatedAt`, `entityId`).
  - إقرار المؤشر (`ack`) أو تحديد دلالات `since` بدقة (شاملة `>=` أم حصرية `>`، وساعة الخادم الموحّدة).
  - توثيق ما إذا كان الخادم يعيد السجل `diagnosis`/`review`/`request` فقط للمزارع/الزيارات التي يمتلكها هذا الـ `installationId` أم عبر نطاق مستخدم/فريق.

---

## 6. متطلبات حسم عقد رفع الوسائط قبل تنفيذ `A` (`R8`) `[Requires owner decision / Requires Backend coordination]`

> **موقف محايد صارم:** لا تعتمد هذه الخطة `multipart/form-data` ولا إرسال Metadata عبر `/sync/push` ولا الرفع ذا الخطوتين من تلقاء نفسها. يظل الخيار قراراً مشتركاً مفتوحاً حتى يُوثَّق رسمياً.

### قائمة القرارات الواجب حسمها من مالك المشروع وفريق Backend
1. **بروتوكول الرفع المعتمد:** اختيار واحد من الخيارات الثلاثة المقارَنة في Phase 1.7.2 (`multipart/form-data` / metadata push منفصل + binary upload / two-step `init → upload → confirm`) مع توثيق الـ endpoint الدقيق.
2. **الحقول الوصفية المطلوب وصولها لكل نوع (استناداً إلى الحقول الفعلية في المصدر دون اختراع):**
   - `VisitPhotoSyncPayload`: `photoId`, `farmId`, `visitId`, `slotType`, `fileSizeBytes`, `sha256Checksum`, `capturedAtEpochMs`, `latitude`, `longitude`, `gpsAccuracyMeters`, `notes`, `capturedBy`, `isActive`, `installationId`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
   - `AttachmentSyncPayload`: `attachmentId`, `farmId`, `visitId`, `requestId`, `fileSizeBytes`, `sha256Checksum`, `mimeType`, `notes`, `capturedAtEpochMs`, `capturedBy`, `installationId`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
   - `FollowUpPhotoSyncPayload`: `photoId`, `farmId`, `treatmentId`, `followUpId`, `fileSizeBytes`, `sha256Checksum`, `notes`, `capturedAtEpochMs`, `capturedBy`, `installationId`, `createdAtEpochMs`, `updatedAtEpochMs`, `createdBy`, `updatedBy`.
   - *(حسم أي الحقول إجبارية وأيها اختيارية، وحسم اعتماد `X-Original-SHA256` غير الموثَّق حالياً في `API_CONTRACT.md`.)*
3. **دلالة الملف المضغوط مقابل الأصلي:** هل يتوقع Backend الملف المضغوط (`compressedFilePath`) أم الأصلي (`localFilePath`) أم كليهما؟ وأي بصمة تُتحقَّق (`X-Content-SHA256` مقابل `X-Original-SHA256`)؟
4. **سياسة إعادة الالتقاط والحذف (`isActive = false`):** هل يُرفع ملف الصورة المستبدَلة كأرشيف علمي أم يُلغى رفعه؟ وكيف يتعامل الخادم مع تغيير `isActive` بعد الرفع؟
5. **العقد والاستجابات:**
   - صيغة `remoteFileRef` وهل هو إجباري في `200`/`201`؟
   - سلوك `Idempotency-Key` عند تكرار نفس الطلب أو اختلاف البايتات مع نفس المفتاح.
   - رمز HTTP عند فشل تطابق `SHA-256` (وهل يعيد العميل المحاولة أم يعزل كفشل دائم؟).
   - الحدود القصوى لحجم الملف وأنواع `MIME` المسموحة (خصوصاً للمرفقات غير الصور إن وُجدت).
   - آلية معالجة الفشل الجزئي إذا اختير خيار من خطوتين (metadata بلا ملف أو ملف بلا metadata).
   - رؤوس المصادقة المطلوبة (مرتبطة بقرار `R6`).
   - صيغة أخطاء التحقق (`message`, `errorCode`, `fieldErrors`) و`Retry-After`.
6. **ترتيب الاعتماديات على الخادم:** هل يرفض Backend رفع صورة قبل وصول كيانها الأب (`VISIT` / `FARM` / `TREATMENT_FOLLOWUP` / `REVIEW_REQUEST`)؟ وما رمز HTTP في هذه الحالة (هل `422`/`404` أم `409` أم مؤقت)؟

---

## 7. استراتيجية الاختبار والبناء (`Test & Build Strategy`)

> **إقرار صريح:** لم يُشغَّل أي اختبار أو بناء في هذه المرحلة التوثيقية. كما لا يتوفر حالياً في مساحة العمل JDK 17 ولا Gradle 8.9 ولا `gradlew` ولا Android SDK 35 ولا مخططات Room `1.json`–`5.json` ولا Git/GitHub.

### التبعيات الحالية مقابل الناقصة `[Verified from source: android/app/build.gradle.kts:89-99, libs.versions.toml]`
- **موجودة في Gradle:** `junit:4.13.2`, `kotlinx-coroutines-test:1.9.0`, `androidx.room:room-testing:2.6.1`, `androidx.test.ext:junit:1.2.1`, `espresso-core:3.6.1`, `ui-test-junit4`.
- **غير مضافة بعد (مطلوبة لاحقاً عند التنفيذ بموافقة):**
  - `com.squareup.okhttp3:mockwebserver` لاختبارات `HttpSyncApiClient`.
  - `androidx.work:work-testing` لاختبارات `SyncWorker`.
  - `org.robolectric:robolectric` *(خيار لتشغيل اختبارات Room/DAO على JVM في CI دون محاكي، أو تشغيلها كـ `androidTest` على محاكي/جهاز)*.

### مصفوفة الاختبارات المطلوبة لكل نوع

| فئة الاختبار | المراحل المغطاة | السيناريوهات الأساسية المطلوبة | متطلب التشغيل / العائق الحالي |
| --- | --- | --- | --- |
| **1. اختبارات Unit (JVM نقية)** | `R1`, `R2`, `R3`, `R4`, `R6` | `SyncPolicy` (`shouldAutoRetry`, `classifyHttpStatus`, `Retry-After` parsing delta-seconds/HTTP-date/clamping, `computeNextRetryDelayMillis`)، `VisitRules.canDeleteLocalPhoto`، تحديث `SyncPolicyTest.kt:58-59` بعد قرار `R6` فقط. | JDK 17 + Gradle wrapper (`gradlew`/`gradle-wrapper.jar`) |
| **2. اختبارات DAO وRoom** | `R1`, `R2`, `R4`, `R5` | اختبار **`60 FAILED + 5 PENDING_UPLOAD`**؛ `observePermanentlyFailedCount`؛ `F1` (`visitId` غير موجود، تابع لمزرعة أخرى، `null`، مطابق)؛ تحديثات الأعمدة الضيقة للوسائط الثلاثة؛ `Claim` و`Conditional Commit`؛ جدول `pending_server_records` (`UNIQUE(entity_type, entity_id)`). | `androidTest` أو Robolectric + JDK/SDK |
| **3. اختبارات Migration (`v5 → v6`)** | `R5` (`F2`, `E2`, `D2`) | `MigrationTestHelper` من `v5` إلى `v6` مع التحقق من بقاء البيانات والفهارس و`FOREIGN KEY(visit_id)` و`next_retry_at` و`pending_server_records`؛ اختبار حالة وجود يتيم في `affected_areas` قبل الترحيل؛ اختبار استمرارية سلسلة `1→2→3→4→5→6`. | **محجوبة** حتى استعادة `android/app/schemas/1.json..5.json` + SDK |
| **4. اختبارات `MockWebServer`** | `R3`, `R4`, `R6`, `R7`, `R8` | `200`/`201` مع/بلا `remoteRef`؛ `409` → `CONFLICT`؛ `401` مقابل `403`؛ `400`/`404`/`422` لا يُعاد؛ `429`/`503` مع `Retry-After`؛ JSON معطوب/فارغ؛ فشل Pull الجزئي/الكامل؛ التحقق من رؤوس `Idempotency-Key` و`X-Content-SHA256` و`X-Original-SHA256` وعقد `R8` المعتمد. | إضافة `mockwebserver` إلى Gradle + JDK/Gradle |
| **5. اختبارات `WorkManager`** | `R1`, `R3`, `R4` | `SyncWorker` يرجع `Result.success()` عند عدم الضبط وعند `PermanentError` وحده، ويرجع `Result.retry()` عند `RetryableError` أو فشل Pull مؤقت؛ التحقق من `ExistingWorkPolicy.KEEP` وعدم تعارض `SyncScheduler` مع `Mutex`. | إضافة `work-testing` + محاكي/Robolectric |
| **6. اختبارات انقطاع الشبكة وإعادة التشغيل** | `R4`, `R5` | انقطاع الشبكة أثناء البث بعد وصول البايتات وقبل استلام `200 OK` (نفس `Idempotency-Key`)؛ محاكاة `process death` بترك صفوف `UPLOADING` قديمة ثم استردادها عبر `Stale UPLOADING Recovery`؛ انتقال Offline → Online؛ تغيير ساعة الجهاز للخلف (اختبار سلوك حافة). | اختبارات مستودع بمحقنة ساعة (`clock: () -> Long`) + محاكي/جهاز فعلي |
| **7. اختبارات عدم فقد البيانات (`Zero Data Loss`)** | `R1`, `R4`, `R5`, `R8` | عدم حذف الملف الأصلي/المضغوط عند رفض `deleteLocalPhotoBeforeUpload()`؛ عدم مسح `remote_file_ref`؛ بقاء الصفوف الـ `60` الفاشلة نهائياً؛ بقاء سجلات `pending_server_records` وعدم تقديم `lastServerPullAtEpochMs` قبل الحفظ؛ اكتمال التصدير المحلي (`LocalBackupExporter`) بعد التعديلات. | تشغيل مجمع على JVM + جهاز فعلي للتحقق من نظام الملفات |

### تسلسل بوابات التحقق عند التنفيذ المستقبلي (بعد فكّ العوائق)
1. `./gradlew :app:testDebugUnitTest`
2. `./gradlew :app:compileDebugKotlin :app:compileReleaseKotlin`
3. `./gradlew :app:lintDebug` *(مقارنة بالخط المرجعي المسجّل في تقارير CI السابقة دون إضافة أخطاء جديدة)*
4. `./gradlew :app:connectedDebugAndroidTest` *(لاختبارات `MigrationTestHelper` و`WorkManager` و`Room` على محاكي/جهاز)*
5. إعادة توليد/أرشفة `android/app/schemas/*.json` ضمن التحكم بالإصدارات (`Git`) عند إعادة ربط المستودع.
