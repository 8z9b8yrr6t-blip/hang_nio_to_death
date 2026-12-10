package com.shuto.happyvalley.niopowerswapassist.core.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.shuto.happyvalley.niopowerswapassist.MainActivity
import com.shuto.happyvalley.niopowerswapassist.NioAssistApplication
import com.shuto.happyvalley.niopowerswapassist.core.designsystem.AppDesignStyle
import com.shuto.happyvalley.niopowerswapassist.core.domain.BatteryReadinessMapper
import com.shuto.happyvalley.niopowerswapassist.core.domain.BatterySlotStatus
import com.shuto.happyvalley.niopowerswapassist.core.domain.StationSnapshotUi
import kotlinx.coroutines.flow.first
import java.util.Locale

class StationStatusWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = WidgetLayoutSupport.RESPONSIVE_SIZE_MODE

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as NioAssistApplication
        val repo = app.container.repository
        if (repo.activeStation.value == null) {
            runCatching { repo.loadCachedState() }
        }
        val station = repo.activeStation.value
        val prefs = runCatching { repo.configStore.preferencesFlow.first() }.getOrNull()
        val isMaterial = prefs?.designStyle == AppDesignStyle.MATERIAL_YOU
        val preferredTier = prefs?.preferredBatteryType ?: BatteryReadinessMapper.ALL_BATTERY_TYPES
        val visible = station?.let { BatteryReadinessMapper.filterBatteries(it.batteries, preferredTier) }.orEmpty()
        val readyCount = visible.count { it.status == BatterySlotStatus.READY }
        val chargingCount = visible.count { it.status == BatterySlotStatus.CHARGING }
        val palette = WidgetLayoutSupport.palette(isMaterial)

        provideContent {
            GlanceTheme {
                val size = LocalSize.current
                val corner = if (isMaterial) 22.dp else 18.dp
                when {
                    size.height < 90.dp -> StationStripContent(station, readyCount, chargingCount, palette, corner)
                    size.width < 105.dp -> StationNarrowVerticalContent(station, readyCount, chargingCount, palette, corner)
                    size.width < 210.dp -> StationSquareContent(station, readyCount, chargingCount, palette, corner)
                    else -> StationWideContent(station, preferredTier, readyCount, chargingCount, palette, corner)
                }
            }
        }
    }
}

@Composable
private fun StationStripContent(
    station: StationSnapshotUi?,
    readyCount: Int,
    chargingCount: Int,
    palette: WidgetLayoutSupport.Palette,
    corner: Dp
) {
    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.background)
            .cornerRadius(corner)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (station == null) "换电" else "可换 $readyCount",
            style = TextStyle(color = palette.readyTint, fontSize = 18.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
        Spacer(GlanceModifier.width(8.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = station?.stationName ?: "换电站库存",
                style = TextStyle(color = palette.primaryText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                maxLines = 1
            )
            Text(
                text = if (station == null) "点此同步站况" else "充 $chargingCount · ${queueLabel(station)}",
                style = TextStyle(color = palette.secondaryText, fontSize = 10.sp),
                maxLines = 1
            )
        }
        WidgetLayoutSupport.CompactRefreshBadge(palette)
    }
}

@Composable
private fun StationNarrowVerticalContent(
    station: StationSnapshotUi?,
    readyCount: Int,
    chargingCount: Int,
    palette: WidgetLayoutSupport.Palette,
    corner: Dp
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.background)
            .cornerRadius(corner)
            .padding(8.dp)
            .clickable(actionStartActivity<MainActivity>()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Text(
            text = if (station == null) "--" else "可换 $readyCount",
            style = TextStyle(color = palette.readyTint, fontSize = 18.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
        Text(
            text = if (station == null) "换电站" else "充 $chargingCount 块",
            style = TextStyle(color = palette.secondaryText, fontSize = 11.sp),
            maxLines = 1
        )
        Spacer(GlanceModifier.height(4.dp))
        Text(
            text = station?.stationName ?: "点此刷新",
            style = TextStyle(color = palette.primaryText, fontSize = 10.sp),
            maxLines = 1
        )
    }
}

@Composable
private fun StationSquareContent(
    station: StationSnapshotUi?,
    readyCount: Int,
    chargingCount: Int,
    palette: WidgetLayoutSupport.Palette,
    corner: Dp
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.background)
            .cornerRadius(corner)
            .padding(10.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = station?.stationName ?: "换电站库存",
                style = TextStyle(color = palette.primaryText, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
            WidgetLayoutSupport.CompactRefreshBadge(palette)
        }
        Spacer(GlanceModifier.height(6.dp))
        if (station == null) {
            Text(
                text = "暂无缓存，点此刷新",
                style = TextStyle(color = palette.secondaryText, fontSize = 11.sp),
                maxLines = 1
            )
        } else {
            Text(
                text = "可换 $readyCount 块",
                style = TextStyle(color = palette.readyTint, fontSize = 22.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            Spacer(GlanceModifier.height(2.dp))
            Text(
                text = "充 $chargingCount 块 · ${queueLabel(station)}",
                style = TextStyle(color = palette.secondaryText, fontSize = 11.sp),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StationWideContent(
    station: StationSnapshotUi?,
    preferredTier: String,
    readyCount: Int,
    chargingCount: Int,
    palette: WidgetLayoutSupport.Palette,
    corner: Dp
) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.background)
            .cornerRadius(corner)
            .padding(14.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = station?.stationName ?: "换电站库存",
                    style = TextStyle(color = palette.primaryText, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
                val meta = buildList {
                    add("规格：$preferredTier")
                    station?.distanceKm?.let { add(String.format(Locale.US, "%.1f km", it)) }
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = TextStyle(color = palette.secondaryText, fontSize = 12.sp),
                    maxLines = 1
                )
            }
            Button(
                text = "刷新",
                onClick = actionRunCallback<RefreshWidgetsCallback>(),
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = palette.chipBg,
                    contentColor = palette.chipContent
                )
            )
        }

        Spacer(GlanceModifier.height(8.dp))

        if (station == null) {
            Text(
                text = "暂无换电站缓存，点此刷新",
                style = TextStyle(color = palette.secondaryText, fontSize = 12.sp)
            )
        } else {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "可换 $readyCount 块",
                    style = TextStyle(color = palette.readyTint, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "  · 充 $chargingCount 块",
                    style = TextStyle(color = palette.secondaryText, fontSize = 13.sp)
                )
                Spacer(GlanceModifier.defaultWeight())
                val ahead = station.vehiclesAhead
                Text(
                    text = queueLabel(station),
                    style = TextStyle(
                        color = if ((ahead ?: 0) > 0) palette.waitTint else palette.readyTint,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
    }
}

private fun queueLabel(station: StationSnapshotUi): String = when (val ahead = station.vehiclesAhead) {
    null -> "排队 --"
    0 -> "无需排队"
    else -> "前车 $ahead 辆"
}

class StationStatusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StationStatusWidget()
}

class StationStatusCompactWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StationStatusWidget()
}
