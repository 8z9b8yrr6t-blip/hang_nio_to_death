package com.shuto.happyvalley.niopowerswapassist.core.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.unit.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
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
import com.shuto.happyvalley.niopowerswapassist.core.domain.VehicleDashboardUi
import kotlinx.coroutines.flow.first
import java.util.Locale
import kotlin.math.roundToInt

internal object WidgetLayoutSupport {
    val STRIP_2X1 = DpSize(110.dp, 48.dp)
    val TALL_1X2 = DpSize(56.dp, 110.dp)
    val SQUARE_2X2 = DpSize(110.dp, 110.dp)
    val WIDE_4X2 = DpSize(240.dp, 110.dp)

    val RESPONSIVE_SIZE_MODE: SizeMode = SizeMode.Responsive(
        setOf(STRIP_2X1, TALL_1X2, SQUARE_2X2, WIDE_4X2)
    )

    data class Palette(
        val background: ColorProvider,
        val primaryText: ColorProvider,
        val secondaryText: ColorProvider,
        val readyTint: ColorProvider,
        val waitTint: ColorProvider,
        val chipBg: ColorProvider,
        val chipContent: ColorProvider
    )

    fun palette(isMaterial: Boolean): Palette = Palette(
        background = if (isMaterial) {
            DayNightColorProvider(day = Color(0xFFEFF3FA), night = Color(0xFF191C22))
        } else {
            DayNightColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF1C2027))
        },
        primaryText = DayNightColorProvider(day = Color(0xFF191D24), night = Color(0xFFF3F5F8)),
        secondaryText = DayNightColorProvider(day = Color(0xFF667080), night = Color(0xFF9BA5B4)),
        readyTint = DayNightColorProvider(day = Color(0xFF26855C), night = Color(0xFF73D19E)),
        waitTint = DayNightColorProvider(day = Color(0xFFB86924), night = Color(0xFFF2B563)),
        chipBg = DayNightColorProvider(day = Color(0x1F3D70B8), night = Color(0x2E8FBDF2)),
        chipContent = DayNightColorProvider(day = Color(0xFF3D70B8), night = Color(0xFF8FBDF2))
    )

    @Composable
    fun CompactRefreshBadge(palette: Palette) {
        Box(
            modifier = GlanceModifier
                .background(palette.chipBg)
                .cornerRadius(10.dp)
                .padding(horizontal = 7.dp, vertical = 3.dp)
                .clickable(actionRunCallback<RefreshWidgetsCallback>()),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "↻",
                style = TextStyle(
                    color = palette.chipContent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
    }
}

class VehicleStatusWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = WidgetLayoutSupport.RESPONSIVE_SIZE_MODE

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as NioAssistApplication
        val repo = app.container.repository
        if (repo.dashboard.value == null) {
            runCatching { repo.loadCachedState() }
        }
        val dash = repo.dashboard.value
        val prefs = runCatching { repo.configStore.preferencesFlow.first() }.getOrNull()
        val isMaterial = prefs?.designStyle == AppDesignStyle.MATERIAL_YOU
        val palette = WidgetLayoutSupport.palette(isMaterial)

        val accentColor = when {
            dash == null -> palette.chipContent
            (dash.socPercent ?: 100.0) < 20.0 -> DayNightColorProvider(day = Color(0xFFBD3630), night = Color(0xFFF57D75))
            (dash.socPercent ?: 100.0) < 50.0 -> palette.waitTint
            else -> palette.readyTint
        }

        provideContent {
            GlanceTheme {
                val size = LocalSize.current
                val corner = if (isMaterial) 22.dp else 18.dp
                when {
                    size.height < 90.dp -> VehicleStripContent(dash, palette, accentColor, corner)
                    size.width < 105.dp -> VehicleNarrowVerticalContent(dash, palette, accentColor, corner)
                    size.width < 210.dp -> VehicleSquareContent(dash, palette, accentColor, corner)
                    else -> VehicleWideContent(dash, palette, accentColor, corner)
                }
            }
        }
    }
}

