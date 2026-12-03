package com.tripfair.app.data.trips

import org.junit.Assert.assertEquals
import org.junit.Test

class TripPatchTest {
    @Test
    fun `times are sent as HH mm`() {
        assertEquals("""{"dayStart":"07:05","dayEnd":"21:30"}""", TripPatch.times(425, 1290).toString())
    }

    @Test
    fun `a time keeps its place and hub`() {
        assertEquals(
            """{"departureTime":"18:30","departureHub":"AIRPORT","departurePlace":"Sân bay Đà Nẵng"}""",
            TripPatch.departure("18:30", "AIRPORT", " Sân bay Đà Nẵng ").toString(),
        )
        assertEquals("""{"arrivalTime":"14:00","arrivalPlace":null}""", TripPatch.arrival("14:00", " ").toString())
    }

    @Test
    fun `no time clears the place and hub with explicit nulls`() {
        assertEquals("""{"arrivalTime":null,"arrivalPlace":null}""", TripPatch.arrival(null, "Ga Huế").toString())
        assertEquals(
            """{"departureTime":null,"departureHub":null,"departurePlace":null}""",
            TripPatch.departure(null, "STATION", "Ga Huế").toString(),
        )
    }
}
