package sd.potato.ews.fieldapp.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sd.potato.ews.fieldapp.core.datastore.AppPreferencesDataStore
import sd.potato.ews.fieldapp.core.datastore.OperatorPreferences
import sd.potato.ews.fieldapp.data.sync.SyncScheduler
import sd.potato.ews.fieldapp.domain.model.LinkedEntityUpdateOutcome
import sd.potato.ews.fieldapp.domain.model.RetryQueueItemResult
import sd.potato.ews.fieldapp.domain.model.SyncPolicy
import sd.potato.ews.fieldapp.domain.model.SyncQueueItem
import sd.potato.ews.fieldapp.domain.model.SyncQueueSummary
import sd.potato.ews.fieldapp.domain.model.runCatchingPreservingCancellation
import sd.potato.ews.fieldapp.domain.repository.SyncRepository

data class SyncCenterUiState(
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    val preferences: OperatorPreferences = OperatorPreferences(),
    val summary: SyncQueueSummary = SyncQueueSummary(),
    val queueItems: List<SyncQueueItem> = emptyList(),
    val urlValidationError: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class SyncCenterViewModel(
    private val preferencesDataStore: AppPreferencesDataStore,
    private val syncRepository: SyncRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SyncCenterUiState())
    val uiState: StateFlow<SyncCenterUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                preferencesDataStore.preferencesFlow,
                syncRepository.observeQueueSummary(),
                syncRepository.observeAllQueueItems()
            ) { prefs, summary, items ->
                Triple(prefs, summary, items)
            }.collect { (prefs, summary, items) ->
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        preferences = prefs,
                        summary = summary,
                        queueItems = items
                    )
                }
            }
        }
    }

    fun saveSyncSettings(context: Context, apiBaseUrl: String, autoSyncEnabled: Boolean) {
        val cleanedUrl = apiBaseUrl.trim().trimEnd('/')
        val validationError = SyncPolicy.validateServerBaseUrl(cleanedUrl)
        if (validationError != null) {
            _uiState.update {
                it.copy(
                    urlValidationError = validationError,
                    statusMessage = null
                )
            }
            return
        }

        viewModelScope.launch {
            preferencesDataStore.saveSyncSettings(
                apiBaseUrl = cleanedUrl,
                autoSyncEnabled = autoSyncEnabled
            )
            SyncScheduler.schedulePeriodicSync(context.applicationContext, autoSyncEnabled)
            _uiState.update {
                it.copy(
                    urlValidationError = null,
                    errorMessage = null,
                    statusMessage = if (cleanedUrl.isEmpty()) {
                        "تم حفظ الإعدادات — التطبيق يعمل في الوضع المحلي فقط دون رابط خادم."
                    } else {
                        "تم حفظ إعدادات الخادم المركزي والمزامنة التلقائية."
                    }
                )
            }
        }
    }

    fun runSyncNow(context: Context) {
        if (_uiState.value.isSyncing) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncing = true,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            runCatchingPreservingCancellation {
                withContext(Dispatchers.IO) {
                    syncRepository.runSyncOnce()
                }
            }.onSuccess { report ->
                if (
                    report.wasConfigured &&
                    SyncPolicy.shouldScheduleAutoRetry(report.failedCount, report.permanentFailedCount)
                ) {
                    SyncScheduler.enqueueImmediateSync(context.applicationContext)
                }
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        statusMessage = if (report.wasConfigured) report.message else null,
                        errorMessage = if (!report.wasConfigured) report.message else null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        errorMessage = "تعذر تنفيذ المزامنة الآن: ${err.message ?: "خطأ غير متوقع"}"
                    )
                }
            }
        }
    }

    fun scheduleBackgroundSync(context: Context) {
        val currentUrl = _uiState.value.preferences.apiBaseUrl.trim()
        if (currentUrl.isEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "أضف رابط الخادم المركزي أولاً قبل جدولة المزامنة في الخلفية.")
            }
            return
        }
        SyncScheduler.enqueueImmediateSync(context.applicationContext)
        _uiState.update {
            it.copy(
                errorMessage = null,
                statusMessage = "تمت جدولة مهمة مزامنة عبر WorkManager عند توفر الاتصال."
            )
        }
    }

    fun retryItem(queueId: String, confirmPermanentOrConflict: Boolean = false) {
        viewModelScope.launch {
            runCatchingPreservingCancellation {
                syncRepository.retryQueueItem(
                    queueId = queueId,
                    confirmPermanentOrConflict = confirmPermanentOrConflict
                )
            }.onSuccess { result ->
                when (result) {
                    is RetryQueueItemResult.Requeued -> {
                        val message = when (result.linkedEntityUpdate) {
                            LinkedEntityUpdateOutcome.UPDATED ->
                                "أُعيد العنصر إلى قائمة انتظار الرفع."
                            LinkedEntityUpdateOutcome.GUARDED_PROTECTED ->
                                "أُعيد العنصر إلى قائمة انتظار الرفع مع حماية سجل الوسائط المرفوع دون تغيير حالته."
                            LinkedEntityUpdateOutcome.MISSING ->
                                "أُعيد العنصر إلى قائمة انتظار الرفع، لكن لم يُعثر على السجل المرتبط محلياً."
                            LinkedEntityUpdateOutcome.UNVERIFIED_NON_MEDIA ->
                                "أُعيد العنصر إلى قائمة انتظار الرفع (دون تأكيد عدد صفوف السجل المرتبط)."
                        }
                        _uiState.update {
                            it.copy(
                                errorMessage = null,
                                statusMessage = message
                            )
                        }
                    }
                    RetryQueueItemResult.NotFound -> {
                        _uiState.update {
                            it.copy(
                                statusMessage = null,
                                errorMessage = "تعذرت إعادة المحاولة: لم يُعثر على العنصر في قائمة انتظار المزامنة."
                            )
                        }
                    }
                    RetryQueueItemResult.NotEligible -> {
                        _uiState.update {
                            it.copy(
                                statusMessage = null,
                                errorMessage = "لم يُعد العنصر: حالته الحالية لم تعد قابلة لإعادة المحاولة."
                            )
                        }
                    }
                    RetryQueueItemResult.ConfirmationRequired -> {
                        _uiState.update {
                            it.copy(
                                statusMessage = null,
                                errorMessage = "يتطلب هذا العنصر تأكيداً يدوياً صريحاً قبل إعادة المحاولة."
                            )
                        }
                    }
                    RetryQueueItemResult.ConcurrentModification -> {
                        _uiState.update {
                            it.copy(
                                statusMessage = null,
                                errorMessage = "لم يُعد العنصر لأن حالته تغيرت أثناء تنفيذ الطلب — حدّث القائمة وحاول مجدداً."
                            )
                        }
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        statusMessage = null,
                        errorMessage = "تعذرت إعادة محاولة العنصر: ${err.message ?: "خطأ غير متوقع"}"
                    )
                }
            }
        }
    }

    fun retryAllFailed() {
        viewModelScope.launch {
            runCatchingPreservingCancellation {
                syncRepository.retryAllFailedItemsDetailed()
            }.onSuccess { result ->
                _uiState.update {
                    it.copy(
                        errorMessage = null,
                        statusMessage = SyncPolicy.formatBulkRetryMessage(result)
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        statusMessage = null,
                        errorMessage = "تعذرت إعادة محاولة العناصر الفاشلة: ${err.message ?: "خطأ غير متوقع"}"
                    )
                }
            }
        }
    }
}
