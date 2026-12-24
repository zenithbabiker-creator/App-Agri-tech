package sd.potato.ews.fieldapp.domain.model

enum class LocationQuality(val arabicLabel: String) {
    EXACT("دقيقة"),
    GOOD_APPROXIMATE("تقريبية جيدة"),
    WEAK_APPROXIMATE("تقريبية ضعيفة"),
    APPROXIMATE_ONLY("موقع تقريبي فقط")
}

enum class BoundarySource(val arabicLabel: String) {
    GPS_WALK("تتبع GPS ميداني"),
    MAP_DRAW("رسم على الخريطة"),
    FARMER_ESTIMATE("تقدير المزارع"),
    APPROXIMATE_POINT_ONLY("نقطة تقريبية بدون مضلع"),
    IMPORTED("مستوردة"),
    UNKNOWN("غير معروف")
}

enum class PlantingDatePrecision(val arabicLabel: String) {
    EXACT_DAY("تاريخ يومي دقيق"),
    WEEK_ESTIMATE("تقدير أسبوعي"),
    MONTH_ESTIMATE("تقدير شهري"),
    SEASON_ESTIMATE("تقدير موسمي"),
    UNKNOWN("غير معروف")
}

enum class SyncStatus(val arabicLabel: String) {
    LOCAL_ONLY("محفوظ محلياً فقط"),
    PENDING_UPLOAD("بانتظار المزامنة"),
    UPLOADING("جاري الرفع"),
    UPLOADED("تمت المزامنة"),
    FAILED("فشلت المزامنة"),
    CONFLICT("تعارض يتطلب مراجعة")
}

enum class DiagnosisStatus(val arabicLabel: String) {
    UNEXAMINED("لم يفحص"),
    SUSPECTED("مشتبه"),
    CONFIRMED("مؤكد"),
    NO_CONFIRMED_DISEASE("لا يوجد مرض مؤكد"),
    INSUFFICIENT_DATA("غير كافٍ للتشخيص")
}

enum class UserRole(val arabicLabel: String) {
    FIELD_REPRESENTATIVE("مندوب زراعي"),
    AGRICULTURAL_EXPERT("خبير زراعي"),
    ADMINISTRATOR("مدير النظام")
}

enum class GeometryType(val arabicLabel: String) {
    POINT("نقطة"),
    POLYGON("مضلع")
}

enum class AffectedAreaType(val arabicLabel: String) {
    SYMPTOMATIC("منطقة بها أعراض"),
    SUSPECTED("منطقة مشتبه بها"),
    APPARENTLY_IMPROVED("منطقة تحسنت ظاهرياً"),
    NEEDS_FOLLOWUP("منطقة تحتاج إلى زيارة أخرى")
}

enum class PotatoGrowthStage(val arabicLabel: String) {
    EMERGENCE("الإنبات"),
    VEGETATIVE("النمو الخضري"),
    TUBER_INITIATION("بداية تكوّن الدرنات"),
    TUBER_BULKING("امتلاء وتكبير الدرنات"),
    MATURATION("النضج / اصفرار طبيعي"),
    HARVEST("الحصاد"),
    UNKNOWN("غير معروفة")
}

/**
 * Field observation of visible symptoms.
 * Strictly NEVER mixed with [DiagnosisStatus]: clear symptoms do NOT imply confirmed disease.
 */
enum class SymptomStatus(val arabicLabel: String) {
    NO_VISIBLE_SYMPTOMS("لا توجد أعراض ظاهرة"),
    EARLY_SYMPTOMS("أعراض مبكرة"),
    CLEAR_SYMPTOMS("أعراض واضحة"),
    APPARENT_RECOVERY("تعافٍ ظاهري"),
    UNKNOWN("غير معروف")
}

enum class SymptomSeverity(val arabicLabel: String) {
    LOW("خفيفة"),
    MODERATE("متوسطة"),
    HIGH("شديدة"),
    UNKNOWN("غير معروفة")
}

enum class SymptomCategory(val arabicLabel: String) {
    LEAF("أعراض على الأوراق"),
    STEM("أعراض على الساق"),
    TUBER("أعراض على الدرنة"),
    CANOPY("ذبلان أو تغير في المجموع الخضري"),
    SOIL_OR_WATER("إجهاد مائي أو مشاكل تربة"),
    NUTRIENT("أعراض نقص عناصر محتملة"),
    OTHER("أخرى")
}

/**
 * Six standardized photo slots per visit as defined in Specification Section 10.
 */
enum class PhotoSlotType(
    val slotOrder: Int,
    val arabicLabel: String,
    val guidanceText: String
) {
    FIELD_OVERVIEW(1, "صورة عامة للحقل", "لقطة واسعة تُظهر توزيع النباتات داخل الحقل"),
    WHOLE_PLANT(2, "صورة للنبات كاملاً", "نبات واحد كامل من القاعدة حتى القمة"),
    LEAF(3, "صورة للورقة", "تركيز واضح على السطح العلوي أو السفلي للورقة"),
    STEM(4, "صورة للساق", "توثيق أي بقع أو ذبول أو تغير لوني على الساق"),
    TUBER(5, "صورة للدرنة", "صورة واضحة للدرنة إن توفرت"),
    ADDITIONAL_DETAIL(6, "صورة إضافية أو تفصيلية", "لقطة قريبة لأي علامة ميدانية مهمة أخرى")
}

