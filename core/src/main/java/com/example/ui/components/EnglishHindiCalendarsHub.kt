package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.NightsStay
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.sync.CalendarSystemTab
import com.example.data.sync.EnglishCalendarDay
import com.example.data.sync.EnglishCalendarEvent
import com.example.data.sync.EnglishCalendarMonthData
import com.example.data.sync.EnglishHindiCalendarAutoUpdateEngine
import com.example.data.sync.EnglishHolidayKind
import com.example.data.sync.HindiCalendarEvent
import com.example.data.sync.HindiCalendarMonthData
import com.example.data.sync.HindiEventKind
import com.example.data.sync.HindiPanchangDay
import com.example.data.sync.HindiPanchangEdition
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val EnglishIndigo = Color(0xFF1D4ED8)
private val EnglishSky = Color(0xFF0284C7)
private val EnglishCrimson = Color(0xFFDC2626)
private val EnglishEmerald = Color(0xFF059669)
private val EnglishAmber = Color(0xFFD97706)

private val HindiSaffron = Color(0xFFEA580C)
private val HindiMaroon = Color(0xFF9F1239)
private val HindiGold = Color(0xFFF59E0B)
private val HindiPurple = Color(0xFF7C3AED)
private val HindiEmerald = Color(0xFF047857)

@Composable
fun CalendarSystemSwitcherBar(
    selectedTab: CalendarSystemTab,
    onSelectTab: (CalendarSystemTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("calendar_system_switcher_bar"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CalendarSystemTab.entries.forEach { tab ->
            val isSelected = tab == selectedTab
            val activeBg = when (tab) {
                CalendarSystemTab.ODIA -> Color(0xFF9A3412)
                CalendarSystemTab.ENGLISH -> EnglishIndigo
                CalendarSystemTab.HINDI -> HindiSaffron
            }
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) activeBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                animationSpec = spring(),
                label = "cal_tab_bg"
            )
            val fgColor by animateColorAsState(
                targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                animationSpec = spring(),
                label = "cal_tab_fg"
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = bgColor,
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) activeBg else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 52.dp)
                    .clickable { onSelectTab(tab) }
                    .testTag("calendar_tab_${tab.id}")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = tab.labelEn,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = fgColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tab.labelNative,
                        fontSize = 9.5.sp,
                        color = fgColor.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun EnglishCalendarAutoHub(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val syncState by EnglishHindiCalendarAutoUpdateEngine.state.collectAsStateWithLifecycle()
    val today = syncState.todayEnglish

    var displayYear by remember { mutableIntStateOf(today.year) }
    var displayMonth by remember { mutableIntStateOf(today.month) }
    var selectedDayOfMonth by remember { mutableIntStateOf(today.dayOfMonth) }
    var holidayFilterIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        EnglishHindiCalendarAutoUpdateEngine.refreshNow(context, forceNetwork = false)
    }

    val monthData: EnglishCalendarMonthData = remember(
        displayYear,
        displayMonth,
        syncState.livePublicHolidaysCached
    ) {
        EnglishHindiCalendarAutoUpdateEngine.buildEnglishMonthCalendar(displayYear, displayMonth)
    }

    val selectedDay: EnglishCalendarDay = remember(monthData, selectedDayOfMonth) {
        monthData.days.getOrNull((selectedDayOfMonth - 1).coerceIn(0, monthData.days.lastIndex))
            ?: monthData.days.first()
    }

    val lastSyncLabel = remember(syncState.lastAutoSyncedAtMs) {
        if (syncState.lastAutoSyncedAtMs <= 0L) {
            "Auto-Sync Active • IST"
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
            .testTag("english_calendar_auto_hub"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Auto-sync banner
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = EnglishIndigo.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, EnglishIndigo.copy(alpha = 0.30f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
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
                        contentDescription = "English calendar auto-update active",
                        tint = EnglishEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Auto-Updating English Calendar (India & Odisha)",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        Text(
                            text = "$lastSyncLabel • Public & Bank Holidays + Moon Phases",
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
                            EnglishHindiCalendarAutoUpdateEngine.refreshNow(context, forceNetwork = true)
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("english_calendar_refresh_btn")
                ) {
                    if (syncState.isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh English Holidays & Calendar",
                            tint = EnglishIndigo
                        )
                    }
                }
            }
        }

        // Interactive English Monthly Grid Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("english_monthly_calendar_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.2.dp, EnglishIndigo.copy(alpha = 0.32f)),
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
                            .testTag("english_cal_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous English Month",
                            tint = EnglishIndigo
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "${monthData.monthName} ${monthData.year}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        Text(
                            text = "${monthData.quarterLabel} • Gregorian Calendar (IST)",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = EnglishIndigo
                            )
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
                            .testTag("english_cal_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next English Month",
                            tint = EnglishIndigo
                        )
                    }
                }

                if (displayYear != today.year || displayMonth != today.month || selectedDayOfMonth != today.dayOfMonth) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = EnglishIndigo.copy(alpha = 0.12f),
                            modifier = Modifier
                                .clickable {
                                    displayYear = today.year
                                    displayMonth = today.month
                                    selectedDayOfMonth = today.dayOfMonth
                                }
                                .testTag("english_cal_jump_today")
                        ) {
                            Text(
                                text = "Jump to Today",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = EnglishIndigo,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                val headers = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    headers.forEachIndexed { idx, label ->
                        Text(
                            text = label,
                            textAlign = TextAlign.Center,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (idx == 0) EnglishCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                val totalSlots = monthData.leadingBlankCells + monthData.days.size
                val rows = (totalSlots + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (c in 0 until 7) {
                                val dayIdx = r * 7 + c - monthData.leadingBlankCells
                                val cellDay = monthData.days.getOrNull(dayIdx)
                                if (cellDay == null) {
                                    Spacer(modifier = Modifier.weight(1f).height(48.dp))
                                } else {
                                    val isSelected = cellDay.dayOfMonth == selectedDay.dayOfMonth
                                    val isToday = cellDay.isoDate == today.isoDate
                                    EnglishDayCell(
                                        day = cellDay,
                                        isSelected = isSelected,
                                        isToday = isToday,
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
                    EngHindiLegendDot(EnglishCrimson, "National Holiday")
                    EngHindiLegendDot(EnglishSky, "Bank / State Holiday")
                    EngHindiLegendDot(EnglishEmerald, "Observance")
                    EngHindiLegendDot(EnglishAmber, "Equinox / Solstice")
                }
            }
        }

        // Selected English Day Inspector Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("english_selected_day_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.2.dp, EnglishIndigo.copy(alpha = 0.28f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${selectedDay.weekdayName} • Week ${selectedDay.isoWeekNumber} (Q${selectedDay.quarter})",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = EnglishIndigo
                            )
                        )
                        Text(
                            text = "${selectedDay.monthName} ${selectedDay.dayOfMonth}, ${selectedDay.year}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        Text(
                            text = "Day ${selectedDay.dayOfYear} of ${if (selectedDay.isLeapYear) 366 else 365} • ${selectedDay.daysRemainingInYear} days left",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selectedDay.isPublicHoliday) EnglishCrimson.copy(alpha = 0.12f) else EnglishIndigo.copy(alpha = 0.10f)
                    ) {
                        Text(
                            text = if (selectedDay.isPublicHoliday) "HOLIDAY" else "WORKDAY",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (selectedDay.isPublicHoliday) EnglishCrimson else EnglishIndigo,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InfoMiniBox(
                        icon = Icons.Filled.WbSunny,
                        tint = EnglishAmber,
                        label = "Balasore Sunrise",
                        value = selectedDay.sunriseTime,
                        modifier = Modifier.weight(1f)
                    )
                    InfoMiniBox(
                        icon = Icons.Filled.WbTwilight,
                        tint = HindiSaffron,
                        label = "Balasore Sunset",
                        value = selectedDay.sunsetTime,
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NightsStay,
                            contentDescription = "Moon phase",
                            tint = EnglishIndigo,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Moon Phase: ${selectedDay.moonPhaseLabel} (${selectedDay.moonIlluminationPercent}% illuminated)",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }

                if (selectedDay.events.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Holidays & Observances on ${selectedDay.monthName} ${selectedDay.dayOfMonth}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = EnglishIndigo
                            )
                        )
                        selectedDay.events.forEach { ev ->
                            EnglishEventBadgeRow(ev)
                        }
                    }
                }
            }
        }

        // Filterable Monthly English Holidays List
        val monthEvents = remember(monthData, holidayFilterIndex) {
            monthData.days.flatMap { d -> d.events.map { ev -> d to ev } }
                .filter { (_, ev) ->
                    when (holidayFilterIndex) {
                        1 -> ev.kind == EnglishHolidayKind.NATIONAL_PUBLIC
                        2 -> ev.kind == EnglishHolidayKind.BANK_STATE
                        3 -> ev.kind == EnglishHolidayKind.OBSERVANCE || ev.kind == EnglishHolidayKind.SEASONAL
                        else -> true
                    }
                }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "${monthData.monthName} ${monthData.year} Holidays & Observances (${monthEvents.size})",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            )
            val filterLabels = listOf("All", "National", "Bank & State", "Observances")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filterLabels.forEachIndexed { idx, label ->
                    val active = idx == holidayFilterIndex
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) EnglishIndigo else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .clickable { holidayFilterIndex = idx }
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

            if (monthEvents.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No matching holidays in this filter for ${monthData.monthName} ${monthData.year}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                monthEvents.forEach { (d, ev) ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedDayOfMonth = d.dayOfMonth }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EnglishIndigo.copy(alpha = 0.12f)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = d.dayOfMonth.toString(),
                                        fontWeight = FontWeight.Black,
                                        fontSize = 15.sp,
                                        color = EnglishIndigo
                                    )
                                    Text(
                                        text = d.shortWeekday,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EnglishIndigo
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ev.title,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                                Text(
                                    text = ev.detail,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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
private fun EnglishDayCell(
    day: EnglishCalendarDay,
    isSelected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasNational = day.events.any { it.kind == EnglishHolidayKind.NATIONAL_PUBLIC }
    val hasBank = day.events.any { it.kind == EnglishHolidayKind.BANK_STATE }
    val hasObs = day.events.any { it.kind == EnglishHolidayKind.OBSERVANCE }
    val hasSeason = day.events.any { it.kind == EnglishHolidayKind.SEASONAL }

    val bg = when {
        isSelected -> EnglishIndigo
        isToday -> EnglishSky.copy(alpha = 0.22f)
        hasNational -> EnglishCrimson.copy(alpha = 0.10f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }
    val border = when {
        isSelected -> EnglishSky
        isToday -> EnglishIndigo
        else -> Color.Transparent
    }
    val fg = when {
        isSelected -> Color.White
        day.dayOfWeekIndex == 1 || hasNational -> EnglishCrimson
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(if (border != Color.Transparent) 1.5.dp else 0.dp, border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("english_cal_day_${day.dayOfMonth}"),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = day.dayOfMonth.toString(),
                fontSize = 13.sp,
                fontWeight = if (isSelected || isToday) FontWeight.Black else FontWeight.Bold,
                color = fg
            )
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (hasNational) Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) Color.White else EnglishCrimson))
                if (hasBank) Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) Color(0xFFBAE6FD) else EnglishSky))
                if (hasObs) Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) Color(0xFFA7F3D0) else EnglishEmerald))
                if (hasSeason) Box(Modifier.size(5.dp).clip(CircleShape).background(EnglishAmber))
            }
        }
    }
}

