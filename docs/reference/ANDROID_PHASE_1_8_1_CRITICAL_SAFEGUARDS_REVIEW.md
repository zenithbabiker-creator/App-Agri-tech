# Android Phase 1.8.1 — Critical Implementation Safeguards Review

- **المسار:** `docs/reference/ANDROID_PHASE_1_8_1_CRITICAL_SAFEGUARDS_REVIEW.md`
- **النطاق:** مشروع أندرويد المندوب الزراعي فقط (`SYSTEM A` — `android/`, `sd.potato.ews.fieldapp`, `versionName = "0.6.0-phase6"`, Room `v5`).
- **الوضع:** `READ-ONLY SOURCE AUDIT + DOCUMENTATION ONLY` — لم يُعدَّل أي ملف Kotlin أو Room أو Gradle أو Manifest أو `API_CONTRACT.md` أو Backend أو Dashboard أو تقارير Phase 1.7.x / 1.8 السابقة.
- **تصنيف العبارات الإلزامي:**
  - **`[Verified Fact]`** — مُثبَت مباشرة من قراءة المصدر الفعلي مع المسار وأرقام الأسطر.
  - **`[Engineering Assessment]`** — تحليل هندسي ومخاطر مبنية على الحقائق المثبتة.
  - **`[Owner Decision Required]`** — قرار معلَّق يتطلب موافقة مالك المشروع.
  - **`[External Dependency]`** — يعتمد على عقد/قرار مستقبلي من Backend أو توفر بيئة بناء/اختبار.

> **تنبيه معماري حاسم:** لا تبدأ هذه الوثيقة ولا تجيز **R5** (`Room v5 → v6` / `pending_server_records`) أو **R6** (`Auth / 401 / 403`) أو **R7** (`Cursor / Pagination`) أو **R8** (`Media Upload Contract`). كل تبعية تشير إليها هذه المراحل تُبقَى `BLOCKED` أو `DEFERRED`.

---

## 1. معالجة الملاحظات الأربع السابقة من مراجعة Phase 1.8

| # | الملاحظة الحرجة | نتيجة الفحص المصدري المباشر | أثرها على الجاهزية |
| --- | --- | --- | --- |
| **1** | هل يملك **R4** حماية فعالة من `stale worker` عبر `Claim Ownership` و`Conditional Commit` و`Atomic Claim`؟ | **لا (`FAIL` في المصدر الحالي).** لا يوجد أي `claim_token` أو `claim_generation` أو `version` أو `lease` أو `Mutex` أو `Stale Recovery`، ولا تحديث لجدول الوسائط إلى `UPLOADING` عند الحجز، ولا شروط ملكية في `UPDATE` عند النجاح/الفشل. | **R4 = `BLOCKED`** *(كما تبيّن أن إضافة عمود ملكية دائم في Room تتطلب تغيير مخطط قاعدة البيانات `v5 → v6` — تبعية مباشرة لـ R5 أو قرار مخطط مستقل)*. |
| **2** | هل توجد مسارات أخرى (غير زر "إعادة المحاولة" فقط) تعيد تفعيل `FAILED` الدائم أو تعيد جدولته؟ | **نعم (`FAIL` في المصدر الحالي).** جُمعت **5 مسارات** (تفاصيلها في §3)، أبرزها `resetAllFailedForRetry()`، `resetItemForManualRetry()` دون تحذير لـ `FAILED` الدائم، وإعادة الجدولة التلقائية المزدوجة في `SyncWorker.kt:42` و`SyncCenterViewModel.kt:110-112`. | يعالج توثيقياً في معايير قبول **R1** و**R3** (محلية بالكامل دون ترحيل Room). |
| **3** | هل جميع مسارات حذف الصور وإعادة التقاطها آمنة على الملف الأصلي والمضغوط و`remoteFileRef`؟ | **لا (`FAIL` في `deleteLocalPhotoBeforeUpload()` و`RETAKE_PHOTO`).** رُصدت كل مواضع `.delete(` و`deleteFileSafely` في كامل المشروع (تفاصيلها في §4): الحذف المؤقت في `CameraXCaptureDialog` و`clearTempPreviewCache()` آمنان، **لكن `deleteLocalPhotoBeforeUpload()` يقرأ ويفحص خارج المعاملة ويكتب `target.copy(...)` ولا يلغي `sync_queue` ويحذف الملفين الفيزيائيين بعد المعاملة دون شرط `rowsAffected == 1`**. | **R4 = `BLOCKED`** + قرار `OD-01`/`OD-02` للصور المستبدَلة. |
| **4** | هل معايير قبول `R1`–`R4` دقيقة وقابلة للاختبار ومفصولة عن `R5`–`R8`؟ | **اكتملت في وثيقة مستقلة:** `docs/reference/ANDROID_PHASE_1_8_1_ACCEPTANCE_CRITERIA.md` مع تصنيف صريح `FAIL` / `NOT VERIFIED` / `BLOCKED` وعدم استخدام `PASS` لمجرد صحة التصميم النظري. | جاهزة لتوجيه التنفيذ والاختبار عند توفر JDK/Gradle/SDK. |

