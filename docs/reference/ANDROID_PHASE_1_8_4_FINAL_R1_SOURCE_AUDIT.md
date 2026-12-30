# Android Phase 1.8.4 — Final R1 Source Audit and GitHub CI Evidence Reconciliation

**التاريخ:** 2026-12-29  
**الوضع:** تدقيق مصدري صارم للقراءة فقط (STRICT READ-ONLY AUDIT)  
**المشروع:** App-Agri-tech — تطبيق المندوب الزراعي للإنذار المبكر عن أمراض البطاطس في السودان (`sd.potato.ews.fieldapp`، `versionName = "0.6.0-phase6"`، `versionCode = 6`)  
**البيئة:** مساحة عمل Android المستقلة داخل Google AI Studio (ليست مستودع Git ولا يوجد اتصال بـ GitHub)

---

## 1. الملخص التنفيذي (Executive Summary)

أُجري تدقيق مصدري مباشر وشامل للمحاور الأربعة لمرحلة **R1** (`R1-A` إلى `R1-D`)، ومراجعة حدود التزامن والتكامل، وتصنيف جميع ملفات الاختبار (`14` ملفاً / `60` اختبار `@Test`)، وفحص إعدادات Room والمخططات (`schemas`)، ومقارنة نتائج الفحص المحلي بتقرير GitHub Actions الخارجي المقدم من مالك المشروع (`Workflow Run 52680826541`، الفرع `main`، الالتزام `4649b91f434b`).

- **الحكم النهائي:** **`CONDITIONAL PASS — SOURCE AND CI VERIFIED, LIMITED INTEGRATION COVERAGE`**
- إصلاحات R1 الجوهرية من المراحل `1.8.3` حتى `1.8.3.4` موجودة ومتسقة في المصدر الحالي، وتقرير GitHub Actions الخارجي يؤكد نجاح `testDebugUnitTest` (`60/60 PASSED`) و`lintDebug` وبناء Debug/Release (`unsigned`).
- **لا توجد عيوب R1 جوهرية مفتوحة مانعة في منطق الطابور أو إعادة المحاولة أو حماية `remote_file_ref`،** لكن التغطية الاختبارية المحلية مقتصرة على اختبارات **`Pure JVM`** فقط، ولا توجد اختبارات فعلية لـ DAO/SQLite أو Room Migrations أو Repository Integration أو WorkManager أو Android Instrumentation، كما رُصدت مخاطر/فجوات مؤجلة موثّقة بوضوح أدناه (أبرزها `runCatching` العاري في `SyncWorker.kt:30` و`HttpSyncApiClient`، وتحديث `deleteLocalPhotoBeforeUpload` خارج المعاملة في `OfflineFirstVisitRepository.kt:394-409`، وغياب مجلد `android/app/schemas/` محلياً).

---

## 2. ملفات المصدر والإعدادات والتقارير التي فُحصت فعلياً

### ملفات المصدر والإعدادات
- `android/app/build.gradle.kts` (الإعدادات: `applicationId`, `versionCode`, `versionName`, `compileSdk`, `targetSdk`, `minSdk`, `ksp room.schemaLocation`, `dependencies`)
- `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/AppDatabase.kt` (كامل الملف — 120 سطراً)
- `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/DatabaseMigrations.kt` (`MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`, `MIGRATION_4_5`)
- `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/dao/AuditAndSyncDao.kt` (كامل الملف — 164 سطراً)
- `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/dao/VisitDao.kt` (دالة `updateUploadStatus` و`updatePhoto` و`updateSyncStatus`)
- `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/dao/ReviewDao.kt` (دالة `updateUploadStatus` و`updateAttachment` و`updateRequest` و`updateSyncStatus`)
- `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/dao/TreatmentDao.kt` (دالة `updateUploadStatus` و`updatePhoto` و`updateSyncStatus`)
- `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/dao/FarmDao.kt` و`SpatialDao.kt` (توقيعات `updateSyncStatus`)
- `android/app/src/main/java/sd/potato/ews/fieldapp/domain/model/SyncModels.kt` (كامل سياسات `SyncPolicy` و`RetryQueueItemResult` و`BulkRetryResult` و`runCatchingPreservingCancellation` و`SyncQueueFilters`)
- `android/app/src/main/java/sd/potato/ews/fieldapp/domain/repository/SyncRepository.kt` (كامل الملف — 29 سطراً)
- `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/OfflineFirstSyncRepository.kt` (كامل الملف — 746 سطراً)
- `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/SyncWorker.kt` (كامل الملف — 94 سطراً)
- `android/app/src/main/java/sd/potato/ews/fieldapp/data/remote/SyncApiClient.kt` (`HttpSyncApiClient`: الأسطر 150–260 وفحص جميع مواقع `runCatching`)
- `android/app/src/main/java/sd/potato/ews/fieldapp/ui/viewmodel/SyncCenterViewModel.kt` (كامل الملف — 247 سطراً)
- `android/app/src/main/java/sd/potato/ews/fieldapp/data/repository/OfflineFirstVisitRepository.kt` (الأسطر 315–420 — فحص `updatePhoto`/`copy`)
- `android/app/src/main/java/sd/potato/ews/fieldapp/data/repository/OfflineFirstReviewRepository.kt` (الأسطر 95–135 — فحص `updateRequest`/`copy`)

