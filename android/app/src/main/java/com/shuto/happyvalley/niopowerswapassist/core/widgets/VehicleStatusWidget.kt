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
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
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
import kotlinx.coroutines.flow.first
import java.util.Locale
import kotlin.math.roundToInt

class VehicleStatusWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as NioAssistApplication
        val repo = app.container.repository
        if (repo.dashboard.value == null) {
            runCatching { repo.loadCachedState() }
        }
        val dash = repo.dashboard.value
        val prefs = runCatching { repo.configStore.preferencesFlow.first() }.getOrNull()
        val isMaterial = prefs?.designStyle == AppDesignStyle.MATERIAL_YOU

        val bgProvider = if (isMaterial) {
            ColorProvider(day = Color(0xFFEFF3FA), night = Color(0xFF191C22))
        } else {
            ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF1C2027))
        }
        val primaryText = ColorProvider(day = Color(0xFF191D24), night = Color(0xFFF3F5F8))
        val secondaryText = ColorProvider(day = Color(0xFF667080), night = Color(0xFF9BA5B4))
        val accentColor = when {
            dash == null -> ColorProvider(day = Color(0xFF3D70B8), night = Color(0xFF8FBDF2))
            (dash.socPercent ?: 100.0) < 20.0 -> ColorProvider(day = Color(0xFFBD3630), night = Color(0xFFF57D75))
            (dash.socPercent ?: 100.0) < 50.0 -> ColorProvider(day = Color(0xFFB86924), night = Color(0xFFF2B563))
            else -> ColorProvider(day = Color(0xFF26855C), night = Color(0xFF73D19E))
        }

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
                                text = dash?.title ?: "换电助手",
                                style = TextStyle(color = primaryText, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                            Text(
                                text = dash?.primaryStatusLabel ?: "点击配置后端连接",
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

                    if (dash == null) {
                        Text(
                            text = "打开 App 完成服务器与账号绑定即可同步车况",
                            style = TextStyle(color = secondaryText, fontSize = 12.sp)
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
                                    style = TextStyle(color = primaryText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                )
                                val sub = buildList {
                                    dash.insideTempC?.let { add(String.format(Locale.US, "车内 %.0f°C", it)) }
                                    dash.lockStatusCode?.let { add(if (it == 1) "已锁车" else "未锁车") }
                                }.joinToString(" · ")
                                if (sub.isNotBlank()) {
                                    Text(text = sub, style = TextStyle(color = secondaryText, fontSize = 11.sp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

class VehicleStatusWidgetReceiver : GlanceAppWidgetReceiver() {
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
