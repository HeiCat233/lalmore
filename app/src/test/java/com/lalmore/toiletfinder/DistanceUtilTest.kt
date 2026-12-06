package com.lalmore.toiletfinder

import com.lalmore.toiletfinder.util.DistanceUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Haversine 球面距离的单元测试。
 * 用「赤道 1 度 ≈ 111.19 km」这个已知事实做基准，误差容忍 200m。
 */
class DistanceUtilTest {

    @Test
    fun samePointIsZero() {
        assertEquals(
            0,
            DistanceUtil.haversineMeters(24.823550, 102.853628, 24.823550, 102.853628)
        )
    }

    @Test
    fun oneDegreeLatitudeIsAbout111Km() {
        val meters = DistanceUtil.haversineMeters(0.0, 0.0, 1.0, 0.0)
        assertTrue("实际 $meters m", Math.abs(meters - 111_195) < 200)
    }

    @Test
    fun oneDegreeLongitudeAtEquatorIsAbout111Km() {
        val meters = DistanceUtil.haversineMeters(0.0, 0.0, 0.0, 1.0)
        assertTrue("实际 $meters m", Math.abs(meters - 111_195) < 200)
    }

    @Test
    fun distanceIsSymmetric() {
        val a = DistanceUtil.haversineMeters(24.823550, 102.853628, 24.880000, 102.900000)
        val b = DistanceUtil.haversineMeters(24.880000, 102.900000, 24.823550, 102.853628)
        assertEquals(a, b)
    }

    @Test
    fun shortDistanceIsReasonable() {
        // 昆明呈贡两个相距约 1.1km 的点，结果应落在 1~1.3km
        val meters = DistanceUtil.haversineMeters(24.823550, 102.853628, 24.833550, 102.853628)
        assertTrue("实际 $meters m", meters in 1_000..1_300)
    }
}