### ملفات الاختبار (14 ملفاً، 60 اختبار `@Test`)
- فحص كامل: `QueueIntegrityR1Test.kt` (`11` اختباراً)، `SyncPolicyTest.kt` (`7` اختبارات).
- حصر عددي وفحص أنماط تكامل عبر `android/app/src/test/java/sd/potato/ews/fieldapp/`:
  `CsvAndFilterTest.kt` (`7`)، `DueFollowUpPolicyTest.kt` (`4`)، `ExpertReviewContractTest.kt` (`5`)، `FarmEntityMapperTest.kt` (`2`)، `FarmGeoJsonExporterTest.kt` (`2`)، `FarmValidatorTest.kt` (`3`)، `GeoJsonCodecTest.kt` (`4`)، `NumericInputNormalizerTest.kt` (`2`)، `SpatialContractTest.kt` (`3`)، `TreatmentRulesTest.kt` (`4`)، `UuidGeneratorTest.kt` (`3`)، `VisitRulesTest.kt` (`3`).
- فحص وجود مجلدات: `android/app/src/androidTest/` (**غير موجود**)، `android/app/schemas/` (**غير موجود**).

### تقارير المراحل السابقة المراجَعة
- `docs/reference/ANDROID_PHASE_1_8_3_COMPLETION_REPORT.md`
- `docs/reference/ANDROID_PHASE_1_8_3_1_COMPLETION_REPORT.md`
- `docs/reference/ANDROID_PHASE_1_8_3_2_COMPLETION_REPORT.md`
- `docs/reference/ANDROID_PHASE_1_8_3_3_COMPLETION_REPORT.md`
- `docs/reference/ANDROID_PHASE_1_8_3_4_COMPLETION_REPORT.md`

---

## 3. نتائج التحقق المصدري للمحاور (R1-A إلى R1-D)

### R1-A — منع تجويع الطابور (Queue Starvation)
فُحص SQL الفعلي في `AuditAndSyncDao.kt:74-102`:
```sql
SELECT * FROM sync_queue
WHERE sync_status = 'PENDING_UPLOAD'
   OR (sync_status = 'FAILED' AND retry_count < :maxRetries)
ORDER BY created_at ASC
LIMIT :limit
```
1. **استرجاع `PENDING_UPLOAD`:** نعم — مشمولة صراحةً دون قيد على `retry_count`.
2. **استرجاع `FAILED` فقط عندما `retry_count < maxRetries`:** نعم — مقترنة بأقواس منطقية صحيحة مع `AND retry_count < :maxRetries`. يستدعيها `OfflineFirstSyncRepository.runSyncOnce()` (`:222-225`) بـ `limit = 50` و`maxRetries = SyncPolicy.MAX_AUTO_RETRIES` (`5`).
3. **احتلال السجلات المستنفدة (`retry_count >= 5`) لأول 50 نتيجة:** **لا** وفق SQL؛ تُستبعد قبل `ORDER BY`/`LIMIT`.
4. **حرمان السجلات الجديدة:** **لا** وفق SQL؛ لا تزاحم السجلات المستنفدة العناصر `PENDING_UPLOAD` أو `FAILED` القابلة للإعادة.
5. **انفصال `RETRYABLE_FAILED` و`PERMANENTLY_FAILED`:** نعم (`SyncModels.kt:162-168, 261-266`)؛ الأولى تشترط `FAILED && retryCount < 5` والثانية تشترط `FAILED && retryCount >= 5`.
6. **اتحادهما يساوي `FAILED`:** نعم — لكل قيمة عددية صحيحة لـ `retryCount` يكون العنصر `FAILED` إما `< 5` أو `>= 5` ولا يمكن أن ينتمي للفئتين معاً.
7. **شروط أو فلاتر أخرى تغير السلوك:** داخل `runSyncOnce()` (`:227-230`) يوجد فحص إضافي `SyncPolicy.shouldAutoRetry(item.syncStatus, item.retryCount)` متسق مع SQL؛ وفي `AuditAndSyncDao.kt:85-99` تستخدم `observePermanentlyFailedCount` و`getRetryableFailedItemsOnce` نفس الحد `:maxRetries`. ما تزال الدالة غير المقيدة `getFailedItemsOnce()` موجودة في `AuditAndSyncDao.kt:101-102` لكنها **غير مستدعاة** في أي مكان داخل `android/app/src/`.