/**
 * Complete 11-state expert review workflow prepared for Phase 4 integration.
 */
enum class ExpertReviewWorkflowStatus(val arabicLabel: String) {
    LOCAL_DRAFT("مسودة محلية"),
    READY_TO_SEND("جاهزة للإرسال"),
    PENDING_SYNC("بانتظار المزامنة"),
    RECEIVED_BY_SERVER("وصلت الخادم"),
    PENDING_EXPERT_REVIEW("بانتظار مراجعة الخبير"),
    UNDER_REVIEW("قيد المراجعة"),
    EXPERT_REQUESTED_MORE_INFO("طلب الخبير معلومات إضافية"),
    RETURNED_TO_REP("أعيدت للمندوب"),
    REVIEWED_UNCONFIRMED("تمت المراجعة دون تأكيد"),
    DIAGNOSIS_CONFIRMED("تم تأكيد التشخيص"),
    CLOSED("أغلقت")
}

/**
 * Supports both infectious diseases and abiotic stresses so future ML models
 * can distinguish pathogens from nutrient deficiency or water stress.
 */
enum class ConditionCategory(val arabicLabel: String) {
    DISEASE("مرض نباتي"),
    PEST("آفة حشرية"),
    NUTRIENT_DEFICIENCY("نقص عناصر غذائية"),
    WATER_STRESS("إجهاد مائي"),
    ENVIRONMENTAL_STRESS("إجهاد بيئي / حراري"),
    OTHER("أخرى"),
    UNKNOWN("غير محدد")
}

enum class DiagnosisMethod(val arabicLabel: String) {
    IMAGE_AND_FIELD_REVIEW("مراجعة الصور والبيانات الميدانية"),
    FIELD_INSPECTION("فحص ميداني مباشر"),
    LAB_ANALYSIS("فحص مخبري"),
    OTHER("أخرى"),
    UNKNOWN("غير محدد")
}

enum class ConfidenceLevel(val arabicLabel: String) {
    HIGH("مرتفع"),
    MEDIUM("متوسط"),
    LOW("منخفض"),
    UNKNOWN("غير محدد")
}

enum class ReviewRequestStatus(val arabicLabel: String) {
    OPEN_AWAITING_REP("بانتظار رد المندوب"),
    RESPONDED_PENDING_SYNC("تم الرد محلياً — بانتظار المزامنة"),
    SENT_TO_EXPERT("أُرسل الرد للخبير"),
    CLOSED("مغلق")
}

/**
 * Intervention categories covering infectious diseases as well as irrigation,
 * soil, nutrient, and cultural practices.
 */
enum class TreatmentType(val arabicLabel: String) {
    FUNGICIDE("مبيد فطري"),
    BACTERICIDE("مبيد بكتيري"),
    INSECTICIDE("مبيد حشري"),
    BIOLOGICAL("مكافحة حيوية"),
    FERTILIZER_OR_NUTRIENT("تسميد / تعويض عناصر"),
    IRRIGATION_ADJUSTMENT("تعديل الري"),
    CULTURAL_PRACTICE("ممارسة زراعية / إزالة مصاب"),
    OTHER("أخرى")
}

enum class TreatmentStatus(val arabicLabel: String) {
    PLANNED("مخطط له"),
    APPLIED("تم التطبيق"),
    IN_PROGRESS("قيد المتابعة"),
    COMPLETED("مكتمل"),
    CANCELLED("ملغى")
}

enum class TreatmentSource(val arabicLabel: String) {
    EXPERT_RECOMMENDATION("توصية خبير زراعي"),
    LOCAL_EXTENSION("إرشاد زراعي محلي"),
    FARMER_DECISION("قرار المزارع"),
    UNKNOWN("غير محدد")
}

/**
 * Field-observed visual response after a treatment or intervention.
 * SCIENTIFIC RULE: APPARENT_IMPROVEMENT / PARTIAL_RECOVERY strictly denote visual
 * appearance only and NEVER confirm complete eradication of a pathogen.
 */
enum class FollowUpOutcome(val arabicLabel: String) {
    APPARENT_IMPROVEMENT("تحسن ظاهري"),
    PARTIAL_RECOVERY("تعافٍ ظاهري جزئي"),
    NO_CHANGE("لا يوجد تغير واضح"),
    WORSENING("تفاقم الأعراض"),
    UNKNOWN("غير محدد / غير واضح")
}

object SudanPotatoReferenceData {
    val commonStates = listOf(
        "الخرطوم",
        "نهر النيل",
        "الشمالية",
        "الجزيرة",
        "سنار",
        "النيل الأبيض",
        "كسلا",
        "القضارف",
        "شمال كردفان",
        "النيل الأزرق",
        "وسط دارفور",
        "شمال دارفور"
    )

    val commonPotatoVarieties = listOf(
        "أريزونا (Arizona)",
        "دايمونت (Diamant)",
        "بيلا (Bella)",
        "سبونتا (Spunta)",
        "الفا (Alpha)",
        "أخرى / غير محددة"
    )
}
