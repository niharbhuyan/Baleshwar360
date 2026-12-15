package com.example.ui.features.nextgen

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AddToHomeScreen
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.AppLanguage
import com.example.data.service.ChandipurSafeWalkService
import com.example.widget.BalasoreTideWeatherSummaryWidgetProvider
import com.example.widget.BalasoreWeatherWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

// ============================================================================
// FEATURE 2: LIVE CHANDIPUR TIDE & BALASORE WEATHER HOME-SCREEN WIDGET HUB
// ============================================================================

@Composable
fun TideWeatherGlanceWidgetHubSheet(
    language: AppLanguage,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    var refreshTick by remember { mutableStateOf(0) }
    val walkWindow = remember(refreshTick) {
        runCatching { ChandipurSafeWalkService.calculateNextSafeWalkWindow(context) }.getOrNull()
    }
    val weather = remember(refreshTick) {
        BalasoreWeatherWidgetProvider.getCachedWidgetData(context)
    }
    val tideHeight = remember(walkWindow) {
        BalasoreTideWeatherSummaryWidgetProvider.computeLiveChandipurTideHeightMeters(walkWindow)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("tide_weather_glance_widget_hub_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isOdia) "ଚାନ୍ଦିପୁର ଜୁଆର ଓ ପାଣିପାଗ ହୋମ୍ ୱିଜେଟ୍" else "Live Chandipur Tide & Weather Widget",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )
                Text(
                    text = if (isOdia) "ହୋମ୍ ସ୍କ୍ରିନ୍ ରେ ସିଧାସଳଖ ଜୁଆର ଉଚ୍ଚତା, ତାପମାତ୍ରା ଓ ସତର୍କତା ଦେଖନ୍ତୁ" else "Glanceable home-screen widget for tide height, safe walk countdown, temp & weather alerts",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("tide_weather_widget_close_btn")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }

        // Live Preview Card matching the Home Screen Widget
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Waves, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                        Text(
                            text = "CHANDIPUR TIDE & WEATHER",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (weather.hasAlert) Color(0xFFDC2626) else Color(0xFF059669)
                    ) {
                        Text(
                            text = if (weather.hasAlert) "ALERT" else "ALL CLEAR",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1E293B),
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.1fm", tideHeight),
                                color = Color(0xFF38BDF8),
                                fontWeight = FontWeight.Black,
                                fontSize = 20.sp
                            )
                            Text(
                                text = "${weather.tempC}°C • BLS",
                                color = Color(0xFFFDE68A),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        val walkStatus = if (walkWindow?.isCurrentlyInWindow == true) {
                            if (walkWindow.isEndingSoon) "Tide Returning • Head to Shore"
                            else "Safe Seabed Walk Open (${walkWindow.minutesRemainingInWindow}m left)"
                        } else if (walkWindow != null) {
                            "Next Safe Walk: ${timeFmt.format(Date(walkWindow.windowOpenEpochMs))}"
                        } else {
                            "Tidal Telemetry Synced"
                        }
                        Text(
                            text = walkStatus,
                            color = Color(0xFF34D399),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp
                        )
                        Text(
                            text = "${weather.conditionDesc.substringBefore("•").trim()} • Feels ${weather.feelsLikeC}°C • Humidity ${weather.humidity}%",
                            color = Color(0xFFCBD5E1),
                            fontSize = 12.sp
                        )
                        Text(
                            text = weather.alertText,
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            maxLines = 2
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val appWidgetManager = AppWidgetManager.getInstance(context)
                    val provider = ComponentName(context, BalasoreTideWeatherSummaryWidgetProvider::class.java)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appWidgetManager.isRequestPinAppWidgetSupported) {
                        appWidgetManager.requestPinAppWidget(provider, null, null)
                        Toast.makeText(context, "Confirm widget placement on your home screen", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(
                            context,
                            "Long-press Home Screen -> Widgets -> Baleshwar 360 -> Chandipur Tide & Weather",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
                modifier = Modifier
                    .weight(1.4f)
                    .heightIn(min = 48.dp)
                    .testTag("pin_tide_weather_widget_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isOdia) "ହୋମ୍ ସ୍କ୍ରିନ୍ ରେ ଯୋଡ଼ନ୍ତୁ" else "Pin Widget to Home", fontSize = 12.5.sp)
            }

            OutlinedButton(
                onClick = {
                    BalasoreTideWeatherSummaryWidgetProvider.updateAllWidgets(context)
                    context.sendBroadcast(
                        Intent(context, BalasoreTideWeatherSummaryWidgetProvider::class.java).apply {
                            action = BalasoreTideWeatherSummaryWidgetProvider.ACTION_REFRESH_TIDE_WEATHER
                        }
                    )
                    refreshTick++
                    Toast.makeText(context, "Live tide & weather widget synced!", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("refresh_tide_weather_widget_btn")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isOdia) "ରିଫ୍ରେସ୍" else "Sync Now", fontSize = 12.5.sp)
            }
        }

        // Interactive 4x2 Quick Temperature & Rain Forecast Home Screen Widget Studio Card
        val quickState = remember(refreshTick) {
            com.example.widget.BalasoreQuickRainTempWidgetProvider.getCachedState(context)
        }
        val activeStation = remember(quickState.stationIndex) {
            com.example.widget.BalasoreQuickRainTempWidgetProvider.STATIONS
                .getOrElse(quickState.stationIndex) {
                    com.example.widget.BalasoreQuickRainTempWidgetProvider.STATIONS.first()
                }
        }
        val activeQuickSlots = remember(quickState) { quickState.activeSlots() }
        val safeSelectedIdx = quickState.selectedSlotIndex.coerceIn(0, (activeQuickSlots.size - 1).coerceAtLeast(0))
        val selectedQuickSlot = activeQuickSlots.getOrNull(safeSelectedIdx)
        val widgetScope = rememberCoroutineScope()

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0C223D)),
            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_rain_temp_widget_preview_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            val nextStation = (quickState.stationIndex + 1) %
                                com.example.widget.BalasoreQuickRainTempWidgetProvider.STATIONS.size
                            com.example.widget.BalasoreQuickRainTempWidgetProvider.saveStationPreference(context, nextStation)
                            com.example.widget.BalasoreQuickRainTempWidgetProvider.saveSelectedSlotIndex(context, 0)
                            com.example.widget.BalasoreQuickRainTempWidgetProvider.syncAllWeatherQuickWidgets(context)
                            refreshTick++
                            widgetScope.launch(Dispatchers.IO) {
                                runCatching {
                                    com.example.widget.BalasoreQuickRainTempWidgetProvider.refreshTelemetrySuspend(context)
                                }
                                withContext(Dispatchers.Main) { refreshTick++ }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1E3A5F),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 36.dp)
                            .testTag("preview_qrt_station_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "📍 ${activeStation.label} ↻",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.5.sp,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            com.example.widget.BalasoreQuickRainTempWidgetProvider.saveDailyModePreference(
                                context,
                                !quickState.showDailyMode
                            )
                            com.example.widget.BalasoreQuickRainTempWidgetProvider.saveSelectedSlotIndex(context, 0)
                            com.example.widget.BalasoreQuickRainTempWidgetProvider.syncAllWeatherQuickWidgets(context)
                            refreshTick++
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0369A1),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .testTag("preview_qrt_mode_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (quickState.showDailyMode) "4-Day ↻" else "12h ↻",
                                color = Color(0xFFE0F2FE),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            com.example.widget.BalasoreQuickRainTempWidgetProvider.saveUnitPreference(
                                context,
                                !quickState.isFahrenheit
                            )
                            com.example.widget.BalasoreQuickRainTempWidgetProvider.syncAllWeatherQuickWidgets(context)
                            refreshTick++
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1E293B),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .testTag("preview_qrt_unit_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (quickState.isFahrenheit) "°F" else "°C",
                                color = Color(0xFFFDE68A),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = com.example.widget.BalasoreQuickRainTempWidgetProvider.formatTemp(
                            quickState.tempC,
                            quickState.isFahrenheit,
                            includeUnit = true
                        ),
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 26.sp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${com.example.widget.BalasoreQuickRainTempWidgetProvider.conditionToEmoji(quickState.condition, quickState.rainChancePct)} ${quickState.condition} • 💧${quickState.rainChancePct}%",
                            color = Color(0xFFF1F5F9),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                        val outlook = if (selectedQuickSlot != null && safeSelectedIdx > 0) {
                            com.example.widget.BalasoreQuickRainTempWidgetProvider.slotAdvisorySummary(
                                selectedQuickSlot,
                                quickState.isFahrenheit,
                                quickState.humidityPct
                            )
                        } else {
                            com.example.widget.BalasoreQuickRainTempWidgetProvider.rainOutlookSummary(
                                quickState.rainChancePct,
                                quickState.humidityPct
                            )
                        }
                        Text(
                            text = outlook,
                            color = Color(0xFFBAE6FD),
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }

                // Tappable 4-Slot Preview Strip (mirrors real Home Screen Widget interactivity)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeQuickSlots.take(4).forEachIndexed { idx, slot ->
                        val isSelected = idx == safeSelectedIdx
                        Surface(
                            onClick = {
                                com.example.widget.BalasoreQuickRainTempWidgetProvider.saveSelectedSlotIndex(context, idx)
                                com.example.widget.BalasoreQuickRainTempWidgetProvider.updateAllWidgets(context)
                                refreshTick++
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) Color(0xFF1D4ED8).copy(alpha = 0.55f) else Color(0xFF1E293B),
                            border = BorderStroke(
                                if (isSelected) 1.5.dp else 1.dp,
                                if (isSelected) Color(0xFF7DD3FC) else Color(0xFF334155)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preview_qrt_slot_$idx")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(slot.timeLabel, color = Color(0xFFCBD5E1), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    "${slot.emoji} ${com.example.widget.BalasoreQuickRainTempWidgetProvider.formatTemp(slot.tempC, quickState.isFahrenheit, includeUnit = false)}",
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text("💧${slot.rainPct}%", color = Color(0xFF7DD3FC), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val appWidgetManager = AppWidgetManager.getInstance(context)
                            val provider = ComponentName(
                                context,
                                com.example.widget.BalasoreQuickRainTempWidgetProvider::class.java
                            )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appWidgetManager.isRequestPinAppWidgetSupported) {
                                appWidgetManager.requestPinAppWidget(provider, null, null)
                                Toast.makeText(context, "Confirm 4×2 Quick Temp & Rain widget on Home Screen", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(
                                    context,
                                    "Long-press Home Screen -> Widgets -> Baleshwar Quick Temp & Rain",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("pin_quick_rain_temp_widget_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isOdia) "4×2 ବର୍ଷା ୱିଜେଟ୍" else "Pin 4×2 Forecast", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            com.example.widget.BalasoreQuickRainTempWidgetProvider.triggerUpdate(context)
                            refreshTick++
                            Toast.makeText(context, "Live Balasore temp & rain widgets synced!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .weight(0.9f)
                            .heightIn(min = 48.dp)
                            .testTag("refresh_quick_rain_temp_widget_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isOdia) "ସିଙ୍କ୍" else "Sync", fontSize = 12.sp)
                    }
                }
            }
        }

        // Compact 2x1 / 3x1 Mini Temp & Rain Home Screen Widget Preview + Pin CTA
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2942)),
            border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mini_temp_rain_widget_preview_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isOdia) "କମ୍ପାକ୍ଟ 2×1 ତାପମାତ୍ରା ଓ ବର୍ଷା ୱିଜେଟ୍" else "Compact 2×1 / 3×1 Mini Temp & Rain",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.5.sp
                    )
                    Text(
                        text = com.example.widget.BalasoreMiniTempRainWidgetProvider.compactRainBadge(quickState.rainChancePct),
                        color = Color(0xFF7DD3FC),
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = com.example.widget.BalasoreQuickRainTempWidgetProvider.formatTemp(
                            quickState.tempC,
                            quickState.isFahrenheit,
                            includeUnit = true
                        ),
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 22.sp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "📍 ${activeStation.label}",
                            color = Color(0xFFE2E8F0),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp
                        )
                        Text(
                            text = com.example.widget.BalasoreMiniTempRainWidgetProvider.compactNextSlotsSummary(
                                quickState.slots,
                                quickState.isFahrenheit
                            ),
                            color = Color(0xFFBAE6FD),
                            fontSize = 10.5.sp,
                            maxLines = 1
                        )
                    }
                    Button(
                        onClick = {
                            val appWidgetManager = AppWidgetManager.getInstance(context)
                            val provider = ComponentName(
                                context,
                                com.example.widget.BalasoreMiniTempRainWidgetProvider::class.java
                            )
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appWidgetManager.isRequestPinAppWidgetSupported) {
                                appWidgetManager.requestPinAppWidget(provider, null, null)
                                Toast.makeText(context, "Confirm Mini Temp & Rain widget on Home Screen", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(
                                    context,
                                    "Long-press Home Screen -> Widgets -> Baleshwar Mini Temp & Rain",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("pin_mini_temp_rain_widget_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isOdia) "2×1 ଯୋଡ଼ନ୍ତୁ" else "Pin 2×1", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

// ============================================================================
// FEATURE 6: ZERO-NETWORK CYCLONE SOS BEACON & GPS SMS COMPOSER
// ============================================================================

@Composable
fun OfflineCycloneSosBeaconSheet(
    language: AppLanguage,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA

    var isTorchSosActive by remember { mutableStateOf(false) }
    var isWhistleActive by remember { mutableStateOf(false) }
    var torchAvailable by remember { mutableStateOf(true) }
    var gpsCoordsText by remember { mutableStateOf("21.4934, 86.9135 (Balasore Town Approx)") }
    var hasExactGps by remember { mutableStateOf(false) }
    var locationMessage by remember { mutableStateOf<String?>(null) }

    fun readBestLocation(): Pair<Double, Double>? {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        for (p in providers) {
            val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull()
            if (loc != null) return loc.latitude to loc.longitude
        }
        return null
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val coords = readBestLocation()
            if (coords != null) {
                gpsCoordsText = String.format(Locale.US, "%.5f, %.5f", coords.first, coords.second)
                hasExactGps = true
                locationMessage = null
            } else {
                locationMessage = "GPS permission granted, waiting for satellite fix outdoors."
            }
        } else {
            locationMessage = "Location permission denied. Using approximate Balasore district coordinate fallback."
        }
    }

    LaunchedEffect(Unit) {
        readBestLocation()?.let { coords ->
            gpsCoordsText = String.format(Locale.US, "%.5f, %.5f", coords.first, coords.second)
            hasExactGps = true
        }
    }

    // Flashlight SOS Morse Code Loop (... --- ...) with clean torch shutdown on dispose
    LaunchedEffect(isTorchSosActive) {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        val torchCamId = runCatching {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()

        if (torchCamId == null) {
            if (isTorchSosActive) {
                torchAvailable = false
                isTorchSosActive = false
                Toast.makeText(context, "Camera flash hardware unavailable on this device", Toast.LENGTH_SHORT).show()
            }
            return@LaunchedEffect
        }

        if (!isTorchSosActive) {
            runCatching { cameraManager?.setTorchMode(torchCamId, false) }
            return@LaunchedEffect
        }

        val morseSteps = listOf(
            180L, 180L, 180L, 180L, 180L, 420L, // S (...)
            500L, 180L, 500L, 180L, 500L, 420L, // O (---)
            180L, 180L, 180L, 180L, 180L, 1000L // S (...) + pause
        )
        while (isActive && isTorchSosActive) {
            for (i in morseSteps.indices) {
                if (!isActive || !isTorchSosActive) break
                val turnOn = (i % 2 == 0)
                runCatching { cameraManager?.setTorchMode(torchCamId, turnOn) }
                delay(morseSteps[i])
            }
        }
        runCatching { cameraManager?.setTorchMode(torchCamId, false) }
    }

    DisposableEffect(Unit) {
        onDispose {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            runCatching {
                cameraManager?.cameraIdList?.forEach { id ->
                    if (cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) {
                        cameraManager.setTorchMode(id, false)
                    }
                }
            }
        }
    }

    // Offline Synthesized High-Pitch Rescue Whistle (AudioTrack PCM 2800Hz)
    LaunchedEffect(isWhistleActive) {
        if (!isWhistleActive) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val sampleRate = 16000
            val bufferSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(3200)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@withContext

            val chunkSamples = sampleRate / 4
            val toneBuf = ShortArray(chunkSamples) { i ->
                val angle = 2.0 * PI * 2800.0 * i / sampleRate
                (sin(angle) * 28000).toInt().toShort()
            }
            val silenceBuf = ShortArray(chunkSamples)

            try {
                track.play()
                var pulseIndex = 0
                while (isActive && isWhistleActive) {
                    val buf = if (pulseIndex % 2 == 0) toneBuf else silenceBuf
                    track.write(buf, 0, buf.size)
                    pulseIndex++
                }
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    fun launchEmergencySms(targetNumber: String) {
        val smsBody = if (isOdia) {
            "ଜରୁରୀକାଳୀନ SOS (ବାଲେଶ୍ୱର ୩୬୦): ବାତ୍ୟା / ବନ୍ୟା ବିପଦ। ମୋର GPS ସ୍ଥାନ: $gpsCoordsText | ଦୟାକରି ଶୀଘ୍ର ସାହାଯ୍ୟ ପଠାନ୍ତୁ।"
        } else {
            "EMERGENCY SOS (Baleshwar 360): Need immediate cyclone/flood rescue assistance. My GPS coordinates: $gpsCoordsText. Maps: https://maps.google.com/?q=${gpsCoordsText.substringBefore(" (").replace(" ", "")}"
        }
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:$targetNumber")
            putExtra("sms_body", smsBody)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, "No SMS app found on this device", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("offline_cyclone_sos_beacon_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isOdia) "ଅଫଲାଇନ୍ ବାତ୍ୟା SOS ବିକନ୍ ଓ GPS SMS" else "Zero-Network Cyclone SOS Beacon",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = if (isOdia) "ଇଣ୍ଟରନେଟ୍ ବିନା ଫ୍ଲାସ୍ SOS, ଉଚ୍ଚ ଶବ୍ଦ ସାଇରନ୍ ଏବଂ 112 / 1077 GPS SMS" else "Works without internet: Flashlight Morse SOS, Rescue Whistle & GPS SMS for 112 / DEOC 1077",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = {
                    isTorchSosActive = false
                    isWhistleActive = false
                    onClose()
                },
                modifier = Modifier.testTag("offline_sos_close_btn")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }

        // GPS Coordinates Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            text = if (hasExactGps) "Exact GPS Fix Ready" else "GPS Fallback Mode",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                                val coords = readBestLocation()
                                if (coords != null) {
                                    gpsCoordsText = String.format(Locale.US, "%.5f, %.5f", coords.first, coords.second)
                                    hasExactGps = true
                                } else {
                                    locationMessage = "Waiting for outdoor GPS lock..."
                                }
                            } else {
                                locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("offline_sos_refresh_gps_btn")
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Lock GPS", fontSize = 12.sp)
                    }
                }
                Text(gpsCoordsText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                locationMessage?.let {
                    Text(it, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Hardware Beacons: Torch SOS & Rescue Whistle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { isTorchSosActive = !isTorchSosActive },
                enabled = torchAvailable,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isTorchSosActive) Color(0xFFD97706) else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("offline_sos_torch_btn")
            ) {
                Icon(
                    imageVector = if (isTorchSosActive) Icons.Default.FlashlightOff else Icons.Default.FlashlightOn,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isTorchSosActive) "Stop Torch SOS" else "Flash SOS (... --- ...)",
                    fontSize = 12.sp
                )
            }

            Button(
                onClick = { isWhistleActive = !isWhistleActive },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isWhistleActive) Color(0xFFDC2626) else MaterialTheme.colorScheme.secondary
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("offline_sos_whistle_btn")
            ) {
                Icon(
                    imageVector = if (isWhistleActive) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isWhistleActive) "Mute Siren" else "Rescue Whistle",
                    fontSize = 12.sp
                )
            }
        }

        // Pre-filled GPS SMS & Emergency Dialers
        Text(
            text = if (isOdia) "ଜରୁରୀକାଳୀନ GPS SMS ଓ କଲ୍" else "One-Tap GPS SMS & Emergency Dial",
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { launchEmergencySms("112") },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("offline_sos_sms_112_btn")
            ) {
                Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("SMS 112 (GPS)", fontSize = 12.sp)
            }

            Button(
                onClick = { launchEmergencySms("1077") },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C)),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("offline_sos_sms_1077_btn")
            ) {
                Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("SMS DEOC 1077", fontSize = 12.sp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")))
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Dial 112", fontSize = 12.sp)
            }

            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:1077")))
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Dial 1077", fontSize = 12.sp)
            }
        }
    }
}
