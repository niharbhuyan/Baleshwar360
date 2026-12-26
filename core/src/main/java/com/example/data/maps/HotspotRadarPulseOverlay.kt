package com.example.data.maps

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Point
import android.os.SystemClock
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Overlay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Anchor metadata describing a tourist hotspot pin that should display expanding
 * pulsing radar rings and subtle damped entry bounce animation on OSMDroid maps.
 */
data class HotspotPulseAnchor(
    val id: String,
    val geoPoint: GeoPoint,
    val colorArgb: Int,
    val isSelected: Boolean = false
)

/**
 * Reusable OSMDroid [Overlay] rendering:
 *  1. Staggered dual concentric **pulsing radar rings** radiating around each tourist hotspot pin.
 *  2. A subtle damped **entry bounce animation** (vertical spring drop & overshoot settle over ~540ms)
 *     synchronized directly onto matching OSMDroid [Marker] overlays as well as their ground shadow/halo.
 *
 * Designed to be lightweight and lifecycle-safe: stops requesting animation frames automatically
 * when [onDetach] is called, [isEnabled] is false, or there are no visible anchors.
 */
class HotspotRadarPulseOverlay(
    private val ringPeriodMs: Long = 2200L,
    private val entryDurationMs: Long = 540L
) : Overlay() {

    private var anchors: List<HotspotPulseAnchor> = emptyList()
    private val firstSeenMsById = HashMap<String, Long>()
    private val tempPoint = Point()
    private var isDetached = false

    /**
     * Optional density multiplier updated automatically from the [MapView] context in [draw].
     */
    private var density = 2.75f

    private val ringStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val ringFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val coreHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val baseMarkerYOffsetCache = HashMap<String, Float>()

    /**
     * Updates the active hotspot anchors, recording entry timestamps for any newly added IDs
     * so they animate in with a subtle damped bounce.
     */
    fun setAnchors(newAnchors: List<HotspotPulseAnchor>) {
        val now = SystemClock.uptimeMillis()
        val activeIds = newAnchors.mapTo(HashSet(newAnchors.size)) { it.id }
        firstSeenMsById.keys.retainAll(activeIds)
        newAnchors.forEachIndexed { index, anchor ->
            if (!firstSeenMsById.containsKey(anchor.id)) {
                // Slight stagger (45ms per pin, capped at 360ms) creates a pleasing cascade entry
                val stagger = (index * 45L).coerceAtMost(360L)
                firstSeenMsById[anchor.id] = now + stagger
            }
        }
        anchors = newAnchors
        isDetached = false
    }

    /**
     * Re-triggers the subtle entry bounce animation for a single hotspot (e.g., on quick-jump focus).
     */
    fun triggerBounce(spotId: String) {
        firstSeenMsById[spotId] = SystemClock.uptimeMillis()
    }

    /**
     * Re-triggers the cascade bounce for all currently visible hotspots.
     */
    fun triggerAllBounce() {
        val now = SystemClock.uptimeMillis()
        anchors.forEachIndexed { index, anchor ->
            firstSeenMsById[anchor.id] = now + (index * 40L).coerceAtMost(320L)
        }
    }

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow || !isEnabled || isDetached || anchors.isEmpty()) return

        density = mapView.resources.displayMetrics.density.coerceAtLeast(1f)
        val projection = mapView.projection ?: return
        val now = SystemClock.uptimeMillis()
        val viewWidth = mapView.width
        val viewHeight = mapView.height
        val marginPx = 72f * density

        val markersById = mapView.overlays
            .filterIsInstance<Marker>()
            .mapNotNull { marker -> marker.id?.let { id -> id to marker } }
            .toMap()

        var anyVisible = false

        for (anchor in anchors) {
            projection.toPixels(anchor.geoPoint, tempPoint)
            val cx = tempPoint.x.toFloat()
            val cy = tempPoint.y.toFloat()
            if (cx < -marginPx || cx > viewWidth + marginPx || cy < -marginPx || cy > viewHeight + marginPx) {
                continue
            }
            anyVisible = true

            val entryStart = firstSeenMsById[anchor.id] ?: now
            val elapsedMs = now - entryStart
            val entryProgress = if (elapsedMs <= 0L) 0f else (elapsedMs.toFloat() / entryDurationMs.toFloat()).coerceIn(0f, 1f)

            // Apply subtle damped vertical drop + bounce onto the matching Marker overlay
            val matchedMarker = markersById[anchor.id]
            if (matchedMarker != null) {
                val baseAnchorV = baseMarkerYOffsetCache.getOrPut(anchor.id) { Marker.ANCHOR_BOTTOM }
                if (entryProgress < 1f) {
                    val bounceOffsetFactor = computeBounceAnchorOffset(entryProgress)
                    matchedMarker.setAnchor(Marker.ANCHOR_CENTER, baseAnchorV + bounceOffsetFactor)
                    matchedMarker.alpha = (0.35f + 0.65f * entryProgress.coerceAtLeast(0f)).coerceIn(0f, 1f)
                } else {
                    matchedMarker.setAnchor(Marker.ANCHOR_CENTER, baseAnchorV)
                    matchedMarker.alpha = 1f
                }
            }

            // Deterministic phase offset per hotspot so rings ripple organically across the map
            val phaseOffset = (abs(anchor.id.hashCode()) % 1000) / 1000f
            val baseColor = anchor.colorArgb
            val r = Color.red(baseColor)
            val g = Color.green(baseColor)
            val b = Color.blue(baseColor)

            val speedFactor = if (anchor.isSelected) 1.35f else 1.0f
            val periodMs = (ringPeriodMs / speedFactor).toLong().coerceAtLeast(1100L)
            val basePhase = ((now % periodMs).toFloat() / periodMs.toFloat() + phaseOffset) % 1f

            val minRadiusPx = (if (anchor.isSelected) 11f else 8f) * density
            val maxRadiusPx = (if (anchor.isSelected) 48f else 33f) * density
            val strokeBasePx = (if (anchor.isSelected) 2.6f else 1.9f) * density

            // Draw two staggered concentric expanding radar rings
            for (ringIdx in 0..1) {
                val t = (basePhase + ringIdx * 0.5f) % 1f
                val eased = easeOutCubic(t)
                val radius = minRadiusPx + (maxRadiusPx - minRadiusPx) * eased
                val fade = (1f - t) * (1f - t * 0.35f) * entryProgress.coerceAtLeast(0.25f)
                val strokeAlpha = ((if (anchor.isSelected) 185 else 135) * fade).toInt().coerceIn(0, 255)
                val fillAlpha = ((if (anchor.isSelected) 54 else 30) * fade).toInt().coerceIn(0, 255)

                ringFillPaint.color = Color.argb(fillAlpha, r, g, b)
                canvas.drawCircle(cx, cy, radius, ringFillPaint)

                ringStrokePaint.color = Color.argb(strokeAlpha, r, g, b)
                ringStrokePaint.strokeWidth = strokeBasePx * (1.15f - 0.45f * eased)
                canvas.drawCircle(cx, cy, radius, ringStrokePaint)
            }

            // Crisp pulsing core halo anchored directly at the pin tip
            val coreBreath = 0.5f + 0.5f * sin(basePhase * 2.0 * PI).toFloat()
            val coreRadius = (if (anchor.isSelected) 6.5f else 4.8f) * density * (0.9f + 0.25f * coreBreath)
            coreHaloPaint.color = Color.argb(
                if (anchor.isSelected) 140 else 95,
                r, g, b
            )
            canvas.drawCircle(cx, cy, coreRadius, coreHaloPaint)
        }

        if (anyVisible && !isDetached) {
            mapView.postInvalidateOnAnimation()
        }
    }

    override fun onDetach(mapView: MapView?) {
        isDetached = true
        baseMarkerYOffsetCache.clear()
        super.onDetach(mapView)
    }

    companion object {
        private fun easeOutCubic(t: Float): Float {
            val inv = 1f - t.coerceIn(0f, 1f)
            return 1f - inv * inv * inv
        }

        /**
         * Returns an additive vertical anchor offset so an OSMDroid [Marker] gently drops from
         * slightly above its target coordinate and settles with a crisp damped spring bounce.
         * Positive values move the marker upward relative to its ground anchor point.
         */
        fun computeBounceAnchorOffset(progress: Float): Float {
            val t = progress.coerceIn(0f, 1f)
            if (t >= 1f) return 0f
            // Damped cosine drop with ~1.5 gentle bounces
            val damping = exp((-5.2 * t).toDouble()).toFloat()
            val oscillation = cos((t * 3.1 * PI).toDouble()).toFloat()
            return (0.42f * damping * oscillation)
        }
    }
}
