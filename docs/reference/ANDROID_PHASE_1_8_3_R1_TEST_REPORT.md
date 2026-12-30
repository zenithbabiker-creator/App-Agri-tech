# Android Phase 1.8.3 — تقرير اختبارات `R1` (`Queue Integrity`)

- **المسار:** `docs/reference/ANDROID_PHASE_1_8_3_R1_TEST_REPORT.md`
- **الوضع:** تم إضافة اختبارات Unit نقية فقط (دون تعديل Gradle أو تثبيت أدوات).
- **إقرار صريح:** **لم يُشغَّل أي اختبار أو أمر بناء في هذه المرحلة** لغياب الأدوات المطلوبة في مساحة العمل الحالية.

---

## 1. فحص بيئة البناء والاختبار (قبل/أثناء التنفيذ)

| الأداة / المتطلب | الحالة الفعلية |
| --- | --- |
| `java` / `javac` (JDK 17) | **`MISSING`** |
| `android/gradlew`, `gradlew.bat`, `gradle-wrapper.jar` | **`MISSING`** *(يوجد `gradle-wrapper.properties` فقط لـ `8.9`)* |
| `gradle` (`8.9`) | **`MISSING`** |
| `kotlinc` | **`MISSING`** |
| Android SDK 35 (`ANDROID_HOME`/`ANDROID_SDK_ROOT`/`sdkmanager`) | **`MISSING`** |
| `adb` | **`MISSING`** |
| `org.robolectric:robolectric` | **`MISSING`** من `build.gradle.kts` *(مطلوبة لتشغيل Room DAO داخل `src/test/` دون محاكي)* |
| `androidx.work:work-testing` | **`MISSING`** من `build.gradle.kts` *(مطلوبة لتشغيل اختبارات `SyncWorker`)* |

---

## 2. الاختبارات المضافة فعلياً

### الملف الجديد: `android/app/src/test/java/sd/potato/ews/fieldapp/QueueIntegrityR1Test.kt`
يضم **`4` دوال `@Test`** نقية على JVM (يعتمد فقط على `junit:4.13.2` الموجود مسبقاً):
1. `retryBoundary_fourIsRetryableAndFiveIsPermanentlyFailed` — يفحص الحدود `retry_count = 4` (قابل للإعادة) مقابل `retry_count = 5` (متوقف نهائياً ويتطلب تأكيداً يدوياً).
2. `requiresManualConfirmation_coversConflictAndExhaustedFailureOnly` — يتحقق من اشتراط التأكيد اليدوي لـ `CONFLICT` و`FAILED >= 5` فقط.
3. `shouldScheduleAutoRetry_isFalseWhenOnlyPermanentFailuresOccurred` — يتحقق من عدم جدولة إعادة محاولة تلقائية عند اقتصار الفشل على `PermanentError`.
4. `syncQueueSummary_separatesSixtyPermanentFailuresFromPendingAndRetryable` — يتحقق من فصل `60` فاشلاً نهائياً عن `5 PENDING_UPLOAD` وعن `3` فاشلين قابلين للإعادة.

*(مجموع دوال `@Test` في `android/app/src/test/` ارتفع من **`49`** إلى **`53`** عبر **`14`** ملفاً.)*

### اختبارات DAO/SQL و`WorkManager` غير المنفَّذة بعد (محجوبة بالبيئة والاعتماديات)
- **`60 FAILED (retry_count = 5) + 5 PENDING_UPLOAD`** داخل Room `inMemoryDatabaseBuilder` لاستدعاء `SyncQueueDao.getActionableItemsOnce(limit = 50, maxRetries = 5)`.
- حدود SQL الفعلية عند `retry_count = 4` و`retry_count = 5` على SQLite.
- `resetRetryableFailedForRetry` و`resetRetryableItemForManualRetry` على Room SQLite.
- حارس SQL لـ `updateUploadStatus()` في `visit_photos` و`attachments` و`followup_photos` مع `upload_status = 'UPLOADED'` و`remote_file_ref` صالح.
- اختبار `SyncWorker.doWork()` مع `work-testing` عند `PermanentError` وحده مقابل `RetryableError`.

*(لم تُضَف اختبارات Room أو `work-testing` داخل `src/test/` لأن `Robolectric` و`work-testing` غير مضافَين في Gradle، ولم يُعدَّل Gradle دون موافقة.)*

---

## 3. أوامر البناء والاختبار التي شُغّلت ونتائجها

- **`compileDebugKotlin` / `compileReleaseKotlin` / `testDebugUnitTest` / `lintDebug`:** **لم تُشغَّل (`BLOCKED`)** لغياب JDK 17 وGradle Wrapper وAndroid SDK 35.
- **فحوص نصية غير مغيِّرة شُغّلت فعلياً:**
  - `grep -rnIE 'resetAllFailedForRetry|resetItemForManualRetry' android/app/src/` → **`NONE`** (صفر مراجع قديمة).
  - `grep -n 'version =' .../AppDatabase.kt` → **`71:    version = 5,`**.
  - التحقق من استيراد `SyncPolicy` وتحديث توقيع `onRetryItem` في `SyncCenterScreen.kt` و`AppNavigation.kt`.
  - عدّ `@Test` → **`4`** في `QueueIntegrityR1Test.kt` و**`53`** إجمالاً.

---

## 4. حالة معايير قبول `R1`

| المعرّف | الوصف | حالة التنفيذ الكودي | حالة التحقق التشغيلي | الحكم الحالي |
| --- | --- | --- | --- | --- |
| **AC-R1-01** | استبعاد `FAILED` المستنفدة (`retry_count >= 5`) داخل SQL `getActionableItemsOnce()` | مُنفَّذ (`AuditAndSyncDao.kt`) | **لم يُشغَّل** (غياب JDK/Gradle/SDK/Robolectric) | **`BLOCKED`** |
| **AC-R1-02** | عدم حجب `5 PENDING_UPLOAD` بسبب `60 FAILED` مستنفدة | مُنفَّذ في SQL + `QueueIntegrityR1Test` للملخص | **لم يُشغَّل اختبار Room/SQL** | **`BLOCKED`** |
| **AC-R1-03** | عدم إعادة تفعيل الفشل الدائم عبر إعادة المحاولة الجماعية الصامتة | مُنفَّذ (`resetRetryableFailedForRetry` + UI) | **لم يُشغَّل** | **`BLOCKED`** |
| **AC-R1-04** | اشتراط تأكيد صريح لإعادة المحاولة اليدوية للفشل الدائم + عدم تراجع `UPLOADED` عند وجود `remote_file_ref` | مُنفَّذ (`SyncRepository` + `SyncCenterScreen` + حراس SQL في 3 DAOs) | **لم يُشغَّل** | **`BLOCKED`** |
| **AC-R1-05** | تمييز `retryable` عن `permanent` في `SyncQueueSummary` والتقرير والواجهة | مُنفَّذ (`SyncModels.kt` + `SyncCenterScreen.kt`) | **لم يُشغَّل** | **`BLOCKED`** |
| **AC-R1-06** | عدم إعادة الجدولة التلقائية بسبب فشل دائم وحده (`SyncWorker` و`SyncCenterViewModel`) | مُنفَّذ (`SyncPolicy.shouldScheduleAutoRetry`) | **لم يُشغَّل** | **`BLOCKED`** |

> **لا يُمنح أي معيار `PASS` تشغيلي قبل تشغيل التجميع والاختبارات الفعلية في بيئة Android/Gradle مكتملة.**
