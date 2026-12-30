# APP-AGRI-TECH — ANDROID PHASE 1.7.2
# خطة الإصلاح المصحَّحة تقنياً (DOCUMENTATION ONLY — NO IMPLEMENTATION)

- **المسار:** `docs/reference/ANDROID_PHASE_1_7_2_REVISED_REMEDIATION_PLAN.md`
- **يحل محل / يصحّح:** `docs/reference/ANDROID_PHASE_1_7_1_REMEDIATION_PLAN.md`
- **الاستناد المصدري:** `docs/reference/ANDROID_PHASE_1_7_1_ROOT_CAUSE_REPORT.md` + تحقق مباشر من `DatabaseMigrations.kt` و`OfflineFirstSyncRepository.kt`
- **الوضع:** `READ-ONLY SOURCE REVIEW — DOCUMENTATION ONLY` (لا تنفيذ، لا تعديل Kotlin/Room/Gradle/Manifest/`API_CONTRACT.md`/Backend/Dashboard)
- **تصنيف العبارات:** `[Verified from source]` | `[Verified SQLite/Room rule]` | `[Inferred]` | `[Proposed remediation]` | `[Requires owner decision]` | `[Requires Backend coordination]`
- **إقرار:** لا توجد أي موافقة مدّعاة من Backend أو Dashboard، ولم يُنفَّذ أي اختبار تشغيلي.

---

## سجل التصحيحات عن خطة Phase 1.7.1

| القسم | ما كان في خطة 1.7.1 | التصحيح في خطة 1.7.2 | سبب التصحيح |
| --- | --- | --- | --- |
| **Foreign Key Analysis (F)** | نسب غياب `ForeignKey` على `affected_areas.visit_id` إلى أن إنشاء `affected_areas` في `MIGRATION_1_2` سبق إنشاء `visits` في `MIGRATION_2_3`. | سُحب الادعاء بأن ترتيب الإنشاء في SQLite منع إضافة القيد. صيغ السبب الجذري كغياب العلاقة من تعريف الجدول والترحيلات اللاحقة دون دليل نصي/تاريخي مباشر على سبب الإغفال. | **SQLite يسمح بإنشاء `FOREIGN KEY` يشير إلى جدول غير منشأ بعد.** كما فُصل إصلاح التحقق البرمجي عن ترحيل Room. |
| **Photo Concurrency (B)** | اكتفى بنقل القراءة والفحص إلى `database.withTransaction` مع إلغاء `sync_queue`. | أُضيف تصميم انتقالات حالة كاملة (3 مراحل: Claim DB → Network I/O → Conditional Commit) مع اكتشاف أن `visit_photos.upload_status` لا يتحول إلى `UPLOADING` عند بدء الرفع! | نقل الفحص داخل معاملة وحده لا يمنع التنافس أثناء طلب الشبكة (60 ثانية) ما لم يتغيّر `upload_status` فعلياً وتُستخدَم تحديثات أعمدة ضيقة ومشروطة. |
| **Pull Integrity (D)** | اقترح عدم تقديم `lastServerPullAtEpochMs` عند إسقاط يتيم أو تخزين quarantine كجملة مختصرة. | أُجري تقييم مقارن لأربعة خيارات (quarantine / deferred resolution / cursor ack / safe idempotent re-fetch) مع رفض اعتبار تثبيت `since` وحده حلاً نهائياً. | تثبيت `since` قد يؤدي لتكرار جلب نفس السجل اليتيم للأبد أو لتعطيل استلام بقية السجلات السليمة إن لم يُعزل اليتيم أو يُقرَّ المؤشر بشكل مضبوط. |
| **Auth Error Classification (E/Auth)** | صنّف `401`/`403` معاً تحت خطأ يتطلب مصادقة/صلاحية بشكل عام. | فصل صريح بين `AUTH_REQUIRED`/`SESSION_EXPIRED` (`401`)، و`PERMISSION_DENIED` (`403`)، و`Permanent validation` (`400`/`404`/`422`)، و`Retryable` (`408`/`429`/`5xx`/شبكة) دون افتراض وجود login أو refresh token. | `401` و`403` يختلفان دلالياً وتشغيلياً؛ والمصدر الحالي لا يحتوي أصلاً login أو refresh token. |
| **Media Upload Contract (A)** | أشار إلى `multipart` كخيار مُوصى به غالباً. | مقارنة محايدة بين الخيارات الثلاثة (`multipart` / `metadata push` / رفع ذو خطوتين) عبر 7 معايير دون اعتماد أي خيار كقرار نهائي. | يتطلب قراراً وتنسيقاً صريحاً من فريق الباكند (`SYSTEM B`). |
| **الأولويات** | جمع فحص `saveAffectedArea()` مع ترحيل `v5 → v6` في بند **P2** واحد، ولم يفصل الكود عن الترحيل. | إعادة ترتيب تعكس خطر فقدان البيانات وسلامة المزامنة، وفصل التحقق البرمجي الفوري عن ترحيلات Room. | فحص `visit_id` البرمجي منخفض المخاطر ولا يحتاج ترحيل مخطط. |

