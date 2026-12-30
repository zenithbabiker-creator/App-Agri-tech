# APP-AGRI-TECH — ANDROID PHASE 1.8
# تقرير إتمام خطة الجاهزية للتنفيذ (Completion Report)

- **المسار:** `docs/reference/ANDROID_PHASE_1_8_COMPLETION_REPORT.md`
- **الوضع:** `READ-ONLY PLANNING — NO CODE CHANGES`
- **المرجع المعتمد:**
  - `docs/reference/ANDROID_API_AUDIT.md`
  - `docs/reference/ANDROID_PHASE_1_7_1_ROOT_CAUSE_REPORT.md`
  - `docs/reference/ANDROID_PHASE_1_7_2_REVISED_REMEDIATION_PLAN.md`
  - `docs/reference/ANDROID_PHASE_1_7_2_COMPLETION_REPORT.md` *(لم تُعدَّل)*
- **الحكم النهائي:** **`PARTIALLY READY — LOCAL PHASES READY TO DESIGN/EXECUTE ONCE TOOLCHAIN AVAILABLE; CONTRACT & MIGRATION PHASES BLOCKED`**
  - **اكتملت خطة Phase 1.8 التوثيقية بالكامل** *(بما في ذلك الفصل الصريح للمراحل الصغيرة، مصفوفة الاعتماديات، وقائمة القرارات والعوائق)*.
  - **جاهزية التنفيذ الفعلي جزئية:**
    - **جاهز محلياً (لا يحتاج موافقة Backend أو ترحيل Room):** **`R1` (C)** و**`R2` (F1)** و**`R3` (D1 + E1a)** والجزء الأساسي من **`R4` (B)** *(بانتظار بيئة بناء/اختبار Android/JDK/Gradle للتحقق التشغيلي)*.
    - **محجوب (`BLOCKED`) حتى حسم القرارات أو استعادة المخططات/العقود:** **`R4` (جزء `RETAKE_PHOTO` و`CANCELLED`)** و**`R5` (ترحيل Room `v5 → v6`: `F2` + `E2` + `D2`)** و**`R6` (`E1b`: Auth/`401`/`403`)** و**`R7` (`D3`: Pull Cursor/Pagination/Ack)** و**`R8` (`A`: Media Upload Contract)**.

---

## 1. ملخص تغطية مهام Phase 1.8

| المهمة | الحالة | الموضع في الوثائق |
| --- | --- | --- |
| **1. Queue integrity (`C`)** | مكتمل تخطيطاً | `IMPLEMENTATION_READINESS_PLAN.md` §1 (استبعاد `retry_count >= MAX_AUTO_RETRIES` من SQL، إبقاء الفشل الدائم قابلاً للمراجعة، اختبار **`60 FAILED + 5 PENDING_UPLOAD`** الإلزامي) |
| **2. Photo lifecycle (`B`)** | مكتمل تخطيطاً | §2 (`Claim → Network I/O → Conditional Commit`، تغطية `VISIT_PHOTO`/`ATTACHMENT`/`FOLLOWUP_PHOTO` واختلاف `is_active`، حماية `remote_file_ref`، حدود `Mutex`، استرداد `UPLOADING` العالق بعد إعادة التشغيل، **ملاحظة تصحيحية مباشرة حول `deleteFileSafely()` في `OfflineFirstVisitRepository.kt:433-434`**) |
| **3. Spatial integrity (`F1` vs `F2`)** | مكتمل تخطيطاً | §3 (فصل كامل بين `F1` البرمجية في `R2` دون ترحيل Room وبين `F2` الترحيلية في `R5`، واختبارات الزيارة غير الموجودة والزيارة التابعة لمزرعة أخرى) |
| **4. Retry & authentication (`E`)** | مكتمل تخطيطاً | §4 (فصل `401` و`403` و`400/404/422` و`409` و`408/429/5xx`، منع إعادة جدولة `PermanentError` في `SyncWorker.kt:42` و`SyncCenterViewModel.kt:110`، `backoff`، `Retry-After`، وتحديد ما يتوقف على قرار المصادقة وBackend) |
| **5. Pull integrity (`D`)** | مكتمل تخطيطاً | §5 (حماية `lastServerPullAtEpochMs`، متطلبات `pending_server_records` الكاملة، الاحتفاظ والحجم والحماية وإعادة المعالجة المؤجلة، وتحديد متطلبات عقد Backend الجديد) |
| **6. Media contract (`A`)** | مكتمل تخطيطاً (محايد) | §6 (قائمة متطلبات كاملة دون اختيار `multipart` أو غيره، مستندة للحقول الفعلية من `*SyncPayload`) |
| **7. Test & build strategy** | مكتمل تخطيطاً | §7 (تغطية فئات الاختبار السبع + رصد التبعيات الحالية والناقصة في `build.gradle.kts:89-99` و`libs.versions.toml` + عوائق البيئة) |

