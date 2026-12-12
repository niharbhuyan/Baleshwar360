package com.example

import com.example.data.parser.BalasoreDailyDataParser
import com.example.data.sync.DailyNewsWeatherSyncWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BalasoreDailyWeatherAndNewsTest {

    @Test
    fun classifyCategoryAndUrgency_mapsPoliticsEventsCommunityAndWeather() {
        val (politicsCat, _) = BalasoreDailyDataParser.classifyCategoryAndUrgency(
            "Balasore MLA raises coastal highway expansion bill in Odisha Assembly"
        )
        assertEquals("Politics", politicsCat)

        val (eventsCat, _) = BalasoreDailyDataParser.classifyCategoryAndUrgency(
            "Chandipur Bela Mahotsav and Balasore Book Fair opens this weekend"
        )
        assertEquals("Events", eventsCat)

        val (communityCat, _) = BalasoreDailyDataParser.classifyCategoryAndUrgency(
            "Balasore volunteer NGO hosts free blood donation and health camp"
        )
        assertEquals("Community", communityCat)

        val (weatherCat, breaking) = BalasoreDailyDataParser.classifyCategoryAndUrgency(
            "IMD issues cyclone red alert and heavy rain warning for Balasore"
        )
        assertEquals("Weather", weatherCat)
        assertTrue(breaking)
    }

    @Test
    fun dailySevereWeatherEscalation_detectsEscalationFromNormalOrAdvisoryToSevere() {
        assertTrue(DailyNewsWeatherSyncWorker.hasSeverityEscalated("NORMAL", "WARNING"))
        assertTrue(DailyNewsWeatherSyncWorker.hasSeverityEscalated("ADVISORY", "CYCLONE_ALERT"))
        assertTrue(DailyNewsWeatherSyncWorker.hasSeverityEscalated(null, "CRITICAL"))
        assertFalse(DailyNewsWeatherSyncWorker.hasSeverityEscalated("WARNING", "WARNING"))
        assertFalse(DailyNewsWeatherSyncWorker.hasSeverityEscalated("NORMAL", "ADVISORY"))
        assertFalse(DailyNewsWeatherSyncWorker.hasSeverityEscalated("CRITICAL", "NORMAL"))
    }
}
