package com.example

import com.example.util.ResolutionQualityTier
import com.example.util.UltraHd4kCapabilities
import com.example.util.UltraHd4kEngine
import com.example.util.Viewport4kWindowClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UltraHd4kEngineTest {

    @Test
    fun qualityTiers_defineAuthentic4k2kAndHdTargets() {
        assertEquals(3840, ResolutionQualityTier.ULTRA_HD_4K.targetWidthPx)
        assertEquals(2160, ResolutionQualityTier.ULTRA_HD_4K.targetHeightPx)
        assertFalse(ResolutionQualityTier.ULTRA_HD_4K.allowRgb565)
        assertEquals(6.0f, ResolutionQualityTier.ULTRA_HD_4K.maxGalleryZoomScale)

        assertEquals(2560, ResolutionQualityTier.QHD_2K.targetWidthPx)
        assertEquals(1440, ResolutionQualityTier.QHD_2K.targetHeightPx)

        assertEquals(1280, ResolutionQualityTier.HD_DATA_SAVER.targetWidthPx)
        assertEquals(720, ResolutionQualityTier.HD_DATA_SAVER.targetHeightPx)
        assertTrue(ResolutionQualityTier.HD_DATA_SAVER.allowRgb565)
    }

    @Test
    fun viewport4kWindowClass_mapsPhoneTabletAnd4kUltraWideCleanly() {
        val phone = Viewport4kWindowClass.fromWidthDp(390)
        assertEquals(Viewport4kWindowClass.COMPACT, phone)
        assertFalse(phone.usesNavigationRail)

        val foldable = Viewport4kWindowClass.fromWidthDp(700)
        assertEquals(Viewport4kWindowClass.MEDIUM, foldable)
        assertTrue(foldable.usesNavigationRail)

        val tablet = Viewport4kWindowClass.fromWidthDp(960)
        assertEquals(Viewport4kWindowClass.EXPANDED, tablet)
        assertTrue(tablet.usesNavigationRail)

        val ultraWide4k = Viewport4kWindowClass.fromWidthDp(1440)
        assertEquals(Viewport4kWindowClass.ULTRA_WIDE_4K, ultraWide4k)
        assertEquals(3, ultraWide4k.gridColumns)
        assertTrue(ultraWide4k.usesNavigationRail)
    }

    @Test
    fun upgradeImageUrlForQuality_upscalesUnsplashAndWikimediaTo4k() {
        val unsplashLow = "https://images.unsplash.com/photo-123456?w=800&q=75"
        val unsplash4k = UltraHd4kEngine.upgradeImageUrlForQuality(unsplashLow, ResolutionQualityTier.ULTRA_HD_4K)
        assertTrue(unsplash4k.contains("w=3840"))
        assertTrue(unsplash4k.contains("q=95"))

        val wikiThumb = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Chandipur.jpg/640px-Chandipur.jpg"
        val wiki4k = UltraHd4kEngine.upgradeImageUrlForQuality(wikiThumb, ResolutionQualityTier.ULTRA_HD_4K)
        assertTrue(wiki4k.contains("/3840px-Chandipur.jpg"))

        val nonHttp = "android.resource://com.example/drawable/chandipur_beach"
        assertEquals(nonHttp, UltraHd4kEngine.upgradeImageUrlForQuality(nonHttp, ResolutionQualityTier.ULTRA_HD_4K))
    }

    @Test
    fun capabilities_formats4kSummaryAccurately() {
        val cap = UltraHd4kCapabilities(
            physicalWidthPx = 3840,
            physicalHeightPx = 2160,
            refreshRateHz = 120f,
            isNative4kDisplay = true,
            supportsWideColorGamut = true,
            preferredDisplayModeId = 2
        )
        assertEquals("3840×2160 @ 120Hz", cap.resolutionSummary)
        assertTrue(cap.isNative4kDisplay)
        assertTrue(cap.supportsWideColorGamut)
    }
}