- **حالة سيناريو (60 سجل `FAILED` مستنفد + 5 سجلات `PENDING_UPLOAD`):** **غير مثبت باختبار قاعدة بيانات.** لا يوجد أي اختبار DAO/SQLite ينفذ هذا السيناريو فعلياً؛ ما يوجد في `QueueIntegrityR1Test.kt:68-84` هو اختبار `Pure JVM` لحسابات `SyncQueueSummary` فقط.

### R1-B — نتائج إعادة المحاولة والرسائل (Retry Outcomes)
تُتبع المسار كاملاً: `SyncCenterViewModel` ← `SyncRepository` ← `OfflineFirstSyncRepository` ← `SyncQueueDao` / DAOs الكيانات المرتبطة.

1. **مطابقة `RetryQueueItemResult` لما حدث فعلياً:** نعم (`OfflineFirstSyncRepository.kt:119-158`).
2. **التفريق بين الحالات الخمس:** نعم — يميز بوضوح بين `Requeued(linkedEntityUpdate)` و`NotFound` و`NotEligible` و`ConfirmationRequired` و`ConcurrentModification` (`updatedRows != 1` داخل `database.withTransaction`).
3. **رسالة النجاح عند إعادة المحاولة فعلياً فقط:** نعم (`SyncCenterViewModel.kt:162-213`) — لا يُضبط `statusMessage` إلا في فرع `RetryQueueItemResult.Requeued`؛ وجميع الفروع الأربعة الأخرى (و`.onFailure`) تضبط `statusMessage = null` وتعرض `errorMessage`.
4. **إعادة الأعداد الحقيقية من `retryAllFailedItemsDetailed()`:** نعم (`OfflineFirstSyncRepository.kt:164-193`) — `requeuedCount` يساوي `updatedCount` الفعلي العائد من `syncQueueDao.resetRetryableFailedForRetry(maxRetries, now)` داخل `withTransaction` (و`retryAllFailedItems()` يفوّض إليها ويعيد `requeuedCount`).
5. **فصل السجلات المحمية والمفقودة وغير المتحقق منها:** نعم — يستخدم `LinkedEntityUpdateCounts` لفصل `guardedMediaCount` و`missingLinkedCount` و`unverifiedLinkedCount`، ويعرضها `SyncPolicy.formatBulkRetryMessage()` (`SyncModels.kt:210-227`).
6. **إهمال أي نتيجة لتحديث كيان مرتبط:** لم تُهمل نتيجة أي استدعاء؛ كل فرع في `updateLinkedEntitySyncStatus()` (`:533-683`) يرجع `LinkedEntityUpdateOutcome` وتُجمع في `retryQueueItem()` و`retryAllFailedItemsDetailed()` و`runSyncOnce()` (بما في ذلك فرع `Success` عند `:261`). **ملاحظة:** الكيانات `FARM_BOUNDARY` و`AFFECTED_AREA` و`VISIT_SYMPTOM` (`:549-568`) ما تزال ترجع `UNVERIFIED_NON_MEDIA` لأن `updateSyncStatus` في `SpatialDao`/`VisitDao` لا ترجع عدد الصفوف المتأثرة (مع إبلاغ المستخدم بذلك صراحةً في نص الرسالة).
7. **إمكانية ظهور رسالة توحي بنجاح عملية لم تحدث:** في `retryItem()` و`retryAllFailed()` **لا** (عند `requeuedCount <= 0` تُعرض رسالة "لم يُعد أي عنصر...").

### R1-C — حماية المرجع البعيد للوسائط (`remote_file_ref`)
فُحصت الأنواع الثلاثة (`VISIT_PHOTO`، `ATTACHMENT`، `FOLLOWUP_PHOTO`) عبر `SyncModels.kt` و`HttpSyncApiClient` (`SyncApiClient.kt`) و`OfflineFirstSyncRepository.kt` و`VisitDao.kt` و`ReviewDao.kt` و`TreatmentDao.kt`.

