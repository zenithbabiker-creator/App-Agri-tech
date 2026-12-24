package sd.potato.ews.fieldapp.core.export

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import sd.potato.ews.fieldapp.data.local.AppDatabase
import sd.potato.ews.fieldapp.data.mapper.toDomain
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.Treatment
import sd.potato.ews.fieldapp.domain.model.TreatmentFollowUp
import sd.potato.ews.fieldapp.domain.model.Visit
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class CsvExportResult(
    val fileName: String,
    val absolutePath: String,
    val fileSizeBytes: Long,
    val sha256Checksum: String,
    val totalRows: Int
)

/**
 * Pure Kotlin RFC 4180 CSV encoder with UTF-8 BOM for Microsoft Excel Arabic support
 * and spreadsheet formula-injection neutralization.
 */
object CsvFormatter {

    const val UTF8_BOM = "\uFEFF"

    private val NUMERIC_LITERAL = Regex("^[+-]?\\d+(?:\\.\\d+)?$")

    val REPORT_HEADERS = listOf(
        "record_type",
        "record_id",
        "farm_id",
        "farm_short_code",
        "farm_name",
        "state",
        "locality",
        "visit_id",
        "treatment_id",
        "event_date_iso",
        "secondary_date_iso",
        "primary_status",
        "secondary_status",
        "category_or_stage",
        "severity_or_confidence",
        "product_or_condition_name",
        "latitude",
        "longitude",
        "gps_accuracy_m",
        "location_quality",
        "sync_status",
        "actor_name",
        "notes"
    )

    fun escapeCell(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        val sanitized = neutralizeFormula(raw)
        val needsQuoting = sanitized.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuoting) {
            val escaped = sanitized.replace("\"", "\"\"")
            "\"$escaped\""
        } else {
            sanitized
        }
    }

    fun neutralizeFormula(value: String): String {
        if (value.isEmpty()) return value
        val first = value[0]
        if (first == '=' || first == '@' || first == '\t' || first == '\r') {
            return "'$value"
        }
        if ((first == '+' || first == '-') && !NUMERIC_LITERAL.matches(value.trim())) {
            return "'$value"
        }
        return value
    }

    fun formatIsoKhartoum(epochMs: Long?): String {
        if (epochMs == null || epochMs <= 0L) return ""
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Africa/Khartoum")
        }
        return sdf.format(Date(epochMs))
    }

    fun formatDouble(value: Double?): String {
        if (value == null || !value.isFinite()) return ""
        return value.toString()
    }

    fun formatFloat(value: Float?): String {
        if (value == null || !value.isFinite()) return ""
        return value.toString()
    }

    fun buildUnifiedCsv(
        farms: List<Farm>,
        visits: List<Visit>,
        treatments: List<Treatment>,
        followUps: List<TreatmentFollowUp>,
        diagnoses: List<CsvDiagnosisRow>
    ): Pair<String, Int> {
        val farmsById = farms.associateBy { it.farmId }
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.append(REPORT_HEADERS.joinToString(",") { escapeCell(it) }).append("\r\n")

        var rowCount = 0
        fun appendRow(values: List<String?>) {
            sb.append(values.joinToString(",") { escapeCell(it) }).append("\r\n")
            rowCount++
        }

        farms.forEach { farm ->
            appendRow(
                listOf(
                    "FARM",
                    farm.farmId,
                    farm.farmId,
                    farm.shortCode,
                    farm.farmNameOrCode,
                    farm.state,
                    farm.locality,
                    "",
                    "",
                    formatIsoKhartoum(farm.registeredAtEpochMs),
                    formatIsoKhartoum(farm.plantingDateEpochMs),
                    farm.diagnosisSummaryStatus.arabicLabel,
                    farm.plantingDatePrecision?.arabicLabel.orEmpty(),
                    farm.potatoVariety.orEmpty(),
                    "",
                    farm.cropType,
                    formatDouble(farm.latitude),
                    formatDouble(farm.longitude),
                    formatFloat(farm.gpsAccuracyMeters),
                    farm.locationQuality?.arabicLabel.orEmpty(),
                    farm.syncStatus.arabicLabel,
                    farm.registeredByName,
                    farm.notes.orEmpty()
                )
            )
        }

        visits.forEach { visit ->
            val farm = farmsById[visit.farmId]
            appendRow(
                listOf(
                    "VISIT",
                    visit.visitId,
                    visit.farmId,
                    farm?.shortCode.orEmpty(),
                    farm?.farmNameOrCode.orEmpty(),
                    farm?.state.orEmpty(),
                    farm?.locality.orEmpty(),
                    visit.visitId,
                    "",
                    formatIsoKhartoum(visit.visitedAtEpochMs),
                    formatIsoKhartoum(visit.firstSymptomObservedAtEpochMs),
                    visit.symptomStatus.arabicLabel,
                    visit.expertReviewStatus.arabicLabel,
                    visit.growthStage.arabicLabel,
                    visit.symptomSeverity?.arabicLabel.orEmpty(),
                    "",
                    formatDouble(visit.latitude),
                    formatDouble(visit.longitude),
                    formatFloat(visit.gpsAccuracyMeters),
                    visit.locationQuality?.arabicLabel.orEmpty(),
                    visit.syncStatus.arabicLabel,
                    visit.recordedByName,
                    visit.notes.orEmpty()
                )
            )
        }

        diagnoses.forEach { diag ->
            val farm = farmsById[diag.farmId]
            appendRow(
                listOf(
                    "DIAGNOSIS",
                    diag.diagnosisId,
                    diag.farmId,
                    farm?.shortCode.orEmpty(),
                    farm?.farmNameOrCode.orEmpty(),
                    farm?.state.orEmpty(),
                    farm?.locality.orEmpty(),
                    diag.visitId,
                    "",
                    formatIsoKhartoum(diag.expertExaminedAtEpochMs),
                    formatIsoKhartoum(diag.diagnosisConfirmedAtEpochMs),
                    diag.diagnosisStatusLabel,
                    diag.diagnosisMethodLabel,
                    diag.conditionCategoryLabel,
                    diag.confidenceLevelLabel,
                    diag.diseaseOrStressName.orEmpty(),
                    "",
                    "",
                    "",
                    "",
                    "وارد للقراءة فقط",
                    diag.expertName.orEmpty(),
                    diag.expertNotes.orEmpty()
                )
            )
        }

        treatments.forEach { treatment ->
            val farm = farmsById[treatment.farmId]
            appendRow(
                listOf(
                    "TREATMENT",
                    treatment.treatmentId,
                    treatment.farmId,
                    farm?.shortCode.orEmpty(),
                    farm?.farmNameOrCode.orEmpty(),
                    farm?.state.orEmpty(),
                    farm?.locality.orEmpty(),
                    treatment.visitId.orEmpty(),
                    treatment.treatmentId,
                    formatIsoKhartoum(treatment.appliedAtEpochMs),
                    formatIsoKhartoum(treatment.plannedAtEpochMs),
                    treatment.status.arabicLabel,
                    treatment.source.arabicLabel,
                    treatment.treatmentType.arabicLabel,
                    treatment.dosage?.let { "$it ${treatment.dosageUnit.orEmpty()}".trim() }.orEmpty(),
                    treatment.productName.orEmpty(),
                    "",
                    "",
                    "",
                    "",
                    treatment.syncStatus.arabicLabel,
                    treatment.appliedByName.orEmpty(),
                    treatment.notes.orEmpty()
                )
            )
        }

        followUps.forEach { followUp ->
            val farm = farmsById[followUp.farmId]
            appendRow(
                listOf(
                    "FOLLOW_UP",
                    followUp.followUpId,
                    followUp.farmId,
                    farm?.shortCode.orEmpty(),
                    farm?.farmNameOrCode.orEmpty(),
                    farm?.state.orEmpty(),
                    farm?.locality.orEmpty(),
                    "",
                    followUp.treatmentId,
                    formatIsoKhartoum(followUp.followedUpAtEpochMs),
                    formatIsoKhartoum(followUp.nextFollowUpDueAtEpochMs),
                    followUp.outcome.arabicLabel,
                    followUp.symptomStatusAfter.arabicLabel,
                    "",
                    followUp.symptomSeverityAfter?.arabicLabel.orEmpty(),
                    "",
                    "",
                    "",
                    "",
                    "",
                    followUp.syncStatus.arabicLabel,
                    followUp.recordedByName,
                    followUp.observations
                )
            )
        }

        return sb.toString() to rowCount
    }
}

