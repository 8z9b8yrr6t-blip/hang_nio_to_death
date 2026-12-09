package com.shuto.happyvalley.niopowerswapassist.feature.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.EvStation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shuto.happyvalley.niopowerswapassist.core.designsystem.LocalNioTokens
import com.shuto.happyvalley.niopowerswapassist.core.designsystem.NioAssistTheme
import com.shuto.happyvalley.niopowerswapassist.core.designsystem.StyleQuickTogglePill
import com.shuto.happyvalley.niopowerswapassist.core.security.UserPreferences
import com.shuto.happyvalley.niopowerswapassist.di.AppContainer
import com.shuto.happyvalley.niopowerswapassist.feature.insights.InsightsScreen
import com.shuto.happyvalley.niopowerswapassist.feature.settings.SettingsScreen
import com.shuto.happyvalley.niopowerswapassist.feature.settings.SettingsViewModel
import com.shuto.happyvalley.niopowerswapassist.feature.station.StationScreen
import com.shuto.happyvalley.niopowerswapassist.feature.station.StationViewModel
import com.shuto.happyvalley.niopowerswapassist.feature.vehicle.VehicleScreen
import com.shuto.happyvalley.niopowerswapassist.feature.vehicle.VehicleViewModel
import kotlinx.coroutines.launch

private enum class TopTab(val label: String, val title: String, val icon: ImageVector) {
    VEHICLE("车辆", "我的爱车", Icons.Outlined.DirectionsCar),
    STATION("换电站", "换电站", Icons.Outlined.EvStation),
    INSIGHTS("数据", "补能洞察", Icons.Outlined.Analytics),
    SETTINGS("设置", "设置与账号", Icons.Outlined.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NioAssistRoot(container: AppContainer) {
    val prefs by container.configStore.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val scope = rememberCoroutineScope()

    val vehicleVm: VehicleViewModel = viewModel(factory = VehicleViewModel.Factory(container.repository))
    val stationVm: StationViewModel = viewModel(factory = StationViewModel.Factory(container.repository))
    val settingsVm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory(container.repository))

    NioAssistTheme(
        designStyle = prefs.designStyle,
        themeMode = prefs.themeMode
    ) {
        val tokens = LocalNioTokens.current
        var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
        val activeTab = TopTab.entries[selectedTabIndex]

        Scaffold(
            containerColor = tokens.canvas,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = activeTab.title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    },
                    actions = {
                        Row(
                            modifier = Modifier.padding(end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StyleQuickTogglePill(
                                currentStyle = prefs.designStyle,
                                onToggle = { scope.launch { container.configStore.toggleDesignStyle() } }
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = tokens.canvas,
                        titleContentColor = tokens.textPrimary
                    )
                )
            },
            bottomBar = {
                NavigationBar(containerColor = tokens.navContainer) {
                    TopTab.entries.forEachIndexed { index, tab ->
                        val selected = index == selectedTabIndex
                        NavigationBarItem(
                            selected = selected,
                            onClick = { selectedTabIndex = index },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = tokens.blue,
                                selectedTextColor = tokens.blue,
                                indicatorColor = tokens.navIndicator,
                                unselectedIconColor = tokens.textSecondary,
                                unselectedTextColor = tokens.textSecondary
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (activeTab) {
                    TopTab.VEHICLE -> VehicleScreen(
                        viewModel = vehicleVm,
                        onOpenSettings = { selectedTabIndex = TopTab.SETTINGS.ordinal }
                    )
                    TopTab.STATION -> StationScreen(
                        viewModel = stationVm,
                        onOpenSettings = { selectedTabIndex = TopTab.SETTINGS.ordinal }
                    )
                    TopTab.INSIGHTS -> InsightsScreen(
                        onOpenSettings = { selectedTabIndex = TopTab.SETTINGS.ordinal }
                    )
                    TopTab.SETTINGS -> SettingsScreen(viewModel = settingsVm)
                }
            }
        }
    }
}
