# Android Phase 1.8.2 — خطة تسلسل تنفيذ `R1` و`R2` و`R3` فقط

- **المسار:** `docs/reference/ANDROID_PHASE_1_8_2_R1_R3_IMPLEMENTATION_SEQUENCE.md`
- **النطاق:** مشروع أندرويد المندوب الزراعي فقط (`SYSTEM A` — `android/`, `sd.potato.ews.fieldapp`, `versionName = "0.6.0-phase6"`, Room `v5`).
- **الوضع:** `READ-ONLY PLANNING ONLY` — لم يُعدَّل أي ملف Kotlin أو Room أو Gradle أو Manifest أو `API_CONTRACT.md` أو تقارير Phase 1.7.x / 1.8 / 1.8.1 السابقة.
- **المرجع الإلزامي:**
  - `docs/reference/ANDROID_PHASE_1_8_1_CRITICAL_SAFEGUARDS_REVIEW.md`
  - `docs/reference/ANDROID_PHASE_1_8_1_ACCEPTANCE_CRITERIA.md`
  - `docs/reference/ANDROID_PHASE_1_8_1_COMPLETION_REPORT.md`
  - وثائق Phase 1.8 السابقة ذات الصلة.
- **خارج النطاق تماماً (محجوبة / مؤجَّلة):** `R4`، `R5`، `R6`، `R7`، `R8` — لا يُبدَأ أي منها ولا تُتخذ قراراتها هنا.

---

## 1. الترتيب الآمن المقترح لتنفيذ `R1` → `R2` → `R3`

| الترتيب | المرحلة | الهدف المركّز | الاعتماد على مرحلة سابقة | ترحيل Room؟ | موافقة Backend/مالك؟ |
| --- | --- | --- | --- | --- | --- |
| **1** | **`R1` — Queue Integrity** | إنهاء `Queue Starvation`، فصل الفشل الدائم عن المؤقت، وضبط مسارات إعادة التعيين وإعادة الجدولة المرتبطة به | لا *(أولى خطوات الإصلاح)* | **لا** | لا |
| **2** | **`R2` — Spatial Validation (`F1`)** | التحقق البرمجي من وجود `visitId` وتطابق `farmId` عند حفظ `AffectedArea` | لا *(مستقلة ملفياً عن `R1`؛ تُنفَّذ بعدها لعزل التغييرات)* | **لا** | لا |
| **3** | **`R3` — Pull Error Reporting & Retry Classification (النطاق المحلي فقط)** | إظهار فشل Pull واليتامى في التقارير/الواجهة، فصل الأخطاء الدائمة عن المؤقتة، وقراءة `Retry-After` محلياً دون تنفيذ Auth أو Cursor أو `next_retry_at` | **يفضَّل بعد `R1`** (لأن `R3` تبني على فصل عدّاد `retryableFailedCount` عن `permanentFailedCount` في `SyncRunReport` / `SyncWorker` / `SyncCenterViewModel`) | **لا** | لا |

*(ملاحظة: لا توجد تبعية برمجية بين `R1` و`R2`، لكن التتابع الصارم `R1 → R2 → R3` يحصر كل دفعة تغييرات في حزمة صغيرة قابلة للتحقق والاختبار بشكل مستقل.)*

---

## 2. تفاصيل كل مرحلة (الملفات المحتملة، الاعتماديات، معايير القبول)

### المرحلة 1: `R1` — سلامة الطابور (`Queue Integrity`)
- **الملفات المحتمل تعديلها لاحقاً (دون تعديل الآن):**
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/dao/AuditAndSyncDao.kt` (`getActionableItemsOnce`, إضافة `observePermanentlyFailedCount` و`getRetryableFailedItemsOnce`, تعديل `resetAllFailedForRetry` أو إضافة `resetRetryableFailedForRetry`)
  - `android/app/src/main/java/sd/potato/ews/fieldapp/domain/model/SyncModels.kt` (`SyncQueueSummary` وربما `SyncQueueFilterMode` / `SyncRunReport`)
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/OfflineFirstSyncRepository.kt` (`observeQueueSummary`, `retryQueueItem`, `retryAllFailedItems`, `runSyncOnce` لاستخدام `maxRetries`, حماية `updateLinkedEntitySyncStatus` من تراجع `UPLOADED` عند وجود `remote_file_ref`)
  - `android/app/src/main/java/sd/potato/ews/fieldapp/ui/viewmodel/SyncCenterViewModel.kt` (`retryAllFailed`, `retryItem`, وعدم جدولة `enqueueImmediateSync` عند غياب فشل قابل للإعادة — بالتنسيق مع `R3`)
  - `android/app/src/main/java/sd/potato/ews/fieldapp/ui/screens/SyncCenterScreen.kt` (تمييز بصري بين `FAILED` القابل للإعادة تلقائياً والمتوقف نهائياً، وإضافة تأكيد قبل إعادة محاولة الفشل الدائم)
  - اختبارات جديدة تحت `android/app/src/test/...` أو `androidTest/...` (بما فيها **اختبار `60 FAILED مستنفدة + 5 PENDING_UPLOAD`**).