data class CsvDiagnosisRow(
    val diagnosisId: String,
    val farmId: String,
    val visitId: String,
    val diagnosisStatusLabel: String,
    val diseaseOrStressName: String?,
    val conditionCategoryLabel: String,
    val expertName: String?,
    val expertExaminedAtEpochMs: Long?,
    val diagnosisConfirmedAtEpochMs: Long?,
    val diagnosisMethodLabel: String,
    val confidenceLevelLabel: String,
    val expertNotes: String?
)

/**
 * Exports all structured records into a single Excel-compatible UTF-8-BOM CSV file
 * inside app-private `filesDir/exports/` with zero network access and zero data fabrication.
 */
class LocalCsvReportExporter(
    private val context: Context,
    private val database: AppDatabase
) {
    suspend fun exportUnifiedCsv(): CsvExportResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val farms = database.farmDao().getAllFarmsOnce().map { it.toDomain() }
        val visits = database.visitDao().getAllVisitsOnce().map { it.toDomain() }
        val treatments = database.treatmentDao().getAllTreatmentsOnce().map { it.toDomain() }
        val followUps = database.treatmentFollowUpDao().getAllFollowUpsOnce().map { it.toDomain() }
        val diagnoses = database.diagnosisDao().getAllDiagnosesOnce().map { row ->
            CsvDiagnosisRow(
                diagnosisId = row.diagnosisId,
                farmId = row.farmId,
                visitId = row.visitId,
                diagnosisStatusLabel = row.diagnosisStatus.arabicLabel,
                diseaseOrStressName = row.diseaseOrStressName,
                conditionCategoryLabel = row.conditionCategory.arabicLabel,
                expertName = row.expertName,
                expertExaminedAtEpochMs = row.expertExaminedAt,
                diagnosisConfirmedAtEpochMs = row.diagnosisConfirmedAt,
                diagnosisMethodLabel = row.diagnosisMethod.arabicLabel,
                confidenceLevelLabel = row.confidenceLevel.arabicLabel,
                expertNotes = row.expertNotes
            )
        }

        val (csvContent, rowCount) = CsvFormatter.buildUnifiedCsv(
            farms = farms,
            visits = visits,
            treatments = treatments,
            followUps = followUps,
            diagnoses = diagnoses
        )

        val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
        val formatter = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Africa/Khartoum")
        }
        val fileName = "potato_ews_report_${formatter.format(Date(now))}.csv"
        val outFile = File(exportsDir, fileName)
        val encoded = csvContent.toByteArray(Charsets.UTF_8)
        outFile.writeBytes(encoded)

        val sha256 = MessageDigest.getInstance("SHA-256")
            .digest(encoded)
            .joinToString("") { String.format(Locale.US, "%02x", it) }

        CsvExportResult(
            fileName = fileName,
            absolutePath = outFile.absolutePath,
            fileSizeBytes = outFile.length(),
            sha256Checksum = sha256,
            totalRows = rowCount
        )
    }
}
