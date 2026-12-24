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
import sd.potato.ews.fieldapp.domain.model.Attachment
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.ReviewRequest
import sd.potato.ews.fieldapp.domain.model.ReviewRequestStatus
import sd.potato.ews.fieldapp.domain.repository.FarmRepository
import sd.potato.ews.fieldapp.domain.repository.ReviewRepository
import sd.potato.ews.fieldapp.domain.repository.VisitRepository
import java.io.File

data class ExpertRequestsUiState(
    val isLoading: Boolean = true,
    val requests: List<ReviewRequest> = emptyList(),
    val farmsById: Map<String, Farm> = emptyMap(),
    val selectedFilter: ReviewRequestStatus? = null
) {
    val filteredRequests: List<ReviewRequest>
        get() = if (selectedFilter == null) requests else requests.filter { it.status == selectedFilter }

    val openCount: Int
        get() = requests.count { it.status == ReviewRequestStatus.OPEN_AWAITING_REP }
}

class ExpertRequestsViewModel(
    reviewRepository: ReviewRepository,
    farmRepository: FarmRepository
) : ViewModel() {

    private val selectedFilterFlow = MutableStateFlow<ReviewRequestStatus?>(null)

    val uiState: StateFlow<ExpertRequestsUiState> = combine(
        reviewRepository.observeAllReviewRequests(),
        farmRepository.observeAllFarms(),
        selectedFilterFlow
    ) { requests, farms, filter ->
        ExpertRequestsUiState(
            isLoading = false,
            requests = requests,
            farmsById = farms.associateBy { it.farmId },
            selectedFilter = filter
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExpertRequestsUiState()
    )

    fun selectFilter(status: ReviewRequestStatus?) {
        selectedFilterFlow.value = status
    }
}

data class ReviewRequestResponseUiState(
    val isLoading: Boolean = true,
    val request: ReviewRequest? = null,
    val farm: Farm? = null,
    val originalVisitPhotosCount: Int = 0,
    val attachments: List<Attachment> = emptyList(),
    val responseText: String = "",
    val isResponseInitialized: Boolean = false,
    val isSubmitting: Boolean = false,
    val isSavingAttachment: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

private data class RequestEditorState(
    val responseText: String = "",
    val isResponseInitialized: Boolean = false,
    val isSubmitting: Boolean = false,
    val isSavingAttachment: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class ReviewRequestResponseViewModel(
    private val requestId: String,
    private val reviewRepository: ReviewRepository,
    private val farmRepository: FarmRepository,
    private val visitRepository: VisitRepository,
    val photoStorageManager: PhotoStorageManager,
    private val preferencesDataStore: AppPreferencesDataStore
) : ViewModel() {

    private val editorFlow = MutableStateFlow(RequestEditorState())
    private val linkedFarmFlow = MutableStateFlow<Farm?>(null)
    private val originalPhotosCountFlow = MutableStateFlow(0)

    private var observingLinkedIds = false

    val uiState: StateFlow<ReviewRequestResponseUiState> = combine(
        reviewRepository.observeReviewRequestById(requestId),
        reviewRepository.observeAttachmentsForRequest(requestId),
        linkedFarmFlow,
        originalPhotosCountFlow,
        editorFlow
    ) { request, attachments, farm, originalPhotosCount, editor ->
        ReviewRequestResponseUiState(
            isLoading = false,
            request = request,
            farm = farm,
            originalVisitPhotosCount = originalPhotosCount,
            attachments = attachments,
            responseText = editor.responseText,
            isResponseInitialized = editor.isResponseInitialized,
            isSubmitting = editor.isSubmitting,
            isSavingAttachment = editor.isSavingAttachment,
            errorMessage = editor.errorMessage,
            successMessage = editor.successMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReviewRequestResponseUiState()
    )

    init {
        viewModelScope.launch {
            reviewRepository.observeReviewRequestById(requestId).collect { request ->
                if (request != null) {
                    if (!editorFlow.value.isResponseInitialized) {
                        editorFlow.update {
                            it.copy(
                                isResponseInitialized = true,
                                responseText = request.repResponseText.orEmpty()
                            )
                        }
                    }
                    if (!observingLinkedIds) {
                        observingLinkedIds = true
                        observeLinkedContext(request.farmId, request.visitId)
                    }
                }
            }
        }
    }

    private fun observeLinkedContext(farmId: String, visitId: String) {
        viewModelScope.launch {
            farmRepository.observeFarmById(farmId).collect { farm ->
                linkedFarmFlow.value = farm
            }
        }
        viewModelScope.launch {
            visitRepository.observeActivePhotosForVisit(visitId).collect { photos ->
                originalPhotosCountFlow.value = photos.size
            }
        }
    }

    fun updateResponseText(text: String) {
        editorFlow.update {
            it.copy(responseText = text, errorMessage = null, successMessage = null)
        }
    }

    fun onCameraPermissionDenied() {
        editorFlow.update {
            it.copy(errorMessage = "لم يتم منح إذن الكاميرا لإرفاق صورة إضافية لطلب الخبير.")
        }
    }

    fun saveSupplementalPhotoAttachment(tempFile: File, notes: String?) {
        val currentRequest = uiState.value.request ?: run {
            editorFlow.update { it.copy(errorMessage = "تعذر العثور على طلب الخبير") }
            return
        }

        viewModelScope.launch {
            editorFlow.update {
                it.copy(isSavingAttachment = true, errorMessage = null, successMessage = null)
            }
            val prefs = preferencesDataStore.preferencesFlow.first()
            val installationId = preferencesDataStore.ensureInstallationId()
            val fileToken = UuidGenerator.generateUuidV7()

            val storedResult = runCatching {
                withContext(Dispatchers.IO) {
                    photoStorageManager.persistRequestAttachment(
                        tempFile = tempFile,
                        farmId = currentRequest.farmId,
                        requestId = currentRequest.requestId,
                        attachmentId = fileToken
                    )
                }
            }

            storedResult.onFailure { err ->
                editorFlow.update {
                    it.copy(
                        isSavingAttachment = false,
                        errorMessage = err.message ?: "تعذر حفظ الصورة الإضافية على الجهاز"
                    )
                }
                return@launch
            }

            val stored = storedResult.getOrThrow()
            reviewRepository.attachSupplementalFileToRequest(
                requestId = currentRequest.requestId,
                localFilePath = stored.originalFile.absolutePath,
                compressedFilePath = stored.compressedFile?.absolutePath,
                fileSizeBytes = stored.fileSizeBytes,
                sha256Checksum = stored.sha256Checksum,
                mimeType = "image/jpeg",
                notes = notes,
                representativeName = prefs.representativeName,
                role = prefs.role,
                installationId = installationId
            ).onSuccess {
                editorFlow.update {
                    it.copy(
                        isSavingAttachment = false,
                        successMessage = "تم حفظ المرفق الإضافي دون استبدال صور الزيارة الأصلية"
                    )
                }
            }.onFailure { err ->
                editorFlow.update {
                    it.copy(
                        isSavingAttachment = false,
                        errorMessage = err.message ?: "تعذر ربط المرفق بطلب الخبير"
                    )
                }
            }
        }
    }

    fun submitResponse() {
        val text = editorFlow.value.responseText.trim()
        if (text.isEmpty()) {
            editorFlow.update { it.copy(errorMessage = "يرجى كتابة نص الرد على طلب الخبير قبل الحفظ") }
            return
        }

        viewModelScope.launch {
            editorFlow.update {
                it.copy(isSubmitting = true, errorMessage = null, successMessage = null)
            }
            val prefs = preferencesDataStore.preferencesFlow.first()
            val installationId = preferencesDataStore.ensureInstallationId()

            reviewRepository.submitReviewRequestResponse(
                requestId = requestId,
                responseText = text,
                representativeName = prefs.representativeName,
                role = prefs.role,
                installationId = installationId
            ).onSuccess {
                editorFlow.update {
                    it.copy(
                        isSubmitting = false,
                        successMessage = "تم حفظ الرد محلياً وتجهيزه للمزامنة مع الخادم دون حذف البيانات السابقة"
                    )
                }
            }.onFailure { err ->
                editorFlow.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "تعذر حفظ الرد على طلب الخبير"
                    )
                }
            }
        }
    }
}