- **معايير القبول المرتبطة (`Phase 1.8.1`):**
  - `AC-R1-01`، `AC-R1-02`، `AC-R1-03`، `AC-R1-04`، `AC-R1-05`، `AC-R1-06`.
- **خارج نطاق `R1`:**
  - إضافة عمود `next_retry_at` أو فهرس جديد (`R5`).
  - `Atomic Claim` أو `Claim Ownership` أو `Mutex` أو `Stale Recovery` (`R4`).
  - تغيير `enum class SyncStatus` أو إضافة `CANCELLED` (`OD-02`).
- **بوابة الخروج من `R1`:** اجتياز اختبارات DAO (`60 + 5` والحدود `retry_count = 4/5`) + اختبارات `SyncPolicy`/ViewModel/UI + `compileDebugKotlin` + `compileReleaseKotlin` + `lintDebug` دون أخطاء جديدة.

### المرحلة 2: `R2` — التحقق المكاني البرمجي (`Spatial Validation — F1`)
- **الملفات المحتمل تعديلها لاحقاً (دون تعديل الآن):**
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/repository/OfflineFirstSpatialRepository.kt` (إضافة `private val visitDao = database.visitDao()`، وفحص وجود `draft.visitId` وتطابق `visit.farmId == draft.farmId` داخل `database.withTransaction` في `saveAffectedArea()`)
  - اختبارات جديدة للتحقق المكاني (Room/Repository).
- **الاعتماديات:** لا توجد اعتماديات خارجية أو ترحيل Room (`VisitDao.getVisitByIdOnce` موجود مسبقاً في `VisitDao.kt:33-34`).
- **معايير القبول المرتبطة (`Phase 1.8.1`):**
  - `AC-R2-01` (`visitId` غير موجود → رفض وعدم إدراج).
  - `AC-R2-02` (`visitId` تابع لمزرعة أخرى → رفض وعدم إدراج).
  - `AC-R2-03` (`visitId` صحيح لنفس المزرعة → نجاح ذري).
  - `AC-R2-04` (`visitId == null` → الحفاظ على السلوك الحالي).
  - `AC-R2-05` (بقاء `@Database(version = 5)` دون أي ترحيل).
- **خارج نطاق `R2`:**
  - إضافة `FOREIGN KEY(visit_id)` أو إعادة بناء جدول `affected_areas` (`F2` في `R5`).
- **بوابة الخروج من `R2`:** اجتياز حالات الاختبار الأربع (`AC-R2-01`..`04`) + التأكد من `AppDatabase.version == 5` + `compileDebugKotlin` + `lintDebug`.

### المرحلة 3: `R3` — تقارير السحب وتصنيف الأخطاء غير المصادقوية (`D1 + E1a`)
- **الملفات المحتمل تعديلها لاحقاً (دون تعديل الآن):**
  - `android/app/src/main/java/sd/potato/ews/fieldapp/domain/model/SyncModels.kt` (فصل `retryableFailedCount` عن `permanentFailedCount`، إضافة `pullSucceeded`/`pullHttpCode`/`pullErrorMessage`/`droppedOrphanCount` إلى `SyncRunReport`، وإضافة محلل نقي لـ `Retry-After` ودالة `computeNextRetryDelayMillis`)
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/remote/SyncApiClient.kt` (قراءة ترويسة `Retry-After` في `pushEntity`/`uploadMediaFile`؛ وإرجاع نتيجة Pull منظّمة تحمل `httpCode` و`errorMessage` بدلاً من الاستثناء النصي العام في `pullExpertReviews`)
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/OfflineFirstSyncRepository.kt` (عدّ `droppedOrphanCount`، عدم إخفاء فشل Pull، وفصل عدّادات الفشل المؤقت مقابل الدائم)
  - `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/SyncWorker.kt` (إرجاع `Result.retry()` فقط عند `retryableFailedCount > 0` أو فشل Pull مؤقت — وليس عند `permanentFailedCount` وحده!)
  - `android/app/src/main/java/sd/potato/ews/fieldapp/ui/viewmodel/SyncCenterViewModel.kt` (عرض فشل Pull في `errorMessage` لا `statusMessage`، وعدم استدعاء `enqueueImmediateSync()` عند أخطاء دائمة وحدها)
  - اختبارات Unit (`SyncPolicyTest` أو اختبارات جديدة) + `MockWebServer` (بعد إضافة التبعية بموافقة) + `WorkManager` (`work-testing` بعد إضافة التبعية بموافقة).
- **معايير القبول المرتبطة (`Phase 1.8.1`):**
  - `AC-R3-01`، `AC-R3-03`، `AC-R3-04`، `AC-R3-05`.
  - تبقى **`AC-R3-02`** و**`AC-R3-06`** **`BLOCKED`** عمداً لأنها تخص `R6`/`R7`.
- **بوابة الخروج من `R3`:** اجتياز اختبارات Unit + `MockWebServer` + `WorkManager` + `compileDebugKotlin` + `compileReleaseKotlin` + `lintDebug` دون أخطاء جديدة.

---

## 3. الحدود الصارمة لنطاق `R3` المحلي (ما يدخل vs. ما يؤجَّل)

| داخل نطاق **`R3` المحلي** (بلا قرارات `R5`–`R7`) | مؤجَّل خارج **`R3`** (`BLOCKED` / `DEFERRED`) |
| --- | --- |
| فصل عدّاد `retryableFailedCount` عن `permanentFailedCount` في `SyncRunReport` ومنع إعادة الجدولة غير اللازمة لـ `PermanentError` | تخزين `next_retry_at` داخل `sync_queue` وتصفية الاستعلام به (**`R5` — ترحيل Room `v5 → v6`**) |
| قراءة ترويسة `Retry-After` (delta-seconds وHTTP-date) وتقييدها بحد أدنى/أقصى آمن كمنطق نقي مع تراجع احتياطي لـ `computeBackoffMinutes()` | تغيير تصنيف `401` و`403` في `SyncPolicyTest.kt:58-59` أو إضافة Login/Token/Refresh/Keystore (**`R6` — بانتظار قرار المصادقة وعقد Backend**) |
| إبلاغ فشل Pull (`pullSucceeded`, `pullHttpCode`, `pullErrorMessage`) في `SyncRunReport` وعرضه في `errorMessage`، وإرجاع `Result.retry()` للفشل المؤقت | جدول العزل `pending_server_records` وحماية `lastServerPullAtEpochMs` الدائمة عبر إعادة المعالجة المؤجلة (**`R5` — ترحيل Room**) |
| عدّ وإبلاغ السجلات اليتيمة (`droppedOrphanCount`) بدلاً من الإسقاط الصامت التام | `cursor` و`limit` و`hasMore` و`tie-breaker` و`ack` في `ServerPullResponseDto` (**`R7` — عقد Pull جديد من Backend**) |
| عدم المساس بـ `API_CONTRACT.md` أو نقاط الاتصال أو الرؤوس | رفع البيانات الوصفية للوسائط (`multipart` / غيره) أو `X-Original-SHA256` (**`R8`**) |

*(تذكير: **لا** تُقدَّم `R3` أي قرارات تخص `401`/`403` أو `Pagination` أو `Cursor` أو `Auth`.)*

---

## 4. توضيحات هندسية إلزامية (تصحيح الفصل المفاهيمي)

### 4.1 فصل ثلاث فئات مختلفة من ملاحظات `R1`
يجب عدم خلط المشكلات الثلاث الآتية لأن لكلٍّ منها سبباً وأثراً ومعالجة مختلفة:

| الفئة | الوصف الدقيق والمثبت في المصدر | هل تعيد تفعيل `FAILED` الدائم؟ | أين تُعالج؟ |
| --- | --- | --- | --- |
| **أ) مسارات إعادة تفعيل `FAILED` الدائم** | 1) `resetAllFailedForRetry()` (`AuditAndSyncDao.kt:117-127` ← زر `SyncCenterScreen.kt:363-382` بلا تأكيد).<br>2) `resetItemForManualRetry()` (`:105-115` ← `SyncCenterScreen.kt:455-461` بلا تحذير للفشل الدائم عكس `CONFLICT`).<br>3) إعادة الجدولة التلقائية المزدوجة على `PermanentError` (`OfflineFirstSyncRepository.kt:262` → `SyncWorker.kt:42` و`SyncCenterViewModel.kt:110-112`).<br>4) تراجع `upload_status` إلى `PENDING_UPLOAD` عبر `updateLinkedEntitySyncStatus` عند وجود `remote_file_ref` (`OfflineFirstSyncRepository.kt:116-122,132-138`). | **نعم** (إما بتصفير `retry_count` وإعادته للطابور أو بإطلاق دورة `WorkManager` إضافية أو تراجع الحالة المحلية). | **`R1`** (1، 2، 4) و**`R1`/`R3`** (3). |
| **ب) `Queue Starvation` (تجويع النافذة)** | `getActionableItemsOnce(limit = 50)` (`AuditAndSyncDao.kt:74-82`) لا يضم شرط `retry_count < :maxRetries` في SQL، فتملأ الصفوف المستنفدة نافذة الـ `50` صفاً الأقدم وتحجب `PENDING_UPLOAD` الجديدة كلياً. | **لا** — هي لا تعيد تفعيل الصفوف المستنفدة، بل **تسمح لها باحتلال النافذة وحجب الصفوف الجديدة**. | **`R1`** (`AC-R1-01`, `AC-R1-02`). |
| **ج) ملاحظة `OnConflictStrategy.REPLACE` في `upsertQueueItem`** | `AuditAndSyncDao.kt:45-46` يستخدم `REPLACE`. حالياً كل مستودع يولّد `queueId = UuidGenerator.generateUuidV7(now)` جديداً لكل عملية حفظ، لذا **لا يوجد تصادم فعلي حالياً ولا تُعدّ مساراً حياً لإعادة تفعيل `FAILED` اليوم**. | **لا (في المصدر الحالي)** — ملاحظة دفاعية وقائية فقط لو أُعيد استخدام `queueId` مستقبلاً. | مراجعة اختيارية/وقائية فقط (لا تعرقل `R1`). |

### 4.2 حدود `WorkManager UniqueWork` وعدم الاعتماد عليه وحده
- في `SyncScheduler` (`SyncWorker.kt:52-53, 70-87`) توجد **تسميتان مختلفتان**:
  - `sudan_potato_periodic_sync` (`ExistingPeriodicWorkPolicy.KEEP`)
  - `sudan_potato_immediate_sync` (`ExistingWorkPolicy.KEEP`)
- **الأثر الهندسي:** لأن الاسمين مختلفان، لا يمنع `WorkManager` تشغيل مهمة المزامنة الدورية والمهمة الفورية **في آنٍ واحد**.
- **الحد الجوهري:** حتى لو وُحِّد اسم `UniqueWork` لاحقاً، **لا يمنع `WorkManager` تداخل `SyncWorker` مع الاستدعاء اليدوي المباشر `syncRepository.runSyncOnce()` من `SyncCenterViewModel.runSyncNow()`** (`SyncCenterViewModel.kt:107`) ولا يحمي من تعدد العمليات أو سباقات `OfflineFirstVisitRepository` (`deleteLocalPhotoBeforeUpload` / `RETAKE_PHOTO`).
- لذلك يجب **عدم** الاعتماد على `UniqueWork` وحده لمنع التداخل *(تنسيق التزامن الكامل والـ `Mutex` خارج نطاق `R1–R3` ويبقى ضمن `R4` المحجوب)*.

### 4.3 توضيح مفتوح حول `Claim Ownership` في `R4` (دون قرار مسبق)
- **تصحيح منهجي:** أشارت بعض الأمثلة في المراجعات السابقة إلى نسخ أعمدة `claim_token` / `claim_generation` داخل كل جدول وسائط كأحد الحلول الممكنة. **تُسجِّل هذه الوثيقة رسمياً أن تصميم `Claim Ownership` في `R4` يحتاج مراجعة هندسية مستقلة لمقارنة خيارات تخزين الملكية، ولا يُفترَض مسبقاً أن كل جدول وسائط يحتاج أعمدة ملكية خاصة به.**
- الخيارات التي يتعيّن مقارنتها في مراجعة `R4` المستقبلية (ليست معتمدة الآن):
  1. **خيار A:** تخزين الملكية مركزياً في `sync_queue` فقط مع تحديثات مشروطة ذرية داخل نفس معاملة Room تشمل `sync_queue` وسجل الوسائط (بشرط بقاء صف الطابور هو بوابة الاعتماد الوحيدة للرفع).
  2. **خيار B:** تخزين أعمدة ملكية في `sync_queue` **وفي** كل جدول وسائط (`visit_photos`, `attachments`, `followup_photos`).
  3. **خيار C:** جدول حجز/ملكية مستقل (`upload_claims` / lease table) مرتبط بـ `(entity_type, entity_id, queue_id)`.
- **الحالة:** قرار مؤجل بالكامل إلى مراجعة `R4` المستقلة — **لا يبدأ تنفيذه ولا يؤثر في `R1–R3`**.
