package com.jarvisdiscordbot.dopplerplane.data

import com.google.gson.TypeAdapter
import com.google.gson.annotations.JsonAdapter
import com.google.gson.annotations.SerializedName
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.google.gson.stream.JsonWriter

/**
 * Handles JSON fields that can be either numbers or strings like "ground".
 */
class FlexibleIntAdapter : TypeAdapter<Int?>() {
    override fun write(out: JsonWriter, value: Int?) {
        if (value == null) {
            out.nullValue()
        } else {
            out.value(value)
        }
    }

    override fun read(reader: JsonReader): Int? {
        return when (reader.peek()) {
            JsonToken.NULL -> {
                reader.nextNull()
                null
            }
            JsonToken.NUMBER -> {
                reader.nextInt()
            }
            JsonToken.STRING -> {
                val str = reader.nextString()
                if (str.equals("ground", ignoreCase = true)) {
                    0
                } else {
                    str.toIntOrNull()
                }
            }
            JsonToken.BOOLEAN -> {
                reader.nextBoolean()
                null
            }
            else -> {
                reader.skipValue()
                null
            }
        }
    }
}

/**
 * Handles JSON fields that can be either numbers or strings like "ground".
 */
class FlexibleDoubleAdapter : TypeAdapter<Double?>() {
    override fun write(out: JsonWriter, value: Double?) {
        if (value == null) {
            out.nullValue()
        } else {
            out.value(value)
        }
    }

    override fun read(reader: JsonReader): Double? {
        return when (reader.peek()) {
            JsonToken.NULL -> {
                reader.nextNull()
                null
            }
            JsonToken.NUMBER -> {
                reader.nextDouble()
            }
            JsonToken.STRING -> {
                val str = reader.nextString()
                if (str.equals("ground", ignoreCase = true)) {
                    0.0
                } else {
                    str.toDoubleOrNull()
                }
            }
            JsonToken.BOOLEAN -> {
                reader.nextBoolean()
                null
            }
            else -> {
                reader.skipValue()
                null
            }
        }
    }
}

/**
 * Top-level response from readsb / reapi / adsb.lol endpoint: /v2/point/{lat}/{lon}/{radius}
 */
data class AdsbResponse(
    @SerializedName("ac")
    val aircraft: List<Aircraft>? = emptyList(),

    @SerializedName("total")
    val total: Int? = 0,

    @SerializedName("ctime")
    val serverTime: Long? = 0L,

    @SerializedName("msg")
    val message: String? = null
)

/**
 * State vector for an individual aircraft in the ADS-B feed.
 */
data class Aircraft(
    @SerializedName("hex")
    val hex: String,

    @SerializedName("flight")
    val flightRaw: String? = null,

    @SerializedName("r")
    val registration: String? = null,

    @SerializedName("t")
    val typeCode: String? = null,

    @SerializedName("lat")
    @JsonAdapter(FlexibleDoubleAdapter::class)
    val lat: Double? = null,

    @SerializedName("lon")
    @JsonAdapter(FlexibleDoubleAdapter::class)
    val lon: Double? = null,

    @SerializedName("alt_geom")
    @JsonAdapter(FlexibleIntAdapter::class)
    val altGeomFeet: Int? = null,

    @SerializedName("alt_baro")
    @JsonAdapter(FlexibleIntAdapter::class)
    val altBaroFeet: Int? = null,

    @SerializedName("gs")
    @JsonAdapter(FlexibleDoubleAdapter::class)
    val groundSpeedKnots: Double? = null,

    @SerializedName("track")
    @JsonAdapter(FlexibleDoubleAdapter::class)
    val trackHeadingDeg: Double? = null,

    @SerializedName("seen")
    @JsonAdapter(FlexibleDoubleAdapter::class)
    val seenSecondsAgo: Double? = null
) {
    /** Cleaned callsign string */
    val flightCallsign: String
        get() = flightRaw?.trim() ?: hex.uppercase()

    /** Best available altitude converted to meters */
    val altitudeMeters: Double
        get() {
            val feet = altGeomFeet ?: altBaroFeet ?: 0
            return feet * 0.3048
        }

    /** Ground speed converted to m/s */
    val speedMps: Double
        get() = (groundSpeedKnots ?: 0.0) * 0.514444

    /** Track heading converted to radians */
    val headingRad: Double
        get() = Math.toRadians(trackHeadingDeg ?: 0.0)

    val isValidPosition: Boolean
        get() = lat != null && lon != null && lat != 0.0 && lon != 0.0
}
