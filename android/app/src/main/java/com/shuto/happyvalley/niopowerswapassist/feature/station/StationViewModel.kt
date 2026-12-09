package com.shuto.happyvalley.niopowerswapassist.feature.station

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shuto.happyvalley.niopowerswapassist.core.domain.BatteryReadinessMapper
import com.shuto.happyvalley.niopowerswapassist.core.domain.BatterySlotModel
import com.shuto.happyvalley.niopowerswapassist.core.domain.BatterySlotStatus
import com.shuto.happyvalley.niopowerswapassist.core.domain.StationSnapshotUi
import com.shuto.happyvalley.niopowerswapassist.core.network.CreateSwapOrderOutcome
import com.shuto.happyvalley.niopowerswapassist.core.network.NearbyStation
import com.shuto.happyvalley.niopowerswapassist.core.network.StraightLineEnergyEstimate
import com.shuto.happyvalley.niopowerswapassist.core.network.SwapStation
import com.shuto.happyvalley.niopowerswapassist.core.network.SwapStationSearchItem
import com.shuto.happyvalley.niopowerswapassist.data.AppRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StationUiState(
    val isConfigured: Boolean = false,
    val isControlConfigured: Boolean = false,
    val isUsingSelectedStation: Boolean = false,
    val preferredBatteryType: String = BatteryReadinessMapper.ALL_BATTERY_TYPES,
    val station: StationSnapshotUi? = null,
    val filterOptions: List<String> = BatteryReadinessMapper.defaultFilterOptions,
    val groupedBatteries: Map<String, List<BatterySlotModel>> = emptyMap(),
    val readyCount: Int = 0,
    val chargingCount: Int = 0,
    val occupiedCount: Int = 0,
    val savedStations: List<SwapStation> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<SwapStationSearchItem> = emptyList(),
    val nearbyStations: List<NearbyStation> = emptyList(),
    val energyEstimate: StraightLineEnergyEstimate? = null,
    val isEstimatingEnergy: Boolean = false,
    val isLoading: Boolean = false,
    val isSearching: Boolean = false,
    val isLoadingNearby: Boolean = false,
    val isCreatingOrder: Boolean = false,
    val createdOrder: CreateSwapOrderOutcome? = null,
    val errorMessage: String? = null
)

