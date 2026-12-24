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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import sd.potato.ews.fieldapp.core.media.PhotoStorageManager
import sd.potato.ews.fieldapp.core.util.DateFormatters
import sd.potato.ews.fieldapp.domain.model.FollowUpOutcome
import sd.potato.ews.fieldapp.domain.model.FollowUpPhoto
import sd.potato.ews.fieldapp.domain.model.SymptomSeverity
import sd.potato.ews.fieldapp.domain.model.SymptomStatus
import sd.potato.ews.fieldapp.domain.model.TreatmentFollowUp
import sd.potato.ews.fieldapp.domain.model.TreatmentSource
import sd.potato.ews.fieldapp.domain.model.TreatmentStatus
import sd.potato.ews.fieldapp.domain.model.TreatmentType
import sd.potato.ews.fieldapp.ui.camera.CameraXCaptureDialog
import sd.potato.ews.fieldapp.ui.components.FieldPrimaryButton
import sd.potato.ews.fieldapp.ui.components.FieldSectionCard
import sd.potato.ews.fieldapp.ui.components.SyncStatusBadge
import sd.potato.ews.fieldapp.ui.components.VisibleErrorBanner
import sd.potato.ews.fieldapp.ui.theme.FieldGreenContainer
import sd.potato.ews.fieldapp.ui.theme.FieldGreenPrimary
import sd.potato.ews.fieldapp.ui.viewmodel.TreatmentDetailUiState
import sd.potato.ews.fieldapp.ui.viewmodel.TreatmentEditorState
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TreatmentDetailScreen(
    uiState: TreatmentDetailUiState,
    photoStorageManager: PhotoStorageManager,
    onUpdateEditor: ((TreatmentEditorState) -> TreatmentEditorState) -> Unit,
    onSaveTreatment: () -> Unit,
    onAddFollowUp: (Long, FollowUpOutcome, SymptomStatus, SymptomSeverity?, String, String?, Long?) -> Unit,
    onSaveFollowUpPhoto: (String, File, String?) -> Unit,
    onCameraPermissionDenied: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val editor = uiState.editor
    val farm = uiState.farm

    var showPlannedDatePicker by remember { mutableStateOf(false) }
    var showAppliedDatePicker by remember { mutableStateOf(false) }
    var showAddFollowUpDialog by remember { mutableStateOf(false) }
    var activeCameraFollowUpId by remember { mutableStateOf<String?>(null) }
    var pendingCameraFollowUpId by remember { mutableStateOf<String?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val targetFollowUp = pendingCameraFollowUpId
        pendingCameraFollowUpId = null
        if (granted && targetFollowUp != null) {
            activeCameraFollowUpId = targetFollowUp
        } else if (!granted) {
            onCameraPermissionDenied()
        }
    }

    if (showPlannedDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = editor.plannedAtEpochMs)
        DatePickerDialog(
            onDismissRequest = { showPlannedDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateEditor { it.copy(plannedAtEpochMs = state.selectedDateMillis) }
                    showPlannedDatePicker = false
                }) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = { showPlannedDatePicker = false }) { Text("إلغاء") }
            }
        ) { DatePicker(state = state) }
    }

    if (showAppliedDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = editor.appliedAtEpochMs)
        DatePickerDialog(
            onDismissRequest = { showAppliedDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateEditor { it.copy(appliedAtEpochMs = state.selectedDateMillis) }
                    showAppliedDatePicker = false
                }) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = { showAppliedDatePicker = false }) { Text("إلغاء") }
            }
        ) { DatePicker(state = state) }
    }

    if (showAddFollowUpDialog) {
        AddFollowUpDialog(
            onSave = { followedUpAt, outcome, symAfter, sevAfter, obs, sideEffects, nextDue ->
                showAddFollowUpDialog = false
                onAddFollowUp(followedUpAt, outcome, symAfter, sevAfter, obs, sideEffects, nextDue)
            },
            onDismiss = { showAddFollowUpDialog = false }
        )
    }

    activeCameraFollowUpId?.let { followUpId ->
        CameraXCaptureDialog(
            title = "صورة متابعة بعد العلاج",
            guidanceText = "تُحفظ منفصلة لتوثيق التغير الظاهري بعد التدخل دون المساس بصور الزيارة الأصلية",
            createTempFile = { photoStorageManager.createTempFollowUpPhotoFile(followUpId) },
            photoStorageManager = photoStorageManager,
            onConfirmSave = { file, notes ->
                activeCameraFollowUpId = null
                onSaveFollowUpPhoto(followUpId, file, notes)
            },
            onDismiss = { activeCameraFollowUpId = null }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (editor.treatmentId == null) "تسجيل علاج / تدخل جديد" else "تفاصيل العلاج والمتابعة")
                        if (farm != null) {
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
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!editor.errorMessage.isNullOrBlank()) {
                item { VisibleErrorBanner(message = editor.errorMessage) }
            }

            if (!editor.successMessage.isNullOrBlank()) {
                item {
                    Surface(
                        color = FieldGreenContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = editor.successMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = FieldGreenPrimary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            item {
                FieldSectionCard(title = "1. بيانات العلاج أو التدخل الزراعي") {
                    uiState.persistedTreatment?.let { t ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Treatment ID: ${t.treatmentId.takeLast(12)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            SyncStatusBadge(status = t.syncStatus)
                        }
                    }

                    TreatmentEnumDropdown(
                        label = "نوع العلاج / التدخل *",
                        selectedText = editor.treatmentType.arabicLabel,
                        options = TreatmentType.entries,
                        optionLabel = { it.arabicLabel },
                        onSelected = { v -> onUpdateEditor { it.copy(treatmentType = v) } }
                    )

                    TreatmentEnumDropdown(
                        label = "حالة التنفيذ *",
                        selectedText = editor.status.arabicLabel,
                        options = TreatmentStatus.entries,
                        optionLabel = { it.arabicLabel },
                        onSelected = { v -> onUpdateEditor { it.copy(status = v) } }
                    )

                    TreatmentEnumDropdown(
                        label = "مصدر التوصية",
                        selectedText = editor.source.arabicLabel,
                        options = TreatmentSource.entries,
                        optionLabel = { it.arabicLabel },
                        onSelected = { v -> onUpdateEditor { it.copy(source = v) } }
                    )

                    if (uiState.availableVisits.isNotEmpty()) {
                        val selectedVisitLabel = uiState.availableVisits
                            .firstOrNull { it.visitId == editor.visitId }
                            ?.let { "زيارة ${DateFormatters.formatDate(it.visitedAtEpochMs)} (${it.visitId.takeLast(6)})" }
                            ?: "غير مرتبط بزيارة محددة"
                        TreatmentOptionalLinkDropdown(
                            label = "الزيارة المرتبطة (اختياري)",
                            selectedText = selectedVisitLabel,
                            noneLabel = "غير مرتبط بزيارة محددة",
                            options = uiState.availableVisits,
                            optionLabel = { "زيارة ${DateFormatters.formatDate(it.visitedAtEpochMs)} (${it.visitId.takeLast(6)})" },
                            onSelected = { v -> onUpdateEditor { it.copy(visitId = v?.visitId) } }
                        )
                    }

                    if (uiState.availableDiagnoses.isNotEmpty()) {
                        val selectedDxLabel = uiState.availableDiagnoses
                            .firstOrNull { it.diagnosisId == editor.diagnosisId }
                            ?.let { (it.diseaseOrStressName ?: it.diagnosisStatus.arabicLabel) + " — ${it.conditionCategory.arabicLabel}" }
                            ?: "غير مرتبط بتشخيص محدد"
                        TreatmentOptionalLinkDropdown(
                            label = "التشخيص المرتبط (اختياري)",
                            selectedText = selectedDxLabel,
                            noneLabel = "غير مرتبط بتشخيص محدد",
                            options = uiState.availableDiagnoses,
                            optionLabel = { (it.diseaseOrStressName ?: it.diagnosisStatus.arabicLabel) + " — ${it.conditionCategory.arabicLabel}" },
                            onSelected = { d -> onUpdateEditor { it.copy(diagnosisId = d?.diagnosisId) } }
                        )
                    }

                    OutlinedTextField(
                        value = editor.productName,
                        onValueChange = { v -> onUpdateEditor { it.copy(productName = v) } },
                        label = { Text("اسم المنتج / الإجراء (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editor.activeIngredient,
                        onValueChange = { v -> onUpdateEditor { it.copy(activeIngredient = v) } },
                        label = { Text("المادة الفعّالة (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = editor.dosageText,
                            onValueChange = { v -> onUpdateEditor { it.copy(dosageText = v) } },
                            label = { Text("الجرعة (اختياري)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editor.dosageUnit,
                            onValueChange = { v -> onUpdateEditor { it.copy(dosageUnit = v) } },
                            label = { Text("الوحدة (مل/غم)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = editor.waterVolumeText,
                            onValueChange = { v -> onUpdateEditor { it.copy(waterVolumeText = v) } },
                            label = { Text("كمية المياه (لتر)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editor.costSdgText,
                            onValueChange = { v -> onUpdateEditor { it.copy(costSdgText = v) } },
                            label = { Text("التكلفة (جنيه سوداني)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = editor.applicationMethod,
                        onValueChange = { v -> onUpdateEditor { it.copy(applicationMethod = v) } },
                        label = { Text("طريقة التطبيق (رش ورقي، مع مياه الري، إلخ)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editor.targetAreaDescription,
                        onValueChange = { v -> onUpdateEditor { it.copy(targetAreaDescription = v) } },
                        label = { Text("المنطقة المستهدفة داخل المزرعة (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editor.appliedByName,
                        onValueChange = { v -> onUpdateEditor { it.copy(appliedByName = v) } },
                        label = { Text("اسم المنفّذ (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = editor.weatherCondition,
                        onValueChange = { v -> onUpdateEditor { it.copy(weatherCondition = v) } },
                        label = { Text("الظروف الجوية أثناء التطبيق (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showPlannedDatePicker = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Default.CalendarMonth, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                editor.plannedAtEpochMs?.let {
                                    "تخطيط: ${DateFormatters.formatDate(it)}"
                                } ?: "تاريخ التخطيط (اختياري)"
                            )
                        }
                        if (editor.plannedAtEpochMs != null) {
                            TextButton(onClick = { onUpdateEditor { it.copy(plannedAtEpochMs = null) } }) {
                                Text("مسح")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showAppliedDatePicker = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Default.CalendarMonth, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                editor.appliedAtEpochMs?.let {
                                    "التطبيق الفعلي: ${DateFormatters.formatDate(it)}"
                                } ?: "تاريخ التطبيق الفعلي"
                            )
                        }
                        if (editor.appliedAtEpochMs != null) {
                            TextButton(onClick = { onUpdateEditor { it.copy(appliedAtEpochMs = null) } }) {
                                Text("مسح")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = editor.notes,
                        onValueChange = { v -> onUpdateEditor { it.copy(notes = v) } },
                        label = { Text("ملاحظات إضافية (اختياري)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    FieldPrimaryButton(
                        text = if (editor.isSaving) "جاري الحفظ..." else "حفظ سجل العلاج محلياً",
                        icon = Icons.Default.Save,
                        enabled = !editor.isSaving,
                        onClick = onSaveTreatment
                    )
                }
            }

            uiState.persistedTreatment?.let {
                item {
                    FieldSectionCard(title = "2. سجل المتابعة الميدانية بعد العلاج (${uiState.followUps.size})") {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "تنبيه علمي: «التحسن الظاهري» في الحقل ملاحظة بصرية فقط ولا يعني تأكيد زوال المسبب المرضي بشكل نهائي.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (editor.isSavingPhoto) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("جاري حفظ صورة المتابعة وإنشاء البصمة SHA-256...")
                            }
                        }

                        OutlinedButton(
                            onClick = { showAddFollowUpDialog = true },
                            enabled = !editor.isSavingFollowUp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إضافة ملاحظة متابعة جديدة")
                        }

                        if (uiState.followUps.isEmpty()) {
                            Text(
                                text = "لم تُسجّل متابعات بعد لهذا العلاج.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                uiState.followUps.forEach { followUp ->
                                    FollowUpEntryCard(
                                        followUp = followUp,
                                        photos = uiState.photosByFollowUpId[followUp.followUpId].orEmpty(),
                                        photoStorageManager = photoStorageManager,
                                        onCapturePhoto = {
                                            pendingCameraFollowUpId = followUp.followUpId
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun FollowUpEntryCard(
    followUp: TreatmentFollowUp,
    photos: List<FollowUpPhoto>,
    photoStorageManager: PhotoStorageManager,
    onCapturePhoto: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${followUp.outcome.arabicLabel} — ${DateFormatters.formatDate(followUp.followedUpAtEpochMs)}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                SyncStatusBadge(status = followUp.syncStatus)
            }

            Text(
                text = "حالة الأعراض بعد العلاج: ${followUp.symptomStatusAfter.arabicLabel}" +
                    (followUp.symptomSeverityAfter?.let { " • الشدة: ${it.arabicLabel}" } ?: ""),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = followUp.observations,
                style = MaterialTheme.typography.bodyMedium
            )

            followUp.sideEffectsObserved?.takeIf { it.isNotBlank() }?.let { se ->
                Text(
                    text = "آثار جانبية ملاحظة: $se",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            followUp.nextFollowUpDueAtEpochMs?.let { nextDate ->
                Text(
                    text = "موعد المتابعة القادمة: ${DateFormatters.formatDate(nextDate)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (photos.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    photos.forEach { photo ->
                        FollowUpPhotoRow(photo = photo, photoStorageManager = photoStorageManager)
                    }
                }
            }

            OutlinedButton(
                onClick = onCapturePhoto,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(imageVector = Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("التقاط صورة متابعة (${photos.size})")
            }
        }
    }
}

@Composable
private fun FollowUpPhotoRow(
    photo: FollowUpPhoto,
    photoStorageManager: PhotoStorageManager
) {
    var thumbnail by remember(photo.photoId) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(photo.photoId, photo.localFilePath) {
        thumbnail = withContext(Dispatchers.IO) {
            photoStorageManager.decodePreviewBitmap(photo.localFilePath, maxDimensionPx = 220)
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        val bmp = thumbnail
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "صورة متابعة",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = photo.notes?.takeIf { it.isNotBlank() } ?: "صورة متابعة ميدانية",
                style = MaterialTheme.typography.labelLarge
            )
            Text(
                text = "${DateFormatters.formatDateTime(photo.capturedAtEpochMs)} • SHA-256: ${photo.sha256Checksum.take(10)}…",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddFollowUpDialog(
    onSave: (Long, FollowUpOutcome, SymptomStatus, SymptomSeverity?, String, String?, Long?) -> Unit,
    onDismiss: () -> Unit
) {
    var followedUpAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var nextDueAt by remember { mutableStateOf<Long?>(null) }
    var outcome by remember { mutableStateOf(FollowUpOutcome.UNKNOWN) }
    var symptomStatusAfter by remember { mutableStateOf(SymptomStatus.UNKNOWN) }
    var symptomSeverityAfter by remember { mutableStateOf<SymptomSeverity?>(null) }
    var observations by remember { mutableStateOf("") }
    var sideEffects by remember { mutableStateOf("") }

    var showFollowUpDatePicker by remember { mutableStateOf(false) }
    var showNextDatePicker by remember { mutableStateOf(false) }

    if (showFollowUpDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = followedUpAt)
        DatePickerDialog(
            onDismissRequest = { showFollowUpDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { followedUpAt = it }
                    showFollowUpDatePicker = false
                }) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = { showFollowUpDatePicker = false }) { Text("إلغاء") }
            }
        ) { DatePicker(state = state) }
    }

    if (showNextDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = nextDueAt)
        DatePickerDialog(
            onDismissRequest = { showNextDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    nextDueAt = state.selectedDateMillis
                    showNextDatePicker = false
                }) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = { showNextDatePicker = false }) { Text("إلغاء") }
            }
        ) { DatePicker(state = state) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة متابعة ميدانية بعد العلاج") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { showFollowUpDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("تاريخ المتابعة: ${DateFormatters.formatDate(followedUpAt)}")
                }
                TreatmentEnumDropdown(
                    label = "الاستجابة الظاهرية",
                    selectedText = outcome.arabicLabel,
                    options = FollowUpOutcome.entries,
                    optionLabel = { it.arabicLabel },
                    onSelected = { outcome = it }
                )
                TreatmentEnumDropdown(
                    label = "حالة الأعراض بعد التدخل",
                    selectedText = symptomStatusAfter.arabicLabel,
                    options = SymptomStatus.entries,
                    optionLabel = { it.arabicLabel },
                    onSelected = { symptomStatusAfter = it }
                )
                TreatmentOptionalLinkDropdown(
                    label = "شدة الأعراض (اختياري)",
                    selectedText = symptomSeverityAfter?.arabicLabel ?: "غير محددة",
                    noneLabel = "غير محددة",
                    options = SymptomSeverity.entries,
                    optionLabel = { it.arabicLabel },
                    onSelected = { symptomSeverityAfter = it }
                )
                OutlinedTextField(
                    value = observations,
                    onValueChange = { observations = it },
                    label = { Text("ملاحظات المتابعة الميدانية *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sideEffects,
                    onValueChange = { sideEffects = it },
                    label = { Text("آثار جانبية أو سمّية نباتية (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showNextDatePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            nextDueAt?.let { "القادمة: ${DateFormatters.formatDate(it)}" }
                                ?: "موعد المتابعة القادمة (اختياري)"
                        )
                    }
                    if (nextDueAt != null) {
                        TextButton(onClick = { nextDueAt = null }) { Text("مسح") }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (observations.isNotBlank()) {
                        onSave(
                            followedUpAt,
                            outcome,
                            symptomStatusAfter,
                            symptomSeverityAfter,
                            observations,
                            sideEffects.trim().takeIf { it.isNotEmpty() },
                            nextDueAt
                        )
                    }
                },
                enabled = observations.isNotBlank()
            ) { Text("حفظ المتابعة") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> TreatmentEnumDropdown(
    label: String,
    selectedText: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelected: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            },
            singleLine = true,
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { item ->
                DropdownMenuItem(
                    text = { Text(optionLabel(item)) },
                    onClick = {
                        onSelected(item)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> TreatmentOptionalLinkDropdown(
    label: String,
    selectedText: String,
    noneLabel: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelected: (T?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            },
            singleLine = true,
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text(noneLabel) },
                onClick = {
                    onSelected(null)
                    expanded = false
                }
            )
            options.forEach { item ->
                DropdownMenuItem(
                    text = { Text(optionLabel(item)) },
                    onClick = {
                        onSelected(item)
                        expanded = false
                    }
                )
            }
        }
    }
}
