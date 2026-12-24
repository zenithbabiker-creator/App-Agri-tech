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
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import sd.potato.ews.fieldapp.domain.model.DueFollowUpFilterMode
import sd.potato.ews.fieldapp.domain.model.DueFollowUpPolicy
import sd.potato.ews.fieldapp.domain.model.FollowUpUrgency
import sd.potato.ews.fieldapp.domain.model.ScheduledFollowUpItem
import sd.potato.ews.fieldapp.ui.theme.AlertRed
import sd.potato.ews.fieldapp.ui.theme.AlertRedContainer
import sd.potato.ews.fieldapp.ui.theme.InfoBlue
import sd.potato.ews.fieldapp.ui.theme.InfoBlueContainer
import sd.potato.ews.fieldapp.ui.theme.MutedInk
import sd.potato.ews.fieldapp.ui.theme.WarningAmber
import sd.potato.ews.fieldapp.ui.theme.WarningAmberContainer
import sd.potato.ews.fieldapp.ui.viewmodel.DueFollowUpsUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DueFollowUpsScreen(
    uiState: DueFollowUpsUiState,
    onNavigateToTreatmentDetail: (farmId: String, treatmentId: String) -> Unit,
    onNavigateBack: () -> Unit
) {
    var selectedModeName by rememberSaveable { mutableStateOf(DueFollowUpFilterMode.ALL.name) }
    val selectedMode = remember(selectedModeName) {
        DueFollowUpFilterMode.entries.firstOrNull { it.name == selectedModeName }
            ?: DueFollowUpFilterMode.ALL
    }
    val filteredItems = remember(uiState.items, selectedMode) {
        DueFollowUpPolicy.filter(uiState.items, selectedMode)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("متابعات العلاج المجدولة (${uiState.items.size})") },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DueFollowUpFilterMode.entries) { mode ->
                        val count = DueFollowUpPolicy.filter(uiState.items, mode).size
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedModeName = mode.name },
                            label = { Text("${mode.arabicLabel} ($count)") }
                        )
                    }
                }
            }

            if (filteredItems.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EventAvailable,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = if (uiState.items.isEmpty()) {
                                    "لا توجد مواعيد متابعة علاج مجدولة حالياً."
                                } else {
                                    "لا توجد متابعات ضمن هذا التصنيف."
                                },
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "تُحتسب المواعيد من أحدث جولة متابعة لكل علاج غير مكتمل، ولا تظهر بيانات وهمية.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedInk,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredItems, key = { it.treatmentId }) { item ->
                    ScheduledFollowUpCard(
                        item = item,
                        onClick = { onNavigateToTreatmentDetail(item.farmId, item.treatmentId) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScheduledFollowUpCard(
    item: ScheduledFollowUpItem,
    onClick: () -> Unit
) {
    val (bg, fg, icon) = when (item.urgency) {
        FollowUpUrgency.OVERDUE -> Triple(AlertRedContainer, AlertRed, Icons.Default.WarningAmber)
        FollowUpUrgency.DUE_SOON -> Triple(WarningAmberContainer, WarningAmber, Icons.Default.Schedule)
        FollowUpUrgency.UPCOMING -> Triple(InfoBlueContainer, InfoBlue, Icons.Default.EventAvailable)
    }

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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.farmName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${item.farmShortCode} • ${item.state} — ${item.locality}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedInk
                    )
                }
                Surface(
                    color = bg,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = item.urgency.arabicLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = fg
                        )
                    }
                }
            }

            Text(
                text = "العلاج: ${item.treatmentLabel} (${item.treatmentStatus.arabicLabel})",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "موعد المتابعة القادم: ${DateFormatters.formatDate(item.dueAtEpochMs)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = fg
            )
            Text(
                text = "آخر ملاحظة (${DateFormatters.formatDate(item.lastFollowUpAtEpochMs)}): ${item.lastOutcome.arabicLabel}",
                style = MaterialTheme.typography.labelMedium,
                color = MutedInk
            )
        }
    }
}
