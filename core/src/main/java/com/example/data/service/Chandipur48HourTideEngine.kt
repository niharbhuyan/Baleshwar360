package com.example.data.service

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.SmartHubSnapshotEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class TidePeakType {
    NONE,
    HIGH_TIDE,
    LOW_TIDE
}

/**
 * Single half-hourly sample along the upcoming 48-hour Chandipur-on-Sea tidal curve.
 */
data class ChandipurTidePoint(
    val index: Int,
    val hoursFromNow: Double,
    val timestampMs: Long,
    val timeLabelIst: String,
    val dayShortLabel: String,
    val tideHeightMeters: Double,
    val seaRecessionKm: Double,
    val waveHeightMeters: Double,
    val isSafeWalkWindow: Boolean,
    val peakType: TidePeakType = TidePeakType.NONE
)

/**
 * Explicit High or Low tide extremum extracted from the 48-hour harmonic series.
 */
data class ChandipurTidePeak(
    val pointIndex: Int,
    val peakType: TidePeakType,
    val timestampMs: Long,
    val timeLabelIst: String,
    val dayShortLabel: String,
    val tideHeightMeters: Double,
    val seaRecessionKm: Double,
    val hoursFromNow: Double
)

data class Chandipur48HourTideForecast(
    val generatedAtMs: Long,
    val points: List<ChandipurTidePoint>,
    val peaks: List<ChandipurTidePeak>,
    val lunarPhaseEn: String,
    val lunarPhaseOdia: String,
    val tidalCoefficient: Int,
    val sourceLabel: String,
    val minHeightMeters: Double,
    val maxHeightMeters: Double
) {
    val highPeaks: List<ChandipurTidePeak>
        get() = peaks.filter { it.peakType == TidePeakType.HIGH_TIDE }

    val lowPeaks: List<ChandipurTidePeak>
        get() = peaks.filter { it.peakType == TidePeakType.LOW_TIDE }
}

/**
 * Computes a high-resolution (30-minute step, 97-point) 48-hour semi-diurnal tidal forecast
 * for Chandipur-on-Sea (21.4418°N, 87.0185°E), combining:
 * 1. Astronomical Bay of Bengal M2 (12.42h), S2 (12.00h) & K1 (23.93h) harmonics modulated by
 *    [ChandipurLunarTideService] synodic spring/neap tidal coefficients.
 * 2. Live 48-hour Open-Meteo Marine wave-height telemetry when online (offline harmonic fallback).
 * 3. Room SQLite snapshot persistence via `smartHubSnapshotDao`.
 */
object Chandipur48HourTideEngine {

    private const val CHANDIPUR_LAT = 21.4418
    private const val CHANDIPUR_LON = 87.0185
    private const val M2_PERIOD_HOURS = 12.4206012
    private const val S2_PERIOD_HOURS = 12.0
    private const val K1_PERIOD_HOURS = 23.9344696
    private const val REFERENCE_EPOCH_MS = 1_704_974_220_000L // Jan 11 2024 New Moon UTC
    const val SAFE_WALK_THRESHOLD_METERS = 1.35

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Pure deterministic 48-hour tidal curve generator (97 points at 30-min resolution)
     * with automatic local High Tide & Low Tide peak detection.
     */
    fun compute48HourForecast(
        startEpochMs: Long = System.currentTimeMillis(),
        hourlyWaveHeightsMeters: List<Double> = emptyList(),
        sourceLabel: String = "Chandipur Harmonic + Lunar Engine"
    ): Chandipur48HourTideForecast {
        val lunar = ChandipurLunarTideService.calculateLunarTideInfo(startEpochMs)
        // Spring/neap modulation factor derived from synodic tidal coefficient (40..120)
        val springFactor = (0.78 + ((lunar.tidalCoefficient - 40).coerceIn(0, 80) / 80.0) * 0.42)

        val istZone = TimeZone.getTimeZone("Asia/Kolkata")
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US).apply { timeZone = istZone }
        val dayFmt = SimpleDateFormat("EEE dd", Locale.US).apply { timeZone = istZone }

        // Align start to nearest half-hour boundary for clean axis ticks while keeping index 0 = NOW
        val stepCount = 96 // 0..96 inclusive = 97 points = 48.0 hours at 0.5h intervals
        val rawHeights = DoubleArray(stepCount + 1)
        val timestamps = LongArray(stepCount + 1)

        for (i in 0..stepCount) {
            val hoursOffset = i * 0.5
            val ts = startEpochMs + (hoursOffset * 3_600_000L).toLong()
            timestamps[i] = ts
            val elapsedHours = (ts - REFERENCE_EPOCH_MS) / 3_600_000.0

            // Bay of Bengal Chandipur semi-diurnal harmonic superposition (mean sea level ~2.25m)
            val m2 = 1.32 * springFactor * cos(2.0 * PI * elapsedHours / M2_PERIOD_HOURS + 0.45)
            val s2 = 0.34 * cos(2.0 * PI * elapsedHours / S2_PERIOD_HOURS - 0.30)
            val k1 = 0.22 * sin(2.0 * PI * elapsedHours / K1_PERIOD_HOURS + 0.80)
            val rawHeight = (2.25 + m2 + s2 + k1).coerceIn(0.18, 4.85)
            rawHeights[i] = (rawHeight * 100.0).roundToInt() / 100.0
        }

