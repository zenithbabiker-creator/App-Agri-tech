package sd.potato.ews.fieldapp.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import sd.potato.ews.fieldapp.data.local.dao.TreatmentDao
import sd.potato.ews.fieldapp.data.local.dao.TreatmentFollowUpDao
import sd.potato.ews.fieldapp.data.mapper.toDomain
import sd.potato.ews.fieldapp.domain.model.DueFollowUpPolicy
import sd.potato.ews.fieldapp.domain.model.ScheduledFollowUpItem
import sd.potato.ews.fieldapp.domain.repository.FarmRepository

data class DueFollowUpsUiState(
    val isLoading: Boolean = true,
    val items: List<ScheduledFollowUpItem> = emptyList()
)

class DueFollowUpsViewModel(
    farmRepository: FarmRepository,
    treatmentDao: TreatmentDao,
    treatmentFollowUpDao: TreatmentFollowUpDao
) : ViewModel() {

    val uiState: StateFlow<DueFollowUpsUiState> = combine(
        farmRepository.observeAllFarms(),
        treatmentDao.observeAllTreatments(),
        treatmentFollowUpDao.observeAllFollowUps()
    ) { farms, treatmentEntities, followUpEntities ->
        val scheduled = DueFollowUpPolicy.computeScheduledFollowUps(
            farms = farms,
            treatments = treatmentEntities.map { it.toDomain() },
            followUps = followUpEntities.map { it.toDomain() },
            nowEpochMs = System.currentTimeMillis()
        )
        DueFollowUpsUiState(
            isLoading = false,
            items = scheduled
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DueFollowUpsUiState()
    )
}
