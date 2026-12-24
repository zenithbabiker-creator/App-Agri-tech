package sd.potato.ews.fieldapp.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import sd.potato.ews.fieldapp.core.datastore.AppPreferencesDataStore
import sd.potato.ews.fieldapp.core.location.LocationCaptureProvider
import sd.potato.ews.fieldapp.core.location.LocationCaptureResult
import sd.potato.ews.fieldapp.domain.model.BoundarySource
import sd.potato.ews.fieldapp.domain.model.FarmDraft
import sd.potato.ews.fieldapp.domain.model.FarmValidationErrors
import sd.potato.ews.fieldapp.domain.model.FarmValidator
import sd.potato.ews.fieldapp.domain.model.LocationQuality
import sd.potato.ews.fieldapp.domain.model.LocationQualityPolicy
import sd.potato.ews.fieldapp.domain.model.PlantingDatePrecision
import sd.potato.ews.fieldapp.domain.repository.FarmRepository

data class RegisterFarmUiState(
    val isEditMode: Boolean = false,
    val isInitialized: Boolean = false,
    val isSaving: Boolean = false,
    val existingFarmId: String? = null,
    val existingShortCode: String? = null,
    val farmNameOrCode: String = "",
    val farmerNameOrIdentifier: String = "",
    val state: String = "",
    val locality: String = "",
    val areaName: String = "",
    val latitudeInput: String = "",
    val longitudeInput: String = "",
    val gpsAccuracyInput: String = "",
    val locationQuality: LocationQuality? = null,
    val locationCapturedAtEpochMs: Long? = null,
    val locationProviderName: String? = null,
    val isCapturingGps: Boolean = false,
    val gpsStatusMessage: String? = null,
    val gpsErrorMessage: String? = null,
    val farmAreaHectaresInput: String = "",
    val boundarySource: BoundarySource? = null,
    val boundaryQuality: LocationQuality? = null,
    val plantingDateEpochMs: Long? = null,
    val plantingDatePrecision: PlantingDatePrecision? = null,
    val plantingDateSource: String = "",
    val cropType: String = "بطاطس",
    val potatoVariety: String = "",
    val notes: String = "",
    val validationErrors: FarmValidationErrors = FarmValidationErrors(),
    val saveError: String? = null,
    val savedFarmId: String? = null
)

