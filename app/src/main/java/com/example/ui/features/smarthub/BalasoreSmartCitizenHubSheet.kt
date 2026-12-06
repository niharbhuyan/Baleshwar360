package com.example.ui.features.smarthub

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bloodtype
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppLanguage
import com.example.data.model.BalasoreMappingDirectionsHelper
import com.example.data.model.SmartCitizenHubState
import com.example.data.model.SmartCitizenHubTab
import com.example.data.sync.BalasoreSmartHubAutoUpdateEngine
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Full-featured 7-Module Baleshwar Smart Citizen Hub with automatic hourly WorkManager updates,
 * live foreground auto-refresh, Room offline caching, and Cloud Firestore community sync.
 */
@Composable
fun BalasoreSmartCitizenHubSheet(
    language: AppLanguage,
    initialTab: SmartCitizenHubTab = SmartCitizenHubTab.TRAIN_TRACKER,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA
    val hubState by BalasoreSmartHubAutoUpdateEngine.state.collectAsStateWithLifecycle()
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }

    // Initial live refresh + automatic foreground refresh cycle while hub is open
    LaunchedEffect(hubState.isAutoUpdateEnabled) {
        BalasoreSmartHubAutoUpdateEngine.scheduleAutoUpdates(context)
        BalasoreSmartHubAutoUpdateEngine.refreshAllModules(context, forceNetwork = true)
        while (hubState.isAutoUpdateEnabled) {
            delay(5 * 60 * 1000L) // Refresh every 5 min while active in foreground
            BalasoreSmartHubAutoUpdateEngine.refreshAllModules(context, forceNetwork = true)
        }
    }

    val lastUpdatedLabel = remember(hubState.lastUpdatedAtMs) {
        SimpleDateFormat("hh:mm a IST", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }.format(Date(hubState.lastUpdatedAtMs))
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("smart_citizen_hub_sheet"),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(OceanBlueDark, OceanBlue)))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("smart_hub_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Close Smart Citizen Hub",
                                tint = Color.White
                            )
                        }
                        Column {
                            Text(
                                text = if (isOdia) "ବାଲେଶ୍ୱର ସ୍ମାର୍ଟ ସିଟିଜେନ୍ ହବ୍" else "Baleshwar Smart Citizen Hub",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${hubState.syncStatusLabel} • $lastUpdatedLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            scope.launch {
                                BalasoreSmartHubAutoUpdateEngine.refreshAllModules(context, forceNetwork = true)
                                Toast.makeText(context, "All 7 Balasore modules updated", Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = !hubState.isSyncing,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("smart_hub_refresh_now_btn")
                    ) {
                        if (hubState.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Sync All Modules Now",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Auto-Update Control Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = null,
                            tint = Color(0xFF86EFAC),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isOdia) "ସ୍ୱୟଂଚାଳିତ ଅପଡେଟ୍ (ପ୍ରତି ୧ ଘଣ୍ଟା)" else "Auto-Updates (WorkManager Hourly)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                    Switch(
                        checked = hubState.isAutoUpdateEnabled,
                        onCheckedChange = { BalasoreSmartHubAutoUpdateEngine.setAutoUpdateEnabled(context, it) },
                        modifier = Modifier.testTag("smart_hub_auto_update_switch")
                    )
                }

                // 7-Module Tab Strip
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    items(SmartCitizenHubTab.entries, key = { it.key }) { tab ->
                        val selected = tab == activeTab
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .clickable { activeTab = tab }
                                .testTag("smart_hub_tab_${tab.key}")
                        ) {
                            Text(
                                text = if (isOdia) tab.titleOd else tab.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (selected) OceanBlueDark else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                SmartCitizenHubTab.TRAIN_TRACKER -> item { TrainAndFareModuleSection(hubState, isOdia) }
                SmartCitizenHubTab.MANDI_PRICES -> item { MandiPriceBoardModuleSection(hubState, isOdia) }
                SmartCitizenHubTab.BLOOD_MEDICINE -> item { BloodAndMedicineModuleSection(hubState, isOdia) }
                SmartCitizenHubTab.POWER_WATER -> item { PowerWaterWardModuleSection(hubState, isOdia) }
                SmartCitizenHubTab.JOBS_RENTALS -> item { JobsRentalsTechModuleSection(hubState, isOdia) }
                SmartCitizenHubTab.FOOD_CRAFT -> item { FoodAndGiCraftModuleSection(hubState, isOdia) }
                SmartCitizenHubTab.COASTAL_CYCLONE -> item { CoastalCycloneReadinessModuleSection(hubState, isOdia) }
            }
        }
    }
}

