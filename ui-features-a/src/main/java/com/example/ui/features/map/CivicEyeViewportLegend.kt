package com.example.ui.features.map

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CivicReportEntity
import com.example.data.model.AppLanguage
import org.osmdroid.util.BoundingBox
import kotlin.math.abs

/**
 * Geographic bounding box representing the currently visible Civic Eye map viewport.
 */
data class CivicMapViewportBounds(
    val northLat: Double,
    val southLat: Double,
    val eastLng: Double,
    val westLng: Double
) {
    fun contains(lat: Double, lng: Double): Boolean {
        if (lat < southLat || lat > northLat) return false
        return if (westLng <= eastLng) {
            lng in westLng..eastLng
        } else {
            // Antimeridian-safe check
            lng >= westLng || lng <= eastLng
        }
    }

    companion object {
        /**
         * Safely converts an OSMDroid [BoundingBox] into [CivicMapViewportBounds], returning null
         * when the MapView has not finished its initial layout pass (degenerate zero-area bounds).
         */
        fun fromOsmBoundingBox(box: BoundingBox?): CivicMapViewportBounds? {
            if (box == null) return null
            val latSpan = abs(box.latNorth - box.latSouth)
            val lngSpan = abs(box.lonEast - box.lonWest)
            if (latSpan < 1e-5 && lngSpan < 1e-5) return null
            return CivicMapViewportBounds(
                northLat = maxOf(box.latNorth, box.latSouth),
                southLat = minOf(box.latNorth, box.latSouth),
                eastLng = box.lonEast,
                westLng = box.lonWest
            )
        }
    }
}

/**
 * Aggregated counts of Civic Eye reports visible inside the current map viewport.
 */
data class CivicViewportStatusCounts(
    val pendingCount: Int,
    val inProgressCount: Int,
    val resolvedCount: Int,
    val totalAllReports: Int,
    val isViewportBounded: Boolean
) {
    val totalInViewport: Int
        get() = pendingCount + inProgressCount + resolvedCount
}

/**
 * Pure Kotlin viewport status counter used by Android maps and unit tests.
 */
object CivicViewportLegendCalculator {

    private const val DEFAULT_BALASORE_LAT = 21.4934
    private const val DEFAULT_BALASORE_LNG = 86.9135

    fun countVisibleReports(
        reports: List<CivicReportEntity>,
        viewport: CivicMapViewportBounds?,
        coordinateResolver: (CivicReportEntity) -> Pair<Double, Double> = { report ->
            (report.latitude ?: DEFAULT_BALASORE_LAT) to (report.longitude ?: DEFAULT_BALASORE_LNG)
        }
    ): CivicViewportStatusCounts {
        var pending = 0
        var inProgress = 0
        var resolved = 0

        for (report in reports) {
            val (lat, lng) = coordinateResolver(report)
            if (viewport == null || viewport.contains(lat, lng)) {
                when (CivicPinStatusStyle.resolve(report.status)) {
                    CivicPinStatusStyle.PENDING -> pending++
                    CivicPinStatusStyle.IN_PROGRESS -> inProgress++
                    CivicPinStatusStyle.RESOLVED -> resolved++
                }
            }
        }

        return CivicViewportStatusCounts(
            pendingCount = pending,
            inProgressCount = inProgress,
            resolvedCount = resolved,
            totalAllReports = reports.size,
            isViewportBounded = viewport != null
        )
    }
}

/**
 * Floating, collapsible Material 3 map legend that dynamically updates 'Pending',
 * 'In-Progress', and 'Resolved' counts based on pins currently visible in the map viewport.
 */
@Composable
fun CivicEyeFloatingViewportLegend(
    counts: CivicViewportStatusCounts,
    language: AppLanguage = AppLanguage.ENGLISH,
    initialExpanded: Boolean = true,
    onSelectStatus: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isOdia = language == AppLanguage.ODIA
    var expanded by rememberSaveable { mutableStateOf(initialExpanded) }

    val pendingColor = Color(0xFFD97706)
    val inProgressColor = Color(0xFF0284C7)
    val resolvedColor = Color(0xFF15803D)

    val safeTotal = counts.totalInViewport.coerceAtLeast(1).toFloat()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .widthIn(min = 176.dp, max = 248.dp)
            .animateContentSize(animationSpec = spring(dampingRatio = 0.85f))
            .testTag("civic_viewport_legend_card")
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            // Collapsible header / compact pill (48.dp minimum touch target)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { expanded = !expanded }
                    .semantics {
                        contentDescription = if (expanded) {
                            "Collapse Civic Eye viewport legend"
                        } else {
                            "Expand Civic Eye viewport legend"
                        }
                    }
                    .testTag("civic_viewport_legend_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Column {
                        Text(
                            text = if (isOdia) "ଦୃଶ୍ୟମାନ ସୂଚୀ" else "In View Legend",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!expanded) {
                            // Compact inline summary dots when collapsed
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CompactLegendDotCount(pendingColor, counts.pendingCount)
                                CompactLegendDotCount(inProgressColor, counts.inProgressCount)
                                CompactLegendDotCount(resolvedColor, counts.resolvedCount)
                            }
                        } else {
                            Text(
                                text = if (isOdia) {
                                    "${counts.totalInViewport}/${counts.totalAllReports} ମାନଚିତ୍ରରେ"
                                } else {
                                    "${counts.totalInViewport} of ${counts.totalAllReports} in viewport"
                                },
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }

                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                    contentDescription = if (expanded) "Collapse legend" else "Expand legend",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    ViewportLegendStatusRow(
                        label = if (isOdia) "ବକେୟା (Pending)" else "Pending",
                        count = counts.pendingCount,
                        fraction = counts.pendingCount / safeTotal,
                        dotColor = pendingColor,
                        countTag = "civic_legend_count_pending",
                        onClick = onSelectStatus?.let { cb -> { cb("PENDING") } }
                    )

                    ViewportLegendStatusRow(
                        label = if (isOdia) "କାର୍ଯ୍ୟ ଚାଲିଛି" else "In-Progress",
                        count = counts.inProgressCount,
                        fraction = counts.inProgressCount / safeTotal,
                        dotColor = inProgressColor,
                        countTag = "civic_legend_count_in_progress",
                        onClick = onSelectStatus?.let { cb -> { cb("IN_PROGRESS") } }
                    )

                    ViewportLegendStatusRow(
                        label = if (isOdia) "ସମାଧାନ (Resolved)" else "Resolved",
                        count = counts.resolvedCount,
                        fraction = counts.resolvedCount / safeTotal,
                        dotColor = resolvedColor,
                        countTag = "civic_legend_count_resolved",
                        onClick = onSelectStatus?.let { cb -> { cb("RESOLVED") } }
                    )

                    if (counts.totalInViewport == 0 && counts.totalAllReports > 0) {
                        Text(
                            text = if (isOdia) {
                                "ରିପୋର୍ଟ ଦେଖିବାକୁ ମାନଚିତ୍ରକୁ ବାଲେଶ୍ୱର ଆଡ଼କୁ ଘୁଞ୍ଚାନ୍ତୁ"
                            } else {
                                "Pan or zoom out to bring reports into view"
                            },
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactLegendDotCount(color: Color, count: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = count.toString(),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ViewportLegendStatusRow(
    label: String,
    count: Int,
    fraction: Float,
    dotColor: Color,
    countTag: String,
    onClick: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = label,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Surface(
                color = dotColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.testTag(countTag)
            ) {
                Text(
                    text = count.toString(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = dotColor,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(3.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(dotColor)
            )
        }
    }
}
