package com.jarvisdiscordbot.dopplerplane.physics

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3D Point in local ENU (East-North-Up) Cartesian coordinates in meters.
 */
data class Point3D(val x: Double, val y: Double, val z: Double)

/**
 * Geodesic coordinate WGS84.
 */
data class GeoPoint(val lat: Double, val lon: Double, val altMeters: Double = 0.0)

object DopplerMath {

    const val SPEED_OF_SOUND = 343.0 // Speed of sound in air (m/s)
    private const val EARTH_RADIUS = 6_371_000.0 // Earth radius in meters

    /**
     * Converts WGS84 (lat, lon, alt) to local ENU Cartesian coordinates relative to [origin].
     */
    fun toLocalEnu(target: GeoPoint, origin: GeoPoint): Point3D {
        val latRad = Math.toRadians(target.lat)
        val originLatRad = Math.toRadians(origin.lat)
        val dLat = latRad - originLatRad
        val dLon = Math.toRadians(target.lon - origin.lon)

        val x = EARTH_RADIUS * dLon * cos(originLatRad)
        val y = EARTH_RADIUS * dLat
        val z = target.altMeters - origin.altMeters

        return Point3D(x, y, z)
    }

    /**
     * Converts local ENU Cartesian point back to WGS84 (lat, lon).
     */
    fun fromLocalEnu(enu: Point3D, origin: GeoPoint): GeoPoint {
        val originLatRad = Math.toRadians(origin.lat)
        val dLat = enu.y / EARTH_RADIUS
        val dLon = enu.x / (EARTH_RADIUS * cos(originLatRad))

        val lat = origin.lat + Math.toDegrees(dLat)
        val lon = origin.lon + Math.toDegrees(dLon)
        val alt = origin.altMeters + enu.z

        return GeoPoint(lat, lon, alt)
    }

    /**
     * Calculates the predicted acoustic Doppler ratio (f / f0) for an aircraft
     * at position [acPos] with velocity [vX, vY] relative to candidate receiver [recPos].
     */
    fun calculateDopplerRatio(
        acPos: Point3D,
        vX: Double,
        vY: Double,
        recPos: Point3D
    ): Double {
        val dx = acPos.x - recPos.x
        val dy = acPos.y - recPos.y
        val dz = acPos.z - recPos.z

        val distance = sqrt(dx * dx + dy * dy + dz * dz)
        if (distance <= 1.0) return 1.0 // Avoid divide-by-zero at zero range

        // Unit vector pointing from receiver to aircraft
        val uX = dx / distance
        val uY = dy / distance

        // Radial component of aircraft velocity moving away from receiver
        val vRadial = vX * uX + vY * uY

        // Doppler formula: f_pred = f0 * (1 - vRadial / c)
        return (1.0 - vRadial / SPEED_OF_SOUND).coerceIn(0.5, 1.5)
    }
}
