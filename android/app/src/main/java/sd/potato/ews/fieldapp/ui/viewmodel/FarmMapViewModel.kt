package sd.potato.ews.fieldapp.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sd.potato.ews.fieldapp.core.datastore.AppPreferencesDataStore
import sd.potato.ews.fieldapp.core.geo.GeoJsonCodec
import sd.potato.ews.fieldapp.core.location.GeoFix
import sd.potato.ews.fieldapp.core.location.LocationCaptureProvider
import sd.potato.ews.fieldapp.core.location.LocationCaptureResult
import sd.potato.ews.fieldapp.domain.model.AffectedArea
import sd.potato.ews.fieldapp.domain.model.AffectedAreaDraft
import sd.potato.ews.fieldapp.domain.model.AffectedAreaType
import sd.potato.ews.fieldapp.domain.model.BoundarySource
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.FarmBoundary
import sd.potato.ews.fieldapp.domain.model.FarmBoundaryDraft
import sd.potato.ews.fieldapp.domain.model.GeoPoint
import sd.potato.ews.fieldapp.domain.model.GeometryType
import sd.potato.ews.fieldapp.domain.model.LocationQuality
import sd.potato.ews.fieldapp.domain.model.LocationQualityPolicy
import sd.potato.ews.fieldapp.domain.model.SpatialValidator
import sd.potato.ews.fieldapp.domain.repository.FarmRepository
import sd.potato.ews.fieldapp.domain.repository.SpatialRepository

enum class MapEditorMode(val arabicLabel: String) {
    FARM_BOUNDARY("حدود المزرعة"),
    AFFECTED_AREA("منطقة إصابة")
}

data class FarmMapEditorState(
    val mode: MapEditorMode = MapEditorMode.FARM_BOUNDARY,
    val geometryType: GeometryType = GeometryType.POLYGON,
    val tapToSketchEnabled: Boolean = true,
    val draftVertices: List<GeoPoint> = emptyList(),
    val boundaryLabel: String = "",
    val boundarySource: BoundarySource = BoundarySource.MAP_DRAW,
    val affectedAreaType: AffectedAreaType = AffectedAreaType.SYMPTOMATIC,
    val affectedDescription: String = "",
    val selectedQuality: LocationQuality = LocationQuality.APPROXIMATE_ONLY,
    val notes: String = "",
    val updateFarmPrimaryLocation: Boolean = false,
    val isCapturingGps: Boolean = false,
    val latestGpsFix: GeoFix? = null,
    val gpsError: String? = null,
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val saveSuccessMessage: String? = null
)

data class FarmMapUiState(
    val isLoading: Boolean = true,
    val farm: Farm? = null,
    val boundaries: List<FarmBoundary> = emptyList(),
    val affectedAreas: List<AffectedArea> = emptyList(),
    val editor: FarmMapEditorState = FarmMapEditorState()
) {
    /**
     * Resolves a stable reference origin for the offline coordinate grid.
     * Falls back to Khartoum reference origin ONLY for empty visual projection when no
     * farm coordinate or GPS fix exists yet — NEVER saved to the database as farm data.
     */
    val referenceOrigin: GeoPoint
        get() = farm?.let {
            if (it.latitude != null && it.longitude != null) {
                GeoPoint(it.latitude, it.longitude)
            } else null
        } ?: editor.latestGpsFix?.toGeoPoint()
            ?: editor.draftVertices.firstOrNull()
            ?: boundaries.firstOrNull()?.let { GeoPoint(it.centroidLat, it.centroidLon) }
            ?: affectedAreas.firstOrNull()?.let { GeoPoint(it.centroidLat, it.centroidLon) }
            ?: GeoPoint(latitude = 15.5007, longitude = 32.5599)

    val draftAreaHectares: Double?
        get() = if (editor.geometryType == GeometryType.POLYGON && editor.draftVertices.size >= 3) {
            GeoJsonCodec.computePolygonAreaHectares(editor.draftVertices)
        } else null
}

