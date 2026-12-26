package com.example.ui.features.map

import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Point
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CivicReportEntity
import com.example.data.model.AppLanguage
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow

/**
 * Density intensity bands used by the Civic Eye Heatmap Layer to visually distinguish
 * isolated single reports from high-volume infrastructure issue zones across Balasore.
 */
enum class CivicHeatBand(
    val labelEn: String,
    val labelOr: String,
    val coreArgb: Int,
    val midArgb: Int,
    val outerArgb: Int
) {
    SINGLE(
        labelEn = "Single",
        labelOr = "ଏକକ",
        coreArgb = AndroidColor.argb(155, 14, 165, 233),   // Cool Cyan #0EA5E9
        midArgb = AndroidColor.argb(95, 16, 185, 129),     // Soft Emerald #10B981
        outerArgb = AndroidColor.argb(0, 16, 185, 129)
    ),
    MODERATE(
        labelEn = "Moderate",
        labelOr = "ମଧ୍ୟମ",
        coreArgb = AndroidColor.argb(185, 245, 158, 11),   // Golden Amber #F59E0B
        midArgb = AndroidColor.argb(115, 251, 191, 36),
        outerArgb = AndroidColor.argb(0, 251, 191, 36)
    ),
    HIGH(
        labelEn = "High Volume",
        labelOr = "ଅଧିକ ଅଭିଯୋଗ",
        coreArgb = AndroidColor.argb(205, 249, 115, 22),   // Deep Orange #F97316
        midArgb = AndroidColor.argb(135, 245, 158, 11),
        outerArgb = AndroidColor.argb(0, 245, 158, 11)
    ),
    HOTSPOT(
        labelEn = "Hotspot",
        labelOr = "ହଟସ୍ପଟ୍",
        coreArgb = AndroidColor.argb(225, 220, 38, 38),    // Crimson Red #DC2626
        midArgb = AndroidColor.argb(155, 249, 115, 22),
        outerArgb = AndroidColor.argb(0, 245, 158, 11)
    )
}

/**
 * Aggregated spatial density node rendered as a smooth radial-gradient heat blob.
 */
data class CivicHeatCell(
    val centroidLat: Double,
    val centroidLng: Double,
    val reportCount: Int,
    val intensity: Float,
    val band: CivicHeatBand
)

/**
 * Pure Kotlin spatial density calculator for the Civic Eye heatmap overlay.
 * Aggregates nearby reports into weighted heat cells so high-volume municipal wards
 * stand out in amber/orange/crimson while single reports glow in cool cyan/emerald.
 */
object CivicEyeHeatmapEngine {

    /** Default spatial kernel aggregation radius (~2.2 km in Balasore latitudes). */
    const val DEFAULT_HEAT_RADIUS_DEGREES: Double = 0.022

    fun computeDensityCellsForReports(
        reports: List<CivicReportEntity>,
        radiusDegrees: Double = DEFAULT_HEAT_RADIUS_DEGREES
    ): List<CivicHeatCell> {
        val points = reports.map { r ->
            (r.latitude ?: 21.4934) to (r.longitude ?: 86.9135)
        }
        return computeDensityCells(points, radiusDegrees)
    }

    fun computeDensityCells(
        points: List<Pair<Double, Double>>,
        radiusDegrees: Double = DEFAULT_HEAT_RADIUS_DEGREES
    ): List<CivicHeatCell> {
        if (points.isEmpty()) return emptyList()
        val effectiveRadius = radiusDegrees.coerceAtLeast(0.004)
        val assigned = BooleanArray(points.size)
        val rawCells = mutableListOf<Triple<Double, Double, Int>>()

        for (i in points.indices) {
            if (assigned[i]) continue
            assigned[i] = true

            var sumLat = points[i].first
            var sumLng = points[i].second
            var count = 1

            for (j in i + 1 until points.size) {
                if (assigned[j]) continue
                val curLat = sumLat / count
                val curLng = sumLng / count
                val cosLat = cos(Math.toRadians(curLat)).coerceAtLeast(0.2)
                val dLat = points[j].first - curLat
                val dLng = (points[j].second - curLng) * cosLat
                if (hypot(dLat, dLng) <= effectiveRadius) {
                    assigned[j] = true
                    sumLat += points[j].first
                    sumLng += points[j].second
                    count++
                }
            }
            rawCells.add(Triple(sumLat / count, sumLng / count, count))
        }

        val maxCount = rawCells.maxOf { it.third }.coerceAtLeast(1)

        return rawCells.map { (lat, lng, count) ->
            val normalized = if (count <= 1) {
                0.22f
            } else {
                (0.35f + 0.65f * ((count - 1).toFloat() / (maxCount - 1).coerceAtLeast(1).toFloat()))
                    .coerceIn(0.35f, 1.0f)
            }
            val band = when {
                count >= 4 || (maxCount >= 3 && normalized >= 0.85f) -> CivicHeatBand.HOTSPOT
                count == 3 || normalized >= 0.62f -> CivicHeatBand.HIGH
                count == 2 -> CivicHeatBand.MODERATE
                else -> CivicHeatBand.SINGLE
            }
            CivicHeatCell(
                centroidLat = lat,
                centroidLng = lng,
                reportCount = count,
                intensity = normalized,
                band = band
            )
        }.sortedBy { it.reportCount } // Draw low-density cells first, high-volume hotspots on top
    }
}

