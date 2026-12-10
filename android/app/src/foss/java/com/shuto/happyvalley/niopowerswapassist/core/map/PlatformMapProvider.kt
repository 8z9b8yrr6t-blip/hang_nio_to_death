package com.shuto.happyvalley.niopowerswapassist.core.map

import android.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.shuto.happyvalley.niopowerswapassist.core.designsystem.LocalNioTokens
import com.shuto.happyvalley.niopowerswapassist.core.domain.CoordTransform
import com.shuto.happyvalley.niopowerswapassist.core.domain.ExternalNavigation
import com.shuto.happyvalley.niopowerswapassist.core.domain.LatLon
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import kotlin.math.abs

private data class MapRenderData(
    val center: LatLon?,
    val polylines: List<MapTrackPolyline>,
    val pins: List<MapPin>
)

object PlatformMapProvider : PlatformMapEngine {
    override val engineName: String = "MapLibre (OSM · GCJ-02 自动校准)"
    override val isCommercialKeyConfigured: Boolean = true

    private const val OSM_STYLE_JSON = """
        {
          "version": 8,
          "name": "OSM Raster",
          "sources": {
            "osm": {
              "type": "raster",
              "tiles": ["https://tile.openstreetmap.org/{z}/{x}/{y}.png"],
              "tileSize": 256,
              "attribution": "OpenStreetMap"
            }
          },
          "layers": [
            {
              "id": "bg",
              "type": "background",
              "paint": { "background-color": "#ECEFF4" }
            },
            {
              "id": "osm-tiles",
              "type": "raster",
              "source": "osm",
              "minzoom": 0,
              "maxzoom": 19
            }
          ]
        }
    """

