package com.shuto.happyvalley.niopowerswapassist.core.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shuto.happyvalley.niopowerswapassist.BuildConfig
import com.shuto.happyvalley.niopowerswapassist.core.designsystem.LocalNioTokens
import com.shuto.happyvalley.niopowerswapassist.core.domain.CoordTransform
import com.shuto.happyvalley.niopowerswapassist.core.domain.ExternalNavigation
import com.shuto.happyvalley.niopowerswapassist.core.domain.LatLon
import java.util.Locale
import kotlin.math.max

object PlatformMapProvider : PlatformMapEngine {
    override val engineName: String = "高德地图插件槽位 (GCJ-02)"
    override val isCommercialKeyConfigured: Boolean
        get() = BuildConfig.AMAP_API_KEY.isNotBlank()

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
        val gcjCenter = remember(center) { center?.let { CoordTransform.wgs84ToGcj02(it.latitude, it.longitude) } }
        val gcjLines = remember(polylines) {
            polylines.map { line ->
                line.copy(points = line.points.map { CoordTransform.wgs84ToGcj02(it.latitude, it.longitude) })
            }
        }
        val gcjPins = remember(pins) {
            pins.map { pin -> pin.copy(position = CoordTransform.wgs84ToGcj02(pin.position.latitude, pin.position.longitude)) }
        }

        Surface(
            modifier = modifier,
            color = tokens.surfaceSecondary,
            shape = MaterialTheme.shapes.medium
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(modifier = Modifier.fillMaxSize().padding(22.dp)) {
                    val all = buildList {
                        gcjLines.forEach { l -> l.points.filter { it.isValid }.forEach { add(it) } }
                        gcjPins.forEach { if (it.position.isValid) add(it.position) }
                        gcjCenter?.takeIf { it.isValid }?.let { add(it) }
                    }
                    if (all.isEmpty()) return@Canvas
                    val minLat = all.minOf { it.latitude }
                    val maxLat = all.maxOf { it.latitude }
                    val minLon = all.minOf { it.longitude }
                    val maxLon = all.maxOf { it.longitude }
                    val latSpan = max(maxLat - minLat, 0.002)
                    val lonSpan = max(maxLon - minLon, 0.002)

                    fun project(pt: LatLon): Offset {
                        val nx = ((pt.longitude - minLon) / lonSpan).toFloat().coerceIn(0f, 1f)
                        val ny = (1.0 - (pt.latitude - minLat) / latSpan).toFloat().coerceIn(0f, 1f)
                        return Offset(nx * size.width, ny * size.height)
                    }

                    gcjLines.forEach { track ->
                        val pts = track.points.filter { it.isValid }
                        if (pts.size >= 2) {
                            val path = Path().apply {
                                val first = project(pts.first())
                                moveTo(first.x, first.y)
                                pts.drop(1).forEach { pt ->
                                    val p = project(pt)
                                    lineTo(p.x, p.y)
                                }
                            }
                            drawPath(
                                path = path,
                                color = Color(track.colorArgb or 0xFF000000L),
                                style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }

                    gcjPins.forEach { pin ->
                        if (pin.position.isValid) {
                            val pos = project(pin.position)
                            drawCircle(color = Color.White, radius = 14f, center = pos)
                            drawCircle(color = Color(pin.colorArgb or 0xFF000000L), radius = 10f, center = pos)
                        }
                    }
                }

                Column(modifier = Modifier.align(Alignment.TopStart).padding(10.dp)) {
                    Text(
                        text = if (isCommercialKeyConfigured) "高德 SDK 就绪 (GCJ-02)" else "GCJ-02 轨迹预览 · 可直达高德地图",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                    gcjCenter?.let {
                        Text(
                            text = String.format(Locale.US, "%.5f, %.5f", it.latitude, it.longitude),
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textPrimary
                        )
                    }
                }

                val focusCoord = center ?: pins.firstOrNull()?.position ?: polylines.firstOrNull()?.points?.firstOrNull()
                if (focusCoord != null) {
                    Row(
                        modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SmallFloatingActionButton(
                            onClick = {
                                ExternalNavigation.openExternalMap(
                                    context = context,
                                    wgsLat = focusCoord.latitude,
                                    wgsLon = focusCoord.longitude,
                                    label = pins.firstOrNull()?.title ?: "车辆位置",
                                    startNavigation = true
                                )
                            },
                            shape = CircleShape,
                            containerColor = tokens.surface,
                            contentColor = tokens.blue
                        ) {
                            Icon(Icons.Outlined.Navigation, contentDescription = "高德地图导航", modifier = Modifier.size(18.dp))
                        }
                        if (onRecenterClick != null) {
                            SmallFloatingActionButton(
                                onClick = onRecenterClick,
                                shape = CircleShape,
                                containerColor = tokens.surface,
                                contentColor = tokens.blue
                            ) {
                                Icon(Icons.Outlined.MyLocation, contentDescription = "归中", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
