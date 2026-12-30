# Android Phase 1.8.1 — معايير القبول وحالات الاختبار (`R1`–`R4`)

- **المسار:** `docs/reference/ANDROID_PHASE_1_8_1_ACCEPTANCE_CRITERIA.md`
- **مرتبط بـ:** `docs/reference/ANDROID_PHASE_1_8_1_CRITICAL_SAFEGUARDS_REVIEW.md`
- **الوضع:** `READ-ONLY SOURCE AUDIT + DOCUMENTATION ONLY`
- **قاعدة التصنيف الصارمة:**
  - **`PASS`** — مُثبَت تشغيله أو تحققه في المصدر الفعلي الآن *(لا يُستخدم لتصميم مقترح لم يُنفَّذ بعد!)*.
  - **`FAIL`** — ثبُت من المصدر الفعلي أن التطبيق يخالف المعيار حالياً.
  - **`NOT VERIFIED`** — لا يمكن التحقق التشغيلي بسبب غياب بيئة البناء/الاختبار (JDK 17 / Gradle wrapper / Android SDK 35 / `mockwebserver` / `work-testing`).
  - **`BLOCKED`** — محجوب بقرار مالك، أو ترحيل مخطط قاعدة بيانات، أو اعتماد خارجي.

> **إقرار:** لم يُشغَّل أي اختبار تشغيلي في هذه المرحلة. التقييم أدناه يصف **الحالة الفعلية للمصدر الحالي**.

---

## R1 — سلامة الطابور (`Queue Integrity`)

| المعرّف | معيار القبول | طريقة الاختبار المطلوبة عند التنفيذ | النتيجة المتوقعة | الحالة الحالية |
| --- | --- | --- | --- | --- |
| **AC-R1-01** | استبعاد العناصر `FAILED` التي بلغت `MAX_AUTO_RETRIES` (`5`) داخل استعلام SQL `getActionableItemsOnce()`. | اختبار DAO/Room يدرج `FAILED` بـ `retry_count = 4` و`FAILED` بـ `retry_count = 5` و`PENDING_UPLOAD` و`CONFLICT` و`UPLOADED` و`LOCAL_ONLY` و`UPLOADING`. | يعيد الاستعلام فقط `PENDING_UPLOAD` و`FAILED` بـ `retry_count < 5`. | **`FAIL`** (`AuditAndSyncDao.kt:74-82` بلا شرط `retry_count < :maxRetries`) |
| **AC-R1-02** | عدم حجب العناصر الجديدة بسبب `FAILED` المستنفدة (**حالة القبول: `60 FAILED` مستنفدة + `5 PENDING_UPLOAD` جديدة**). | اختبار DAO + اختبار مستودع (`inMemoryDatabaseBuilder` + Fake `SyncApiClient`). | تُرجع الدالة العناصر الـ `5` `PENDING_UPLOAD` كاملةً، وتُرفع جميعها في دورة واحدة، وتبقى الـ `60` صفاً في `sync_queue` للمراجعة مع `last_error`. | **`FAIL`** *(التحليل النظري يثبت تجويع 100%؛ التنفيذ الفعلي `NOT VERIFIED`)* |
| **AC-R1-03** | عدم إعادة تفعيل الفشل الدائم عن طريق `resetAllFailedForRetry()` أو زر جماعي غير مميّز. | اختبار DAO + اختبار ViewModel/UI مع خليط `FAILED` مؤقت (`retry_count = 2`) ودائم (`retry_count = 5`). | إعادة المحاولة الجماعية الافتراضية تعيد `retry_count < 5` فقط ولا تمس `retry_count >= 5` ولا تمسح `last_error` لها إلا بتأكيد منفصل صريح. | **`FAIL`** (`AuditAndSyncDao.kt:117-127`, `SyncCenterScreen.kt:363-382`) |
| **AC-R1-04** | عدم إعادة تفعيل `FAILED` الدائم يدوياً عبر `resetItemForManualRetry()` دون تنبيه واضح، وعدم تراجع `upload_status` لوسائط لديها `remote_file_ref`. | اختبار UI + اختبار مستودع لصف `FAILED` دائم وصف وسائط يحمل `remote_file_ref`. | تحذير تأكيد واضح للفشل الدائم (على غرار `CONFLICT`) وعدم تغيير `upload_status` إلى `PENDING_UPLOAD` إن وُجد `remote_file_ref`. | **`FAIL`** (`SyncCenterScreen.kt:455-461`, `OfflineFirstSyncRepository.kt:116-122,132-138`) |
| **AC-R1-05** | وضوح الفرق بين `retryable FAILED` و`permanent FAILED` في `SyncQueueSummary` والتقارير والواجهة. | اختبار Unit لـ `SyncQueueSummary`/`summaryMessage` + اختبار واجهة `SyncCenterScreen`. | عدّاد وشارة وفلتر واضح يميز العناصر المتوقفة نهائياً عن القابلة للإعادة تلقائياً، وعرض `skippedCount` أو عدد المستنفدة. | **`FAIL`** (`SyncCenterScreen.kt:286-292, 646`) |
| **AC-R1-06** | عدم تكرار الجدولة الفورية بلا نهاية من `SyncWorker` أو `SyncCenterViewModel` بسبب أخطاء دائمة وحدها. | اختبار `WorkManager` (`TestListenableWorkerBuilder`) + اختبار `SyncCenterViewModel` مع استجابة `400`/`404`/`422` فقط. | `SyncWorker` يرجع `Result.success()` و`SyncCenterViewModel` لا يستدعي `SyncScheduler.enqueueImmediateSync()` إذا كان `retryableFailedCount == 0`. | **`FAIL`** (`OfflineFirstSyncRepository.kt:262`, `SyncWorker.kt:42`, `SyncCenterViewModel.kt:110-112`) |

