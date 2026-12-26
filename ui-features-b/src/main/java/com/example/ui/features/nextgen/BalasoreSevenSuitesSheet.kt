package com.example.ui.features.nextgen

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.Bloodtype
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TempleHindu
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppLanguage
import com.example.data.sync.BalasoreSevenSuitesAutoEngine
import com.example.data.sync.BalasoreSevenSuitesState
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark
import kotlinx.coroutines.launch

private data class SuiteTabMeta(
    val titleEn: String,
    val titleOd: String,
    val icon: ImageVector
)

private val SUITE_TABS = listOf(
    SuiteTabMeta("Mandi & Fish", "ମଣ୍ଡି ଓ ମାଛ", Icons.Default.Storefront),
    SuiteTabMeta("Beach Planner", "ବେଳାଭୂମି ଗାଇଡ୍", Icons.Default.BeachAccess),
    SuiteTabMeta("Power & Water", "ବିଜୁଳି ଓ ଜଳ", Icons.Default.Bolt),
    SuiteTabMeta("Jobs & FMU", "ଛାତ୍ର ଓ ଚାକିରି", Icons.Default.School),
    SuiteTabMeta("Blood & 24x7", "ରକ୍ତ ଓ ସେବା", Icons.Default.Bloodtype),
    SuiteTabMeta("Temples & Fest", "ମନ୍ଦିର ଓ ପର୍ବ", Icons.Default.TempleHindu),
    SuiteTabMeta("Auto Fares", "ଭଡ଼ା ହିସାବ", Icons.Default.DirectionsCar)
)

