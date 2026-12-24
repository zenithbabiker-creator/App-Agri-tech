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
import sd.potato.ews.fieldapp.core.location.LocationCaptureProvider
import sd.potato.ews.fieldapp.core.location.LocationCaptureResult
import sd.potato.ews.fieldapp.core.media.PhotoStorageManager
import sd.potato.ews.fieldapp.data.local.dao.VisitPhotoDao
import sd.potato.ews.fieldapp.data.mapper.toDomain
import sd.potato.ews.fieldapp.domain.model.Diagnosis
import sd.potato.ews.fieldapp.domain.model.ExpertReview
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.FieldListFilters
import sd.potato.ews.fieldapp.domain.model.LocationQuality
import sd.potato.ews.fieldapp.domain.model.LocationQualityPolicy
import sd.potato.ews.fieldapp.domain.model.PhotoSlotType
import sd.potato.ews.fieldapp.domain.model.PotatoGrowthStage
import sd.potato.ews.fieldapp.domain.model.ReviewRequest
import sd.potato.ews.fieldapp.domain.model.SymptomCategory
import sd.potato.ews.fieldapp.domain.model.SymptomSeverity
import sd.potato.ews.fieldapp.domain.model.SymptomStatus
import sd.potato.ews.fieldapp.domain.model.Visit
import sd.potato.ews.fieldapp.domain.model.VisitDraft
import sd.potato.ews.fieldapp.domain.model.VisitPhoto
import sd.potato.ews.fieldapp.domain.model.VisitRules
import sd.potato.ews.fieldapp.domain.model.VisitSymptom
import sd.potato.ews.fieldapp.domain.model.VisitSymptomDraft
import sd.potato.ews.fieldapp.domain.repository.FarmRepository
import sd.potato.ews.fieldapp.domain.repository.ReviewRepository
import sd.potato.ews.fieldapp.domain.repository.VisitRepository
import java.io.File

data class VisitListUiState(
    val isLoading: Boolean = true,
    val farm: Farm? = null,
    val visits: List<Visit> = emptyList(),
    val filledPhotoSlotsByVisitId: Map<String, Int> = emptyMap()
)