---

## 1. ترتيب الأولويات المراجَع (مبني على خطر فقدان البيانات وسلامة المزامنة)

| الأولوية | المعرّف | الوصف | يحتاج ترحيل Room؟ | يحتاج تنسيق Backend؟ |
| --- | --- | --- | --- | --- |
| **P0 — فقدان بيانات / سلامة تزامن حرجة** | **A** | فقدان البيانات الوصفية للوسائط في `uploadMediaFile()` | لا | **نعم (قرار العقد)** |
| **P0 — فقدان بيانات صامت** | **D** | الإسقاط الصامت لسجلات Pull وتقدم `lastServerPullAtEpochMs` + إخفاء فشل Pull | ربما (لـ quarantine إن اختير) | **نعم (لـ ack/pagination)** |
| **P0 — سلامة المرجع والملف** | **B** | سباق دورة حياة الصور (`upload_status` لا يُضبط `UPLOADING`، قراءة قديمة تكتب فوق `remoteFileRef`، رفع صور غير نشطة) | لا | جزئياً (لسياسة `isActive=false`) |
| **P1 — توقف المزامنة (تجويع)** | **C** | تجويع نافذة `LIMIT 50` في `sync_queue` بفعل صفوف `FAILED` بـ `retry_count >= 5` | لا (اختياري لاحقاً) | لا |
| **P1 — تصنيف أخطاء ومصادقة** | **Auth/E1** | فصل `401` و`403` و`validation` و`retryable` + عدم إطلاق `Result.retry()` على الأخطاء الدائمة | لا | **نعم (عقد المصادقة والأخطاء)** |
| **P1 — تحقق برمجي بدون ترحيل** | **F1** | إضافة تحقق وجود `visit_id` وتبعيته لنفس `farmId` في `OfflineFirstSpatialRepository.saveAffectedArea()` | **لا** | لا |
| **P2 — جدولة التراجع** | **E2** | تفعيل `SyncPolicy.computeBackoffMinutes()` عبر `next_retry_at` وقراءة `Retry-After` | نعم (`v5 → v6` أو مدمج) | اختياري (`Retry-After`) |
| **P2 — قيد قاعدة البيانات** | **F2** | إضافة `ForeignKey` على `affected_areas.visit_id` وإعادة بناء الجدول | **نعم (`v5 → v6`)** | لا |

---

## 2. تصحيح تحليل `ForeignKey` على `affected_areas.visit_id` (F1 و F2)

### الحقائق الفعلية المثبتة من SQL والكيان `[Verified from source]`
- في `DatabaseMigrations.kt:46-68` (`MIGRATION_1_2`)، يُنشأ `affected_areas` بـ `FOREIGN KEY(farm_id) REFERENCES farms(farm_id) ON UPDATE NO ACTION ON DELETE RESTRICT` مع عمود `visit_id TEXT` قابل لـ `NULL` وفهرس `index_affected_areas_visit_id` (السطر `:72`) **دون أي `FOREIGN KEY` لـ `visit_id`**.
- في `DatabaseMigrations.kt:83-108` (`MIGRATION_2_3`)، يُنشأ جدول `visits` دون تعديل جدول `affected_areas` لإضافة القيد.
- في `SpatialEntities.kt:88-116`، لا يحتوي `@Entity(tableName = "affected_areas")` على `ForeignKey` لـ `VisitEntity::class`.
- في `OfflineFirstSpatialRepository.kt:228-233`، لا تتحقق `saveAffectedArea()` من وجود `draft.visitId` في جدول `visits`.