class StationViewModel(
    private val repository: AppRepository
) : ViewModel() {

    private data class LocalState(
        val searchQuery: String = "",
        val searchResults: List<SwapStationSearchItem> = emptyList(),
        val nearbyStations: List<NearbyStation> = emptyList(),
        val energyEstimate: StraightLineEnergyEstimate? = null,
        val isEstimatingEnergy: Boolean = false,
        val isLoading: Boolean = false,
        val isSearching: Boolean = false,
        val isLoadingNearby: Boolean = false,
        val isCreatingOrder: Boolean = false,
        val createdOrder: CreateSwapOrderOutcome? = null,
        val errorMessage: String? = null
    )

    private val localState = MutableStateFlow(LocalState())

    val uiState: StateFlow<StationUiState> = combine(
        repository.configStore.configFlow,
        repository.configStore.preferencesFlow,
        repository.activeStation,
        repository.savedStations,
        localState
    ) { config, prefs, station, saved, local ->
        val rawBatteries = station?.batteries.orEmpty()
        val filterOptions = BatteryReadinessMapper.availableFilterOptions(
            batteries = rawBatteries,
            preferred = prefs.preferredBatteryType
        )
        val visible = BatteryReadinessMapper.filterBatteries(rawBatteries, prefs.preferredBatteryType)
        val groupedRaw = visible.groupBy { it.groupName }
        val groupedOrdered = BatteryReadinessMapper.sortGroupNames(groupedRaw.keys)
            .associateWith { groupedRaw[it].orEmpty() }

        StationUiState(
            isConfigured = config.isConfigured,
            isControlConfigured = config.isControlConfigured,
            isUsingSelectedStation = prefs.selectedStationId.isNotBlank(),
            preferredBatteryType = prefs.preferredBatteryType,
            station = station,
            filterOptions = filterOptions,
            groupedBatteries = groupedOrdered,
            readyCount = visible.count { it.status == BatterySlotStatus.READY },
            chargingCount = visible.count { it.status == BatterySlotStatus.CHARGING },
            occupiedCount = visible.count { it.status == BatterySlotStatus.OCCUPIED },
            savedStations = saved,
            searchQuery = local.searchQuery,
            searchResults = local.searchResults,
            nearbyStations = local.nearbyStations,
            energyEstimate = local.energyEstimate,
            isEstimatingEnergy = local.isEstimatingEnergy,
            isLoading = local.isLoading,
            isSearching = local.isSearching,
            isLoadingNearby = local.isLoadingNearby,
            isCreatingOrder = local.isCreatingOrder,
            createdOrder = local.createdOrder,
            errorMessage = local.errorMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StationUiState())

    fun ensureLoaded() {
        if (repository.activeStation.value == null) {
            refreshStation()
        }
        viewModelScope.launch {
            runCatching { repository.loadSavedStations() }
        }
    }

    fun refreshStation() {
        viewModelScope.launch {
            localState.update { it.copy(isLoading = true, errorMessage = null, energyEstimate = null) }
            runCatching { repository.refreshCurrentStation() }
                .onSuccess { localState.update { it.copy(isLoading = false) } }
                .onFailure { err ->
                    localState.update { it.copy(isLoading = false, errorMessage = err.message ?: "加载换电站失败") }
                }
        }
    }

    fun switchToNearest() {
        viewModelScope.launch {
            localState.update { it.copy(isLoading = true, errorMessage = null, energyEstimate = null) }
            runCatching { repository.selectNearestStation() }
                .onSuccess { localState.update { it.copy(isLoading = false) } }
                .onFailure { err ->
                    localState.update { it.copy(isLoading = false, errorMessage = err.message ?: "获取最近换电站失败") }
                }
        }
    }

    fun selectStation(stationId: String) {
        viewModelScope.launch {
            localState.update { it.copy(isLoading = true, errorMessage = null, energyEstimate = null) }
            runCatching { repository.selectStationById(stationId) }
                .onSuccess { localState.update { it.copy(isLoading = false) } }
                .onFailure { err ->
                    localState.update { it.copy(isLoading = false, errorMessage = err.message ?: "切换站点失败") }
                }
        }
    }

    fun selectBatteryFilter(type: String) {
        viewModelScope.launch { repository.configStore.setPreferredBatteryType(type) }
    }

    fun updateSearchQuery(query: String) {
        localState.update { it.copy(searchQuery = query) }
    }

    fun searchStations() {
        val query = localState.value.searchQuery.trim()
        if (query.isEmpty()) return
        viewModelScope.launch {
            localState.update { it.copy(isSearching = true, errorMessage = null) }
            runCatching { repository.searchStations(query) }
                .onSuccess { res ->
                    localState.update { it.copy(isSearching = false, searchResults = res.stations) }
                }
                .onFailure { err ->
                    localState.update { it.copy(isSearching = false, errorMessage = err.message ?: "搜索换电站失败") }
                }
        }
    }

    fun loadNearbyAroundVehicle() {
        val pos = repository.dashboard.value?.location
        if (pos == null) {
            localState.update { it.copy(errorMessage = "当前车辆暂无坐标，无法检索周边换电站") }
            return
        }
        viewModelScope.launch {
            localState.update { it.copy(isLoadingNearby = true, errorMessage = null) }
            runCatching { repository.loadNearbyStations(pos.latitude, pos.longitude) }
                .onSuccess { res ->
                    localState.update { it.copy(isLoadingNearby = false, nearbyStations = res.stations) }
                }
                .onFailure { err ->
                    localState.update { it.copy(isLoadingNearby = false, errorMessage = err.message ?: "获取周边站点失败") }
                }
        }
    }

    fun estimateEnergyToCurrentStation() {
        val stationId = repository.activeStation.value?.stationId ?: return
        val pos = repository.dashboard.value?.location
        if (pos == null) {
            localState.update { it.copy(errorMessage = "当前车辆暂无坐标，无法估算抵达电耗") }
            return
        }
        viewModelScope.launch {
            localState.update { it.copy(isEstimatingEnergy = true, errorMessage = null) }
            runCatching {
                repository.estimateStraightLineEnergy(stationId, pos.latitude, pos.longitude)
            }.onSuccess { est ->
                localState.update { it.copy(isEstimatingEnergy = false, energyEstimate = est) }
            }.onFailure { err ->
                localState.update { it.copy(isEstimatingEnergy = false, errorMessage = err.message ?: "能耗估算失败") }
            }
        }
    }

    fun createSwapOrder(stationId: String) {
        if (localState.value.isCreatingOrder) return
        viewModelScope.launch {
            localState.update { it.copy(isCreatingOrder = true, errorMessage = null, createdOrder = null) }
            runCatching { repository.createSwapOrder(stationId) }
                .onSuccess { outcome ->
                    localState.update { it.copy(isCreatingOrder = false, createdOrder = outcome) }
                }
                .onFailure { err ->
                    localState.update { it.copy(isCreatingOrder = false, errorMessage = err.message ?: "创建换电订单失败") }
                }
        }
    }

    fun dismissOrderOutcome() {
        localState.update { it.copy(createdOrder = null) }
    }

    class Factory(private val repository: AppRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = StationViewModel(repository) as T
    }
}
