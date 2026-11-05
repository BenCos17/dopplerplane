package com.jarvisdiscordbot.dopplerplane

import com.google.gson.GsonBuilder
import com.jarvisdiscordbot.dopplerplane.data.AdsbResponse
import com.jarvisdiscordbot.dopplerplane.data.FlexibleDoubleAdapter
import com.jarvisdiscordbot.dopplerplane.data.FlexibleIntAdapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class AdsbJsonParsingTest {

    private val gson = GsonBuilder()
        .registerTypeAdapter(Int::class.java, FlexibleIntAdapter())
        .registerTypeAdapter(Int::class.javaObjectType, FlexibleIntAdapter())
        .registerTypeAdapter(Double::class.java, FlexibleDoubleAdapter())
        .registerTypeAdapter(Double::class.javaObjectType, FlexibleDoubleAdapter())
        .create()

    @Test
    fun testParseReadsbReapiJsonWithNumericValues() {
        val jsonPayload = """
            {
              "ac": [
                {
                  "hex": "a4d3f2",
                  "flight": "DAL123 ",
                  "r": "N412DA",
                  "t": "B738",
                  "lat": 37.77492,
                  "lon": -122.41941,
                  "alt_geom": 12000,
                  "alt_baro": 11950,
                  "gs": 340.5,
                  "track": 185.0,
                  "seen": 1.2
                }
              ],
              "total": 1,
              "ctime": 1699999999
            }
        """.trimIndent()

        val response = gson.fromJson(jsonPayload, AdsbResponse::class.java)

        assertNotNull(response)
        assertEquals(1, response.aircraft?.size)

        val ac = response.aircraft!![0]
        assertEquals("a4d3f2", ac.hex)
        assertEquals("DAL123", ac.flightCallsign)
        assertEquals(37.77492, ac.lat!!, 1e-5)
        assertEquals(-122.41941, ac.lon!!, 1e-5)
        assertEquals(12000, ac.altGeomFeet)
        assertEquals(340.5, ac.groundSpeedKnots!!, 1e-2)
        assertEquals(185.0, ac.trackHeadingDeg!!, 1e-2)
        assertEquals(3657.6, ac.altitudeMeters, 1e-1)
    }

    @Test
    fun testParseReadsbReapiJsonWithGroundStrings() {
        val jsonPayload = """
            {
              "ac": [
                {
                  "hex": "b98761",
                  "flight": "GND1 ",
                  "lat": 37.7749,
                  "lon": -122.4194,
                  "alt_geom": "ground",
                  "alt_baro": "ground",
                  "gs": "ground",
                  "track": "ground"
                }
              ]
            }
        """.trimIndent()

        val response = gson.fromJson(jsonPayload, AdsbResponse::class.java)

        assertNotNull(response)
        assertEquals(1, response.aircraft?.size)

        val ac = response.aircraft!![0]
        assertEquals("b98761", ac.hex)
        assertEquals(0, ac.altGeomFeet)
        assertEquals(0, ac.altBaroFeet)
        assertEquals(0.0, ac.groundSpeedKnots!!, 1e-5)
        assertEquals(0.0, ac.trackHeadingDeg!!, 1e-5)
        assertEquals(0.0, ac.altitudeMeters, 1e-5)
    }
}
