package com.example

import com.example.data.notification.CivicIssueStatusPushManager
import com.example.data.notification.CivicStatusNotificationPrefs
import com.example.data.notification.CivicStatusStage
import com.example.data.notification.CivicStatusTransition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CivicStatusPushNotificationTest {

    @Test
    fun `status normalization maps aliases to canonical stages`() {
        assertEquals(CivicStatusStage.PENDING, CivicStatusStage.fromRaw("PENDING"))
        assertEquals(CivicStatusStage.PENDING, CivicStatusStage.fromRaw("submitted"))
        assertEquals(CivicStatusStage.PENDING, CivicStatusStage.fromRaw("DRAFT"))
        assertEquals(CivicStatusStage.IN_PROGRESS, CivicStatusStage.fromRaw("in-progress"))
        assertEquals(CivicStatusStage.IN_PROGRESS, CivicStatusStage.fromRaw("In Progress"))
        assertEquals(CivicStatusStage.IN_PROGRESS, CivicStatusStage.fromRaw("IN_PROGRESS"))
        assertEquals(CivicStatusStage.RESOLVED, CivicStatusStage.fromRaw("resolved"))
        assertEquals(CivicStatusStage.RESOLVED, CivicStatusStage.fromRaw("CLOSED"))
    }

    @Test
    fun `pending to in-progress triggers alert when enabled`() {
        val prefs = CivicStatusNotificationPrefs(enabled = true, notifyOnInProgress = true, notifyOnResolved = true)
        val transition = CivicIssueStatusPushManager.evaluateStatusTransition(
            previousRaw = "PENDING",
            newRaw = "IN_PROGRESS",
            prefs = prefs
        )
        assertNotNull(transition)
        assertEquals(CivicStatusStage.PENDING, transition?.from)
        assertEquals(CivicStatusStage.IN_PROGRESS, transition?.to)
    }

    @Test
    fun `pending or in-progress to resolved triggers alert when enabled`() {
        val prefs = CivicStatusNotificationPrefs(enabled = true, notifyOnInProgress = false, notifyOnResolved = true)

        val directResolve = CivicIssueStatusPushManager.evaluateStatusTransition(
            previousRaw = "SUBMITTED",
            newRaw = "RESOLVED",
            prefs = prefs
        )
        assertNotNull(directResolve)
        assertEquals(CivicStatusStage.PENDING, directResolve?.from)
        assertEquals(CivicStatusStage.RESOLVED, directResolve?.to)

        val normalResolve = CivicIssueStatusPushManager.evaluateStatusTransition(
            previousRaw = "in-progress",
            newRaw = "resolved",
            prefs = prefs
        )
        assertNotNull(normalResolve)
        assertEquals(CivicStatusStage.IN_PROGRESS, normalResolve?.from)
        assertEquals(CivicStatusStage.RESOLVED, normalResolve?.to)
    }

    @Test
    fun `duplicate same-status updates and disabled preferences suppress notifications`() {
        val allOn = CivicStatusNotificationPrefs(enabled = true, notifyOnInProgress = true, notifyOnResolved = true)
        assertNull(CivicIssueStatusPushManager.evaluateStatusTransition("IN_PROGRESS", "IN_PROGRESS", allOn))
        assertNull(CivicIssueStatusPushManager.evaluateStatusTransition("RESOLVED", "RESOLVED", allOn))

        val inProgressMuted = CivicStatusNotificationPrefs(enabled = true, notifyOnInProgress = false, notifyOnResolved = true)
        assertNull(CivicIssueStatusPushManager.evaluateStatusTransition("PENDING", "IN_PROGRESS", inProgressMuted))

        val resolvedMuted = CivicStatusNotificationPrefs(enabled = true, notifyOnInProgress = true, notifyOnResolved = false)
        assertNull(CivicIssueStatusPushManager.evaluateStatusTransition("IN_PROGRESS", "RESOLVED", resolvedMuted))

        val masterOff = CivicStatusNotificationPrefs(enabled = false, notifyOnInProgress = true, notifyOnResolved = true)
        assertNull(CivicIssueStatusPushManager.evaluateStatusTransition("PENDING", "RESOLVED", masterOff))
    }

    @Test
    fun `copy builder formats category-specific alert text for potholes and drainage`() {
        val (potholeTitle, potholeBody) = CivicIssueStatusPushManager.buildStatusAlertCopy(
            reportId = "BLS-4821",
            title = "Deep pothole cluster near Phandi Chhak",
            category = "Potholes",
            wardLocation = "Ward 14 - OT Road",
            transition = CivicStatusTransition(CivicStatusStage.PENDING, CivicStatusStage.IN_PROGRESS),
            remark = "Bitumen crew dispatched"
        )
        assertTrue(potholeTitle.contains("Pothole", ignoreCase = true))
        assertTrue(potholeTitle.contains("In-Progress", ignoreCase = true))
        assertTrue(potholeBody.contains("Pending → In-Progress"))
        assertTrue(potholeBody.contains("Ward 14"))
        assertTrue(potholeBody.contains("Bitumen crew dispatched"))

        val (drainTitle, drainBody) = CivicIssueStatusPushManager.buildStatusAlertCopy(
            reportId = "BLS-1088",
            title = "Storm drain clog at Cinema Chhak",
            category = "Drain Clog / Waterlogging",
            wardLocation = "Ward 12",
            transition = CivicStatusTransition(CivicStatusStage.IN_PROGRESS, CivicStatusStage.RESOLVED),
            remark = "Culvert desilted and cleared"
        )
        assertTrue(drainTitle.contains("Drainage", ignoreCase = true))
        assertTrue(drainTitle.contains("Resolved", ignoreCase = true))
        assertTrue(drainBody.contains("In-Progress → Resolved"))
        assertTrue(drainBody.contains("Culvert desilted"))
    }
}
