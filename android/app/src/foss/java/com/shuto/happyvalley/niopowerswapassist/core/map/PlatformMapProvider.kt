package com.shuto.happyvalley.niopowerswapassist.core.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shuto.happyvalley.niopowerswapassist.core.designsystem.LocalNioTokens
import com.shuto.happyvalley.niopowerswapassist.core.domain.ExternalNavigation
import com.shuto.happyvalley.niopowerswapassist.core.domain.LatLon
import java.util.Locale

object PlatformMapProvider : PlatformMapEngine {
    override val engineName: String = "MapLibre (OpenStreetMap / WGS-84)"
    override val isCommercialKeyConfigured: Boolean = true

    @Composable
    override fun VehicleMapView(
        modifier: Modifier,
        center: LatLon?,
        polylines: List<MapTrackPolyline>,
        pins: List<MapPin>,
        onRecenterClick: (() -> Unit)?
    ) {
        val tokens = LocalNioTokens.current
        val context = LocalContext.current
        Surface(
            modifier = modifier,
            color = tokens.surfaceSecondary,
            shape = MaterialTheme.shapes.medium
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Outlined.Map, contentDescription = null, tint = tokens.blue)
                Text(
                    text = center?.let { String.format(Locale.US, "WGS-84: %.5f, %.5f", it.latitude, it.longitude) }
                        ?: "暂无车辆坐标",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textPrimary,
                    modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)
                )
                if (center != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                ExternalNavigation.openExternalMap(
                                    context = context,
                                    wgsLat = center.latitude,
                                    wgsLon = center.longitude,
                                    label = pins.firstOrNull()?.title ?: "车辆位置"
                                )
                            }
                        ) {
                            Text("高德 / 地图打开")
                        }
                    }
                }
            }
        }
    }
}
