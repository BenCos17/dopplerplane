package com.jarvisdiscordbot.dopplerplane

import com.jarvisdiscordbot.dopplerplane.audio.ObservedFrequencySample
import com.jarvisdiscordbot.dopplerplane.data.Aircraft
import com.jarvisdiscordbot.dopplerplane.physics.DopplerMath
import com.jarvisdiscordbot.dopplerplane.physics.DopplerPositionSolver
import com.jarvisdiscordbot.dopplerplane.physics.GeoPoint
import com.jarvisdiscordbot.dopplerplane.physics.Point3D
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DopplerPositionSolverTest {

    @Test
    fun testSolverSyntheticTrajectoryConvergence() {
        val f0True = 400.0 // True engine rest frequency Hz

        // Aircraft at 3000m altitude flying East at 200 m/s
        val acAltM = 3000.0
        val acSpeedKnots = 200.0 / 0.514444 // ~388.8 kts
        val acHeadingDeg = 90.0 // East

        val aircraft = Aircraft(
            hex = "A1B2C3",
            flightRaw = "TEST123 ",
            lat = 37.7749,
            lon = -122.4194,
            altGeomFeet = (acAltM / 0.3048).toInt(),
            groundSpeedKnots = acSpeedKnots,
            trackHeadingDeg = acHeadingDeg,
            seenSecondsAgo = 0.5
        )

        val referenceTimeMs = 1000_000L
        val vX = 200.0
        val vY = 0.0
        val solver = DopplerPositionSolver()

        // Generate synthetic audio pitch samples over a 30-second window
        val samples = mutableListOf<ObservedFrequencySample>()
        val sampleTimesSec = (-15..15 step 3)

        val acCurrentEnu = Point3D(0.0, 0.0, acAltM)

        for (dtSec in sampleTimesSec) {
            val tMs = referenceTimeMs + (dtSec * 1000L)
            val acPos = Point3D(acCurrentEnu.x + vX * dtSec, acCurrentEnu.y, acCurrentEnu.z)
            val recPos = Point3D(0.0, 0.0, 0.0)

            val dopplerRatio = DopplerMath.calculateDopplerRatio(acPos, vX, vY, recPos)
            val fObs = f0True * dopplerRatio

            samples.add(
                ObservedFrequencySample(
                    timestampMs = tMs,
                    peakFrequencyHz = fObs,
                    peakMagnitude = 1000.0
                )
            )
        }

        // Run position solver with a coarse seed
        val seed = GeoPoint(37.7700, -122.4200, 0.0)
        val result = solver.solvePosition(
            seedCenter = seed,
            radiusNm = 20.0,
            aircraftList = listOf(aircraft),
            observedSamples = samples
        )

        assertNotNull("Solver should return a non-null result", result)
        result?.let { res ->
            assertTrue("Confidence should be above 50%", res.confidencePercent > 50)
            assertTrue("Estimated f0 should be close to 400 Hz", Math.abs(res.estimatedRestFreqHz - f0True) < 15.0)
        }
    }
}
