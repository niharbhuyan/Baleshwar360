package com.example.ui.features.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AppDatabase
import com.example.data.local.CivicReportEntity
import com.example.data.model.AppLanguage
import com.example.data.repository.CivicReportRepository
import com.example.ui.theme.BentoSlate100
import com.example.ui.theme.BentoSlate200
import com.example.ui.theme.BentoSlate800
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Normalized status buckets for Civic Eye infrastructure reports rendered on tourism maps.
 */
enum class CivicEyeStatusBucket(
    val labelEn: String,
    val labelOr: String,
    val color: Color,
    val containerTint: Color,
    val textOnTint: Color,
    val androidColorInt: Int,
    val googleMapHue: Float,
    val badgeEmoji: String
) {
    PENDING(
        labelEn = "Pending",
        labelOr = "ବକେୟା",
        color = Color(0xFFDC2626),
        containerTint = Color(0xFFFEF2F2),
        textOnTint = Color(0xFF991B1B),
        androidColorInt = android.graphics.Color.rgb(220, 38, 38),
        googleMapHue = BitmapDescriptorFactory.HUE_RED,
        badgeEmoji = "🔴"
    ),
    IN_PROGRESS(
        labelEn = "In-Progress",
        labelOr = "କାର୍ଯ୍ୟ ଚାଲିଛି",
        color = Color(0xFFD97706),
        containerTint = Color(0xFFFFFBEB),
        textOnTint = Color(0xFF92400E),
        androidColorInt = android.graphics.Color.rgb(217, 119, 6),
        googleMapHue = BitmapDescriptorFactory.HUE_ORANGE,
        badgeEmoji = "🟠"
    ),
    RESOLVED(
        labelEn = "Resolved",
        labelOr = "ସମାଧାନ",
        color = Color(0xFF059669),
        containerTint = Color(0xFFECFDF5),
        textOnTint = Color(0xFF065F46),
        androidColorInt = android.graphics.Color.rgb(5, 150, 105),
        googleMapHue = BitmapDescriptorFactory.HUE_GREEN,
        badgeEmoji = "🟢"
    )
}

/**
 * Per-status report counts for displaying live numbers on toggle chips.
 */
data class CivicEyeStatusCounts(
    val pendingCount: Int,
    val inProgressCount: Int,
    val resolvedCount: Int
) {
    val totalCount: Int get() = pendingCount + inProgressCount + resolvedCount
}

/**
 * Immutable filter state controlling visibility of Civic Eye infrastructure markers
 * by layer toggle, individual status (Pending / In-Progress / Resolved), and category.
 */
data class CivicEyeMapFilterState(
    val layerEnabled: Boolean = true,
    val showPending: Boolean = true,
    val showInProgress: Boolean = true,
    val showResolved: Boolean = true,
    val categoryFilter: String = "ALL"
) {
    fun toggleLayer(): CivicEyeMapFilterState = copy(layerEnabled = !layerEnabled)

    fun togglePending(): CivicEyeMapFilterState = copy(showPending = !showPending)

    fun toggleInProgress(): CivicEyeMapFilterState = copy(showInProgress = !showInProgress)

    fun toggleResolved(): CivicEyeMapFilterState = copy(showResolved = !showResolved)

    fun withCategory(category: String): CivicEyeMapFilterState = copy(categoryFilter = category)

    fun isStatusEnabled(status: String): Boolean {
        return when (bucketForStatus(status)) {
            CivicEyeStatusBucket.PENDING -> showPending
            CivicEyeStatusBucket.IN_PROGRESS -> showInProgress
            CivicEyeStatusBucket.RESOLVED -> showResolved
        }
    }

    fun matchesCategory(report: CivicReportEntity): Boolean {
        return when (categoryFilter.uppercase()) {
            "POTHOLE" -> report.category.contains("Pothole", ignoreCase = true) ||
                report.category.contains("Road", ignoreCase = true)
            "DRAINAGE" -> report.category.contains("Drain", ignoreCase = true) ||
                report.category.contains("Water", ignoreCase = true)
            "SANITATION" -> report.category.contains("Garbage", ignoreCase = true) ||
                report.category.contains("Waste", ignoreCase = true) ||
                report.category.contains("Sanitation", ignoreCase = true)
            "STREETLIGHT" -> report.category.contains("Light", ignoreCase = true) ||
                report.category.contains("Lamp", ignoreCase = true)
            else -> true
        }
    }

    /**
     * Filters [reports] by the active layer toggle, category filter, and individual
     * Pending / In-Progress / Resolved marker toggles.
     */
    fun filterReports(reports: List<CivicReportEntity>, ignoreLayerToggle: Boolean = false): List<CivicReportEntity> {
        if (!ignoreLayerToggle && !layerEnabled) return emptyList()
        return reports.filter { report ->
            matchesCategory(report) && isStatusEnabled(report.status)
        }
    }

    /**
     * Computes counts per status bucket (respecting the current category filter so chip
     * badges accurately reflect available markers in each status).
     */
    fun computeStatusCounts(reports: List<CivicReportEntity>): CivicEyeStatusCounts {
        val categoryMatched = reports.filter { matchesCategory(it) }
        var pending = 0
        var inProgress = 0
        var resolved = 0
        for (report in categoryMatched) {
            when (bucketForStatus(report.status)) {
                CivicEyeStatusBucket.PENDING -> pending++
                CivicEyeStatusBucket.IN_PROGRESS -> inProgress++
                CivicEyeStatusBucket.RESOLVED -> resolved++
            }
        }
        return CivicEyeStatusCounts(
            pendingCount = pending,
            inProgressCount = inProgress,
            resolvedCount = resolved
        )
    }

    companion object {
        /**
         * Maps raw Room [CivicReportEntity.status] values ("DRAFT", "PENDING", "IN_PROGRESS",
         * "RESOLVED") into one of the three map legend/toggle buckets.
         */
        fun bucketForStatus(rawStatus: String): CivicEyeStatusBucket {
            return when (rawStatus.trim().uppercase()) {
                "RESOLVED", "COMPLETED", "CLOSED" -> CivicEyeStatusBucket.RESOLVED
                "IN_PROGRESS", "IN-PROGRESS", "ASSIGNED", "ACTIVE" -> CivicEyeStatusBucket.IN_PROGRESS
                else -> CivicEyeStatusBucket.PENDING // Includes PENDING, DRAFT, QUEUED
            }
        }

        fun categoryEmoji(category: String): String {
            return when {
                category.contains("Pothole", ignoreCase = true) || category.contains("Road", ignoreCase = true) -> "🕳️"
                category.contains("Water", ignoreCase = true) || category.contains("Drain", ignoreCase = true) -> "🌊"
                category.contains("Light", ignoreCase = true) || category.contains("Lamp", ignoreCase = true) -> "💡"
                category.contains("Waste", ignoreCase = true) || category.contains("Sanitation", ignoreCase = true) || category.contains("Garbage", ignoreCase = true) -> "🗑️"
                else -> "⚠️"
            }
        }
    }
}

