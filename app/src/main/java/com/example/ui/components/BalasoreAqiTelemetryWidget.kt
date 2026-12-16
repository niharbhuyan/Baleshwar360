package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Masks
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.remote.OpenWeatherAirPollutionResponse
import com.example.data.remote.OutdoorSafeHealthWindow
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalBentoPalette
import com.example.ui.theme.MonoFontFamily
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

enum class AqiTier(
    val level: Int,
    val labelEn: String,
    val labelOr: String,
    val cpcbRangeLabel: String
) {
    GOOD(1, "Good", "ଉତ୍ତମ", "AQI 0–50"),
    FAIR(2, "Fair", "ସନ୍ତୋଷଜନକ", "AQI 51–100"),
    MODERATE(3, "Moderate", "ମଧ୍ୟମ", "AQI 101–200"),
    POOR(4, "Poor", "ଖରାପ", "AQI 201–300"),
    VERY_POOR(5, "Very Poor", "ଅତି ଖରାପ", "AQI 301+")
}

data class ParticulateStatus(
    val valueUgM3: Double,
    val whoGuidelineUgM3: Double,
    val cpcbSafeLimitUgM3: Double,
    val progressRatio: Float,
    val statusEn: String,
    val statusOr: String,
    val isElevated: Boolean
)

data class AqiHealthAdvisory(
    val headlineEn: String,
    val headlineOr: String,
    val generalAdviceEn: String,
    val generalAdviceOr: String,
    val sensitiveGroupsEn: String,
    val sensitiveGroupsOr: String,
    val outdoorMaskTipEn: String,
    val outdoorMaskTipOr: String
)

data class AqiTelemetrySnapshot(
    val aqiLevel: Int,
    val tier: AqiTier,
    val pm25: ParticulateStatus,
    val pm10: ParticulateStatus,
    val ozoneUgM3: Double,
    val no2UgM3: Double,
    val so2UgM3: Double,
    val coUgM3: Double,
    val advisory: AqiHealthAdvisory
)

/**
 * Pure telemetry engine mapping live OpenWeather / Open-Meteo pollutant readings into
 * 5-tier AQI classification, PM2.5 / PM10 WHO & CPCB safety evaluations, and health advisories.
 */
object BalasoreAqiTelemetryHelper {
    private const val WHO_PM25_24H_LIMIT = 15.0
    private const val CPCB_PM25_GOOD_LIMIT = 60.0
    private const val PM25_GAUGE_MAX = 120.0

    private const val WHO_PM10_24H_LIMIT = 45.0
    private const val CPCB_PM10_GOOD_LIMIT = 100.0
    private const val PM10_GAUGE_MAX = 220.0

    fun mapEuropeanAqiAndParticulatesToOwmLevel(
        europeanAqi: Int?,
        pm25: Double?,
        pm10: Double?
    ): Int {
        val fromEur = when {
            europeanAqi == null -> null
            europeanAqi <= 20 -> 1
            europeanAqi <= 40 -> 2
            europeanAqi <= 60 -> 3
            europeanAqi <= 80 -> 4
            else -> 5
        }
        val fromPm25 = pm25?.let {
            when {
                it <= 12.0 -> 1
                it <= 25.0 -> 2
                it <= 50.0 -> 3
                it <= 75.0 -> 4
                else -> 5
            }
        }
        val fromPm10 = pm10?.let {
            when {
                it <= 25.0 -> 1
                it <= 50.0 -> 2
                it <= 90.0 -> 3
                it <= 180.0 -> 4
                else -> 5
            }
        }
        return listOfNotNull(fromEur, fromPm25, fromPm10).maxOrNull()?.coerceIn(1, 5) ?: 2
    }

    fun classifyAqiTier(aqiLevel: Int, pm25: Double, pm10: Double): AqiTier {
        val particulateTier = mapEuropeanAqiAndParticulatesToOwmLevel(
            europeanAqi = null,
            pm25 = pm25,
            pm10 = pm10
        )
        val effective = max(aqiLevel.coerceIn(1, 5), particulateTier)
        return AqiTier.entries.firstOrNull { it.level == effective } ?: AqiTier.FAIR
    }

