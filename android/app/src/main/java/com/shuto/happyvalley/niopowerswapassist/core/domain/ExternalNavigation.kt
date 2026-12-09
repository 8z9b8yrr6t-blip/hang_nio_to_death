package com.shuto.happyvalley.niopowerswapassist.core.domain

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object ExternalNavigation {

    /**
     * Opens Amap directly if installed (using GCJ-02 converted from backend WGS-84),
     * falling back gracefully to standard Android `geo:` intent chooser.
     */
    fun openExternalMap(
        context: Context,
        wgsLat: Double,
        wgsLon: Double,
        label: String,
        startNavigation: Boolean = false
    ) {
        val gcj = CoordTransform.wgs84ToGcj02(wgsLat, wgsLon)
        val encodedLabel = Uri.encode(label.ifBlank { "目的地" })
        val amapUri = if (startNavigation) {
            Uri.parse("androidamap://navi?sourceApplication=NioAssist&poiname=$encodedLabel&lat=${gcj.latitude}&lon=${gcj.longitude}&dev=0&style=2")
        } else {
            Uri.parse("androidamap://viewMap?sourceApplication=NioAssist&poiname=$encodedLabel&lat=${gcj.latitude}&lon=${gcj.longitude}&dev=0")
        }
        val amapIntent = Intent(Intent.ACTION_VIEW, amapUri).apply {
            setPackage("com.autonavi.minimap")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (amapIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(amapIntent)
            return
        }

        val geoUri = Uri.parse("geo:${gcj.latitude},${gcj.longitude}?q=${gcj.latitude},${gcj.longitude}($encodedLabel)")
        val geoIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (geoIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(Intent.createChooser(geoIntent, "选择地图应用").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } else {
            Toast.makeText(context, "未检测到可用的地图或导航应用", Toast.LENGTH_SHORT).show()
        }
    }
}
