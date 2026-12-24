package sd.potato.ews.fieldapp.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import sd.potato.ews.fieldapp.core.geo.GeoJsonCodec
import sd.potato.ews.fieldapp.core.util.DateFormatters
import sd.potato.ews.fieldapp.ui.components.DiagnosisStatusBadge
import sd.potato.ews.fieldapp.ui.components.FieldPrimaryButton
import sd.potato.ews.fieldapp.ui.components.FieldSectionCard
import sd.potato.ews.fieldapp.ui.components.SyncStatusBadge
import sd.potato.ews.fieldapp.ui.components.VisibleErrorBanner
import sd.potato.ews.fieldapp.ui.theme.FieldGreenContainer
import sd.potato.ews.fieldapp.ui.theme.FieldGreenPrimary
import sd.potato.ews.fieldapp.ui.viewmodel.FarmDetailUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FarmDetailScreen(
    uiState: FarmDetailUiState,
    onNavigateBack: () -> Unit,
    onNavigateToEditFarm: (String) -> Unit,
    onNavigateToFarmMap: (String) -> Unit,
    onNavigateToVisits: (String) -> Unit,
    onNavigateToNewVisit: (String) -> Unit,
    onNavigateToTreatments: (String) -> Unit,
    onNavigateToNewTreatment: (String) -> Unit,
    onNavigateToRequestResponse: (String) -> Unit,
    onExportGeoJson: () -> Unit,
    onNavigateToSyncCenter: () -> Unit
) {
    val farm = uiState.farm

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(farm?.farmNameOrCode ?: "تفاصيل المزرعة") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع"
                        )
                    }
                },
                actions = {
                    if (farm != null) {
                        IconButton(onClick = { onNavigateToEditFarm(farm.farmId) }) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "تعديل بيانات المزرعة"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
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
                    VisibleErrorBanner(message = "تعذر العثور على سجل المزرعة المطلوب في قاعدة البيانات المحلية.")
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
                        FieldSectionCard(title = "هوية المزرعة والحالة") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SyncStatusBadge(status = farm.syncStatus)
                                DiagnosisStatusBadge(status = farm.diagnosisSummaryStatus)
                            }
                            Text(
                                text = "ملاحظة علمية: غياب تشخيص مؤكد لا يعني سلامة المزرعة، بل يعني أن الحالة لم تُفحص أو لم تؤكد مخبرياً/خبيرياً بعد.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            DetailRow("الرمز القصير", farm.shortCode)
                            DetailRow("المعرف الفريد (Farm ID)", farm.farmId)
                            DetailRow("اسم / رمز المزرعة", farm.farmNameOrCode)
                            DetailRow("اسم / معرف المزارع", farm.farmerNameOrIdentifier ?: "غير محدد")
                            DetailRow("المندوب المسجِّل", farm.registeredByName)
                            DetailRow("تاريخ التسجيل", DateFormatters.formatDateTime(farm.registeredAtEpochMs))
                            DetailRow("معرف التثبيت", farm.installationId)
                        }
                    }

                    item {
                        FieldSectionCard(title = "الموقع الجغرافي والحدود") {
                            DetailRow("الولاية", farm.state)
                            DetailRow("المحلية", farm.locality)
                            DetailRow("المنطقة / القرية", farm.areaName.ifBlank { "غير محدد" })
                            DetailRow(
                                "الإحداثيات (Lat, Lon)",
                                if (farm.latitude != null && farm.longitude != null) {
                                    "${farm.latitude}, ${farm.longitude}"
                                } else {
                                    "غير مسجلة بعد"
                                }
                            )
                            DetailRow(
                                "دقة GPS",
                                farm.gpsAccuracyMeters?.let { "$it متر" } ?: "غير محددة"
                            )
                            DetailRow(
                                "جودة الموقع",
                                farm.locationQuality?.arabicLabel ?: "غير محددة"
                            )
                            DetailRow(
                                "المساحة (هكتار)",
                                farm.farmAreaHectares?.toString() ?: "غير محددة"
                            )
                            DetailRow(
                                "مصدر الحدود",
                                farm.boundarySource?.arabicLabel ?: "غير محدد"
                            )
                            DetailRow(
                                "جودة الحدود",
                                farm.boundaryQuality?.arabicLabel ?: "غير محددة"
                            )
                        }
                    }

                    item {
                        FieldSectionCard(title = "بيانات المحصول") {
                            DetailRow("نوع المحصول", farm.cropType)
                            DetailRow("صنف البطاطس", farm.potatoVariety ?: "غير محدد")
                            DetailRow(
                                "تاريخ الزراعة",
                                farm.plantingDateEpochMs?.let { DateFormatters.formatDate(it) }
                                    ?: "غير محدد"
                            )
                            DetailRow(
                                "دقة تاريخ الزراعة",
                                farm.plantingDatePrecision?.arabicLabel ?: "غير محددة"
                            )
                            DetailRow(
                                "مصدر تاريخ الزراعة",
                                farm.plantingDateSource ?: "غير محدد"
                            )
                            DetailRow("ملاحظات", farm.notes ?: "لا توجد ملاحظات")
                        }
                    }

                    item {
                        FieldSectionCard(title = "الخريطة والحدود ومناطق الإصابة") {
                            DetailRow(
                                "عدد الحدود / المضلعات المحفوظة",
                                uiState.spatialSummary.boundaryCount.toString()
                            )
                            DetailRow(
                                "عدد مناطق الإصابة والمتابعة",
                                uiState.spatialSummary.affectedAreaCount.toString()
                            )
                            uiState.spatialSummary.latestBoundaryAreaHectares?.let { ha ->
                                DetailRow(
                                    "مساحة آخر مضلع محسوب",
                                    GeoJsonCodec.formatHectares(ha)
                                )
                            }
                            FieldPrimaryButton(
                                text = "فتح خريطة المزرعة وتحديد المناطق",
                                icon = Icons.Default.Map,
                                onClick = { onNavigateToFarmMap(farm.farmId) }
                            )
                        }
                    }

                    item {
                        FieldSectionCard(title = "الزيارات الميدانية والصور الست") {
                            DetailRow(
                                "إجمالي الزيارات المسجلة",
                                uiState.visitsSummary.visitCount.toString()
                            )
                            DetailRow(
                                "إجمالي الصور المحفوظة محلياً",
                                uiState.visitsSummary.totalActivePhotos.toString()
                            )
                            uiState.visitsSummary.latestVisitAtEpochMs?.let { lastAt ->
                                DetailRow(
                                    "تاريخ آخر زيارة",
                                    DateFormatters.formatDateTime(lastAt)
                                )
                            }
                            FieldPrimaryButton(
                                text = "تسجيل زيارة جديدة (أعراض + 6 صور)",
                                icon = Icons.Default.CameraAlt,
                                onClick = { onNavigateToNewVisit(farm.farmId) }
                            )
                            androidx.compose.material3.OutlinedButton(
                                onClick = { onNavigateToVisits(farm.farmId) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("عرض سجل الزيارات (${uiState.visitsSummary.visitCount})")
                            }
                        }
                    }

                    item {
                        FieldSectionCard(title = "حالة مراجعة الخبير والتشخيصات الواردة (قراءة فقط)") {
                            Text(
                                text = "تنبيه صلاحيات: لا يمكن للمندوب الزراعي إنشاء أو تأكيد التشخيصات النهائية. تظهر هنا نتائج المراجعة الواردة من تطبيق الخبير بعد المزامنة، بما يشمل الأمراض والإجهادات غير المرضية.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (uiState.diagnoses.isEmpty()) {
                                Text(
                                    text = "لم تصل تشخيصات بعد لهذه المزرعة — تظل الحالة الافتراضية «لم يفحص» ولا تعني سلامة المزرعة.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    uiState.diagnoses.forEach { dx ->
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = (dx.diseaseOrStressName ?: dx.diagnosisStatus.arabicLabel) +
                                                    " — ${dx.conditionCategory.arabicLabel}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "الحالة: ${dx.diagnosisStatus.arabicLabel} • مستوى الثقة: ${dx.confidenceLevel.arabicLabel}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            HorizontalDivider()
                                        }
                                    }
                                }
                            }

                            if (uiState.reviewRequests.isNotEmpty()) {
                                HorizontalDivider()
                                Text(
                                    text = "طلبات الخبير المرتبطة (${uiState.reviewRequests.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                uiState.reviewRequests.forEach { req ->
                                    androidx.compose.material3.OutlinedButton(
                                        onClick = { onNavigateToRequestResponse(req.requestId) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("الطلب ${req.requestNumber} — ${req.status.arabicLabel}")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        FieldSectionCard(title = "العلاج والتدخلات والمتابعة الميدانية") {
                            DetailRow(
                                "إجمالي العلاجات والتدخلات المسجلة",
                                uiState.treatmentsSummary.treatmentCount.toString()
                            )
                            DetailRow(
                                "إجمالي سجلات المتابعة بعد العلاج",
                                uiState.treatmentsSummary.followUpCount.toString()
                            )
                            uiState.treatmentsSummary.latestAppliedAtEpochMs?.let { lastAt ->
                                DetailRow(
                                    "تاريخ آخر تطبيق علاج",
                                    DateFormatters.formatDate(lastAt)
                                )
                            }
                            FieldPrimaryButton(
                                text = "تسجيل علاج / تدخل جديد",
                                icon = Icons.Default.MedicalServices,
                                onClick = { onNavigateToNewTreatment(farm.farmId) }
                            )
                            androidx.compose.material3.OutlinedButton(
                                onClick = { onNavigateToTreatments(farm.farmId) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("عرض سجل العلاجات والمتابعة (${uiState.treatmentsSummary.treatmentCount})")
                            }
                        }
                    }

                    item {
                        FieldSectionCard(title = "المزامنة وتصدير بيانات GIS (GeoJSON)") {
                            Text(
                                text = "يمكنك تصدير النقطة المرجعية للمزرعة والحدود ومناطق الإصابة بصيغة RFC 7946 GeoJSON (WGS84) جاهزة للاستيراد في PostGIS وأدوات الاستشعار عن بعد، دون إنشاء أي إحداثيات وهمية.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (!uiState.exportError.isNullOrBlank()) {
                                VisibleErrorBanner(message = uiState.exportError)
                            }
                            if (!uiState.exportMessage.isNullOrBlank()) {
                                Surface(
                                    color = FieldGreenContainer,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = uiState.exportMessage,
                                        color = FieldGreenPrimary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = onExportGeoJson,
                                enabled = !uiState.isExportingGeoJson,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (uiState.isExportingGeoJson) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("جاري تصدير GeoJSON...")
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("تصدير ومشاركة GeoJSON للمزرعة")
                                }
                            }

                            OutlinedButton(
                                onClick = onNavigateToSyncCenter,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("فتح مركز المزامنة")
                            }
                        }
                    }

                    item {
                        FieldSectionCard(title = "سجل التغييرات وطابور المزامنة") {
                            Text(
                                text = "عناصر المزامنة المرتبطة: ${uiState.syncQueueItems.size}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            HorizontalDivider()
                            if (uiState.auditLogs.isEmpty()) {
                                Text(
                                    text = "لا توجد سجلات تدقيق محلية.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    uiState.auditLogs.forEach { entry ->
                                        Column {
                                            Text(
                                                text = "${entry.action} — ${entry.actorName}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = DateFormatters.formatDateTime(entry.createdAtEpochMs),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}