---

## 2. المراجعة الأولى: `R4` — دورة حياة الوسائط (`Claim → Network I/O → Conditional Commit`)

### 2.1 `Atomic Claim` (الوسائط الثلاثة: `VISIT_PHOTO`, `ATTACHMENT`, `FOLLOWUP_PHOTO`)

#### **`[Verified Fact]`**
- **الحجز الحالي (`OfflineFirstSyncRepository.kt:175-182`):**
  ```kotlin
  val now = System.currentTimeMillis()
  syncQueueDao.updateQueueItemStatus(
      queueId = item.queueId,
      status = SyncStatus.UPLOADING,
      retryCount = item.retryCount,
      lastError = null,
      updatedAt = now
  )
  ```
  1. يقع **خارج** `database.withTransaction`.
  2. يحدّث **`sync_queue` وحده** ولا يحدّث `visit_photos` أو `attachments` أو `followup_photos` إلى `UPLOADING`.
  3. الدالة `updateQueueItemStatus()` (`AuditAndSyncDao.kt:87-103`) نوع إرجاعها **`Unit`** (لا يُفحَص `rowsAffected`) وشرطها الوحيد `WHERE queue_id = :queueId`.
  4. **لا يتحقق** قبل الحجز من `is_active = 1` (في `visit_photos`)، ولا من خلو `remote_file_ref`، ولا من كون `upload_status` يسمح بالحجز.
- **استعلامات القراءة المستخدمة داخل `processQueueItem()` (`OfflineFirstSyncRepository.kt:364-412`):**
  - `VisitDao.getPhotoByIdOnce(photoId)` (`VisitDao.kt:123-124`): `SELECT * FROM visit_photos WHERE photo_id = :photoId LIMIT 1` — **لا يشترط `is_active = 1`**.
  - `AttachmentDao.getAttachmentByIdOnce(attachmentId)` (`ReviewDao.kt:90-91`): `SELECT * FROM attachments WHERE attachment_id = :attachmentId LIMIT 1` (لا يوجد عمود `is_active` في `AttachmentEntity` — `ReviewEntities.kt:267-325`).
  - `FollowUpPhotoDao.getPhotoByIdOnce(photoId)` (`TreatmentDao.kt:85-86`): `SELECT * FROM followup_photos WHERE photo_id = :photoId LIMIT 1` (لا يوجد عمود `is_active` في `FollowUpPhotoEntity` — `TreatmentEntities.kt:236-291`).

#### **`[Engineering Assessment]`**
- **فجوة حرجة:** لأن جدول الوسائط لا يُقفل بحالة `UPLOADING` داخل نفس المعاملة مع `sync_queue`، يظل `VisitRules.canDeleteLocalPhoto()` (`VisitModels.kt:129-133`) يرى `PENDING_UPLOAD` طوال زمن طلب الشبكة (`readTimeout = 60_000 ms` في `SyncApiClient.kt:212`).
- **متطلبات `Atomic Claim` المستهدفة (دون تنفيذ):**
  - داخل `database.withTransaction` واحدة قصيرة **قبل** أي اتصال شبكي:
    1. تحديث `sync_queue` شرطياً وإرجاع `Int` (`rowsAffected`) مع فحص الحالة والحد الأقصى للمحاولات وملكية الحجز الجديدة (`claim_token` / `claim_generation`).
    2. تحديث سجل الوسائط المقابل (`visit_photos` / `attachments` / `followup_photos`) شرطياً وإرجاع `Int` (`rowsAffected`):
       - `remote_file_ref IS NULL OR remote_file_ref = ''`
       - `upload_status IN ('PENDING_UPLOAD', 'FAILED')`
       - ولـ `visit_photos` فقط: `is_active = 1` *(ما لم يصدر قرار مالك معتمد يجيز رفع الصور غير النشطة المؤرشفة)*.
    3. **إذا كان `queueRows != 1` أو `mediaRows != 1`:** التراجع الكامل عن المعاملة (`throw` أو `return` بعد إلغاء التعديل عبر استثناء داخل `withTransaction` أو التحقق من `mediaRows` **قبل** تثبيت `queue` بحيث لا يبقى أحد السجلين `UPLOADING` والآخر غير محجوز!).

---

### 2.2 `Claim Ownership / Generation` (حماية الملكية ضد العامل القديم)