---

## R2 — التحقق المكاني البرمجي (`Spatial Validation — F1`)

| المعرّف | معيار القبول | طريقة الاختبار المطلوبة عند التنفيذ | النتيجة المتوقعة | الحالة الحالية |
| --- | --- | --- | --- | --- |
| **AC-R2-01** | رفض `draft.visitId` غير الموجود في جدول `visits`. | اختبار Room/Repository يستدعي `saveAffectedArea()` بمعرف زيارة عشوائي غير موجود. | يرجع `Result.isFailure` برسالة عربية واضحة، ولا يُدرج أي صف في `affected_areas` أو `audit_log` أو `sync_queue`. | **`FAIL`** (`OfflineFirstSpatialRepository.kt:228-233`) |
| **AC-R2-02** | رفض زيارة موجودة تنتمي إلى مزرعة أخرى (`visit.farmId != draft.farmId`). | اختبار Room/Repository يدرج `Farm A` و`Farm B` و`Visit` تابعة لـ `Farm B` ثم يحفظ `AffectedArea` لـ `Farm A` مع `visitId` من `Farm B`. | يرجع `Result.isFailure` برسالة واضحة ولا يُدرج أي صف. | **`FAIL`** (`OfflineFirstSpatialRepository.kt:228-233`) |
| **AC-R2-03** | قبول زيارة صحيحة تابعة للمزرعة نفسها. | اختبار Room/Repository يحفظ `AffectedArea` لـ `Farm A` مع `visitId` تابع لـ `Farm A`. | يرجع `Result.isSuccess` وتُحفظ `affected_areas` و`audit_log` و`sync_queue` ذرياً. | **`NOT VERIFIED`** *(يعمل نظرياً لكن لم يُشغَّل اختبار لغياب البيئة)* |
| **AC-R2-04** | المحافظة على السلوك الحالي عند كون `draft.visitId == null`. | اختبار Room/Repository يحفظ `AffectedArea` بـ `visitId = null`. | يرجع `Result.isSuccess` ويُحفظ السجل كما هو. | **`NOT VERIFIED`** *(لم يُشغَّل اختبار لغياب البيئة)* |
| **AC-R2-05** | عدم فقد أي بيانات موجودة وعدم تغيير مخطط Room أو نسخته ضمن `R2`. | التحقق من بقاء `@Database(version = 5)` وعدم تعديل `DatabaseMigrations.kt` أو `SpatialEntities.kt`. | `AppDatabase.version == 5` بدون أي ترحيل جديد. | **`PASS`** *(مؤكَّد بالقراءة في الحالة الحالية: `AppDatabase.kt:71`؛ يجب إعادة التحقق بعد تنفيذ `R2`)* |

---

## R3 — تقارير السحب وتصنيف الأخطاء (`Pull Error Reporting & Retry Classification — D1 + E1a`)