    fun evaluatePm25(pm25: Double): ParticulateStatus {
        val safeVal = pm25.coerceAtLeast(0.0)
        val (statusEn, statusOr, elevated) = when {
            safeVal <= WHO_PM25_24H_LIMIT -> Triple("Optimal (WHO Safe)", "WHO ସୁରକ୍ଷିତ", false)
            safeVal <= 30.0 -> Triple("Satisfactory", "ସନ୍ତୋଷଜନକ", false)
            safeVal <= CPCB_PM25_GOOD_LIMIT -> Triple("Moderate Fine Dust", "ମଧ୍ୟମ ସୂକ୍ଷ୍ମ ଧୂଳି", true)
            safeVal <= 90.0 -> Triple("High PM2.5", "ଅଧିକ PM2.5", true)
            else -> Triple("Hazardous PM2.5", "ବିପଜ୍ଜନକ PM2.5", true)
        }
        return ParticulateStatus(
            valueUgM3 = safeVal,
            whoGuidelineUgM3 = WHO_PM25_24H_LIMIT,
            cpcbSafeLimitUgM3 = CPCB_PM25_GOOD_LIMIT,
            progressRatio = (safeVal / PM25_GAUGE_MAX).toFloat().coerceIn(0.04f, 1f),
            statusEn = statusEn,
            statusOr = statusOr,
            isElevated = elevated
        )
    }

    fun evaluatePm10(pm10: Double): ParticulateStatus {
        val safeVal = pm10.coerceAtLeast(0.0)
        val (statusEn, statusOr, elevated) = when {
            safeVal <= WHO_PM10_24H_LIMIT -> Triple("Optimal (WHO Safe)", "WHO ସୁରକ୍ଷିତ", false)
            safeVal <= CPCB_PM10_GOOD_LIMIT -> Triple("Satisfactory", "ସନ୍ତୋଷଜନକ", false)
            safeVal <= 150.0 -> Triple("Moderate Road Dust", "ମଧ୍ୟମ ଧୂଳିକଣା", true)
            safeVal <= 220.0 -> Triple("High Coarse Dust", "ଅଧିକ ଧୂଳିକଣା", true)
            else -> Triple("Severe Dust Alert", "ଗୁରୁତର ଧୂଳି ସତର୍କତା", true)
        }
        return ParticulateStatus(
            valueUgM3 = safeVal,
            whoGuidelineUgM3 = WHO_PM10_24H_LIMIT,
            cpcbSafeLimitUgM3 = CPCB_PM10_GOOD_LIMIT,
            progressRatio = (safeVal / PM10_GAUGE_MAX).toFloat().coerceIn(0.04f, 1f),
            statusEn = statusEn,
            statusOr = statusOr,
            isElevated = elevated
        )
    }

