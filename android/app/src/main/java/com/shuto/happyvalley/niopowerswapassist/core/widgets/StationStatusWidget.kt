package com.shuto.happyvalley.niopowerswapassist.core.widgets

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.shuto.happyvalley.niopowerswapassist.MainActivity
import com.shuto.happyvalley.niopowerswapassist.NioAssistApplication
import com.shuto.happyvalley.niopowerswapassist.core.designsystem.AppDesignStyle
import com.shuto.happyvalley.niopowerswapassist.core.domain.BatteryReadinessMapper
import com.shuto.happyvalley.niopowerswapassist.core.domain.BatterySlotStatus
import kotlinx.coroutines.flow.first
import java.util.Locale

class StationStatusWidget : GlanceAppWidget() {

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

        val bgProvider = if (isMaterial) {
            ColorProvider(day = Color(0xFFEFF3FA), night = Color(0xFF191C22))
        } else {
            ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF1C2027))
        }
        val primaryText = ColorProvider(day = Color(0xFF191D24), night = Color(0xFFF3F5F8))
        val secondaryText = ColorProvider(day = Color(0xFF667080), night = Color(0xFF9BA5B4))
        val readyTint = ColorProvider(day = Color(0xFF26855C), night = Color(0xFF73D19E))
        val waitTint = ColorProvider(day = Color(0xFFB86924), night = Color(0xFFF2B563))

        provideContent {
            GlanceTheme {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(bgProvider)
                        .cornerRadius(if (isMaterial) 24.dp else 18.dp)
                        .padding(14.dp)
                        .clickable(actionStartActivity<MainActivity>()),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Vertical.CenterVertically
                    ) {
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                text = station?.stationName ?: "换电站库存",
                                style = TextStyle(color = primaryText, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                            val meta = buildList {
                                add("规格：$preferredTier")
                                station?.distanceKm?.let { add(String.format(Locale.US, "%.1f km", it)) }
                            }.joinToString(" · ")
                            Text(
                                text = meta,
                                style = TextStyle(color = secondaryText, fontSize = 12.sp),
                                maxLines = 1
                            )
                        }
                        Button(
                            text = "刷新",
                            onClick = actionRunCallback<RefreshWidgetsCallback>(),
                            colors = ButtonDefaults.buttonColors(
                                backgroundColor = ColorProvider(day = Color(0x1F3D70B8), night = Color(0x2E8FBDF2)),
                                contentColor = ColorProvider(day = Color(0xFF3D70B8), night = Color(0xFF8FBDF2))
                            )
                        )
                    }

                    Spacer(GlanceModifier.height(8.dp))

                    if (station == null) {
                        Text(
                            text = "暂无换电站缓存，点此刷新",
                            style = TextStyle(color = secondaryText, fontSize = 12.sp)
                        )
                    } else {
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Vertical.CenterVertically
                        ) {
                            Text(
                                text = "可换 $readyCount 块",
                                style = TextStyle(color = readyTint, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "  · 充 $chargingCount 块",
                                style = TextStyle(color = secondaryText, fontSize = 13.sp)
                            )
                            Spacer(GlanceModifier.defaultWeight())
                            val ahead = station.vehiclesAhead
                            Text(
                                text = when {
                                    ahead == null -> "排队 --"
                                    ahead == 0 -> "无需排队"
                                    else -> "前车 $ahead 辆"
                                },
                                style = TextStyle(
                                    color = if ((ahead ?: 0) > 0) waitTint else readyTint,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

class StationStatusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StationStatusWidget()
}
