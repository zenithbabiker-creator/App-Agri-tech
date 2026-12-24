package sd.potato.ews.fieldapp.data.local.converter

import androidx.room.TypeConverter
import sd.potato.ews.fieldapp.domain.model.BoundarySource
import sd.potato.ews.fieldapp.domain.model.DiagnosisStatus
import sd.potato.ews.fieldapp.domain.model.LocationQuality
import sd.potato.ews.fieldapp.domain.model.PlantingDatePrecision
import sd.potato.ews.fieldapp.domain.model.SyncStatus
import sd.potato.ews.fieldapp.domain.model.UserRole

class RoomTypeConverters {

    @TypeConverter
    fun fromLocationQuality(value: LocationQuality?): String? = value?.name

    @TypeConverter
    fun toLocationQuality(value: String?): LocationQuality? =
        value?.let { runCatching { LocationQuality.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromBoundarySource(value: BoundarySource?): String? = value?.name

    @TypeConverter
    fun toBoundarySource(value: String?): BoundarySource? =
        value?.let { runCatching { BoundarySource.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromPlantingDatePrecision(value: PlantingDatePrecision?): String? = value?.name

    @TypeConverter
    fun toPlantingDatePrecision(value: String?): PlantingDatePrecision? =
        value?.let { runCatching { PlantingDatePrecision.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromSyncStatus(value: SyncStatus?): String? = value?.name

    @TypeConverter
    fun toSyncStatus(value: String?): SyncStatus? =
        value?.let { runCatching { SyncStatus.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromDiagnosisStatus(value: DiagnosisStatus?): String? = value?.name

    @TypeConverter
    fun toDiagnosisStatus(value: String?): DiagnosisStatus? =
        value?.let { runCatching { DiagnosisStatus.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromUserRole(value: UserRole?): String? = value?.name

    @TypeConverter
    fun toUserRole(value: String?): UserRole? =
        value?.let { runCatching { UserRole.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromGeometryType(value: sd.potato.ews.fieldapp.domain.model.GeometryType?): String? = value?.name

    @TypeConverter
    fun toGeometryType(value: String?): sd.potato.ews.fieldapp.domain.model.GeometryType? =
        value?.let { runCatching { sd.potato.ews.fieldapp.domain.model.GeometryType.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromAffectedAreaType(value: sd.potato.ews.fieldapp.domain.model.AffectedAreaType?): String? = value?.name

    @TypeConverter
    fun toAffectedAreaType(value: String?): sd.potato.ews.fieldapp.domain.model.AffectedAreaType? =
        value?.let { runCatching { sd.potato.ews.fieldapp.domain.model.AffectedAreaType.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromPotatoGrowthStage(value: sd.potato.ews.fieldapp.domain.model.PotatoGrowthStage?): String? = value?.name

    @TypeConverter
    fun toPotatoGrowthStage(value: String?): sd.potato.ews.fieldapp.domain.model.PotatoGrowthStage? =
        value?.let { runCatching { sd.potato.ews.fieldapp.domain.model.PotatoGrowthStage.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromSymptomStatus(value: sd.potato.ews.fieldapp.domain.model.SymptomStatus?): String? = value?.name

    @TypeConverter
    fun toSymptomStatus(value: String?): sd.potato.ews.fieldapp.domain.model.SymptomStatus? =
        value?.let { runCatching { sd.potato.ews.fieldapp.domain.model.SymptomStatus.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromSymptomSeverity(value: sd.potato.ews.fieldapp.domain.model.SymptomSeverity?): String? = value?.name

    @TypeConverter
    fun toSymptomSeverity(value: String?): sd.potato.ews.fieldapp.domain.model.SymptomSeverity? =
        value?.let { runCatching { sd.potato.ews.fieldapp.domain.model.SymptomSeverity.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromSymptomCategory(value: sd.potato.ews.fieldapp.domain.model.SymptomCategory?): String? = value?.name

    @TypeConverter
    fun toSymptomCategory(value: String?): sd.potato.ews.fieldapp.domain.model.SymptomCategory? =
        value?.let { runCatching { sd.potato.ews.fieldapp.domain.model.SymptomCategory.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromPhotoSlotType(value: sd.potato.ews.fieldapp.domain.model.PhotoSlotType?): String? = value?.name

    @TypeConverter
    fun toPhotoSlotType(value: String?): sd.potato.ews.fieldapp.domain.model.PhotoSlotType? =
        value?.let { runCatching { sd.potato.ews.fieldapp.domain.model.PhotoSlotType.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromExpertReviewWorkflowStatus(value: sd.potato.ews.fieldapp.domain.model.ExpertReviewWorkflowStatus?): String? =
        value?.name

    @TypeConverter
    fun toExpertReviewWorkflowStatus(value: String?): sd.potato.ews.fieldapp.domain.model.ExpertReviewWorkflowStatus? =
        value?.let { runCatching { sd.potato.ews.fieldapp.domain.model.ExpertReviewWorkflowStatus.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromConditionCategory(value: sd.potato.ews.fieldapp.domain.model.ConditionCategory?): String? = value?.name

    @TypeConverter
    fun toConditionCategory(value: String?): sd.potato.ews.fieldapp.domain.model.ConditionCategory? =
        value?.let { runCatching { sd.potato.ews.fieldapp.domain.model.ConditionCategory.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromDiagnosisMethod(value: sd.potato.ews.fieldapp.domain.model.DiagnosisMethod?): String? = value?.name

    @TypeConverter
    fun toDiagnosisMethod(value: String?): sd.potato.ews.fieldapp.domain.model.DiagnosisMethod? =
        value?.let { runCatching { sd.potato.ews.fieldapp.domain.model.DiagnosisMethod.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromConfidenceLevel(value: sd.potato.ews.fieldapp.domain.model.ConfidenceLevel?): String? = value?.name

    @TypeConverter
    fun toConfidenceLevel(value: String?): sd.potato.ews.fieldapp.domain.model.ConfidenceLevel? =
        value?.let { runCatching { sd.potato.ews.fieldapp.domain.model.ConfidenceLevel.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromReviewRequestStatus(value: sd.potato.ews.fieldapp.domain.model.ReviewRequestStatus?): String? =
        value?.name

    @TypeConverter
    fun toReviewRequestStatus(value: String?): sd.potato.ews.fieldapp.domain.model.ReviewRequestStatus? =
        value?.let { runCatching { sd.potato.ews.fieldapp.domain.model.ReviewRequestStatus.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromTreatmentType(value: sd.potato.ews.fieldapp.domain.model.TreatmentType?): String? = value?.name

    @TypeConverter
    fun toTreatmentType(value: String?): sd.potato.ews.fieldapp.domain.model.TreatmentType? =
        value?.let { runCatching { sd.potato.ews.fieldapp.domain.model.TreatmentType.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromTreatmentStatus(value: sd.potato.ews.fieldapp.domain.model.TreatmentStatus?): String? = value?.name

    @TypeConverter
    fun toTreatmentStatus(value: String?): sd.potato.ews.fieldapp.domain.model.TreatmentStatus? =
        value?.let { runCatching { sd.potato.ews.fieldapp.domain.model.TreatmentStatus.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromTreatmentSource(value: sd.potato.ews.fieldapp.domain.model.TreatmentSource?): String? = value?.name

    @TypeConverter
    fun toTreatmentSource(value: String?): sd.potato.ews.fieldapp.domain.model.TreatmentSource? =
        value?.let { runCatching { sd.potato.ews.fieldapp.domain.model.TreatmentSource.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromFollowUpOutcome(value: sd.potato.ews.fieldapp.domain.model.FollowUpOutcome?): String? = value?.name

    @TypeConverter
    fun toFollowUpOutcome(value: String?): sd.potato.ews.fieldapp.domain.model.FollowUpOutcome? =
        value?.let { runCatching { sd.potato.ews.fieldapp.domain.model.FollowUpOutcome.valueOf(it) }.getOrNull() }
}