| المعرّف | معيار القبول | طريقة الاختبار المطلوبة عند التنفيذ | النتيجة المتوقعة | الحالة الحالية |
| --- | --- | --- | --- | --- |
| **AC-R3-01** | التمييز الصريح في النتائج والتقارير بين الأخطاء المؤقتة (`408`/`429`/`5xx`/شبكة) والدائمة (`400`/`404`/`422`). | اختبار Unit (`SyncPolicyTest`) + `MockWebServer` + `OfflineFirstSyncRepository`. | `retryableFailedCount` منفصل عن `permanentFailedCount` في `SyncRunReport`؛ المؤقت يُعاد والدائم لا يُعاد تلقائياً. | **`FAIL`** (`OfflineFirstSyncRepository.kt:241-280`) |
| **AC-R3-02** | التمييز الدلالي والتوثيقي بين `401` (المصادقة) و`403` (الصلاحيات) و`400/404/422` (التحقق). | مراجعة العقد + اختبار `SyncPolicyTest` لاحقاً عند إقرار `R6`. | فئة مستقلة لـ `401` وفئة مستقلة لـ `403` *(تعديل السلوك الفعلي معلَّق على قرار المصادقة في **R6**)*. | **`BLOCKED`** *(معلَّق على `OD-05` وعقد Backend في `R6`؛ حالياً `SyncPolicyTest.kt:58-59` يثبّتهما كـ `PermanentError`)* |
| **AC-R3-03** | فصل نتيجة Pull عن نتيجة Push في `SyncRunReport` وعدم الإبلاغ عن نجاح كامل عند فشل Pull. | اختبار `MockWebServer` ينجح فيه Push ويفشل Pull بـ `500` أو timeout أو JSON معطوب. | `pullSucceeded == false` مع `pullHttpCode` و`pullErrorMessage`؛ `SyncCenterViewModel` يعرض الخطأ في **`errorMessage`** (وليس `statusMessage`)؛ `SyncWorker` يعيد `Result.retry()` للفشل المؤقت. | **`FAIL`** (`OfflineFirstSyncRepository.kt:338-354`, `SyncWorker.kt:42`, `SyncCenterViewModel.kt:116-117`) |
| **AC-R3-04** | رصد وإبلاغ العناصر الواردة التي تعذّرت معالجتها بسبب غياب `Farm` أو `Visit` محلياً (`droppedOrphanCount`). | اختبار مستودع يرجع `ServerPullResponseDto` بسجل يشير إلى `farmId`/`visitId` مفقود محلياً. | يزيد `droppedOrphanCount` ويُظهر تحذيراً صريحاً في التقرير بدلاً من الإسقاط الصامت. *(أما الحفظ في `pending_server_records` وحماية `cursor` النهائية فمؤجّلان إلى **R5/R7**.)* | **`FAIL`** (`OfflineFirstSyncRepository.kt:298-321`) |
| **AC-R3-05** | احترام ترويسة `Retry-After` (صيغتا delta-seconds وHTTP-date) مع حد سقف آمن للأخطاء `429`/`503`. | اختبار `MockWebServer` + اختبار Unit لدالة تحليل `Retry-After`. | يُقرأ التأخير ويُقيَّد بحد أدنى/أقصى دون انهيار عند قيم غير صالحة، مع الرجوع لـ `computeBackoffMinutes()` عند غيابه. *(تخزين `next_retry_at` الدائم مؤجل إلى **R5**.)* | **`FAIL`** (`SyncApiClient.kt:163-172, 232-241` لا يقرأ `Retry-After`) |
| **AC-R3-06** | عدم حسم تصميم المصادقة أو Cursor أو Pagination داخل `R3`. | مراجعة نطاق التغييرات عند التنفيذ. | لا تغييرات على `API_CONTRACT.md` أو Login/Token أو `ServerPullResponseDto` pagination. | **`BLOCKED`** *(تبقى في `R6`/`R7`)* |

---

## R4 — دورة حياة الوسائط وحماية العامل القديم (`Media Lifecycle — B`)

> **تنبيه:** لا يُمنح `R4` أي موافقة تنفيذية حالياً (`BLOCKED`) حتى تُحسم أعمدة `Claim Ownership` وقرارات `OD-01` و`OD-02`.