#### **`[Verified Fact]`**
- فحص نصي شامل (`grep`) للكلمات `claim|generation|token|lease|owner|version` داخل `data/sync/` و`SyncQueueEntity.kt` و`AuditAndSyncDao.kt` أعاد **صفر نتائج (0 matches)**.
- أعمدة `SyncQueueEntity` الحالية (`SyncQueueEntity.kt:17-48`): `queue_id`, `entity_type`, `entity_id`, `operation`, `payload_json`, `sync_status`, `retry_count`, `last_error`, `created_at`, `updated_at` فقط.
- أعمدة `VisitPhotoEntity` (`VisitEntities.kt:189-256`) و`AttachmentEntity` (`ReviewEntities.kt:267-325`) و`FollowUpPhotoEntity` (`TreatmentEntities.kt:236-291`) **لا تضم** أي عمود `claim_token` أو `claim_generation` أو `claimed_at`.

#### **`[Engineering Assessment]`**
- **فجوة حرجة تمنع منح R4 موافقة تنفيذية (`BLOCKED`):**
  - مجرد الاعتماد على `WHERE sync_status = 'UPLOADING'` **غير كافٍ**؛ لأنه لو توقف عامل `W1` أثناء الشبكة، ثم استعادت آلية `Stale Recovery` الصف إلى `PENDING_UPLOAD` وحجزه عامل `W2` فأصبح الصف **`UPLOADING` مجدداً**، فإن استجابة `W1` المتأخرة ستطابق شرط `sync_status = 'UPLOADING'` وتكتب فوق نتيجة `W2`!
- **التصميم المطلوب توثيقياً لآلية الملكية (مقارنة `claim_token` + `claim_generation`):**
  - **كيف تُنشأ الملكية؟** عند كل `Claim` جديد ناجح، يُولَّد `claim_token` فريد (UUID) **و/أو** يُزاد `claim_generation = COALESCE(claim_generation, 0) + 1`.
  - **كيف تُخزَّن؟** عمودان دائمان في `sync_queue` (مثلاً `claim_token TEXT NULL`, `claim_generation INTEGER NOT NULL DEFAULT 0`, `claimed_at INTEGER NULL`) — وتُنسَخ/تُربَط الملكية بسجل الوسائط (أو يُشترط تحديث `sync_queue` و`media` معاً في نفس المعاملة مع مطابقة `claim_token` أو `claim_generation` على **الجدولين**).
  - **كيف تُتحقق عند النجاح والفشل؟** يحتفظ العامل في الذاكرة المحلية بالقيمة `(myToken, myGeneration)` التي حصل عليها من `Claim`، ويمررها حرفياً في شرط `WHERE` لكل من تحديث `sync_queue` وتحديث جدول الوسائط داخل نفس معاملة `Commit`.
  - **كيف تُبطل عند الاسترداد (`Stale Recovery`)؟** تُنفِّذ الاستعادة `SET sync_status = 'PENDING_UPLOAD', claim_token = NULL, claim_generation = claim_generation + 1, claimed_at = NULL WHERE sync_status = 'UPLOADING' AND claimed_at < :cutoff` (وكذلك على جدول الوسائط) — أي استجابة عائدة من العامل القديم تحمل `(oldToken, oldGen)` ستحصل على **`rowsAffected == 0`** وتُرفض بصمت آمن مع تسجيل `STALE_CLAIM_REJECTED` في `audit_log`!
- **`[External Dependency / Schema Impact]`:** تخزين `claim_token` / `claim_generation` في Room **يتطلب ترحيل مخطط قاعدة البيانات (`v5 → v6`)** — وهو ما يصطدم حالياً بحجب `R5` وغياب مخططات `android/app/schemas/1.json..5.json`. لا يجوز القول إن `R4` مكتمل الحماية "بدون ترحيل Room" كما ورد بتفاؤل زائد في خطة Phase 1.8 السابقة.

---

### 2.3 `Conditional Success Commit`

#### **`[Verified Fact]`**
- **`OfflineFirstSyncRepository.kt:189-204`:**
  - يحدّث `sync_queue` بـ `updateQueueItemStatus(queueId, UPLOADED, item.retryCount, null, finished)` (`WHERE queue_id = :queueId` فقط، بلا `rowsAffected`).
- **`OfflineFirstSyncRepository.kt:478-522` (`updateLinkedEntitySyncStatus`):**
  - `VISIT_PHOTO` (`:479-488`): يقرأ `visitPhotoDao.getPhotoByIdOnce(entityId)` ثم يكتب **كامل الكيان** عبر `visitPhotoDao.updatePhoto(photo.copy(uploadStatus = UPLOADED, remoteFileRef = remoteRef ?: photo.remoteFileRef, updatedAt = now))`.
  - `ATTACHMENT` (`:494-503`): يكتب كامل الكيان عبر `attachmentDao.updateAttachment(attachment.copy(...))`.
  - `FOLLOWUP_PHOTO` (`:509-518`): يكتب كامل الكيان عبر `followUpPhotoDao.updatePhoto(photo.copy(...))`.
  - *(ملاحظة جانبية خارج الوسائط: `REVIEW_REQUEST_RESPONSE` بالسطور `:524-534` يستخدم أيضاً `request.copy(...)` بدلاً من تحديث أعمدة ضيق.)*
