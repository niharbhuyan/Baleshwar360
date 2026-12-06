package com.example

import com.example.data.sync.BalasoreDynamicBackendSyncEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BalasoreDynamicBackendSyncTest {

    @Test
    fun parseTourismDeltaJson_separatesActiveUpsertsAndSoftDeletedSpots() {
        val sampleJson = """
            {
              "catalogVersionMs": 1765000999000,
              "deltaSync": true,
              "count": 2,
              "spots": [
                {
                  "spotId": "chandipur_beach",
                  "category": "BEACH",
                  "blockName": "Balasore Sadar",
                  "nameEn": "Chandipur-on-Sea",
                  "nameOr": "ଚାନ୍ଦିପୁର ବେଳାଭୂମି",
                  "shortDescEn": "Receding tide beach in Balasore",
                  "fullDescEn": "Famous 5 km vanishing sea beach.",
                  "latitude": 21.4418,
                  "longitude": 87.0185,
                  "distanceFromBlsKm": 16.0,
                  "status": "OPEN",
                  "statusNoteEn": "Low tide walk safe until 4 PM",
                  "visitingHours": "05:30 AM – 07:30 PM",
                  "bestSeason": "Oct – Mar",
                  "entryFeeInr": 0,
                  "safetyTips": ["Return 30 mins before high tide"],
                  "amenities": ["Parking", "OTDC Panthanivas"],
                  "heroImageUrl": "https://example.com/chandipur.jpg",
                  "galleryUrls": ["https://example.com/1.jpg", "https://example.com/2.jpg"],
                  "isActive": true,
                  "updatedAtMs": 1765000999000
                },
                {
                  "spotId": "legacy_closed_spot",
                  "category": "HERITAGE",
                  "nameEn": "Temporarily Deactivated Spot",
                  "isActive": false,
                  "updatedAtMs": 1765000999000
                }
              ]
            }
        """.trimIndent()

        val batch = BalasoreDynamicBackendSyncEngine.parseTourismDeltaJson(sampleJson)
        assertEquals(1765000999000L, batch.catalogVersionMs)
        assertEquals(1, batch.activeSpots.size)
        assertEquals("chandipur_beach", batch.activeSpots[0].id)
        assertEquals("Beach", batch.activeSpots[0].category)
        assertEquals("Free Entry", batch.activeSpots[0].entryFee)
        assertEquals("https://example.com/1.jpg|https://example.com/2.jpg", batch.activeSpots[0].galleryImageUrls)
        assertEquals(listOf("legacy_closed_spot"), batch.deactivatedSpotIds)
    }

    @Test
    fun parseOwmOneCallAlertsJson_detectsOfficialWindRainAndHeatwaveThresholds() {
        val chandipurZone = BalasoreDynamicBackendSyncEngine.BALASORE_ANCHOR_ZONES[1]
        val nowMs = 1765000000000L
        val owmJson = """
            {
              "current": {
                "temp": 41.4,
                "feels_like": 45.2,
                "wind_speed": 18.5,
                "wind_gust": 23.0,
                "rain": { "1h": 14.0 }
              },
              "hourly": [
                { "rain": { "1h": 15.0 } },
                { "rain": { "1h": 12.0 } },
                { "rain": { "1h": 8.0 } }
              ],
              "alerts": [
                {
                  "sender_name": "IMD Bhubaneswar",
                  "event": "Cyclone Red Warning",
                  "description": "Severe cyclonic storm nearing Balasore coast.",
                  "start": 1765000000,
                  "end": 1765014400
                }
              ]
            }
        """.trimIndent()

        val alerts = BalasoreDynamicBackendSyncEngine.parseOwmOneCallAlertsJson(chandipurZone, owmJson, nowMs)
        val types = alerts.map { it.eventType }.toSet()
        assertTrue(types.contains("OFFICIAL_OWM_ALERT"))
        assertTrue(types.contains("COASTAL_WIND_CYCLONE"))
        assertTrue(types.contains("HEAVY_RAIN_FLOOD"))
        assertTrue(types.contains("HEATWAVE"))
        assertEquals("EMERGENCY", alerts.first { it.eventType == "OFFICIAL_OWM_ALERT" }.severity)
        assertEquals("EMERGENCY", alerts.first { it.eventType == "COASTAL_WIND_CYCLONE" }.severity)
    }

    @Test
    fun parseOpenMeteoZoneAlertsJson_andCooldownFingerprintDeduplication() {
        val rajghatZone = BalasoreDynamicBackendSyncEngine.BALASORE_ANCHOR_ZONES[2]
        val baseTimeMs = 1765000800000L
        val openMeteoJson = """
            {
              "current": {
                "temperature_2m": 31.2,
                "apparent_temperature": 35.0,
                "wind_speed_10m": 52.0,
                "wind_gusts_10m": 66.0,
                "precipitation": 18.0
              },
              "hourly": {
                "precipitation": [14.0, 12.0, 8.0]
              }
            }
        """.trimIndent()

        val alerts = BalasoreDynamicBackendSyncEngine.parseOpenMeteoZoneAlertsJson(rajghatZone, openMeteoJson, baseTimeMs)
        assertTrue(alerts.any { it.eventType == "COASTAL_WIND_CYCLONE" })
        assertTrue(alerts.any { it.eventType == "HEAVY_RAIN_FLOOD" })

        val fp1 = BalasoreDynamicBackendSyncEngine.computeAlertCooldownFingerprint(
            zoneId = rajghatZone.id,
            eventType = "HEAVY_RAIN_FLOOD",
            severity = "WARNING",
            nowMs = baseTimeMs
        )
        val fpWithin2Hours = BalasoreDynamicBackendSyncEngine.computeAlertCooldownFingerprint(
            zoneId = rajghatZone.id,
            eventType = "HEAVY_RAIN_FLOOD",
            severity = "WARNING",
            nowMs = baseTimeMs + 30L * 60_000L
        )
        val fpAfter2Hours = BalasoreDynamicBackendSyncEngine.computeAlertCooldownFingerprint(
            zoneId = rajghatZone.id,
            eventType = "HEAVY_RAIN_FLOOD",
            severity = "WARNING",
            nowMs = baseTimeMs + 3L * 3600_000L
        )
        assertEquals(fp1, fpWithin2Hours)
        assertNotEquals(fp1, fpAfter2Hours)
    }
}
