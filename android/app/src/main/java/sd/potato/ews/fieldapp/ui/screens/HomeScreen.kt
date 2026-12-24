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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.AssignmentLate
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.SudanPotatoReferenceData
import sd.potato.ews.fieldapp.ui.components.DiagnosisStatusBadge
import sd.potato.ews.fieldapp.ui.components.FieldPrimaryButton
import sd.potato.ews.fieldapp.ui.components.FieldSectionCard
import sd.potato.ews.fieldapp.ui.components.SyncStatusBadge
import sd.potato.ews.fieldapp.ui.components.VisibleErrorBanner
import sd.potato.ews.fieldapp.ui.theme.WarningAmber
import sd.potato.ews.fieldapp.ui.theme.WarningAmberContainer
import sd.potato.ews.fieldapp.ui.viewmodel.HomeUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onSaveInitialOperator: (String, String) -> Unit,
    onNavigateToRegisterFarm: () -> Unit,
    onNavigateToFarmList: () -> Unit,
    onNavigateToExpertRequests: () -> Unit,
    onNavigateToDueFollowUps: () -> Unit,
    onNavigateToSyncCenter: () -> Unit,
    onNavigateToFarmDetail: (String) -> Unit,
    onNavigateToFieldGuide: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (uiState.requiresOperatorSetup) {
        OperatorSetupView(
            errorMessage = uiState.onboardingError,
            onSave = onSaveInitialOperator
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "المندوب الزراعي",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "نظام الإنذار المبكر لأمراض البطاطس",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                actions = {
                    IconButton(onClick = onNavigateToFieldGuide) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = "دليل الميدان والتشغيل"
                        )
                    }
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "الإعدادات"
                        )
                    }
                }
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
            item {
                OperatorSummaryCard(
                    representativeName = uiState.preferences.representativeName,
                    defaultState = uiState.preferences.defaultState,
                    farmsCount = uiState.stats.totalFarms,
                    pendingSyncCount = uiState.stats.pendingSyncItems,
                    dueFollowUpsCount = uiState.dueFollowUpsCount,
                    onDueFollowUpsClick = onNavigateToDueFollowUps
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FieldPrimaryButton(
                        text = "تسجيل مزرعة جديدة",
                        icon = Icons.Default.AddLocationAlt,
                        onClick = onNavigateToRegisterFarm
                    )

                    OutlinedButton(
                        onClick = onNavigateToFarmList,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ListAlt,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "قائمة المزارع والبحث (${uiState.stats.totalFarms})",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = onNavigateToExpertRequests,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AssignmentLate,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "طلبات الخبير (${uiState.openExpertRequestsCount})",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = onNavigateToDueFollowUps,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "متابعات العلاج المجدولة (${uiState.scheduledFollowUpsCount})",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = onNavigateToSyncCenter,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "مركز المزامنة (${uiState.stats.pendingSyncItems})",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            if (uiState.recentFarms.isNotEmpty()) {
                item {
                    Text(
                        text = "آخر المزارع المسجلة محلياً",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                items(uiState.recentFarms, key = { it.farmId }) { farm ->
                    RecentFarmCard(
                        farm = farm,
                        onClick = { onNavigateToFarmDetail(farm.farmId) }
                    )
                }
            }

            item {
                PhaseRoadmapCard()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OperatorSetupView(
    errorMessage: String?,
    onSave: (String, String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var defaultState by rememberSaveable { mutableStateOf("") }
    var stateDropdownExpanded by remember { mutableStateOf(false) }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Agriculture,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "تطبيق المندوب الزراعي",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "تعريف المندوب للعمل الميداني دون إنترنت",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        VisibleErrorBanner(message = errorMessage)
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم المندوب الزراعي *") },
                        placeholder = { Text("مثال: أحمد محمد علي") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    ExposedDropdownMenuBox(
                        expanded = stateDropdownExpanded,
                        onExpandedChange = { stateDropdownExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = defaultState,
                            onValueChange = { defaultState = it },
                            label = { Text("الولاية الافتراضية (اختياري)") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = stateDropdownExpanded)
                            },
                            singleLine = true,
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = stateDropdownExpanded,
                            onDismissRequest = { stateDropdownExpanded = false }
                        ) {
                            SudanPotatoReferenceData.commonStates.forEach { stateItem ->
                                DropdownMenuItem(
                                    text = { Text(stateItem) },
                                    onClick = {
                                        defaultState = stateItem
                                        stateDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Text(
                        text = "سيتم حفظ جميع السجلات محلياً في قاعدة بيانات الجهاز مع إنشاء معرف تثبيت مستقل، دون الحاجة لاتصال بالإنترنت.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = { onSave(name, defaultState) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                    ) {
                        Text("بدء العمل الميداني", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun OperatorSummaryCard(
    representativeName: String,
    defaultState: String,
    farmsCount: Int,
    pendingSyncCount: Int,
    dueFollowUpsCount: Int,
    onDueFollowUpsClick: () -> Unit
) {
    FieldSectionCard(title = "حالة العمل الميداني") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Badge,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "المندوب: $representativeName",
                style = MaterialTheme.typography.titleMedium
            )
        }
        if (defaultState.isNotBlank()) {
            Text(
                text = "الولاية الافتراضية: $defaultState",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CloudOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "الوضع المحلي نشط (Offline-First) — الحفظ فوري في SQLite",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        if (dueFollowUpsCount > 0) {
            Surface(
                color = WarningAmberContainer,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, WarningAmber),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onDueFollowUpsClick)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = WarningAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "لديك $dueFollowUpsCount متابعة علاج مستحقة أو متأخرة — اضغط لعرض القائمة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WarningAmber
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatTile(
                label = "المزارع المسجلة",
                value = farmsCount.toString(),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = "بانتظار المزامنة",
                value = pendingSyncCount.toString(),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun RecentFarmCard(
    farm: Farm,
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
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = "${farm.state} — ${farm.locality}" +
                    if (farm.areaName.isNotBlank()) " (${farm.areaName})" else "",
                style = MaterialTheme.typography.bodyMedium,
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

@Composable
private fun PhaseRoadmapCard() {
    FieldSectionCard(title = "نطاق الوحدات المنفذة (تطبيق المندوب الزراعي)") {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "• المرحلة 1 (مفعّلة): تسجيل المزارع، الهوية الفريدة UUID، البحث المحلي، تفاصيل المزرعة، سجل التغييرات، وقائمة انتظار المزامنة.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "• المرحلة 2 (مفعّلة): التقاط GPS الأصلي، دقة الموقع، حفظ الحدود والمضلعات (GeoJSON)، الخريطة المحلية، والسجل الزمني لمناطق الإصابة.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "• المرحلة 3 (مفعّلة): الزيارات الميدانية، الأعراض، والصور الست عبر CameraX مع المعاينة والتخزين المحلي الآمن.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "• المرحلة 4 (مفعّلة — جانب المندوب فقط): عرض التشخيصات الواردة للقراءة فقط، ومراجعة طلبات الخبير والرد عليها بمرفقات إضافية دون استبدال الصور السابقة.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "• المرحلة 5 (مفعّلة): تسجيل العلاجات والتدخلات الزراعية، وجولات المتابعة الميدانية بعد العلاج وصورها المنفصلة دون الخلط بين التحسن الظاهري وزوال المرض.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "• المرحلة 6 (مفعّلة الآن): المزامنة عبر WorkManager وREST API الآمن، وإدارة قائمة الانتظار والتعارضات (تطبيق الخبير والخادم المركزي ولوحة الإدارة تُبنى لاحقاً بشكل منفصل).",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