1. **رفض `null`:** نعم (`normalizeRemoteRef(null) == null`).
2. **رفض `""` (blank):** نعم (`takeIf { it.isNotEmpty() }`).
3. **رفض المسافات فقط (whitespace):** نعم (`trim().takeIf { it.isNotEmpty() }`).
4. **إزالة المسافات المحيطة من المرجع الصحيح:** نعم (`rawRef?.trim()`).
5. **الحفاظ على `remote_file_ref` الصحيح الموجود:** نعم — `resolveRemoteFileRef(existingRef, incomingRef)` (`SyncModels.kt:188-192`) يعيد `cleanExisting` إذا كان `cleanIncoming == null`.
6. **منع استبدال المرجع الصحيح بقيمة فارغة:** نعم — `HttpSyncApiClient.pushEntity()` (`:171`) و`HttpSyncApiClient.uploadMediaFile()` (`:242`) يستدعيان `SyncPolicy.normalizeRemoteRef(parsed?.remoteRef)`، ومسار `UPLOADED` في `OfflineFirstSyncRepository.kt:592-595, 616-619, 640-643` يستخدم `SyncPolicy.resolveRemoteFileRef()`.
7. **منع تخفيض حالة `UPLOADED`:** نعم في مسار إعادة المحاولة/الفشل/التعارض عبر حارس SQL.
8. **صحة شروط SQL guards:** متطابقة وصحيحة منطقياً في `VisitDao.kt:132-140` و`ReviewDao.kt:99-107` و`TreatmentDao.kt:94-102`:
   ```sql
   AND NOT (upload_status = 'UPLOADED' AND remote_file_ref IS NOT NULL AND TRIM(remote_file_ref) != '')
   ```
   (في SQLite ثلاثي القيم: إذا كان `remote_file_ref` قيمة `NULL` أو فارغاً/مسافات يصبح الشرط الداخلي غير متحقق، فلا تُحجب إعادة التحديث؛ وإذا كان `UPLOADED` ومع مرجع غير فارغ تُحجب إعادة التحديث ويعود `0` صفوف متأثرة).
9. **فحص جميع مسارات تحديث حالة الوسائط / Entity-copy updates:**
   - **داخل `OfflineFirstSyncRepository.kt`:** مسارات `UPLOADED` للأنواع الثلاثة تنفذ `get*ByIdOnce()` ثم `.copy()` ثم `updatePhoto`/`updateAttachment` داخل `database.withTransaction` (`:586-599, 610-623, 634-647`)؛ أما مسارات غير `UPLOADED` فتستخدم `updateUploadStatus()` المحروس (`:601, 625, 649`).
   - **خارج `OfflineFirstSyncRepository.kt` (مهم):**
     - `OfflineFirstVisitRepository.kt:328-336` (إعادة التقاط صورة): `getActivePhotoForSlotOnce()` + `updatePhoto(previousActive.copy(isActive = false, ...))` **داخل** `database.withTransaction`.
     - `OfflineFirstVisitRepository.kt:394-409` (`deleteLocalPhotoBeforeUpload`): **`target = photoDao.getPhotoByIdOnce(photoId)` وفحص `VisitRules.canDeleteLocalPhoto(...)` يقعان خارج `database.withTransaction`!** بينما `photoDao.updatePhoto(target.copy(isActive = false, ...))` يقع داخلها. إذا رفع خيط المزامنة الصورة بين السطر 394 والسطر 403، قد يكتب `.copy()` حالة قديمة فوق `UPLOADED`/`remoteFileRef` الأحدث. (مخاطرة تزامن مؤجلة ضمن **R4**، موثقة دون تعديل.)
     - `OfflineFirstReviewRepository.kt:101-129`: `updateRequest(existing.copy(...))` و`updateVisit(linkedVisit.copy(...))` داخل `database.withTransaction`.

