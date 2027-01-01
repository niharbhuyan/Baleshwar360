package com.example

import com.example.data.local.CacheMetadataDao
import com.example.data.local.HotspotDao
import com.example.data.service.BalasorePublicTourismApiService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock

class BalasorePublicTourismApiServiceTest {

    private fun createService(): BalasorePublicTourismApiService =
        BalasorePublicTourismApiService(
            hotspotDao = mock(HotspotDao::class.java),
            cacheMetadataDao = mock(CacheMetadataDao::class.java)
        )

    @Test
    fun parseWikipediaGeoJson_extractsValidAttractionsAndSkipsNoise() {
        val sampleJson = """
            {
              "query": {
                "pages": {
                  "101": {
                    "title": "Chandipur Beach",
                    "extract": "Chandipur is a unique receding sea beach in Balasore district, Odisha.",
                    "coordinates": [{"lat": 21.4671, "lon": 87.0309}],
                    "thumbnail": {"source": "https://upload.wikimedia.org/chandipur.jpg"}
                  },
                  "102": {
                    "title": "Balasore railway station",
                    "extract": "Balasore railway station serves the town of Balasore on the Howrah-Chennai line.",
                    "coordinates": [{"lat": 21.4945, "lon": 86.9234}]
                  },
                  "103": {
                    "title": "Raibania Fort",
                    "extract": "Raibania Fort is a medieval fortress complex located in northern Balasore district.",
                    "coordinates": [{"lat": 21.9234, "lon": 87.1753}]
                  }
                }
              }
            }
        """.trimIndent()

        val parsed = createService().parseWikipediaGeoJson(sampleJson, anchorLabel = "Balasore", nowMs = 1_700_000_000_000L)

        assertEquals(2, parsed.size)
        val beach = parsed.first { it.name == "Chandipur Beach" }
        assertEquals("Beach", beach.category)
        assertTrue(beach.id.startsWith("wiki_"))
        assertEquals("https://upload.wikimedia.org/chandipur.jpg", beach.imageUrl)

        val fort = parsed.first { it.name == "Raibania Fort" }
        assertEquals("Heritage", fort.category)
        assertTrue(fort.distanceKmFromBls > 20)
    }

    @Test
    fun parseOverpassJson_parsesNodeAndWayCenterCoordinates() {
        val sampleJson = """
            {
              "elements": [
                {
                  "type": "node",
                  "id": 9001,
                  "lat": 21.4820,
                  "lon": 86.7315,
                  "tags": {
                    "name": "Ayodhya Marichi Temple",
                    "name:or": "ମାରୀଚି ମନ୍ଦିର",
                    "historic": "temple",
                    "fee": "no"
                  }
                },
                {
                  "type": "way",
                  "id": 9002,
                  "center": {"lat": 21.5236, "lon": 87.0398},
                  "tags": {
                    "name:en": "Inchudi Salt Satyagraha Memorial",
                    "tourism": "attraction",
                    "opening_hours": "06:30-18:00"
                  }
                },
                {
                  "type": "node",
                  "id": 9003,
                  "lat": 21.4900,
                  "lon": 86.9300,
                  "tags": {
                    "name": "Balasore District College"
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = createService().parseOverpassJson(sampleJson, nowMs = 1_700_000_000_000L)

        assertEquals(2, parsed.size)
        val temple = parsed.first { it.id == "osm_9001" }
        assertEquals("Temple", temple.category)
        assertEquals("Free Entry", temple.entryFee)
        assertEquals("ମାରୀଚି ମନ୍ଦିର", temple.odiaName)

        val memorial = parsed.first { it.id == "osm_9002" }
        assertEquals("Heritage", memorial.category)
        assertEquals("06:30-18:00", memorial.timings)
    }

    @Test
    fun isTourismRelevantTitle_filtersAdministrativeAndTransitPages() {
        assertFalse(BalasorePublicTourismApiService.isTourismRelevantTitle("Balasore Assembly constituency"))
        assertFalse(BalasorePublicTourismApiService.isTourismRelevantTitle("Remuna block"))
        assertTrue(BalasorePublicTourismApiService.isTourismRelevantTitle("Panchalingeswar Temple"))
        assertTrue(BalasorePublicTourismApiService.isTourismRelevantTitle("Kuldiha Wildlife Sanctuary"))
    }
}
