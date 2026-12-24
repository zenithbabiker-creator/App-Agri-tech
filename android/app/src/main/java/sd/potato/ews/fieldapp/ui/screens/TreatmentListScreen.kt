package sd.potato.ews.fieldapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import sd.potato.ews.fieldapp.core.util.DateFormatters
import sd.potato.ews.fieldapp.domain.model.FieldListFilters
import sd.potato.ews.fieldapp.domain.model.Treatment
import sd.potato.ews.fieldapp.domain.model.TreatmentFilterMode
import sd.potato.ews.fieldapp.ui.components.FieldPrimaryButton
import sd.potato.ews.fieldapp.ui.components.FieldSectionCard
import sd.potato.ews.fieldapp.ui.components.SyncStatusBadge
import sd.potato.ews.fieldapp.ui.viewmodel.TreatmentListUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TreatmentListScreen(
    uiState: TreatmentListUiState,
    onNavigateBack: () -> Unit,
    onNavigateToNewTreatment: () -> Unit,
    onNavigateToTreatmentDetail: (String) -> Unit
) {
    val farm = uiState.farm
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedModeName by rememberSaveable { mutableStateOf(TreatmentFilterMode.ALL.name) }
    val selectedMode = remember(selectedModeName) {
        TreatmentFilterMode.entries.firstOrNull { it.name == selectedModeName } ?: TreatmentFilterMode.ALL
    }
    val filteredTreatments = remember(uiState.treatments, searchQuery, selectedMode) {
        FieldListFilters.filterTreatments(uiState.treatments, searchQuery, selectedMode)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        val countLabel = if (filteredTreatments.size == uiState.treatments.size) {
                            "${uiState.treatments.size}"
                        } else {
                            "${filteredTreatments.size} / ${uiState.treatments.size}"
                        }
                        Text("سجل العلاجات والمتابعة ($countLabel)")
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
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNavigateToNewTreatment,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "تسجيل علاج جديد")
            }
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
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (uiState.treatments.isEmpty()) {
                item {
                    FieldSectionCard(title = "لا توجد علاجات أو تدخلات مسجلة بعد") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MedicalServices,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "سجّل التدخلات الزراعية أو المبيدات أو تعديلات الري والتسميد وتابع الاستجابة الظاهرية للنبات عبر الزمن.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            FieldPrimaryButton(
                                text = "تسجيل أول علاج / تدخل",
                                icon = Icons.Default.Add,
                                onClick = onNavigateToNewTreatment
                            )
                        }
                    }
                }
            } else {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("بحث في العلاجات (المنتج، المادة الفعّالة، النوع، ملاحظات)") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "مسح البحث"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TreatmentFilterMode.entries) { mode ->
                            FilterChip(
                                selected = selectedMode == mode,
                                onClick = { selectedModeName = mode.name },
                                label = { Text(mode.arabicLabel) }
                            )
                        }
                    }
                }

                if (filteredTreatments.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "لا توجد علاجات تطابق خيارات البحث أو التصفية الحالية.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(filteredTreatments, key = { it.treatmentId }) { treatment ->
                        TreatmentSummaryCard(
                            treatment = treatment,
                            onClick = { onNavigateToTreatmentDetail(treatment.treatmentId) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TreatmentSummaryCard(
    treatment: Treatment,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.MedicalServices,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = treatment.productName?.takeIf { it.isNotBlank() }
                            ?: treatment.treatmentType.arabicLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                SyncStatusBadge(status = treatment.syncStatus)
            }

            Text(
                text = "النوع: ${treatment.treatmentType.arabicLabel} • الحالة: ${treatment.status.arabicLabel}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "المصدر: ${treatment.source.arabicLabel}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val dateText = treatment.appliedAtEpochMs?.let {
                "تاريخ التطبيق: ${DateFormatters.formatDate(it)}"
            } ?: treatment.plannedAtEpochMs?.let {
                "مخطط ليوم: ${DateFormatters.formatDate(it)}"
            } ?: "تاريخ التسجيل: ${DateFormatters.formatDate(treatment.createdAtEpochMs)}"

            Text(
                text = dateText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
