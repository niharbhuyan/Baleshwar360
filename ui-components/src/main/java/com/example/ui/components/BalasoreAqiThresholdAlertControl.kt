package com.example.ui.components

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.notification.AqiAlertThreshold
import com.example.data.notification.AqiThresholdStatus
import com.example.data.notification.BalasoreAqiAlertEvaluator
import com.example.data.notification.BalasoreAqiAlertManager
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralOrange
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OceanBlue
import kotlin.math.abs

/**
 * Reusable inline control section for configuring automated poor-AQI notification
 * thresholds, displaying live breach warnings, and triggering a test alert.
 */
@Composable
fun BalasoreAqiThresholdAlertControl(
    currentAqi: Int,
    pm25: Double,
    pm10: Double,
    isLiveReading: Boolean,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA || LocalAppLanguage.current.isOdia
    val colorScheme = MaterialTheme.colorScheme

    var alertsEnabled by remember { mutableStateOf(BalasoreAqiAlertManager.isAlertsEnabled(context)) }
    var thresholdAqi by remember { mutableIntStateOf(BalasoreAqiAlertManager.getThresholdAqi(context)) }
    var showSelector by remember { mutableStateOf(false) }
    var pendingActionAfterPermission by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            when (pendingActionAfterPermission) {
                "ENABLE" -> {
                    alertsEnabled = true
                    BalasoreAqiAlertManager.setAlertsEnabled(context, true)
                    BalasoreAqiAlertManager.createNotificationChannel(context)
                    BalasoreAqiAlertManager.evaluateAndNotifyIfNeeded(
                        context = context,
                        currentAqi = currentAqi,
                        pm25 = pm25,
                        pm10 = pm10,
                        isOdia = isOdia
                    )
                }
                "TEST" -> {
                    val sent = BalasoreAqiAlertManager.sendTestAlert(
                        context = context,
                        currentAqi = currentAqi,
                        thresholdAqi = thresholdAqi,
                        pm25 = pm25,
                        pm10 = pm10,
                        isOdia = isOdia
                    )
                    if (sent) {
                        Toast.makeText(
                            context,
                            if (isOdia) "✓ ପରୀକ୍ଷାମୂଳକ AQI ସତର୍କତା ପଠାଯାଇଛି" else "✓ Test AQI alert sent",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        } else {
            Toast.makeText(
                context,
                if (isOdia) "ସୂଚନା ଅନୁମତି ଦିଆଯାଇନାହିଁ" else "Notification permission denied",
                Toast.LENGTH_SHORT
            ).show()
        }
        pendingActionAfterPermission = null
    }

    // Automatically evaluate threshold whenever a fresh live AQI reading or threshold changes
    LaunchedEffect(currentAqi, thresholdAqi, alertsEnabled, isLiveReading) {
        if (isLiveReading && alertsEnabled) {
            BalasoreAqiAlertManager.evaluateAndNotifyIfNeeded(
                context = context,
                currentAqi = currentAqi,
                pm25 = pm25,
                pm10 = pm10,
                isOdia = isOdia
            )
        }
    }

    val status = BalasoreAqiAlertEvaluator.evaluateStatus(currentAqi, thresholdAqi)
    val delta = BalasoreAqiAlertEvaluator.computeDeltaFromThreshold(currentAqi, thresholdAqi)
    val activeThreshold = AqiAlertThreshold.fromValue(thresholdAqi)

    val statusColor by animateColorAsState(
        targetValue = when {
            !alertsEnabled -> colorScheme.onSurfaceVariant
            status == AqiThresholdStatus.BREACHED -> Color(0xFFDC2626)
            status == AqiThresholdStatus.APPROACHING -> AmberGold
            else -> EmeraldGreen
        },
        animationSpec = tween(260),
        label = "aqi_threshold_status_color"
    )

    val pulseTransition = rememberInfiniteTransition(label = "aqi_breach_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = if (status == AqiThresholdStatus.BREACHED && alertsEnabled) 1.24f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aqi_breach_dot_scale"
    )

    val tuneInteraction = remember { MutableInteractionSource() }
    val testInteraction = remember { MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (status == AqiThresholdStatus.BREACHED && alertsEnabled) {
            Color(0xFFDC2626).copy(alpha = 0.08f)
        } else {
            colorScheme.surfaceVariant.copy(alpha = 0.36f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = statusColor.copy(
                alpha = if (status == AqiThresholdStatus.BREACHED && alertsEnabled) 0.45f else 0.25f
            )
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("aqi_alert_threshold_control")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Row: Bell Icon + Title + Live Status + Auto-Alert Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                !alertsEnabled -> Icons.Default.NotificationsOff
                                status == AqiThresholdStatus.BREACHED -> Icons.Default.Warning
                                else -> Icons.Default.NotificationsActive
                            },
                            contentDescription = if (isOdia) "AQI ସତର୍କତା ସୀମା" else "AQI Alert Threshold",
                            tint = statusColor,
                            modifier = Modifier
                                .size(19.dp)
                                .graphicsLayer {
                                    scaleX = pulseScale
                                    scaleY = pulseScale
                                }
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isOdia) "ସ୍ୱୟଂଚାଳିତ AQI ସତର୍କତା" else "Automated AQI Alert",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                !alertsEnabled -> if (isOdia) "ସତର୍କତା ବନ୍ଦ ଅଛି" else "Paused • alerts disabled"
                                status == AqiThresholdStatus.BREACHED ->
                                    if (isOdia) "ସୀମା ଅତିକ୍ରମ (+${abs(delta)}) • AQI ≥ $thresholdAqi"
                                    else "Breached (+${abs(delta)} above $thresholdAqi)"
                                status == AqiThresholdStatus.APPROACHING ->
                                    if (isOdia) "ସୀମା ନିକଟରେ (${abs(delta)} ବାକି)"
                                    else "Approaching ($thresholdAqi+ in ${abs(delta)} pts)"
                                else ->
                                    if (isOdia) "ସୁରକ୍ଷିତ • ସୀମା: $thresholdAqi+ (${abs(delta)} କମ୍)"
                                    else "Safe • Triggers at $thresholdAqi+ (${abs(delta)} below)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Switch(
                    checked = alertsEnabled,
                    onCheckedChange = { checked ->
                        if (checked) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !BalasoreAqiAlertManager.hasNotificationPermission(context)
                            ) {
                                pendingActionAfterPermission = "ENABLE"
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                alertsEnabled = true
                                BalasoreAqiAlertManager.setAlertsEnabled(context, true)
                                BalasoreAqiAlertManager.createNotificationChannel(context)
                                if (isLiveReading) {
                                    BalasoreAqiAlertManager.evaluateAndNotifyIfNeeded(
                                        context = context,
                                        currentAqi = currentAqi,
                                        pm25 = pm25,
                                        pm10 = pm10,
                                        isOdia = isOdia
                                    )
                                }
                            }
                        } else {
                            alertsEnabled = false
                            BalasoreAqiAlertManager.setAlertsEnabled(context, false)
                        }
                    },
                    modifier = Modifier.testTag("aqi_alert_threshold_switch")
                )
            }

            // Breach Warning Banner when current AQI >= threshold
            AnimatedVisibility(
                visible = alertsEnabled && status == AqiThresholdStatus.BREACHED,
                enter = fadeIn(tween(180)) + expandVertically(),
                exit = fadeOut(tween(140)) + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFDC2626).copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("aqi_threshold_breach_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFDC2626))
                        )
                        Text(
                            text = if (isOdia) {
                                "ବାଲେଶ୍ୱର AQI ($currentAqi) ଆପଣଙ୍କ $thresholdAqi+ ସୀମା ଅତିକ୍ରମ କରିଛି। ବାହାର ଶାରୀରିକ ପରିଶ୍ରମ କମାନ୍ତୁ।"
                            } else {
                                "Baleshwar AQI ($currentAqi) crossed your $thresholdAqi+ threshold. Automated advisory active."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFB91C1C),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Compact Action Row: Threshold Tune Button + Test Alert Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { showSelector = !showSelector },
                    interactionSource = tuneInteraction,
                    shape = RoundedCornerShape(10.dp),
                    color = OceanBlue.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .dashboardPressFeedback(tuneInteraction, pressedScale = 0.95f)
                        .testTag("aqi_threshold_tune_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Configure AQI Threshold",
                            tint = OceanBlue,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isOdia) {
                                "ସୀମା: ${activeThreshold.labelOr}"
                            } else {
                                "Limit: ${activeThreshold.labelEn}"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = OceanBlue,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !BalasoreAqiAlertManager.hasNotificationPermission(context)
                        ) {
                            pendingActionAfterPermission = "TEST"
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val sent = BalasoreAqiAlertManager.sendTestAlert(
                                context = context,
                                currentAqi = currentAqi,
                                thresholdAqi = thresholdAqi,
                                pm25 = pm25,
                                pm10 = pm10,
                                isOdia = isOdia
                            )
                            Toast.makeText(
                                context,
                                if (sent) {
                                    if (isOdia) "✓ ପରୀକ୍ଷାମୂଳକ AQI ସତର୍କତା ପଠାଯାଇଛି" else "✓ Test AQI alert sent"
                                } else {
                                    if (isOdia) "ସୂଚନା ପଠାଯାଇ ପାରିଲା ନାହିଁ" else "Could not dispatch notification"
                                },
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    interactionSource = testInteraction,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .dashboardPressFeedback(testInteraction, pressedScale = 0.95f)
                        .testTag("aqi_threshold_test_btn")
                ) {
                    Text(
                        text = if (isOdia) "ଟେଷ୍ଟ" else "Test Alert",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            // Expandable Threshold Selector Chips (101+, 151+, 201+, 301+)
            AnimatedVisibility(
                visible = showSelector,
                enter = fadeIn(tween(180)) + expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
                exit = fadeOut(tween(130)) + shrinkVertically(tween(150))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AqiAlertThreshold.entries.forEach { preset ->
                            val selected = preset.aqiValue == thresholdAqi
                            val chipInteraction = remember { MutableInteractionSource() }
                            val chipBg by animateColorAsState(
                                targetValue = if (selected) OceanBlue else colorScheme.surface,
                                animationSpec = tween(200),
                                label = "aqi_chip_bg_${preset.aqiValue}"
                            )
                            val chipFg by animateColorAsState(
                                targetValue = if (selected) Color.White else colorScheme.onSurface,
                                animationSpec = tween(200),
                                label = "aqi_chip_fg_${preset.aqiValue}"
                            )
                            Surface(
                                onClick = {
                                    thresholdAqi = preset.aqiValue
                                    BalasoreAqiAlertManager.setThresholdAqi(context, preset.aqiValue)
                                    if (isLiveReading && alertsEnabled) {
                                        BalasoreAqiAlertManager.evaluateAndNotifyIfNeeded(
                                            context = context,
                                            currentAqi = currentAqi,
                                            pm25 = pm25,
                                            pm10 = pm10,
                                            isOdia = isOdia
                                        )
                                    }
                                },
                                interactionSource = chipInteraction,
                                shape = RoundedCornerShape(10.dp),
                                color = chipBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) OceanBlue else colorScheme.outlineVariant.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 48.dp)
                                    .dashboardPressFeedback(chipInteraction, pressedScale = 0.94f)
                                    .testTag("aqi_threshold_preset_${preset.aqiValue}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = if (isOdia) preset.labelOr else preset.shortLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = chipFg,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = if (isOdia) activeThreshold.descriptionOr else activeThreshold.descriptionEn,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Standalone Material 3 card wrapper for [BalasoreAqiThresholdAlertControl] used in the
 * dedicated Weather tab below [BalasoreAirQualityCard].
 */
@Composable
fun BalasoreAqiThresholdAlertCard(
    currentAqi: Int,
    pm25: Double,
    pm10: Double,
    isLiveReading: Boolean,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("balasore_aqi_threshold_alert_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp)
    ) {
        Box(modifier = Modifier.padding(12.dp)) {
            BalasoreAqiThresholdAlertControl(
                currentAqi = currentAqi,
                pm25 = pm25,
                pm10 = pm10,
                isLiveReading = isLiveReading,
                language = language
            )
        }
    }
}
