package sd.potato.ews.fieldapp.domain.model

enum class FarmQuickFilterMode(val arabicLabel: String) {
    ALL("كل الحالات"),
    PENDING_SYNC("بانتظار المزامنة"),
    FAILED_OR_CONFLICT("فشل / تعارض"),
    UNEXAMINED("لم يفحص"),
    SUSPECTED_OR_CONFIRMED("مشتبه / مؤكد")
}

enum class VisitFilterMode(val arabicLabel: String) {
    ALL("الكل"),
    WITH_SYMPTOMS("أعراض ظاهرة"),
    INCOMPLETE_PHOTOS("صور ناقصة (< 6)"),
    PENDING_SYNC("بانتظار المزامنة"),
    FAILED_OR_CONFLICT("فشل / تعارض"),
    SYNCED("تمت المزامنة")
}

enum class TreatmentFilterMode(val arabicLabel: String) {
    ALL("الكل"),
    PLANNED("مخطط له"),
    ACTIVE("مطبق / قيد المتابعة"),
    COMPLETED("مكتمل"),
    PENDING_SYNC("بانتظار المزامنة"),
    FAILED_OR_CONFLICT("فشل / تعارض")
}

object FieldListFilters {

    const val STANDARD_PHOTO_SLOTS_COUNT = 6

    fun computeFilledPhotoSlots(photos: List<VisitPhoto>): Map<String, Int> {
        return photos
            .filter { it.isActive }
            .groupBy { it.visitId }
            .mapValues { (_, visitPhotos) ->
                visitPhotos.map { it.slotType }.distinct().size
            }
    }

    fun filterFarms(
        farms: List<Farm>,
        mode: FarmQuickFilterMode
    ): List<Farm> {
        return when (mode) {
            FarmQuickFilterMode.ALL -> farms
            FarmQuickFilterMode.PENDING_SYNC -> farms.filter {
                it.syncStatus == SyncStatus.PENDING_UPLOAD ||
                    it.syncStatus == SyncStatus.LOCAL_ONLY
            }
            FarmQuickFilterMode.FAILED_OR_CONFLICT -> farms.filter {
                it.syncStatus == SyncStatus.FAILED ||
                    it.syncStatus == SyncStatus.CONFLICT
            }
            FarmQuickFilterMode.UNEXAMINED -> farms.filter {
                it.diagnosisSummaryStatus == DiagnosisStatus.UNEXAMINED
            }
            FarmQuickFilterMode.SUSPECTED_OR_CONFIRMED -> farms.filter {
                it.diagnosisSummaryStatus == DiagnosisStatus.SUSPECTED ||
                    it.diagnosisSummaryStatus == DiagnosisStatus.CONFIRMED
            }
        }
    }

    fun filterVisits(
        visits: List<Visit>,
        query: String,
        mode: VisitFilterMode,
        filledSlotsByVisitId: Map<String, Int> = emptyMap()
    ): List<Visit> {
        val q = query.trim()
        return visits.filter { visit ->
            val matchesMode = when (mode) {
                VisitFilterMode.ALL -> true
                VisitFilterMode.WITH_SYMPTOMS ->
                    visit.symptomStatus == SymptomStatus.EARLY_SYMPTOMS ||
                        visit.symptomStatus == SymptomStatus.CLEAR_SYMPTOMS
                VisitFilterMode.INCOMPLETE_PHOTOS ->
                    (filledSlotsByVisitId[visit.visitId] ?: 0) < STANDARD_PHOTO_SLOTS_COUNT
                VisitFilterMode.PENDING_SYNC ->
                    visit.syncStatus == SyncStatus.PENDING_UPLOAD ||
                        visit.syncStatus == SyncStatus.LOCAL_ONLY
                VisitFilterMode.FAILED_OR_CONFLICT ->
                    visit.syncStatus == SyncStatus.FAILED ||
                        visit.syncStatus == SyncStatus.CONFLICT
                VisitFilterMode.SYNCED ->
                    visit.syncStatus == SyncStatus.UPLOADED
            }
            if (!matchesMode) return@filter false
            if (q.isEmpty()) return@filter true

            visit.visitId.contains(q, ignoreCase = true) ||
                visit.recordedByName.contains(q, ignoreCase = true) ||
                visit.growthStage.arabicLabel.contains(q, ignoreCase = true) ||
                visit.symptomStatus.arabicLabel.contains(q, ignoreCase = true) ||
                visit.expertReviewStatus.arabicLabel.contains(q, ignoreCase = true) ||
                (visit.symptomSeverity?.arabicLabel?.contains(q, ignoreCase = true) == true) ||
                (visit.notes?.contains(q, ignoreCase = true) == true)
        }
    }

    fun filterTreatments(
        treatments: List<Treatment>,
        query: String,
        mode: TreatmentFilterMode
    ): List<Treatment> {
        val q = query.trim()
        return treatments.filter { treatment ->
            val matchesMode = when (mode) {
                TreatmentFilterMode.ALL -> true
                TreatmentFilterMode.PLANNED ->
                    treatment.status == TreatmentStatus.PLANNED
                TreatmentFilterMode.ACTIVE ->
                    treatment.status == TreatmentStatus.APPLIED ||
                        treatment.status == TreatmentStatus.IN_PROGRESS
                TreatmentFilterMode.COMPLETED ->
                    treatment.status == TreatmentStatus.COMPLETED
                TreatmentFilterMode.PENDING_SYNC ->
                    treatment.syncStatus == SyncStatus.PENDING_UPLOAD ||
                        treatment.syncStatus == SyncStatus.LOCAL_ONLY
                TreatmentFilterMode.FAILED_OR_CONFLICT ->
                    treatment.syncStatus == SyncStatus.FAILED ||
                        treatment.syncStatus == SyncStatus.CONFLICT
            }
            if (!matchesMode) return@filter false
            if (q.isEmpty()) return@filter true

            treatment.treatmentId.contains(q, ignoreCase = true) ||
                treatment.treatmentType.arabicLabel.contains(q, ignoreCase = true) ||
                treatment.status.arabicLabel.contains(q, ignoreCase = true) ||
                treatment.source.arabicLabel.contains(q, ignoreCase = true) ||
                (treatment.productName?.contains(q, ignoreCase = true) == true) ||
                (treatment.activeIngredient?.contains(q, ignoreCase = true) == true) ||
                (treatment.appliedByName?.contains(q, ignoreCase = true) == true) ||
                (treatment.notes?.contains(q, ignoreCase = true) == true)
        }
    }
}