    fun buildHealthAdvisory(tier: AqiTier, pm25: Double, pm10: Double): AqiHealthAdvisory {
        return when (tier) {
            AqiTier.GOOD -> AqiHealthAdvisory(
                headlineEn = "Clean Bay of Bengal onshore breeze — ideal outdoor air.",
                headlineOr = "ବଙ୍ଗୋପସାଗରର ନିର୍ମଳ ସାମୁଦ୍ରିକ ପବନ — ବାହାର କାର୍ଯ୍ୟ ପାଇଁ ସର୍ବୋତ୍ତମ।",
                generalAdviceEn = "All outdoor sports, beach walks at Chandipur, and morning cycling are completely safe.",
                generalAdviceOr = "ଚାନ୍ଦିପୁର ବେଳାଭୂମି ଭ୍ରମଣ, ଦୌଡ଼ ଓ ବ୍ୟାୟାମ ପାଇଁ ସମ୍ପୂର୍ଣ୍ଣ ସୁରକ୍ଷିତ।",
                sensitiveGroupsEn = "Low risk for asthma, children, and elderly residents.",
                sensitiveGroupsOr = "ଶ୍ୱାସରୋଗୀ, ଶିଶୁ ଓ ବୟସ୍କଙ୍କ ପାଇଁ କୌଣସି ବିପଦ ନାହିଁ।",
                outdoorMaskTipEn = "No mask needed outdoors; keep windows open for natural ventilation.",
                outdoorMaskTipOr = "ମାସ୍କ ଆବଶ୍ୟକ ନାହିଁ; ଘରେ ସତେଜ ବାୟୁ ଚଳାଚଳ ପାଇଁ ଝରକା ଖୋଲା ରଖନ୍ତୁ।"
            )
            AqiTier.FAIR -> AqiHealthAdvisory(
                headlineEn = "Acceptable coastal air with light ambient dust (${pm10.roundToInt()} µg/m³ PM10).",
                headlineOr = "ସାମାନ୍ୟ ଧୂଳିକଣା ସହିତ ସନ୍ତୋଷଜନକ ଉପକୂଳ ବାୟୁ (PM10 ${pm10.roundToInt()} µg/m³)।",
                generalAdviceEn = "Great conditions for daily travel, outdoor markets, and coastal walks along Chandipur & Talasari.",
                generalAdviceOr = "ଦୈନନ୍ଦିନ ଯାତ୍ରା ଓ ଉପକୂଳ ଭ୍ରମଣ ପାଇଁ ଭଲ ପାଗ।",
                sensitiveGroupsEn = "People with severe bronchial sensitivity should carry their rescue inhaler near NH-16.",
                sensitiveGroupsOr = "ତୀବ୍ର ଶ୍ୱାସ ସମସ୍ୟା ଥିବା ବ୍ୟକ୍ତି NH-16 ନିକଟରେ ସତର୍କ ରୁହନ୍ତୁ।",
                outdoorMaskTipEn = "Optional light dust mask along busy highway corridors or construction zones.",
                outdoorMaskTipOr = "ବ୍ୟସ୍ତବହୁଳ ରାଜପଥ କିମ୍ବା ନିର୍ମାଣ ସ୍ଥଳରେ ହାଲୁକା ମାସ୍କ ବ୍ୟବହାର କରିପାରିବେ।"
            )
            AqiTier.MODERATE -> AqiHealthAdvisory(
                headlineEn = "Moderate particulate load (PM2.5 ${String.format(Locale.US, "%.1f", pm25)} µg/m³) — pace heavy exertion.",
                headlineOr = "ମଧ୍ୟମ ବାୟୁ ପ୍ରଦୂଷଣ (PM2.5 ${String.format(Locale.US, "%.1f", pm25)} µg/m³) — ଅଧିକ ପରିଶ୍ରମ କମ୍ କରନ୍ତୁ।",
                generalAdviceEn = "Shift intense outdoor runs to early morning (5:30–8:00 AM) or sea-breeze hours.",
                generalAdviceOr = "ଦୌଡ଼ ଓ ବ୍ୟାୟାମ ସକାଳ କିମ୍ବା ସାମୁଦ୍ରିକ ପବନ ସମୟରେ କରନ୍ତୁ।",
                sensitiveGroupsEn = "Children, seniors, and asthma/COPD patients should limit prolonged traffic-side exposure.",
                sensitiveGroupsOr = "ଶିଶୁ, ବୟସ୍କ ଓ ହାପାନି ରୋଗୀ ଟ୍ରାଫିକ୍ ନିକଟରେ ବେଶି ସମୟ ରୁହନ୍ତୁ ନାହିଁ।",
                outdoorMaskTipEn = "Wear a well-fitted surgical or N95 mask while commuting on two-wheelers.",
                outdoorMaskTipOr = "ଦୁଇଚକିଆ ଯାନ ଚଳାଇବା ସମୟରେ N95 କିମ୍ବା ଭଲ ମାସ୍କ ପିନ୍ଧନ୍ତୁ।"
            )
            AqiTier.POOR -> AqiHealthAdvisory(
                headlineEn = "Poor air quality alert — elevated fine PM2.5 particulates.",
                headlineOr = "ଖରାପ ବାୟୁ ଗୁଣବତ୍ତା ସତର୍କତା — ସୂକ୍ଷ୍ମ PM2.5 କଣିକା ବୃଦ୍ଧି ପାଇଛି।",
                generalAdviceEn = "Avoid strenuous outdoor workouts; prefer indoor activities and keep hydration high.",
                generalAdviceOr = "ବାହାରେ କଠିନ ବ୍ୟାୟାମ ବନ୍ଦ କରନ୍ତୁ ଏବଂ ଘର ଭିତରେ ରୁହନ୍ତୁ।",
                sensitiveGroupsEn = "Heart, lung, pediatric, and elderly residents should stay indoors with windows closed.",
                sensitiveGroupsOr = "ହୃଦ୍‌ରୋଗୀ, ଶ୍ୱାସରୋଗୀ, ଶିଶୁ ଓ ବୟସ୍କମାନେ ଘର ଭିତରେ ରୁହନ୍ତୁ।",
                outdoorMaskTipEn = "N95 / KN95 respirator mask strongly advised for all outdoor errands.",
                outdoorMaskTipOr = "ବାହାରକୁ ଗଲେ ନିଶ୍ଚିତ ଭାବେ N95 / KN95 ମାସ୍କ ବ୍ୟବହାର କରନ୍ତୁ।"
            )
            AqiTier.VERY_POOR -> AqiHealthAdvisory(
                headlineEn = "Very Poor AQI emergency — respiratory health advisory active.",
                headlineOr = "ଅତି ଖରାପ ବାୟୁ ଗୁଣବତ୍ତା — ଜରୁରୀ ଶ୍ୱାସ ସୁରକ୍ଷା ପରାମର୍ଶ।",
                generalAdviceEn = "Minimize outdoor stay; run indoor air filtration or wet-mop floors to settle dust.",
                generalAdviceOr = "ବାହାରକୁ ଯିବା ଯଥାସମ୍ଭବ କମ୍ କରନ୍ତୁ ଏବଂ ଘରର ଝରକା ବନ୍ଦ ରଖନ୍ତୁ।",
                sensitiveGroupsEn = "High risk of wheezing & throat irritation; monitor symptoms and consult clinic if unwell.",
                sensitiveGroupsOr = "କାଶ କିମ୍ବା ଶ୍ୱାସକଷ୍ଟ ହେଲେ ତୁରନ୍ତ ଡାକ୍ତରଙ୍କ ପରାମର୍ଶ ନିଅନ୍ତୁ।",
                outdoorMaskTipEn = "Mandatory N95 mask outdoors; avoid morning smog pockets until midday breeze clears.",
                outdoorMaskTipOr = "ବାହାରେ N95 ମାସ୍କ ବାଧ୍ୟତାମୂଳକ; ସକାଳର ଧୂଆଁଳିଆ ପାଗରେ ବାହାରନ୍ତୁ ନାହିଁ।"
            )
        }
    }