### R1-D — سلامة الإلغاء (`CancellationException`)
1. **إعادة رمي `CancellationException` في `runCatchingPreservingCancellation()`:** نعم (`SyncModels.kt:97-105`) — كتلة `catch (ce: CancellationException) { throw ce }` تسبق `catch (err: Throwable)`.
2. **عدم ابتلاع إلغاء Coroutine في `SyncCenterViewModel`:** نعم — جميع المواقع الثلاثة (`:108` `runSyncNow`، `:156` `retryItem`، `:227` `retryAllFailed`) تستخدم `runCatchingPreservingCancellation` ولا يوجد أي `runCatching` عادي في `SyncCenterViewModel.kt`.
3. **بقاء `runCatching` عادي خارج `SyncCenterViewModel` (فجوات مرصودة دون تعديل):**
   - `SyncWorker.kt:30-36`: `runCatching` عارٍ حول `withContext(Dispatchers.IO) { app.container.syncRepository.runSyncOnce() }` قد يبتلع `CancellationException` عند إلغاء WorkManager ويحولها إلى `Result.retry()` (إذا كان `runAttemptCount < 5`) أو `Result.failure()`.
   - `SyncApiClient.kt:147, 210, 260`: دوال الشبكة `suspend` (`pushEntity`, `uploadMediaFile`, `pullExpertReviews`) تستخدم `runCatching` عارياً؛ عند إلغاء الـ coroutine قد تتحول `CancellationException` إلى `RetryableError` أو `Result.failure`. (أما السطران `:165` و`:236` فلتحليل JSON المتزامن فقط.)
   - `OfflineFirstSyncRepository.kt:519` (SHA-256) و`:743` (`parseEnum`): دوال غير معلِّقة (`non-suspend`) لا تعالج استثناءات coroutine.

---

## 4. حدود التكامل والتزامن (Integration & Concurrency Boundaries)

| الطبقة | ما هو محمي حالياً | الحد / المخاطرة غير المحمية |
| :--- | :--- | :--- |
| حماية SQL داخل DAO | استعلام `getActionableItemsOnce`، وحراس `updateUploadStatus` للوسائط الثلاثة، وشروط `WHERE` في `resetRetryableItemForManualRetry` و`resetConfirmedItemForManualRetry` و`resetRetryableFailedForRetry`. | `updateQueueItemStatus()` (`AuditAndSyncDao.kt:104-120`) غير مشروط بـ `AND sync_status = 'UPLOADING'`. |
| حماية Room Transactions | `retryQueueItem()`، `retryAllFailedItemsDetailed()`، وكتل الحفظ بعد الشبكة داخل `runSyncOnce()`. | لا تغطي طلبات HTTP نفسها التي تنفذ خارج المعاملة. |
| نتائج تحديث الصفوف (`affected rows`) | `updateUploadStatus()` للوسائط الثلاثة وعمليات reset في `SyncQueueDao` ترجع `Int`. | `SpatialDao.updateSyncStatus` و`VisitSymptomDao.updateSyncStatus` (وغيرها من الكيانات غير الوسائط) ترجع `Unit`. |
| التزامن بين عمليات Repository | معاملة `database.withTransaction` تمنع التداخل في الكتابة لحظة تنفيذ المعاملة فقط. | `OfflineFirstVisitRepository.deleteLocalPhotoBeforeUpload` (`:394-409`) يقرأ ويفحص خارج المعاملة قبل `.copy()` (مخاطرة مؤجلة ضمن **R4**). |
| التزامن بين `WorkManager` والمزامنة اليدوية | `ExistingWorkPolicy.KEEP` في `SyncScheduler` يمنع جدولة مهمتي خلفية متطابقتين بالاسم نفسه. | لا يوجد mutex مشترك يمنع تداخل `runSyncNow()` اليدوية مع `SyncWorker.doWork()` على نفس صف `sync_queue`؛ وحينها يفتقر `updateQueueItemStatus()` لحارس `UPLOADING`. |
| سلوك Coroutine Cancellation | `SyncCenterViewModel` (`:108, :156, :227`) يعيد طرح `CancellationException`. | `SyncWorker.kt:30` و`HttpSyncApiClient` (`:147, :210, :260`) قد يبتلعان `CancellationException`؛ ولا يوجد اختبار runtime يثبت السلوك. |

---

## 5. تدقيق تغطية الاختبارات (Test Coverage Audit)

> جميع الاختبارات الموجودة محلياً (`60` اختباراً عبر `14` ملفاً تحت `android/app/src/test/`) هي **`Pure JVM`**. لا يوجد `android/app/src/androidTest/`، ولا اعتماديات `robolectric` أو `mockwebserver` أو `work-testing` في `build.gradle.kts:89-96`، ولا توجد أي استخدامات فعلية لـ `inMemoryDatabaseBuilder` أو `MigrationTestHelper` أو `TestListenableWorkerBuilder`.