- **عيب إضافي في `remoteRef ?: photo.remoteFileRef`:** إذا أعاد الخادم نصاً فارغاً `""` (وليس `null`)، فإن `remoteRef ?: photo.remoteFileRef` يكتب `""` فوق مرجع صالح موجود سابقاً!

#### **`[Engineering Assessment]`**
- شروط `UPDATE` المطلوبة توثيقياً عند النجاح (لا يُكتفى بـ `WHERE id = :id` ولا `COALESCE` ولا مجرد `UPLOADING`):
  1. على `sync_queue`:
     ```sql
     WHERE queue_id = :queueId
       AND sync_status = 'UPLOADING'
       AND claim_token = :myToken
       AND claim_generation = :myGeneration
     ```
     → التحقق أن `queueRows == 1` **قبل** التزام تحديث جدول الوسائط؛ إن كان `0` يُتراجع عن المعاملة ولا يُعدَّل أي سجل!
  2. على جدول الوسائط (تحديث أعمدة ضيقة فقط — **لا يلمس `is_active` ولا `notes` ولا `local_file_path` ولا `sha256_checksum`**):
     ```sql
     SET upload_status = 'UPLOADED',
         remote_file_ref = COALESCE(NULLIF(:remoteRef, ''), remote_file_ref),
         claim_token = NULL,
         updated_at = :now
     WHERE <pk> = :id
       AND upload_status = 'UPLOADING'
       AND claim_token = :myToken
       AND claim_generation = :myGeneration
       AND (remote_file_ref IS NULL OR remote_file_ref = '')
     ```
     *(وإذا كان `remote_file_ref` قد ثُبّت مسبقاً بعملية أحدث، يُرفض الكتابة فوقه.)*

---

### 2.4 `Conditional Failure Commit`

#### **`[Verified Fact]`**
- **`OfflineFirstSyncRepository.kt:206-280`:**
  - في حالات `Conflict` (`:206-240`) و`RetryableError` (`:241-260`) و`PermanentError` (`:261-280`):
    - يحدّث `sync_queue` عبر `updateQueueItemStatus` (`WHERE queue_id = :queueId` فقط، بلا `rowsAffected` وبلا شرط `sync_status = 'UPLOADING'` أو ملكية Claim).
    - يستدعي `updateLinkedEntitySyncStatus(..., newStatus, remoteRef = null, now)`:
      - `visitPhotoDao.updateUploadStatus(entityId, newStatus, now)` (`VisitDao.kt:132-133`): **`WHERE photo_id = :photoId` فقط!**
      - `attachmentDao.updateUploadStatus(entityId, newStatus, now)` (`ReviewDao.kt:99-100`): **`WHERE attachment_id = :attachmentId` فقط!**
      - `followUpPhotoDao.updateUploadStatus(entityId, newStatus, now)` (`TreatmentDao.kt:94-95`): **`WHERE photo_id = :photoId` فقط!**

#### **`[Engineering Assessment]`**
- **المصدر الحالي لا يحقق أياً من شروط الفشل الآمن.** يمكن لعامل قديم فشل متأخراً أن:
  1. يعيد سجل وسائط حالته `UPLOADED` إلى `FAILED`!
  2. يكتب `retry_count` فوق حالة أحدث أو يغيّر `sync_status` لعنصر `UPLOADED` أو `CONFLICT` أو ملغى!
- **شروط `UPDATE` الآمن المطلوبة عند الفشل:**
  1. `sync_queue`: `WHERE queue_id = :queueId AND sync_status = 'UPLOADING' AND claim_token = :myToken AND claim_generation = :myGeneration` (مع فحص `rowsAffected == 1`).
  2. جدول الوسائط: `WHERE <pk> = :id AND upload_status = 'UPLOADING' AND claim_token = :myToken AND claim_generation = :myGeneration AND (remote_file_ref IS NULL OR remote_file_ref = '')` — لا يمس `remote_file_ref` مطلقاً ولا يرجع `UPLOADED` إلى `FAILED`!

---

### 2.5 `Stale UPLOADING Recovery`

#### **`[Verified Fact]`**
- لا توجد **أي** دالة لاسترداد الصفوف العالقة في `UPLOADING` داخل `OfflineFirstSyncRepository.kt` أو `SyncWorker.kt` أو `FieldAppApplication.kt` أو `AuditAndSyncDao.kt`.

#### **`[Engineering Assessment]`**
- **لماذا `updated_at + timeout` وحده غير كافٍ؟**
  1. إذا غيّر المستخدم ساعة الجهاز أو تعلّق خيط I/O لفترة تتجاوز المهلة ثم عاد باستجابة، فإن إعادة الصف إلى `PENDING_UPLOAD` دون **إبطال `claim_token` وزيادة `claim_generation`** لا تمنع العامل القديم من اعتماد استجابته المتأخرة.
  2. قد يكون السجل قد قُبِل فعلياً على الخادم قبل انقطاع الاتصال أو مقتل العملية مباشرةً (`accept on server → network drop before 200 OK`).