---

## 2. ملاحظة مهمة رُصدت أثناء التحقق المباشر من المصدر

أثناء قراءة `OfflineFirstVisitRepository.kt` مباشرةً لإعداد خطة `R4`، تبيّن أن السطرين `:433-434` **يستدعيان فعلياً**:
```kotlin
photoStorageManager.deleteFileSafely(target.compressedFilePath)
photoStorageManager.deleteFileSafely(target.localFilePath)
```
بعد إغلاق المعاملة (`withTransaction`). وهذا يصحّح المعلومة المذكورة بإيجاز في `ANDROID_PHASE_1_7_1_ROOT_CAUSE_REPORT.md:90` *(دون تعديل التقرير القديم)* ويرفع أهمية نقل الفحص والتحديث الشرطي (`rowsAffected == 1`) وإلغاء صف `sync_queue` إلى داخل المعاملة ومنع استدعاء `deleteFileSafely()` إذا فشل القفل الذري.

كما تم رصد نقطتين مؤثرتين إضافيتين مباشرةً من المصدر:
- `SyncCenterViewModel.kt:110-112` يعيد جدولة `SyncScheduler.enqueueImmediateSync()` متى كان `report.failedCount > 0` (وليس `SyncWorker.kt:42` وحده).
- `android/app/build.gradle.kts:89-99` يحتوي حالياً على `junit` و`kotlinx-coroutines-test` و`androidx-room-testing` فقط، ولا يضم `mockwebserver` أو `work-testing` أو `robolectric`.

---

## 3. ما يمنع بدء التنفيذ الكامل حالياً

### أ) قرارات وموافقات خارجية معلَّقة (`OD-01` → `OD-09` في `DEPENDENCY_MATRIX.md`)
1. **عقد رفع الوسائط (`OD-07`):** اختيار البروتوكول بين الخيارات الثلاثة، الحقول الإلزامية، `X-Original-SHA256`، الملف المضغوط/الأصلي، رمز خطأ `SHA-256`، وترتيب الكيان الأب.
2. **نموذج المصادقة والأخطاء (`OD-05`, `OD-06`):** آلية الدخول/التوكن/التجديد، دلالات `401`/`403`، وسياسة حل `409`.
3. **عقد Pull المرحّل (`OD-08`):** `cursor`, `limit`, `hasMore`, `tie-breaker`, `since`, `ack`.
4. **سياسات المالك الداخلية (`OD-01`..`OD-04`, `OD-09`):** مصير صف `sync_queue` عند `RETAKE_PHOTO`، حذف الصف مقابل `SyncStatus.CANCELLED`، سياسة `onDelete` ومعالجة يتامى الأجهزة الحية في `F2`، سياسة احتفاظ وسقف `pending_server_records`، وسقف `Retry-After`.

### ب) عوائق بيئة البناء والأدلة (`EB-01` → `EB-06`)
- غياب `gradlew`/`gradlew.bat`/`gradle-wrapper.jar` في مساحة العمل.
- غياب JDK 17 وGradle 8.9 وAndroid SDK 35 و`adb`.
- غياب مخططات Room المصدَّرة `android/app/schemas/1.json`–`5.json` اللازمة لاختبارات `MigrationTestHelper`.
- غياب تبعيات `mockwebserver` و`work-testing` (و`robolectric` اختيارياً).
- غياب `.git` ووصول GitHub Actions ومخرجات Run `51591189816`.
- غياب فحص قرائي لبيانات الأجهزة الميدانية الحية قبل تنفيذ `F2`.

---

## 4. قائمة الالتزام بالقيود الصارمة

- تعديل أي ملف Kotlin أو Room أو Gradle أو Manifest؟ **لا**
- تعديل `API_CONTRACT.md`؟ **لا**
- تعديل تقارير Phase 1.7.1 أو Phase 1.7.2؟ **لا**
- تعديل Backend أو Dashboard؟ **لا**
- بدء أي تنفيذ برمجي؟ **لا**
- اختيار `multipart` أو غيره لعقد الوسائط من تلقاء الذات؟ **لا**
- ادعاء موافقات Backend أو المالك غير الموجودة؟ **لا**
- ادعاء تشغيل أي اختبار أو وجود JDK/SDK/Git/GitHub؟ **لا**
- **الملفات المُنشأة في Phase 1.8:**
  1. `docs/reference/ANDROID_PHASE_1_8_IMPLEMENTATION_READINESS_PLAN.md`
  2. `docs/reference/ANDROID_PHASE_1_8_DEPENDENCY_MATRIX.md`
  3. `docs/reference/ANDROID_PHASE_1_8_COMPLETION_REPORT.md`
