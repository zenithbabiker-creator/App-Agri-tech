package sd.potato.ews.fieldapp.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.AssignmentLate
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import sd.potato.ews.fieldapp.ui.components.FieldSectionCard
import sd.potato.ews.fieldapp.ui.theme.FieldGreenContainer
import sd.potato.ews.fieldapp.ui.theme.FieldGreenPrimary
import sd.potato.ews.fieldapp.ui.theme.MutedInk
import sd.potato.ews.fieldapp.ui.theme.WarningAmber
import sd.potato.ews.fieldapp.ui.theme.WarningAmberContainer

private data class GuideChecklistItem(
    val id: String,
    val label: String
)

private data class GuideSection(
    val id: String,
    val title: String,
    val summary: String,
    val icon: ImageVector,
    val steps: List<String>,
    val warningNote: String? = null
)

private object FieldGuideContent {
    val preFieldChecklist = listOf(
        GuideChecklistItem("battery", "بطارية الهاتف مشحونة (70% فأكثر) والتاريخ والوقت صحيحان."),
        GuideChecklistItem("gps", "خدمة الموقع (GPS) مفعّلة مع اختيار الدقة العالية."),
        GuideChecklistItem("camera", "عدسة الكاميرا الخلفية نظيفة من الغبار والرطوبة."),
        GuideChecklistItem("storage", "توفر مساحة تخزين كافية للصور من الإعدادات."),
        GuideChecklistItem("profile", "اسم المندوب والولاية الافتراضية مضبوطان بشكل صحيح."),
        GuideChecklistItem("followups", "مراجعة تنبيه متابعات العلاج المستحقة خلال 48 ساعة إن ظهر."),
        GuideChecklistItem("requests", "مراجعة طلبات الخبير المفتوحة قبل التحرك نحو المزرعة.")
    )

