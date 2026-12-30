package com.wanderwildwood.soramoyo.ui

import com.wanderwildwood.soramoyo.station.StationReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SensorsSilentTest {
    /** What a gateway answers while the sensor outside has no power: nothing but the room it stands in. */
    private val indoorsOnly = StationReading.parse(
        """{"common_list":[],"wh25":[{"intemp":"70.0","unit":"F","inhumi":"40%","abs":"29.10 inHg","rel":"29.92 inHg"}]}""",
    )

    @Test
    fun aGatewayWithoutItsOutdoorSensorIsSilent() {
        assertNull(indoorsOnly.temperature)
        assertEquals("29.92", indoorsOnly.pressure!!.text)
        assertTrue(sensorsSilent(SkyState(reading = indoorsOnly)))
    }

    @Test
    fun aReadingWithATemperatureIsNot() {
        val r = StationReading.parse("""{"common_list":[{"id":"0x02","val":"21.4","unit":"C"}]}""")
        assertFalse(sensorsSilent(SkyState(reading = r)))
        assertFalse(sensorsSilent(SkyState()))
        assertFalse(sensorsSilent(SkyState(reading = indoorsOnly, stationTrouble = StationTrouble.NO_ANSWER)))
    }

    @Test
    fun aGaugeOfItsOwnIsStillShown() {
        val gauge = StationReading.parse("""{"rain":[{"id":"0x0E","val":"1.2 mm/Hr"},{"id":"0x10","val":"12.9 mm"}]}""")
        val shown = indoorsOnly.copy(humidity = 55).withRestOf(gauge)
        assertEquals("12.9", shown.rainToday!!.text)
        assertEquals(55, shown.humidity)
    }
}