/**
 * Loads live Civic Eye infrastructure reports from Room (auto-seeding representative Baleshwar
 * reports when empty) and merges with any caller-provided list. Also returns an action callback
 * to advance a report's status in Room directly from any tourism map.
 */
@Composable
fun rememberRoomCivicReportsState(
    externalReports: List<CivicReportEntity> = emptyList(),
    externalOnAdvanceStatus: ((String) -> Unit)? = null
): Pair<List<CivicReportEntity>, (String) -> Unit> {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val repository = remember(context) {
        val dao = AppDatabase.getInstance(context).civicReportDao()
        CivicReportRepository(dao)
    }

    LaunchedEffect(repository) {
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            repository.ensureDefaultReportsSeeded()
        }
    }

    val roomReports by repository.allReports.collectAsState(initial = emptyList())
    val resolvedReports = if (externalReports.isNotEmpty()) externalReports else roomReports

    val advanceAction: (String) -> Unit = remember(externalOnAdvanceStatus, repository, coroutineScope, context) {
        { reportId ->
            if (externalOnAdvanceStatus != null) {
                externalOnAdvanceStatus(reportId)
            } else {
                coroutineScope.launch(Dispatchers.IO) {
                    repository.progressReportStatus(reportId, context)
                }
            }
        }
    }

    return resolvedReports to advanceAction
}

/**
 * Compact, accessible Material 3 toggle bar allowing users to independently toggle
 * Pending, In-Progress, and Resolved Civic Eye infrastructure report markers on any tourism map.
 */
@Composable
fun CivicEyeStatusFilterBar(
    filterState: CivicEyeMapFilterState,
    statusCounts: CivicEyeStatusCounts,
    language: AppLanguage,
    onTogglePending: () -> Unit,
    onToggleInProgress: () -> Unit,
    onToggleResolved: () -> Unit,
    tagPrefix: String = "civic_status_toggle",
    showHeaderPill: Boolean = true,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showHeaderPill) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = BentoSlate100,
                border = BorderStroke(1.dp, BentoSlate200)
            ) {
                Text(
                    text = if (language == AppLanguage.ODIA) "📸 ସିଭିକ୍ ଆଇ ସ୍ତର:" else "📸 Civic Eye:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = BentoSlate800,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }

        CivicStatusToggleChip(
            bucket = CivicEyeStatusBucket.PENDING,
            count = statusCounts.pendingCount,
            selected = filterState.showPending,
            language = language,
            onClick = onTogglePending,
            testTagName = "${tagPrefix}_pending"
        )

        CivicStatusToggleChip(
            bucket = CivicEyeStatusBucket.IN_PROGRESS,
            count = statusCounts.inProgressCount,
            selected = filterState.showInProgress,
            language = language,
            onClick = onToggleInProgress,
            testTagName = "${tagPrefix}_in_progress"
        )

        CivicStatusToggleChip(
            bucket = CivicEyeStatusBucket.RESOLVED,
            count = statusCounts.resolvedCount,
            selected = filterState.showResolved,
            language = language,
            onClick = onToggleResolved,
            testTagName = "${tagPrefix}_resolved"
        )
    }
}

@Composable
private fun CivicStatusToggleChip(
    bucket: CivicEyeStatusBucket,
    count: Int,
    selected: Boolean,
    language: AppLanguage,
    onClick: () -> Unit,
    testTagName: String
) {
    val labelText = if (language == AppLanguage.ODIA) bucket.labelOr else bucket.labelEn
    val stateDesc = if (selected) "shown" else "hidden"

    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .semantics {
                contentDescription = "Toggle ${bucket.labelEn} Civic Eye report markers ($count reports, currently $stateDesc)"
            }
            .testTag(testTagName),
        leadingIcon = {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (selected) Color.White else bucket.color)
            )
        },
        label = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$labelText ($count)",
                    fontSize = 11.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                )
            }
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = bucket.color,
            selectedLabelColor = Color.White,
            selectedLeadingIconColor = Color.White,
            containerColor = bucket.containerTint,
            labelColor = bucket.textOnTint
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = if (selected) bucket.color else bucket.color.copy(alpha = 0.4f),
            selectedBorderColor = bucket.color
        ),
        shape = RoundedCornerShape(12.dp)
    )
}