| المعرّف | معيار القبول | طريقة الاختبار المطلوبة عند التنفيذ | النتيجة المتوقعة | الحالة الحالية |
| --- | --- | --- | --- | --- |
| **AC-R4-01** | `Atomic Claim` داخل معاملة Room واحدة يشمل `sync_queue` وجدول الوسائط المقابل (`VISIT_PHOTO` / `ATTACHMENT` / `FOLLOWUP_PHOTO`) مع فحص `rowsAffected == 1` للجدولَين والتراجع إن فشل أحدهما. | اختبار Room/Repository يحاكي فشل تحديث جدول الوسائط (مثلاً `is_active = 0` أو `remote_file_ref != null`). | يتراجع `Claim` بالكامل ولا يبقى `sync_queue` في `UPLOADING` دون جدول الوسائط، ولا يحدث طلب شبكة. | **`FAIL` / `BLOCKED`** (`OfflineFirstSyncRepository.kt:176-182` يحدّث `sync_queue` فقط خارج معاملة) |
| **AC-R4-02** | `Claim Ownership` (`claim_token` / `claim_generation`) دائم على السجل ومربوط بعملية الحجز الحالية (ليس مجرد `UPLOADING`). | اختبار تزامن يحجز فيه عامل `W1`، ثم تُبطل الاستعادة ملكيته ويحجز `W2`، ثم تعود استجابة `W1` المتأخرة. | تُرفض استجابة `W1` (`rowsAffected == 0`) وتبقى نتيجة/حجز `W2` سليمة دون مساس. | **`BLOCKED`** *(غير موجود بالمصدر + يتطلب أعمدة Room جديدة / قرار مخطط `v5 → v6`)* |
| **AC-R4-03** | `Conditional Success Commit` يحدّث الأعمدة الضرورية فقط ويطابق `claim_token` و`claim_generation` و`UPLOADING` ويحفظ `remote_file_ref` موجوداً ولا يلمس `is_active` ولا يقبل نصاً فارغاً `""`. | اختبار Repository يرجع نجاحاً مع `remoteRef = null` أو `""` ومع `is_active` مبدّل أثناء الشبكة ومع عامل قديم. | لا يمسح `remote_file_ref`، ولا يعيد `is_active` إلى `true`، ويرفض العامل القديم. | **`FAIL`** (`OfflineFirstSyncRepository.kt:478-522` يستخدم `copy(...)` بلا ملكية) |
| **AC-R4-04** | `Conditional Failure Commit` يمنع العامل القديم من تحويل رفع أحدث إلى `FAILED` أو زيادة `retry_count` أو إزالة `remote_file_ref`. | اختبار تزامن يكمل فيه `W2` الرفع (`UPLOADED` + `remoteRef`) ثم يفشل `W1` متأخراً. | يظل السجل `UPLOADED` ويبقى `remote_file_ref` و`retry_count` دون تغيير. | **`FAIL`** (`VisitDao.kt:132-133`, `ReviewDao.kt:99-100`, `TreatmentDao.kt:94-95`, `AuditAndSyncDao.kt:87-103`) |
| **AC-R4-05** | `Stale UPLOADING Recovery` يبطل `claim_token` القديم ويزيد `claim_generation` ولا يعتمد على `updated_at + timeout` وحده. | اختبار بمحاكاة `process death` ووجود صف `UPLOADING` قديم + عودة استجابة متأخرة بعد الاستعادة. | يُستعاد الصف إلى `PENDING_UPLOAD` بـ `generation + 1` ونفس `queue_id`؛ وتُرفض الاستجابة القديمة. | **`BLOCKED`** *(لا توجد آلية استرداد ولا أعمدة ملكية؛ واستخدام `Idempotency-Key` خادمي معلَّق على `R8`)* |
| **AC-R4-06** | `Mutex` في `OfflineFirstSyncRepository` + توحيد منع التداخل بين `periodic` و`immediate` `SyncWorker` و`runSyncNow()`. | اختبار Coroutines (`async` + `async`) يشغل دورتي `runSyncOnce()` بالتوازي داخل العملية نفسها. | دورة واحدة فقط تعالج الطابور في الوقت نفسه. | **`FAIL`** *(لا يوجد `Mutex`؛ و`SyncScheduler` يستخدم اسمي `UniqueWork` مختلفَين)* |
| **AC-R4-07** | `Guarded Local Deletion` في `deleteLocalPhotoBeforeUpload()`: التحقق والتحديث الشرطي (`rowsAffected == 1`) وإلغاء `sync_queue` داخل معاملة واحدة، ولا يُستدعى `deleteFileSafely()` إلا بعد التزام المعاملة بنجاح. | اختبار تزامن يبدأ `UPLOADING` أو ينهي `UPLOADED` أثناء محاولة الحذف + التحقق من بقاء الملفات الفيزيائية على القرص عند الرفض. | تُرفض العملية وتبقى الملفات الأصلية والمضغوطة و`remote_file_ref` سليمة تماماً. | **`FAIL`** (`OfflineFirstVisitRepository.kt:386-435` يقرأ/يفحص خارج المعاملة ويكتب `copy(...)` ويحذف الملفين دون شرط) |
| **AC-R4-08** | `RETAKE_PHOTO` أثناء `PENDING_UPLOAD` يلتزم بسياسة معتمدة من المالك (`cancel` مقابل `archive upload`) ولا يرفع صورة غير نشطة دون قرار موثق. | اختبار Repository + `SyncWorker` بعد التقاط بديل لصورة لم تُرفع بعد. | يتبع القرار الموثّق `OD-01`/`OD-02` بدقة، ولا تُرفع صورة غير نشطة بصمت. | **`BLOCKED`** *(بانتظار `OD-01` و`OD-02`؛ حالياً تُرفع رغم `is_active = 0`)* |
| **AC-R4-09** | `RETAKE_PHOTO` أثناء `UPLOADING` لا يسمح للعامل القديم بإعادة تفعيل السابقة أو الكتابة فوق بيانات الجديدة أو إفساد `remote_file_ref`. | اختبار تزامن بين `RETAKE_PHOTO` وعملية رفع نشطة لنفس `slotType`. | السابقة تصبح `is_active = 0` دون مساس ببيانات الجديدة أو `remote_file_ref` الخاصة بالسابقة. | **`BLOCKED`** *(بانتظار `Claim Ownership` و`Conditional Commit`)* |
| **AC-R4-10** | `RETAKE_PHOTO` بعد نجاح الرفع (`UPLOADED` + `remote_file_ref`): تبقى السابقة مؤرشفةً بمرجعها المركزي وملفها المحلي، وتُضاف الجديدة كسجل مستقل وصف طابور مستقل. | اختبار Room/Repository. | السابقة `is_active = 0`, `upload_status = UPLOADED`, `remote_file_ref` محفوظ، الجديدة `is_active = 1`, `PENDING_UPLOAD`. | **`NOT VERIFIED`** *(متوافق منطقياً مع الكود داخل معاملة واحدة لكن يحتاج `UPDATE` عمودياً ضيقاً وحماية من العامل القديم + اختبار تشغيلي)* |
| **AC-R4-11** | تغطية جميع أنواع الوسائط الثلاثة (`VISIT_PHOTO`, `ATTACHMENT`, `FOLLOWUP_PHOTO`) دون افتراض وجود `is_active` في `attachments` أو `followup_photos`. | اختبار مستقل لكل نوع من الأنواع الثلاثة. | جميع الضمانات (Claim/Ownership/Commit/Stale Recovery) تعمل على الثلاثة. | **`BLOCKED`** *(مرتبط بـ `AC-R4-01`..`AC-R4-05`)* |
| **AC-R4-12** | عدم حذف أي ملف دائم من مسارات التنظيف المؤقتة (`clearTempPreviewCache`, `CameraXCaptureDialog`). | فحص الكود + اختبار ملفات يتحقق من عدم المساس بمجلدات `filesDir`. | تُحذف ملفات `cacheDir/camera_previews/` فقط. | **`PASS`** *(مؤكَّد بقراءة المصدر فقط: `PhotoStorageManager.kt:74,114,166,249-258`, `CameraXCaptureDialog.kt:105,253,307` — التحقق التشغيلي `NOT VERIFIED`)* |