@Composable
private fun TrainAndFareModuleSection(state: SmartCitizenHubState, isOdia: Boolean) {
    val context = LocalContext.current
    var directionFilter by remember { mutableStateOf("ALL") }
    var selectedDest by remember(state.autoFares) { mutableStateOf(state.autoFares.firstOrNull()) }

    val filteredTrains = remember(state.trains, directionFilter) {
        if (directionFilter == "ALL") state.trains
        else state.trains.filter { it.direction == directionFilter }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = if (isOdia) "ବାଲେଶ୍ୱର ଜଙ୍କସନ୍ (BLS) ଲାଇଭ୍ ଟ୍ରେନ୍ ବୋର୍ଡ" else "Balasore Junction (BLS) Live Board",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL" to "All Trains", "DOWN_TO_BBS" to "Towards BBS/Puri", "UP_TO_HWH" to "Towards Howrah").forEach { (key, label) ->
                FilterChip(
                    selected = directionFilter == key,
                    onClick = { directionFilter = key },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        filteredTrains.forEach { train ->
            val onTime = train.delayMinutes == 0
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Train, contentDescription = null, tint = OceanBlue, modifier = Modifier.size(16.dp))
                            Text("${train.trainNumber} • ${train.trainName}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        }
                        Text("${train.route} • ${train.formattedSchedule()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = train.statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (onTime) EmeraldGreen else Color(0xFFEA580C)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = OceanBlue.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = train.platform,
                            fontWeight = FontWeight.ExtraBold,
                            color = OceanBlue,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Station Chhak Auto / E-Rickshaw Fare Estimator
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
            border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.3f))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = OceanBlue)
                    Text(
                        text = if (isOdia) "ଷ୍ଟେସନ୍ ଛକ ଅଟୋ / ଟୋଟୋ ଭଡ଼ା ହିସାବ" else "Station Chhak Auto & E-Rickshaw Fare Estimator",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.autoFares, key = { it.id }) { dest ->
                        FilterChip(
                            selected = selectedDest?.id == dest.id,
                            onClick = { selectedDest = dest },
                            label = { Text(if (isOdia) dest.nameOd else dest.nameEn, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
                selectedDest?.let { d ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FareMetricBox("Shared Auto", "₹${d.sharedAutoInr}", Modifier.weight(1f))
                        FareMetricBox("E-Rickshaw", "₹${d.eRickshawInr}", Modifier.weight(1f))
                        FareMetricBox("Reserved", "₹${d.reservedAutoInr}", Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${d.distanceKm} km from BLS Station Chhak", style = MaterialTheme.typography.labelSmall)
                        Button(
                            onClick = {
                                BalasoreMappingDirectionsHelper.launchGetDirections(context, d.nameEn, d.latitude, d.longitude)
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Directions, contentDescription = "Get Directions", modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Get Directions", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FareMetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = OceanBlue)
        }
    }
}

@Composable
private fun MandiPriceBoardModuleSection(state: SmartCitizenHubState, isOdia: Boolean) {
    var selectedCategory by remember { mutableStateOf("All") }
    val categories = listOf("All", "Fish & Prawns", "Betel Leaf (Paan)", "Rice", "Vegetables")
    val filtered = remember(state.mandiPrices, selectedCategory) {
        if (selectedCategory == "All") state.mandiPrices
        else state.mandiPrices.filter { it.category == selectedCategory }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = if (isOdia) "ବାଲେଶ୍ୱର ମଣ୍ଡି ଓ ବଜାର ଦୈନିକ ଦର" else "Balasore Mandi & Bazaar Daily Rates",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        filtered.forEach { item ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Storefront, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(16.dp))
                            Text(if (isOdia) item.itemOd else item.itemEn, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        }
                        Text("${item.marketName} • ${item.qualityNote}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "₹${item.minPriceInr}–₹${item.maxPriceInr}/${item.unit}",
                            fontWeight = FontWeight.ExtraBold,
                            color = OceanBlue,
                            style = MaterialTheme.typography.labelLarge
                        )
                        val trendText = when {
                            item.trendDeltaPct > 0 -> "▲ +${item.trendDeltaPct}%"
                            item.trendDeltaPct < 0 -> "▼ ${item.trendDeltaPct}%"
                            else -> "● Steady"
                        }
                        Text(
                            text = trendText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.trendDeltaPct > 0) Color(0xFFDC2626) else EmeraldGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BloodAndMedicineModuleSection(state: SmartCitizenHubState, isOdia: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedGroup by remember { mutableStateOf("All") }
    var showRegisterDialog by remember { mutableStateOf(false) }

    val groups = listOf("All", "O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-")
    val donors = remember(state.bloodDonors, selectedGroup) {
        if (selectedGroup == "All") state.bloodDonors
        else state.bloodDonors.filter { it.bloodGroup.equals(selectedGroup, ignoreCase = true) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isOdia) "ରକ୍ତଦାତା (FMMCH / DHH)" else "Blood Donors (FMMCH & DHH)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
            Button(
                onClick = { showRegisterDialog = true },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("smart_hub_register_donor_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Donate", style = MaterialTheme.typography.labelMedium)
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(groups) { grp ->
                FilterChip(
                    selected = selectedGroup == grp,
                    onClick = { selectedGroup = grp },
                    label = { Text(grp, fontWeight = FontWeight.Bold) }
                )
            }
        }

        donors.forEach { donor ->
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Surface(shape = CircleShape, color = Color(0xFFDC2626), modifier = Modifier.size(40.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(donor.bloodGroup, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                            }
                        }
                        Column {
                            Text(donor.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text("${donor.hospitalPreference} • ${donor.locality}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(donor.lastDonatedLabel, style = MaterialTheme.typography.labelSmall, color = EmeraldGreen, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    OutlinedButton(
                        onClick = { dialPhoneSafe(context, donor.phone) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Call, contentDescription = "Call Donor", modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Call")
                    }
                }
            }
        }

        // 24x7 Open-Pharmacy Duty Roster
        Text(
            text = if (isOdia) "୨୪×୭ ଖୋଲା ଔଷଧ ଦୋକାନ ଓ ଜନ ଔଷଧୀ" else "24×7 Open-Pharmacy Duty Roster",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold
        )
        state.nightPharmacies.forEach { rx ->
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, EmeraldGreen.copy(alpha = 0.3f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.LocalPharmacy, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(18.dp))
                        Text(rx.storeName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text("${rx.area} • ${rx.dutyWindow}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { dialPhoneSafe(context, rx.phone) }, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Call", style = MaterialTheme.typography.labelSmall)
                        }
                        Button(
                            onClick = { BalasoreMappingDirectionsHelper.launchGetDirections(context, rx.storeName, rx.latitude, rx.longitude) },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Get Directions", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // Generic Medicine Reference
        Text("Jan Aushadhi Generic Savings Finder", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        state.genericMedicines.forEach { med ->
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(med.genericName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        Text(med.commonUse, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Generic: ${med.janAushadhiApproxInr}", color = EmeraldGreen, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelSmall)
                        Text("Brand: ${med.brandedApproxInr}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    if (showRegisterDialog) {
        var name by remember { mutableStateOf("") }
        var group by remember { mutableStateOf("O+") }
        var hospital by remember { mutableStateOf("Both FMMCH & DHH") }
        var locality by remember { mutableStateOf("OT Road, Balasore") }
        var phone by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showRegisterDialog = false },
            title = { Text("Register Opt-In Blood Donor") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true)
                    OutlinedTextField(value = group, onValueChange = { group = it }, label = { Text("Blood Group (O+, A+, B-, etc.)") }, singleLine = true)
                    OutlinedTextField(value = hospital, onValueChange = { hospital = it }, label = { Text("Hospital (FMMCH / DHH)") }, singleLine = true)
                    OutlinedTextField(value = locality, onValueChange = { locality = it }, label = { Text("Locality in Balasore") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank() && phone.length >= 7) {
                        scope.launch {
                            BalasoreSmartHubAutoUpdateEngine.registerBloodDonor(context, name, group, hospital, locality, phone)
                            Toast.makeText(context, "Donor profile saved & synced!", Toast.LENGTH_SHORT).show()
                        }
                        showRegisterDialog = false
                    }
                }) { Text("Save Donor") }
            },
            dismissButton = { TextButton(onClick = { showRegisterDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PowerWaterWardModuleSection(state: SmartCitizenHubState, isOdia: Boolean) {
    val context = LocalContext.current
    val wards = listOf(
        "Ward 14 - OT Road / Phandi Chhak",
        "Station Chhak & Sahadevkhunta",
        "Remuna & Januganj Belt",
        "Chandipur & Balaramgadi Coast"
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = if (isOdia) "TPNODL ବିଜୁଳି, ପାଣି ଯୋଗାଣ ଓ ୱାର୍ଡ ସତର୍କତା" else "TPNODL Power, Water Supply & Ward Alerts",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold
        )
        Surface(shape = RoundedCornerShape(14.dp), color = AmberGold.copy(alpha = 0.14f)) {
            Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = Color(0xFFB45309))
                Text("Watching: ${state.watchedWard}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(wards) { ward ->
                FilterChip(
                    selected = state.watchedWard == ward,
                    onClick = { BalasoreSmartHubAutoUpdateEngine.setWatchedWard(context, ward) },
                    label = { Text(ward, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
        state.utilityNotices.sortedByDescending { it.wardOrBlock == state.watchedWard }.forEach { notice ->
            val isPower = notice.utilityType == "TPNODL_POWER"
            val accent = if (isPower) Color(0xFFD97706) else OceanBlue
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    width = if (notice.wardOrBlock == state.watchedWard) 1.6.dp else 1.dp,
                    color = accent.copy(alpha = 0.45f)
                )
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            Icon(if (isPower) Icons.Default.Bolt else Icons.Default.WaterDrop, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                            Text(notice.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        }
                        Surface(shape = RoundedCornerShape(8.dp), color = accent.copy(alpha = 0.16f)) {
                            Text(notice.status, color = accent, fontWeight = FontWeight.Bold, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                        }
                    }
                    Text("${notice.wardOrBlock} • ${notice.scheduleWindow}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = accent)
                    Text(notice.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(
                        onClick = { dialPhoneSafe(context, notice.helpline) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Call, contentDescription = "Helpline", modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Helpline ${notice.helpline}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

internal fun dialPhoneSafe(context: Context, phone: String) {
    val cleaned = phone.trim().replace(" ", "")
    if (cleaned.isBlank()) return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
}