    val sections = listOf(
        GuideSection(
            id = "setup",
            title = "البدء والتثبيت والأذونات",
            summary = "متطلبات التشغيل وتجهيز التطبيق لأول مرة دون إنترنت",
            icon = Icons.Default.Settings,
            steps = listOf(
                "يعمل التطبيق على Android 8.0 فأحدث، ويوصى بتوفر مساحة حرة لا تقل عن 500 ميجابايت (2 جيجابايت للعمل المستمر مع الصور).",
                "عند التحديث لإصدار أحدث، ثبّت ملف APK الجديد فوق الإصدار الحالي مباشرة دون حذف التطبيق القديم لحفظ البيانات المحلية.",
                "عند التشغيل الأول أدخل اسم المندوب الزراعي واختر الولاية الافتراضية ثم اضغط «بدء العمل الميداني».",
                "يولّد التطبيق تلقائياً معرف تثبيت مستقلاً (Installation ID) بصيغة UUID v4 دون قراءة IMEI أو MAC أو IP.",
                "تُطلب أذونات الموقع والكاميرا فقط عند استخدام GPS أو التصوير، ولا يحتاج التطبيق لإذن الوصول لمعرض الصور أو التخزين الخارجي."
            ),
            warningNote = "النسخ السحابي التلقائي معطّل لحماية البيانات (allowBackup=false) — لا تحذف التطبيق أو تمسح بياناته قبل التصدير والمزامنة."
        ),
        GuideSection(
            id = "farms_gps",
            title = "تسجيل المزرعة وجودة GPS",
            summary = "هوية المزرعة الثابتة وسياسة جودة الموقع المحافظة",
            icon = Icons.Default.AddLocationAlt,
            steps = listOf(
                "من الشاشة الرئيسية اضغط «تسجيل مزرعة جديدة» وأدخل البيانات المتاحة فقط؛ الحقول الاختيارية المجهولة تُترك فارغة.",
                "يدعم التطبيق الأرقام العربية/الهندية (٠١٢٣٤٥٦٧٨٩) والفاصلة العشرية العربية (٫) تلقائياً في الحقول الرقمية.",
                "لالتقاط إحداثيات جيدة: قف في مكان مفتوح بعيداً عن الأشجار والمباني، انتظر ثوانٍ للاستقرار، ثم اضغط التقاط GPS.",
                "سياسة الجودة التلقائية: دقة 12م فأقل = «تقريبية جيدة»، من 12 إلى 35م = «تقريبية ضعيفة»، أكثر من 35م = «موقع تقريبي فقط».",
                "يمنح التطبيق كل مزرعة معرفاً ثابتاً (Farm ID) ورمزاً قصيراً (SD-XXXX-XXXX) لا يتغيران بعد التحديث."
            ),
            warningNote = "لا يرقّي التطبيق أي قراءة تلقائياً إلى «دقيقة» — لا تختَر «دقيقة» إلا بعد التأكد الميداني الفعلي من ثبات القراءة."
        ),
        GuideSection(
            id = "map_geojson",
            title = "خريطة المزرعة وحدود GeoJSON",
            summary = "رسم الحدود ومناطق الإصابة وتصديرها دون إنترنت",
            icon = Icons.Default.Map,
            steps = listOf(
                "افتح تفاصيل المزرعة ثم ادخل إلى خريطة المزرعة التي تعمل محلياً دون الحاجة لخرائط إنترنت.",
                "اختر مصدر الحدود بصدق: تتبع GPS ميداني، رسم على الخريطة، تقدير المزارع، أو نقطة تقريبية بدون مضلع.",
                "عند رصد بؤرة أعراض أثناء زيارة، افتح الخريطة من داخل شاشة الزيارة ليُربَط المضلع تلقائياً بمعرف الزيارة.",
                "من تفاصيل المزرعة يمكنك تصدير ومشاركة ملف GeoJSON (RFC 7946)؛ ولا يضيف التطبيق إحداثيات وهمية [0,0] لأي سجل بلا موقع."
            )
        ),
        GuideSection(
            id = "visits_photos",
            title = "الزيارات الميدانية والصور القياسية الست",
            summary = "توثيق الأعراض والتصوير العلمي عبر CameraX",
            icon = Icons.Default.PhotoCamera,
            steps = listOf(
                "لكل زيارة ميدانية معرف مستقل (Visit ID) ولا تستبدل أي زيارة سابقة للمزرعة نفسها.",
                "افصل دائماً بين «تاريخ أول ملاحظة للأعراض» و«تاريخ الزيارة الميدانية» واختر مرحلة نمو البطاطس وشدة الأعراض.",
                "التقط الصور القياسية الست: (1) صورة عامة للحقل، (2) نبات كامل، (3) الورقة، (4) الساق، (5) الدرنة إن توفرت، (6) صورة إضافية أو تفصيلية.",
                "صوّر في ضوء النهار غير المباشر، وانتظر وضوح التركيز (Focus)، وراجع شاشة المعاينة الإلزامية قبل الحفظ."
            ),
            warningNote = "تُحفظ الصور الأصلية مع بصمة SHA-256 داخل التخزين الخاص بالتطبيق، ولا تُحذف بعد بدء أو إتمام الرفع."
        ),
        GuideSection(
            id = "expert_requests",
            title = "طلبات الخبير والتشخيصات الواردة",
            summary = "صلاحيات المندوب وفصل التواريخ العلمية الأربعة",
            icon = Icons.Default.AssignmentLate,
            steps = listOf(
                "افتح «طلبات الخبير» من الشاشة الرئيسية لمراجعة الطلبات التي تنتظر رداً نصياً أو صوراً إضافية.",
                "أضف أي صور إضافية من شاشة الرد على الطلب؛ تُخزَّن في مسار منفصل ولا تستبدل صور الزيارة الأصلية.",
                "تظهر التشخيصات الواردة بعد المزامنة للقراءة فقط داخل تفاصيل الزيارة مع فصل 4 تواريخ: أول ملاحظة للأعراض، الزيارة، فحص الخبير، وتأكيد التشخيص."
            ),
            warningNote = "قاعدة علمية: حالة «لم يفحص» لا تعني أن المحصول سليم، ولا يملك المندوب صلاحية إنشاء أو تأكيد التشخيص النهائي."
        ),
        GuideSection(
            id = "treatments",
            title = "العلاجات وجولات المتابعة",
            summary = "تسجيل التدخلات الزراعية ومتابعة الاستجابة الظاهرية",
            icon = Icons.Default.Healing,
            steps = listOf(
                "سجّل العلاجات والتدخلات (مبيد، مكافحة حيوية، تسميد، تعديل ري، ممارسة زراعية) مرتبطة بالمزرعة أو بزيارة محددة.",
                "افصل بين تاريخ التخطيط وتاريخ التطبيق الفعلي، واترك الحقول غير المعروفة (المنتج، المادة الفعّالة، الجرعة، التكلفة) فارغة.",
                "تظهر متابعات العلاج المستحقة خلال 48 ساعة في تنبيه كهرماني على الشاشة الرئيسية.",
                "في جولة المتابعة التقط صوراً جديدة منفصلة وصف الملاحظة الظاهرية بدقة."
            ),
            warningNote = "قاعدة علمية: تسجيل «تحسن ظاهري» أو «تعافٍ ظاهري جزئي» يصف المظهر فقط ولا يثبت زوال المسبب المرضي."
        ),
        GuideSection(
            id = "sync",
            title = "مركز المزامنة وحل التعارضات",
            summary = "المزامنة الآمنة عبر WorkManager وحالات قائمة الانتظار",
            icon = Icons.Default.Sync,
            steps = listOf(
                "ما لم يُضبط رابط الخادم المركزي، يعمل التطبيق في الوضع المحلي فقط ولن يعلّم أي سجل كـ «تمت المزامنة».",
                "يجب أن يبدأ رابط الخادم البعيد بـ https:// (يُسمح بـ http:// للتطوير المحلي فقط).",
                "عند تفعيل المزامنة التلقائية، يحاول التطبيق المزامنة كل 6 ساعات عند توفر الشبكة بحد أقصى 5 محاولات تلقائية للأخطاء المؤقتة.",
                "في حالة «فشلت المزامنة»، تأكد من الشبكة ثم اضغط «إعادة محاولة الفاشلة».",
                "في حالة «تعارض يتطلب مراجعة» (HTTP 409)، يعزل التطبيق السجل تلقائياً لحماية البيانات العلمية ويسجّل الحدث في سجل التدقيق."
            ),
            warningNote = "عند ظهور تعارض (HTTP 409) لا تحذف السجل ولا تعِد التعديل بصمت — صدّر نسخة JSON وأبلغ المشرف للمراجعة."
        ),
        GuideSection(
            id = "backup_troubleshooting",
            title = "النسخ الاحتياطي وتنظيف المساحة وحل المشكلات",
            summary = "حماية البيانات عند صيانة الهاتف أو امتلاء الذاكرة",
            icon = Icons.Default.Save,
            steps = listOf(
                "من «الإعدادات» استخدم «تصدير نسخة بحثية محلية (JSON)» لإنتاج لقطة ببصمة SHA-256 ثم شاركها مع المشرف.",
                "لتفريغ مساحة آمنة دون المساس بالبيانات، اضغط «تنظيف معاينات الكاميرا المؤقتة فقط» (لا يحذف الصور الأصلية أو ملفات التصدير).",
                "يمكنك مراجعة آخر الأحداث في قسم «سجل التدقيق والتغييرات الأخيرة» داخل الإعدادات.",
                "قبل تسليم الهاتف أو مسح التطبيق: تأكد من المزامنة، صدّر JSON وGeoJSON للمشرف، وانتظر تأكيد الاستلام."
            )
        ),
        GuideSection(
            id = "quick_fixes",
            title = "أخطاء شائعة وحلول سريعة",
            summary = "مرجع سريع للمواقف الميدانية اليومية",
            icon = Icons.Default.Build,
            steps = listOf(
                "GPS ضعيف أو مفقود: اخرج لمكان مكشوف، فعّل الدقة العالية في الهاتف، وانتظر ثوانٍ قبل إعادة المحاولة.",
                "الكاميرا مرفوضة: افتح إعدادات الهاتف ← التطبيقات ← المندوب الزراعي ← الأذونات ← فعّل الكاميرا.",
                "رفض رابط الخادم: تأكد من كتابة https:// في بداية الرابط كما سلّمه المشرف.",
                "عدم ظهور سجلات الخبير الواردة: تُقبل بيانات الخبير محلياً فقط إذا كانت المزرعة والزيارة المرتبطتان موجودتَين على الهاتف."
            )
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FieldGuideScreen(
    onNavigateBack: () -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var checkedIdsCsv by rememberSaveable { mutableStateOf("") }
    var expandedIdsCsv by rememberSaveable { mutableStateOf("farms_gps,visits_photos") }

    val checkedIds = remember(checkedIdsCsv) {
        checkedIdsCsv.split(',').filter { it.isNotBlank() }.toSet()
    }
    val manualExpandedIds = remember(expandedIdsCsv) {
        expandedIdsCsv.split(',').filter { it.isNotBlank() }.toSet()
    }

    val normalizedQuery = searchQuery.trim()
    val filteredSections = remember(normalizedQuery) {
        if (normalizedQuery.isBlank()) {
            FieldGuideContent.sections
        } else {
            FieldGuideContent.sections.filter { section ->
                section.title.contains(normalizedQuery, ignoreCase = true) ||
                    section.summary.contains(normalizedQuery, ignoreCase = true) ||
                    section.steps.any { it.contains(normalizedQuery, ignoreCase = true) } ||
                    (section.warningNote?.contains(normalizedQuery, ignoreCase = true) == true)
            }
        }
    }

    fun toggleChecklist(itemId: String) {
        val updated = if (itemId in checkedIds) checkedIds - itemId else checkedIds + itemId
        checkedIdsCsv = updated.joinToString(",")
    }

    fun toggleSection(sectionId: String) {
        val updated = if (sectionId in manualExpandedIds) {
            manualExpandedIds - sectionId
        } else {
            manualExpandedIds + sectionId
        }
        expandedIdsCsv = updated.joinToString(",")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("دليل الميدان والتشغيل") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    color = FieldGreenContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            tint = FieldGreenPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "دليل تشغيلي مدمج يعمل دون إنترنت — الإصدار 0.6.0-phase6",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = FieldGreenPrimary
                        )
                    }
                }
            }