| الموضوع | اسم الاختبار | نوعه | ماذا يختبر فعلياً؟ | هل ثبت تشغيله في CI؟ |
| :--- | :--- | :--- | :--- | :--- |
| Queue starvation | `QueueIntegrityR1Test.retryBoundary_fourIsRetryableAndFiveIsPermanentlyFailed`، `syncQueueSummary_separatesSixtyPermanentFailuresFromPendingAndRetryable`، `syncQueueFilters_separatesRetryableAndPermanentlyFailedWithoutBreakingLegacyModes`، `SyncPolicyTest.shouldAutoRetry_neverRetriesConflictOrUploadedOrExhaustedItems` | `Pure JVM` | يختبر دوال السياسة والحد `MAX_AUTO_RETRIES = 5` وحسابات `SyncQueueSummary` ومرشحات `SyncQueueFilters` فقط؛ **لا يثبت** استعلام SQL `getActionableItemsOnce` ولا سيناريو `60 FAILED + 5 PENDING_UPLOAD` على SQLite. | إجمالاً فقط (تقرير CI أفاد `60/60 PASSED` عبر `14` ملفاً دون قائمة أسماء فردية) |
| Retry outcomes | `QueueIntegrityR1Test.retryQueueItemResult_distinguishesRequeuedOutcomesAndRejections`، `requiresManualConfirmation_coversConflictAndExhaustedFailureOnly`، `classifyMediaStatusUpdateResult_separatesUpdatedGuardedAndMissingRows` | `Pure JVM` | يختبر تمييز أنواع `RetryQueueItemResult` ودالة تصنيف النتائج ومنطق التأكيد؛ **لا يثبت** منطق `retryQueueItem()` أو عرض رسائل `SyncCenterViewModel`. | إجمالاً فقط (`60/60 PASSED` دون قائمة أسماء فردية) |
| Bulk retry counts | `QueueIntegrityR1Test.formatBulkRetryMessage_reportsZeroCleanAndMixedLinkedOutcomesAccurately` | `Pure JVM` | يختبر صياغة الرسالة العربية لقيم `BulkRetryResult` معطاة مسبقاً؛ **لا يثبت** أن `retryAllFailedItemsDetailed()` يعيد عدد صفوف SQLite الفعلي. | إجمالاً فقط (`60/60 PASSED` دون قائمة أسماء فردية) |
| Remote reference normalization | `QueueIntegrityR1Test.normalizeRemoteRef_rejectsNullBlankAndWhitespaceAndTrimsValid` | `Pure JVM` | يختبر دالة `SyncPolicy.normalizeRemoteRef()` وحدها؛ **لا يثبت** أن `HttpSyncApiClient` يستدعيها في جميع المسارات. | إجمالاً فقط (`60/60 PASSED` دون قائمة أسماء فردية) |
| Remote reference preservation | `QueueIntegrityR1Test.resolveRemoteFileRef_preservesExistingValidRefAgainstInvalidIncomingAcrossMediaTypes` | `Pure JVM` | يختبر `SyncPolicy.resolveRemoteFileRef()` و`VisitRules.canDeleteLocalPhoto()` كدوال نقية؛ **لا يثبت** ربطهما بجداول `visit_photos`/`attachments`/`followup_photos`. | إجمالاً فقط (`60/60 PASSED` دون قائمة أسماء فردية) |
| DAO SQL guards | لا يوجد | `DAO/SQLite` | غير مختبر؛ لا يوجد اختبار يشغّل `AuditAndSyncDao` أو `VisitDao`/`ReviewDao`/`TreatmentDao` على SQLite/Room. | لا (غير موجود) |
| Cancellation | `QueueIntegrityR1Test.runCatchingPreservingCancellation_rethrowsCancellationAndCapturesRegularFailures` | `Pure JVM` | يختبر الدالة المساعدة وحدها فقط؛ **لا يثبت** سلوك `SyncCenterViewModel` أو `SyncWorker` أو `HttpSyncApiClient` عند الإلغاء. | إجمالاً فقط (`60/60 PASSED` دون قائمة أسماء فردية) |
| WorkManager behavior | `QueueIntegrityR1Test.shouldScheduleAutoRetry_isFalseWhenOnlyPermanentFailuresOccurred`، `SyncPolicyTest.computeBackoffMinutes_growsExponentiallyAndCapsAtSixty` | `Pure JVM` (لا يوجد `WorkManager integration`) | يختبر دوال حساب السياسة فقط؛ لا يوجد اختبار `WorkManager integration` أو `TestListenableWorkerBuilder` أو `Android instrumentation`. | لا (غير موجود لاختبار WorkManager فعلي) |
| Repository integration | لا يوجد | `Repository integration` | غير مختبر؛ لا يوجد اختبار يشغّل `OfflineFirstSyncRepository` ضد Room و`MockWebServer` أو fake `SyncApiClient`. | لا (غير موجود) |
| SQLite transaction behavior | لا يوجد | `DAO/SQLite` | غير مختبر؛ لا يوجد اختبار يتحقق من rollback أو atomicity لمعاملات `database.withTransaction`. | لا (غير موجود) |

---

