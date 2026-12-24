package sd.potato.ews.fieldapp.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sd.potato.ews.fieldapp.core.export.LocalFileSharer
import sd.potato.ews.fieldapp.core.geo.FarmGeoJsonExporter
import sd.potato.ews.fieldapp.domain.model.AuditLogEntry
import sd.potato.ews.fieldapp.domain.model.Diagnosis
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.FarmSpatialSummary
import sd.potato.ews.fieldapp.domain.model.FarmTreatmentsSummary
import sd.potato.ews.fieldapp.domain.model.FarmVisitsSummary
import sd.potato.ews.fieldapp.domain.model.ReviewRequest
import sd.potato.ews.fieldapp.domain.model.SyncQueueItem
import sd.potato.ews.fieldapp.domain.repository.FarmRepository
import sd.potato.ews.fieldapp.domain.repository.ReviewRepository
import sd.potato.ews.fieldapp.domain.repository.SpatialRepository
import sd.potato.ews.fieldapp.domain.repository.TreatmentRepository
import sd.potato.ews.fieldapp.domain.repository.VisitRepository
import java.io.File

data class FarmDetailUiState(
    val isLoading: Boolean = true,
    val farm: Farm? = null,
    val spatialSummary: FarmSpatialSummary = FarmSpatialSummary(),
    val visitsSummary: FarmVisitsSummary = FarmVisitsSummary(),
    val treatmentsSummary: FarmTreatmentsSummary = FarmTreatmentsSummary(),
    val diagnoses: List<Diagnosis> = emptyList(),
    val reviewRequests: List<ReviewRequest> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList(),
    val syncQueueItems: List<SyncQueueItem> = emptyList(),
    val isExportingGeoJson: Boolean = false,
    val exportMessage: String? = null,
    val exportError: String? = null
)

class FarmDetailViewModel(
    private val farmId: String,
    private val farmRepository: FarmRepository,
    private val spatialRepository: SpatialRepository,
    visitRepository: VisitRepository,
    reviewRepository: ReviewRepository,
    treatmentRepository: TreatmentRepository
) : ViewModel() {

    private val isExportingGeoJson = MutableStateFlow(false)
    private val exportMessage = MutableStateFlow<String?>(null)
    private val exportError = MutableStateFlow<String?>(null)

    private val visitsAndTreatmentsFlow = combine(
        visitRepository.observeVisitsSummaryForFarm(farmId),
        treatmentRepository.observeTreatmentsSummaryForFarm(farmId)
    ) { visitsSummary, treatmentsSummary ->
        Pair(visitsSummary, treatmentsSummary)
    }

    private val reviewBundleFlow = combine(
        reviewRepository.observeDiagnosesForFarm(farmId),
        reviewRepository.observeReviewRequestsForFarm(farmId)
    ) { diagnoses, requests ->
        Pair(diagnoses, requests)
    }

    private val logsAndQueueFlow = combine(
        farmRepository.observeAuditLogsForEntity(farmId),
        farmRepository.observeSyncQueueForEntity(farmId)
    ) { logs, queueItems ->
        Pair(logs, queueItems)
    }

    private val exportStateFlow = combine(
        isExportingGeoJson,
        exportMessage,
        exportError
    ) { exporting, message, error ->
        Triple(exporting, message, error)
    }

    private val coreBundleFlow = combine(
        farmRepository.observeFarmById(farmId),
        spatialRepository.observeSpatialSummaryForFarm(farmId),
        visitsAndTreatmentsFlow,
        reviewBundleFlow
    ) { farm, spatialSummary, visitsAndTreatments, reviewBundle ->
        CoreFarmBundle(farm, spatialSummary, visitsAndTreatments, reviewBundle)
    }

    val uiState: StateFlow<FarmDetailUiState> = combine(
        coreBundleFlow,
        logsAndQueueFlow,
        exportStateFlow
    ) { core, logsAndQueue, exportState ->
        FarmDetailUiState(
            isLoading = false,
            farm = core.farm,
            spatialSummary = core.spatialSummary,
            visitsSummary = core.visitsAndTreatments.first,
            treatmentsSummary = core.visitsAndTreatments.second,
            diagnoses = core.reviewBundle.first,
            reviewRequests = core.reviewBundle.second,
            auditLogs = logsAndQueue.first,
            syncQueueItems = logsAndQueue.second,
            isExportingGeoJson = exportState.first,
            exportMessage = exportState.second,
            exportError = exportState.third
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FarmDetailUiState()
    )

    fun exportAndShareGeoJson(context: Context) {
        if (isExportingGeoJson.value) return
        val currentFarm = uiState.value.farm ?: return
        viewModelScope.launch {
            isExportingGeoJson.value = true
            exportMessage.value = null
            exportError.value = null
            runCatching {
                val result = withContext(Dispatchers.IO) {
                    val boundaries = spatialRepository.observeBoundariesForFarm(farmId).first()
                    val affectedAreas = spatialRepository.observeAffectedAreasForFarm(farmId).first()
                    FarmGeoJsonExporter.writeToExportsDir(
                        exportsDir = File(context.applicationContext.filesDir, "exports"),
                        farm = currentFarm,
                        boundaries = boundaries,
                        affectedAreas = affectedAreas
                    )
                }
                result
            }.onSuccess { result ->
                if (result.featureCount == 0) {
                    exportError.value = "لا توجد إحداثيات أو مضلعات محفوظة لهذه المزرعة لتصديرها (لا تُصنع إحداثيات افتراضية)."
                } else {
                    exportMessage.value = "تم تصدير ${result.fileName} (${result.featureCount} معالم جغرافية)."
                    LocalFileSharer.shareExportedFile(
                        context = context,
                        absolutePath = result.absolutePath,
                        mimeType = "application/geo+json",
                        chooserTitle = "مشاركة ملف GeoJSON للمزرعة"
                    ).onFailure { shareErr ->
                        exportError.value = "تم حفظ الملف لكن تعذر فتح نافذة المشاركة: ${shareErr.message}"
                    }
                }
            }.onFailure { err ->
                exportError.value = "تعذر تصدير ملف GeoJSON: ${err.message ?: "خطأ غير متوقع"}"
            }
            isExportingGeoJson.value = false
        }
    }

    private data class CoreFarmBundle(
        val farm: Farm?,
        val spatialSummary: FarmSpatialSummary,
        val visitsAndTreatments: Pair<FarmVisitsSummary, FarmTreatmentsSummary>,
        val reviewBundle: Pair<List<Diagnosis>, List<ReviewRequest>>
    )
}
