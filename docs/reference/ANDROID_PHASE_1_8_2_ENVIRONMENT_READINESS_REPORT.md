# Android Phase 1.8.2 — تقرير جاهزية بيئة البناء والاختبار

- **المسار:** `docs/reference/ANDROID_PHASE_1_8_2_ENVIRONMENT_READINESS_REPORT.md`
- **الوضع:** `READ-ONLY ENVIRONMENT CHECK` — لم تُثبَّت أي أداة ولم يُعدَّل أي ملف Gradle أو Wrapper أو كود.
- **تاريخ التحقق الفعلي:** `2026-12-29` (فحص أوامر مباشرة غير مغيّرة داخل مساحة العمل الحالية).

---

## 1. جدول حالة الأدوات والملفات المتاحة فعلياً

| المكوّن المطلوب | الحالة الفعلية | الدليل المباشر المرصود | الأثر |
| --- | --- | --- | --- |
| **JDK 17 (`java` / `javac` / `JAVA_HOME`)** | **`MISSING`** | `java: MISSING`, `javac: MISSING`, `JAVA_HOME=UNSET` | يمنع أي تجميع Kotlin/Java أو تشغيل Gradle/اختبارات JVM |
| **Gradle Wrapper (`gradlew`, `gradlew.bat`, `gradle-wrapper.jar`)** | **`MISSING` (جزئي)** | داخل `android/gradle/wrapper/` يوجد **`gradle-wrapper.properties` فقط** (`distributionUrl=...gradle-8.9-bin.zip`)؛ تغيب ملفات التشغيل `gradlew` و`gradlew.bat` و`gradle-wrapper.jar` | يمنع تشغيل بناء موثوق ومطابق لإصدار المشروع `8.9` |
| **Gradle 8.9 (`gradle`)** | **`MISSING`** | `gradle: MISSING` | لا يوجد Gradle مثبَّت محلياً كبديل عن Wrapper |
| **Kotlin compiler (`kotlinc`)** | **`MISSING`** | `kotlinc: MISSING` | لا يمكن فحص/تجميع ملفات `.kt` مستقلةً |
| **Android SDK 35 (`ANDROID_HOME` / `ANDROID_SDK_ROOT` / `sdkmanager`)** | **`MISSING`** | `sdkmanager: MISSING`, `ANDROID_HOME=UNSET`, `ANDROID_SDK_ROOT=UNSET` | يمنع بناء Android APK/AAB و`lintDebug` وأي اختبار يتطلب Android SDK |
| **`adb`** | **`MISSING`** | `adb: MISSING` | يمنع تشغيل اختبارات الجهاز/المحاكي (`connectedDebugAndroidTest`) |
| **أداة `git` مقابل مستودع `.git`** | **أداة موجودة / مستودع `MISSING`** | `/usr/bin/git` (`git version 2.34.1`) مثبَّت، **لكن `.git` و`android/.git` غير موجودَين** | لا يوجد سجل commits أو branches أو diffs أو وصول GitHub/CI داخل هذه المساحة |
| **مخططات Room المصدَّرة (`android/app/schemas/`)** | **`MISSING`** | `ls: cannot access 'android/app/schemas/': No such file or directory` (`1.json`–`5.json` مفقودة محلياً) | **لا تحجب `R1`–`R3`** (لا ترحيل Room فيها)، لكنها **تحجب `MigrationTestHelper` في `R5`** |
| **اختبارات Unit الحالية (`src/test/`)** | **`PRESENT`** *(غير مشغَّلة)* | **`13` ملف اختبار، `49` دالة `@Test`** داخل `android/app/src/test/java/sd/potato/ews/fieldapp/` | جاهزة للبناء والتشغيل بمجرد توفر JDK 17 + Gradle 8.9 + SDK 35 |
| **اختبارات Instrumentation (`src/androidTest/`)** | **`MISSING`** | `ls: cannot access 'android/app/src/androidTest/': No such file or directory` | لا توجد اختبارات محاكي/جهاز حالياً |

---

## 2. حالة اعتماديات الاختبار في Gradle (`android/app/build.gradle.kts`, `libs.versions.toml`)

