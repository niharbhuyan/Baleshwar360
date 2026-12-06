package com.example.ui.features.citizenplus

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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Water
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AmbulanceContactItem
import com.example.data.model.AppLanguage
import com.example.data.model.CitizenPlusTab
import com.example.data.model.HospitalOpdClinicItem
import com.example.data.model.InterCityBusTrip
import com.example.data.model.MoSevaKendraPoint
import com.example.data.model.OdishaGovtSchemeItem
import com.example.data.model.RiverFloodGaugeItem
import com.example.data.sync.BalasoreCitizenPlusAutoUpdateEngine
import com.example.data.model.BalasoreMappingDirectionsHelper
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

@Composable
fun BalasoreCitizenPlusSheet(
    language: AppLanguage,
    initialTab: CitizenPlusTab = CitizenPlusTab.RIVER_FLOOD,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    val state by BalasoreCitizenPlusAutoUpdateEngine.state.collectAsStateWithLifecycle()

    BackHandler(onBack = onClose)

    // Initial auto-refresh + periodic 5-minute live foreground refresh while open
    LaunchedEffect(Unit) {
        BalasoreCitizenPlusAutoUpdateEngine.refreshAllModules(context, forceNetwork = true)
        while (true) {
            delay(5L * 60L * 1000L)
            if (BalasoreCitizenPlusAutoUpdateEngine.state.value.isAutoUpdateEnabled) {
                BalasoreCitizenPlusAutoUpdateEngine.refreshAllModules(context, forceNetwork = true)
            }
        }
    }

    val updatedTimeText = remember(state.lastUpdatedAtMs) {
        SimpleDateFormat("hh:mm a", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Kolkata")
        }.format(Date(state.lastUpdatedAtMs))
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("citizen_plus_hub_sheet"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(OceanBlueDark, OceanBlue)))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("citizen_plus_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                        Column {
                            Text(
                                text = if (isOdia) "ବାଲେଶ୍ୱର ସିଟିଜେନ୍ ପ୍ଲସ୍" else "Baleshwar Citizen Plus",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${state.syncStatusLabel} • $updatedTimeText IST",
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
                                BalasoreCitizenPlusAutoUpdateEngine.refreshAllModules(context, forceNetwork = true)
                                BalasoreCitizenPlusAutoUpdateEngine.triggerImmediateBackgroundSync(context)
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("citizen_plus_refresh_btn")
                    ) {
                        if (state.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh All Citizen Plus Modules",
                                tint = Color.White
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = null,
                                tint = EmeraldGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isOdia) "ସ୍ୱୟଂଚାଳିତ ଅପଡେଟ୍ (ପ୍ରତି ଘଣ୍ଟା + ଲାଇଭ୍)" else "Hourly Auto-Update + Offline Cache",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Switch(
                            checked = state.isAutoUpdateEnabled,
                            onCheckedChange = { enabled ->
                                BalasoreCitizenPlusAutoUpdateEngine.setAutoUpdateEnabled(context, enabled)
                            },
                            modifier = Modifier.testTag("citizen_plus_auto_update_switch")
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("citizen_plus_tab_strip")
                ) {
                    items(CitizenPlusTab.entries, key = { it.key }) { tab ->
                        val active = tab == selectedTab
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) Color.White else Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .clickable { selectedTab = tab }
                                .testTag("citizen_plus_tab_${tab.key}")
                        ) {
                            Text(
                                text = if (isOdia) tab.titleOd else tab.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (active) OceanBlueDark else Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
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
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                CitizenPlusTab.RIVER_FLOOD -> item {
                    RiverFloodWatchModuleSection(isOdia = isOdia, gauges = state.riverGauges)
                }
                CitizenPlusTab.OPD_AMBULANCE -> item {
                    OpdAndAmbulanceModuleSection(
                        isOdia = isOdia,
                        clinics = state.opdClinics,
                        ambulances = state.ambulances
                    )
                }
                CitizenPlusTab.BUS_TIMETABLE -> item {
                    InterCityBusTimetableModuleSection(isOdia = isOdia, trips = state.busTrips)
                }
                CitizenPlusTab.GOVT_SCHEMES -> item {
                    GovtSchemesAndCscModuleSection(
                        isOdia = isOdia,
                        schemes = state.govtSchemes,
                        kendras = state.moSevaKendras,
                        checkedDocs = state.checkedSchemeDocs,
                        onToggleDoc = { docKey ->
                            BalasoreCitizenPlusAutoUpdateEngine.toggleSchemeDocumentChecked(context, docKey)
                        }
                    )
                }
                CitizenPlusTab.KRISHI_DESK -> item {
                    KrishiAndPanBarajaModuleSection(isOdia = isOdia, advisories = state.krishiAdvisories)
                }
                CitizenPlusTab.EDU_SCHOLARSHIP -> item {
                    EducationAndScholarshipModuleSection(isOdia = isOdia, items = state.educationItems)
                }
                CitizenPlusTab.COMMUNITY_BOARD -> item {
                    CarpoolAndLostFoundModuleSection(
                        isOdia = isOdia,
                        carpoolRides = state.carpoolRides,
                        lostAndFoundItems = state.lostAndFoundItems,
                        onPostCarpool = { driver, origin, dest, corridor, dep, seats, fare, vehicle, hint ->
                            scope.launch {
                                val res = BalasoreCitizenPlusAutoUpdateEngine.postCarpoolRide(
                                    context, driver, origin, dest, corridor, dep, seats, fare, vehicle, hint
                                )
                                Toast.makeText(
                                    context,
                                    res.fold(
                                        onSuccess = { "Carpool ride posted & synced!" },
                                        onFailure = { it.message ?: "Sign in with Google to post" }
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onPostLostFound = { type, title, locality, details, contactName, contactHint ->
                            scope.launch {
                                val res = BalasoreCitizenPlusAutoUpdateEngine.postLostAndFoundItem(
                                    context, type, title, locality, details, contactName, contactHint
                                )
                                Toast.makeText(
                                    context,
                                    res.fold(
                                        onSuccess = { "Lost/Found alert published!" },
                                        onFailure = { it.message ?: "Sign in with Google to post" }
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------------------
// MODULE 1: Live River & Flood Gauge Watch (Budhabalanga, Subarnarekha, Jalaka)
// -------------------------------------------------------------------------
@Composable
private fun RiverFloodWatchModuleSection(
    isOdia: Boolean,
    gauges: List<RiverFloodGaugeItem>
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = if (isOdia) "ବୁଢ଼ାବଳଙ୍ଗ, ସୁବର୍ଣ୍ଣରେଖା ଓ ଜଳକା ବନ୍ୟା ସତର୍କତା" else "Budhabalanga, Subarnarekha & Jalaka Flood Watch",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold
        )
        gauges.forEach { gauge ->
            val accent = when (gauge.alertStatus) {
                "DANGER" -> MaterialTheme.colorScheme.error
                "WARNING" -> AmberGold
                else -> EmeraldGreen
            }
            val progress = (gauge.currentLevelMeters / gauge.dangerLevelMeters).toFloat().coerceIn(0.05f, 1f)
            Card(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.2.dp, accent.copy(alpha = 0.45f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Water, contentDescription = null, tint = accent)
                            Column {
                                Text(
                                    text = if (isOdia) gauge.riverNameOd else gauge.riverNameEn,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(gauge.stationName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Surface(shape = RoundedCornerShape(999.dp), color = accent.copy(alpha = 0.16f)) {
                            Text(
                                text = "${gauge.alertStatus} • ${gauge.trend}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Current: ${gauge.currentLevelMeters} m", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        Text("Warn: ${gauge.warningLevelMeters}m • Danger: ${gauge.dangerLevelMeters}m", style = MaterialTheme.typography.labelSmall)
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = accent,
                        trackColor = accent.copy(alpha = 0.16f)
                    )

                    Text(
                        text = "24h Basin Rain: ${gauge.rainfall24hMm} mm • Blocks: ${gauge.impactedBlocks}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                BalasoreMappingDirectionsHelper.launchGetDirections(
                                    context, gauge.stationName, gauge.latitude, gauge.longitude
                                )
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Directions, contentDescription = "Gauge Directions", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Gauge Map")
                        }
                        Button(
                            onClick = { dialCitizenPlusPhone(context, "1077") },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = OceanBlueDark)
                        ) {
                            Icon(Icons.Default.Call, contentDescription = "Call Flood Control 1077", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Flood Control 1077")
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------------------
// MODULE 2: FMMCH & DHH OPD Roster & Ambulance Directory
// -------------------------------------------------------------------------
@Composable
private fun OpdAndAmbulanceModuleSection(
    isOdia: Boolean,
    clinics: List<HospitalOpdClinicItem>,
    ambulances: List<AmbulanceContactItem>
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = if (isOdia) "ଜରୁରୀକାଳୀନ ଆମ୍ବୁଲାନ୍ସ (୧୦୮ / ୧୦୨)" else "24×7 Emergency Ambulances (108 / 102)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold
        )
        ambulances.forEach { amb ->
            val urgentRed = MaterialTheme.colorScheme.error
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, urgentRed.copy(alpha = 0.35f)),
                colors = CardDefaults.cardColors(containerColor = urgentRed.copy(alpha = 0.05f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(amb.serviceName, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodyMedium)
                        Text("${amb.vehicleType} • ${amb.coverageArea}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(amb.responseNote, style = MaterialTheme.typography.labelSmall, color = OceanBlue)
                    }
                    Button(
                        onClick = { dialCitizenPlusPhone(context, amb.phone) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = urgentRed),
                        modifier = Modifier.testTag("ambulance_call_${amb.id}")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = "Call ${amb.serviceName}", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(amb.phone)
                    }
                }
            }
        }

        Text(
            text = if (isOdia) "FMMCH ଓ ଜିଲ୍ଲା ମୁଖ୍ୟ ଚିକିତ୍ସାଳୟ OPD ସମୟ" else "FMMCH & DHH Balasore OPD Clinic Roster",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold
        )
        clinics.forEach { clinic ->
            val statusColor = if (clinic.isOpenNow) EmeraldGreen else AmberGold
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.LocalHospital, contentDescription = null, tint = OceanBlue, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (isOdia) clinic.departmentOd else clinic.departmentEn,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Surface(shape = RoundedCornerShape(999.dp), color = statusColor.copy(alpha = 0.16f)) {
                            Text(
                                text = if (clinic.isOpenNow) "OPEN NOW" else "CLOSED NOW",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text("${clinic.hospitalName} • ${clinic.roomOrBlock}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Days: ${clinic.daysOpen} | AM: ${clinic.morningWindow} | PM: ${clinic.afternoonWindow}", style = MaterialTheme.typography.labelSmall)
                    Text("Free Services: ${clinic.freeDiagnosticsNote}", style = MaterialTheme.typography.labelSmall, color = EmeraldGreen, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

// -------------------------------------------------------------------------
// MODULE 3: Sahadevkhunta Bus Stand & Inter-City Express Timetable
// -------------------------------------------------------------------------
@Composable
private fun InterCityBusTimetableModuleSection(
    isOdia: Boolean,
    trips: List<InterCityBusTrip>
) {
    val context = LocalContext.current
    val destinations = listOf("All", "Bhubaneswar", "Kolkata", "Baripada", "Bhadrak", "Jaleswar")
    var selectedDest by remember { mutableStateOf("All") }
    val filtered = remember(trips, selectedDest) {
        if (selectedDest == "All") trips else trips.filter { it.destinationCity.equals(selectedDest, ignoreCase = true) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = if (isOdia) "ସହଦେବଖୁଣ୍ଟା ବସ୍ ଷ୍ଟାଣ୍ଡ ଓ ଇଣ୍ଟର-ସିଟି ବସ୍" else "Sahadevkhunta & NH-16 Inter-City Bus Timetable",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(destinations) { city ->
                FilterChip(
                    selected = selectedDest == city,
                    onClick = { selectedDest = city },
                    label = { Text(city) }
                )
            }
        }
        filtered.forEach { trip ->
            val liveColor = when {
                trip.liveStatusLabel.contains("Boarding") -> EmeraldGreen
                trip.liveStatusLabel.contains("Departs in") -> OceanBlue
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.24f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.DirectionsBus, contentDescription = null, tint = OceanBlue, modifier = Modifier.size(18.dp))
                            Text(trip.routeName, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodyMedium)
                        }
                        Surface(shape = RoundedCornerShape(8.dp), color = OceanBlue.copy(alpha = 0.14f)) {
                            Text(
                                text = "₹${trip.fareInr}",
                                fontWeight = FontWeight.ExtraBold,
                                color = OceanBlue,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text("${trip.operatorName} (${trip.serviceType}) • ${trip.boardingPoint}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${trip.formattedDeparture()} • ${trip.approxDurationLabel}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                            Text(trip.liveStatusLabel, style = MaterialTheme.typography.labelSmall, color = liveColor, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { dialCitizenPlusPhone(context, trip.helpline) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Call, contentDescription = "Call Bus Desk", modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Enquiry", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------------------
// MODULE 4: Odisha Govt Schemes & Mo Seva Kendra Guide
// -------------------------------------------------------------------------
@Composable
private fun GovtSchemesAndCscModuleSection(
    isOdia: Boolean,
    schemes: List<OdishaGovtSchemeItem>,
    kendras: List<MoSevaKendraPoint>,
    checkedDocs: Set<String>,
    onToggleDoc: (String) -> Unit
) {
    val context = LocalContext.current
    val groups = listOf("All", "Women", "Farmer", "Health", "Senior & Citizen")
    var selectedGroup by remember { mutableStateOf("All") }
    val filteredSchemes = remember(schemes, selectedGroup) {
        if (selectedGroup == "All") schemes else schemes.filter { it.beneficiaryGroup == selectedGroup }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = if (isOdia) "ଓଡ଼ିଶା ସରକାରୀ ଯୋଜନା ଓ କାଗଜପତ୍ର ତାଲିକା" else "Odisha Citizen Schemes & Document Checklist",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(groups) { group ->
                FilterChip(
                    selected = selectedGroup == group,
                    onClick = { selectedGroup = group },
                    label = { Text(group) }
                )
            }
        }
        filteredSchemes.forEach { scheme ->
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, EmeraldGreen.copy(alpha = 0.28f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AccountBalance, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (isOdia) scheme.titleOd else scheme.titleEn,
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Text(scheme.benefitSummary, style = MaterialTheme.typography.bodySmall)
                    Text("Eligibility: ${scheme.eligibilityHint}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Tap documents you have ready:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = OceanBlue)
                    scheme.requiredDocuments.forEachIndexed { idx, docName ->
                        val docKey = "${scheme.id}_doc_$idx"
                        val isChecked = checkedDocs.contains(docKey)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleDoc(docKey) }
                                .padding(vertical = 4.dp)
                                .testTag("scheme_doc_$docKey")
                        ) {
                            Icon(
                                imageVector = if (isChecked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = if (isChecked) "Ready" else "Pending",
                                tint = if (isChecked) EmeraldGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(docName, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text("Apply at: ${scheme.portalOrOffice}", style = MaterialTheme.typography.labelSmall, color = EmeraldGreen, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Text(
            text = if (isOdia) "ନିକଟସ୍ଥ ତହସିଲ ଓ ମୋ ସେବା କେନ୍ଦ୍ର (ବାଲେଶ୍ୱର)" else "Balasore Tahasil & Mo Seva Kendra Locator",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold
        )
        kendras.forEach { msk ->
            Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.22f))) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(msk.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        Text("${msk.blockName} • ${msk.timing}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(msk.servicesNote, style = MaterialTheme.typography.labelSmall, color = OceanBlue)
                    }
                    Button(
                        onClick = {
                            BalasoreMappingDirectionsHelper.launchGetDirections(context, msk.name, msk.latitude, msk.longitude)
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Directions, contentDescription = "Directions to ${msk.name}", modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Route", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

internal fun dialCitizenPlusPhone(context: Context, phone: String) {
    val clean = phone.filter { it.isDigit() || it == '+' }
    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(dialIntent) }
}
