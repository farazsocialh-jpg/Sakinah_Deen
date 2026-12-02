package com.sakinah.deen.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationSelfTestLogicTest {

    @Test
    fun batteryIsOnlyAProblemWhenOptimisedAndNotConfirmed() {
        assertTrue(batteryNeedsFix(optimized = true, acknowledged = false))
        assertFalse(batteryNeedsFix(optimized = true, acknowledged = true))
        assertFalse(batteryNeedsFix(optimized = false, acknowledged = false))
        assertFalse(batteryNeedsFix(optimized = false, acknowledged = true))
    }

    @Test
    fun batterySelfTestStatusFollowsNeedsFix() {
        assertEquals(SelfTestStatus.WARNING, batterySelfTestStatus(true))
        assertEquals(SelfTestStatus.OK, batterySelfTestStatus(false))
    }
}
