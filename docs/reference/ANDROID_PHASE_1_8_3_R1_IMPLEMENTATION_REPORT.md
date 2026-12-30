# Android Phase 1.8.3 — تقرير تنفيذ `R1` (`Queue Integrity`)

- **المسار:** `docs/reference/ANDROID_PHASE_1_8_3_R1_IMPLEMENTATION_REPORT.md`
- **النطاق المنفَّذ:** **`R1` فقط — `Queue Integrity`** (`R1-A`, `R1-B`, `R1-C`, `R1-D`).
- **Room version:** **`5`** *(لم يُغيَّر `AppDatabase.kt` أو `DatabaseMigrations.kt` أو أي Entity)*.
- **الحالة:** **تم تعديل الكود المصدري محلياً بنجاح، لكن بوابة التحقق/البناء والاختبار `BLOCKED`** بسبب غياب JDK 17 وGradle Wrapper (`gradlew`/`gradle-wrapper.jar`) وGradle 8.9 وAndroid SDK 35 في مساحة العمل الحالية. لا يُعلَن اكتمال `R1` تشغيلياً قبل تشغيل بوابة التحقق في بيئة بناء مكتملة.

---

## 1. الملفات المعدَّلة فعلياً وسبب كل تعديل

| # | المسار | البند | التغيير المنفَّذ وسببه |
| --- | --- | --- | --- |
| 1 | `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/dao/AuditAndSyncDao.kt` | **R1-A, R1-B** | • تحديث `getActionableItemsOnce(limit: Int, maxRetries: Int)` ليضيف الشرط `WHERE sync_status = 'PENDING_UPLOAD' OR (sync_status = 'FAILED' AND retry_count < :maxRetries)` داخل SQL لمنع `Queue Starvation`.<br>• إضافة `observePermanentlyFailedCount(maxRetries: Int)` و`getRetryableFailedItemsOnce(maxRetries: Int)`.<br>• استبدال الدوال غير المقيَّدة بـ `resetRetryableItemForManualRetry(queueId, maxRetries, updatedAt): Int` و`resetConfirmedItemForManualRetry(queueId, updatedAt): Int` و`resetRetryableFailedForRetry(maxRetries, updatedAt): Int` لمنع إعادة تفعيل الفشل الدائم جماعياً أو صمتاً. |
| 2 | `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/dao/VisitDao.kt` | **R1-C** | • إضافة حارس SQL على `updateUploadStatus`: `AND NOT (upload_status = 'UPLOADED' AND remote_file_ref IS NOT NULL AND TRIM(remote_file_ref) != '')` لمنع تراجع حالة صورة زيارة مرفوعة تحمل مرجعاً مركزياً صالحاً. |
| 3 | `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/dao/ReviewDao.kt` | **R1-C** | • إضافة نفس حارس SQL على `AttachmentDao.updateUploadStatus`. |
| 4 | `android/app/src/main/java/sd/potato/ews/fieldapp/data/local/dao/TreatmentDao.kt` | **R1-C** | • إضافة نفس حارس SQL على `FollowUpPhotoDao.updateUploadStatus`. |
| 5 | `android/app/src/main/java/sd/potato/ews/fieldapp/domain/model/SyncModels.kt` | **R1-B, R1-D** | • إضافة `permanentlyFailedCount: Int = 0` والخصائص المحسوبة `retryableFailedCount` وتحديث `totalActionable` في `SyncQueueSummary`.<br>• إضافة **حقل واحد افتراضي فقط** `permanentFailedCount: Int = 0` إلى `SyncRunReport` لدعم `R1-D` دون تنفيذ تصميم `R3` الخاص بـ Pull أو `Retry-After`.<br>• إضافة دوال `SyncPolicy` النقية: `isPermanentlyFailed`، `isRetryableFailure`، `requiresManualConfirmationBeforeRetry`، و`shouldScheduleAutoRetry`. |
| 6 | `android/app/src/main/java/sd/potato/ews/fieldapp/domain/repository/SyncRepository.kt` | **R1-B** | • إضافة `confirmPermanentOrConflict: Boolean = false` إلى `retryQueueItem()` لمنع أي مستدعٍ من إعادة تفعيل فشل دائم أو تعارض دون تأكيد صريح. |
| 7 | `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/OfflineFirstSyncRepository.kt` | **R1-A, R1-B, R1-D** | • دمج `observePermanentlyFailedCount` داخل `observeQueueSummary()`.<br>• تمرير `limit = 50, maxRetries = SyncPolicy.MAX_AUTO_RETRIES` إلى `getActionableItemsOnce()`.<br>• تقييد `retryQueueItem()` بالتحقق من التأكيد الصريح وفحص `updatedRows == 1`، وتقييد `retryAllFailedItems()` بـ `getRetryableFailedItemsOnce` و`resetRetryableFailedForRetry`.<br>• حساب `permanentFailed` عند `PermanentError` وتمريره في `SyncRunReport` وإظهاره في `summaryMessage`. |
| 8 | `android/app/src/main/java/sd/potato/ews/fieldapp/data/sync/SyncWorker.kt` | **R1-D** | • استخدام `SyncPolicy.shouldScheduleAutoRetry(report.failedCount, report.permanentFailedCount)` بدلاً من `report.failedCount > 0` لتجنّب `Result.retry()` عند الأخطاء الدائمة وحدها. |
| 9 | `android/app/src/main/java/sd/potato/ews/fieldapp/ui/viewmodel/SyncCenterViewModel.kt` | **R1-B, R1-D** | • استخدام `SyncPolicy.shouldScheduleAutoRetry(...)` قبل استدعاء `SyncScheduler.enqueueImmediateSync()`.<br>• تمرير `confirmPermanentOrConflict` في `retryItem()`.<br>• تقييد `retryAllFailed()` بـ `retryableFailedCount` مع رسالة حالة واضحة إذا لم توجد عناصر قابلة للإعادة الجماعية. |
| 10 | `android/app/src/main/java/sd/potato/ews/fieldapp/ui/screens/SyncCenterScreen.kt` | **R1-B** | • إظهار عدد العناصر المتوقفة نهائياً داخل بطاقة `"فشلت"` وتنبيه واضح تحت الزر.<br>• قصر زر إعادة المحاولة الجماعية على `retryableFailedCount`.<br>• تمييز بطاقة العنصر المتوقف نهائياً (`"متوقف نهائياً"` + زر `"مراجعة وإعادة المحاولة"`) وإضافة نافذة تأكيد `AlertDialog` صريحة قبل إعادة المحاولة اليدوية. |
| 11 | `android/app/src/main/java/sd/potato/ews/fieldapp/ui/navigation/AppNavigation.kt` | **R1-B** | • تحديث استدعاء `onRetryItem` (سطر واحد) لتمرير `(queueId, confirmPermanentOrConflict)`. |
| 12 | `android/app/src/test/java/sd/potato/ews/fieldapp/QueueIntegrityR1Test.kt` *(جديد)* | **R1** | • إضافة 4 اختبارات Unit نقية (JVM) لقواعد `SyncPolicy` و`SyncQueueSummary` وحدود `retry_count = 4/5`. |