            item {
                PreFieldChecklistCard(
                    checkedIds = checkedIds,
                    onToggleItem = ::toggleChecklist,
                    onReset = { checkedIdsCsv = "" }
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("ابحث في الدليل (مثال: GPS، صور، تعارض، نسخة)") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "مسح البحث"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (filteredSections.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "لا توجد إرشادات مطابقة لـ «$normalizedQuery»",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "جرّب كلمات أقصر مثل: موقع، كاميرا، مزامنة، علاج، تخزين.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedInk
                            )
                        }
                    }
                }
            } else {
                items(filteredSections, key = { it.id }) { section ->
                    val isExpanded = normalizedQuery.isNotBlank() || section.id in manualExpandedIds
                    GuideAccordionCard(
                        section = section,
                        expanded = isExpanded,
                        onToggle = { toggleSection(section.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PreFieldChecklistCard(
    checkedIds: Set<String>,
    onToggleItem: (String) -> Unit,
    onReset: () -> Unit
) {
    val total = FieldGuideContent.preFieldChecklist.size
    val done = checkedIds.size.coerceAtMost(total)
    val progress = if (total == 0) 0f else done.toFloat() / total.toFloat()

    FieldSectionCard(title = "قائمة جاهزية قبل النزول للحقل") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "مكتمل: $done من $total بنود",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (done == total) FieldGreenPrimary else MaterialTheme.colorScheme.onSurface
            )
            if (done > 0) {
                TextButton(onClick = onReset) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("إعادة تصفير")
                }
            }
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
            color = FieldGreenPrimary,
            trackColor = FieldGreenContainer
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FieldGuideContent.preFieldChecklist.forEach { item ->
                val isChecked = item.id in checkedIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleItem(item.id) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = if (isChecked) {
                            Icons.Default.CheckCircle
                        } else {
                            Icons.Default.RadioButtonUnchecked
                        },
                        contentDescription = null,
                        tint = if (isChecked) FieldGreenPrimary else MutedInk,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isChecked) MutedInk else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideAccordionCard(
    section: GuideSection,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = section.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = section.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedInk
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "طي القسم" else "عرض التفاصيل",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    section.steps.forEachIndexed { index, step ->
                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                text = "${index + 1}.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(22.dp)
                            )
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    section.warningNote?.let { note ->
                        Surface(
                            color = WarningAmberContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, WarningAmber),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = WarningAmber,
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = note,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WarningAmber
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