class FarmMapViewModel(
    private val farmId: String,
    private val visitId: String? = null,
    farmRepository: FarmRepository,
    private val spatialRepository: SpatialRepository,
    private val locationCaptureProvider: LocationCaptureProvider,
    private val preferencesDataStore: AppPreferencesDataStore
) : ViewModel() {

    private val editorState = MutableStateFlow(FarmMapEditorState())

    val uiState: StateFlow<FarmMapUiState> = combine(
        farmRepository.observeFarmById(farmId),
        spatialRepository.observeBoundariesForFarm(farmId),
        spatialRepository.observeAffectedAreasForFarm(farmId),
        editorState
    ) { farm, boundaries, affectedAreas, editor ->
        FarmMapUiState(
            isLoading = false,
            farm = farm,
            boundaries = boundaries,
            affectedAreas = affectedAreas,
            editor = editor
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FarmMapUiState()
    )

    fun updateEditor(transform: (FarmMapEditorState) -> FarmMapEditorState) {
        editorState.update { current ->
            transform(current).copy(saveError = null, saveSuccessMessage = null)
        }
    }

    fun onPermissionDenied() {
        editorState.update {
            it.copy(
                isCapturingGps = false,
                gpsError = "لم يتم منح إذن الموقع الجغرافي. يمكنك منحه من إعدادات التطبيق أو استخدام الرسم التقريبي."
            )
        }
    }

    fun captureCurrentGpsAndOptionallyAddVertex(addToDraft: Boolean) {
        viewModelScope.launch {
            editorState.update {
                it.copy(
                    isCapturingGps = true,
                    gpsError = null,
                    saveError = null,
                    saveSuccessMessage = null
                )
            }

            when (val result = locationCaptureProvider.captureSingleFix(timeoutMs = 15_000L)) {
                is LocationCaptureResult.Success -> {
                    val fix = result.fix
                    applyGpsFix(fix = fix, addToDraft = addToDraft)
                }
                LocationCaptureResult.PermissionDenied -> {
                    onPermissionDenied()
                }
                LocationCaptureResult.ProviderDisabled -> {
                    editorState.update {
                        it.copy(
                            isCapturingGps = false,
                            gpsError = "خدمة الموقع (GPS) متوقفة على الهاتف. فعّلها ثم اضغط إعادة المحاولة."
                        )
                    }
                }
                is LocationCaptureResult.Timeout -> {
                    editorState.update {
                        it.copy(
                            isCapturingGps = false,
                            latestGpsFix = result.lastKnownFix ?: it.latestGpsFix,
                            gpsError = if (result.lastKnownFix != null) {
                                "انتهت مهلة التقاط إشارة GPS جديدة — تم عرض آخر موقع معروف فقط (قد لا يكون دقيقاً)."
                            } else {
                                "انتهت مهلة التقاط إشارة GPS لضعف الإشارة. حاول في مكان مفتوح ثم أعد المحاولة."
                            }
                        )
                    }
                }
                is LocationCaptureResult.Error -> {
                    editorState.update {
                        it.copy(
                            isCapturingGps = false,
                            gpsError = result.arabicMessage
                        )
                    }
                }
            }
        }
    }

    private fun applyGpsFix(fix: GeoFix, addToDraft: Boolean) {
        editorState.update { current ->
            val newVertices = if (addToDraft) {
                when (current.geometryType) {
                    GeometryType.POINT -> listOf(fix.toGeoPoint())
                    GeometryType.POLYGON -> current.draftVertices + fix.toGeoPoint()
                }
            } else {
                current.draftVertices
            }
            val conservativeQuality = LocationQualityPolicy.suggestConservativeQuality(fix.accuracyMeters)
            current.copy(
                isCapturingGps = false,
                latestGpsFix = fix,
                draftVertices = newVertices,
                selectedQuality = if (addToDraft) conservativeQuality else current.selectedQuality,
                boundarySource = if (addToDraft && current.mode == MapEditorMode.FARM_BOUNDARY) {
                    BoundarySource.GPS_WALK
                } else {
                    current.boundarySource
                },
                gpsError = null
            )
        }
    }

    fun addSketchPoint(point: GeoPoint) {
        editorState.update { current ->
            val updatedVertices = when (current.geometryType) {
                GeometryType.POINT -> listOf(point)
                GeometryType.POLYGON -> current.draftVertices + point
            }
            val safeQuality = if (current.selectedQuality == LocationQuality.EXACT) {
                LocationQuality.APPROXIMATE_ONLY
            } else {
                current.selectedQuality
            }
            current.copy(
                draftVertices = updatedVertices,
                selectedQuality = safeQuality,
                boundarySource = if (current.mode == MapEditorMode.FARM_BOUNDARY &&
                    current.geometryType == GeometryType.POINT
                ) {
                    BoundarySource.APPROXIMATE_POINT_ONLY
                } else if (current.mode == MapEditorMode.FARM_BOUNDARY) {
                    BoundarySource.MAP_DRAW
                } else {
                    current.boundarySource
                },
                saveError = null,
                saveSuccessMessage = null
            )
        }
    }

    fun undoLastVertex() {
        editorState.update { current ->
            if (current.draftVertices.isEmpty()) current
            else current.copy(draftVertices = current.draftVertices.dropLast(1))
        }
    }

    fun clearDraftVertices() {
        editorState.update {
            it.copy(
                draftVertices = emptyList(),
                saveError = null,
                saveSuccessMessage = null
            )
        }
    }

    fun saveCurrentDraft() {
        val current = editorState.value
        val validationError = SpatialValidator.validateVertices(current.geometryType, current.draftVertices)
        if (validationError != null) {
            editorState.update { it.copy(saveError = validationError) }
            return
        }

        viewModelScope.launch {
            editorState.update { it.copy(isSaving = true, saveError = null, saveSuccessMessage = null) }
            val prefs = preferencesDataStore.preferencesFlow.first()
            val installationId = preferencesDataStore.ensureInstallationId()
            val repName = prefs.representativeName
            if (repName.isBlank()) {
                editorState.update {
                    it.copy(
                        isSaving = false,
                        saveError = "يرجى تحديد اسم المندوب الزراعي في الإعدادات أولاً"
                    )
                }
                return@launch
            }

            when (current.mode) {
                MapEditorMode.FARM_BOUNDARY -> {
                    val result = spatialRepository.saveFarmBoundary(
                        draft = FarmBoundaryDraft(
                            farmId = farmId,
                            label = current.boundaryLabel,
                            geometryType = current.geometryType,
                            vertices = current.draftVertices,
                            source = current.boundarySource,
                            quality = current.selectedQuality,
                            notes = current.notes,
                            updateFarmPrimaryLocation = current.updateFarmPrimaryLocation
                        ),
                        representativeName = repName,
                        installationId = installationId
                    )
                    result.onSuccess {
                        editorState.update {
                            it.copy(
                                isSaving = false,
                                draftVertices = emptyList(),
                                boundaryLabel = "",
                                notes = "",
                                updateFarmPrimaryLocation = false,
                                saveSuccessMessage = "تم حفظ حدود المزرعة محلياً بصيغة GeoJSON وإضافتها لطابور المزامنة"
                            )
                        }
                    }.onFailure { err ->
                        editorState.update {
                            it.copy(
                                isSaving = false,
                                saveError = err.message ?: "تعذر حفظ حدود المزرعة"
                            )
                        }
                    }
                }
                MapEditorMode.AFFECTED_AREA -> {
                    val result = spatialRepository.saveAffectedArea(
                        draft = AffectedAreaDraft(
                            farmId = farmId,
                            visitId = visitId,
                            areaType = current.affectedAreaType,
                            geometryType = current.geometryType,
                            vertices = current.draftVertices,
                            drawingQuality = current.selectedQuality,
                            description = current.affectedDescription,
                            notes = current.notes
                        ),
                        representativeName = repName,
                        installationId = installationId
                    )
                    result.onSuccess {
                        editorState.update {
                            it.copy(
                                isSaving = false,
                                draftVertices = emptyList(),
                                affectedDescription = "",
                                notes = "",
                                saveSuccessMessage = "تم تسجيل منطقة الإصابة في السجل الزمني المحلي دون استبدال المناطق السابقة"
                            )
                        }
                    }.onFailure { err ->
                        editorState.update {
                            it.copy(
                                isSaving = false,
                                saveError = err.message ?: "تعذر حفظ منطقة الإصابة"
                            )
                        }
                    }
                }
            }
        }
    }
}
