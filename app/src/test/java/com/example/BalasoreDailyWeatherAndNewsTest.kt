package com.example


import com.example.core.R
import com.example.data.parser.BalasoreDailyDataParser
import com.example.data.service.BalasorePublicNewsWeatherService
import com.example.data.sync.DailyNewsWeatherSyncWorker
import com.example.ui.components.BALASORE_TOURIST_LOCATIONS
import com.example.ui.features.map.BalasoreHotspotMediaResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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

    @Test
    fun parseRssFeedForBalasore_filtersDistrictItemsAndSanitizesTitles() {
        val sampleRss = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <title>Odisha Regional News</title>
                <item>
                  <title>Chandipur Sea Beach sees record tourist footfall - Sambad English</title>
                  <link>https://sambadenglish.com/chandipur-tourism</link>
                  <description>Visitors flock to Chandipur vanishing beach near Balasore.</description>
                  <pubDate>Sun, 14 Dec 2026 06:00:00 +0530</pubDate>
                </item>
                <item>
                  <title>Mumbai coastal metro expansion reaches phase two - National Desk</title>
                  <link>https://example.org/mumbai-metro</link>
                  <description>Metro line testing continues in western suburbs.</description>
                  <pubDate>Sun, 14 Dec 2026 06:15:00 +0530</pubDate>
                </item>
                <item>
                  <title>Remuna Khirachora Gopinath Temple prepares Makar festivities - Pragativadi</title>
                  <link>https://pragativadi.com/remuna-makar</link>
                  <description>Devotees gather in Remuna, Balasore district.</description>
                  <pubDate>Sun, 14 Dec 2026 06:30:00 +0530</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val filtered = BalasorePublicNewsWeatherService.parseRssFeedForBalasore(
            xml = sampleRss,
            defaultSourceName = "Pragativadi",
            requireBalasoreRelevance = true,
            maxItems = 10
        )

        assertEquals(2, filtered.size)
        assertEquals("Remuna Khirachora Gopinath Temple prepares Makar festivities", filtered[0].title)
        assertEquals("Tourism", filtered[0].category)
        assertEquals("Chandipur Sea Beach sees record tourist footfall", filtered[1].title)
        assertEquals("Tourism", filtered[1].category)
    }

    @Test
    fun tourismHotspots_haveRichDescriptionsCoordinatesAndDedicatedImages() {
        assertTrue(BALASORE_TOURIST_LOCATIONS.size >= 10)
        assertTrue(
            BALASORE_TOURIST_LOCATIONS.all { spot ->
                spot.latitude in 20.5..22.5 &&
                    spot.longitude in 86.0..88.0 &&
                    spot.detailedDescEn.isNotBlank() &&
                    spot.timings.isNotBlank()
            }
        )

        val chandipurImg = BalasoreHotspotMediaResolver.primaryDrawableFor("chandipur_beach")
        val talasariImg = BalasoreHotspotMediaResolver.primaryDrawableFor("talasari_beach")
        val panchalingeswarImg = BalasoreHotspotMediaResolver.primaryDrawableFor("panchalingeswar_temple")
        val kuldihaImg = BalasoreHotspotMediaResolver.primaryDrawableFor("kuldiha_wildlife")

        assertEquals(R.drawable.img_chandipur_beach, chandipurImg)
        assertEquals(R.drawable.img_talasari_beach, talasariImg)
        assertEquals(R.drawable.img_panchalingeswar_shrine, panchalingeswarImg)
        assertEquals(R.drawable.img_kuldiha_wildlife, kuldihaImg)
        assertNotEquals(chandipurImg, talasariImg)
        assertNotEquals(panchalingeswarImg, kuldihaImg)
    }
}

