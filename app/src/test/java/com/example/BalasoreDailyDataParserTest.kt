package com.example

import com.example.data.parser.BalasoreDailyDataParser
import com.example.data.remote.OpenWeatherCondition
import com.example.data.remote.OpenWeatherCurrentResponse
import com.example.data.remote.OpenWeatherForecastItem
import com.example.data.remote.OpenWeatherForecastResponse
import com.example.data.remote.OpenWeatherMain
import com.example.data.remote.OpenWeatherRain
import com.example.data.remote.OpenWeatherSys
import com.example.data.remote.OpenWeatherWind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BalasoreDailyDataParserTest {

    @Test
    fun parseRssFeedXml_extractsSanitizedItemsClassifiesCategoriesAndDeduplicates() {
        val sampleRss = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:media="http://search.yahoo.com/mrss/">
              <channel>
                <title>Balasore Local Feed</title>
                <item>
                  <title><![CDATA[Red Alert: Cyclone & Heavy Rain Watch for Chandipur Coast]]></title>
                  <link>https://news.example.org/balasore/cyclone-watch</link>
                  <description><![CDATA[<p>IMD issued alert for <b>Chandipur</b>.<script>alert(1)</script></p>]]></description>
                  <pubDate>Sun, 29 Nov 2026 04:00:00 GMT</pubDate>
                  <source>Sambad English</source>
                  <media:thumbnail url="https://cdn.example.org/chandipur.jpg" />
                </item>
                <item>
                  <title>Red Alert: Cyclone &amp; Heavy Rain Watch for Chandipur Coast</title>
                  <link>https://news.example.org/balasore/duplicate-cyclone-watch</link>
                  <description>Duplicate article should be removed by parser.</description>
                  <pubDate>Sun, 29 Nov 2026 03:30:00 GMT</pubDate>
                </item>
                <item>
                  <title>Khirachora Gopinatha Temple Festival Begins in Remuna</title>
                  <link>https://news.example.org/balasore/remuna-temple</link>
                  <description>Devotees gather for annual heritage celebrations in Remuna.</description>
                  <pubDate>Sun, 29 Nov 2026 02:00:00 GMT</pubDate>
                </item>
                <item>
                  <title>Unsafe Link Article Should Be Skipped</title>
                  <link>javascript:alert('xss')</link>
                  <description>Invalid link scheme must never enter parsed output.</description>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val items = BalasoreDailyDataParser.parseRssFeedXml(
            rawXml = sampleRss,
            defaultSource = "Balasore RSS"
        )

        assertEquals(2, items.size)

        val weatherAlert = items.first { it.category == "Weather" }
        assertTrue(weatherAlert.isBreaking)
        assertEquals("CHANDIPUR", weatherAlert.regionCode)
        assertEquals("https://cdn.example.org/chandipur.jpg", weatherAlert.imageUrl)
        assertFalse(weatherAlert.summary.contains("script", ignoreCase = true))
        assertFalse(weatherAlert.summary.contains("alert(1)"))

        val tourismItem = items.first { it.category == "Tourism" }
        assertEquals("REMUNA", tourismItem.regionCode)
        assertFalse(tourismItem.isBreaking)
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseRssFeedXml_rejectsXxeDoctypeDeclarations() {
        val maliciousXml = """
            <?xml version="1.0"?>
            <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
            <rss><channel><item><title>&xxe; Balasore</title><link>https://example.org/a</link></item></channel></rss>
        """.trimIndent()

        BalasoreDailyDataParser.parseRssFeedXml(maliciousXml)
    }

    @Test
    fun sanitizeHttpUrl_blocksLocalhostPrivateIpsAndNonHttpSchemes() {
        assertNull(BalasoreDailyDataParser.sanitizeHttpUrl("javascript:alert(1)"))
        assertNull(BalasoreDailyDataParser.sanitizeHttpUrl("http://127.0.0.1:8080/internal"))
        assertNull(BalasoreDailyDataParser.sanitizeHttpUrl("http://169.254.169.254/latest/meta-data"))
        assertNull(BalasoreDailyDataParser.sanitizeHttpUrl("https://localhost/admin"))
        assertNotNull(BalasoreDailyDataParser.sanitizeHttpUrl("https://sambadenglish.com/balasore-news"))
    }

    @Test
    fun parseOpenWeatherMapResponses_andOrganizeDailyBrief_buildsFrontendReadyDigest() {
        val current = OpenWeatherCurrentResponse(
            name = "Balasore",
            main = OpenWeatherMain(
                temp = 31.2,
                feelsLike = 35.8,
                tempMin = 26.0,
                tempMax = 33.4,
                pressure = 1005,
                humidity = 82
            ),
            wind = OpenWeatherWind(speed = 11.5, deg = 140, gust = 16.0),
            rain = OpenWeatherRain(oneHour = 28.0),
            weather = listOf(OpenWeatherCondition(id = 502, main = "Rain", description = "heavy intensity rain")),
            dt = 1764396000L,
            sys = OpenWeatherSys(sunrise = 1764376200L, sunset = 1764415800L)
        )
        val forecast = OpenWeatherForecastResponse(
            list = listOf(
                OpenWeatherForecastItem(
                    dt = 1764396000L,
                    main = OpenWeatherMain(temp = 31.0, tempMax = 33.0, tempMin = 26.5, humidity = 80),
                    weather = listOf(OpenWeatherCondition(id = 502, description = "heavy intensity rain")),
                    wind = OpenWeatherWind(speed = 10.0),
                    rain = OpenWeatherRain(threeHours = 20.0),
                    pop = 0.85
                ),
                OpenWeatherForecastItem(
                    dt = 1764482400L,
                    main = OpenWeatherMain(temp = 29.0, tempMax = 30.5, tempMin = 24.5, humidity = 72),
                    weather = listOf(OpenWeatherCondition(id = 801, description = "few clouds")),
                    wind = OpenWeatherWind(speed = 4.5),
                    pop = 0.20
                )
            )
        )

        val digest = BalasoreDailyDataParser.parseOpenWeatherMapResponses(current, forecast)
        assertEquals("Balasore, Odisha", digest.locationName)
        assertEquals("WARNING", digest.alertLevel)
        assertEquals(2, digest.dailyForecast.size)
        assertEquals(85, digest.dailyForecast.first().rainProbabilityPct)

        val rss = """
            <rss version="2.0"><channel>
              <item>
                <title>Kuldiha Wildlife Sanctuary Reopens Eco Trails in Nilagiri</title>
                <link>https://news.example.org/kuldiha</link>
                <description>Forest trails reopened for Balasore winter visitors.</description>
                <pubDate>Sun, 29 Nov 2026 04:00:00 GMT</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val parsedNews = BalasoreDailyDataParser.parseRssFeedXml(rss)
        val brief = BalasoreDailyDataParser.organizeDailyBrief(
            weather = digest,
            rawArticles = parsedNews,
            dateKey = "2026-11-29"
        )

        assertEquals("2026-11-29", brief.dateKey)
        assertEquals(1, brief.news.totalCount)
        assertEquals(1, brief.news.categoryCounts["Tourism"])
        val roomEntity = brief.toDailyUpdateEntity()
        assertEquals("2026-11-29", roomEntity.dateKey)
        assertEquals(1, roomEntity.headlineCount)
    }
}
