package sd.potato.ews.fieldapp.ui.screens

import android.Manifest
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import sd.potato.ews.fieldapp.core.media.PhotoStorageManager
import sd.potato.ews.fieldapp.core.util.DateFormatters
import sd.potato.ews.fieldapp.domain.model.Attachment
import sd.potato.ews.fieldapp.domain.model.ReviewRequestStatus
import sd.potato.ews.fieldapp.ui.camera.CameraXCaptureDialog
import sd.potato.ews.fieldapp.ui.components.FieldPrimaryButton
import sd.potato.ews.fieldapp.ui.components.FieldSectionCard
import sd.potato.ews.fieldapp.ui.components.SyncStatusBadge
import sd.potato.ews.fieldapp.ui.components.VisibleErrorBanner
import sd.potato.ews.fieldapp.ui.theme.FieldGreenContainer
import sd.potato.ews.fieldapp.ui.theme.FieldGreenPrimary
import sd.potato.ews.fieldapp.ui.viewmodel.ReviewRequestResponseUiState
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewRequestResponseScreen(
    uiState: ReviewRequestResponseUiState,
    photoStorageManager: PhotoStorageManager,
    onResponseTextChange: (String) -> Unit,
    onSaveSupplementalAttachment: (File, String?) -> Unit,
    onCameraPermissionDenied: () -> Unit,
    onSubmitResponse: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val request = uiState.request
    var showAttachmentCamera by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showAttachmentCamera = true else onCameraPermissionDenied()
    }

    if (showAttachmentCamera && request != null) {
        CameraXCaptureDialog(
            title = "صورة إضافية لطلب الخبير",
            guidanceText = "تُحفظ كمرفق منفصل دون استبدال صور الزيارة الأصلية",
            createTempFile = { photoStorageManager.createTempAttachmentFile(request.requestId) },
            photoStorageManager = photoStorageManager,
            onConfirmSave = { file, notes ->
                showAttachmentCamera = false
                onSaveSupplementalAttachment(file, notes)
            },
            onDismiss = { showAttachmentCamera = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(request?.let { "الرد على الطلب ${it.requestNumber}" } ?: "تفاصيل طلب الخبير")
                        uiState.farm?.let { farm ->
                            Text(
                                text = "${farm.farmNameOrCode} (${farm.shortCode})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            )
                        }
                    }
                },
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
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            request == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    VisibleErrorBanner(message = "تعذر العثور على طلب الخبير المطلوب في قاعدة البيانات المحلية.")
                }
            }
            else -> {
                val isClosed = request.status == ReviewRequestStatus.CLOSED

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

                    if (!uiState.successMessage.isNullOrBlank()) {
                        item {
                            Surface(
                                color = FieldGreenContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = FieldGreenPrimary
                                    )
                                    Text(
                                        text = uiState.successMessage,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = FieldGreenPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    item {
                        FieldSectionCard(title = "تفاصيل طلب الخبير") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "الحالة: ${request.status.arabicLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                SyncStatusBadge(status = request.syncStatus)
                            }
                            Text(
                                text = "تاريخ الطلب: ${DateFormatters.formatDateTime(request.requestedAtEpochMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            request.expertName?.let { expert ->
                                Text(
                                    text = "الخبير الزراعي: $expert",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Text(
                                text = request.requestedDetails,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }

                    item {
                        Surface(
                            color = FieldGreenContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = FieldGreenPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "حماية السجل التاريخي: صور الزيارة الأصلية محفوظة بالكامل (${uiState.originalVisitPhotosCount} صورة نشطة). أي صورة تلتقطها هنا تُحفظ كمرفق إضافي منفصل مرتبط بهذا الطلب دون استبدال أو حذف الصور السابقة.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    item {
                        FieldSectionCard(title = "مرفقات الرد الإضافية (${uiState.attachments.size})") {
                            if (uiState.isSavingAttachment) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text("جاري حفظ المرفق الإضافي وإنشاء البصمة الرقمية SHA-256...")
                                }
                            }

                            if (!isClosed) {
                                OutlinedButton(
                                    onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                    enabled = !uiState.isSavingAttachment,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(imageVector = Icons.Default.CameraAlt, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("التقاط صورة إضافية مرفقة للرد")
                                }
                            }

                            if (uiState.attachments.isEmpty()) {
                                Text(
                                    text = "لا توجد مرفقات إضافية مرتبطة بهذا الطلب بعد.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    uiState.attachments.forEach { attachment ->
                                        SupplementalAttachmentRow(
                                            attachment = attachment,
                                            photoStorageManager = photoStorageManager
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        FieldSectionCard(title = "رد المندوب الزراعي") {
                            OutlinedTextField(
                                value = uiState.responseText,
                                onValueChange = onResponseTextChange,
                                enabled = !isClosed && !uiState.isSubmitting,
                                label = { Text("اكتب التوضيحات أو الملاحظات الإضافية المطلوبة *") },
                                minLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "ملاحظة: لا يمكن للمندوب تأكيد التشخيص النهائي للمرض من هذا التطبيق.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (!isClosed) {
                                FieldPrimaryButton(
                                    text = if (uiState.isSubmitting) "جاري حفظ الرد..." else "حفظ الرد وتجهيزه للمزامنة",
                                    icon = Icons.Default.Send,
                                    enabled = !uiState.isSubmitting && uiState.responseText.isNotBlank(),
                                    onClick = onSubmitResponse
                                )
                            } else {
                                Text(
                                    text = "هذا الطلب مغلق ولا يقبل ردوداً أو مرفقات جديدة.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SupplementalAttachmentRow(
    attachment: Attachment,
    photoStorageManager: PhotoStorageManager
) {
    var thumbnail by remember(attachment.attachmentId) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(attachment.attachmentId, attachment.localFilePath) {
        thumbnail = withContext(Dispatchers.IO) {
            photoStorageManager.decodePreviewBitmap(attachment.localFilePath, maxDimensionPx = 280)
        }
    }

    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val bmp = thumbnail
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "مرفق إضافي",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AttachFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = attachment.notes?.takeIf { it.isNotBlank() } ?: "صورة مرفقة إضافية",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${DateFormatters.formatDateTime(attachment.capturedAtEpochMs)} • ${attachment.fileSizeBytes / 1024} كيلوبايت",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "SHA-256: ${attachment.sha256Checksum.take(12)}…",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SyncStatusBadge(status = attachment.uploadStatus)
            }
        }
    }
}
