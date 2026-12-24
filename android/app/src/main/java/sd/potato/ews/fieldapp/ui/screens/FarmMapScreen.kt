package sd.potato.ews.fieldapp.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import sd.potato.ews.fieldapp.core.geo.GeoJsonCodec
import sd.potato.ews.fieldapp.core.util.DateFormatters
import sd.potato.ews.fieldapp.domain.model.AffectedArea
import sd.potato.ews.fieldapp.domain.model.AffectedAreaType
import sd.potato.ews.fieldapp.domain.model.BoundarySource
import sd.potato.ews.fieldapp.domain.model.FarmBoundary
import sd.potato.ews.fieldapp.domain.model.GeoPoint
import sd.potato.ews.fieldapp.domain.model.GeometryType
import sd.potato.ews.fieldapp.domain.model.LocationQuality
import sd.potato.ews.fieldapp.ui.components.FieldPrimaryButton
import sd.potato.ews.fieldapp.ui.components.FieldSectionCard
import sd.potato.ews.fieldapp.ui.components.SyncStatusBadge
import sd.potato.ews.fieldapp.ui.components.VisibleErrorBanner
import sd.potato.ews.fieldapp.ui.map.MapLayerData
import sd.potato.ews.fieldapp.ui.map.OfflineFieldMapCanvas
import sd.potato.ews.fieldapp.ui.map.affectedAreaColor
import sd.potato.ews.fieldapp.ui.theme.FieldGreenContainer
import sd.potato.ews.fieldapp.ui.theme.FieldGreenPrimary
import sd.potato.ews.fieldapp.ui.theme.WarningAmber
import sd.potato.ews.fieldapp.ui.theme.WarningAmberContainer
import sd.potato.ews.fieldapp.ui.viewmodel.FarmMapEditorState
import sd.potato.ews.fieldapp.ui.viewmodel.FarmMapUiState
import sd.potato.ews.fieldapp.ui.viewmodel.MapEditorMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FarmMapScreen(
    uiState: FarmMapUiState,
    onUpdateEditor: ((FarmMapEditorState) -> FarmMapEditorState) -> Unit,
    onCaptureGpsClick: (Boolean) -> Unit,
    onPermissionDenied: () -> Unit,
    onCanvasTapAddPoint: (GeoPoint) -> Unit,
    onUndoVertex: () -> Unit,
    onClearDraft: () -> Unit,
    onSaveDraft: () -> Unit,
    onNavigateBack: () -> Unit
) {
    var pendingAddToDraft by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onCaptureGpsClick(pendingAddToDraft)
        } else {
            onPermissionDenied()
        }
    }

    fun requestGps(addToDraft: Boolean) {
        pendingAddToDraft = addToDraft
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    val farm = uiState.farm
    val editor = uiState.editor

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("خريطة المزرعة والمناطق")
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
            farm == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    VisibleErrorBanner(message = "تعذر العثور على سجل المزرعة المطلوب.")
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Surface(
                            color = WarningAmberContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, WarningAmber),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = WarningAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "رسم المندوب لا يُعد دليلاً على حدود الإصابة الدقيقة ولا تشخيصاً مرضياً مؤكداً. تبقى الجودة الفعلية موثقة دون ترقية الموقع التقريبي إلى دقيق تلقائياً.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WarningAmber
                                )
                            }
                        }
                    }

                    if (!editor.saveError.isNullOrBlank()) {
                        item { VisibleErrorBanner(message = editor.saveError) }
                    }

                    if (!editor.saveSuccessMessage.isNullOrBlank()) {
                        item {
                            Surface(
                                color = FieldGreenContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = editor.saveSuccessMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = FieldGreenPrimary,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    item {
                        FieldSectionCard(title = "لوحة الخريطة المحلية (Offline-First)") {
                            val primaryPoint = if (farm.latitude != null && farm.longitude != null) {
                                GeoPoint(farm.latitude, farm.longitude)
                            } else null

                            OfflineFieldMapCanvas(
                                data = MapLayerData(
                                    referenceOrigin = uiState.referenceOrigin,
                                    farmPrimaryPoint = primaryPoint,
                                    farmPrimaryAccuracyMeters = farm.gpsAccuracyMeters,
                                    latestGpsFix = editor.latestGpsFix,
                                    savedBoundaries = uiState.boundaries,
                                    savedAffectedAreas = uiState.affectedAreas,
                                    draftVertices = editor.draftVertices,
                                    draftGeometryType = editor.geometryType,
                                    isDraftForAffectedArea = editor.mode == MapEditorMode.AFFECTED_AREA
                                ),
                                tapToSketchEnabled = editor.tapToSketchEnabled,
                                onCanvasTapAddPoint = onCanvasTapAddPoint
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "تفعيل الإضافة باللمس على اللوحة (رسم تقريبي)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = editor.tapToSketchEnabled,
                                    onCheckedChange = { enabled ->
                                        onUpdateEditor { it.copy(tapToSketchEnabled = enabled) }
                                    }
                                )
                            }
                        }
                    }

                    item {
                        FieldSectionCard(title = "التقاط موقع GPS الحالي") {
                            if (!editor.gpsError.isNullOrBlank()) {
                                VisibleErrorBanner(message = editor.gpsError)
                            }

                            editor.latestGpsFix?.let { fix ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "آخر قراءة: ${GeoJsonCodec.formatCoord(fix.latitude)}, ${GeoJsonCodec.formatCoord(fix.longitude)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "الدقة: ${fix.accuracyMeters?.let { "$it م" } ?: "غير متاحة"} • المزود: ${fix.providerName} • الوقت: ${DateFormatters.formatDateTime(fix.capturedAtEpochMs)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "الجودة المقترحة (محافظة): ${fix.suggestedQuality.arabicLabel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { requestGps(addToDraft = false) },
                                    enabled = !editor.isCapturingGps,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MyLocation,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (editor.isCapturingGps) "جاري الالتقاط..." else "قراءة / إعادة GPS")
                                }

                                Button(
                                    onClick = { requestGps(addToDraft = true) },
                                    enabled = !editor.isCapturingGps,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AddLocationAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("إضافة نقطة GPS")
                                }
                            }
                        }
                    }

                    item {
                        FieldSectionCard(title = "إضافة رسم جديد (لا يستبدل السجل السابق)") {
                            Text(
                                text = "نوع التسجيل",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MapEditorMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = editor.mode == mode,
                                        onClick = {
                                            onUpdateEditor {
                                                it.copy(
                                                    mode = mode,
                                                    draftVertices = emptyList()
                                                )
                                            }
                                        },
                                        label = { Text(mode.arabicLabel) }
                                    )
                                }
                            }

                            Text(
                                text = "شكل الهندسة الجغرافية",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GeometryType.entries.forEach { type ->
                                    FilterChip(
                                        selected = editor.geometryType == type,
                                        onClick = {
                                            onUpdateEditor {
                                                it.copy(
                                                    geometryType = type,
                                                    draftVertices = emptyList()
                                                )
                                            }
                                        },
                                        label = {
                                            Text(
                                                if (type == GeometryType.POINT) "نقطة تقريبية" else "مضلع (Polygon)"
                                            )
                                        }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "النقاط الملتقطة حالياً: ${editor.draftVertices.size}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Row {
                                    IconButton(
                                        onClick = onUndoVertex,
                                        enabled = editor.draftVertices.isNotEmpty()
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Undo,
                                            contentDescription = "تراجع عن آخر نقطة"
                                        )
                                    }
                                    IconButton(
                                        onClick = onClearDraft,
                                        enabled = editor.draftVertices.isNotEmpty()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "مسح المسودة"
                                        )
                                    }
                                }
                            }

                            uiState.draftAreaHectares?.let { ha ->
                                Text(
                                    text = "المساحة المحسوبة للمضلع الحالي: ${GeoJsonCodec.formatHectares(ha)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (editor.mode == MapEditorMode.FARM_BOUNDARY) {
                                OutlinedTextField(
                                    value = editor.boundaryLabel,
                                    onValueChange = { v -> onUpdateEditor { it.copy(boundaryLabel = v) } },
                                    label = { Text("تسمية المضلع أو النقطة (اختياري)") },
                                    placeholder = { Text("مثال: القطعة الشمالية") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                SimpleEnumDropdown(
                                    label = "مصدر الحدود",
                                    selectedText = editor.boundarySource.arabicLabel,
                                    items = BoundarySource.entries,
                                    itemLabel = { it.arabicLabel },
                                    onItemSelected = { src ->
                                        onUpdateEditor { it.copy(boundarySource = src) }
                                    }
                                )

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = editor.updateFarmPrimaryLocation,
                                        onCheckedChange = { checked ->
                                            onUpdateEditor { it.copy(updateFarmPrimaryLocation = checked) }
                                        }
                                    )
                                    Text(
                                        text = "تحديث الإحداثيات الرئيسية للمزرعة بمركز هذا الرسم",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            } else {
                                SimpleEnumDropdown(
                                    label = "نوع المنطقة",
                                    selectedText = editor.affectedAreaType.arabicLabel,
                                    items = AffectedAreaType.entries,
                                    itemLabel = { it.arabicLabel },
                                    onItemSelected = { t ->
                                        onUpdateEditor { it.copy(affectedAreaType = t) }
                                    }
                                )

                                OutlinedTextField(
                                    value = editor.affectedDescription,
                                    onValueChange = { v -> onUpdateEditor { it.copy(affectedDescription = v) } },
                                    label = { Text("وصف المنطقة والأعراض الملاحَظة (اختياري)") },
                                    minLines = 2,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Text(
                                    text = "ملاحظة: عند فتح الخريطة من داخل زيارة محددة تُربَط مناطق الإصابة تلقائياً بمعرف الزيارة (Visit ID).",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            SimpleEnumDropdown(
                                label = "جودة الموقع / الرسم",
                                selectedText = editor.selectedQuality.arabicLabel,
                                items = LocationQuality.entries,
                                itemLabel = { it.arabicLabel },
                                onItemSelected = { q ->
                                    onUpdateEditor { it.copy(selectedQuality = q) }
                                }
                            )

                            OutlinedTextField(
                                value = editor.notes,
                                onValueChange = { v -> onUpdateEditor { it.copy(notes = v) } },
                                label = { Text("ملاحظات إضافية (اختياري)") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )

                            FieldPrimaryButton(
                                text = if (editor.isSaving) {
                                    "جاري الحفظ..."
                                } else if (editor.mode == MapEditorMode.FARM_BOUNDARY) {
                                    "حفظ حدود المزرعة (GeoJSON)"
                                } else {
                                    "حفظ منطقة الإصابة في السجل الزمني"
                                },
                                icon = Icons.Default.Save,
                                enabled = !editor.isSaving,
                                onClick = onSaveDraft
                            )
                        }
                    }

                    item {
                        Text(
                            text = "حدود المزرعة المحفوظة (${uiState.boundaries.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    if (uiState.boundaries.isEmpty()) {
                        item {
                            Text(
                                text = "لم يتم حفظ أي حدود أو مضلعات لهذه المزرعة بعد.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(uiState.boundaries, key = { it.boundaryId }) { boundary ->
                            SavedBoundaryCard(boundary = boundary)
                        }
                    }

                    item {
                        Text(
                            text = "السجل الزمني لمناطق الإصابة (${uiState.affectedAreas.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    if (uiState.affectedAreas.isEmpty()) {
                        item {
                            Text(
                                text = "لم يتم تسجيل مناطق إصابة أو متابعة لهذه المزرعة بعد.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(uiState.affectedAreas, key = { it.areaId }) { area ->
                            SavedAffectedAreaCard(area = area)
                        }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun SavedBoundaryCard(boundary: FarmBoundary) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.GpsFixed,
                        contentDescription = null,
                        tint = FieldGreenPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = boundary.label ?: "حدود (${boundary.geometryType.arabicLabel})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                SyncStatusBadge(status = boundary.syncStatus)
            }
            Text(
                text = "المصدر: ${boundary.source.arabicLabel} • الجودة: ${boundary.quality.arabicLabel}",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "المركز: ${GeoJsonCodec.formatCoord(boundary.centroidLat)}, ${GeoJsonCodec.formatCoord(boundary.centroidLon)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            boundary.computedAreaHectares?.let { ha ->
                Text(
                    text = "المساحة: ${GeoJsonCodec.formatHectares(ha)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = FieldGreenPrimary
                )
            }
            if (!boundary.notes.isNullOrBlank()) {
                Text(
                    text = "ملاحظات: ${boundary.notes}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "تاريخ التسجيل: ${DateFormatters.formatDateTime(boundary.createdAtEpochMs)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SavedAffectedAreaCard(area: AffectedArea) {
    val accent = affectedAreaColor(area.areaType)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = area.areaType.arabicLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                SyncStatusBadge(status = area.syncStatus)
            }
            Text(
                text = "الهندسة: ${area.geometryType.arabicLabel} • جودة الرسم: ${area.drawingQuality.arabicLabel}",
                style = MaterialTheme.typography.bodyMedium
            )
            area.computedAreaHectares?.let { ha ->
                Text(
                    text = "المساحة التقريبية: ${GeoJsonCodec.formatHectares(ha)}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (!area.description.isNullOrBlank()) {
                Text(
                    text = "الوصف: ${area.description}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Text(
                text = "المركز: ${GeoJsonCodec.formatCoord(area.centroidLat)}, ${GeoJsonCodec.formatCoord(area.centroidLon)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "تاريخ التسجيل: ${DateFormatters.formatDateTime(area.recordedAtEpochMs)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> SimpleEnumDropdown(
    label: String,
    selectedText: String,
    items: List<T>,
    itemLabel: (T) -> String,
    onItemSelected: (T) -> Unit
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
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(itemLabel(item)) },
                    onClick = {
                        onItemSelected(item)
                        expanded = false
                    }
                )
            }
        }
    }
}