### التصحيح التقني للسبب الجذري `[Verified SQLite/Room rule]`
- **الادعاء المصحَّح / المسحوب:** *لا يُعدّ إنشاء `affected_areas` قبل `visits` سبباً مثبتاً منع SQLite من إضافة `ForeignKey`*؛ لأن **SQLite يسمح بإنشاء `FOREIGN KEY` يشير إلى جدول لم يُنشأ بعد** عند تنفيذ `CREATE TABLE`.
- **السبب الجذري الدقيق والمثبَت:** **غياب تعريف `FOREIGN KEY(visit_id)` من `affected_areas` في `MIGRATION_1_2` ومن `SpatialEntities.kt` ومن جميع الترحيلات اللاحقة (`MIGRATION_2_3`, `3_4`, `4_5`)**. لا يوجد تعليق برمجي أو سجل Git يثبت نية المؤلف وراء الإغفال. *(ملاحظة `[Inferred]` فقط: على مستوى **Room Annotation Processor** وليس SQLite، لا يمكن تعريف `ForeignKey(entity = VisitEntity::class)` في الكيان قبل تسجيل `VisitEntity` داخل `@Database(entities = ...)`؛ لكن حتى بعد تسجيله في v3 لم يُضَف القيد.)*

### فصل المسارين `[Proposed remediation]`
- **F1 (تحقق برمجي فوري — بدون ترحيل Room):** داخل معاملة `saveAffectedArea()`، إذا `draft.visitId != null` يُفحص `visitDao.getVisitByIdOnce(draft.visitId)` ويُشترط `visit.farmId == draft.farmId`.
- **F2 (ترحيل Room `v5 → v6` — منفصل):** إضافة `ForeignKey` لـ `visit_id` وإعادة بناء الجدول والفهارس الخمسة.
  - **`[Requires owner decision]`:** سياسة `onDelete` (`RESTRICT` اتساقاً مع باقي الجداول العشرة، أو `SET_NULL`) وكيفية معالجة أي صفوف يتيمة قائمة قبل الترحيل (عدم التخمين — فحص البيانات الميدانية أولاً).

---

## 3. تعزيز تزامن دورة حياة الصور (`Photo Lifecycle Concurrency` — B)

### الثغرة الإضافية المكتشفة في المصدر `[Verified from source]`
- في `OfflineFirstSyncRepository.kt:175-184`، يُحدِّث الكود **`sync_queue.sync_status = UPLOADING` فقط**، **ولا يحدّث `visit_photos.upload_status` إلى `UPLOADING` إطلاقاً** قبل بدء طلب الشبكة `processQueueItem()` (`readTimeout = 60_000 ms`).
- كما أن `deleteLocalPhotoBeforeUpload()` (`OfflineFirstVisitRepository.kt:394-409`) يقرأ `target` **خارج** المعاملة ثم يكتب **كامل الصف** عبر `photoDao.updatePhoto(target.copy(isActive = false, ...))`، ما يسمح بمسح `remoteFileRef` والعودة إلى `PENDING_UPLOAD` إن كان الرفع قد اكتمل للتو.
- و`updateLinkedEntitySyncStatus()` (`OfflineFirstSyncRepository.kt:478-492`) يستخدم أيضاً `photo.copy(...)` بدلاً من `UPDATE` ذري للأعمدة المستهدفة فقط.

### تصميم انتقالات الحالة المتزامنة (3 مراحل) `[Proposed remediation]`

> **قاعدة معمارية:** لا تُفتح معاملة Room (`withTransaction`) أبداً أثناء طلب الشبكة HTTP.

| المرحلة | نطاق التنفيذ | الانتقال الذري المطلوب (شروط `WHERE` ضيقة) |
| --- | --- | --- |
| **1. Claim (قبل الشبكة)** | داخل `database.withTransaction` قصيرة | لـ `VISIT_PHOTO`: التحقق أن `photo.isActive == true` **و**`remote_file_ref IS NULL` **و**`upload_status IN ('PENDING_UPLOAD','FAILED')`. ثم تحديث **الجدولين معاً**: `sync_queue.sync_status = 'UPLOADING'` **و**`visit_photos.upload_status = 'UPLOADING'`. إن لم يتحقق الشرط (مثلاً `is_active = 0`) يُعلَّم عنصر الطابور كـ `CANCELLED` أو يُزال وتُتخطّى عملية الشبكة تماماً. |
| **2. Network I/O** | **خارج** أي معاملة DB | تنفيذ `uploadMediaFile()` مع `Idempotency-Key` و`X-Content-SHA256` و`X-Original-SHA256`. |
| **3. Commit (بعد الشبكة)** | داخل `database.withTransaction` قصيرة | تحديث أعمدة ضيقة فقط (لا `updatePhoto(copy)`):<br>• **نجاح:** `UPDATE visit_photos SET upload_status='UPLOADED', remote_file_ref=COALESCE(:ref, remote_file_ref), updated_at=:now WHERE photo_id=:id AND upload_status!='UPLOADED'` (لا يلمس `is_active`!).<br>• **فشل:** `UPDATE visit_photos SET upload_status='FAILED', updated_at=:now WHERE photo_id=:id AND upload_status='UPLOADING' AND remote_file_ref IS NULL` (لا يُرجِع صورة اكتمل رفعها أبداً!). |

