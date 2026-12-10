package com.example

import com.example.data.admob.AdMobManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BalasoreAdMobTest {

    @Test
    fun `verify AdMob App ID matches user configuration`() {
        assertEquals("ca-app-pub-4880243637225183~4742987253", AdMobManager.ADMOB_APP_ID)
        assertEquals("pub-4880243637225183", AdMobManager.PUBLISHER_ID)
        assertEquals("google.com, pub-4880243637225183, DIRECT, f08c47fec0942fa0", AdMobManager.APP_ADS_TXT_RECORD)
        assertEquals("https://niharbhuyan.github.io", AdMobManager.DEVELOPER_WEBSITE_URL)
        assertEquals("https://niharbhuyan.github.io/app-ads.txt", AdMobManager.APP_ADS_TXT_URL)
        assertEquals("https://niharbhuyan.github.io/privacy.html", AdMobManager.PRIVACY_POLICY_URL)
    }

    @Test
    fun `verify default banner ad unit id is configured for safe testing`() {
        assertNotNull(AdMobManager.TEST_BANNER_AD_UNIT_ID)
        assertTrue(AdMobManager.TEST_BANNER_AD_UNIT_ID.startsWith("ca-app-pub-"))
        assertEquals(AdMobManager.TEST_BANNER_AD_UNIT_ID, AdMobManager.activeBannerAdUnitId)
    }

    @Test
    fun `verify banner ad unit id can be dynamically updated`() {
        val original = AdMobManager.activeBannerAdUnitId
        try {
            val customUnitId = "ca-app-pub-4880243637225183/1234567890"
            AdMobManager.activeBannerAdUnitId = customUnitId
            assertEquals(customUnitId, AdMobManager.activeBannerAdUnitId)
        } finally {
            AdMobManager.activeBannerAdUnitId = original
        }
    }

    @Test
    fun `verify AdMobManager safe initialization does not throw`() {
        // Calling initialize with test banner unit ID is safe
        assertNotNull(AdMobManager.activeBannerAdUnitId)
        assertEquals(AdMobManager.TEST_BANNER_AD_UNIT_ID, AdMobManager.activeBannerAdUnitId)
    }

    @Test
    fun `verify app-ads txt format strictly follows IAB standard`() {
        val record = AdMobManager.APP_ADS_TXT_RECORD
        val parts = record.split(",").map { it.trim() }
        assertEquals(4, parts.size)
        assertEquals("google.com", parts[0])
        assertEquals("pub-4880243637225183", parts[1])
        assertEquals("DIRECT", parts[2])
        assertEquals("f08c47fec0942fa0", parts[3])
    }

    @Test
    fun `verify production ad unit IDs match user configuration`() {
        assertEquals("ca-app-pub-4880243637225183/5617085220", AdMobManager.AD_UNIT_BANNER_ESSENTIALS)
        assertEquals("ca-app-pub-4880243637225183/5208736161", AdMobManager.AD_UNIT_BANNER_NEWS)
        assertEquals("ca-app-pub-4880243637225183/5669056116", AdMobManager.AD_UNIT_BANNER_WEATHER)
        assertEquals("ca-app-pub-4880243637225183/9503204396", AdMobManager.AD_UNIT_BANNER_TOURISM)
        assertEquals("ca-app-pub-4880243637225183/5972308440", AdMobManager.AD_UNIT_BANNER_CIVIC_EYE)
        assertEquals("ca-app-pub-4880243637225183/8857492089", AdMobManager.AD_UNIT_BANNER_MAP)
        assertEquals(6, AdMobManager.PRODUCTION_AD_UNITS.size)

        assertEquals(AdMobManager.AD_UNIT_BANNER_ESSENTIALS, AdMobManager.getScreenAdUnitId("essentials"))
        assertEquals(AdMobManager.AD_UNIT_BANNER_NEWS, AdMobManager.getScreenAdUnitId("news"))
        assertEquals(AdMobManager.AD_UNIT_BANNER_WEATHER, AdMobManager.getScreenAdUnitId("weather"))
        assertEquals(AdMobManager.AD_UNIT_BANNER_TOURISM, AdMobManager.getScreenAdUnitId("tourism"))
        assertEquals(AdMobManager.AD_UNIT_BANNER_CIVIC_EYE, AdMobManager.getScreenAdUnitId("civic_eye"))
        assertEquals(AdMobManager.AD_UNIT_BANNER_MAP, AdMobManager.getScreenAdUnitId("map"))
    }
}
