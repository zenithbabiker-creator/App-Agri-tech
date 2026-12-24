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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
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
import androidx.compose.ui.unit.dp
import sd.potato.ews.fieldapp.core.util.DateFormatters
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.FarmQuickFilterMode
import sd.potato.ews.fieldapp.domain.model.FieldListFilters
import sd.potato.ews.fieldapp.domain.model.SudanPotatoReferenceData
import sd.potato.ews.fieldapp.ui.components.DiagnosisStatusBadge
import sd.potato.ews.fieldapp.ui.components.SyncStatusBadge
import sd.potato.ews.fieldapp.ui.viewmodel.FarmListUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FarmListScreen(
    uiState: FarmListUiState,
    onSearchQueryChange: (String) -> Unit,
    onStateFilterSelected: (String?) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToRegisterFarm: () -> Unit,
    onNavigateToFarmDetail: (String) -> Unit
) {
    var selectedQuickFilterName by rememberSaveable { mutableStateOf(FarmQuickFilterMode.ALL.name) }
    val selectedQuickFilter = remember(selectedQuickFilterName) {
        FarmQuickFilterMode.entries.firstOrNull { it.name == selectedQuickFilterName }
            ?: FarmQuickFilterMode.ALL
    }
    val displayedFarms = remember(uiState.farms, selectedQuickFilter) {
        FieldListFilters.filterFarms(uiState.farms, selectedQuickFilter)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val countLabel = if (displayedFarms.size == uiState.farms.size) {
                        "${uiState.farms.size}"
                    } else {
                        "${displayedFarms.size} / ${uiState.farms.size}"
                    }
                    Text("قائمة المزارع ($countLabel)")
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
                onClick = onNavigateToRegisterFarm,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "تسجيل مزرعة جديدة")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("ابحث بالاسم، الرمز القصير، المزارع، الولاية، أو الصنف...") },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(imageVector = Icons.Default.Clear, contentDescription = "مسح البحث")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = uiState.selectedState == null,
                        onClick = { onStateFilterSelected(null) },
                        label = { Text("كل الولايات") }
                    )
                }
                items(SudanPotatoReferenceData.commonStates) { stateName ->
                    FilterChip(
                        selected = uiState.selectedState == stateName,
                        onClick = {
                            onStateFilterSelected(
                                if (uiState.selectedState == stateName) null else stateName
                            )
                        },
                        label = { Text(stateName) }
                    )
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(FarmQuickFilterMode.entries) { mode ->
                    val count = FieldListFilters.filterFarms(uiState.farms, mode).size
                    FilterChip(
                        selected = selectedQuickFilter == mode,
                        onClick = { selectedQuickFilterName = mode.name },
                        label = { Text("${mode.arabicLabel} ($count)") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            when {
                uiState.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                displayedFarms.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (uiState.searchQuery.isBlank() &&
                                uiState.selectedState == null &&
                                selectedQuickFilter == FarmQuickFilterMode.ALL
                            ) {
                                "لا توجد مزارع مسجلة محلياً حتى الآن.\nاضغط زر (+) لتسجيل أول مزرعة بطاطس."
                            } else {
                                "لا توجد مزارع مطابقة لمعايير البحث والتصفية الحالية."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 88.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(displayedFarms, key = { it.farmId }) { farm ->
                            FarmListItemCard(
                                farm = farm,
                                onClick = { onNavigateToFarmDetail(farm.farmId) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FarmListItemCard(
    farm: Farm,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = farm.farmNameOrCode,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = farm.shortCode,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (!farm.farmerNameOrIdentifier.isNullOrBlank()) {
                Text(
                    text = "المزارع: ${farm.farmerNameOrIdentifier}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Text(
                text = "الموقع الإداري: ${farm.state} • ${farm.locality}" +
                    if (farm.areaName.isNotBlank()) " • ${farm.areaName}" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "المحصول: ${farm.cropType}" +
                    if (!farm.potatoVariety.isNullOrBlank()) " (${farm.potatoVariety})" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "تاريخ التسجيل: ${DateFormatters.formatDateTime(farm.registeredAtEpochMs)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SyncStatusBadge(status = farm.syncStatus)
                DiagnosisStatusBadge(status = farm.diagnosisSummaryStatus)
            }
        }
    }
}