    @Composable
    override fun VehicleMapView(
        modifier: Modifier,
        center: LatLon?,
        polylines: List<MapTrackPolyline>,
        pins: List<MapPin>,
        onRecenterClick: (() -> Unit)?
    ) {
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val tokens = LocalNioTokens.current

        val mapView = remember(context) {
            MapLibre.getInstance(context.applicationContext)
            val options = MapLibreMapOptions.createFromAttributes(context).textureMode(true)
            MapView(context, options).apply { onCreate(null) }
        }
        var mapInstance by remember { mutableStateOf<MapLibreMap?>(null) }
        val wgsCenter = remember(center) {
            center?.let { CoordTransform.gcj02ToWgs84(it.latitude, it.longitude) }
        }
        val wgsLines = remember(polylines) {
            polylines.map { line ->
                line.copy(points = line.points.map { CoordTransform.gcj02ToWgs84(it.latitude, it.longitude) })
            }
        }
        val wgsPins = remember(pins) {
            pins.map { pin ->
                pin.copy(position = CoordTransform.gcj02ToWgs84(pin.position.latitude, pin.position.longitude))
            }
        }
        val renderData = remember(wgsCenter, wgsLines, wgsPins) {
            MapRenderData(wgsCenter, wgsLines, wgsPins)
        }
        val latestData by rememberUpdatedState(renderData)
        var trackedLayerIds by remember { mutableStateOf(listOf<String>()) }
        var trackedSourceIds by remember { mutableStateOf(listOf<String>()) }
        var lastAppliedData by remember { mutableStateOf<MapRenderData?>(null) }
        var lastCameraKey by remember { mutableStateOf<String?>(null) }

        DisposableEffect(lifecycleOwner, mapView) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> mapView.onStart()
                    Lifecycle.Event.ON_RESUME -> mapView.onResume()
                    Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                    Lifecycle.Event.ON_STOP -> mapView.onStop()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                mapView.onDestroy()
            }
        }

        Box(modifier = modifier) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = {
                    mapView.getMapAsync { map ->
                        mapInstance = map
                        map.uiSettings.isCompassEnabled = false
                        map.uiSettings.isRotateGesturesEnabled = true
                        map.setStyle(Style.Builder().fromJson(OSM_STYLE_JSON)) { style ->
                            val (sIds, lIds) = applyOverlays(style, latestData, trackedSourceIds, trackedLayerIds)
                            trackedSourceIds = sIds
                            trackedLayerIds = lIds
                            lastAppliedData = latestData
                            fitCamera(map, latestData)
                            lastCameraKey = cameraKey(latestData)
                        }
                    }
                    mapView
                },
                update = {
                    val map = mapInstance ?: return@AndroidView
                    if (renderData == lastAppliedData) return@AndroidView
                    map.getStyle { style ->
                        val (sIds, lIds) = applyOverlays(style, renderData, trackedSourceIds, trackedLayerIds)
                        trackedSourceIds = sIds
                        trackedLayerIds = lIds
                        lastAppliedData = renderData
                        val nextKey = cameraKey(renderData)
                        if (nextKey != lastCameraKey) {
                            fitCamera(map, renderData)
                            lastCameraKey = nextKey
                        }
                    }
                }
            )

            // Attribution pill & interactive action buttons (focusCoord keeps raw GCJ-02 for domestic navigation)
            val focusCoord = center ?: pins.firstOrNull()?.position ?: polylines.firstOrNull()?.points?.firstOrNull()
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (focusCoord != null) {
                    SmallFloatingActionButton(
                        onClick = {
                            ExternalNavigation.openExternalMap(
                                context = context,
                                latitude = focusCoord.latitude,
                                longitude = focusCoord.longitude,
                                label = pins.firstOrNull()?.title ?: "车辆位置"
                            )
                        },
                        shape = CircleShape,
                        containerColor = tokens.surface,
                        contentColor = tokens.blue
                    ) {
                        Icon(Icons.Outlined.Navigation, contentDescription = "外部地图打开", modifier = Modifier.size(18.dp))
                    }
                    SmallFloatingActionButton(
                        onClick = {
                            mapInstance?.let { fitCamera(it, latestData) }
                            onRecenterClick?.invoke()
                        },
                        shape = CircleShape,
                        containerColor = tokens.surface,
                        contentColor = tokens.blue
                    ) {
                        Icon(Icons.Outlined.MyLocation, contentDescription = "归中地图", modifier = Modifier.size(18.dp))
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
                color = tokens.surface.copy(alpha = 0.85f),
                shape = MaterialTheme.shapes.extraSmall
            ) {
                Text(
                    text = "© OSM · 已校准",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }

    private fun applyOverlays(
        style: Style,
        data: MapRenderData,
        oldSources: List<String>,
        oldLayers: List<String>
    ): Pair<List<String>, List<String>> {
        oldLayers.forEach { runCatching { style.removeLayer(it) } }
        oldSources.forEach { runCatching { style.removeSource(it) } }

        val newSources = mutableListOf<String>()
        val newLayers = mutableListOf<String>()

        data.polylines.forEachIndexed { idx, track ->
            if (track.points.size < 2) return@forEachIndexed
            val sId = "track-src-$idx"
            val lId = "track-layer-$idx"
            val geoJson = GeoJsonTrackBuilder.lineStringFeatureCollection(track.points)
            style.addSource(GeoJsonSource(sId, geoJson))
            style.addLayer(
                LineLayer(lId, sId).withProperties(
                    PropertyFactory.lineColor(track.colorArgb.toInt() or 0xFF000000.toInt()),
                    PropertyFactory.lineWidth(4.2f),
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                    PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
                )
            )
            newSources += sId
            newLayers += lId
        }

        data.pins.forEachIndexed { idx, pin ->
            if (!pin.position.isValid) return@forEachIndexed
            val sId = "pin-src-$idx"
            val lId = "pin-layer-$idx"
            val geoJson = GeoJsonTrackBuilder.pinFeatureCollection(pin)
            style.addSource(GeoJsonSource(sId, geoJson))
            style.addLayer(
                CircleLayer(lId, sId).withProperties(
                    PropertyFactory.circleColor(pin.colorArgb.toInt() or 0xFF000000.toInt()),
                    PropertyFactory.circleRadius(7.5f),
                    PropertyFactory.circleStrokeWidth(2.5f),
                    PropertyFactory.circleStrokeColor(Color.WHITE)
                )
            )
            newSources += sId
            newLayers += lId
        }

        return newSources to newLayers
    }

    private fun fitCamera(map: MapLibreMap, data: MapRenderData) {
        val all = buildList {
            data.polylines.forEach { line -> line.points.filter { it.isValid }.forEach { add(it) } }
            data.pins.forEach { if (it.position.isValid) add(it.position) }
            data.center?.takeIf { it.isValid }?.let { add(it) }
        }
        if (all.isEmpty()) {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(31.2304, 121.4737), 11.0))
            return
        }
        val first = all.first()
        val hasSpread = all.any { abs(it.latitude - first.latitude) > 1e-5 || abs(it.longitude - first.longitude) > 1e-5 }
        if (!hasSpread) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(first.latitude, first.longitude), 14.5))
            return
        }
        val builder = LatLngBounds.Builder()
        all.forEach { builder.include(LatLng(it.latitude, it.longitude)) }
        map.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 90))
    }

    private fun cameraKey(data: MapRenderData): String =
        "${data.center?.latitude}:${data.center?.longitude}:${data.polylines.sumOf { it.points.size }}:${data.pins.size}"
}
