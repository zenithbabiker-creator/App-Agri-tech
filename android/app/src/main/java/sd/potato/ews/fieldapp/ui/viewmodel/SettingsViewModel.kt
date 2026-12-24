package sd.potato.ews.fieldapp.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sd.potato.ews.fieldapp.core.datastore.AppPreferencesDataStore
import sd.potato.ews.fieldapp.core.datastore.OperatorPreferences
import sd.potato.ews.fieldapp.core.export.CsvExportResult
import sd.potato.ews.fieldapp.core.export.LocalBackupExportResult
import sd.potato.ews.fieldapp.core.export.LocalBackupExporter
import sd.potato.ews.fieldapp.core.export.LocalCsvReportExporter
import sd.potato.ews.fieldapp.core.media.LocalStorageUsage
import sd.potato.ews.fieldapp.core.media.PhotoStorageManager
import sd.potato.ews.fieldapp.data.local.dao.AuditLogDao
import sd.potato.ews.fieldapp.data.mapper.toDomain
import sd.potato.ews.fieldapp.domain.model.AuditLogEntry
import sd.potato.ews.fieldapp.domain.model.LocalDatabaseStats
import sd.potato.ews.fieldapp.domain.repository.FarmRepository

data class SettingsUiState(
    val preferences: OperatorPreferences = OperatorPreferences(),
    val stats: LocalDatabaseStats = LocalDatabaseStats(),
    val storageUsage: LocalStorageUsage = LocalStorageUsage(),
    val recentAuditLogs: List<AuditLogEntry> = emptyList(),
    val isExporting: Boolean = false,
    val lastExportResult: LocalBackupExportResult? = null,
    val isExportingCsv: Boolean = false,
    val lastCsvExportResult: CsvExportResult? = null,
    val saveMessage: String? = null,
    val errorMessage: String? = null
)

class SettingsViewModel(
    private val preferencesDataStore: AppPreferencesDataStore,
    farmRepository: FarmRepository,
    auditLogDao: AuditLogDao,
    private val localBackupExporter: LocalBackupExporter,
    private val localCsvReportExporter: LocalCsvReportExporter,
    private val photoStorageManager: PhotoStorageManager
) : ViewModel() {

    private val saveMessage = MutableStateFlow<String?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val isExporting = MutableStateFlow(false)
    private val lastExportResult = MutableStateFlow<LocalBackupExportResult?>(null)
    private val isExportingCsv = MutableStateFlow(false)
    private val lastCsvExportResult = MutableStateFlow<CsvExportResult?>(null)
    private val storageUsage = MutableStateFlow(LocalStorageUsage())

    private val recentLogsFlow = auditLogDao.observeRecent(limit = 20)
        .map { rows -> rows.map { it.toDomain() } }

    private val exportTransientFlow = combine(
        isExporting,
        lastExportResult,
        isExportingCsv,
        lastCsvExportResult
    ) { exportingJson, jsonRes, exportingCsv, csvRes ->
        ExportTransientState(exportingJson, jsonRes, exportingCsv, csvRes)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesDataStore.preferencesFlow,
        farmRepository.observeDatabaseStats(),
        recentLogsFlow,
        storageUsage,
        combine(exportTransientFlow, saveMessage, errorMessage) { exports, msg, err ->
            SettingsTransientState(exports, msg, err)
        }
    ) { prefs, stats, logs, storage, transient ->
        SettingsUiState(
            preferences = prefs,
            stats = stats,
            storageUsage = storage,
            recentAuditLogs = logs,
            isExporting = transient.exports.isExportingJson,
            lastExportResult = transient.exports.lastJsonResult,
            isExportingCsv = transient.exports.isExportingCsv,
            lastCsvExportResult = transient.exports.lastCsvResult,
            saveMessage = transient.saveMessage,
            errorMessage = transient.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    init {
        refreshStorageUsage()
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            val usage = withContext(Dispatchers.IO) {
                photoStorageManager.computeLocalStorageUsage()
            }
            storageUsage.value = usage
        }
    }

    fun clearTempPreviewCache() {
        viewModelScope.launch {
            val removed = withContext(Dispatchers.IO) {
                photoStorageManager.clearTempPreviewCache()
            }
            val updated = withContext(Dispatchers.IO) {
                photoStorageManager.computeLocalStorageUsage()
            }
            storageUsage.value = updated
            errorMessage.value = null
            saveMessage.value = if (removed > 0) {
                "تم تنظيف $removed ملف معاينة مؤقت دون المساس بأي صورة أصلية."
            } else {
                "لا توجد ملفات معاينة مؤقتة لتنظيفها."
            }
        }
    }

    fun saveProfile(representativeName: String, defaultState: String) {
        if (representativeName.isBlank()) {
            errorMessage.value = "اسم المندوب لا يمكن أن يكون فارغاً"
            saveMessage.value = null
            return
        }
        viewModelScope.launch {
            runCatching {
                preferencesDataStore.saveOperatorProfile(
                    representativeName = representativeName,
                    defaultState = defaultState
                )
            }.onSuccess {
                errorMessage.value = null
                saveMessage.value = "تم حفظ بيانات المندوب محلياً"
            }.onFailure { throwable ->
                saveMessage.value = null
                errorMessage.value = throwable.message ?: "تعذر حفظ الإعدادات"
            }
        }
    }

    fun exportLocalBackup() {
        if (isExporting.value) return
        viewModelScope.launch {
            isExporting.value = true
            errorMessage.value = null
            saveMessage.value = null
            runCatching {
                val installationId = preferencesDataStore.ensureInstallationId()
                localBackupExporter.exportSnapshot(installationId)
            }.onSuccess { result ->
                lastExportResult.value = result
                refreshStorageUsage()
                saveMessage.value = "تم إنشاء نسخة احتياطية بحثية محلية (${result.totalRecords} سجل) دون إنترنت."
            }.onFailure { throwable ->
                errorMessage.value = "تعذر تصدير النسخة الاحتياطية: ${throwable.message ?: "خطأ غير متوقع"}"
            }
            isExporting.value = false
        }
    }

    fun exportCsvReport() {
        if (isExportingCsv.value) return
        viewModelScope.launch {
            isExportingCsv.value = true
            errorMessage.value = null
            saveMessage.value = null
            runCatching {
                localCsvReportExporter.exportUnifiedCsv()
            }.onSuccess { result ->
                lastCsvExportResult.value = result
                refreshStorageUsage()
                saveMessage.value = "تم تصدير تقرير CSV متوافق مع Excel (${result.totalRows} صفاً) دون إنترنت."
            }.onFailure { throwable ->
                errorMessage.value = "تعذر تصدير تقرير CSV: ${throwable.message ?: "خطأ غير متوقع"}"
            }
            isExportingCsv.value = false
        }
    }

    private data class ExportTransientState(
        val isExportingJson: Boolean,
        val lastJsonResult: LocalBackupExportResult?,
        val isExportingCsv: Boolean,
        val lastCsvResult: CsvExportResult?
    )

    private data class SettingsTransientState(
        val exports: ExportTransientState,
        val saveMessage: String?,
        val errorMessage: String?
    )
}
