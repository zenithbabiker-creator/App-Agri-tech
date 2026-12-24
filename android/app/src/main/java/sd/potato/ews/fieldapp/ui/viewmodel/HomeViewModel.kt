package sd.potato.ews.fieldapp.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import sd.potato.ews.fieldapp.core.datastore.AppPreferencesDataStore
import sd.potato.ews.fieldapp.core.datastore.OperatorPreferences
import sd.potato.ews.fieldapp.data.local.dao.TreatmentDao
import sd.potato.ews.fieldapp.data.local.dao.TreatmentFollowUpDao
import sd.potato.ews.fieldapp.data.mapper.toDomain
import sd.potato.ews.fieldapp.domain.model.DueFollowUpPolicy
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.LocalDatabaseStats
import sd.potato.ews.fieldapp.domain.repository.FarmRepository
import sd.potato.ews.fieldapp.domain.repository.ReviewRepository

data class HomeUiState(
    val isLoading: Boolean = true,
    val preferences: OperatorPreferences = OperatorPreferences(),
    val stats: LocalDatabaseStats = LocalDatabaseStats(),
    val openExpertRequestsCount: Int = 0,
    val dueFollowUpsCount: Int = 0,
    val scheduledFollowUpsCount: Int = 0,
    val recentFarms: List<Farm> = emptyList(),
    val onboardingError: String? = null
) {
    val requiresOperatorSetup: Boolean
        get() = !isLoading && preferences.representativeName.isBlank()
}

class HomeViewModel(
    private val preferencesDataStore: AppPreferencesDataStore,
    farmRepository: FarmRepository,
    reviewRepository: ReviewRepository,
    treatmentDao: TreatmentDao,
    treatmentFollowUpDao: TreatmentFollowUpDao
) : ViewModel() {

    private val onboardingError = MutableStateFlow<String?>(null)

    private val followUpDataFlow = combine(
        treatmentDao.observeAllTreatments(),
        treatmentFollowUpDao.observeAllFollowUps()
    ) { treatments, followUps ->
        Pair(treatments.map { it.toDomain() }, followUps.map { it.toDomain() })
    }

    val uiState: StateFlow<HomeUiState> = combine(
        preferencesDataStore.preferencesFlow,
        farmRepository.observeDatabaseStats(),
        farmRepository.observeAllFarms(),
        combine(
            reviewRepository.observeOpenReviewRequestsCount(),
            followUpDataFlow
        ) { openRequests, followUpData -> Pair(openRequests, followUpData) },
        onboardingError
    ) { prefs, stats, farms, alerts, error ->
        val scheduled = DueFollowUpPolicy.computeScheduledFollowUps(
            farms = farms,
            treatments = alerts.second.first,
            followUps = alerts.second.second,
            nowEpochMs = System.currentTimeMillis()
        )
        HomeUiState(
            isLoading = false,
            preferences = prefs,
            stats = stats,
            openExpertRequestsCount = alerts.first,
            dueFollowUpsCount = DueFollowUpPolicy.countActionableDue(scheduled),
            scheduledFollowUpsCount = scheduled.size,
            recentFarms = farms.take(3),
            onboardingError = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    init {
        viewModelScope.launch {
            preferencesDataStore.ensureInstallationId()
        }
    }

    fun saveInitialOperatorProfile(representativeName: String, defaultState: String) {
        if (representativeName.isBlank()) {
            onboardingError.value = "يرجى إدخال اسم المندوب الزراعي للمتابعة"
            return
        }
        viewModelScope.launch {
            runCatching {
                preferencesDataStore.saveOperatorProfile(
                    representativeName = representativeName,
                    defaultState = defaultState
                )
            }.onSuccess {
                onboardingError.value = null
            }.onFailure { throwable ->
                onboardingError.value = throwable.message ?: "تعذر حفظ بيانات المندوب محلياً"
            }
        }
    }
}