### مصفوفة منع الحالات الخطرة
| العملية | القيد الضامن للسلامة |
| --- | --- |
| **`deleteLocalPhotoBeforeUpload()`** | `UPDATE` ذري مباشر داخل معاملة: `SET is_active = 0, updated_at = :now, updated_by = :actor WHERE photo_id = :id AND is_active = 1 AND (remote_file_ref IS NULL OR remote_file_ref = '') AND upload_status NOT IN ('UPLOADING','UPLOADED')`. يفحص `rowsAffected == 1`، فإن كان `0` يُرفض الحذف لأن الرفع بدأ أو اكتمل. وفي نفس المعاملة يُلغى/يُحذف صف `PENDING_UPLOAD` من `sync_queue`. |
| **`RETAKE_PHOTO` (`addPhoto`)** | داخل نفس المعاملة: لا يلمس `remote_file_ref` أو `upload_status` للصورة السابقة. يضبط `is_active = 0` على السابقة عبر `UPDATE` عمودي ضيق. `[Requires owner decision]`: إن كانت السابقة لم تبدأ الرفع (`PENDING_UPLOAD`/`FAILED` بلا `remote_file_ref`) هل يُلغى رفعها أم تُرفع كمرفق تاريخي `is_active = false`؟ |
| **`SyncWorker`** | تشغيل حصري لمثيل واحد عبر `ExistingWorkPolicy.KEEP` (موجود فعلياً في `SyncWorker.kt:72,85`؛ لكن لا يمنع تزامن **`runSyncNow()` اليدوي** مع **`SyncWorker` الدوري** في نفس الوقت — **يُلزم قفل `Mutex` داخل `OfflineFirstSyncRepository` لمنع تشغيل دورتَي مزامنة بالتوازي داخل العملية نفسها!**). |

### ما تضمنه معاملات Room مقابل ما يتطلب تنسيقاً خارجها
- **تضمنه Room (SQLite ACID):** ذرية `Claim` و`Commit` ومنع السباق بين `deleteLocalPhotoBeforeUpload()` و`Claim` و`Commit` وعدم الكتابة فوق `remote_file_ref` أو إعادة `UPLOADED` إلى `PENDING_UPLOAD`.
- **يتطلب تنسيقاً خارج المعاملة:** منع تشغيل `SyncWorker` و`runSyncNow()` معاً (`Mutex`)، وضمان `idempotency` على الخادم إن انقطع الاتصال بعد قبول الملف وقبل وصول `200 OK` (مستنداً إلى `Idempotency-Key` و`X-Content-SHA256`)، والتعامل مع إلغاء/وفاة العملية أثناء `UPLOADING` (آلية استرداد `stale UPLOADING` عند إعادة بدء التطبيق).

---

## 4. تعزيز سلامة عملية السحب (`Pull Integrity` — D)

### المبدأ `[Proposed remediation]`
يجب **ألا** يؤدي تقدم `lastServerPullAtEpochMs` أبداً إلى ضياع أي سجل وارد لم يُثبَّت أو يُحفظ محلياً للمعالجة اللاحقة.

### تقييم الخيارات الأربعة لليتامى (Orphan Server Records)

