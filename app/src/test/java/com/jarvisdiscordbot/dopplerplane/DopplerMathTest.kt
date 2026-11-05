package com.jarvisdiscordbot.dopplerplane

import com.jarvisdiscordbot.dopplerplane.physics.DopplerMath
import com.jarvisdiscordbot.dopplerplane.physics.GeoPoint
import com.jarvisdiscordbot.dopplerplane.physics.Point3D
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DopplerMathTest {

    @Test
    fun testEnuCoordinateRoundTrip() {
        val origin = GeoPoint(37.7749, -122.4194, 0.0)
        val target = GeoPoint(37.8000, -122.4000, 1000.0)

        val enu = DopplerMath.toLocalEnu(target, origin)
        val roundTrip = DopplerMath.fromLocalEnu(enu, origin)

        assertEquals(target.lat, roundTrip.lat, 1e-4)
        assertEquals(target.lon, roundTrip.lon, 1e-4)
        assertEquals(target.altMeters, roundTrip.altMeters, 1e-1)
    }

    @Test
    fun testDopplerRatioApproachingAndReceding() {
        val recPos = Point3D(0.0, 0.0, 0.0)

        // Aircraft directly West of receiver (-5000m), flying East at 200 m/s (approaching)
        val acPosApproaching = Point3D(-5000.0, 0.0, 1000.0)
        val ratioApproaching = DopplerMath.calculateDopplerRatio(
            acPos = acPosApproaching,
            vX = 200.0,
            vY = 0.0,
            recPos = recPos
        )

        assertTrue("Approaching aircraft should have ratio > 1.0", ratioApproaching > 1.0)

        // Aircraft directly East of receiver (+5000m), flying East at 200 m/s (receding)
        val acPosReceding = Point3D(5000.0, 0.0, 1000.0)
        val ratioReceding = DopplerMath.calculateDopplerRatio(
            acPos = acPosReceding,
            vX = 200.0,
            vY = 0.0,
            recPos = recPos
        )

        assertTrue("Receding aircraft should have ratio < 1.0", ratioReceding < 1.0)
    }
}
