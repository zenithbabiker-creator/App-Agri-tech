package sd.potato.ews.fieldapp.domain.model

/**
 * Canonical offline-first domain model for a registered potato farm.
 *
 * Scientific and data-integrity rules:
 * - [farmId] is an immutable locally generated UUID (v7). Never modified across devices or syncs.
 * - Optional metadata remains null when unknown; never fabricated or guessed.
 * - [locationQuality] is never automatically promoted from approximate to exact.
 * - [diagnosisSummaryStatus] defaults to [DiagnosisStatus.UNEXAMINED] and never assumes healthy.
 */
data class Farm(
    val farmId: String,
    val shortCode: String,
    val farmNameOrCode: String,
    val farmerNameOrIdentifier: String? = null,
    val state: String,
    val locality: String,
    val areaName: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val gpsAccuracyMeters: Float? = null,
    val locationQuality: LocationQuality? = null,
    val locationCapturedAtEpochMs: Long? = null,
    val registeredAtEpochMs: Long,
    val registeredByName: String,
    val farmAreaHectares: Double? = null,
    val boundaryGeoJson: String? = null,
    val boundarySource: BoundarySource? = null,
    val boundaryQuality: LocationQuality? = null,
    val plantingDateEpochMs: Long? = null,
    val plantingDatePrecision: PlantingDatePrecision? = null,
    val plantingDateSource: String? = null,
    val cropType: String = "بطاطس",
    val potatoVariety: String? = null,
    val notes: String? = null,
    val diagnosisSummaryStatus: DiagnosisStatus = DiagnosisStatus.UNEXAMINED,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val createdBy: String,
    val updatedBy: String,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
    val installationId: String
)

data class FarmDraft(
    val existingFarmId: String? = null,
    val farmNameOrCode: String,
    val farmerNameOrIdentifier: String? = null,
    val state: String,
    val locality: String,
    val areaName: String = "",
    val latitudeInput: String = "",
    val longitudeInput: String = "",
    val gpsAccuracyInput: String = "",
    val locationQuality: LocationQuality? = null,
    val farmAreaHectaresInput: String = "",
    val boundarySource: BoundarySource? = null,
    val boundaryQuality: LocationQuality? = null,
    val plantingDateEpochMs: Long? = null,
    val plantingDatePrecision: PlantingDatePrecision? = null,
    val plantingDateSource: String? = null,
    val cropType: String = "بطاطس",
    val potatoVariety: String? = null,
    val notes: String? = null
)

data class FarmValidationErrors(
    val farmNameError: String? = null,
    val stateError: String? = null,
    val localityError: String? = null,
    val coordinatesError: String? = null,
    val areaError: String? = null
) {
    val hasErrors: Boolean
        get() = listOfNotNull(
            farmNameError,
            stateError,
            localityError,
            coordinatesError,
            areaError
        ).isNotEmpty()
}

object FarmValidator {
    fun validate(draft: FarmDraft): FarmValidationErrors {
        val farmNameError = if (draft.farmNameOrCode.isBlank()) {
            "يرجى إدخال اسم أو رمز المزرعة"
        } else null

        val stateError = if (draft.state.isBlank()) {
            "يرجى تحديد الولاية"
        } else null

        val localityError = if (draft.locality.isBlank()) {
            "يرجى إدخال المحلية"
        } else null

        val latTrim = sd.potato.ews.fieldapp.core.util.NumericInputNormalizer.normalizeDecimal(draft.latitudeInput)
        val lonTrim = sd.potato.ews.fieldapp.core.util.NumericInputNormalizer.normalizeDecimal(draft.longitudeInput)
        val accTrim = sd.potato.ews.fieldapp.core.util.NumericInputNormalizer.normalizeDecimal(draft.gpsAccuracyInput)

        val coordinatesError = when {
            latTrim.isNotEmpty() xor lonTrim.isNotEmpty() -> {
                "عند إدخال الإحداثيات يدوياً يجب إدخال خط العرض وخط الطول معاً أو تركهما فارغين"
            }
            latTrim.isNotEmpty() && lonTrim.isNotEmpty() -> {
                val lat = latTrim.toDoubleOrNull()
                val lon = lonTrim.toDoubleOrNull()
                val acc = if (accTrim.isEmpty()) null else accTrim.toFloatOrNull()
                when {
                    lat == null || lon == null -> "صيغة الإحداثيات غير صالحة"
                    lat !in -90.0..90.0 || lon !in -180.0..180.0 -> "قيمة الإحداثيات خارج النطاق الجغرافي الصحيح"
                    accTrim.isNotEmpty() && (acc == null || acc < 0f) -> "قيمة دقة GPS بالأمتار غير صالحة"
                    else -> null
                }
            }
            accTrim.isNotEmpty() -> "لا يمكن تسجيل دقة GPS دون إحداثيات"
            else -> null
        }

        val areaTrim = sd.potato.ews.fieldapp.core.util.NumericInputNormalizer.normalizeDecimal(draft.farmAreaHectaresInput)
        val areaError = if (areaTrim.isNotEmpty()) {
            val parsed = areaTrim.toDoubleOrNull()
            if (parsed == null || parsed <= 0.0) {
                "المساحة يجب أن تكون رقماً موجباً أو تُترك فارغة إذا كانت غير معروفة"
            } else null
        } else null

        return FarmValidationErrors(
            farmNameError = farmNameError,
            stateError = stateError,
            localityError = localityError,
            coordinatesError = coordinatesError,
            areaError = areaError
        )
    }
}

data class AuditLogEntry(
    val auditId: String,
    val entityType: String,
    val entityId: String,
    val action: String,
    val actorName: String,
    val actorRole: UserRole,
    val installationId: String,
    val detailsJson: String,
    val createdAtEpochMs: Long
)

data class SyncQueueItem(
    val queueId: String,
    val entityType: String,
    val entityId: String,
    val operation: String,
    val syncStatus: SyncStatus,
    val retryCount: Int,
    val lastError: String?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

data class LocalDatabaseStats(
    val totalFarms: Int = 0,
    val pendingSyncItems: Int = 0,
    val auditEntries: Int = 0
)