@Composable
private fun VehicleStripContent(
    dash: VehicleDashboardUi?,
    palette: WidgetLayoutSupport.Palette,
    accentColor: ColorProvider,
    corner: androidx.compose.ui.unit.Dp
) {
    val socText = dash?.socPercent?.let { "${it.roundToInt()}%" } ?: "--%"
    val rangeText = dash?.remainingRangeKm?.let { "${it.roundToInt()} km" } ?: "—"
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
            text = socText,
            style = TextStyle(color = accentColor, fontSize = 20.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
        Spacer(GlanceModifier.width(8.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = rangeText,
                style = TextStyle(color = palette.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                maxLines = 1
            )
            Text(
                text = dash?.title ?: "换电助手",
                style = TextStyle(color = palette.secondaryText, fontSize = 10.sp),
                maxLines = 1
            )
        }
        WidgetLayoutSupport.CompactRefreshBadge(palette)
    }
}

@Composable
private fun VehicleNarrowVerticalContent(
    dash: VehicleDashboardUi?,
    palette: WidgetLayoutSupport.Palette,
    accentColor: ColorProvider,
    corner: androidx.compose.ui.unit.Dp
) {
    val socText = dash?.socPercent?.let { "${it.roundToInt()}%" } ?: "--%"
    val rangeText = dash?.remainingRangeKm?.let { "${it.roundToInt()}km" } ?: "—"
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
            text = socText,
            style = TextStyle(color = accentColor, fontSize = 22.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
        Text(
            text = rangeText,
            style = TextStyle(color = palette.primaryText, fontSize = 11.sp, fontWeight = FontWeight.Medium),
            maxLines = 1
        )
        Spacer(GlanceModifier.height(4.dp))
        Text(
            text = dash?.lockStatusLabel ?: dash?.primaryStatusLabel ?: "未配置",
            style = TextStyle(color = palette.secondaryText, fontSize = 10.sp),
            maxLines = 1
        )
    }
}

@Composable
private fun VehicleSquareContent(
    dash: VehicleDashboardUi?,
    palette: WidgetLayoutSupport.Palette,
    accentColor: ColorProvider,
    corner: androidx.compose.ui.unit.Dp
) {
    val socText = dash?.socPercent?.let { "${it.roundToInt()}%" } ?: "--%"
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
                text = dash?.title ?: "换电助手",
                style = TextStyle(color = palette.primaryText, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
            WidgetLayoutSupport.CompactRefreshBadge(palette)
        }
        Spacer(GlanceModifier.height(4.dp))
        Text(
            text = socText,
            style = TextStyle(color = accentColor, fontSize = 26.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
        Spacer(GlanceModifier.height(2.dp))
        if (dash == null) {
            Text(
                text = "点击配置后端",
                style = TextStyle(color = palette.secondaryText, fontSize = 11.sp),
                maxLines = 1
            )
        } else {
            val rangeStr = dash.remainingRangeKm?.let { "${it.roundToInt()} km" } ?: "—"
            val meta = buildList {
                add(rangeStr)
                dash.insideTempC?.let { add(String.format(Locale.US, "%.0f°C", it)) }
                if (dash.insideTempC == null) {
                    dash.lockStatusCode?.let { add(if (it == 1) "已锁" else "未锁") }
                }
            }.joinToString(" · ")
            Text(
                text = meta,
                style = TextStyle(color = palette.secondaryText, fontSize = 11.sp),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun VehicleWideContent(
    dash: VehicleDashboardUi?,
    palette: WidgetLayoutSupport.Palette,
    accentColor: ColorProvider,
    corner: androidx.compose.ui.unit.Dp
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
                    text = dash?.title ?: "换电助手",
                    style = TextStyle(color = palette.primaryText, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
                Text(
                    text = dash?.primaryStatusLabel ?: "点击配置后端连接",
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

        if (dash == null) {
            Text(
                text = "打开 App 完成服务器与账号绑定即可同步车况",
                style = TextStyle(color = palette.secondaryText, fontSize = 12.sp)
            )
        } else {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Vertical.Bottom
            ) {
                Text(
                    text = dash.socPercent?.let { "${it.roundToInt()}%" } ?: "--%",
                    style = TextStyle(color = accentColor, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(GlanceModifier.defaultWeight())
                Column(horizontalAlignment = Alignment.Horizontal.End) {
                    Text(
                        text = "CLTC ${dash.remainingRangeKm?.let { "${it.roundToInt()} km" } ?: "—"}",
                        style = TextStyle(color = palette.primaryText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    )
                    val sub = buildList {
                        dash.insideTempC?.let { add(String.format(Locale.US, "车内 %.0f°C", it)) }
                        dash.lockStatusCode?.let { add(if (it == 1) "已锁车" else "未锁车") }
                    }.joinToString(" · ")
                    if (sub.isNotBlank()) {
                        Text(text = sub, style = TextStyle(color = palette.secondaryText, fontSize = 11.sp))
                    }
                }
            }
        }
    }
}

class VehicleStatusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = VehicleStatusWidget()
}

class VehicleStatusCompactWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = VehicleStatusWidget()
}

class RefreshWidgetsCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        WidgetRefreshWorker.enqueueImmediate(context)
    }
}
