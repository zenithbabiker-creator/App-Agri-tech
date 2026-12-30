package sd.potato.ews.fieldapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import sd.potato.ews.fieldapp.core.util.DateFormatters
import sd.potato.ews.fieldapp.domain.model.SyncPolicy
import sd.potato.ews.fieldapp.domain.model.SyncQueueFilterMode
import sd.potato.ews.fieldapp.domain.model.SyncQueueFilters
import sd.potato.ews.fieldapp.domain.model.SyncQueueItem
import sd.potato.ews.fieldapp.domain.model.SyncStatus
import sd.potato.ews.fieldapp.ui.components.FieldSectionCard
import sd.potato.ews.fieldapp.ui.components.SyncStatusBadge
import sd.potato.ews.fieldapp.ui.components.VisibleErrorBanner
import sd.potato.ews.fieldapp.ui.theme.AlertRed
import sd.potato.ews.fieldapp.ui.theme.AlertRedContainer
import sd.potato.ews.fieldapp.ui.theme.FieldGreenContainer
import sd.potato.ews.fieldapp.ui.theme.FieldGreenPrimary
import sd.potato.ews.fieldapp.ui.theme.InfoBlue
import sd.potato.ews.fieldapp.ui.theme.InfoBlueContainer
import sd.potato.ews.fieldapp.ui.theme.WarningAmber
import sd.potato.ews.fieldapp.ui.theme.WarningAmberContainer
import sd.potato.ews.fieldapp.ui.viewmodel.SyncCenterUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncCenterScreen(
    uiState: SyncCenterUiState,
    onSaveSyncSettings: (String, Boolean) -> Unit,
    onRunSyncNow: () -> Unit,
    onScheduleBackgroundSync: () -> Unit,
    onRetryItem: (String, Boolean) -> Unit,
    onRetryAllFailed: () -> Unit,
    onNavigateBack: () -> Unit
) {
    var apiBaseUrl by rememberSaveable { mutableStateOf("") }
    var autoSyncEnabled by rememberSaveable { mutableStateOf(true) }
    var initializedFromPrefs by rememberSaveable { mutableStateOf(false) }
    var selectedFilterName by rememberSaveable { mutableStateOf(SyncQueueFilterMode.ALL.name) }
    var inspectingItem by remember { mutableStateOf<SyncQueueItem?>(null) }
    var confirmingConflictRetryItem by remember { mutableStateOf<SyncQueueItem?>(null) }
    var confirmingPermanentFailureItem by remember { mutableStateOf<SyncQueueItem?>(null) }
    var copiedFeedback by remember { mutableStateOf(false) }

    val clipboardManager = LocalClipboardManager.current
    val selectedFilter = remember(selectedFilterName) {
        SyncQueueFilterMode.entries.firstOrNull { it.name == selectedFilterName }
            ?: SyncQueueFilterMode.ALL
    }
    val filteredQueueItems = remember(uiState.queueItems, selectedFilter) {
        SyncQueueFilters.filter(uiState.queueItems, selectedFilter)
    }

    LaunchedEffect(uiState.isLoading, uiState.preferences.apiBaseUrl, uiState.preferences.autoSyncEnabled) {
        if (!uiState.isLoading && !initializedFromPrefs) {
            apiBaseUrl = uiState.preferences.apiBaseUrl
            autoSyncEnabled = uiState.preferences.autoSyncEnabled
            initializedFromPrefs = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("مركز المزامنة والخادم") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (uiState.preferences.apiBaseUrl.isBlank()) {
                item {
                    Surface(
                        color = InfoBlueContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, InfoBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = InfoBlue,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "لم يُضبط رابط الخادم المركزي بعد. يعمل التطبيق حالياً في الوضع المحلي فقط، ولن يُعلَّم أي سجل كـ «تمت المزامنة» دون تأكيد حقيقي من الخادم.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InfoBlue
                            )
                        }
                    }
                }
            }

            if (!uiState.urlValidationError.isNullOrBlank()) {
                item { VisibleErrorBanner(message = uiState.urlValidationError) }
            }

            if (!uiState.errorMessage.isNullOrBlank()) {
                item { VisibleErrorBanner(message = uiState.errorMessage) }
            }

            if (!uiState.statusMessage.isNullOrBlank()) {
                item {
                    Surface(
                        color = FieldGreenContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, FieldGreenPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.statusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = FieldGreenPrimary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            item {
                FieldSectionCard(title = "إعدادات الخادم المركزي والمزامنة التلقائية") {
                    OutlinedTextField(
                        value = apiBaseUrl,
                        onValueChange = { apiBaseUrl = it },
                        label = { Text("رابط الخادم المركزي (REST API)") },
                        placeholder = { Text("https://example.org") },
                        singleLine = true,
                        supportingText = {
                            Text("يُشترط استخدام https:// لحماية البيانات (يُسمح بـ http:// محلياً للتطوير فقط).")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "المزامنة التلقائية في الخلفية",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = "تشغيل WorkManager كل 6 ساعات عند توفر الإنترنت.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = autoSyncEnabled,
                            onCheckedChange = { autoSyncEnabled = it }
                        )
                    }

                    Text(
                        text = "آخر مزامنة: " + (
                            uiState.preferences.lastSyncAtEpochMs?.let { DateFormatters.formatDateTime(it) }
                                ?: "لم تُنفّذ مزامنة مع خادم بعد"
                            ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    uiState.preferences.lastServerPullAtEpochMs?.let { pulledAt ->
                        Text(
                            text = "آخر استلام لتحديثات الخبير: ${DateFormatters.formatDateTime(pulledAt)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedButton(
                        onClick = { onSaveSyncSettings(apiBaseUrl, autoSyncEnabled) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("حفظ إعدادات المزامنة", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            item {
                FieldSectionCard(title = "ملخص قائمة انتظار المزامنة") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SyncStatTile(
                            label = "بانتظار الرفع",
                            count = uiState.summary.pendingCount + uiState.summary.uploadingCount,
                            bg = WarningAmberContainer,
                            fg = WarningAmber,
                            modifier = Modifier.weight(1f)
                        )
                        SyncStatTile(
                            label = if (uiState.summary.permanentlyFailedCount > 0) {
                                "فشلت (${uiState.summary.permanentlyFailedCount} نهائياً)"
                            } else {
                                "فشلت"
                            },
                            count = uiState.summary.failedCount,
                            bg = AlertRedContainer,
                            fg = AlertRed,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SyncStatTile(
                            label = "تعارض",
                            count = uiState.summary.conflictCount,
                            bg = AlertRedContainer,
                            fg = AlertRed,
                            modifier = Modifier.weight(1f)
                        )
                        SyncStatTile(
                            label = "تم الرفع",
                            count = uiState.summary.uploadedCount,
                            bg = FieldGreenContainer,
                            fg = FieldGreenPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = onRunSyncNow,
                        enabled = !uiState.isSyncing,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                    ) {
                        if (uiState.isSyncing) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("جاري المزامنة...", style = MaterialTheme.typography.labelLarge)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("بدء المزامنة الآن", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    OutlinedButton(
                        onClick = onScheduleBackgroundSync,
                        enabled = !uiState.isSyncing,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("جدولة مزامنة عند توفر الشبكة", style = MaterialTheme.typography.labelLarge)
                    }

                    if (uiState.summary.retryableFailedCount > 0) {
                        OutlinedButton(
                            onClick = onRetryAllFailed,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "إعادة محاولة الفاشلة القابلة للإعادة (${uiState.summary.retryableFailedCount})",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    if (uiState.summary.permanentlyFailedCount > 0) {
                        Text(
                            text = "تنبيه: يوجد ${uiState.summary.permanentlyFailedCount} عنصر متوقف نهائياً (استُنفدت المحاولات أو رفضه الخادم) — لا يُعاد جماعياً أو تلقائياً ويتطلب مراجعة يدوية لكل عنصر.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlertRed
                        )
                    }

                    Text(
                        text = "ملاحظة: حالات التعارض (HTTP 409) لا يُعاد رفعها تلقائياً لمنع الكتابة الصامتة فوق البيانات العلمية.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Text(
                    text = "عناصر قائمة انتظار المزامنة (${filteredQueueItems.size} / ${uiState.queueItems.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (uiState.queueItems.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SyncQueueFilterMode.entries) { mode ->
                            val count = SyncQueueFilters.filter(uiState.queueItems, mode).size
                            FilterChip(
                                selected = selectedFilter == mode,
                                onClick = { selectedFilterName = mode.name },
                                label = { Text("${mode.arabicLabel} ($count)") }
                            )
                        }
                    }
                }
            }

            if (uiState.queueItems.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "لا توجد عناصر في قائمة انتظار المزامنة حالياً.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else if (filteredQueueItems.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "لا توجد عناصر ضمن التصنيف المحدد حالياً.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(filteredQueueItems, key = { it.queueId }) { item ->
                    SyncQueueItemCard(
                        item = item,
                        onOpenDetails = {
                            copiedFeedback = false
                            inspectingItem = item
                        },
                        onRetry = {
                            when {
                                item.syncStatus == SyncStatus.CONFLICT -> {
                                    confirmingConflictRetryItem = item
                                }
                                SyncPolicy.isPermanentlyFailed(item.syncStatus, item.retryCount) -> {
                                    confirmingPermanentFailureItem = item
                                }
                                else -> {
                                    onRetryItem(item.queueId, false)
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    inspectingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { inspectingItem = null },
            title = { Text(arabicEntityTypeLabel(item.entityType)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SyncStatusBadge(status = item.syncStatus)
                    Text(
                        text = "معرّف العنصر (Queue ID):\n${item.queueId}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "معرّف السجل (Entity ID):\n${item.entityId}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "العملية: ${item.operation} • المحاولات: ${item.retryCount}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "آخر تحديث: ${DateFormatters.formatDateTime(item.updatedAtEpochMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!item.lastError.isNullOrBlank()) {
                        Surface(
                            color = AlertRedContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = item.lastError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AlertRed,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    if (copiedFeedback) {
                        Text(
                            text = "تم نسخ تفاصيل المعرّف إلى الحافظة لإرسالها للمشرف.",
                            style = MaterialTheme.typography.labelMedium,
                            color = FieldGreenPrimary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val summary = "entityType=${item.entityType}\nentityId=${item.entityId}\nqueueId=${item.queueId}\nstatus=${item.syncStatus.name}\nretries=${item.retryCount}\nerror=${item.lastError.orEmpty()}"
                        clipboardManager.setText(AnnotatedString(summary))
                        copiedFeedback = true
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("نسخ للمشرف")
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectingItem = null }) {
                    Text("إغلاق")
                }
            }
        )
    }

    confirmingConflictRetryItem?.let { conflictItem ->
        AlertDialog(
            onDismissRequest = { confirmingConflictRetryItem = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = WarningAmber
                )
            },
            title = { Text("تأكيد إعادة محاولة سجل متعارض") },
            text = {
                Text(
                    text = "هذا السجل (${arabicEntityTypeLabel(conflictItem.entityType)}) تم عزله بسبب تعارض مع نسخة الخادم (HTTP 409). لا تعِد رفعه إلا بعد مراجعة المشرف وتصدير نسخة احتياطية JSON لتفادي الكتابة فوق البيانات العلمية.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmingConflictRetryItem = null
                        onRetryItem(conflictItem.queueId, true)
                    }
                ) {
                    Text("تمت المراجعة — أعد الإرسال")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingConflictRetryItem = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    confirmingPermanentFailureItem?.let { failedItem ->
        AlertDialog(
            onDismissRequest = { confirmingPermanentFailureItem = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = AlertRed
                )
            },
            title = { Text("تأكيد إعادة محاولة عنصر متوقف نهائياً") },
            text = {
                Text(
                    text = "هذا السجل (${arabicEntityTypeLabel(failedItem.entityType)}) استنفد الحد الأقصى للمحاولات التلقائية (${failedItem.retryCount}/${SyncPolicy.MAX_AUTO_RETRIES}) أو واجه رفضاً دائماً. إعادة المحاولة اليدوية ستصفّر عداد المحاولات وتمسح آخر رسالة خطأ. راجع الخطأ قبل التأكيد.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmingPermanentFailureItem = null
                        onRetryItem(failedItem.queueId, true)
                    }
                ) {
                    Text("تأكيد إعادة المحاولة")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingPermanentFailureItem = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun SyncStatTile(
    label: String,
    count: Int,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.headlineMedium,
                color = fg
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = fg
            )
        }
    }
}

@Composable
private fun SyncQueueItemCard(
    item: SyncQueueItem,
    onOpenDetails: () -> Unit,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetails),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = arabicEntityTypeLabel(item.entityType),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                SyncStatusBadge(status = item.syncStatus)
            }

            Text(
                text = "العملية: ${item.operation} • المعرف: ${item.entityId.take(12)}…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val isPermanentlyFailed = SyncPolicy.isPermanentlyFailed(item.syncStatus, item.retryCount)
            Text(
                text = if (isPermanentlyFailed) {
                    "المحاولات: ${item.retryCount}/${SyncPolicy.MAX_AUTO_RETRIES} • متوقف نهائياً"
                } else {
                    "المحاولات: ${item.retryCount} • آخر تحديث: ${DateFormatters.formatDateTime(item.updatedAtEpochMs)}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (isPermanentlyFailed) AlertRed else MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!item.lastError.isNullOrBlank()) {
                Surface(
                    color = AlertRedContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.lastError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AlertRed,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (item.syncStatus == SyncStatus.FAILED || item.syncStatus == SyncStatus.CONFLICT) {
                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isPermanentlyFailed) "مراجعة وإعادة المحاولة" else "إعادة المحاولة")
                }
            }
        }
    }
}

private fun arabicEntityTypeLabel(entityType: String): String = when (entityType) {
    "FARM" -> "بيانات مزرعة"
    "FARM_BOUNDARY" -> "حدود مزرعة (GeoJSON)"
    "AFFECTED_AREA" -> "منطقة إصابة / اشتباه"
    "VISIT" -> "زيارة ميدانية"
    "VISIT_SYMPTOM" -> "أعراض زيارة"
    "VISIT_PHOTO" -> "صورة زيارة"
    "REVIEW_REQUEST" -> "طلب مراجعة خبير"
    "REVIEW_REQUEST_RESPONSE" -> "رد على طلب خبير"
    "ATTACHMENT" -> "مرفق طلب خبير"
    "TREATMENT" -> "علاج / تدخل زراعي"
    "TREATMENT_FOLLOWUP" -> "متابعة بعد العلاج"
    "FOLLOWUP_PHOTO" -> "صورة متابعة علاج"
    else -> entityType
}