        // Detect interior local maxima (HIGH_TIDE) and local minima (LOW_TIDE)
        val peakTypes = Array(stepCount + 1) { TidePeakType.NONE }
        for (i in 1 until stepCount) {
            val prev = rawHeights[i - 1]
            val curr = rawHeights[i]
            val next = rawHeights[i + 1]
            if (curr >= prev && curr > next) {
                peakTypes[i] = TidePeakType.HIGH_TIDE
            } else if (curr <= prev && curr < next) {
                peakTypes[i] = TidePeakType.LOW_TIDE
            }
        }

        val points = (0..stepCount).map { i ->
            val hoursOffset = i * 0.5
            val ts = timestamps[i]
            val h = rawHeights[i]
            val date = Date(ts)

            // Chandipur's famous vanishing sea: recedes up to ~5.1 km at lowest spring tide
            val normalizedLow = ((4.6 - h) / 4.3).coerceIn(0.0, 1.0)
            val recessionKm = ((0.25 + normalizedLow * 4.85 * (0.90 + (springFactor - 0.78) * 0.35))
                .coerceIn(0.2, 5.2) * 10.0).roundToInt() / 10.0

            val hourIdx = hoursOffset.toInt()
            val waveM = hourlyWaveHeightsMeters.getOrNull(hourIdx)
                ?: (((0.65 + (h / 4.8) * 0.55) * 10.0).roundToInt() / 10.0)

            ChandipurTidePoint(
                index = i,
                hoursFromNow = hoursOffset,
                timestampMs = ts,
                timeLabelIst = timeFmt.format(date),
                dayShortLabel = dayFmt.format(date),
                tideHeightMeters = h,
                seaRecessionKm = recessionKm,
                waveHeightMeters = waveM,
                isSafeWalkWindow = h <= SAFE_WALK_THRESHOLD_METERS,
                peakType = peakTypes[i]
            )
        }

        val peaks = points.filter { it.peakType != TidePeakType.NONE }.map { pt ->
            ChandipurTidePeak(
                pointIndex = pt.index,
                peakType = pt.peakType,
                timestampMs = pt.timestampMs,
                timeLabelIst = pt.timeLabelIst,
                dayShortLabel = pt.dayShortLabel,
                tideHeightMeters = pt.tideHeightMeters,
                seaRecessionKm = pt.seaRecessionKm,
                hoursFromNow = pt.hoursFromNow
            )
        }

        return Chandipur48HourTideForecast(
            generatedAtMs = startEpochMs,
            points = points,
            peaks = peaks,
            lunarPhaseEn = lunar.phaseNameEn,
            lunarPhaseOdia = lunar.phaseNameOdia,
            tidalCoefficient = lunar.tidalCoefficient,
            sourceLabel = sourceLabel,
            minHeightMeters = points.minOfOrNull { it.tideHeightMeters } ?: 0.2,
            maxHeightMeters = points.maxOfOrNull { it.tideHeightMeters } ?: 4.5
        )
    }

    /**
     * Fetches live 48-hour marine wave heights from Open-Meteo Marine API for Chandipur-on-Sea,
     * builds the full 48-hour harmonic tidal peak forecast, and persists an offline snapshot in Room.
     */
    suspend fun fetchLive48HourForecast(
        context: Context,
        forceNetwork: Boolean = true
    ): Chandipur48HourTideForecast = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        var waveHeights = emptyList<Double>()
        var source = "Chandipur Harmonic (Offline Ready)"

        if (forceNetwork) {
            runCatching {
                val url =
                    "https://marine-api.open-meteo.com/v1/marine?latitude=$CHANDIPUR_LAT&longitude=$CHANDIPUR_LON" +
                        "&hourly=wave_height&forecast_days=3&timezone=Asia%2FKolkata"
                val request = Request.Builder().url(url).get().build()
                httpClient.newCall(request).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val hourly = JSONObject(resp.body?.string().orEmpty()).optJSONObject("hourly")
                        val arr = hourly?.optJSONArray("wave_height")
                        if (arr != null && arr.length() >= 48) {
                            waveHeights = (0 until 49).map { idx ->
                                val v = arr.optDouble(idx, 0.8)
                                if (v.isNaN()) 0.8 else (v * 10.0).roundToInt() / 10.0
                            }
                            source = "Open-Meteo Marine + Harmonic"
                        }
                    }
                }
            }
        }

        val forecast = compute48HourForecast(
            startEpochMs = nowMs,
            hourlyWaveHeightsMeters = waveHeights,
            sourceLabel = source
        )

        try {
            val nextHigh = forecast.highPeaks.firstOrNull()
            val nextLow = forecast.lowPeaks.firstOrNull()
            val summary = "Next High: ${nextHigh?.timeLabelIst ?: "--"} (${nextHigh?.tideHeightMeters ?: 0.0}m) • " +
                "Next Low: ${nextLow?.timeLabelIst ?: "--"} (${nextLow?.tideHeightMeters ?: 0.0}m)"
            AppDatabase.getInstance(context.applicationContext).smartHubSnapshotDao().upsertAll(
                listOf(
                    SmartHubSnapshotEntity(
                        moduleKey = "chandipur_48h_tide",
                        statusBadge = "${forecast.peaks.size} Peaks • 48h",
                        summaryText = summary,
                        payloadJson = "{\"highs\":${forecast.highPeaks.size},\"lows\":${forecast.lowPeaks.size}}",
                        sourceLabel = source,
                        updatedAtMs = nowMs
                    )
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
        }

        forecast
    }
}