| الخيار | الوصف | المزايا | المخاطر / العيوب | التقييم |
| --- | --- | --- | --- | --- |
| **1. `quarantine` / جدول سجلات معلّقة (`pending_server_records`)** | حفظ السجلات التي لم يتوفر لها `farmId`/`visitId` محلياً داخل جدول معزول مع `raw_json`، `entity_type`، `entity_id`، `missing_parent_ids`، `received_at`. | **لا يفقد أي سجل**؛ يسمح بتقدم المؤشر لاستقبال بقية السجلات السليمة؛ قابل للفحص وإعادة المعالجة والمراقبة. | يتطلب ترحيل Room لإضافة الجدول، وحدّاً أعلى لحجم الجدول وإعادة معالجة دورية. | **قوي جداً للسلامة** *(يحتاج ترحيلاً + قرار مالك)* |
| **2. الحل المؤجّل للعلاقات (`Deferred Resolution`)** | تشغيل إعادة محاولة ربط السجلات من `quarantine` كلما وصلت/رُفعت مزرعة أو زيارة أو في نهاية كل `sync`، وتنظيف السجل عند نجاح `upsert`. | يُكمِل خيار `quarantine` تلقائياً بمجرد توفر الأب محلياً. | يعتمد على وجود خيار 1؛ ويتطلب قاعدة لمنع الدوران اللانهائي عند سجل يتيم دائم (مثلاً مزرعة محذوفة على الخادم). | **مُكمِّل مثالي لـ (1)** |
| **3. إقرار المؤشر بعد نجاح المعالجة (`Cursor Acknowledgement`)** | إرسال/تحديث `cursor` فقط بعد حفظ كل سجل في الصفحة (إما بـ `upsert` مباشر أو بـ `quarantine`). | يطابق معايير المزامنة الموزّعة؛ يمنع فجوات `serverTimeEpochMs` ويعالج التساوي الزمني (`tie-breaker`). | **يتطلب عقداً جديداً في Backend** (`cursor`, `limit`, `hasMore`, وربما `ack`). | **الأصح معمارياً** `[Requires Backend coordination]` |
| **4. إعادة الجلب الآمن بـ `idempotent upsert` (تثبيت `since` فقط)** | عدم تحديث `lastServerPullAtEpochMs` عند سقوط يتيم وإعادة الجلب لاحقاً. | بسيط، بدون ترحيل Room. | **ليس حلاً نهائياً:** يكرر جلب نفس السجل اليتيم للأبد إن لم يُصَحَّح الأب، وقد يمنع التقدم عبر نافذة البيانات ويضغط على الشبكة. | **حل مؤقت فقط — لا يُعتمد نهائياً** |

### توصية معمارية مرحلية `[Proposed remediation / Requires Backend coordination]`
- **قصير المدى:** فصل حالة نجاح/فشل Pull (`pullSucceeded`, `pullHttpCode`, `droppedOrphanCount`) في `SyncRunReport` وإرجاع `Result.retry()` عند فشل مؤقت + عدم إخفاء الخطأ في `statusMessage`.
- **متوسط المدى:** دمج **الخيار (1 + 2)** محلياً (جدول `pending_server_records` مع معالجة مؤجلة) **و**تنسيق **الخيار (3)** مع Backend (`cursor` + `limit` + `hasMore` + `tie-breaker`).

---

## 5. مراجعة تصنيف أخطاء المصادقة والـ HTTP (`401` / `403` / Validation / Retryable)

> **حقيقة مصدرية (`Verified from source`):** التطبيق الحالي **لا يحتوي** شاشة login ولا تخزين token ولا `Authorization: Bearer` ولا refresh token ولا مسار إعادة تسجيل دخول. لا نفترض وجود أي من هذه الآليات.

| الفئة | رموز HTTP | الحالة الحالية في المصدر (`Verified from source`) | السلوك المستهدف المقترح (`Proposed remediation`) | الاعتماديات |
| --- | --- | --- | --- | --- |
| **`AUTH_REQUIRED` / `SESSION_EXPIRED`** | `401` | Push/Upload: `PermanentError` (`retryCount = 5`, `SyncPolicyTest.kt:58`). Pull: استثناء نصي عام. | تصنيف مستقل (`AuthRequired`) يوقف المزامنة مؤقتاً **دون حرق `retry_count = 5`** (يُبقى العنصر `PENDING_UPLOAD` بانتظار إعادة المصادقة)، ويعرض رسالة إعادة مصادقة واضحة للمستخدم. | `[Requires owner decision]` + `[Requires Backend coordination]` (تحديد نظام المصادقة: session/JWT/refresh أو غيره) |
| **`PERMISSION_DENIED`** | `403` | Push/Upload: `PermanentError` (`retryCount = 5`, `SyncPolicyTest.kt:59`). Pull: استثناء نصي عام. | تصنيف مستقل (`PermissionDenied`): لا يُعاد تلقائياً (حتى لا يضرب الخادم عبثاً)، ويُسجَّل في `audit_log` وتُعرض رسالة صلاحية واضحة تختلف عن `401`. | `[Requires Backend coordination]` (تعريف رسائل/أكواد أسباب الرفض) |
| **أخطاء تحقق دائمة (`Permanent Validation`)** | `400`, `404`, `422` (وبقية `4xx` غير `401`/`403`/`408`/`409`/`429`) | `PermanentError` (`retryCount = 5`). | عزل كفشل دائم لا يُعاد تلقائياً، **ولا يُطلق `SyncWorker` `Result.retry()`** بسببه وحده، ويُستبعد من `resetAllFailedForRetry()` الافتراضي (أو يُنذر المستخدم قبل إعادة المحاولة). | `[Requires Backend coordination]` (مخطط أخطاء `fieldErrors`) |
| **تعارض علمي (`Conflict`)** | `409` | معزول في `CONFLICT` + `audit_log` (`SYNC_CONFLICT`). | الإبقاء على العزل وعدم الكتابة الصامتة، وإضافة عرض واضح للتعارض وتقييد إعادة الإرسال اليدوية. | `[Requires owner decision]` (سياسة حل التعارضات) |
| **أخطاء مؤقتة قابلة للإعادة (`Retryable`)** | `408`, `429`, `500–599`, أخطاء الشبكة/I/O | `FAILED` مع `retry_count + 1` دون `next_retry_at` أو `Retry-After`. | زيادة `retry_count`، احترام `Retry-After` لـ `429`/`503`، حساب `next_retry_at` عبر `SyncPolicy.computeBackoffMinutes()`، وإرجاع `Result.retry()` من `SyncWorker`. | اختياري: `[Requires Backend coordination]` لإرجاع `Retry-After` |