- **دور `Idempotency-Key` (`[External Dependency]`):**
  - يُرسل التطبيق حالياً `Idempotency-Key: <queueId>` (`SyncApiClient.kt:155, 216`).
  - نظرياً، عند استعادة السجل بنفس `queue_id` وإعادة رفعه، يمنع `Idempotency-Key` تكرار الملف على الخادم **فقط إذا** اعتمد Backend العقد والتزم به — لكن **لا نفترض حالياً أن عقد Backend قد حُسم أو اعتُمد** (`R8` محجوب).
  - المهلة الزمنية للاسترداد يجب أن تتجاوز أطول `readTimeout` (`60_000 ms`) بهامش أمان واضح (مثلاً عند بدء دورة جديدة داخل `Mutex` بعد التحقق من عدم وجود مهمة `WorkManager` نشطة)، ولا تغني إطلاقاً عن `claim_token` / `claim_generation`.

---

### 2.6 `Mutex` وحدود ضمانه

#### **`[Verified Fact]`**
- **لا يوجد أي `Mutex`** في `OfflineFirstSyncRepository.kt` أو أي ملف داخل `data/sync/` (نتيجة grep صفر).
- `SyncScheduler` (`SyncWorker.kt:59-88`) يستخدم `ExistingPeriodicWorkPolicy.KEEP` و`ExistingWorkPolicy.KEEP` على اسمَين منفصلَين (`sudan_potato_periodic_sync` و`sudan_potato_immediate_sync`).
- **فجوة إضافية في `SyncScheduler`:** لأنهما **اسمان مختلفان (`UniqueWork` منفصل)**، يمكن تشغيل **`SyncWorker` الدوري** و**`SyncWorker` الفوري** **في نفس الوقت فعلياً داخل `WorkManager`!** إضافةً إلى إمكانية تشغيل **`SyncCenterViewModel.runSyncNow()`** (`SyncCenterViewModel.kt:107`) بالتوازي معهما.

#### **`[Engineering Assessment]`**
- **`Mutex` ضروري لكنه غير كافٍ وحده:**
  - **ما يمنعه:** التداخل المتوازي داخل **العملية الواحدة (Single OS Process)** بين `periodic SyncWorker` و`immediate SyncWorker` و`runSyncNow()` اليدوي.
  - **ما لا يمنعه:** (1) تعدد العمليات (`multi-process`)، (2) وفاة العملية وإعادة التشغيل (`process death` يمحو القفل في الذاكرة ويترك `UPLOADING` على القرص)، (3) تعدد الأجهزة التي تحمل نفس السجل/البيانات، (4) سباق `deleteLocalPhotoBeforeUpload()` / `RETAKE_PHOTO` الذي يحدث في `OfflineFirstVisitRepository` (مستودع مختلف!).
  - **الخلاصة:** `Mutex` لا يغني إطلاقاً عن `Atomic Claim` و`Claim Ownership` و`Conditional Commit`.

---

## 3. المراجعة الثانية: `R1` — سلامة الطابور وجميع مسارات إعادة تفعيل `FAILED` الدائم

### 3.1 حصر جميع المسارات التي تعيد ضبط `retry_count` أو تغيّر `FAILED` / `sync_status` **`[Verified Fact]`**

