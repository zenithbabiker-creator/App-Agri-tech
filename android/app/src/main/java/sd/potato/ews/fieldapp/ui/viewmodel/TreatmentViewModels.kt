package sd.potato.ews.fieldapp.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sd.potato.ews.fieldapp.core.datastore.AppPreferencesDataStore
import sd.potato.ews.fieldapp.core.id.UuidGenerator
import sd.potato.ews.fieldapp.core.media.PhotoStorageManager
import sd.potato.ews.fieldapp.domain.model.Diagnosis
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.FollowUpOutcome
import sd.potato.ews.fieldapp.domain.model.FollowUpPhoto
import sd.potato.ews.fieldapp.domain.model.SymptomSeverity
import sd.potato.ews.fieldapp.domain.model.SymptomStatus
import sd.potato.ews.fieldapp.domain.model.Treatment
import sd.potato.ews.fieldapp.domain.model.TreatmentDraft
import sd.potato.ews.fieldapp.domain.model.TreatmentFollowUp
import sd.potato.ews.fieldapp.domain.model.TreatmentFollowUpDraft
import sd.potato.ews.fieldapp.domain.model.TreatmentRules
import sd.potato.ews.fieldapp.domain.model.TreatmentSource
import sd.potato.ews.fieldapp.domain.model.TreatmentStatus
import sd.potato.ews.fieldapp.domain.model.TreatmentType
import sd.potato.ews.fieldapp.domain.model.Visit
import sd.potato.ews.fieldapp.domain.repository.FarmRepository
import sd.potato.ews.fieldapp.domain.repository.ReviewRepository
import sd.potato.ews.fieldapp.domain.repository.TreatmentRepository
import sd.potato.ews.fieldapp.domain.repository.VisitRepository
import java.io.File
import java.util.Locale

data class TreatmentListUiState(
    val isLoading: Boolean = true,
    val farm: Farm? = null,
    val treatments: List<Treatment> = emptyList()
)