## 6. فحص Room Schema وقاعدة البيانات

1. **إصدار Room الحالي:** `version = 5` (`AppDatabase.kt:71`).
2. **إعداد `exportSchema`:** `exportSchema = true` (`AppDatabase.kt:72`) مع `ksp { arg("room.schemaLocation", "$projectDir/schemas"); arg("room.incremental", "true") }` (`build.gradle.kts:54-57`).
3. **وجود schema للإصدار 5 محلياً:** **لا** — مجلد `android/app/schemas/` غير موجود إطلاقاً في مساحة العمل المحلية.
4. **وجود schemas للإصدارات 1 إلى 4 محلياً:** **لا** — لا توجد أي ملفات JSON للمخططات تحت `android/app/`.
5. **الترحيلات المسجلة (`AppDatabase.kt:107-112`, `DatabaseMigrations.kt`):**
   - `MIGRATION_1_2` (سطر 11)
   - `MIGRATION_2_3` (سطر 79)
   - `MIGRATION_3_4` (سطر 181)
   - `MIGRATION_4_5` (سطر 309)
6. **اختبارات migration فعلية:** **لا توجد** محلياً (`android/app/src/androidTest/` غير موجود، ولا استخدام لـ `MigrationTestHelper` في `android/app/src/test/`).
7. **هل شملت اختبارات CI المعلنة اختبارات migration؟** **غير مذكور / لا يوجد دليل** في تقرير CI المقدم من المالك (ذكر فقط `testDebugUnitTest: 60/60 PASSED` و`Room Version: 5`).

**أثر غياب schemas التاريخية:** لا يعني غياب المخططات محلياً وجود خلل وظيفي تلقائي في الكود، لكنه يمنع تنفيذ اختبارات `MigrationTestHelper` لإثبات سلامة مسارات الترقية `1→2→3→4→5` أو الترقية المستقبلية `5→6` ما لم تُحفظ ملفات JSON المُصدَّرة من بيئة البناء المعتمدة (وعلى الأقل `5.json` قبل أي ترحيل جديد).

---

## 7. مقارنة الأدلة (GitHub Actions vs. Google AI Studio vs. Unverified)

### أ. External GitHub Actions Evidence (تقرير خارجي مقدم من المالك)
| البند | النتيجة المبلّغ عنها |
| :--- | :--- |
| Workflow Run | `52680826541` |
| Branch | `main` |
| Commit | `4649b91f434b` |
| Application ID | `sd.potato.ews.fieldapp` |
| Version | `0.6.0-phase6` |
| Version Code | `6` |
| JDK / Gradle / Android SDK | `17` / `8.9` / `35` |
| `testDebugUnitTest` | `SUCCESS` (`60/60 PASSED` عبر `14` ملف اختبار) |
| `lintDebug` | `SUCCESS` |
| Debug APK / Debug AAB | `BUILT` / `BUILT` |
| Release APK / Release AAB | `BUILT — UNSIGNED` / `BUILT — UNSIGNED` |
| Room Version | `5` |

### ب. Google AI Studio Source Evidence (تحقق محلي مباشر)
- فحص كامل لملفات R1 (`AppDatabase.kt`, `DatabaseMigrations.kt`, `AuditAndSyncDao.kt`, `VisitDao.kt`, `ReviewDao.kt`, `TreatmentDao.kt`, `SyncModels.kt`, `SyncRepository.kt`, `OfflineFirstSyncRepository.kt`, `SyncWorker.kt`, `SyncApiClient.kt`, `SyncCenterViewModel.kt`, ومواضع `updatePhoto`/`updateRequest` في `OfflineFirstVisitRepository.kt` و`OfflineFirstReviewRepository.kt`).
- مطابقة `applicationId = "sd.potato.ews.fieldapp"`, `versionCode = 6`, `versionName = "0.6.0-phase6"`, `compileSdk = 35`, `targetSdk = 35`, `Room version = 5`, `exportSchema = true`, `14` ملف اختبار، `60` تعليق `@Test`.
- رصد غياب `android/app/schemas/` و`android/app/src/androidTest/` واعتماديات `robolectric`/`mockwebserver`/`work-testing`.
- رصد `runCatching` العاري في `SyncWorker.kt:30` و`SyncApiClient.kt:147, 210, 260`، و`deleteLocalPhotoBeforeUpload` خارج المعاملة، و`updateQueueItemStatus()` غير المشروط بـ `UPLOADING`، و`getFailedItemsOnce()` غير المستخدم، و`UNVERIFIED_NON_MEDIA` لثلاثة كيانات.