| # | المسار (الملف والأسطر) | السلوك المرصود فعلياً | هل يحترم `MAX_AUTO_RETRIES = 5`؟ | مستوى الخطر |
| --- | --- | --- | --- | --- |
| **1** | `AuditAndSyncDao.kt:74-82` (`getActionableItemsOnce`) ← `OfflineFirstSyncRepository.kt:168-173` | `WHERE sync_status IN ('PENDING_UPLOAD', 'FAILED') ORDER BY created_at ASC LIMIT :limit` (الافتراضي `50`) — **بدون شرط `retry_count < 5` في SQL**. التخطي يحدث في حلقة Kotlin فقط. | **لا (في SQL)** — يطبّق بعد `LIMIT 50` | **حرج (Queue Starvation)** |
| **2** | `AuditAndSyncDao.kt:117-127` (`resetAllFailedForRetry`) ← `OfflineFirstSyncRepository.kt:126-141` ← `SyncCenterViewModel.kt:160-170` ← `AppNavigation.kt:489` ← `SyncCenterScreen.kt:363-382` | `UPDATE sync_queue SET sync_status = 'PENDING_UPLOAD', retry_count = 0, last_error = NULL WHERE sync_status = 'FAILED'`. يعيد تفعيل **كل** صفوف `FAILED` بما فيها الفشل الدائم (`400`/`401`/`403`/`404`/`422`/ملف مفقود) **دون أي نافذة تأكيد أو تمييز**. | **لا** | **حرج (عصف بالخادم وإخفاء `last_error`)** |
| **3** | `AuditAndSyncDao.kt:105-115` (`resetItemForManualRetry`) ← `OfflineFirstSyncRepository.kt:111-124` ← `SyncCenterViewModel.kt:148-158` ← `SyncCenterScreen.kt:455-461, 666-680` | يعيد تفعيل أي صف `FAILED` أو `CONFLICT` إلى `PENDING_UPLOAD` و`retry_count = 0` و`last_error = NULL`. **بينما يعرض `SyncCenterScreen.kt:456-457, 540-573` نافذة تحذير لـ `CONFLICT` فقط، فإنه لا يعرض أي تحذير لـ `FAILED` الدائم!** | **لا** | **متوسط–عالٍ** |
| **4** | `OfflineFirstSyncRepository.kt:261-280` → `SyncWorker.kt:42` و`SyncCenterViewModel.kt:110-112` | `PermanentError` يزيد **`failed++`** (`:262`). عند انتهاء الدورة، يعيد `SyncWorker.kt:42` القيمة **`Result.retry()`** (حتى `runAttemptCount < 3`)، **ويستدعي `SyncCenterViewModel.kt:111` `SyncScheduler.enqueueImmediateSync()`** لتشغيل جولة `WorkManager` إضافية كاملة حتى لو كانت كل الأخطاء دائمة! | **لا** (إعادة جدولة بلا فائدة) | **عالٍ (استنزاف بطارية وشبكة وجدولة متكررة)** |
| **5** | `OfflineFirstSyncRepository.kt:116-122, 132-138` → `updateLinkedEntitySyncStatus(..., PENDING_UPLOAD, remoteRef = null)` | يعيد `upload_status` في جداول الوسائط (`visit_photos`/`attachments`/`followup_photos`) إلى `PENDING_UPLOAD` **دون شرط `remote_file_ref IS NULL`** — إذا كان المرجع البعيد موجوداً بالفعل ستتراجع حالته من `UPLOADED` إلى `PENDING_UPLOAD`! | غير منطبق — خطر سلامة مرجع | **عالٍ** |
| **6** | `AuditAndSyncDao.kt:45-46` (`upsertQueueItem`) | يستخدم `@Insert(onConflict = OnConflictStrategy.REPLACE)`. حالياً تولّد كل المستودعات `queueId = UuidGenerator.generateUuidV7(now)` جديداً لكل عملية حفظ (`OfflineFirstFarmRepository.kt:220`, `OfflineFirstSpatialRepository.kt:168,256`, `OfflineFirstVisitRepository.kt:187,258,367`, `OfflineFirstReviewRepository.kt:155,252`, `OfflineFirstTreatmentRepository.kt:180,262,348`)؛ فلا يحدث استبدال مباشر حالياً، لكن لو أُعيد تمرير `queueId` قائم فسيُمسح `retry_count` بصمت. | ملاحظة وقائية | منخفض حالياً |

### 3.2 التحقق من واجهة المستخدم **`[Verified Fact]`**
- `SyncCenterScreen.kt:286-292`: بطاقة الإحصاء **"فشلت"** تدمج الفشل المؤقت والفشل الدائم في رقم واحد.
- `SyncCenterScreen.kt:363-382`: زر **"إعادة محاولة الفاشلة (`${uiState.summary.failedCount}`)"** يشير ضمناً إلى أن كل `FAILED` قابل لإعادة المحاولة بنقرة واحدة، دون ذكر عدد العناصر المستنفدة/الدائمة.
- `SyncCenterScreen.kt:646, 666-680`: بطاقة العنصر تعرض `المحاولات: ${item.retryCount}` فقط، ولا تميّز بصرياً بين `FAILED` القابل للإعادة تلقائياً وبين المتوقف نهائياً عند `5`.

### 3.3 التحقق النظري لحالة القبول (`60 FAILED مستنفدة + 5 PENDING_UPLOAD`)
- **السلوك الحالي (`[Verified Fact]` / `FAIL`):**
  - لأن `ORDER BY created_at ASC LIMIT 50` لا يحتوي شرط `retry_count < 5`، تُملأ النافذة بأول **`50`** صفاً من الـ `60` **`FAILED`** (الأقدم)، ثم تتخطاها حلقة Kotlin (`skipped = 50`).
  - النتيجة: **`0`** من الـ **`5 PENDING_UPLOAD`** الجديدة تُعالَج → **تجويع كامل (100% Starvation)** في كل دورة مزامنة لاحقة!
- **ملاحظة:** *هذا تحليل منطقي مباشر لـ SQL الحالي؛ لم يُشغَّل اختبار Room تشغيلي لغياب JDK/Android SDK.*

---

## 4. المراجعة الثالثة: جميع مسارات حذف الصور وإعادة التقاطها وتنظيف الكاش

