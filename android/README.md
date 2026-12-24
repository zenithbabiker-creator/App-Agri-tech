# المندوب الزراعي — تطبيق Android الأصلي (المراحل 1–6)

تطبيق Android أصلي **واحد مخصص فقط للمندوب الزراعي** مكتوب بلغة **Kotlin** وواجهة **Jetpack Compose (Material 3)** بنمط **Offline-First** لدعم نظام الإنذار المبكر عن أمراض وإجهادات البطاطس في السودان.
> **حدود النطاق:** تطبيق الخبير الزراعي والخادم المركزي ولوحة التحكم الإدارية ستُبنى بشكل منفصل لاحقاً.

## المراحل المنفذة

### المرحلة الأولى: أساس المشروع
- إعداد Kotlin Native Android (`minSdk 26`, `targetSdk 35`, `compileSdk 35`) بواجهة عربية **RTL**.
- هوية مزرعة ثابتة (`Farm ID` بصيغة UUID v7 + رمز قصير `SD-XXXX-XXXX`) ومعرف تثبيت مستقل (`Installation ID` بصيغة UUID v4).
- قاعدة بيانات **Room + SQLite (`v1`)**: `farms`، `devices`، `audit_log`، و`sync_queue`.
- الشاشات: `HomeScreen`، `RegisterFarmScreen`، `FarmListScreen`، `FarmDetailScreen`، و`SettingsScreen`.

### المرحلة الثانية: الموقع والخرائط
- أذونات الموقع القياسية ومحرك **GPS محلي** (`AndroidLocationCaptureProvider`) دون اشتراط خدمات Google المدفوعة.
- ترحيل قاعدة البيانات **Room v1 → v2** (`MIGRATION_1_2`): إضافة `farm_boundaries` و`affected_areas` بصيغة **GeoJSON (WGS84 `[lon, lat]`)**.
- سياسة جودة محافظة تمنع ترقية الموقع التقريبي إلى «دقيق» تلقائياً، ومحرك هندسة جغرافية نقي (`GeoJsonCodec`).
- شاشة `FarmMapScreen` مع لوحة الخريطة المحلية القابلة للتبديل دون إنترنت (`OfflineFieldMapCanvas`) والسجل الزمني التراكمي لمناطق الإصابة.

### المرحلة الثالثة: الزيارات والتصوير
- ترحيل قاعدة البيانات **Room v2 → v3** (`MIGRATION_2_3`): إضافة جداول `visits`، `visit_symptoms`، و`visit_photos` مع علاقات `Foreign Key` لـ `farms` و`visits`.
- إضافة اعتماديات **CameraX `1.4.1`** و**ExifInterface `1.3.7`** وإذن `CAMERA` (مع `hardware.camera.any` اختياري).
- معرف `Visit ID` فريد (UUID v7) لكل زيارة دون استبدال أي زيارة سابقة للمزرعة نفسها.
- فصل صارم بين **حالة الأعراض** و**حالة التشخيص** و**حالة مراجعة الخبير** (11 حالة سير عمل)، وفصل تاريخ أول ملاحظة للأعراض عن تاريخ الزيارة.
- شاشة **`VisitListScreen`** وشاشة **`VisitDetailScreen`** مع قسم **«توثيق الحالة بالصور»** بست خانات قياسية (حقل عام، نبات كامل، ورقة، ساق، درنة، صورة إضافية).
- **`CameraXCaptureDialog`**: تصوير مباشر مع **معاينة إلزامية قبل الحفظ** وإمكانية إعادة الالتقاط وإضافة ملاحظة.
- **`PhotoStorageManager`**: حفظ الصور الأصلية داخل التخزين الداخلي الخاص (`filesDir/visit_photos/`) لتبقى بعد إغلاق التطبيق وإعادة تشغيل الجهاز، مع نسخة مضغوطة منفصلة وبصمة سلامة **SHA-256**، ومنع حذف الصورة الأصلية بعد بدء أو إتمام الرفع.
- ربط `FarmMapScreen` بمعرف الزيارة الاختياري (`visitId`) لتسجيل مناطق الإصابة مرتبطة بالزيارة المحددة.

### المرحلة الرابعة: الخبير والمراجعة — جانب المندوب فقط
- ترحيل قاعدة البيانات **Room v3 → v4** (`MIGRATION_3_4`): إضافة جداول `diagnoses`، `expert_reviews`، `review_requests`، و`attachments` مع علاقات `Foreign Key` على `RESTRICT`.
- فرض صارم لصلاحيات الدور (`RolePermissionPolicy`): المندوب الزراعي لا يستطيع إنشاء أو تأكيد التشخيص النهائي (واجهة `DiagnosisDao` و`ExpertReviewDao` للقراءة فقط داخل هذا التطبيق).
- دعم تعدد التشخيصات لنفس الزيارة وتصنيف الحالات غير المرضية (`ConditionCategory`: نقص عناصر، إجهاد مائي، إجهاد بيئي/حراري، آفات، أمراض).
- فصل كامل للتواريخ الأربعة داخل عرض الزيارة: أول ملاحظة للأعراض، تاريخ الزيارة، تاريخ فحص الخبير، وتاريخ تأكيد التشخيص.
- شاشات **`ExpertRequestsScreen`** (مع حالة فراغ صريحة دون بيانات وهمية) و**`ReviewRequestResponseScreen`** للرد النصي وإرفاق صور إضافية تُخزَّن منفصلة في `filesDir/request_attachments/` دون استبدال أو حذف صور الزيارة الأصلية.

