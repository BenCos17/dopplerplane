package com.jarvisdiscordbot.dopplerplane.physics

import com.jarvisdiscordbot.dopplerplane.audio.ObservedFrequencySample
import com.jarvisdiscordbot.dopplerplane.data.Aircraft
import kotlin.math.sqrt

/**
 * Result of the acoustic Doppler position solver.
 */
data class LocationSolverResult(
    val estimatedLocation: GeoPoint,
    val matchedAircraft: Aircraft?,
    val estimatedRestFreqHz: Double,
    val residualRmseHz: Double,
    val confidencePercent: Int,
    val evaluatedGridPointsCount: Int
)

class DopplerPositionSolver {

    /**
     * Finds the receiver ground position (lat, lon) that best fits the observed audio frequency
     * trajectory [observedSamples] against nearby candidate aircraft state vectors [aircraftList].
     *
     * @param seedCenter Center location for grid search (e.g. coarse seed point)
     * @param radiusNm Search radius in nautical miles (e.g. 50–110 nm)
     * @param aircraftList Live aircraft state vectors from ADS-B feed
     * @param observedSamples Audio pitch trajectory samples collected from mic
     */
    fun solvePosition(
        seedCenter: GeoPoint,
        radiusNm: Double,
        aircraftList: List<Aircraft>,
        observedSamples: List<ObservedFrequencySample>
    ): LocationSolverResult? {
        val solverSamples = selectSolverSamples(observedSamples)
        if (solverSamples.size < 5 || aircraftList.isEmpty()) {
            return null
        }

        val validAircraft = aircraftList.filter { it.isValidPosition && (it.groundSpeedKnots ?: 0.0) > 30.0 }
        if (validAircraft.isEmpty()) return null

        // Convert search radius from Nautical Miles to meters (1 NM = 1852 m)
        val radiusMeters = radiusNm * 1852.0

        val referenceTimeMs = solverSamples.last().timestampMs

        var bestLocation: GeoPoint = seedCenter
        var bestAircraft: Aircraft? = null
        var bestRmse = Double.MAX_VALUE
        var bestF0 = 0.0
        var totalGridEvaluated = 0

        // Evaluate candidate aircraft
        for (ac in validAircraft) {
            val acLat = ac.lat!!
            val acLon = ac.lon!!
            val acAltM = ac.altitudeMeters
            val speedMps = ac.speedMps
            val headingRad = ac.headingRad

            // Velocity components in local ENU frame
            val vX = speedMps * Math.sin(headingRad) // East velocity
            val vY = speedMps * Math.cos(headingRad) // North velocity

            // Calculate aircraft positions for each sample timestamp
            val acOrigin = GeoPoint(acLat, acLon, acAltM)
            val acCurrentEnu = DopplerMath.toLocalEnu(acOrigin, seedCenter)

            // Extrapolate aircraft position over sample history assuming steady flight vector
            val samplePositions = solverSamples.map { sample ->
                val dtSec = (sample.timestampMs - referenceTimeMs) / 1000.0
                Point3D(
                    x = acCurrentEnu.x + vX * dtSec,
                    y = acCurrentEnu.y + vY * dtSec,
                    z = acCurrentEnu.z
                )
            }

            // Coarse Grid Search
            val stepSizeMeters = 2000.0 // 2 km grid step
            val gridRadius = radiusMeters.coerceAtMost(200_000.0)
            val dopplerRatios = DoubleArray(samplePositions.size)

            var gridX = -gridRadius
            while (gridX <= gridRadius) {
                var gridY = -gridRadius
                while (gridY <= gridRadius) {
                    if (gridX * gridX + gridY * gridY <= gridRadius * gridRadius) {
                        totalGridEvaluated++
                        val recPos = Point3D(gridX, gridY, 0.0)

                        // Evaluate theoretical Doppler ratios for this receiver position
                        for (i in samplePositions.indices) {
                            dopplerRatios[i] = DopplerMath.calculateDopplerRatio(
                                samplePositions[i],
                                vX,
                                vY,
                                recPos
                            )
                        }

                        // Solve optimal rest frequency f0 using least-squares:
                        // f0 = sum(f_obs * ratio) / sum(ratio^2)
                        var num = 0.0
                        var den = 0.0
                        for (i in solverSamples.indices) {
                            val fObs = solverSamples[i].peakFrequencyHz
                            val r = dopplerRatios[i]
                            num += fObs * r
                            den += r * r
                        }
                        val f0 = if (den > 0.0) num / den else 0.0

                        // Calculate RMSE
                        var sumSqError = 0.0
                        for (i in solverSamples.indices) {
                            val fObs = solverSamples[i].peakFrequencyHz
                            val fPred = f0 * dopplerRatios[i]
                            val err = fObs - fPred
                            sumSqError += err * err
                        }
                        val rmse = sqrt(sumSqError / solverSamples.size)

                        if (rmse < bestRmse) {
                            bestRmse = rmse
                            bestF0 = f0
                            bestAircraft = ac
                            bestLocation = DopplerMath.fromLocalEnu(recPos, seedCenter)
                        }
                    }

                    gridY += stepSizeMeters
                }
                gridX += stepSizeMeters
            }
        }

        if (bestAircraft == null || bestRmse > 50.0) {
            // High error or no good match found
            return null
        }

        // Calculate confidence percentage (100% at 0 Hz RMSE, tapering down)
        val confidence = (100.0 - (bestRmse * 2.0)).coerceIn(10.0, 99.0).toInt()

        return LocationSolverResult(
            estimatedLocation = bestLocation,
            matchedAircraft = bestAircraft,
            estimatedRestFreqHz = bestF0,
            residualRmseHz = bestRmse,
            confidencePercent = confidence,
            evaluatedGridPointsCount = totalGridEvaluated
        )
    }
}

internal fun selectSolverSamples(
    samples: List<ObservedFrequencySample>
): List<ObservedFrequencySample> {
    if (samples.isEmpty()) return samples

    val cutoffMs = samples.last().timestampMs - SOLVER_WINDOW_MS
    val recentSamples = samples.filter { it.timestampMs >= cutoffMs }
    if (recentSamples.size <= MAX_SOLVER_SAMPLES) return recentSamples

    val lastIndex = recentSamples.lastIndex
    return List(MAX_SOLVER_SAMPLES) { index ->
        recentSamples[index * lastIndex / (MAX_SOLVER_SAMPLES - 1)]
    }
}

private const val MAX_SOLVER_SAMPLES = 60
private const val SOLVER_WINDOW_MS = 60_000L
