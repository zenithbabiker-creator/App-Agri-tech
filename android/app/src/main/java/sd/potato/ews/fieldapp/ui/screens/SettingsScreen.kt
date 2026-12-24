package sd.potato.ews.fieldapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import sd.potato.ews.fieldapp.core.export.LocalFileSharer
import sd.potato.ews.fieldapp.core.util.DateFormatters
import sd.potato.ews.fieldapp.domain.model.AuditLogEntry
import sd.potato.ews.fieldapp.domain.model.SudanPotatoReferenceData
import sd.potato.ews.fieldapp.ui.components.FieldPrimaryButton
import sd.potato.ews.fieldapp.ui.components.FieldSectionCard
import sd.potato.ews.fieldapp.ui.components.VisibleErrorBanner
import sd.potato.ews.fieldapp.ui.theme.FieldGreenContainer
import sd.potato.ews.fieldapp.ui.theme.FieldGreenPrimary
import sd.potato.ews.fieldapp.ui.viewmodel.SettingsUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onSaveProfile: (String, String) -> Unit,
    onExportLocalBackup: () -> Unit,
    onExportCsvReport: () -> Unit,
    onClearTempCache: () -> Unit,
    onNavigateToFieldGuide: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    var repName by remember { mutableStateOf("") }
    var defaultState by remember { mutableStateOf("") }
    var stateExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.preferences.representativeName, uiState.preferences.defaultState) {
        if (repName.isEmpty() && uiState.preferences.representativeName.isNotEmpty()) {
            repName = uiState.preferences.representativeName
        }
        if (defaultState.isEmpty() && uiState.preferences.defaultState.isNotEmpty()) {
            defaultState = uiState.preferences.defaultState
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("الإعدادات والهوية المحلية") },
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
            if (!uiState.errorMessage.isNullOrBlank()) {
                item { VisibleErrorBanner(message = uiState.errorMessage) }
            }

            if (!uiState.saveMessage.isNullOrBlank()) {
                item {
                    Surface(
                        color = FieldGreenContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.saveMessage,
                            color = FieldGreenPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            item {
                FieldSectionCard(title = "بيانات المندوب الزراعي") {
                    OutlinedTextField(
                        value = repName,
                        onValueChange = { repName = it },
                        label = { Text("اسم المندوب الزراعي") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    ExposedDropdownMenuBox(
                        expanded = stateExpanded,
                        onExpandedChange = { stateExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = defaultState,
                            onValueChange = { defaultState = it },
                            label = { Text("الولاية الافتراضية") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = stateExpanded)
                            },
                            singleLine = true,
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = stateExpanded,
                            onDismissRequest = { stateExpanded = false }
                        ) {
                            SudanPotatoReferenceData.commonStates.forEach { stateItem ->
                                DropdownMenuItem(
                                    text = { Text(stateItem) },
                                    onClick = {
                                        defaultState = stateItem
                                        stateExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Text(
                        text = "الصلاحية الحالية: ${uiState.preferences.role.arabicLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FieldPrimaryButton(
                        text = "حفظ بيانات المندوب",
                        icon = Icons.Default.Save,
                        onClick = { onSaveProfile(repName, defaultState) }
                    )
                }
            }

            item {
                FieldSectionCard(title = "هوية التثبيت المستقلة (Installation ID)") {
                    Text(
                        text = uiState.preferences.installationId.ifBlank { "جاري التوليد..." },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "يتم توليد هذا المعرف بشكل مستقل لكل تثبيت للتطبيق (UUID v4) دون استخدام IMEI أو MAC أو IP، ولا يُستخدم مطلقاً كمعرف للمزرعة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                FieldSectionCard(title = "ملخص قاعدة البيانات المحلية (SQLite)") {
                    Text("إجمالي المزارع المسجلة: ${uiState.stats.totalFarms}")
                    Text("العناصر بانتظار المزامنة: ${uiState.stats.pendingSyncItems}")
                    Text("سجلات التدقيق (Audit Log): ${uiState.stats.auditEntries}")
                }
            }

            item {
                val usage = uiState.storageUsage
                FieldSectionCard(title = "مساحة التخزين المحلية للصور والملفات") {
                    Text("صور الزيارات (أصلية + مضغوطة): ${formatBytes(usage.visitPhotosBytes)}")
                    Text("مرفقات طلبات الخبير: ${formatBytes(usage.attachmentsBytes)}")
                    Text("صور متابعة العلاجات: ${formatBytes(usage.followUpPhotosBytes)}")
                    Text("ملفات التصدير (JSON / GeoJSON): ${formatBytes(usage.exportsBytes)}")
                    Text(
                        text = "معاينات الكاميرا المؤقتة: ${formatBytes(usage.tempPreviewCacheBytes)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "الإجمالي المحفوظ بأمان: ${formatBytes(usage.totalDurableBytes)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedButton(
                        onClick = onClearTempCache,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تنظيف معاينات الكاميرا المؤقتة فقط")
                    }
                    Text(
                        text = "ملاحظة: لا يحذف هذا الزر أي صورة أصلية أو مرفق أو ملف تصدير.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                FieldSectionCard(title = "النسخ الاحتياطي البحثي المحلي (JSON)") {
                    Text(
                        text = "يُصدر لقطة منظمة (JSON) من المزارع والحدود والزيارات والعلاجات والتشخيصات الواردة وسجل التدقيق ببصمة SHA-256 داخل تخزين التطبيق الخاص دون إنترنت ودون حذف الصور الأصلية.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedButton(
                        onClick = onExportLocalBackup,
                        enabled = !uiState.isExporting,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        if (uiState.isExporting) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("جاري إنشاء النسخة المحلية...")
                        } else {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("تصدير نسخة بحثية محلية (JSON)")
                        }
                    }

                    uiState.lastExportResult?.let { result ->
                        Surface(
                            color = FieldGreenContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "الملف: ${result.fileName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = FieldGreenPrimary
                                )
                                Text(
                                    text = "السجلات: ${result.totalRecords} • الحجم: ${result.fileSizeBytes} بايت",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FieldGreenPrimary
                                )
                                Text(
                                    text = "SHA-256: ${result.sha256Checksum.take(18)}…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FieldGreenPrimary
                                )
                                OutlinedButton(
                                    onClick = {
                                        LocalFileSharer.shareExportedFile(
                                            context = context,
                                            absolutePath = result.absolutePath,
                                            mimeType = "application/json",
                                            chooserTitle = "مشاركة النسخة الاحتياطية البحثية"
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("مشاركة ملف النسخة الاحتياطية")
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onExportCsvReport,
                        enabled = !uiState.isExportingCsv,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        if (uiState.isExportingCsv) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("جاري تصدير تقرير CSV...")
                        } else {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("تصدير تقرير CSV لبرنامج Excel (UTF-8)")
                        }
                    }

                    uiState.lastCsvExportResult?.let { csvResult ->
                        Surface(
                            color = FieldGreenContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "الملف: ${csvResult.fileName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = FieldGreenPrimary
                                )
                                Text(
                                    text = "الصفوف: ${csvResult.totalRows} • الحجم: ${csvResult.fileSizeBytes} بايت",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FieldGreenPrimary
                                )
                                Text(
                                    text = "SHA-256: ${csvResult.sha256Checksum.take(18)}…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FieldGreenPrimary
                                )
                                OutlinedButton(
                                    onClick = {
                                        LocalFileSharer.shareExportedFile(
                                            context = context,
                                            absolutePath = csvResult.absolutePath,
                                            mimeType = "text/csv",
                                            chooserTitle = "مشاركة تقرير CSV الميداني"
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("مشاركة تقرير CSV")
                                }
                            }
                        }
                    }
                }
            }

            item {
                FieldSectionCard(title = "دليل التشغيل والتثبيت الميداني") {
                    Text(
                        text = "راجع قائمة الجاهزية قبل النزول للحقل، وقواعد التصوير الست، وجودة GPS، والتعامل مع التعارضات دون اتصال بالإنترنت.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onNavigateToFieldGuide,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("فتح دليل الميدان (Offline)")
                    }
                }
            }

            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "سجل التدقيق والتغييرات الأخيرة (${uiState.recentAuditLogs.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            if (uiState.recentAuditLogs.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "لا توجد أحداث مسجلة في سجل التدقيق المحلي بعد.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(uiState.recentAuditLogs, key = { it.auditId }) { entry ->
                    AuditLogItemCard(entry = entry)
                }
            }
        }
    }
}

@Composable
private fun AuditLogItemCard(entry: AuditLogEntry) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${entry.entityType} • ${entry.action}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = DateFormatters.formatDateTime(entry.createdAtEpochMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "المنفّذ: ${entry.actorName} (${entry.actorRole.arabicLabel}) • المعرف: ${entry.entityId.take(10)}…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes بايت"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(java.util.Locale.US, "%.1f ك.ب", kb)
    val mb = kb / 1024.0
    return String.format(java.util.Locale.US, "%.2f م.ب", mb)
}