@Composable
private fun EnglishEventBadgeRow(ev: EnglishCalendarEvent) {
    val accent = when (ev.kind) {
        EnglishHolidayKind.NATIONAL_PUBLIC -> EnglishCrimson
        EnglishHolidayKind.BANK_STATE -> EnglishSky
        EnglishHolidayKind.OBSERVANCE -> EnglishEmerald
        EnglishHolidayKind.SEASONAL -> EnglishAmber
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.Event, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Column {
                Text(
                    text = ev.title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = ev.detail,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// =============================================================================
// HINDI CALENDAR & VIKRAM SAMVAT PANCHANG HUB
// =============================================================================

@Composable
fun HindiCalendarPanchangAutoHub(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val syncState by EnglishHindiCalendarAutoUpdateEngine.state.collectAsStateWithLifecycle()
    val edition = syncState.selectedHindiEdition
    val today = syncState.todayHindi

    var displayYear by remember { mutableIntStateOf(today.year) }
    var displayMonth by remember { mutableIntStateOf(today.month) }
    var selectedDayOfMonth by remember { mutableIntStateOf(today.dayOfMonth) }
    var eventFilterIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        EnglishHindiCalendarAutoUpdateEngine.refreshNow(context, forceNetwork = false)
    }

    val monthData: HindiCalendarMonthData = remember(displayYear, displayMonth, edition) {
        EnglishHindiCalendarAutoUpdateEngine.buildHindiMonthCalendar(displayYear, displayMonth, edition)
    }

    val selectedDay: HindiPanchangDay = remember(monthData, selectedDayOfMonth) {
        monthData.days.getOrNull((selectedDayOfMonth - 1).coerceIn(0, monthData.days.lastIndex))
            ?: monthData.days.first()
    }

    val lastSyncLabel = remember(syncState.lastAutoSyncedAtMs) {
        if (syncState.lastAutoSyncedAtMs <= 0L) {
            "Auto-Updated • IST"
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
            .testTag("hindi_calendar_panchang_auto_hub"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Auto-sync banner + Hindi Panchang Edition switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = HindiSaffron.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, HindiSaffron.copy(alpha = 0.30f)),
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
                            contentDescription = "Hindi Panchang auto-update active",
                            tint = HindiEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "स्वतः अपडेट हिन्दी पंचांग (विक्रम संवत ${EnglishHindiCalendarAutoUpdateEngine.toHindiDigits(today.vikramSamvat)})",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Text(
                                text = "$lastSyncLabel • Drik Vikram Samvat + Vrat-Tyohar",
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
                                EnglishHindiCalendarAutoUpdateEngine.refreshNow(context, forceNetwork = true)
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("hindi_panchang_refresh_btn")
                    ) {
                        if (syncState.isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh Hindi Panchang",
                                tint = HindiSaffron
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HindiPanchangEdition.entries.forEach { ed ->
                    val isSelected = ed == edition
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) HindiSaffron else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) HindiGold else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 52.dp)
                            .clickable { EnglishHindiCalendarAutoUpdateEngine.selectHindiEdition(context, ed) }
                            .testTag("hindi_edition_${ed.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = ed.titleHi,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = ed.titleEn,
                                fontSize = 9.5.sp,
                                color = if (isSelected) Color(0xFFFFEDD5) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Interactive Hindi Monthly Grid Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("hindi_monthly_calendar_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.2.dp, HindiSaffron.copy(alpha = 0.38f)),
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
                            .testTag("hindi_cal_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous Hindi Month",
                            tint = HindiSaffron
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${monthData.gregorianMonthNameEn} ${monthData.year}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        Text(
                            text = monthData.hindiMaasHeaderHi,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = HindiSaffron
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
                            .testTag("hindi_cal_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next Hindi Month",
                            tint = HindiSaffron
                        )
                    }
                }

                if (displayYear != today.year || displayMonth != today.month || selectedDayOfMonth != today.dayOfMonth) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = HindiSaffron.copy(alpha = 0.12f),
                            modifier = Modifier
                                .clickable {
                                    displayYear = today.year
                                    displayMonth = today.month
                                    selectedDayOfMonth = today.dayOfMonth
                                }
                                .testTag("hindi_cal_jump_today")
                        ) {
                            Text(
                                text = "आज पर लौटें (Today)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = HindiSaffron,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                val weekdayHeaders = listOf("रवि", "सोम", "मंगल", "बुध", "गुरु", "शुक्र", "शनि")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    weekdayHeaders.forEachIndexed { idx, label ->
                        Text(
                            text = label,
                            textAlign = TextAlign.Center,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (idx == 0) HindiMaroon else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                val totalSlots = monthData.leadingBlankCells + monthData.days.size
                val rows = (totalSlots + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (c in 0 until 7) {
                                val dayIdx = r * 7 + c - monthData.leadingBlankCells
                                val cellDay = monthData.days.getOrNull(dayIdx)
                                if (cellDay == null) {
                                    Spacer(modifier = Modifier.weight(1f).height(50.dp))
                                } else {
                                    val isSelected = cellDay.dayOfMonth == selectedDay.dayOfMonth
                                    val isToday = cellDay.isoDate == today.isoDate
                                    HindiDayCell(
                                        day = cellDay,
                                        isSelected = isSelected,
                                        isToday = isToday,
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
                    EngHindiLegendDot(HindiMaroon, "त्योहार (Festival)")
                    EngHindiLegendDot(HindiPurple, "एकादशी/व्रत")
                    EngHindiLegendDot(HindiGold, "पूर्णिमा/अमावस्या")
                    EngHindiLegendDot(HindiEmerald, "शुभ विवाह")
                }
            }
        }

        // Selected Hindi Day Panchang Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("hindi_selected_day_panchang_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.2.dp, HindiSaffron.copy(alpha = 0.35f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${selectedDay.isoDate} • ${selectedDay.weekdayHi} (${selectedDay.weekdayEn})",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = HindiSaffron
                    )
                )
                Text(
                    text = "${selectedDay.hindiMaasHi} ${selectedDay.pakshaHi} ${selectedDay.tithiHi}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
                Text(
                    text = "${selectedDay.hindiMaasEn} ${selectedDay.pakshaEn} ${selectedDay.tithiEn} • विक्रम संवत ${EnglishHindiCalendarAutoUpdateEngine.toHindiDigits(selectedDay.vikramSamvat)} (${selectedDay.vikramSamvat})",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                HindiDetailLine("नक्षत्र (Nakshatra)", "${selectedDay.nakshatraHi} (${selectedDay.nakshatraEn})")
                HindiDetailLine("योग व करण (Yoga/Karana)", "${selectedDay.yogaHi} • ${selectedDay.karanaHi}")
                HindiDetailLine("चंद्र राशि व ऋतु", "${selectedDay.chandraRasiHi} (${selectedDay.chandraRasiEn}) • ${selectedDay.rituHi}")
                HindiDetailLine("सूर्योदय / सूर्यास्त", "${selectedDay.sunriseTime} – ${selectedDay.sunsetTime}")

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFECFDF5),
                        border = BorderStroke(1.dp, Color(0xFF6EE7B7)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = HindiEmerald, modifier = Modifier.size(14.dp))
                                Text("शुभ मुहूर्त", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = HindiEmerald)
                            }
                            Text("ब्रह्म: ${selectedDay.brahmaMuhurta}", fontSize = 10.sp, color = Color(0xFF065F46))
                            Text("अभिजीत: ${selectedDay.abhijitMuhurta}", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF065F46))
                            Text("अमृत: ${selectedDay.amritKaal}", fontSize = 10.sp, color = Color(0xFF065F46))
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFEF2F2),
                        border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.Schedule, contentDescription = null, tint = HindiMaroon, modifier = Modifier.size(14.dp))
                                Text("अशुभ समय", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = HindiMaroon)
                            }
                            Text("राहु काल: ${selectedDay.rahuKaal}", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF991B1B))
                            Text("यमगण्ड: ${selectedDay.yamagandaKaal}", fontSize = 10.sp, color = Color(0xFF991B1B))
                            Text("गुलिक: ${selectedDay.gulikaKaal}", fontSize = 10.sp, color = Color(0xFF991B1B))
                        }
                    }
                }

                if (selectedDay.events.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "आज के व्रत, त्योहार व मुहूर्त",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = HindiSaffron
                            )
                        )
                        selectedDay.events.forEach { ev ->
                            HindiEventBadgeRow(ev)
                        }
                    }
                }
            }
        }

        // Filterable Monthly Hindi Festivals & Vrats List
        val monthEvents = remember(monthData, eventFilterIndex) {
            monthData.days.flatMap { d -> d.events.map { ev -> d to ev } }
                .filter { (_, ev) ->
                    when (eventFilterIndex) {
                        1 -> ev.kind == HindiEventKind.MAJOR_FESTIVAL
                        2 -> ev.kind == HindiEventKind.VRAT_EKADASHI
                        3 -> ev.kind == HindiEventKind.SHUBH_MUHURTA
                        else -> true
                    }
                }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "मासिक हिन्दी व्रत, त्योहार व मुहूर्त (${monthEvents.size})",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            )
            val filters = listOf("सभी (All)", "त्योहार", "व्रत/एकादशी", "शुभ मुहूर्त")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filters.forEachIndexed { idx, label ->
                    val active = idx == eventFilterIndex
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) HindiSaffron else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .clickable { eventFilterIndex = idx }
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

            monthEvents.forEach { (d, ev) ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedDayOfMonth = d.dayOfMonth }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = HindiSaffron.copy(alpha = 0.12f)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = d.dayOfMonth.toString(),
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp,
                                    color = HindiSaffron
                                )
                                Text(
                                    text = d.hindiDayNumeral,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HindiMaroon
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${ev.titleHi} (${ev.titleEn})",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Text(
                                text = ev.detailHi,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HindiDayCell(
    day: HindiPanchangDay,
    isSelected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasFestival = day.events.any { it.kind == HindiEventKind.MAJOR_FESTIVAL }
    val bg = when {
        isSelected -> HindiSaffron
        isToday -> HindiGold.copy(alpha = 0.22f)
        hasFestival -> HindiMaroon.copy(alpha = 0.10f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }
    val border = when {
        isSelected -> HindiGold
        isToday -> HindiSaffron
        else -> Color.Transparent
    }
    val fg = when {
        isSelected -> Color.White
        day.dayOfWeekIndex == 1 || hasFestival -> HindiMaroon
        else -> MaterialTheme.colorScheme.onSurface
    }
    val subFg = if (isSelected) Color(0xFFFFEDD5) else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 50.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(if (border != Color.Transparent) 1.5.dp else 0.dp, border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("hindi_cal_day_${day.dayOfMonth}"),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = day.dayOfMonth.toString(),
                fontSize = 13.sp,
                fontWeight = if (isSelected || isToday) FontWeight.Black else FontWeight.Bold,
                color = fg
            )
            Text(
                text = day.hindiDayNumeral,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = subFg
            )
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (hasFestival) Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) Color.White else HindiMaroon))
                if (day.isEkadashi || day.isPradosh) Box(Modifier.size(5.dp).clip(CircleShape).background(HindiPurple))
                if (day.isPurnima || day.isAmavasya) Box(Modifier.size(5.dp).clip(CircleShape).background(HindiGold))
                if (day.isShubhVivahDay) Box(Modifier.size(5.dp).clip(CircleShape).background(if (isSelected) Color(0xFFA7F3D0) else HindiEmerald))
            }
        }
    }
}

@Composable
private fun HindiDetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.44f)
        )
        Text(
            text = value,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.56f)
        )
    }
}

@Composable
private fun HindiEventBadgeRow(ev: HindiCalendarEvent) {
    val accent = when (ev.kind) {
        HindiEventKind.MAJOR_FESTIVAL -> HindiMaroon
        HindiEventKind.VRAT_EKADASHI -> HindiPurple
        HindiEventKind.PURNIMA_AMAVASYA -> HindiGold
        HindiEventKind.SHUBH_MUHURTA -> HindiEmerald
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.Event, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Column {
                Text(
                    text = "${ev.titleHi} (${ev.titleEn})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = ev.detailHi,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun InfoMiniBox(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp))
            Column {
                Text(text = label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text = value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun EngHindiLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(text = label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