class RegisterFarmViewModel(
    private val farmRepository: FarmRepository,
    private val preferencesDataStore: AppPreferencesDataStore,
    private val locationCaptureProvider: LocationCaptureProvider,
    private val editingFarmId: String? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        RegisterFarmUiState(
            isEditMode = !editingFarmId.isNullOrBlank(),
            existingFarmId = editingFarmId
        )
    )
    val uiState: StateFlow<RegisterFarmUiState> = _uiState.asStateFlow()

    init {
        loadInitialState()
    }

    private fun loadInitialState() {
        viewModelScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            if (!editingFarmId.isNullOrBlank()) {
                val existing = farmRepository.observeFarmById(editingFarmId).first()
                if (existing != null) {
                    _uiState.update {
                        it.copy(
                            isInitialized = true,
                            existingFarmId = existing.farmId,
                            existingShortCode = existing.shortCode,
                            farmNameOrCode = existing.farmNameOrCode,
                            farmerNameOrIdentifier = existing.farmerNameOrIdentifier.orEmpty(),
                            state = existing.state,
                            locality = existing.locality,
                            areaName = existing.areaName,
                            latitudeInput = existing.latitude?.toString().orEmpty(),
                            longitudeInput = existing.longitude?.toString().orEmpty(),
                            gpsAccuracyInput = existing.gpsAccuracyMeters?.toString().orEmpty(),
                            locationQuality = existing.locationQuality,
                            locationCapturedAtEpochMs = existing.locationCapturedAtEpochMs,
                            farmAreaHectaresInput = existing.farmAreaHectares?.toString().orEmpty(),
                            boundarySource = existing.boundarySource,
                            boundaryQuality = existing.boundaryQuality,
                            plantingDateEpochMs = existing.plantingDateEpochMs,
                            plantingDatePrecision = existing.plantingDatePrecision,
                            plantingDateSource = existing.plantingDateSource.orEmpty(),
                            cropType = existing.cropType,
                            potatoVariety = existing.potatoVariety.orEmpty(),
                            notes = existing.notes.orEmpty()
                        )
                    }
                    return@launch
                }
            }
            _uiState.update {
                it.copy(
                    isInitialized = true,
                    state = it.state.ifBlank { prefs.defaultState }
                )
            }
        }
    }

    fun updateField(transform: (RegisterFarmUiState) -> RegisterFarmUiState) {
        _uiState.update { current ->
            transform(current).copy(saveError = null)
        }
    }

    fun onLocationPermissionDenied() {
        _uiState.update {
            it.copy(
                isCapturingGps = false,
                gpsErrorMessage = "لم يُمنح إذن الموقع. يمكنك المحاولة مرة أخرى أو إدخال الإحداثيات لاحقاً."
            )
        }
    }

    fun captureCurrentGps() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCapturingGps = true,
                    gpsErrorMessage = null,
                    gpsStatusMessage = null
                )
            }
            when (val result = locationCaptureProvider.captureSingleFix(timeoutMs = 15_000L)) {
                is LocationCaptureResult.Success -> {
                    val fix = result.fix
                    val suggested = LocationQualityPolicy.suggestConservativeQuality(fix.accuracyMeters)
                    _uiState.update {
                        it.copy(
                            isCapturingGps = false,
                            latitudeInput = String.format(java.util.Locale.US, "%.6f", fix.latitude),
                            longitudeInput = String.format(java.util.Locale.US, "%.6f", fix.longitude),
                            gpsAccuracyInput = fix.accuracyMeters?.let { a -> String.format(java.util.Locale.US, "%.1f", a) }.orEmpty(),
                            locationQuality = suggested,
                            locationCapturedAtEpochMs = fix.capturedAtEpochMs,
                            locationProviderName = fix.providerName,
                            gpsStatusMessage = "تم التقاط الإحداثيات من (${fix.providerName}). الجودة المقترحة: ${suggested.arabicLabel} (لن تُرقّى تلقائياً إلى دقيقة).",
                            gpsErrorMessage = null
                        )
                    }
                }
                LocationCaptureResult.PermissionDenied -> onLocationPermissionDenied()
                LocationCaptureResult.ProviderDisabled -> {
                    _uiState.update {
                        it.copy(
                            isCapturingGps = false,
                            gpsErrorMessage = "خدمة GPS متوقفة على الجهاز. فعّلها ثم اضغط إعادة المحاولة."
                        )
                    }
                }
                is LocationCaptureResult.Timeout -> {
                    _uiState.update {
                        it.copy(
                            isCapturingGps = false,
                            gpsErrorMessage = "انتهت مهلة التقاط GPS لضعف الإشارة. تحرك إلى مكان مفتوح ثم أعد المحاولة."
                        )
                    }
                }
                is LocationCaptureResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isCapturingGps = false,
                            gpsErrorMessage = result.arabicMessage
                        )
                    }
                }
            }
        }
    }

    fun saveFarm() {
        val state = _uiState.value
        val draft = FarmDraft(
            existingFarmId = state.existingFarmId,
            farmNameOrCode = state.farmNameOrCode,
            farmerNameOrIdentifier = state.farmerNameOrIdentifier,
            state = state.state,
            locality = state.locality,
            areaName = state.areaName,
            latitudeInput = state.latitudeInput,
            longitudeInput = state.longitudeInput,
            gpsAccuracyInput = state.gpsAccuracyInput,
            locationQuality = state.locationQuality,
            farmAreaHectaresInput = state.farmAreaHectaresInput,
            boundarySource = state.boundarySource,
            boundaryQuality = state.boundaryQuality,
            plantingDateEpochMs = state.plantingDateEpochMs,
            plantingDatePrecision = state.plantingDatePrecision,
            plantingDateSource = state.plantingDateSource,
            cropType = state.cropType,
            potatoVariety = state.potatoVariety,
            notes = state.notes
        )

        val errors = FarmValidator.validate(draft)
        if (errors.hasErrors) {
            _uiState.update {
                it.copy(
                    validationErrors = errors,
                    saveError = "يرجى تصحيح الحقول المحددة باللون الأحمر قبل الحفظ"
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, validationErrors = FarmValidationErrors(), saveError = null) }
            val prefs = preferencesDataStore.preferencesFlow.first()
            val installationId = preferencesDataStore.ensureInstallationId()
            val repName = prefs.representativeName

            if (repName.isBlank()) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveError = "لم يتم تحديد اسم المندوب الزراعي في الإعدادات بعد"
                    )
                }
                return@launch
            }

            val result = farmRepository.saveFarm(
                draft = draft,
                representativeName = repName,
                installationId = installationId
            )

            result.onSuccess { savedFarm ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        savedFarmId = savedFarm.farmId
                    )
                }
            }.onFailure { throwable ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveError = throwable.message ?: "حدث خطأ غير متوقع أثناء الحفظ المحلي"
                    )
                }
            }
        }
    }
}
