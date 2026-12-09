package com.shuto.happyvalley.niopowerswapassist

import com.shuto.happyvalley.niopowerswapassist.core.domain.CoordTransform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoordTransformTest {

    @Test
    fun roundTripInChinaIsAccurateWithinTwoMeters() {
        val wgsLat = 31.2304
        val wgsLon = 121.4737
        val gcj = CoordTransform.wgs84ToGcj02(wgsLat, wgsLon)
        // GCJ-02 shifts hundreds of meters in Shanghai
        val shiftMeters = CoordTransform.haversineMeters(wgsLat, wgsLon, gcj.latitude, gcj.longitude)
        assertTrue(shiftMeters in 100.0..1000.0)

        val back = CoordTransform.gcj02ToWgs84(gcj.latitude, gcj.longitude)
        val residualMeters = CoordTransform.haversineMeters(wgsLat, wgsLon, back.latitude, back.longitude)
        assertTrue(residualMeters < 2.0)
    }

    @Test
    fun outOfChinaPassesThroughUnchanged() {
        val londonLat = 51.5074
        val londonLon = -0.1278
        val out = CoordTransform.wgs84ToGcj02(londonLat, londonLon)
        assertEquals(londonLat, out.latitude, 1e-9)
        assertEquals(londonLon, out.longitude, 1e-9)
    }

    @Test
    fun haversineBetweenBeijingAndShanghaiIsReasonable() {
        val meters = CoordTransform.haversineMeters(39.9042, 116.4074, 31.2304, 121.4737)
        assertTrue(meters in 1_050_000.0..1_090_000.0)
    }
}