### 4.1 الجرد الكامل لجميع مواضع الحذف الفيزيائي في المشروع **`[Verified Fact]`**

| الموضع | الملف المستهدف | التقييم |
| --- | --- | --- |
| `OfflineFirstVisitRepository.kt:433-434` (`deleteLocalPhotoBeforeUpload`) → `PhotoStorageManager.deleteFileSafely()` (`:225-231`) | الملف الأصلي (`localFilePath`) والملف المضغوط (`compressedFilePath`) داخل `filesDir` | **غير آمن — فجوة حرجة!** |
| `PhotoStorageManager.kt:74, 114, 166` | `tempFile` داخل `cacheDir/camera_previews` بعد `tempFile.copyTo(originalDest, overwrite = false)` | آمن (يُحذف فقط بعد نجاح `copyTo`) |
| `PhotoStorageManager.kt:249-258` (`clearTempPreviewCache` ← `SettingsViewModel.kt:110-113` ← `AppNavigation.kt:510`) | ملفات `cacheDir/camera_previews/` فقط (معاينات مؤقتة غير مؤكدة) | آمن للوسائط الدائمة في `filesDir` |
| `CameraXCaptureDialog.kt:105, 253, 307` | `pendingFile`/`tempFile` المؤقت داخل `cacheDir/camera_previews` | آمن للوسائط الدائمة |
| `attachments` (`OfflineFirstReviewRepository.kt`) | لا توجد دالة حذف أو إعادة التقاط | غير موجود |
| `followup_photos` (`OfflineFirstTreatmentRepository.kt`) | لا توجد دالة حذف أو إعادة التقاط | غير موجود |

### 4.2 فحص `Guarded Deletion` في `deleteLocalPhotoBeforeUpload()` (`OfflineFirstVisitRepository.kt:386-435`) **`[Verified Fact]`**

1. **يقرأ `target` خارج المعاملة (`:394`).**
2. **يفحص `VisitRules.canDeleteLocalPhoto(target.uploadStatus, target.remoteFileRef)` خارج المعاملة (`:398`).**
3. **داخل المعاملة (`:402-430`):** يكتب **`target.copy(isActive = false, ...)`** (نسخة كاملة قديمة!) دون شرط `WHERE` على `is_active` أو `upload_status` أو `remote_file_ref` أو `claim_token`!
4. **لا يفحص `rowsAffected == 1`** (تُرجع `@Update` القيمة `Unit`).
5. **لا يتعامل مع `sync_queue` مطلقاً** (صفر استعلامات على `syncQueueDao` في `:386-435`).
6. **يستدعي `deleteFileSafely()` في `:433-434` بلا شرط** على نتيجة التحديث، و`PhotoStorageManager.deleteFileSafely()` (`:225-231`) يبتلع أي استثناء داخل `runCatching` ويعيد `Unit`.

**الخطر `[Engineering Assessment]`:** عند تزامن الحذف مع بدء أو إتمام رفع الصورة بين `:394` و`:402`، يمكن أن: (أ) يكتب فوق `remote_file_ref` و`upload_status = UPLOADED` بالنسخة القديمة، (ب) **يحذف الملف الأصلي والمضغوط من القرص فعلياً** بينما الخادم أو `SyncWorker` يرفعه أو أتم رفعه للتو، (ج) يترك صف `sync_queue` في حالة `PENDING_UPLOAD`.

### 4.3 فحص سلوك `RETAKE_PHOTO` (`OfflineFirstVisitRepository.kt:327-380`)

| حالة الصورة السابقة عند `RETAKE_PHOTO` | السلوك الحالي **`[Verified Fact]`** | الخطر **`[Engineering Assessment]`** |
| --- | --- | --- |
| `PENDING_UPLOAD` | يضبط `isActive = false` على السابقة بـ `updatePhoto(previousActive.copy(...))` داخل المعاملة؛ يترك صف `sync_queue` كما هو بحالة `PENDING_UPLOAD`. | `VisitDao.getPhotoByIdOnce()` (`:123-124`) لا يفحص `is_active` → **يرفع `SyncWorker` الصورة غير النشطة!** |
| `UPLOADING` | لأن `visit_photos.upload_status` لا يتحول لـ `UPLOADING` حالياً، لا يوجد أي منع أو إشعار! يتم التبديل بصمت. | عند اكتمال الرفع قد يكتب العامل القديم `photo.copy(...)` فوق حقول أحدث (أو لو كان قد قرأ قبل `RETAKE` يعيد `isActive = true`!). |
| `UPLOADED` (لديها `remote_file_ref`) | يضبط `isActive = false` ويحافظ على `remote_file_ref` و`UPLOADED` إن لم يُنافسه عامل قديم. | **سليم نسبياً الآن داخل معاملة واحدة** لكن يحتاج `UPDATE` عمودياً ضيقاً وحماية من العامل القديم (`Claim Ownership`). |