class VisitListViewModel(
    farmId: String,
    farmRepository: FarmRepository,
    visitRepository: VisitRepository,
    visitPhotoDao: VisitPhotoDao
) : ViewModel() {

    val uiState: StateFlow<VisitListUiState> = combine(
        farmRepository.observeFarmById(farmId),
        visitRepository.observeVisitsForFarm(farmId),
        visitPhotoDao.observeActivePhotosForFarm(farmId)
    ) { farm, visits, photoEntities ->
        val slotCounts = FieldListFilters.computeFilledPhotoSlots(
            photoEntities.map { it.toDomain() }
        )
        VisitListUiState(
            isLoading = false,
            farm = farm,
            visits = visits,
            filledPhotoSlotsByVisitId = slotCounts
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VisitListUiState()
    )
}

data class VisitEditorState(
    val isInitialized: Boolean = false,
    val visitId: String? = null,
    val visitedAtEpochMs: Long = System.currentTimeMillis(),
    val latitude: Double? = null,
    val longitude: Double? = null,
    val gpsAccuracyMeters: Float? = null,
    val locationQuality: LocationQuality? = null,
    val locationCapturedAtEpochMs: Long? = null,
    val isCapturingGps: Boolean = false,
    val gpsMessage: String? = null,
    val growthStage: PotatoGrowthStage = PotatoGrowthStage.UNKNOWN,
    val symptomStatus: SymptomStatus = SymptomStatus.UNKNOWN,
    val symptomSeverity: SymptomSeverity? = null,
    val firstSymptomObservedAtEpochMs: Long? = null,
    val notes: String = "",
    val markReadyForExpert: Boolean = false,
    val isSavingVisit: Boolean = false,
    val isSavingPhoto: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

data class VisitDetailUiState(
    val isLoading: Boolean = true,
    val farm: Farm? = null,
    val persistedVisit: Visit? = null,
    val symptoms: List<VisitSymptom> = emptyList(),
    val photosBySlot: Map<PhotoSlotType, VisitPhoto> = emptyMap(),
    val diagnoses: List<Diagnosis> = emptyList(),
    val expertReviews: List<ExpertReview> = emptyList(),
    val reviewRequests: List<ReviewRequest> = emptyList(),
    val editor: VisitEditorState = VisitEditorState()
) {
    val activePhotoCount: Int get() = photosBySlot.size
}

private data class VisitReviewBundle(
    val diagnoses: List<Diagnosis> = emptyList(),
    val expertReviews: List<ExpertReview> = emptyList(),
    val reviewRequests: List<ReviewRequest> = emptyList()
)

class VisitDetailViewModel(
    private val farmId: String,
    initialVisitId: String?,
    private val farmRepository: FarmRepository,
    private val visitRepository: VisitRepository,
    private val reviewRepository: ReviewRepository,
    private val locationCaptureProvider: LocationCaptureProvider,
    val photoStorageManager: PhotoStorageManager,
    private val preferencesDataStore: AppPreferencesDataStore
) : ViewModel() {

    private val editorFlow = MutableStateFlow(
        VisitEditorState(visitId = initialVisitId)
    )
    private val activeVisitIdFlow = MutableStateFlow(initialVisitId)
    private val persistedVisitFlow = MutableStateFlow<Visit?>(null)
    private val symptomsFlow = MutableStateFlow<List<VisitSymptom>>(emptyList())
    private val photosFlow = MutableStateFlow<List<VisitPhoto>>(emptyList())
    private val diagnosesFlow = MutableStateFlow<List<Diagnosis>>(emptyList())
    private val expertReviewsFlow = MutableStateFlow<List<ExpertReview>>(emptyList())
    private val reviewRequestsFlow = MutableStateFlow<List<ReviewRequest>>(emptyList())

    private val reviewBundleFlow = combine(
        diagnosesFlow,
        expertReviewsFlow,
        reviewRequestsFlow
    ) { diagnoses, expertReviews, reviewRequests ->
        VisitReviewBundle(
            diagnoses = diagnoses,
            expertReviews = expertReviews,
            reviewRequests = reviewRequests
        )
    }

    private val visitDataFlow = combine(
        persistedVisitFlow,
        symptomsFlow,
        photosFlow,
        reviewBundleFlow
    ) { visit, symptoms, photos, reviewBundle ->
        Triple(visit, Pair(symptoms, photos), reviewBundle)
    }

    val uiState: StateFlow<VisitDetailUiState> = combine(
        farmRepository.observeFarmById(farmId),
        visitDataFlow,
        editorFlow
    ) { farm, visitData, editor ->
        val (visit, symptomsAndPhotos, reviewBundle) = visitData
        VisitDetailUiState(
            isLoading = false,
            farm = farm,
            persistedVisit = visit,
            symptoms = symptomsAndPhotos.first,
            photosBySlot = symptomsAndPhotos.second.associateBy { it.slotType },
            diagnoses = reviewBundle.diagnoses,
            expertReviews = reviewBundle.expertReviews,
            reviewRequests = reviewBundle.reviewRequests,
            editor = editor
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VisitDetailUiState()
    )

    init {
        if (!initialVisitId.isNullOrBlank()) {
            observeVisitData(initialVisitId)
        } else {
            editorFlow.update { it.copy(isInitialized = true) }
        }
    }

    private fun observeVisitData(visitId: String) {
        viewModelScope.launch {
            visitRepository.observeVisitById(visitId).collect { visit ->
                persistedVisitFlow.value = visit
                if (visit != null && !editorFlow.value.isInitialized) {
                    editorFlow.update {
                        it.copy(
                            isInitialized = true,
                            visitId = visit.visitId,
                            visitedAtEpochMs = visit.visitedAtEpochMs,
                            latitude = visit.latitude,
                            longitude = visit.longitude,
                            gpsAccuracyMeters = visit.gpsAccuracyMeters,
                            locationQuality = visit.locationQuality,
                            locationCapturedAtEpochMs = visit.locationCapturedAtEpochMs,
                            growthStage = visit.growthStage,
                            symptomStatus = visit.symptomStatus,
                            symptomSeverity = visit.symptomSeverity,
                            firstSymptomObservedAtEpochMs = visit.firstSymptomObservedAtEpochMs,
                            notes = visit.notes.orEmpty(),
                            markReadyForExpert = visit.expertReviewStatus.name != "LOCAL_DRAFT"
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            visitRepository.observeSymptomsForVisit(visitId).collect { list ->
                symptomsFlow.value = list
            }
        }
        viewModelScope.launch {
            visitRepository.observeActivePhotosForVisit(visitId).collect { list ->
                photosFlow.value = list
            }
        }
        viewModelScope.launch {
            reviewRepository.observeDiagnosesForVisit(visitId).collect { list ->
                diagnosesFlow.value = list
            }
        }
        viewModelScope.launch {
            reviewRepository.observeExpertReviewsForVisit(visitId).collect { list ->
                expertReviewsFlow.value = list
            }
        }
        viewModelScope.launch {
            reviewRepository.observeReviewRequestsForFarm(farmId).collect { list ->
                reviewRequestsFlow.value = list.filter { it.visitId == visitId }
            }
        }
    }

    fun updateEditor(transform: (VisitEditorState) -> VisitEditorState) {
        editorFlow.update { current ->
            transform(current).copy(errorMessage = null, successMessage = null)
        }
    }

    fun onLocationPermissionDenied() {
        editorFlow.update {
            it.copy(
                isCapturingGps = false,
                errorMessage = "لم يتم منح إذن الموقع الجغرافي. يمكنك المتابعة وحفظ الزيارة بدون GPS مؤقتاً."
            )
        }
    }

    fun onCameraPermissionDenied() {
        editorFlow.update {
            it.copy(
                errorMessage = "لم يتم منح إذن الكاميرا. امنح الإذن لالتقاط صور التوثيق الست."
            )
        }
    }

    fun captureVisitGps() {
        viewModelScope.launch {
            editorFlow.update {
                it.copy(isCapturingGps = true, errorMessage = null, gpsMessage = null)
            }
            when (val result = locationCaptureProvider.captureSingleFix(timeoutMs = 15_000L)) {
                is LocationCaptureResult.Success -> {
                    val fix = result.fix
                    val suggested = LocationQualityPolicy.suggestConservativeQuality(fix.accuracyMeters)
                    editorFlow.update {
                        it.copy(
                            isCapturingGps = false,
                            latitude = fix.latitude,
                            longitude = fix.longitude,
                            gpsAccuracyMeters = fix.accuracyMeters,
                            locationQuality = suggested,
                            locationCapturedAtEpochMs = fix.capturedAtEpochMs,
                            gpsMessage = "تم التقاط موقع الزيارة من (${fix.providerName}) — الجودة المقترحة: ${suggested.arabicLabel}"
                        )
                    }
                }
                LocationCaptureResult.PermissionDenied -> onLocationPermissionDenied()
                LocationCaptureResult.ProviderDisabled -> {
                    editorFlow.update {
                        it.copy(
                            isCapturingGps = false,
                            errorMessage = "خدمة GPS متوقفة على الجهاز. فعّلها ثم أعد المحاولة."
                        )
                    }
                }
                is LocationCaptureResult.Timeout -> {
                    editorFlow.update {
                        it.copy(
                            isCapturingGps = false,
                            errorMessage = "انتهت مهلة التقاط GPS لضعف الإشارة. حاول في مكان مفتوح ثم أعد المحاولة."
                        )
                    }
                }
                is LocationCaptureResult.Error -> {
                    editorFlow.update {
                        it.copy(isCapturingGps = false, errorMessage = result.arabicMessage)
                    }
                }
            }
        }
    }

    fun saveVisit(markReadyForExpert: Boolean = editorFlow.value.markReadyForExpert) {
        viewModelScope.launch {
            saveVisitInternal(markReadyForExpert = markReadyForExpert)
        }
    }

    private suspend fun saveVisitInternal(markReadyForExpert: Boolean): String? {
        val current = editorFlow.value
        val dateErr = VisitRules.validateVisitDates(
            visitedAtEpochMs = current.visitedAtEpochMs,
            firstSymptomObservedAtEpochMs = current.firstSymptomObservedAtEpochMs
        )
        if (dateErr != null) {
            editorFlow.update { it.copy(errorMessage = dateErr) }
            return null
        }

        val prefs = preferencesDataStore.preferencesFlow.first()
        val installationId = preferencesDataStore.ensureInstallationId()
        if (prefs.representativeName.isBlank()) {
            editorFlow.update { it.copy(errorMessage = "يرجى تحديد اسم المندوب الزراعي في الإعدادات أولاً") }
            return null
        }

        editorFlow.update { it.copy(isSavingVisit = true, errorMessage = null, successMessage = null) }
        val result = visitRepository.saveVisit(
            draft = VisitDraft(
                existingVisitId = current.visitId,
                farmId = farmId,
                visitedAtEpochMs = current.visitedAtEpochMs,
                latitude = current.latitude,
                longitude = current.longitude,
                gpsAccuracyMeters = current.gpsAccuracyMeters,
                locationQuality = current.locationQuality,
                locationCapturedAtEpochMs = current.locationCapturedAtEpochMs,
                growthStage = current.growthStage,
                symptomStatus = current.symptomStatus,
                symptomSeverity = current.symptomSeverity,
                firstSymptomObservedAtEpochMs = current.firstSymptomObservedAtEpochMs,
                notes = current.notes,
                markReadyForExpert = markReadyForExpert
            ),
            representativeName = prefs.representativeName,
            installationId = installationId
        )

        return result.fold(
            onSuccess = { saved ->
                val wasNew = activeVisitIdFlow.value.isNullOrBlank()
                activeVisitIdFlow.value = saved.visitId
                editorFlow.update {
                    it.copy(
                        isSavingVisit = false,
                        visitId = saved.visitId,
                        markReadyForExpert = markReadyForExpert,
                        successMessage = if (markReadyForExpert) {
                            "تم حفظ الزيارة وتجهيزها للإرسال للخبير (بانتظار المزامنة)"
                        } else {
                            "تم حفظ الزيارة محلياً في قاعدة بيانات الجهاز"
                        }
                    )
                }
                if (wasNew) {
                    observeVisitData(saved.visitId)
                }
                saved.visitId
            },
            onFailure = { err ->
                editorFlow.update {
                    it.copy(
                        isSavingVisit = false,
                        errorMessage = err.message ?: "تعذر حفظ الزيارة محلياً"
                    )
                }
                null
            }
        )
    }

    fun addSymptom(
        category: SymptomCategory,
        description: String,
        affectedPart: String?,
        notes: String?
    ) {
        viewModelScope.launch {
            val visitId = activeVisitIdFlow.value ?: saveVisitInternal(markReadyForExpert = false) ?: return@launch
            val prefs = preferencesDataStore.preferencesFlow.first()
            val installationId = preferencesDataStore.ensureInstallationId()
            visitRepository.addSymptomObservation(
                draft = VisitSymptomDraft(
                    farmId = farmId,
                    visitId = visitId,
                    category = category,
                    description = description,
                    affectedPart = affectedPart,
                    notes = notes
                ),
                representativeName = prefs.representativeName,
                installationId = installationId
            ).onSuccess {
                editorFlow.update {
                    it.copy(
                        errorMessage = null,
                        successMessage = "تم تسجيل العرض الميداني بنجاح"
                    )
                }
            }.onFailure { err ->
                editorFlow.update {
                    it.copy(errorMessage = err.message ?: "تعذر تسجيل العرض الميداني")
                }
            }
        }
    }

    fun saveCapturedPhoto(
        slotType: PhotoSlotType,
        tempPreviewFile: File,
        notes: String?
    ) {
        viewModelScope.launch {
            editorFlow.update { it.copy(isSavingPhoto = true, errorMessage = null, successMessage = null) }
            val visitId = activeVisitIdFlow.value ?: saveVisitInternal(markReadyForExpert = false)
            if (visitId == null) {
                editorFlow.update { it.copy(isSavingPhoto = false) }
                return@launch
            }

            val prefs = preferencesDataStore.preferencesFlow.first()
            val installationId = preferencesDataStore.ensureInstallationId()
            val editorSnapshot = editorFlow.value
            val tempPhotoId = sd.potato.ews.fieldapp.core.id.UuidGenerator.generateUuidV7()

            val storedResult = runCatching {
                withContext(Dispatchers.IO) {
                    photoStorageManager.persistCapturedPhoto(
                        tempFile = tempPreviewFile,
                        farmId = farmId,
                        visitId = visitId,
                        slotType = slotType,
                        photoId = tempPhotoId
                    )
                }
            }

            storedResult.onFailure { err ->
                editorFlow.update {
                    it.copy(
                        isSavingPhoto = false,
                        errorMessage = err.message ?: "تعذر حفظ ملف الصورة على الجهاز"
                    )
                }
                return@launch
            }

            val stored = storedResult.getOrThrow()
            visitRepository.attachCapturedPhoto(
                farmId = farmId,
                visitId = visitId,
                slotType = slotType,
                originalFilePath = stored.originalFile.absolutePath,
                compressedFilePath = stored.compressedFile?.absolutePath,
                fileSizeBytes = stored.fileSizeBytes,
                sha256Checksum = stored.sha256Checksum,
                latitude = editorSnapshot.latitude,
                longitude = editorSnapshot.longitude,
                gpsAccuracyMeters = editorSnapshot.gpsAccuracyMeters,
                notes = notes,
                representativeName = prefs.representativeName,
                installationId = installationId
            ).onSuccess {
                editorFlow.update {
                    it.copy(
                        isSavingPhoto = false,
                        successMessage = "تم حفظ صورة (${slotType.arabicLabel}) محلياً بنجاح"
                    )
                }
            }.onFailure { err ->
                editorFlow.update {
                    it.copy(
                        isSavingPhoto = false,
                        errorMessage = err.message ?: "تعذر ربط الصورة بالزيارة"
                    )
                }
            }
        }
    }

    fun deletePhotoBeforeUpload(photoId: String) {
        viewModelScope.launch {
            val prefs = preferencesDataStore.preferencesFlow.first()
            val installationId = preferencesDataStore.ensureInstallationId()
            visitRepository.deleteLocalPhotoBeforeUpload(
                photoId = photoId,
                representativeName = prefs.representativeName,
                installationId = installationId
            ).onSuccess {
                editorFlow.update {
                    it.copy(
                        errorMessage = null,
                        successMessage = "تم حذف الصورة المحلية قبل الإرسال"
                    )
                }
            }.onFailure { err ->
                editorFlow.update {
                    it.copy(errorMessage = err.message ?: "تعذر حذف الصورة")
                }
            }
        }
    }
}