---

## 2. ما لم يُعدَّل (الالتزام بالحدود)

- **`AppDatabase.kt` (`version = 5`)** و`DatabaseMigrations.kt` وجميع `*Entity.kt`: **لم تُعدَّل**.
- **`OfflineFirstSpatialRepository.kt` (`R2`)**: **لم يُعدَّل**.
- **`SyncApiClient.kt` وPull reporting و`Retry-After` (`R3`)**: **لم تُعدَّل**.
- **`OfflineFirstVisitRepository.kt` و`Atomic Claim`/`Claim Ownership`/`Mutex`/`Stale Recovery` (`R4`)**: **لم تُعدَّل**.
- **`R5`–`R8` وGradle وManifest و`API_CONTRACT.md` وتقارير المراحل السابقة**: **لم تُعدَّل**.
- **Backend وDashboard**: **لم تُعدَّل**.
- **إزالة المراجع القديمة:** فحص `grep` لـ `resetAllFailedForRetry` و`resetItemForManualRetry` داخل `android/app/src/` أعاد **`NONE`**.

---

## 3. ملاحظة حدودية دقيقة لـ `R1-B` و`R1-C` و`R4`

- استُخدم `WHERE ... NOT (upload_status = 'UPLOADED' AND remote_file_ref IS NOT NULL AND TRIM(remote_file_ref) != '')` في `updateUploadStatus()` لحماية الحالات المرفوعة فعلياً ضمن `R1-C`، دون أي محاولة لتطبيق `Claim Ownership` أو `Atomic Claim` أو `Stale Recovery` (محجوبة ضمن `R4`).
- لا تزال `SyncPolicy.classifyHttpStatus` تصنّف `401`/`403` كـ `PermanentError` (مؤجَّل إلى `R6`).
- ما يزال فحص DAO/SQL الفعلي على SQLite/Room غير مشغَّل بانتظار توفر بيئة البناء والاختبار.