### 4.4 حفظ الأدلة العلمية **`[Owner Decision Required]`**
لا تفترض هذه المراجعة أن الصورة المستبدَلة بـ `RETAKE_PHOTO` يجب إلغاء رفعها دائماً:
- **مسار أ (إلغاء الرفع):** صورة ملتقطة خطأً أو ضبابية قبل الرفع — يُلغى عنصر الطابور مع بقاء السجل/الملف محلياً أو حذفه حسب السياسة.
- **مسار ب (الأرشفة العلمية):** صورة قديمة توثّق مرحلة أو علامة ميدانية مهمة — تبقى `isActive = false` كبديل تاريخي وتُرفع كأرشيف (يتطلب دعم Backend لـ `isActive = false` ضمن **R8**).
- **مسار ج (صورة مرفوعة مسبقاً بـ `remote_file_ref`):** يُمنع حذفها محلياً قبل وجود تحقق سلامة مؤكد للنسخة المركزية؛ تبقى مؤرشفةً بمرجعها البعيد.
- **القرار المعلَّق:** `OD-01` (سياسة `RETAKE_PHOTO`) و`OD-02` (حذف صف `sync_queue` مع `audit_log` مقابل إضافة حالة `CANCELLED` إلى `SyncStatus`).

---

## 5. مراجعة `R2` و`R3` (إضافات التحقق المصدري)

### 5.1 `R2` — التحقق المكاني البرمجي (`F1`) **`[Verified Fact]`**
- `OfflineFirstSpatialRepository.kt:39-43`: لا يوجد `private val visitDao = database.visitDao()`.
- `OfflineFirstSpatialRepository.kt:228-233`: يفحص `farmDao.getFarmByIdOnce(draft.farmId)` فقط ولا يفحص وجود `draft.visitId` ولا تطابق `visit.farmId == draft.farmId`.
- `VisitDao.getVisitByIdOnce(visitId)` موجود بالفعل في `VisitDao.kt:33-34`.
- **الاستنتاج:** `R2` محلي بالكامل، بدون ترحيل Room، بدون أي قرار مالك أو Backend معلق، وجاهز للتنفيذ فور توفر بيئة البناء والاختبار.

### 5.2 `R3` — تقارير السحب وتصنيف الأخطاء غير المصادقوية (`D1` + `E1a`) **`[Verified Fact]`**
- `OfflineFirstSyncRepository.kt:295-323`: يسقط بصمت أي `diagnosis` أو `expertReview` أو `reviewRequest` يغيب له `farmId` أو `visitId` محلياً، ومع ذلك يحدّث `pullTime = response.serverTimeEpochMs` (`:296, 326-329`).
- `OfflineFirstSyncRepository.kt:338-354`: `pullResult.isFailure` لا يضيف أي عداد خطأ إلى `SyncRunReport` → `SyncWorker.kt:42` يعيد `Result.success()` و`SyncCenterViewModel.kt:116-117` يضع الفشل داخل **`statusMessage`** (الأخضر!).
- `SyncApiClient.kt:279-281`: يرمي استثناءً نصياً عاماً عند فشل Pull، بلا فصل بين `401` و`403` و`400/404/422` و`408/429/5xx`.
- `SyncModels.kt:66-82`: يصنّف `401` و`403` كـ `PermanentError` (`SyncPolicyTest.kt:58-59` يثبّت ذلك حالياً)، ولا يقرأ `Retry-After`.
- **الحدود:** يبقى تنفيذ `Auth` و`401`/`403` (`R6`)، و`pending_server_records`/`next_retry_at`/`v5→v6` (`R5`)، و`cursor/pagination` (`R7`) **محجوباً** تماماً خارج نطاق `R3`.

---

## 6. ملخص الحكم النهائي

**الحكم النهائي:** **`READY FOR R1–R3, R4 BLOCKED`**

- **`R1`، `R2`، `R3`:** جاهزة معمارياً وتوثيقياً للتنفيذ المحلي المنفصل *(التحقق التشغيلي والاختبارات مقيَّدان بتوفر JDK 17 وGradle wrapper وAndroid SDK 35 وإضافة تبعيات `mockwebserver`/`work-testing`)*.
- **`R4`:** **`BLOCKED`** — لا تُمنَح موافقة تنفيذية لأن المصدر الحالي يفتقر كلياً إلى `Atomic Claim` ثنائي الجدول و`Claim Ownership` (`claim_token`/`claim_generation`) و`Conditional Success/Failure Commit` و`Stale Recovery` و`Mutex` و`Guarded Deletion`، ولأن ضمان عدم اعتماد نتيجة `stale worker` يتطلب أعمدة ملكية دائمة (قرار/ترحيل مخطط قاعدة البيانات) بالإضافة إلى قراري المالك `OD-01` و`OD-02`.
- **`R5`–`R8`:** تبقى **`BLOCKED` / `DEFERRED`**.
