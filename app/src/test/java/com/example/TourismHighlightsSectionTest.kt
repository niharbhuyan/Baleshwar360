package com.example

import com.example.data.local.ReviewEntity
import com.example.ui.features.tourism.BalasoreTourismHighlightsCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TourismHighlightsSectionTest {

    @Test
    fun `TourismHighlightsCatalog contains 8 Balasore sites with valid GPS coordinates, 4K images, and historical context`() {
        val sites = BalasoreTourismHighlightsCatalog.highlights
        assertEquals(8, sites.size)

        val slugs = sites.map { it.slug }.toSet()
        assertTrue(slugs.contains("chandipur-beach"))
        assertTrue(slugs.contains("remuna-khirachora-gopinath"))
        assertTrue(slugs.contains("panchalingeswar-temple"))
        assertTrue(slugs.contains("raibania-fort"))

        for (site in sites) {
            assertTrue("${site.slug} latitude in Balasore bounds", site.latitude in 21.35..21.96)
            assertTrue("${site.slug} longitude in Balasore bounds", site.longitude in 86.56..87.53)
            assertTrue("${site.slug} has 4K image assets", site.images4k.isNotEmpty())
            assertTrue(
                "${site.slug} primary image has 4K w=3840 parameter",
                site.images4k.first().url4k.contains("w=3840")
            )
            assertTrue("${site.slug} has historical era badge", site.historicalContext.eraBadgeEn.isNotBlank())
            assertTrue("${site.slug} has historical narrative", site.historicalContext.narrativeEn.length > 40)
            assertTrue("${site.slug} has timeline milestones", site.historicalContext.milestones.isNotEmpty())
        }
    }

    @Test
    fun `projectHighlightPinNormalized maps Balasore GPS coordinates into padded canvas range`() {
        for (site in BalasoreTourismHighlightsCatalog.highlights) {
            val (nx, ny) = BalasoreTourismHighlightsCatalog.projectHighlightPinNormalized(
                latitude = site.latitude,
                longitude = site.longitude
            )
            assertTrue("X in [0.08, 0.92] for ${site.slug}: $nx", nx in 0.08f..0.92f)
            assertTrue("Y in [0.10, 0.90] for ${site.slug}: $ny", ny in 0.10f..0.90f)
        }
    }

    @Test
    fun `validateHighlightReviewInput enforces name, 1-5 rating, and comment length`() {
        val (validOk, errOk) = BalasoreTourismHighlightsCatalog.validateHighlightReviewInput(
            reviewerName = "Kalinga Explorer",
            rating = 5,
            comment = "Magnificent 13th-century Eastern Ganga architecture and peaceful atmosphere."
        )
        assertTrue(validOk)
        assertNull(errOk)

        val (shortNameValid, shortNameErr) = BalasoreTourismHighlightsCatalog.validateHighlightReviewInput(
            reviewerName = "A",
            rating = 5,
            comment = "Great visit!"
        )
        assertFalse(shortNameValid)
        assertNotNull(shortNameErr)

        val (badRatingValid, badRatingErr) = BalasoreTourismHighlightsCatalog.validateHighlightReviewInput(
            reviewerName = "Subrat",
            rating = 0,
            comment = "Great visit!"
        )
        assertFalse(badRatingValid)
        assertNotNull(badRatingErr)
    }

    @Test
    fun `calculateHighlightReviewSummary merges Room ReviewEntity items with seeded reviews and recalculates average`() {
        val chandipur = BalasoreTourismHighlightsCatalog.highlights.first { it.slug == "chandipur-beach" }
        val roomReviews = listOf(
            ReviewEntity(
                id = 101L,
                targetType = "HOTSPOT",
                targetId = "chandipur-beach",
                targetTitle = chandipur.nameEn,
                userId = "user_1",
                userName = "Baleshwar Citizen",
                userLocality = "Motiganj, Balasore",
                rating = 4,
                comment = "Amazing low tide walk at sunrise!",
                timestamp = 1765100000000L
            )
        )

        val summary = BalasoreTourismHighlightsCatalog.calculateHighlightReviewSummary(
            site = chandipur,
            roomReviews = roomReviews
        )

        // 2 seeded (5, 5) + 1 Room (4) = 3 reviews, average 14/3 = 4.67
        assertEquals(3, summary.reviewCount)
        assertEquals(4.67, summary.averageRating, 0.01)
        assertEquals(2, summary.starCounts[5])
        assertEquals(1, summary.starCounts[4])
        assertEquals("Baleshwar Citizen", summary.reviews.first().reviewerName)
    }
}