### المرحلة الخامسة: العلاج والمتابعة
- ترحيل قاعدة البيانات **Room v4 → v5** (`MIGRATION_4_5`): إضافة جداول `treatments`، `treatment_followups`، و`followup_photos` مع علاقات `Foreign Key` على `RESTRICT`.
- تغطية العلاجات الكيميائية والحيوية والتسميد وتعديل الري والممارسات الزراعية، مع إمكانية الربط الاختياري بزيارة أو تشخيص وارد دون إجبار.
- إبقاء الحقول الاختيارية (اسم المنتج، المادة الفعّالة، الجرعة، كمية المياه، التكلفة، الطقس) `null` عند عدم معرفتها، وفصل تاريخ التخطيط وتاريخ التطبيق الفعلي عن وقت التسجيل.
- فصل صارم بين **«التحسن الظاهري»** في جولات المتابعة وتأكيد زوال المسبب المرضي، مع حفظ صور المتابعة منفصلة في `filesDir/followup_photos/` ببصمة **SHA-256**.
- شاشات **`TreatmentListScreen`** و**`TreatmentDetailScreen`** وربطهما بشاشات تفاصيل المزرعة والزيارة.

### المرحلة السادسة: المزامنة عبر WorkManager وREST API (منفذة الآن)
- إضافة **WorkManager (`androidx.work:work-runtime-ktx:2.10.0`)** وأذونات `INTERNET` و`ACCESS_NETWORK_STATE`.
- عميل REST قياسي عبر **`HttpURLConnection`** (`HttpSyncApiClient`) بدون مكتبات ثقيلة وبدون مفاتيح أو روابط ثابتة في الكود.
- عقد نقاط النهاية (REST API Contract) للخادم المركزي المستقبلي:
  - `POST /api/v1/field/sync/push` — رفع السجلات بصيغة JSON بشكل **Idempotent** مع ترويستَي `Idempotency-Key` و`X-Installation-Id`.
  - `POST /api/v1/field/media/upload` — رفع الصور المضغوطة (مع الرجوع للأصلية عند الحاجة) وترويسة التحقق `X-Content-SHA256` دون حذف الصور الأصلية المحلية.
  - `GET /api/v1/field/reviews/pull?installationId=...&since=...` — سحب التشخيصات والمراجعات وطلبات الخبير للقراءة فقط (تُدرج فقط عند وجود المزرعة والزيارة محلياً).
- محرك **`OfflineFirstSyncRepository`**:
  - يعزل استجابة **HTTP 409** إلى حالة `CONFLICT` مع سجل في `audit_log` دون إعادة رفع تلقائية أو كتابة صامتة فوق البيانات العلمية.
  - يفرض `https://` لروابط الخادم البعيدة (مع السماح بـ `http://localhost` و`127.0.0.1` و`10.0.2.2` للتطوير المحلي فقط).
  - لا يعلّم أي سجل كـ `UPLOADED` عند عدم ضبط رابط الخادم.
