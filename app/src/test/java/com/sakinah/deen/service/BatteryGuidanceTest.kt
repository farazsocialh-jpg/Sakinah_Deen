package com.sakinah.deen.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryGuidanceTest {

    @Test
    fun oemDeviceWithUnrestrictedBatteryIsNotToldToChangeSettings() {
        val text = BatteryOptimizationGuidance.guidanceFor(
            batteryActive = false,
            oemLabel = "Samsung"
        )
        assertTrue(text.contains("Battery optimisation is off"))
        assertFalse(text.contains("is still on"))
        assertFalse(text.contains("set Battery usage to"))
    }

    @Test
    fun acknowledgedOemDeviceStopsClaimingOptimisationIsStillOn() {
        val text = BatteryOptimizationGuidance.guidanceFor(
            batteryActive = true,
            oemLabel = "Samsung",
            acknowledged = true
        )
        assertTrue(text.contains("you confirmed"))
        assertTrue(text.contains("treat it as unrestricted"))
        assertFalse(text.contains("is still on"))
    }

    @Test
    fun onlyAnActuallyOptimizedDeviceGetsAWarning() {
        val oemWarning = BatteryOptimizationGuidance.guidanceFor(
            batteryActive = true,
            oemLabel = "Xiaomi / Redmi / POCO"
        )
        val plainWarning = BatteryOptimizationGuidance.guidanceFor(
            batteryActive = true,
            oemLabel = null
        )
        assertTrue(oemWarning.contains("battery optimisation is still on"))
        assertTrue(plainWarning.contains("Battery optimisation is on"))
    }
}