@Composable
fun BalasoreSevenSuitesSheet(
    language: AppLanguage,
    initialModuleIndex: Int = 0,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA
    val uiState by BalasoreSevenSuitesAutoEngine.state.collectAsStateWithLifecycle()
    var selectedTab by remember(initialModuleIndex) {
        mutableIntStateOf(initialModuleIndex.coerceIn(0, SUITE_TABS.lastIndex))
    }

    LaunchedEffect(Unit) {
        BalasoreSevenSuitesAutoEngine.scheduleAutoUpdates(context)
        BalasoreSevenSuitesAutoEngine.refreshAll(context, forceNetwork = true)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("balasore_seven_suites_sheet")
    ) {
        // Coastal Hero Header with Auto-Update Status & Manual Sync
        Surface(
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(OceanBlueDark, OceanBlue)
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isOdia) "ବାଲେଶ୍ୱର ଲାଇଭ୍ ସ୍ମାର୍ଟ ସୁଟ୍" else "Baleshwar Live Auto-Update Hub",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = uiState.lastUpdatedLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        BalasoreSevenSuitesAutoEngine.refreshAll(context, forceNetwork = true)
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("seven_suites_refresh_btn")
                            ) {
                                if (uiState.isSyncing) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Refresh live suites",
                                        tint = Color.White
                                    )
                                }
                            }
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("seven_suites_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close",
                                    tint = Color.White
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isOdia) "ସ୍ୱୟଂଚାଳିତ ଘଣ୍ଟାପ୍ରତି ଅପଡେଟ୍ (WorkManager + Room)" else "Hourly Background Auto-Updates (Room Offline)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = uiState.isAutoUpdateEnabled,
                            onCheckedChange = { enabled ->
                                BalasoreSevenSuitesAutoEngine.setAutoUpdateEnabled(context, enabled)
                            },
                            modifier = Modifier.testTag("seven_suites_auto_toggle")
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 7-Feature Pill Switcher
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            itemsIndexed(SUITE_TABS) { index, tab ->
                FilterChip(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    label = {
                        Text(
                            text = if (isOdia) tab.titleOd else tab.titleEn,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.titleEn,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("seven_suites_tab_$index")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Active Module Content
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(480.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            when (selectedTab) {
                0 -> mandiFishSection(uiState, isOdia)
                1 -> beachCompanionSection(uiState, isOdia) { itemId ->
                    BalasoreSevenSuitesAutoEngine.toggleBeachChecklist(context, itemId)
                }
                2 -> utilityOutageSection(uiState, isOdia) { outageId ->
                    BalasoreSevenSuitesAutoEngine.reportWardOutage(context, outageId)
                }
                3 -> studentJobsSection(uiState, isOdia) { itemId ->
                    BalasoreSevenSuitesAutoEngine.toggleOpportunityBookmark(context, itemId)
                }
                4 -> bloodAndServicesSection(uiState) { phone ->
                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                    runCatching { context.startActivity(dialIntent) }
                }
                5 -> templeAndFestivalSection(uiState, isOdia)
                6 -> commuteFareSection(uiState)
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.mandiFishSection(
    state: BalasoreSevenSuitesState,
    isOdia: Boolean
) {
    item {
        Text(
            text = if (isOdia) "ବଳରାମଗଡ଼ି ମାଛ ଓ ମୋତିଗଞ୍ଜ ମଣ୍ଡି ଦର" else "Balaramgadi Harbor & Motiganj Mandi Prices",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
    items(state.mandiFishPrices, key = { it.id }) { item ->
        val isUp = item.dailyChangePercent >= 0
        val trendColor = if (isUp) Color(0xFFB45309) else EmeraldGreen
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isOdia) item.nameOd else item.nameEn,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${item.marketHub} • ${item.qualityGrade}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "₹${item.pricePerKgInr}/kg",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = OceanBlue
                    )
                    Surface(shape = RoundedCornerShape(999.dp), color = trendColor.copy(alpha = 0.14f)) {
                        Text(
                            text = "${if (isUp) "+" else ""}${item.dailyChangePercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = trendColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.beachCompanionSection(
    state: BalasoreSevenSuitesState,
    isOdia: Boolean,
    onToggleCheck: (String) -> Unit
) {
    val beach = state.beachCompanion
    item {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isOdia) "ଚାନ୍ଦିପୁର ଓ ତାଳସାରୀ ନିରାପଦ ବେଳାଭୂମି" else "Chandipur & Talasari Safe-Beach Planner",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricPill("UV Index", "${beach.uvIndex}", Modifier.weight(1f))
                    MetricPill("Wind", "${beach.windSpeedKmh} km/h", Modifier.weight(1f))
                    MetricPill("Temp", "${beach.temperatureC}°C", Modifier.weight(1f))
                }
                Text(
                    text = "${beach.uvRiskLabel}\n${beach.ripCurrentRisk}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = OceanBlue
                )
                Text(
                    text = "Golden Hour AM: ${beach.goldenHourMorning}\nGolden Hour PM: ${beach.goldenHourEvening}",
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    text = beach.redCrabSeasonNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
    items(beach.checklist, key = { it.id }) { checkItem ->
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleCheck(checkItem.id) }
                .testTag("beach_check_${checkItem.id}")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = checkItem.isChecked, onCheckedChange = { onToggleCheck(checkItem.id) })
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isOdia) checkItem.labelOd else checkItem.labelEn,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (checkItem.isChecked) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.utilityOutageSection(
    state: BalasoreSevenSuitesState,
    isOdia: Boolean,
    onReportOutage: (String) -> Unit
) {
    item {
        Text(
            text = if (isOdia) "TPNODL ବିଜୁଳି ଓ BMC ପାନୀୟ ଜଳ ସୂଚନା" else "TPNODL Power & BMC Water Ward Tracker",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
    items(state.utilityOutages, key = { it.id }) { notice ->
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${notice.utilityType} • ${notice.wardName}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(shape = RoundedCornerShape(999.dp), color = OceanBlue.copy(alpha = 0.14f)) {
                        Text(
                            text = notice.statusBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = OceanBlue,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(text = "Window: ${notice.scheduleWindow}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text(text = notice.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${notice.crowdReports} citizen reports in ward",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { onReportOutage(notice.id) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("report_outage_${notice.id}")
                    ) {
                        Text(text = if (isOdia) "ବିଜୁଳି/ଜଳ ରିପୋର୍ଟ" else "Report Outage")
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.studentJobsSection(
    state: BalasoreSevenSuitesState,
    isOdia: Boolean,
    onToggleBookmark: (String) -> Unit
) {
    item {
        Text(
            text = if (isOdia) "FM ବିଶ୍ୱବିଦ୍ୟାଳୟ, ବୃତ୍ତି ଓ ଜିଲ୍ଲା ନିଯୁକ୍ତି" else "FM University, Scholarships & District Recruitments",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
    items(state.studentOpportunities, key = { it.id }) { opp ->
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = opp.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text(text = opp.organization, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "${opp.category} • ${opp.deadlineLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = OceanBlue,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = { onToggleBookmark(opp.id) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("bookmark_opp_${opp.id}")
                ) {
                    Icon(
                        imageVector = if (opp.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Bookmark notice",
                        tint = OceanBlue
                    )
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.bloodAndServicesSection(
    state: BalasoreSevenSuitesState,
    onDial: (String) -> Unit
) {
    item {
        Text(
            text = "DHH Balasore & FM MCH Blood Availability",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
    item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.bloodAvailability, key = { it.bloodGroup }) { b ->
                val isLow = b.unitsAvailable <= 4
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isLow) Color(0xFFFEE2E2) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, if (isLow) Color(0xFFDC2626) else EmeraldGreen.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = b.bloodGroup,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isLow) Color(0xFFB91C1C) else OceanBlueDark
                        )
                        Text(
                            text = "${b.unitsAvailable} units",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
    item {
        Text(
            text = "Verified 24x7 Local & Emergency Services",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
    items(state.verifiedServices, key = { it.id }) { srv ->
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(text = srv.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = srv.verifiedBadge,
                            tint = EmeraldGreen,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(text = "${srv.role} • ${srv.area}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(text = "${srv.hours} • ${srv.phoneNumber}", style = MaterialTheme.typography.labelSmall, color = OceanBlue)
                }
                Button(
                    onClick = { onDial(srv.phoneNumber) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("call_service_${srv.id}")
                ) {
                    Icon(imageVector = Icons.Default.Call, contentDescription = "Call ${srv.name}", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Call")
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.templeAndFestivalSection(
    state: BalasoreSevenSuitesState,
    isOdia: Boolean
) {
    item {
        Text(
            text = if (isOdia) "ମନ୍ଦିର ଦର୍ଶନ ଓ ଭୋଗ ସମୟ" else "Balasore Temple Darshan & Bhog Guide",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
    items(state.templeDarshanList, key = { it.id }) { temple ->
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isOdia) temple.templeNameOd else temple.templeNameEn,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(text = "Darshan: ${temple.darshanHours}", style = MaterialTheme.typography.labelSmall)
                Text(text = temple.bhogTimings, style = MaterialTheme.typography.labelSmall, color = OceanBlue, fontWeight = FontWeight.SemiBold)
                Text(text = "Queue: ${temple.crowdLevel}", style = MaterialTheme.typography.labelSmall, color = EmeraldGreen, fontWeight = FontWeight.Bold)
            }
        }
    }
    item {
        Text(
            text = if (isOdia) "ଆଗାମୀ ଓଡ଼ିଆ ପର୍ବପର୍ବାଣୀ କାଉଣ୍ଟଡାଉନ୍" else "Upcoming Odia Festival Countdowns",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
    }
    items(state.festivalCountdowns, key = { it.id }) { fest ->
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isOdia) fest.nameOd else fest.nameEn,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(text = "${fest.dateLabel} • ${fest.highlight}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Surface(shape = CircleShape, color = OceanBlue) {
                    Text(
                        text = "${fest.daysUntil}d",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.commuteFareSection(
    state: BalasoreSevenSuitesState
) {
    item {
        var selectedRouteId by remember { mutableStateOf(state.commuteFares.firstOrNull()?.id.orEmpty()) }
        val selectedRoute = state.commuteFares.firstOrNull { it.id == selectedRouteId } ?: state.commuteFares.firstOrNull()

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Balasore Commuter & Shared Auto Fare Estimator",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.commuteFares, key = { it.id }) { route ->
                    FilterChip(
                        selected = route.id == selectedRoute?.id,
                        onClick = { selectedRouteId = route.id },
                        label = { Text(route.destination, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("fare_route_${route.id}")
                    )
                }
            }
            if (selectedRoute != null) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${selectedRoute.origin} → ${selectedRoute.destination}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Distance: ${selectedRoute.distanceKm} km • Est. Travel Time: ${selectedRoute.travelMinutes} mins",
                            style = MaterialTheme.typography.labelMedium,
                            color = OceanBlue
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricPill("Auto", selectedRoute.autoFareInr, Modifier.weight(1f))
                            MetricPill("E-Rickshaw", selectedRoute.eRickshawFareInr, Modifier.weight(1f))
                            MetricPill("Bus", selectedRoute.busFareInr, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