- جدولة **`SyncScheduler`**: مزامنة دورية كل **6 ساعات** بشرط توفر الشبكة (`NetworkType.CONNECTED`) وتأخير أسي (`BackoffPolicy.EXPONENTIAL`) بالإضافة إلى مزامنة فورية عند الطلب.
- عكس حالات المزامنة (`UPLOADED` / `FAILED` / `CONFLICT` / `PENDING_UPLOAD`) ذرياً داخل الجداول المرتبطة الـ 12 (`farms`، `farm_boundaries`، `affected_areas`، `visits`، `visit_symptoms`، `visit_photos`، `review_requests`، `attachments`، `treatments`، `treatment_followups`، `followup_photos`).
- شاشة **`SyncCenterScreen`** لإدارة رابط الخادم، التبديل للمزامنة التلقائية، استعراض إحصاءات قائمة الانتظار، التشغيل اليدوي أو بالخلفية، وإعادة محاولة العناصر الفاشلة أو المتعارضة.
- تعزيزات ما قبل الإطلاق: قواعد **`proguard-rules.pro`** للنماذج المتسلسلة و`SyncWorker`، وملف **`data_extraction_rules.xml`** لمنع النسخ السحابي التلقائي على Android 12+، ومُصدِّر النسخ الاحتياطية البحثية المحلية **`LocalBackupExporter`** بصيغة JSON ببصمة SHA-256، ومُصدِّر **`FarmGeoJsonExporter`** بصيغة RFC 7946 `FeatureCollection` لكل مزرعة (دون تصنيع إحداثيات وهمية)، والمشاركة الآمنة عبر **`FileProvider`** المقيّد بمجلد `filesDir/exports/` فقط، وتوحيد إدخال الأرقام العربية/الهندية عبر **`NumericInputNormalizer`**، وتنبيه **متابعات العلاج المستحقة خلال 48 ساعة** على الشاشة الرئيسية، وعارض **سجل التدقيق المحلي** داخل شاشة الإعدادات، وتوثيق عقد الخادم في **`docs/API_CONTRACT.md`**.
- **دليل التشغيل والتثبيت الميداني للمندوبين:** شاشة **`FieldGuideScreen`** التفاعلية المدمجة دون إنترنت (قائمة جاهزية قبل النزول للحقل + بحث فوري + أقسام قابلة للطي) متاحة من الشاشة الرئيسية ومن الإعدادات، مع وثيقتين جاهزتين للطباعة والمشاركة: **`docs/FIELD_GUIDE_AR.md`** (الدليل الكامل) و**`docs/FIELD_QUICK_CARD_AR.md`** (بطاقة جيب من صفحة واحدة).
- **التقارير الميدانية والبحث والتصفية والبناء التلقائي:**
  - مُصدِّر **`LocalCsvReportExporter`** (UTF-8 BOM لبرنامج Excel باللغة العربية، حماية من حقن الصيغ، وبصمة SHA-256، وإبقاء الحقول المجهولة فارغة دون تصنيع بيانات) مع المشاركة الآمنة عبر `FileProvider`.
  - شريط بحث ورقائق تصفية فورية (`FieldListFilters`) داخل شاشتَي **`VisitListScreen`** و**`TreatmentListScreen`**، مع شارة اكتمال الصور القياسية الست (`الصور: X/6`) وفلتر الصور الناقصة (`< 6`)، ورقائق تصفية سريعة لحالة المزامنة والتشخيص داخل **`FarmListScreen`**.
  - شاشة **`DueFollowUpsScreen`** المربوطة بالشاشة الرئيسية وتنبيه الاستحقاق، وتعتمد على **`DueFollowUpPolicy`** لحساب الموعد من **أحدث جولة متابعة فقط لكل علاج غير مكتمل** (مع تصنيف: متأخرة، خلال 48 ساعة، قادمة).
  - ترقية **`SyncCenterScreen`** برقائق تصفية قائمة الانتظار (`SyncQueueFilters`)، وحوار تفاصيل كامل لكل عنصر مع زر نسخ المعرّفات للمشرف، وحوار تأكيد صريح قبل إعادة محاولة حالات التعارض (`HTTP 409`)، بالإضافة إلى إصلاح تمرير `visitId` المفقود في منشئ `FarmMapViewModel`.
  - سير عمل **GitHub Actions** (`.github/workflows/android.yml`) لتشغيل اختبارات الوحدة وبناء حزم **APK** و**AAB** (`Debug` و`Release`) وتوليد تقرير تفصيلي (`ci-report.md` و`ci-report.json` + مخططات Room) لتسليمها لوكيل بناء الباكند ولوحة التحكم.

## اختبارات الوحدة

- المرحلة 1: `UuidGeneratorTest`، `FarmValidatorTest`، `FarmEntityMapperTest`.
- المرحلة 2: `GeoJsonCodecTest`، `SpatialContractTest`.
- المرحلة 3: `VisitRulesTest`.
- المرحلة 4: `ExpertReviewContractTest`.
- المرحلة 5: `TreatmentRulesTest`.
- المرحلة 6 والتعزيزات: `SyncPolicyTest`، `FarmGeoJsonExporterTest`، `NumericInputNormalizerTest`، `CsvAndFilterTest`، `DueFollowUpPolicyTest`.

## التشغيل والبناء في Android Studio أو CI

1. افتح مجلد `android` في **Android Studio** (Ladybug / 2024.2 أو أحدث) مع **Android SDK 35** و**JDK 17**، ثم شغّل `gradle testDebugUnitTest` و`gradle assembleDebug` (أو أنشئ Wrapper عبر `gradle wrapper`).
2. أو ارفع المستودع إلى GitHub ليقوم ملف `.github/workflows/android.yml` ببناء ملفات **APK** و**AAB** وتشغيل الاختبارات وإنتاج تقرير مفصل (`ci-report.md` و`ci-report.json`) تلقائياً.

> **ملاحظة بيئة التطوير:** لا تتوفر JDK أو Gradle أو Android SDK داخل حاوية السحابة الحالية، لذا لم يُنفّذ بناء APK أو اختبارات JUnit فعلياً هنا.