/**
 * Custom OSMDroid [Overlay] that renders a smooth multi-stop radial gradient density heatmap
 * across Balasore to visualize Civic Eye report volume beneath interactive map markers.
 */
class CivicEyeOsmHeatmapOverlay(
    var heatCells: List<CivicHeatCell> = emptyList(),
    var isHeatmapEnabled: Boolean = false
) : Overlay() {

    private val drawPoint = Point()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    override fun draw(canvas: Canvas?, mapView: MapView?, shadow: Boolean) {
        if (shadow || canvas == null || mapView == null || !isHeatmapEnabled || heatCells.isEmpty()) return

        val projection = mapView.projection ?: return
        val density = mapView.resources.displayMetrics.density.coerceIn(1.5f, 4.0f)
        val zoomFactor = 2.0.pow((mapView.zoomLevelDouble - 12.0).coerceIn(-2.0, 2.5)).toFloat()

        for (cell in heatCells) {
            projection.toPixels(GeoPoint(cell.centroidLat, cell.centroidLng), drawPoint)
            val cx = drawPoint.x.toFloat()
            val cy = drawPoint.y.toFloat()

            // Base radius scales with report volume & zoom level
            val baseDp = 34f + (cell.intensity * 36f)
            val radiusPx = (baseDp * density * zoomFactor).coerceIn(38f * density, 145f * density)

            // Skip completely off-screen blobs for smooth 60fps pan/zoom
            if (cx + radiusPx < 0f || cx - radiusPx > canvas.width ||
                cy + radiusPx < 0f || cy - radiusPx > canvas.height
            ) {
                continue
            }

            paint.shader = RadialGradient(
                cx,
                cy,
                radiusPx,
                intArrayOf(
                    cell.band.coreArgb,
                    cell.band.midArgb,
                    cell.band.outerArgb
                ),
                floatArrayOf(0.0f, 0.52f, 1.0f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radiusPx, paint)
        }
        paint.shader = null
    }
}

/**
 * Compact Material 3 color-gradient legend displayed whenever the Civic Eye Heatmap Layer is active.
 */
@Composable
fun CivicHeatmapLegendPill(
    hotspotCount: Int,
    totalReports: Int,
    language: AppLanguage = AppLanguage.ENGLISH,
    modifier: Modifier = Modifier
) {
    val isOdia = language == AppLanguage.ODIA
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 4.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, Color(0xFFF97316).copy(alpha = 0.45f)),
        modifier = modifier.testTag("civic_heatmap_legend_pill")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Whatshot,
                        contentDescription = "Heatmap Density Layer Active",
                        tint = Color(0xFFDC2626),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isOdia) {
                            "ରିପୋର୍ଟ ଘନତା ହିଟମ୍ୟାପ୍ ($totalReports)"
                        } else {
                            "Issue Density Heatmap ($totalReports reports)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (hotspotCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFDC2626).copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "$hotspotCount Hotspot${if (hotspotCount > 1) "s" else ""}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFDC2626),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Smooth horizontal gradient ramp: Single (Cyan/Green) -> Moderate (Amber) -> High (Orange) -> Hotspot (Crimson)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF0EA5E9),
                                Color(0xFF10B981),
                                Color(0xFFF59E0B),
                                Color(0xFFF97316),
                                Color(0xFFDC2626)
                            )
                        )
                    )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isOdia) "ଏକକ (୧)" else "Single (1)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF0284C7)
                )
                Text(
                    text = if (isOdia) "ମଧ୍ୟମ (୨)" else "Moderate (2)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFD97706)
                )
                Text(
                    text = if (isOdia) "ଅଧିକ (୩+)" else "High Volume",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFEA580C)
                )
                Text(
                    text = if (isOdia) "ହଟସ୍ପଟ୍ (୪+)" else "Hotspot (4+)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFDC2626)
                )
            }
        }
    }
}
