package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppLanguage
import com.example.data.sync.CalendarSystemTab
import com.example.data.sync.EnglishHindiCalendarAutoUpdateEngine
import com.example.data.sync.OdiaCalendarEvent
import com.example.data.sync.OdiaCalendarMonthData
import com.example.data.sync.OdiaCalendarPanjikaAutoUpdateEngine
import com.example.data.sync.OdiaEventKind
import com.example.data.sync.OdiaPanjikaDay
import com.example.data.sync.OdiaPanjikaEdition
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val PanjikaVermilion = Color(0xFFB91C1C)
private val PanjikaTerracotta = Color(0xFF9A3412)
private val PanjikaSaffron = Color(0xFFD97706)
private val PanjikaGold = Color(0xFFF59E0B)
private val PanjikaEmerald = Color(0xFF047857)

@Composable
fun OdiaCalendarPanjikaDashboardCard(
    language: AppLanguage,
    onOpenFullPanjikaHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA
    val syncState by OdiaCalendarPanjikaAutoUpdateEngine.state.collectAsStateWithLifecycle()
    val multiCalState by EnglishHindiCalendarAutoUpdateEngine.state.collectAsStateWithLifecycle()
    val today = syncState.todayPanjika
    val todayEnglish = multiCalState.todayEnglish
    val todayHindi = multiCalState.todayHindi
    val edition = syncState.selectedEdition

    LaunchedEffect(Unit) {
        OdiaCalendarPanjikaAutoUpdateEngine.refreshNow(context, forceNetwork = false)
        EnglishHindiCalendarAutoUpdateEngine.refreshNow(context, forceNetwork = false)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenFullPanjikaHub)
            .testTag("odia_calendar_panjika_dashboard_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, PanjikaGold.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF451A03), PanjikaTerracotta, Color(0xFFC2410C))
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = if (isOdia) edition.titleOr else edition.titleEn.uppercase(Locale.US),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFFEF3C7),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF10B981).copy(alpha = 0.25f)
                            ) {
                                Text(
                                    text = if (isOdia) "ଅଟୋ-ଅପଡେଟ୍" else "AUTO-UPDATED",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFA7F3D0),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isOdia) {
                                "${today.solarMasaOr} ${OdiaCalendarPanjikaAutoUpdateEngine.toOdiaDigits(today.solarDayNumber)} • ${OdiaCalendarPanjikaAutoUpdateEngine.toOdiaDigits(today.odiaSalYear)} ସାଲ"
                            } else {
                                "${today.solarMasaOr} (${today.solarMasaEn}) Day ${today.solarDayNumber} • Sal ${today.odiaSalYear}"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${today.weekdayOr} • ${today.pakshaOr} ${today.tithiNameOr} (${today.tithiNameEn})",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color(0xFFFED7AA),
                                fontSize = 11.5.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    LunarPhaseRingBadge(
                        tithiNumber = today.tithiNumber,
                        progressPercent = today.tithiProgressPercent,
                        sizeDp = 50
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PanjikaCompactMetric(
                        label = if (isOdia) "ନକ୍ଷତ୍ର" else "Nakshatra",
                        value = if (isOdia) today.nakshatraNameOr else "${today.nakshatraNameEn} (${today.nakshatraNameOr})",
                        accent = PanjikaTerracotta,
                        modifier = Modifier.weight(1f)
                    )
                    PanjikaCompactMetric(
                        label = if (isOdia) "ସୂର୍ଯ୍ୟୋଦୟ / ଅସ୍ତ" else "Balasore Sun",
                        value = "${today.sunriseTime} – ${today.sunsetTime}",
                        accent = PanjikaSaffron,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PanjikaCompactMetric(
                        label = if (isOdia) "ଅମୃତ ବେଳା (ଶୁଭ)" else "Amrita Bela",
                        value = today.amritaBela,
                        accent = PanjikaEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    PanjikaCompactMetric(
                        label = if (isOdia) "ରାହୁ କାଳ" else "Rahu Kala",
                        value = today.rahuKala,
                        accent = PanjikaVermilion,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PanjikaCompactMetric(
                        label = "English Calendar",
                        value = "${todayEnglish.monthName.take(3)} ${todayEnglish.dayOfMonth}, ${todayEnglish.year} • W${todayEnglish.isoWeekNumber}",
                        accent = Color(0xFF1D4ED8),
                        modifier = Modifier.weight(1f)
                    )
                    PanjikaCompactMetric(
                        label = "हिन्दी पंचांग (संवत ${EnglishHindiCalendarAutoUpdateEngine.toHindiDigits(todayHindi.vikramSamvat)})",
                        value = "${todayHindi.hindiMaasHi} • ${todayHindi.tithiHi}",
                        accent = Color(0xFFEA580C),
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable(onClick = onOpenFullPanjikaHub)
                        .testTag("open_odia_calendar_panjika_hub_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = "Open Odia, English and Hindi Calendars",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isOdia) {
                                    "ଓଡ଼ିଆ, ଇଂରାଜୀ ଓ ହିନ୍ଦୀ କ୍ୟାଲେଣ୍ଡର ଏବଂ ପାଞ୍ଜି ଖୋଲନ୍ତୁ"
                                } else {
                                    "Open Odia, English & Hindi Calendars + Panjikas"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OdiaCalendarsAndPanjikasHub(
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA
    val syncState by OdiaCalendarPanjikaAutoUpdateEngine.state.collectAsStateWithLifecycle()
    val multiCalState by EnglishHindiCalendarAutoUpdateEngine.state.collectAsStateWithLifecycle()
    val activeCalendarTab = multiCalState.selectedCalendarTab

    val selectedEdition = syncState.selectedEdition
    val today = syncState.todayPanjika

    var displayYear by remember { mutableIntStateOf(today.year) }
    var displayMonth by remember { mutableIntStateOf(today.month) }
    var selectedDayOfMonth by remember { mutableIntStateOf(today.dayOfMonth) }
    var eventFilterIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        OdiaCalendarPanjikaAutoUpdateEngine.refreshNow(context, forceNetwork = false)
        EnglishHindiCalendarAutoUpdateEngine.refreshNow(context, forceNetwork = false)
    }

    val monthData: OdiaCalendarMonthData = remember(
        displayYear,
        displayMonth,
        selectedEdition,
        syncState.liveSolarDaysCached
    ) {
        OdiaCalendarPanjikaAutoUpdateEngine.buildMonthCalendar(displayYear, displayMonth, selectedEdition)
    }

    val selectedDay: OdiaPanjikaDay = remember(monthData, selectedDayOfMonth) {
        monthData.days.getOrNull((selectedDayOfMonth - 1).coerceIn(0, monthData.days.lastIndex))
            ?: monthData.days.first()
    }

    val lastSyncLabel = remember(syncState.lastAutoSyncedAtMs) {
        if (syncState.lastAutoSyncedAtMs <= 0L) {
            "Live IST Calibrated"
        } else {
            val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("Asia/Kolkata")
            }
            "Synced ${fmt.format(Date(syncState.lastAutoSyncedAtMs))} IST"
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("odia_calendars_panjikas_hub"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CalendarSystemSwitcherBar(
            selectedTab = activeCalendarTab,
            onSelectTab = { tab ->
                EnglishHindiCalendarAutoUpdateEngine.selectCalendarTab(context, tab)
            },
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        when (activeCalendarTab) {
            CalendarSystemTab.ENGLISH -> {
                EnglishCalendarAutoHub()
                return@Column
            }
            CalendarSystemTab.HINDI -> {
                HindiCalendarPanchangAutoHub()
                return@Column
            }
            CalendarSystemTab.ODIA -> Unit
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Auto-update active",
                            tint = PanjikaEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = if (isOdia) "ଅଟୋ-ଅପଡେଟ୍ ଓଡ଼ିଆ ପାଞ୍ଜି (ବାଲେଶ୍ୱର IST)" else "Auto-Updating Odia Panjika Engine",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Text(
                                text = "$lastSyncLabel • ${syncState.liveSolarDaysCached.coerceAtLeast(16)}d Solar Cache",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            scope.launch {
                                OdiaCalendarPanjikaAutoUpdateEngine.refreshNow(context, forceNetwork = true)
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("odia_panjika_refresh_btn")
                    ) {
                        if (syncState.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh Odia Panjika Solar & Lunar Data",
                                tint = PanjikaTerracotta
                            )
                        }
                    }
                }
            }

            Text(
                text = if (isOdia) "ଓଡ଼ିଆ ପାଞ୍ଜି ସଂସ୍କରଣ ବାଛନ୍ତୁ (୪ଟି ପ୍ରମୁଖ ପାଞ୍ଜି)" else "Select Odia Panjika Edition (4 Editions)",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OdiaPanjikaEdition.entries.forEach { edition ->
                    val isSelected = edition == selectedEdition
                    val containerColor by animateColorAsState(
                        targetValue = if (isSelected) PanjikaTerracotta else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        animationSpec = spring(),
                        label = "panjika_edition_bg"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                        animationSpec = spring(),
                        label = "panjika_edition_fg"
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = containerColor,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) PanjikaGold else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable {
                                OdiaCalendarPanjikaAutoUpdateEngine.selectEdition(context, edition)
                            }
                            .testTag("panjika_edition_${edition.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = if (isOdia) edition.titleOr else edition.titleEn,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = contentColor
                            )
                            Text(
                                text = if (isOdia) edition.titleEn else edition.titleOr,
                                fontSize = 10.sp,
                                color = contentColor.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            Text(
                text = "${selectedEdition.publisherOrigin} — ${if (isOdia) selectedEdition.calculationStyleOr else selectedEdition.calculationStyleEn}",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("odia_monthly_calendar_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.2.dp, PanjikaGold.copy(alpha = 0.4f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (displayMonth == 1) {
                                displayMonth = 12
                                displayYear -= 1
                            } else {
                                displayMonth -= 1
                            }
                            selectedDayOfMonth = 1
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("odia_cal_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous Month",
                            tint = PanjikaTerracotta
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "${monthData.gregorianMonthNameEn} ${monthData.year}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        Text(
                            text = if (isOdia) monthData.odiaSolarMonthsHeaderOr else monthData.odiaSolarMonthsHeaderEn,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = PanjikaTerracotta
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = {
                            if (displayMonth == 12) {
                                displayMonth = 1
                                displayYear += 1
                            } else {
                                displayMonth += 1
                            }
                            selectedDayOfMonth = 1
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("odia_cal_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next Month",
                            tint = PanjikaTerracotta
                        )
                    }
                }

                if (displayYear != today.year || displayMonth != today.month || selectedDayOfMonth != today.dayOfMonth) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PanjikaTerracotta.copy(alpha = 0.12f),
                            modifier = Modifier
                                .clickable {
                                    displayYear = today.year
                                    displayMonth = today.month
                                    selectedDayOfMonth = today.dayOfMonth
                                }
                                .testTag("odia_cal_jump_today")
                        ) {
                            Text(
                                text = if (isOdia) "ଆଜିକୁ ଫେରନ୍ତୁ" else "Jump to Today",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = PanjikaTerracotta,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                val weekdayHeaders = if (isOdia) {
                    listOf("ରବି", "ସୋମ", "ମଙ୍ଗଳ", "ବୁଧ", "ଗୁରୁ", "ଶୁକ୍ର", "ଶନି")
                } else {
                    listOf("Sun\nରବି", "Mon\nସୋମ", "Tue\nମଙ୍ଗଳ", "Wed\nବୁଧ", "Thu\nଗୁରୁ", "Fri\nଶୁକ୍ର", "Sat\nଶନି")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    weekdayHeaders.forEachIndexed { idx, label ->
                        Text(
                            text = label,
                            textAlign = TextAlign.Center,
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (idx == 0) PanjikaVermilion else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                val totalSlots = monthData.leadingBlankCells + monthData.days.size
                val rows = (totalSlots + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (c in 0 until 7) {
                                val slotIdx = r * 7 + c
                                val dayIdx = slotIdx - monthData.leadingBlankCells
                                val cellDay = monthData.days.getOrNull(dayIdx)
                                if (cellDay == null) {
                                    Spacer(modifier = Modifier.weight(1f).height(50.dp))
                                } else {
                                    val isSelected = cellDay.dayOfMonth == selectedDay.dayOfMonth
                                    val isTodayCell = cellDay.isoDate == today.isoDate
                                    OdiaCalendarDayCell(
                                        day = cellDay,
                                        isSelected = isSelected,
                                        isToday = isTodayCell,
                                        onClick = { selectedDayOfMonth = cellDay.dayOfMonth },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CalendarLegendDot(color = PanjikaVermilion, label = if (isOdia) "ପର୍ବ/ଛୁଟି" else "Festival/Holiday")
                    CalendarLegendDot(color = PanjikaGold, label = if (isOdia) "ପୂର୍ଣ୍ଣିମା/ସଂକ୍ରାନ୍ତି" else "Purnima/Sankranti")
                    CalendarLegendDot(color = Color(0xFF7C3AED), label = if (isOdia) "ଏକାଦଶୀ" else "Ekadashi")
                    CalendarLegendDot(color = PanjikaEmerald, label = if (isOdia) "ଶୁଭ ବିବାହ" else "Shubha Muhurta")
                }
            }
        }

        OdiaSelectedDayPanjikaCard(
            day = selectedDay,
            language = language,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        MonthlyOdiaEventsSection(
            monthData = monthData,
            language = language,
            selectedFilterIndex = eventFilterIndex,
            onSelectFilter = { eventFilterIndex = it },
            onSelectDay = { targetDay -> selectedDayOfMonth = targetDay },
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
private fun OdiaCalendarDayCell(
    day: OdiaPanjikaDay,
    isSelected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasMajorFestival = day.events.any { it.kind == OdiaEventKind.MAJOR_FESTIVAL }
    val bgColor = when {
        isSelected -> PanjikaTerracotta
        isToday -> PanjikaGold.copy(alpha = 0.22f)
        hasMajorFestival -> PanjikaVermilion.copy(alpha = 0.10f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }
    val borderColor = when {
        isSelected -> PanjikaGold
        isToday -> PanjikaTerracotta
        else -> Color.Transparent
    }
    val primaryTextColor = when {
        isSelected -> Color.White
        day.dayOfWeekIndex == 1 || hasMajorFestival -> PanjikaVermilion
        else -> MaterialTheme.colorScheme.onSurface
    }
    val secondaryTextColor = if (isSelected) Color(0xFFFED7AA) else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 50.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(
                width = if (borderColor != Color.Transparent) 1.5.dp else 0.dp,
                color = borderColor,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag("odia_cal_day_${day.dayOfMonth}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = day.dayOfMonth.toString(),
                fontSize = 13.sp,
                fontWeight = if (isSelected || isToday) FontWeight.Black else FontWeight.Bold,
                color = primaryTextColor
            )
            Text(
                text = day.odiaDayNumeral,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = secondaryTextColor
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasMajorFestival) {
                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) Color.White else PanjikaVermilion))
                }
                if (day.isPurnima || day.isSankranti) {
                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(PanjikaGold))
                }
                if (day.isAmavasya) {
                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) Color(0xFFCBD5E1) else Color(0xFF334155)))
                }
                if (day.isEkadashi) {
                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(Color(0xFF7C3AED)))
                }
                if (day.isShubhaBibahaDay) {
                    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) Color(0xFFA7F3D0) else PanjikaEmerald))
                }
            }
        }
    }
}

@Composable
private fun OdiaSelectedDayPanjikaCard(
    day: OdiaPanjikaDay,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val isOdia = language == AppLanguage.ODIA
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("odia_selected_day_panjika_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, PanjikaTerracotta.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${day.isoDate} • ${if (isOdia) day.weekdayOr else "${day.weekdayEn} (${day.weekdayOr})"}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = PanjikaTerracotta
                        )
                    )
                    Text(
                        text = "${day.solarMasaOr} ${OdiaCalendarPanjikaAutoUpdateEngine.toOdiaDigits(day.solarDayNumber)} • ${OdiaCalendarPanjikaAutoUpdateEngine.toOdiaDigits(day.odiaSalYear)} ସାଲ",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    Text(
                        text = "${day.pakshaOr} ${day.tithiNameOr} (${day.pakshaEn} ${day.tithiNameEn} • ${day.tithiProgressPercent}%)",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.5.sp
                        )
                    )
                }

                LunarPhaseRingBadge(
                    tithiNumber = day.tithiNumber,
                    progressPercent = day.tithiProgressPercent,
                    sizeDp = 52
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PanjikaDetailRow(
                    label = if (isOdia) "ଓଡ଼ିଆ ସାଲ / ଶକାବ୍ଦ" else "Odia Sal / Saka",
                    value = "${OdiaCalendarPanjikaAutoUpdateEngine.toOdiaDigits(day.odiaSalYear)} ସାଲ (Sal ${day.odiaSalYear}) • Saka ${day.sakaYear}"
                )
                PanjikaDetailRow(
                    label = if (isOdia) "ସୌର / ଚାନ୍ଦ୍ର ମାସ" else "Solar / Lunar Masa",
                    value = "${day.solarMasaOr} (${day.solarMasaEn}) / ${day.lunarMasaOr}"
                )
                PanjikaDetailRow(
                    label = if (isOdia) "ନକ୍ଷତ୍ର (Nakshatra)" else "Nakshatra",
                    value = "${day.nakshatraNameOr} (${day.nakshatraNameEn})"
                )
                PanjikaDetailRow(
                    label = if (isOdia) "ଯୋଗ ଓ କରଣ" else "Yoga & Karana",
                    value = "${day.yogaNameOr} (${day.yogaNameEn}) • ${day.karanaNameOr}"
                )
                PanjikaDetailRow(
                    label = if (isOdia) "ଚନ୍ଦ୍ର ରାଶି / ଚନ୍ଦ୍ରାଷ୍ଟମ" else "Chandra Rasi / Caution",
                    value = "${day.chandraRasiOr} (${day.chandraRasiEn}) • ⚠ ${day.chandrashtamaOr}"
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFFBEB),
                    border = BorderStroke(1.dp, PanjikaGold.copy(alpha = 0.5f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.WbSunny, contentDescription = "Sunrise", tint = PanjikaSaffron, modifier = Modifier.size(16.dp))
                        Column {
                            Text(
                                text = if (isOdia) "ସୂର୍ଯ୍ୟୋଦୟ" else "Surya Udaya",
                                fontSize = 10.sp,
                                color = Color(0xFF92400E)
                            )
                            Text(
                                text = day.sunriseTime,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF78350F)
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFF7ED),
                    border = BorderStroke(1.dp, PanjikaTerracotta.copy(alpha = 0.4f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.WbTwilight, contentDescription = "Sunset", tint = PanjikaTerracotta, modifier = Modifier.size(16.dp))
                        Column {
                            Text(
                                text = if (isOdia) "ସୂର୍ଯ୍ୟାସ୍ତ" else "Surya Asta",
                                fontSize = 10.sp,
                                color = Color(0xFF9A3412)
                            )
                            Text(
                                text = day.sunsetTime,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF7C2D12)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFECFDF5),
                    border = BorderStroke(1.dp, Color(0xFF6EE7B7)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = PanjikaEmerald, modifier = Modifier.size(14.dp))
                            Text(
                                text = if (isOdia) "ଶୁଭ ସମୟ" else "Shubha Bela",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PanjikaEmerald
                            )
                        }
                        Text(text = "Amrita: ${day.amritaBela}", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF065F46))
                        Text(text = "Mahendra: ${day.mahendraBela}", fontSize = 10.5.sp, color = Color(0xFF065F46))
                        Text(text = "Abhijit: ${day.abhijitMuhurta}", fontSize = 10.5.sp, color = Color(0xFF065F46))
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = PanjikaVermilion, modifier = Modifier.size(14.dp))
                            Text(
                                text = if (isOdia) "ଅଶୁଭ ସମୟ" else "Ashubha Bela",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PanjikaVermilion
                            )
                        }
                        Text(text = "Rahu: ${day.rahuKala}", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF991B1B))
                        Text(text = "Kala: ${day.kalaBela}", fontSize = 10.5.sp, color = Color(0xFF991B1B))
                        Text(text = "Bara: ${day.baraBela}", fontSize = 10.5.sp, color = Color(0xFF991B1B))
                    }
                }
            }

            if (day.events.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isOdia) "ଆଜିର ପର୍ବପର୍ବାଣି ଓ ମୁହୂର୍ତ୍ତ" else "Observances & Muhurtas on ${day.isoDate}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    day.events.forEach { ev ->
                        OdiaEventHighlightRow(event = ev, isOdia = isOdia)
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyOdiaEventsSection(
    monthData: OdiaCalendarMonthData,
    language: AppLanguage,
    selectedFilterIndex: Int,
    onSelectFilter: (Int) -> Unit,
    onSelectDay: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isOdia = language == AppLanguage.ODIA
    val filterLabels = if (isOdia) {
        listOf("ସମସ୍ତ", "ପର୍ବପର୍ବାଣି", "ଏକାଦଶୀ/ସଂକ୍ରାନ୍ତି", "ଶୁଭ ବିବାହ/ମୁହୂର୍ତ୍ତ")
    } else {
        listOf("All", "Festivals", "Ekadashi & Sankranti", "Shubha Muhurta")
    }

    val filteredEntries = remember(monthData, selectedFilterIndex) {
        monthData.days.flatMap { d ->
            d.events.map { ev -> d to ev }
        }.filter { (_, ev) ->
            when (selectedFilterIndex) {
                1 -> ev.kind == OdiaEventKind.MAJOR_FESTIVAL
                2 -> ev.kind == OdiaEventKind.EKADASHI || ev.kind == OdiaEventKind.SANKRANTI || ev.kind == OdiaEventKind.PURNIMA_AMAVASYA
                3 -> ev.kind == OdiaEventKind.SHUBHA_MUHURTA
                else -> true
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (isOdia) {
                "${monthData.gregorianMonthNameEn} ${monthData.year} — ପର୍ବ, ଏକାଦଶୀ ଓ ବିବାହ ମୁହୂର୍ତ୍ତ"
            } else {
                "${monthData.gregorianMonthNameEn} ${monthData.year} Festivals, Ekadashi & Muhurtas"
            },
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filterLabels.forEachIndexed { idx, label ->
                val active = idx == selectedFilterIndex
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) PanjikaTerracotta else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clickable { onSelectFilter(idx) }
                        .testTag("odia_cal_filter_$idx")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (filteredEntries.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Event, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = if (isOdia) "ଏହି ମାସରେ ଏହି ବିଭାଗରେ କୌଣସି ପ୍ରମୁଖ ତାରିଖ ନାହିଁ । ଅନ୍ୟ ମାସ ଦେଖନ୍ତୁ ।"
                        else "No matching dates in this month. Try switching months or filters.",
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filteredEntries.forEach { (day, event) ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectDay(day.dayOfMonth) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = when (event.kind) {
                                    OdiaEventKind.MAJOR_FESTIVAL -> PanjikaVermilion.copy(alpha = 0.12f)
                                    OdiaEventKind.EKADASHI -> Color(0xFF7C3AED).copy(alpha = 0.12f)
                                    OdiaEventKind.SANKRANTI, OdiaEventKind.PURNIMA_AMAVASYA -> PanjikaGold.copy(alpha = 0.18f)
                                    OdiaEventKind.SHUBHA_MUHURTA -> PanjikaEmerald.copy(alpha = 0.14f)
                                },
                                modifier = Modifier.width(54.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = day.dayOfMonth.toString(),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = day.odiaDayNumeral,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PanjikaTerracotta
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isOdia) event.titleOr else "${event.titleEn} (${event.titleOr})",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                                Text(
                                    text = if (isOdia) event.detailOr else event.detailEn,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LunarPhaseRingBadge(
    tithiNumber: Int,
    progressPercent: Int,
    sizeDp: Int
) {
    val illumination = if (tithiNumber <= 15) tithiNumber / 15f else (30 - tithiNumber) / 15f
    Box(
        modifier = Modifier.size(sizeDp.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(sizeDp.dp)) {
            val strokeW = size.minDimension * 0.11f
            val inset = strokeW / 2f
            drawArc(
                color = Color.White.copy(alpha = 0.22f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - strokeW, size.height - strokeW),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
            drawArc(
                color = PanjikaGold,
                startAngle = -90f,
                sweepAngle = (illumination.coerceIn(0.08f, 1f)) * 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - strokeW, size.height - strokeW),
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
            drawCircle(
                color = Color(0xFFFEF3C7).copy(alpha = (0.25f + 0.7f * illumination).coerceIn(0.25f, 0.95f)),
                radius = size.minDimension * 0.28f
            )
        }
        Text(
            text = "${progressPercent}%",
            fontSize = 9.sp,
            fontWeight = FontWeight.Black,
            color = Color(0xFF451A03)
        )
    }
}

@Composable
private fun PanjikaCompactMetric(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PanjikaDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.58f)
        )
    }
}

@Composable
private fun CalendarLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(
            text = label,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun OdiaEventHighlightRow(event: OdiaCalendarEvent, isOdia: Boolean) {
    val accent = when (event.kind) {
        OdiaEventKind.MAJOR_FESTIVAL -> PanjikaVermilion
        OdiaEventKind.EKADASHI -> Color(0xFF7C3AED)
        OdiaEventKind.SANKRANTI, OdiaEventKind.PURNIMA_AMAVASYA -> PanjikaSaffron
        OdiaEventKind.SHUBHA_MUHURTA -> PanjikaEmerald
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = if (isOdia) event.titleOr else "${event.titleEn} • ${event.titleOr}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = if (isOdia) event.detailOr else event.detailEn,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