### ج. Unverified Evidence (ما لا يمكن إثباته)
- تطابق ملفات مساحة عمل Google AI Studio مع الالتزام `4649b91f434b` في GitHub (التطابق في الأعداد `14`/`60` و`version = 5` تطابق عددي فقط وليس إثبات تطابق محتوى الملفات).
- نتائج GitHub Actions لم تُقرأ مباشرةً من GitHub بل من تقرير المالك المرفق.
- القائمة الاسمية لكل اختبار شُغّل في `testDebugUnitTest` في CI.
- سلوك SQLite الفعلي لـ `getActionableItemsOnce()` (خاصة سيناريو `60 FAILED + 5 PENDING_UPLOAD`) وحراس `updateUploadStatus()` ومعاملات Room.
- سلوك `WorkManager` وإلغاء `Coroutine` والتكامل مع خادم HTTP حقيقي أو `MockWebServer` في وقت التشغيل.
- صحة تنفيذ ترحيلات قاعدة البيانات `1→5` فعلياً على جهاز/محاكي.
- توقيع حزم Release (التقرير يوضح أنها `UNSIGNED`).

---

## 8. العيوب المثبتة، والفجوات غير المثبتة، والمخاطر المؤجلة

### العيوب المثبتة في نطاق R1
- **لا توجد عيوب R1 جوهرية مفتوحة** في SQL الطابور أو منطق `retryQueueItem()`/`retryAllFailedItemsDetailed()` أو حماية `remote_file_ref` أو `SyncCenterViewModel`.
- **عيوب/نواقص صغيرة متبقية:**
  1. `SyncWorker.kt:30-36` يستخدم `runCatching` عارياً بدلاً من `runCatchingPreservingCancellation`.
  2. `SyncApiClient.kt:147, 210, 260` يستخدم `runCatching` عارياً داخل دوال شبكة `suspend`.
  3. `AuditAndSyncDao.kt:101-102` يحتوي دالة غير مقيدة غير مستخدمة (`getFailedItemsOnce()`).
  4. `FARM_BOUNDARY` و`AFFECTED_AREA` و`VISIT_SYMPTOM` ترجع `UNVERIFIED_NON_MEDIA` لعدم إرجاع دوال DAO عدد الصفوف المتأثرة.

### الفجوات غير المثبتة (Verification Gaps)
- عدم وجود اختبارات `DAO/SQLite` (خاصة `60 FAILED + 5 PENDING_UPLOAD` وحراس الوسائط الثلاثة).
- عدم وجود اختبارات `Repository integration` أو `SQLite transaction behavior` أو `WorkManager integration` أو `Android instrumentation`.
- عدم وجود `android/app/schemas/` (`1.json`–`5.json`) محلياً لاختبارات الترحيل المستقبلية.
- عدم إمكانية إثبات التطابق الحرفي مع الالتزام `4649b91f434b`.

### المخاطر المؤجلة خارج نطاق R1 (Deferred Risks — لا تنفّذ هنا)
- **تزامن دورة حياة الصور (`R4`):** `OfflineFirstVisitRepository.kt:394-409` (`deleteLocalPhotoBeforeUpload`) يقرأ ويفحص حالة الصورة خارج `database.withTransaction` ثم ينفذ `updatePhoto(target.copy(...))` داخلها.
- **تزامن المزامنة اليدوية والخلفية (`R4`):** `syncQueueDao.updateQueueItemStatus()` غير مشروط بـ `AND sync_status = 'UPLOADING'` ولا يوجد قفل مشترك بين `runSyncNow()` و`SyncWorker`.
- **توقيع الإصدار:** حزم Release في تقرير CI الخارجي غير موقعة (`UNSIGNED`).

---

## 9. الحكم النهائي (Final Verdict)

**`CONDITIONAL PASS — SOURCE AND CI VERIFIED, LIMITED INTEGRATION COVERAGE`**

**سبب الاختيار:** المصدر المراجع يدعم متطلبات R1 الأساسية دون عيوب جوهرية مفتوحة، كما يؤكد تقرير CI الخارجي المقدم من المالك نجاح بناء المشروع واجتياز `lintDebug` و`60/60` من اختبارات الوحدة (`Pure JVM`). ولا يمكن منح `PASS — R1 CLOSED` لأن اختبارات تكامل قاعدة البيانات (DAO/SQLite) والمعاملات وWorkManager والترحيلات غير موجودة، فضلاً عن بقاء `runCatching` عارٍ في `SyncWorker.kt:30` و`SyncApiClient.kt:147, 210, 260` وعدم إثبات التطابق الكامل بين نسخة AI Studio وCommit `4649b91f434b`.