class TreatmentListViewModel(
    farmId: String,
    farmRepository: FarmRepository,
    treatmentRepository: TreatmentRepository
) : ViewModel() {

    val uiState: StateFlow<TreatmentListUiState> = combine(
        farmRepository.observeFarmById(farmId),
        treatmentRepository.observeTreatmentsForFarm(farmId)
    ) { farm, treatments ->
        TreatmentListUiState(
            isLoading = false,
            farm = farm,
            treatments = treatments
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TreatmentListUiState()
    )
}

data class TreatmentEditorState(
    val isInitialized: Boolean = false,
    val treatmentId: String? = null,
    val visitId: String? = null,
    val diagnosisId: String? = null,
    val treatmentType: TreatmentType = TreatmentType.FUNGICIDE,
    val status: TreatmentStatus = TreatmentStatus.APPLIED,
    val source: TreatmentSource = TreatmentSource.UNKNOWN,
    val productName: String = "",
    val activeIngredient: String = "",
    val dosageText: String = "",
    val dosageUnit: String = "",
    val applicationMethod: String = "",
    val waterVolumeText: String = "",
    val targetAreaDescription: String = "",
    val appliedByName: String = "",
    val costSdgText: String = "",
    val weatherCondition: String = "",
    val plannedAtEpochMs: Long? = null,
    val appliedAtEpochMs: Long? = System.currentTimeMillis(),
    val notes: String = "",
    val isSaving: Boolean = false,
    val isSavingFollowUp: Boolean = false,
    val isSavingPhoto: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

data class TreatmentDetailUiState(
    val isLoading: Boolean = true,
    val farm: Farm? = null,
    val persistedTreatment: Treatment? = null,
    val availableVisits: List<Visit> = emptyList(),
    val availableDiagnoses: List<Diagnosis> = emptyList(),
    val followUps: List<TreatmentFollowUp> = emptyList(),
    val photosByFollowUpId: Map<String, List<FollowUpPhoto>> = emptyMap(),
    val editor: TreatmentEditorState = TreatmentEditorState()
)

private data class TreatmentLinksBundle(
    val farm: Farm? = null,
    val visits: List<Visit> = emptyList(),
    val diagnoses: List<Diagnosis> = emptyList()
)

private data class TreatmentFollowUpBundle(
    val followUps: List<TreatmentFollowUp> = emptyList(),
    val photos: List<FollowUpPhoto> = emptyList()
)

class TreatmentDetailViewModel(
    private val farmId: String,
    initialTreatmentId: String?,
    initialVisitId: String?,
    private val farmRepository: FarmRepository,
    private val visitRepository: VisitRepository,
    private val reviewRepository: ReviewRepository,
    private val treatmentRepository: TreatmentRepository,
    val photoStorageManager: PhotoStorageManager,
    private val preferencesDataStore: AppPreferencesDataStore
) : ViewModel() {

    private val editorFlow = MutableStateFlow(
        TreatmentEditorState(
            treatmentId = initialTreatmentId,
            visitId = initialVisitId
        )
    )
    private val activeTreatmentIdFlow = MutableStateFlow(initialTreatmentId)
    private val persistedTreatmentFlow = MutableStateFlow<Treatment?>(null)
    private val followUpsFlow = MutableStateFlow<List<TreatmentFollowUp>>(emptyList())
    private val followUpPhotosFlow = MutableStateFlow<List<FollowUpPhoto>>(emptyList())

    private val linksBundleFlow = combine(
        farmRepository.observeFarmById(farmId),
        visitRepository.observeVisitsForFarm(farmId),
        reviewRepository.observeDiagnosesForFarm(farmId)
    ) { farm, visits, diagnoses ->
        TreatmentLinksBundle(farm = farm, visits = visits, diagnoses = diagnoses)
    }

    private val followUpBundleFlow = combine(
        followUpsFlow,
        followUpPhotosFlow
    ) { followUps, photos ->
        TreatmentFollowUpBundle(followUps = followUps, photos = photos)
    }

    val uiState: StateFlow<TreatmentDetailUiState> = combine(
        linksBundleFlow,
        persistedTreatmentFlow,
        followUpBundleFlow,
        editorFlow
    ) { links, treatment, followUpBundle, editor ->
        TreatmentDetailUiState(
            isLoading = false,
            farm = links.farm,
            persistedTreatment = treatment,
            availableVisits = links.visits,
            availableDiagnoses = links.diagnoses,
            followUps = followUpBundle.followUps,
            photosByFollowUpId = followUpBundle.photos.groupBy { it.followUpId },
            editor = editor
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TreatmentDetailUiState()
    )

    init {
        if (!initialTreatmentId.isNullOrBlank()) {
            observeTreatmentData(initialTreatmentId)
        } else {
            editorFlow.update { it.copy(isInitialized = true) }
        }
    }

    private fun observeTreatmentData(treatmentId: String) {
        viewModelScope.launch {
            treatmentRepository.observeTreatmentById(treatmentId).collect { treatment ->
                persistedTreatmentFlow.value = treatment
                if (treatment != null && !editorFlow.value.isInitialized) {
                    editorFlow.update {
                        it.copy(
                            isInitialized = true,
                            treatmentId = treatment.treatmentId,
                            visitId = treatment.visitId,
                            diagnosisId = treatment.diagnosisId,
                            treatmentType = treatment.treatmentType,
                            status = treatment.status,
                            source = treatment.source,
                            productName = treatment.productName.orEmpty(),
                            activeIngredient = treatment.activeIngredient.orEmpty(),
                            dosageText = treatment.dosage?.let { d -> String.format(Locale.US, "%s", d) }.orEmpty(),
                            dosageUnit = treatment.dosageUnit.orEmpty(),
                            applicationMethod = treatment.applicationMethod.orEmpty(),
                            waterVolumeText = treatment.waterVolumeLiters?.let { w -> String.format(Locale.US, "%s", w) }.orEmpty(),
                            targetAreaDescription = treatment.targetAreaDescription.orEmpty(),
                            appliedByName = treatment.appliedByName.orEmpty(),
                            costSdgText = treatment.costSdg?.let { c -> String.format(Locale.US, "%s", c) }.orEmpty(),
                            weatherCondition = treatment.weatherCondition.orEmpty(),
                            plannedAtEpochMs = treatment.plannedAtEpochMs,
                            appliedAtEpochMs = treatment.appliedAtEpochMs,
                            notes = treatment.notes.orEmpty()
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            treatmentRepository.observeFollowUpsForTreatment(treatmentId).collect { list ->
                followUpsFlow.value = list
            }
        }
        viewModelScope.launch {
            treatmentRepository.observeFollowUpPhotosForTreatment(treatmentId).collect { list ->
                followUpPhotosFlow.value = list
            }
        }
    }

    fun updateEditor(transform: (TreatmentEditorState) -> TreatmentEditorState) {
        editorFlow.update { current ->
            transform(current).copy(errorMessage = null, successMessage = null)
        }
    }

    fun onCameraPermissionDenied() {
        editorFlow.update {
            it.copy(errorMessage = "لم يتم منح إذن الكاميرا لالتقاط صورة المتابعة.")
        }
    }

    private fun parseOptionalDouble(raw: String, fieldLabel: String): Result<Double?> {
        val cleaned = sd.potato.ews.fieldapp.core.util.NumericInputNormalizer.normalizeDecimal(raw)
        if (cleaned.isEmpty()) return Result.success(null)
        val parsed = cleaned.toDoubleOrNull()
        return if (parsed == null) {
            Result.failure(IllegalArgumentException("قيمة «$fieldLabel» يجب أن تكون رقماً صحيحاً"))
        } else {
            Result.success(parsed)
        }
    }

    fun saveTreatment() {
        viewModelScope.launch {
            val current = editorFlow.value
            val dosage = parseOptionalDouble(current.dosageText, "الجرعة").getOrElse { err ->
                editorFlow.update { it.copy(errorMessage = err.message) }
                return@launch
            }
            val waterVolume = parseOptionalDouble(current.waterVolumeText, "كمية المياه").getOrElse { err ->
                editorFlow.update { it.copy(errorMessage = err.message) }
                return@launch
            }
            val costSdg = parseOptionalDouble(current.costSdgText, "التكلفة").getOrElse { err ->
                editorFlow.update { it.copy(errorMessage = err.message) }
                return@launch
            }

            val draft = TreatmentDraft(
                existingTreatmentId = current.treatmentId,
                farmId = farmId,
                visitId = current.visitId,
                diagnosisId = current.diagnosisId,
                treatmentType = current.treatmentType,
                status = current.status,
                source = current.source,
                productName = current.productName,
                activeIngredient = current.activeIngredient,
                dosage = dosage,
                dosageUnit = current.dosageUnit,
                applicationMethod = current.applicationMethod,
                waterVolumeLiters = waterVolume,
                targetAreaDescription = current.targetAreaDescription,
                appliedByName = current.appliedByName,
                costSdg = costSdg,
                weatherCondition = current.weatherCondition,
                plannedAtEpochMs = current.plannedAtEpochMs,
                appliedAtEpochMs = current.appliedAtEpochMs,
                notes = current.notes
            )

            val linkedVisit = uiState.value.availableVisits.firstOrNull { it.visitId == current.visitId }
            val validationError = TreatmentRules.validateTreatmentDraft(
                draft = draft,
                linkedVisitAtEpochMs = linkedVisit?.visitedAtEpochMs
            )
            if (validationError != null) {
                editorFlow.update { it.copy(errorMessage = validationError) }
                return@launch
            }

            val prefs = preferencesDataStore.preferencesFlow.first()
            val installationId = preferencesDataStore.ensureInstallationId()
            if (prefs.representativeName.isBlank()) {
                editorFlow.update { it.copy(errorMessage = "يرجى تحديد اسم المندوب الزراعي في الإعدادات أولاً") }
                return@launch
            }

            editorFlow.update { it.copy(isSaving = true, errorMessage = null, successMessage = null) }
            treatmentRepository.saveTreatment(
                draft = draft,
                representativeName = prefs.representativeName,
                installationId = installationId
            ).onSuccess { saved ->
                val wasNew = activeTreatmentIdFlow.value.isNullOrBlank()
                activeTreatmentIdFlow.value = saved.treatmentId
                editorFlow.update {
                    it.copy(
                        isSaving = false,
                        treatmentId = saved.treatmentId,
                        successMessage = "تم حفظ سجل العلاج محلياً وتجهيزه للمزامنة"
                    )
                }
                if (wasNew) {
                    observeTreatmentData(saved.treatmentId)
                }
            }.onFailure { err ->
                editorFlow.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = err.message ?: "تعذر حفظ سجل العلاج"
                    )
                }
            }
        }
    }

    fun addFollowUp(
        followedUpAtEpochMs: Long,
        outcome: FollowUpOutcome,
        symptomStatusAfter: SymptomStatus,
        symptomSeverityAfter: SymptomSeverity?,
        observations: String,
        sideEffectsObserved: String?,
        nextFollowUpDueAtEpochMs: Long?
    ) {
        val treatmentId = activeTreatmentIdFlow.value ?: run {
            editorFlow.update { it.copy(errorMessage = "احفظ سجل العلاج أولاً قبل إضافة المتابعة") }
            return
        }

        viewModelScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            val installationId = preferencesDataStore.ensureInstallationId()
            editorFlow.update { it.copy(isSavingFollowUp = true, errorMessage = null, successMessage = null) }

            treatmentRepository.addFollowUp(
                draft = TreatmentFollowUpDraft(
                    farmId = farmId,
                    treatmentId = treatmentId,
                    followedUpAtEpochMs = followedUpAtEpochMs,
                    outcome = outcome,
                    symptomStatusAfter = symptomStatusAfter,
                    symptomSeverityAfter = symptomSeverityAfter,
                    observations = observations,
                    sideEffectsObserved = sideEffectsObserved,
                    nextFollowUpDueAtEpochMs = nextFollowUpDueAtEpochMs
                ),
                representativeName = prefs.representativeName,
                installationId = installationId
            ).onSuccess {
                editorFlow.update {
                    it.copy(
                        isSavingFollowUp = false,
                        successMessage = "تم تسجيل المتابعة الميدانية بنجاح (الملاحظة ظاهرية ولا تؤكد زوال المرض)"
                    )
                }
            }.onFailure { err ->
                editorFlow.update {
                    it.copy(
                        isSavingFollowUp = false,
                        errorMessage = err.message ?: "تعذر تسجيل المتابعة"
                    )
                }
            }
        }
    }

    fun saveFollowUpPhoto(
        followUpId: String,
        tempFile: File,
        notes: String?
    ) {
        val treatmentId = activeTreatmentIdFlow.value ?: return
        viewModelScope.launch {
            editorFlow.update { it.copy(isSavingPhoto = true, errorMessage = null, successMessage = null) }
            val prefs = preferencesDataStore.preferencesFlow.first()
            val installationId = preferencesDataStore.ensureInstallationId()
            val fileToken = UuidGenerator.generateUuidV7()

            val storedResult = runCatching {
                withContext(Dispatchers.IO) {
                    photoStorageManager.persistFollowUpPhoto(
                        tempFile = tempFile,
                        farmId = farmId,
                        treatmentId = treatmentId,
                        followUpId = followUpId,
                        photoId = fileToken
                    )
                }
            }

            storedResult.onFailure { err ->
                editorFlow.update {
                    it.copy(
                        isSavingPhoto = false,
                        errorMessage = err.message ?: "تعذر حفظ صورة المتابعة على الجهاز"
                    )
                }
                return@launch
            }

            val stored = storedResult.getOrThrow()
            treatmentRepository.attachFollowUpPhoto(
                farmId = farmId,
                treatmentId = treatmentId,
                followUpId = followUpId,
                localFilePath = stored.originalFile.absolutePath,
                compressedFilePath = stored.compressedFile?.absolutePath,
                fileSizeBytes = stored.fileSizeBytes,
                sha256Checksum = stored.sha256Checksum,
                notes = notes,
                representativeName = prefs.representativeName,
                installationId = installationId
            ).onSuccess {
                editorFlow.update {
                    it.copy(
                        isSavingPhoto = false,
                        successMessage = "تم حفظ صورة المتابعة محلياً بشكل منفصل عن صور الزيارة الأصلية"
                    )
                }
            }.onFailure { err ->
                editorFlow.update {
                    it.copy(
                        isSavingPhoto = false,
                        errorMessage = err.message ?: "تعذر ربط صورة المتابعة"
                    )
                }
            }
        }
    }
}
