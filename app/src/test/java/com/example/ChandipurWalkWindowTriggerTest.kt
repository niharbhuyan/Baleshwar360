package com.example

import com.example.data.notification.TideAndWeatherNotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for Chandipur low-tide seabed walk push notification recession threshold (> 3.5 km).
 */
class ChandipurWalkWindowTriggerTest {

    @Test
    fun thresholdConstantIsExactlyThreePointFiveKm() {
        assertEquals(3.5, TideAndWeatherNotificationManager.LOW_TIDE_WALK_RECESSION_THRESHOLD_KM, 0.0001)
    }

    @Test
    fun recessionStrictlyExceedingThreePointFiveKmTriggersWalkWindowPush() {
        assertFalse(TideAndWeatherNotificationManager.shouldTriggerWalkWindowRecessionPush(0.0))
        assertFalse(TideAndWeatherNotificationManager.shouldTriggerWalkWindowRecessionPush(3.49))
        assertFalse(TideAndWeatherNotificationManager.shouldTriggerWalkWindowRecessionPush(3.5))
        assertFalse(TideAndWeatherNotificationManager.shouldTriggerWalkWindowRecessionPush(Double.NaN))
        assertFalse(TideAndWeatherNotificationManager.shouldTriggerWalkWindowRecessionPush(Double.POSITIVE_INFINITY))

        assertTrue(TideAndWeatherNotificationManager.shouldTriggerWalkWindowRecessionPush(3.51))
        assertTrue(TideAndWeatherNotificationManager.shouldTriggerWalkWindowRecessionPush(4.25))
    }
}