    fun buildTelemetrySnapshot(response: OpenWeatherAirPollutionResponse?): AqiTelemetrySnapshot {
        val item = response?.list?.firstOrNull()
        val comp = item?.components
        val pm25Val = comp?.pm2_5 ?: 18.4
        val pm10Val = comp?.pm10 ?: 36.2
        val rawAqi = item?.main?.aqi ?: 2
        val tier = classifyAqiTier(aqiLevel = rawAqi, pm25 = pm25Val, pm10 = pm10Val)
        return AqiTelemetrySnapshot(
            aqiLevel = tier.level,
            tier = tier,
            pm25 = evaluatePm25(pm25Val),
            pm10 = evaluatePm10(pm10Val),
            ozoneUgM3 = comp?.o3 ?: 54.2,
            no2UgM3 = comp?.no2 ?: 9.4,
            so2UgM3 = comp?.so2 ?: 4.1,
            coUgM3 = comp?.co ?: 240.5,
            advisory = buildHealthAdvisory(tier = tier, pm25 = pm25Val, pm10 = pm10Val)
        )
    }
}

/**
 * Full-featured AQI telemetry widget tracking PM2.5, PM10, gaseous pollutants,
 * 5-tier quality gauge, and bilingual health advisories for Balasore.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BalasoreAqiTelemetryWidget(
    airPollution: OpenWeatherAirPollutionResponse?,
    safeHealthWindows: List<OutdoorSafeHealthWindow>,
    language: AppLanguage,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOdia = language == AppLanguage.ODIA
    val colorScheme = MaterialTheme.colorScheme
    val bentoPalette = LocalBentoPalette.current
    val snapshot = remember(airPollution) {
        BalasoreAqiTelemetryHelper.buildTelemetrySnapshot(airPollution)
    }

    var advisoryExpanded by remember { mutableStateOf(true) }

    val tierAccent = when (snapshot.tier) {
        AqiTier.GOOD -> if (bentoPalette.isDark) Color(0xFF34D399) else Color(0xFF059669)
        AqiTier.FAIR -> if (bentoPalette.isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
        AqiTier.MODERATE -> if (bentoPalette.isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
        AqiTier.POOR -> if (bentoPalette.isDark) Color(0xFFFB923C) else Color(0xFFEA580C)
        AqiTier.VERY_POOR -> if (bentoPalette.isDark) Color(0xFFF87171) else Color(0xFFDC2626)
    }
    val animatedTierAccent by animateColorAsState(
        targetValue = tierAccent,
        animationSpec = tween(durationMillis = 360),
        label = "aqi_tier_accent"
    )
    val animatedPm25Progress by animateFloatAsState(
        targetValue = snapshot.pm25.progressRatio,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "pm25_progress"
    )
    val animatedPm10Progress by animateFloatAsState(
        targetValue = snapshot.pm10.progressRatio,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "pm10_progress"
    )

    val pulseTransition = rememberInfiniteTransition(label = "aqi_live_pulse")
    val livePulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aqi_dot_scale"
    )
    val livePulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aqi_dot_alpha"
    )

    WeatherCardEntrance {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .testTag("balasore_aqi_telemetry_widget"),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, animatedTierAccent.copy(alpha = 0.35f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header: Title + Live Tier Badge + Refresh
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = animatedTierAccent.copy(alpha = 0.16f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Air,
                                    contentDescription = if (isOdia) "ବାୟୁ ଗୁଣବତ୍ତା ସୂଚକାଙ୍କ" else "Air Quality Telemetry",
                                    tint = animatedTierAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isOdia) "ବାଲେଶ୍ୱର AQI ଟେଲିମେଟ୍ରି" else "Baleshwar AQI Telemetry",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    modifier = Modifier.size(10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .graphicsLayer {
                                                scaleX = livePulseScale
                                                scaleY = livePulseScale
                                                alpha = livePulseAlpha
                                            }
                                            .clip(CircleShape)
                                            .background(animatedTierAccent)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(animatedTierAccent)
                                    )
                                }
                            }

                            Text(
                                text = if (isOdia) {
                                    "PM2.5 ଓ PM10 କଣିକା • ${snapshot.tier.cpcbRangeLabel}"
                                } else {
                                    "Live PM2.5 & PM10 • ${snapshot.tier.cpcbRangeLabel}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = animatedTierAccent.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, animatedTierAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("aqi_tier_badge")
                        ) {
                            Text(
                                text = "AQI ${snapshot.aqiLevel} • ${if (isOdia) snapshot.tier.labelOr else snapshot.tier.labelEn}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = animatedTierAccent,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }

                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("aqi_refresh_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = if (isOdia) "AQI ସତେଜ କରନ୍ତୁ" else "Refresh AQI Telemetry",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // 5-Segment AQI Spectrum Bar
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val segmentColors = listOf(
                            Color(0xFF10B981),
                            Color(0xFF0EA5E9),
                            Color(0xFFF59E0B),
                            Color(0xFFF97316),
                            Color(0xFFEF4444)
                        )
                        AqiTier.entries.forEachIndexed { idx, tier ->
                            val isActive = tier.level == snapshot.aqiLevel
                            val isPassed = tier.level <= snapshot.aqiLevel
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(if (isActive) 8.dp else 6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (isPassed) segmentColors[idx] else colorScheme.surfaceContainerHighest
                                    )
                                    .then(
                                        if (isActive) {
                                            Modifier.border(1.dp, colorScheme.onSurface.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isOdia) "ଉତ୍ତମ (୧)" else "1 Good",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (isOdia) "ମଧ୍ୟମ (୩)" else "3 Moderate",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (isOdia) "ଅତି ଖରାପ (୫)" else "5 Very Poor",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Dual Particulate Cards: PM2.5 & PM10
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ParticulateMetricCard(
                        title = "PM2.5",
                        subtitle = if (isOdia) "ସୂକ୍ଷ୍ମ କଣିକା" else "Fine Particulates",
                        status = snapshot.pm25,
                        animatedProgress = animatedPm25Progress,
                        accentColor = if (snapshot.pm25.isElevated) Color(0xFFF59E0B) else animatedTierAccent,
                        isOdia = isOdia,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("aqi_pm25_card")
                    )

                    ParticulateMetricCard(
                        title = "PM10",
                        subtitle = if (isOdia) "ସ୍ଥୂଳ ଧୂଳିକଣା" else "Coarse Dust",
                        status = snapshot.pm10,
                        animatedProgress = animatedPm10Progress,
                        accentColor = if (snapshot.pm10.isElevated) Color(0xFFF59E0B) else animatedTierAccent,
                        isOdia = isOdia,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("aqi_pm10_card")
                    )
                }

                // Gaseous Pollutants Telemetry Row (O3, NO2, SO2, CO)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GasTelemetryChip("O₃", String.format(Locale.US, "%.1f µg/m³", snapshot.ozoneUgM3))
                    GasTelemetryChip("NO₂", String.format(Locale.US, "%.1f µg/m³", snapshot.no2UgM3))
                    GasTelemetryChip("SO₂", String.format(Locale.US, "%.1f µg/m³", snapshot.so2UgM3))
                    GasTelemetryChip("CO", String.format(Locale.US, "%.0f µg/m³", snapshot.coUgM3))
                }

                // Health Advisory Card (Expandable)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, animatedTierAccent.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("aqi_health_advisory_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.HealthAndSafety,
                                    contentDescription = null,
                                    tint = animatedTierAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isOdia) "ସ୍ୱାସ୍ଥ୍ୟ ପରାମର୍ଶ ଓ ସତର୍କତା" else "Health Advisory & Guidance",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colorScheme.onSurface
                                )
                            }
                            TextButton(
                                onClick = { advisoryExpanded = !advisoryExpanded },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("aqi_advisory_toggle_btn")
                            ) {
                                Text(
                                    text = if (advisoryExpanded) {
                                        if (isOdia) "ସଂକ୍ଷିପ୍ତ" else "Less"
                                    } else {
                                        if (isOdia) "ବିସ୍ତୃତ" else "Details"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = if (advisoryExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (advisoryExpanded) "Collapse advisory" else "Expand advisory",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Text(
                            text = if (isOdia) snapshot.advisory.headlineOr else snapshot.advisory.headlineEn,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                            lineHeight = 17.sp
                        )

                        AnimatedVisibility(
                            visible = advisoryExpanded,
                            enter = fadeIn(tween(240)) + expandVertically(),
                            exit = fadeOut(tween(180)) + shrinkVertically()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.6f))

                                AdvisoryBulletRow(
                                    icon = Icons.Default.Shield,
                                    label = if (isOdia) "ସାଧାରଣ ପରାମର୍ଶ" else "Outdoor Activity",
                                    text = if (isOdia) snapshot.advisory.generalAdviceOr else snapshot.advisory.generalAdviceEn,
                                    tint = colorScheme.primary
                                )
                                AdvisoryBulletRow(
                                    icon = Icons.Default.HealthAndSafety,
                                    label = if (isOdia) "ସମ୍ବେଦନଶୀଳ ବର୍ଗ" else "Sensitive Groups",
                                    text = if (isOdia) snapshot.advisory.sensitiveGroupsOr else snapshot.advisory.sensitiveGroupsEn,
                                    tint = animatedTierAccent
                                )
                                AdvisoryBulletRow(
                                    icon = Icons.Default.Masks,
                                    label = if (isOdia) "ମାସ୍କ ଓ ଭେଣ୍ଟିଲେସନ୍" else "Protection & Mask",
                                    text = if (isOdia) snapshot.advisory.outdoorMaskTipOr else snapshot.advisory.outdoorMaskTipEn,
                                    tint = colorScheme.tertiary
                                )

                                if (safeHealthWindows.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = colorScheme.surface,
                                        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = if (isOdia) "ସର୍ବୋତ୍ତମ ବାହାର ସମୟ (Safe Windows)" else "Best Outdoor Windows Today",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = colorScheme.primary
                                            )
                                            safeHealthWindows.take(2).forEach { w ->
                                                Text(
                                                    text = "${w.iconEmoji} ${if (isOdia) w.timeSlotOr else w.timeSlotEn} • ${if (isOdia) w.recommendationOr else w.recommendationEn}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontSize = 11.sp,
                                                    color = colorScheme.onSurfaceVariant,
                                                    lineHeight = 15.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParticulateMetricCard(
    title: String,
    subtitle: String,
    status: ParticulateStatus,
    animatedProgress: Float,
    accentColor: Color,
    isOdia: Boolean,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = String.format(Locale.US, "%.1f", status.valueUgM3),
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = colorScheme.onSurface
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "µg/m³",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 3.dp)
                )
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = accentColor,
                trackColor = colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isOdia) status.statusOr else status.statusEn,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "WHO≤${status.whoGuidelineUgM3.roundToInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = MonoFontFamily,
                    fontSize = 9.5.sp,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GasTelemetryChip(
    symbol: String,
    valueText: String
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = symbol,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = colorScheme.primary
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = MonoFontFamily,
                color = colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AdvisoryBulletRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    text: String,
    tint: Color
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = tint
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                fontSize = 11.5.sp,
                color = colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
        }
    }
}
