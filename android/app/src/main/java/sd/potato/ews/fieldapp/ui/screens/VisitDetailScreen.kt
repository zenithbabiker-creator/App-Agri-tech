package sd.potato.ews.fieldapp.ui.screens

import android.Manifest
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Send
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import sd.potato.ews.fieldapp.core.geo.GeoJsonCodec
import sd.potato.ews.fieldapp.core.media.PhotoStorageManager
import sd.potato.ews.fieldapp.core.util.DateFormatters
import sd.potato.ews.fieldapp.domain.model.PhotoSlotType
import sd.potato.ews.fieldapp.domain.model.PotatoGrowthStage
import sd.potato.ews.fieldapp.domain.model.SymptomCategory
import sd.potato.ews.fieldapp.domain.model.SymptomSeverity
import sd.potato.ews.fieldapp.domain.model.SymptomStatus
import sd.potato.ews.fieldapp.domain.model.VisitPhoto
import sd.potato.ews.fieldapp.domain.model.VisitRules
import sd.potato.ews.fieldapp.ui.camera.CameraXCaptureDialog
import sd.potato.ews.fieldapp.ui.components.FieldPrimaryButton
import sd.potato.ews.fieldapp.ui.components.FieldSectionCard
import sd.potato.ews.fieldapp.ui.components.SyncStatusBadge
import sd.potato.ews.fieldapp.ui.components.VisibleErrorBanner
import sd.potato.ews.fieldapp.ui.theme.AlertRed
import sd.potato.ews.fieldapp.ui.theme.FieldGreenContainer
import sd.potato.ews.fieldapp.ui.theme.FieldGreenPrimary
import sd.potato.ews.fieldapp.ui.theme.MutedInk
import sd.potato.ews.fieldapp.ui.viewmodel.VisitDetailUiState
import sd.potato.ews.fieldapp.ui.viewmodel.VisitEditorState
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisitDetailScreen(
    uiState: VisitDetailUiState,
    photoStorageManager: PhotoStorageManager,
    onUpdateEditor: ((VisitEditorState) -> VisitEditorState) -> Unit,
    onCaptureGps: () -> Unit,
    onLocationPermissionDenied: () -> Unit,
    onCameraPermissionDenied: () -> Unit,
    onSaveVisit: (Boolean) -> Unit,
    onAddSymptom: (SymptomCategory, String, String?, String?) -> Unit,
    onSaveCapturedPhoto: (PhotoSlotType, File, String?) -> Unit,
    onDeletePhotoBeforeUpload: (String) -> Unit,
    onNavigateToFarmMapForVisit: (String, String) -> Unit,
    onNavigateToRequestResponse: (String) -> Unit,
    onNavigateToNewTreatmentForVisit: (String, String) -> Unit,
    onNavigateBack: () -> Unit
) {
    val editor = uiState.editor
    val farm = uiState.farm

    var activeCameraSlot by remember { mutableStateOf<PhotoSlotType?>(null) }
    var pendingCameraSlot by remember { mutableStateOf<PhotoSlotType?>(null) }
    var inspectingPhoto by remember { mutableStateOf<VisitPhoto?>(null) }
    var showConfirmDeletePhoto by remember { mutableStateOf<VisitPhoto?>(null) }

    var showVisitDatePicker by remember { mutableStateOf(false) }
    var showFirstSymptomDatePicker by remember { mutableStateOf(false) }

    var showAddSymptomDialog by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) onCaptureGps() else onLocationPermissionDenied()
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val targetSlot = pendingCameraSlot
        pendingCameraSlot = null
        if (granted && targetSlot != null) {
            activeCameraSlot = targetSlot
        } else if (!granted) {
            onCameraPermissionDenied()
        }
    }

    fun openCameraForSlot(slot: PhotoSlotType) {
        pendingCameraSlot = slot
        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    if (showVisitDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = editor.visitedAtEpochMs)
        DatePickerDialog(
            onDismissRequest = { showVisitDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onUpdateEditor { it.copy(visitedAtEpochMs = millis) }
                    }
                    showVisitDatePicker = false
                }) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = { showVisitDatePicker = false }) { Text("إلغاء") }
            }
        ) { DatePicker(state = state) }
    }

    if (showFirstSymptomDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = editor.firstSymptomObservedAtEpochMs)
        DatePickerDialog(
            onDismissRequest = { showFirstSymptomDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateEditor { it.copy(firstSymptomObservedAtEpochMs = state.selectedDateMillis) }
                    showFirstSymptomDatePicker = false
                }) { Text("تأكيد") }
            },
            dismissButton = {
                TextButton(onClick = { showFirstSymptomDatePicker = false }) { Text("إلغاء") }
            }
        ) { DatePicker(state = state) }
    }

    activeCameraSlot?.let { slot ->
        CameraXCaptureDialog(
            slotType = slot,
            photoStorageManager = photoStorageManager,
            onConfirmSave = { file, notes ->
                activeCameraSlot = null
                onSaveCapturedPhoto(slot, file, notes)
            },
            onDismiss = { activeCameraSlot = null }
        )
    }

    inspectingPhoto?.let { photo ->
        PhotoViewerDialog(
            photo = photo,
            photoStorageManager = photoStorageManager,
            onRetake = {
                inspectingPhoto = null
                openCameraForSlot(photo.slotType)
            },
            onRequestDelete = {
                inspectingPhoto = null
                showConfirmDeletePhoto = photo
            },
            onDismiss = { inspectingPhoto = null }
        )
    }

    showConfirmDeletePhoto?.let { photo ->
        AlertDialog(
            onDismissRequest = { showConfirmDeletePhoto = null },
            title = { Text("حذف الصورة قبل الإرسال؟") },
            text = {
                Text("سيتم حذف صورة (${photo.slotType.arabicLabel}) المحلية لأنها لم تُرفع إلى الخادم بعد.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmDeletePhoto = null
                        onDeletePhotoBeforeUpload(photo.photoId)
                    }
                ) { Text("حذف", color = AlertRed) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDeletePhoto = null }) { Text("إلغاء") }
            }
        )
    }

    if (showAddSymptomDialog) {
        AddSymptomDialog(
            onSave = { category, desc, part, notes ->
                showAddSymptomDialog = false
                onAddSymptom(category, desc, part, notes)
            },
            onDismiss = { showAddSymptomDialog = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (editor.visitId == null) "تسجيل زيارة جديدة" else "تفاصيل الزيارة")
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
                FieldSectionCard(title = "1. بيانات الزيارة الأساسية") {
                    uiState.persistedVisit?.let { visit ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Visit ID: ${visit.visitId.takeLast(12)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            SyncStatusBadge(status = visit.syncStatus)
                        }
                        Text(
                            text = "حالة مراجعة الخبير: ${visit.expertReviewStatus.arabicLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } ?: Text(
                        text = "سيُنشأ Visit ID فريد (UUID v7) محلياً دون استبدال أي زيارة سابقة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedButton(
                        onClick = { showVisitDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.CalendarMonth, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تاريخ الزيارة: ${DateFormatters.formatDate(editor.visitedAtEpochMs)}")
                    }

                    OutlinedButton(
                        onClick = {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        enabled = !editor.isCapturingGps,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.MyLocation, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (editor.isCapturingGps) "جاري التقاط موقع الزيارة..."
                            else "التقاط إحداثيات الزيارة (GPS)"
                        )
                    }

                    if (editor.latitude != null && editor.longitude != null) {
                        Text(
                            text = "الإحداثيات: ${GeoJsonCodec.formatCoord(editor.latitude)}, ${GeoJsonCodec.formatCoord(editor.longitude)}" +
                                (editor.gpsAccuracyMeters?.let { " • الدقة: $it م" } ?: "") +
                                (editor.locationQuality?.let { " • الجودة: ${it.arabicLabel}" } ?: ""),
                            style = MaterialTheme.typography.labelMedium,
                            color = FieldGreenPrimary
                        )
                    }
                    if (!editor.gpsMessage.isNullOrBlank()) {
                        Text(
                            text = editor.gpsMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item {
                FieldSectionCard(title = "2. مرحلة النمو والأعراض الميدانية") {
                    Text(
                        text = "تنبيه علمي: حالة الأعراض ملاحظة ميدانية فقط وليست تشخيصاً مرضياً مؤكداً.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    VisitEnumDropdown(
                        label = "مرحلة نمو البطاطس",
                        selectedText = editor.growthStage.arabicLabel,
                        options = PotatoGrowthStage.entries,
                        optionLabel = { it.arabicLabel },
                        onSelected = { stage -> onUpdateEditor { it.copy(growthStage = stage) } }
                    )

                    VisitEnumDropdown(
                        label = "حالة الأعراض الظاهرة",
                        selectedText = editor.symptomStatus.arabicLabel,
                        options = SymptomStatus.entries,
                        optionLabel = { it.arabicLabel },
                        onSelected = { st -> onUpdateEditor { it.copy(symptomStatus = st) } }
                    )

                    VisitEnumDropdown(
                        label = "شدة الأعراض (اختياري)",
                        selectedText = editor.symptomSeverity?.arabicLabel ?: "غير محددة",
                        options = SymptomSeverity.entries,
                        optionLabel = { it.arabicLabel },
                        onSelected = { sev -> onUpdateEditor { it.copy(symptomSeverity = sev) } }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showFirstSymptomDatePicker = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Default.CalendarMonth, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                editor.firstSymptomObservedAtEpochMs?.let {
                                    "أول ملاحظة: ${DateFormatters.formatDate(it)}"
                                } ?: "تاريخ أول ملاحظة للأعراض (اختياري)"
                            )
                        }
                        if (editor.firstSymptomObservedAtEpochMs != null) {
                            TextButton(
                                onClick = {
                                    onUpdateEditor { it.copy(firstSymptomObservedAtEpochMs = null) }
                                }
                            ) { Text("مسح") }
                        }
                    }

                    OutlinedTextField(
                        value = editor.notes,
                        onValueChange = { v -> onUpdateEditor { it.copy(notes = v) } },
                        label = { Text("ملاحظات المندوب (اختياري)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedButton(
                        onClick = { showAddSymptomDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إضافة وصف عرض تفصيلي (${uiState.symptoms.size})")
                    }

                    if (uiState.symptoms.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.symptoms.forEach { symptom ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = symptom.category.arabicLabel +
                                                (symptom.affectedPart?.let { " — $it" } ?: ""),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = symptom.description,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                FieldSectionCard(title = "توثيق الحالة بالصور (${uiState.activePhotoCount}/6)") {
                    Text(
                        text = "يمكن حفظ الزيارة بعدد أقل من الصور الست. تُحفظ النسخة الأصلية محلياً على الجهاز ولا تُحذف قبل تأكيد رفعها وسلامتها. الصورة ليست تشخيصاً مؤكداً.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (editor.isSavingPhoto) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("جاري حفظ الصورة وإنشاء البصمة الرقمية SHA-256...")
                        }
                    }

                    val slots = PhotoSlotType.entries.chunked(2)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        slots.forEach { rowSlots ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowSlots.forEach { slot ->
                                    val photo = uiState.photosBySlot[slot]
                                    PhotoSlotCard(
                                        slotType = slot,
                                        photo = photo,
                                        photoStorageManager = photoStorageManager,
                                        onClick = {
                                            if (photo != null) {
                                                inspectingPhoto = photo
                                            } else {
                                                openCameraForSlot(slot)
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            uiState.persistedVisit?.let { visit ->
                if (farm != null) {
                    item {
                        FieldSectionCard(title = "تحديد مناطق الإصابة لهذه الزيارة") {
                            OutlinedButton(
                                onClick = { onNavigateToFarmMapForVisit(farm.farmId, visit.visitId) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(imageVector = Icons.Default.Map, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("فتح الخريطة وربط مناطق الإصابة بهذه الزيارة")
                            }
                            OutlinedButton(
                                onClick = { onNavigateToNewTreatmentForVisit(farm.farmId, visit.visitId) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("تسجيل علاج / تدخل مرتبط بهذه الزيارة")
                            }
                        }
                    }
                }

                item {
                    FieldSectionCard(title = "حالة مراجعة الخبير والتشخيصات الواردة (قراءة فقط)") {
                        Text(
                            text = "تنبيه: المندوب الزراعي لا يضع ولا يؤكد التشخيص النهائي. تُعرض هنا جميع التشخيصات الواردة من الخبير الزراعي (وقد تتعدد لنفس الزيارة وتشمل الإجهادات غير المرضية).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Text(
                            text = "حالة سير العمل: ${visit.expertReviewStatus.arabicLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Text(
                            text = "تاريخ أول ملاحظة للأعراض: ${visit.firstSymptomObservedAtEpochMs?.let { DateFormatters.formatDate(it) } ?: "غير مسجل"}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "تاريخ الزيارة الميدانية: ${DateFormatters.formatDate(visit.visitedAtEpochMs)}",
                            style = MaterialTheme.typography.bodyMedium
                        )

                        if (uiState.diagnoses.isEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "لم تصل تشخيصات بعد لهذه الزيارة من الخبير الزراعي.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                uiState.diagnoses.forEach { dx ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = (dx.diseaseOrStressName ?: "بدون اسم مرض محدد") +
                                                    " (${dx.conditionCategory.arabicLabel})",
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "الحالة: ${dx.diagnosisStatus.arabicLabel} • الطريقة: ${dx.diagnosisMethod.arabicLabel} • الثقة: ${dx.confidenceLevel.arabicLabel}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            dx.expertName?.let { expert ->
                                                Text(
                                                    text = "الخبير: $expert",
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            }
                                            Text(
                                                text = "تاريخ فحص الخبير: ${dx.expertExaminedAtEpochMs?.let { DateFormatters.formatDate(it) } ?: "غير مسجل"}",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                            Text(
                                                text = "تاريخ تأكيد التشخيص: ${dx.diagnosisConfirmedAtEpochMs?.let { DateFormatters.formatDate(it) } ?: "غير مؤكد بعد"}",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                            dx.expertNotes?.takeIf { it.isNotBlank() }?.let { notes ->
                                                Text(
                                                    text = "ملاحظات الخبير: $notes",
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (uiState.expertReviews.isNotEmpty()) {
                            Text(
                                text = "سجل المراجعات الواردة (${uiState.expertReviews.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            uiState.expertReviews.forEach { rev ->
                                Text(
                                    text = "• ${rev.workflowStatus.arabicLabel} — ${DateFormatters.formatDate(rev.reviewedAtEpochMs)}" +
                                        (rev.expertName?.let { " ($it)" } ?: ""),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        if (uiState.reviewRequests.isNotEmpty()) {
                            Text(
                                text = "طلبات المعلومات الإضافية (${uiState.reviewRequests.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            uiState.reviewRequests.forEach { req ->
                                OutlinedButton(
                                    onClick = { onNavigateToRequestResponse(req.requestId) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("فتح الطلب ${req.requestNumber} (${req.status.arabicLabel})")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FieldPrimaryButton(
                        text = if (editor.isSavingVisit) "جاري الحفظ..." else "حفظ الزيارة كمسودة محلية",
                        icon = Icons.Default.Save,
                        enabled = !editor.isSavingVisit,
                        onClick = { onSaveVisit(false) }
                    )

                    OutlinedButton(
                        onClick = { onSaveVisit(true) },
                        enabled = !editor.isSavingVisit,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Send, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("تجهيز الزيارة للإرسال إلى الخبير (بانتظار المزامنة)")
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun PhotoSlotCard(
    slotType: PhotoSlotType,
    photo: VisitPhoto?,
    photoStorageManager: PhotoStorageManager,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var thumbnail by remember(photo?.photoId, photo?.localFilePath) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(photo?.photoId, photo?.localFilePath) {
        thumbnail = if (photo != null) {
            withContext(Dispatchers.IO) {
                photoStorageManager.decodePreviewBitmap(photo.localFilePath, maxDimensionPx = 420)
            }
        } else null
    }

    Card(
        modifier = modifier
            .height(148.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (photo != null) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        ),
        border = BorderStroke(
            width = if (photo != null) 1.5.dp else 1.dp,
            color = if (photo != null) FieldGreenPrimary else MaterialTheme.colorScheme.outline
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val bmp = thumbnail
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = slotType.arabicLabel,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${slotType.slotOrder}. ${slotType.arabicLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF86EFAC),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = MutedInk,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${slotType.slotOrder}. ${slotType.arabicLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun PhotoViewerDialog(
    photo: VisitPhoto,
    photoStorageManager: PhotoStorageManager,
    onRetake: () -> Unit,
    onRequestDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var bitmap by remember(photo.photoId) { mutableStateOf<Bitmap?>(null) }
    val canDelete = VisitRules.canDeleteLocalPhoto(photo.uploadStatus, photo.remoteFileRef)

    LaunchedEffect(photo.photoId) {
        bitmap = withContext(Dispatchers.IO) {
            photoStorageManager.decodePreviewBitmap(photo.localFilePath, maxDimensionPx = 1400)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = photo.slotType.arabicLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${photo.slotType.slotOrder}. ${photo.slotType.arabicLabel}",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "${DateFormatters.formatDateTime(photo.capturedAtEpochMs)} • SHA-256: ${photo.sha256Checksum.take(10)}…",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "إغلاق", tint = Color.White)
                    }
                }
            }

            Surface(
                color = Color.Black.copy(alpha = 0.8f),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!photo.notes.isNullOrBlank()) {
                        Text(
                            text = "ملاحظة: ${photo.notes}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                    }
                    Text(
                        text = "الحالة: ${photo.uploadStatus.arabicLabel} • الحجم: ${photo.fileSizeBytes / 1024} كيلوبايت",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRetake,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إعادة التقاط", color = Color.White)
                        }
                        if (canDelete) {
                            OutlinedButton(
                                onClick = onRequestDelete,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(imageVector = Icons.Default.DeleteOutline, contentDescription = null, tint = Color(0xFFFCA5A5))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("حذف قبل الإرسال", color = Color(0xFFFCA5A5))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddSymptomDialog(
    onSave: (SymptomCategory, String, String?, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var category by remember { mutableStateOf(SymptomCategory.LEAF) }
    var description by remember { mutableStateOf("") }
    var affectedPart by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة وصف عرض ميداني") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                VisitEnumDropdown(
                    label = "فئة العرض",
                    selectedText = category.arabicLabel,
                    options = SymptomCategory.entries,
                    optionLabel = { it.arabicLabel },
                    onSelected = { category = it }
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف ما تراه بدقة *") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = affectedPart,
                    onValueChange = { affectedPart = it },
                    label = { Text("الجزء المتأثر (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات إضافية (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (description.isNotBlank()) {
                        onSave(
                            category,
                            description,
                            affectedPart.trim().takeIf { it.isNotEmpty() },
                            notes.trim().takeIf { it.isNotEmpty() }
                        )
                    }
                },
                enabled = description.isNotBlank()
            ) { Text("حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> VisitEnumDropdown(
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
