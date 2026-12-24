package sd.potato.ews.fieldapp.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Save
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import sd.potato.ews.fieldapp.core.util.DateFormatters
import sd.potato.ews.fieldapp.domain.model.BoundarySource
import sd.potato.ews.fieldapp.domain.model.LocationQuality
import sd.potato.ews.fieldapp.domain.model.PlantingDatePrecision
import sd.potato.ews.fieldapp.domain.model.SudanPotatoReferenceData
import sd.potato.ews.fieldapp.ui.components.FieldPrimaryButton
import sd.potato.ews.fieldapp.ui.components.FieldSectionCard
import sd.potato.ews.fieldapp.ui.components.VisibleErrorBanner
import sd.potato.ews.fieldapp.ui.viewmodel.RegisterFarmUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterFarmScreen(
    uiState: RegisterFarmUiState,
    onUpdateField: ((RegisterFarmUiState) -> RegisterFarmUiState) -> Unit,
    onCaptureGpsClick: () -> Unit,
    onLocationPermissionDenied: () -> Unit,
    onSaveClick: () -> Unit,
    onNavigateBack: () -> Unit,
    onSavedNavigateToDetail: (String) -> Unit
) {
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onCaptureGpsClick()
        } else {
            onLocationPermissionDenied()
        }
    }
    LaunchedEffect(uiState.savedFarmId) {
        val savedId = uiState.savedFarmId
        if (!savedId.isNullOrBlank()) {
            onSavedNavigateToDetail(savedId)
        }
    }

    var showPlantingDatePicker by remember { mutableStateOf(false) }

    if (showPlantingDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = uiState.plantingDateEpochMs
        )
        DatePickerDialog(
            onDismissRequest = { showPlantingDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateField {
                            it.copy(plantingDateEpochMs = pickerState.selectedDateMillis)
                        }
                        showPlantingDatePicker = false
                    }
                ) {
                    Text("تأكيد")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPlantingDatePicker = false }) {
                    Text("إلغاء")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (uiState.isEditMode) {
                            "تعديل المزرعة ${uiState.existingShortCode.orEmpty()}"
                        } else {
                            "تسجيل مزرعة جديدة"
                        }
                    )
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!uiState.saveError.isNullOrBlank()) {
                item {
                    VisibleErrorBanner(message = uiState.saveError)
                }
            }

            item {
                FieldSectionCard(title = "1. الهوية الأساسية للمزرعة") {
                    if (uiState.isEditMode && !uiState.existingFarmId.isNullOrBlank()) {
                        Text(
                            text = "المعرف الثابت (UUID): ${uiState.existingFarmId}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(
                            text = "سيتم توليد معرف UUID v7 ثابت وفريد للمزرعة محلياً فور الحفظ دون الحاجة للإنترنت.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = uiState.farmNameOrCode,
                        onValueChange = { v -> onUpdateField { it.copy(farmNameOrCode = v) } },
                        label = { Text("اسم أو رمز المزرعة *") },
                        placeholder = { Text("مثال: مزرعة حوض النيل - 4") },
                        isError = uiState.validationErrors.farmNameError != null,
                        supportingText = uiState.validationErrors.farmNameError?.let { err ->
                            { Text(err) }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = uiState.farmerNameOrIdentifier,
                        onValueChange = { v -> onUpdateField { it.copy(farmerNameOrIdentifier = v) } },
                        label = { Text("اسم المزارع أو معرفه (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                FieldSectionCard(title = "2. الموقع الإداري") {
                    DropdownTextSelector(
                        label = "الولاية *",
                        value = uiState.state,
                        options = SudanPotatoReferenceData.commonStates,
                        onValueChange = { v -> onUpdateField { it.copy(state = v) } },
                        errorText = uiState.validationErrors.stateError,
                        allowCustomInput = true
                    )

                    OutlinedTextField(
                        value = uiState.locality,
                        onValueChange = { v -> onUpdateField { it.copy(locality = v) } },
                        label = { Text("المحلية *") },
                        placeholder = { Text("مثال: شرق النيل / الدامر / دنقلا") },
                        isError = uiState.validationErrors.localityError != null,
                        supportingText = uiState.validationErrors.localityError?.let { err ->
                            { Text(err) }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = uiState.areaName,
                        onValueChange = { v -> onUpdateField { it.copy(areaName = v) } },
                        label = { Text("المنطقة / القرية / المشروع (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                FieldSectionCard(title = "3. الإحداثيات وجودة الموقع (اختياري)") {
                    Text(
                        text = "يمكن ترك الإحداثيات فارغة إذا لم تتوفر حالياً، أو التقاطها مباشرة عبر GPS الهاتف. ولن يتم ترقية الموقع التقريبي إلى دقيق تلقائياً.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedButton(
                        onClick = {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        enabled = !uiState.isCapturingGps,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (uiState.isCapturingGps) {
                                "جاري التقاط إشارة GPS..."
                            } else {
                                "التقاط الموقع الحالي / إعادة المحاولة (GPS)"
                            }
                        )
                    }

                    if (!uiState.gpsErrorMessage.isNullOrBlank()) {
                        VisibleErrorBanner(message = uiState.gpsErrorMessage)
                    }

                    if (!uiState.gpsStatusMessage.isNullOrBlank()) {
                        Text(
                            text = uiState.gpsStatusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    uiState.locationCapturedAtEpochMs?.let { capturedAt ->
                        Text(
                            text = "وقت التقاط الموقع: ${DateFormatters.formatDateTime(capturedAt)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = uiState.latitudeInput,
                            onValueChange = { v -> onUpdateField { it.copy(latitudeInput = v) } },
                            label = { Text("خط العرض (Lat)") },
                            placeholder = { Text("15.5007") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = uiState.longitudeInput,
                            onValueChange = { v -> onUpdateField { it.copy(longitudeInput = v) } },
                            label = { Text("خط الطول (Lon)") },
                            placeholder = { Text("32.5599") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = uiState.gpsAccuracyInput,
                        onValueChange = { v -> onUpdateField { it.copy(gpsAccuracyInput = v) } },
                        label = { Text("دقة GPS بالأمتار (اختياري)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!uiState.validationErrors.coordinatesError.isNullOrBlank()) {
                        Text(
                            text = uiState.validationErrors.coordinatesError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    EnumDropdownSelector(
                        label = "درجة جودة الموقع (اختياري)",
                        selectedLabel = uiState.locationQuality?.arabicLabel.orEmpty(),
                        options = LocationQuality.entries,
                        optionLabel = { it.arabicLabel },
                        onSelected = { q -> onUpdateField { it.copy(locationQuality = q) } },
                        onClear = { onUpdateField { it.copy(locationQuality = null) } }
                    )
                }
            }

            item {
                FieldSectionCard(title = "4. المساحة والحدود (اختياري)") {
                    OutlinedTextField(
                        value = uiState.farmAreaHectaresInput,
                        onValueChange = { v -> onUpdateField { it.copy(farmAreaHectaresInput = v) } },
                        label = { Text("المساحة المقدرة بالهكتار (اختياري)") },
                        isError = uiState.validationErrors.areaError != null,
                        supportingText = uiState.validationErrors.areaError?.let { err ->
                            { Text(err) }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    EnumDropdownSelector(
                        label = "مصدر الحدود (اختياري)",
                        selectedLabel = uiState.boundarySource?.arabicLabel.orEmpty(),
                        options = BoundarySource.entries,
                        optionLabel = { it.arabicLabel },
                        onSelected = { src -> onUpdateField { it.copy(boundarySource = src) } },
                        onClear = { onUpdateField { it.copy(boundarySource = null) } }
                    )

                    EnumDropdownSelector(
                        label = "جودة الحدود (اختياري)",
                        selectedLabel = uiState.boundaryQuality?.arabicLabel.orEmpty(),
                        options = LocationQuality.entries,
                        optionLabel = { it.arabicLabel },
                        onSelected = { q -> onUpdateField { it.copy(boundaryQuality = q) } },
                        onClear = { onUpdateField { it.copy(boundaryQuality = null) } }
                    )
                }
            }

            item {
                FieldSectionCard(title = "5. بيانات المحصول وتاريخ الزراعة") {
                    OutlinedTextField(
                        value = uiState.cropType,
                        onValueChange = { v -> onUpdateField { it.copy(cropType = v) } },
                        label = { Text("نوع المحصول") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    DropdownTextSelector(
                        label = "صنف البطاطس إن عُرف (اختياري)",
                        value = uiState.potatoVariety,
                        options = SudanPotatoReferenceData.commonPotatoVarieties,
                        onValueChange = { v -> onUpdateField { it.copy(potatoVariety = v) } },
                        errorText = null,
                        allowCustomInput = true
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showPlantingDatePicker = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Default.CalendarMonth, contentDescription = null)
                            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                            Text(
                                text = uiState.plantingDateEpochMs?.let {
                                    "تاريخ الزراعة: ${DateFormatters.formatDate(it)}"
                                } ?: "تحديد تاريخ الزراعة (اختياري)"
                            )
                        }
                        if (uiState.plantingDateEpochMs != null) {
                            TextButton(
                                onClick = {
                                    onUpdateField { it.copy(plantingDateEpochMs = null) }
                                }
                            ) {
                                Text("مسح")
                            }
                        }
                    }

                    EnumDropdownSelector(
                        label = "دقة تاريخ الزراعة (اختياري)",
                        selectedLabel = uiState.plantingDatePrecision?.arabicLabel.orEmpty(),
                        options = PlantingDatePrecision.entries,
                        optionLabel = { it.arabicLabel },
                        onSelected = { p -> onUpdateField { it.copy(plantingDatePrecision = p) } },
                        onClear = { onUpdateField { it.copy(plantingDatePrecision = null) } }
                    )

                    OutlinedTextField(
                        value = uiState.plantingDateSource,
                        onValueChange = { v -> onUpdateField { it.copy(plantingDateSource = v) } },
                        label = { Text("مصدر تاريخ الزراعة (اختياري)") },
                        placeholder = { Text("مثال: إفادة المزارع / سجل الجمعية") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                FieldSectionCard(title = "6. ملاحظات ميدانية (اختياري)") {
                    OutlinedTextField(
                        value = uiState.notes,
                        onValueChange = { v -> onUpdateField { it.copy(notes = v) } },
                        label = { Text("ملاحظات عامة عن المزرعة") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                FieldPrimaryButton(
                    text = if (uiState.isSaving) {
                        "جاري الحفظ محلياً..."
                    } else if (uiState.isEditMode) {
                        "حفظ التعديلات محلياً"
                    } else {
                        "حفظ المزرعة محلياً"
                    },
                    icon = Icons.Default.Save,
                    enabled = !uiState.isSaving,
                    onClick = onSaveClick
                )
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DropdownTextSelector(
    label: String,
    value: String,
    options: List<String>,
    onValueChange: (String) -> Unit,
    errorText: String?,
    allowCustomInput: Boolean
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { if (allowCustomInput) onValueChange(it) },
            readOnly = !allowCustomInput,
            label = { Text(label) },
            isError = errorText != null,
            supportingText = errorText?.let { err -> { Text(err) } },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            },
            singleLine = true,
            modifier = Modifier
                .menuAnchor(
                    if (allowCustomInput) {
                        MenuAnchorType.PrimaryEditable
                    } else {
                        MenuAnchorType.PrimaryNotEditable
                    }
                )
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onValueChange(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> EnumDropdownSelector(
    label: String,
    selectedLabel: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelected: (T) -> Unit,
    onClear: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            placeholder = { Text("غير محدد") },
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
                text = { Text("غير محدد (مسح الاختيار)") },
                onClick = {
                    onClear()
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