| الاعتماد | الحالة في الملفات الحالية | الغرض | يلزم لـ `R1–R3`؟ |
| --- | --- | --- | --- |
| `junit:junit:4.13.2` | **مُعرَّف** (`testImplementation`) | اختبارات Unit نقية | نعم |
| `org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0` | **مُعرَّف** (`testImplementation`) | اختبار دوال `suspend` / `Flow` | نعم |
| `androidx.room:room-testing:2.6.1` | **مُعرَّف** (`testImplementation`) | اختبارات Room / DAO / Migration | نعم (`R1`, `R2`) — يحتاج `Robolectric` على JVM أو نقله لـ `androidTestImplementation` على محاكي |
| `androidx.test.ext:junit:1.2.1` | **مُعرَّف** (`androidTestImplementation`) | اختبارات Android instrumented | عند إضافة `androidTest/` |
| `androidx.test.espresso:espresso-core:3.6.1` | **مُعرَّف** (`androidTestImplementation`) | اختبارات UI | عند اختبار `SyncCenterScreen` آلياً |
| `androidx.compose.ui:ui-test-junit4` | **مُعرَّف** (`androidTestImplementation`) | اختبارات Compose UI | عند اختبار `SyncCenterScreen` آلياً |
| `com.squareup.okhttp3:mockwebserver` | **`MISSING`** | اختبار `HttpSyncApiClient` (`Retry-After`, Pull failures, HTTP codes) | **نعم لـ `R3`** (يتطلب موافقة تعديل Gradle عند بدء التنفيذ) |
| `androidx.work:work-testing` | **`MISSING`** | اختبار `SyncWorker` (`Result.success()` vs `Result.retry()`) | **نعم لـ `R1` و`R3`** (يتطلب موافقة تعديل Gradle عند بدء التنفيذ) |
| `org.robolectric:robolectric` | **`MISSING`** *(اختياري)* | تشغيل اختبارات Room/DAO/WorkManager على JVM دون محاكي | خيار عملي لـ CI السريع (أو الاكتفاء بمحاكي `androidTest`) |

*(إعدادات المشروع المقروءة: `gradle.properties` يحدد `-Xmx2048m -Dfile.encoding=UTF-8` و`android.useAndroidX=true` و`android.nonTransitiveRClass=true`؛ `settings.gradle.kts` يعتمد `google()` و`mavenCentral()` بوضع `FAIL_ON_PROJECT_REPOS`.)*

---

## 3. ما يلزم توفيره قبل بدء التنفيذ vs. ما يمكن التخطيط له دون توفره

### أ) يمكن التخطيط والمراجعة له الآن (دون أدوات بناء)
- تسلسل التنفيذ، حدود النطاق، وتفاصيل التعديلات المقترحة لكل ملف في `R1` و`R2` و`R3`.
- مراجعة معايير القبول (`AC-R1-*`, `AC-R2-*`, `AC-R3-*`) وحالات الاختبار المطلوبة.
- المراجعة المعمارية المستقلة لخيارات تخزين `Claim Ownership` في `R4` (مستقبلاً).
- توثيق قرارات المالك والعقود المعلَّقة لمراحل `R4`–`R8` (دون البت فيها).

### ب) يلزم توفيره قبل تنفيذ والتحقق الفعلي من `R1`–`R3`
1. **بيئة بناء Android مكتملة** (أو تشغيل عبر GitHub Actions / جهاز مطور):
   - **JDK 17** (`JAVA_HOME` مضبوط).
   - **Gradle Wrapper** كامل (`android/gradlew`, `android/gradlew.bat`, `android/gradle/wrapper/gradle-wrapper.jar`) مطابق لـ Gradle **`8.9`** (أو Gradle 8.9 مثبت).
   - **Android SDK 35** (`ANDROID_HOME` / `ANDROID_SDK_ROOT` + build-tools).
2. **اعتماديات الاختبار الناقصة** (تُضاف فقط عند بدء التنفيذ بموافقة صريحة):
   - `okhttp3:mockwebserver` لاختبارات `R3`.
   - `androidx.work:work-testing` لاختبارات `R1`/`R3`.
   - `robolectric` **أو** محاكي/جهاز فعلي مع `adb` لاختبارات Room DAO (`R1`, `R2`).
3. **التحكم بالإصدارات (`.git`)** — مُوصى به بشدة عند بدء أي تعديل فعلي لتتبّع الفروق الصغيرة (`R1` ثم `R2` ثم `R3`) والرجوع الآمن.
4. **إضافي ليس مطلوباً لـ `R1–R3` (مطلوب لـ `R5` فقط):** استعادة `android/app/schemas/1.json`–`5.json`.

---

## 4. تنبيه صريح
- **لم يتم تشغيل أي أمر بناء أو اختبار** (`assembleDebug`, `compileDebugKotlin`, `testDebugUnitTest`, `lintDebug`, `connectedDebugAndroidTest`) لعدم توفر الأدوات أعلاه في مساحة العمل الحالية.
- **لا يُدَّعى أي نجاح بناء أو اختبار.**