---

## ملخص أعداد معايير القبول (الحالة الفعلية اليوم)

- **`PASS` (تحقق مصدري فقط — ليس اختبار تشغيل):** `2` (`AC-R2-05`, `AC-R4-12`)
- **`FAIL` (عيب مؤكد في المصدر الحالي):** `16` (`AC-R1-01`..`06`, `AC-R2-01`..`02`, `AC-R3-01`, `AC-R3-03`..`05`, `AC-R4-03`, `AC-R4-04`, `AC-R4-06`, `AC-R4-07`) — *ملاحظة: `AC-R4-01` محسوب ضمن `BLOCKED` أدناه لأن حله مرتبط أيضاً بالملكية.*
- **`NOT VERIFIED` (غياب بيئة تشغيل الاختبار):** `3` (`AC-R2-03`, `AC-R2-04`, `AC-R4-10`)
- **`BLOCKED` (قرار مالك / عقد Backend / مخطط Room):** `8` (`AC-R3-02`, `AC-R3-06`, `AC-R4-01`, `AC-R4-02`, `AC-R4-05`, `AC-R4-08`, `AC-R4-09`, `AC-R4-11`)

*(المجموع: `29` معياراً؛ لم يُشغَّل أي اختبار فعلي في هذه المرحلة.)*
