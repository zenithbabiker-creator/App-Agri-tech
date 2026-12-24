package sd.potato.ews.fieldapp.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.repository.FarmRepository

data class FarmListUiState(
    val searchQuery: String = "",
    val selectedState: String? = null,
    val farms: List<Farm> = emptyList(),
    val isLoading: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
class FarmListViewModel(
    private val farmRepository: FarmRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedState = MutableStateFlow<String?>(null)

    val uiState: StateFlow<FarmListUiState> = combine(searchQuery, selectedState) { query, state ->
        query to state
    }.flatMapLatest { (query, state) ->
        farmRepository.observeAllFarms(searchQuery = query, stateFilter = state)
            .combine(MutableStateFlow(query to state)) { farms, (q, s) ->
                FarmListUiState(
                    searchQuery = q,
                    selectedState = s,
                    farms = farms,
                    isLoading = false
                )
            }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FarmListUiState()
    )

    fun onSearchQueryChange(newQuery: String) {
        searchQuery.value = newQuery
    }

    fun onStateFilterSelected(state: String?) {
        selectedState.value = state
    }
}