---

## 6. مقارنة عقد رفع الوسائط (لا يوجد خيار معتمَد نهائياً بعد) `[Requires Backend coordination]`

| المعيار | الخيار 1: `multipart/form-data` (ملف + JSON metadata) | الخيار 2: دفع Metadata عبر `/sync/push` + رفع الملف عبر `/media/upload` | الخيار 3: الرفع ذو الخطوتين (`init` → `upload URL` → `confirm`) |
| --- | --- | --- | --- |
| **Idempotency** | جيد (مفتاح واحد `Idempotency-Key` يغطي الملف والبيانات معاً). | يحتاج مفتاحَين متناسقَين (`queueId` لكل خطوة) أو ربط `entityId`. | قوي جداً (جلسة رفع `uploadId` فريدة ومُعاد استخدامها). |
| **بصمة الملف (`Checksum`)** | يدعم `X-Content-SHA256` و`X-Original-SHA256` في نفس الطلب. | يتطلب تطابق بصمة الملف في خطوة الـ metadata وخطوة البايتات. | يتحقق الخادم أو التخزين السحابي من البصمة في خطوة `confirm`. |
| **اتساق البيانات الوصفية (`Metadata Consistency`)** | **أعلى اتساق ذري:** إما أن يُقبَل الملف ببياناته أو يُرفَض معاً. | خطر وجود صف Metadata بلا ملف أو ملف يتيم بلا Metadata إن فشلت إحدى الخطوتين. | عالٍ عند وجود معاملة `confirm` تربط البصمة والحالة بالكيان. |
| **إعادة المحاولة عند انقطاع الشبكة** | يُعاد رفع الملف كاملاً مع البيانات (مكلف على الشبكات الضعيفة للملفات الكبيرة). | يمكن إعادة الخطوة الفاشلة فقط دون إعادة ما نجح. | الأفضل للملفات الكبيرة والشبكات الضعيفة (يقبل استئناف/إعادة خطوة الرفع وحدها). |
| **`remoteFileRef`** | يعود مباشرة في استجابة واحدة. | يعود من `/media/upload` ويحتاج تحديث سجل Metadata أو ربطه بـ `entityId`. | يعود بعد نجاح `confirm`. |
| **التأكيد من جانب الخادم** | فوري في `200/201`. | تأكيدان منفصلان — يتطلب تتبّع حالة جزئية على العميل والخادم. | تأكيد صريح بعد التحقق من التخزين والبصمة. |
| **التوافق العكسي مع المصدر الحالي** | متوسط (يتغير `Content-Type` وشكل جسم `/media/upload`). | **الأعلى** مع البنية الحالية (يستخدم نقطتَي الاتصال الموجودتَين فعلياً مع تحديث طفيف). | منخفض (يحتاج endpoints جديدة وحالة تتبّع إضافية على العميل). |

**الحالة:** **قرار معلَّق** — يجب اختيار أحد الخيارات رسمياً بين مالك المشروع وفريق الباكند (`SYSTEM B`) قبل تعديل `SyncApiClient.kt` أو `API_CONTRACT.md`.
