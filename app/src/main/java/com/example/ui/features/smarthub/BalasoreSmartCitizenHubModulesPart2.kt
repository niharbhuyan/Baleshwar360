package com.example.ui.features.smarthub

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Sailing
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import com.example.data.model.BalasoreMappingDirectionsHelper
import com.example.data.model.SmartCitizenHubState
import com.example.data.model.SmartCitizenHubTab
import com.example.data.sync.BalasoreSmartHubAutoUpdateEngine
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark
import kotlinx.coroutines.launch

@Composable
internal fun JobsRentalsTechModuleSection(state: SmartCitizenHubState, isOdia: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf("ALL") }
    var showPostDialog by remember { mutableStateOf(false) }

    val filtered = remember(state.localOpportunities, filter) {
        if (filter == "ALL") state.localOpportunities
        else state.localOpportunities.filter { it.category == filter }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isOdia) "ଚାକିରି, ଛାତ୍ରାବାସ ଓ ଟେକ୍ନିସିଆନ୍" else "Jobs, Student PG & Technicians",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
            Button(
                onClick = { showPostDialog = true },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("smart_hub_post_listing_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Post")
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(
                listOf(
                    "ALL" to "All",
                    "PG_HOSTEL" to "FMU/FMMCH PG",
                    "LOCAL_JOB" to "Balgopalpur Jobs",
                    "TECHNICIAN" to "Technicians"
                )
            ) { (key, label) ->
                FilterChip(
                    selected = filter == key,
                    onClick = { filter = key },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        filtered.forEach { item ->
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Work, contentDescription = null, tint = OceanBlue, modifier = Modifier.size(16.dp))
                            Text(item.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        }
                        Surface(shape = RoundedCornerShape(8.dp), color = EmeraldGreen.copy(alpha = 0.14f)) {
                            Text(item.priceOrSalary, color = EmeraldGreen, fontWeight = FontWeight.Bold, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                        }
                    }
                    Text("${item.locality} • Contact: ${item.contactName}", style = MaterialTheme.typography.labelSmall, color = OceanBlue, fontWeight = FontWeight.SemiBold)
                    Text(item.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { dialPhoneSafe(context, item.phone) }, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Default.Call, contentDescription = "Call Contact", modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Call", style = MaterialTheme.typography.labelSmall)
                        }
                        Button(
                            onClick = { BalasoreMappingDirectionsHelper.launchGetDirections(context, item.title, item.latitude, item.longitude) },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Directions, contentDescription = "Get Directions", modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Get Directions", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    if (showPostDialog) {
        var category by remember { mutableStateOf("PG_HOSTEL") }
        var title by remember { mutableStateOf("") }
        var locality by remember { mutableStateOf("Remuna Golei / FMU") }
        var price by remember { mutableStateOf("") }
        var contact by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var details by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showPostDialog = false },
            title = { Text("Post Local Listing") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PG_HOSTEL" to "PG", "LOCAL_JOB" to "Job", "TECHNICIAN" to "Tech").forEach { (k, lbl) ->
                            FilterChip(selected = category == k, onClick = { category = k }, label = { Text(lbl) })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = locality, onValueChange = { locality = it }, label = { Text("Locality") }, singleLine = true)
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Rent / Salary / Fee") }, singleLine = true)
                    OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Contact Name") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, singleLine = true)
                    OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Details") }, maxLines = 2)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && phone.length >= 7) {
                        scope.launch {
                            BalasoreSmartHubAutoUpdateEngine.postLocalOpportunity(
                                context, category, title, locality, price.ifBlank { "Negotiable" },
                                contact.ifBlank { "Community Member" }, phone, details.ifBlank { "Posted via Baleshwar 360" }
                            )
                            Toast.makeText(context, "Listing published & synced!", Toast.LENGTH_SHORT).show()
                        }
                        showPostDialog = false
                    }
                }) { Text("Publish") }
            },
            dismissButton = { TextButton(onClick = { showPostDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
internal fun FoodAndGiCraftModuleSection(state: SmartCitizenHubState, isOdia: Boolean) {
    val context = LocalContext.current
    var selectedType by remember { mutableStateOf("ALL") }
    val stops = remember(state.foodCraftStops, selectedType) {
        if (selectedType == "ALL") state.foodCraftStops
        else state.foodCraftStops.filter { it.category == selectedType }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = if (isOdia) "ବାଲେଶ୍ୱର ଖାଦ୍ୟ ଓ GI ହସ୍ତଶିଳ୍ପ ପଥ" else "Balasore Food & GI Craft Trail",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(
                listOf(
                    "ALL" to "All Stops",
                    "SWEET_PRASAD" to "Remuna Khira Gaja",
                    "SEAFOOD" to "Chandipur Seafood",
                    "STREET_FOOD" to "Street Food",
                    "GI_CRAFT" to "GI Stone & Bell Metal"
                )
            ) { (k, lbl) ->
                FilterChip(selected = selectedType == k, onClick = { selectedType = k }, label = { Text(lbl, style = MaterialTheme.typography.labelSmall) })
            }
        }
        stops.forEach { stop ->
            val accent = if (stop.category == "GI_CRAFT") Color(0xFF7C3AED) else Color(0xFFD97706)
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(if (stop.category == "GI_CRAFT") Icons.Default.AutoAwesome else Icons.Default.Restaurant, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                        Text(if (isOdia) stop.nameOd else stop.nameEn, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text("${stop.signatureItem} • ${stop.priceRange}", style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Bold)
                    Text("${stop.locality} • ${stop.bestHours}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { BalasoreMappingDirectionsHelper.launchGetDirections(context, stop.nameEn, stop.latitude, stop.longitude) },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Directions, contentDescription = "Get Directions", modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Get Directions", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = { dialPhoneSafe(context, stop.preOrderPhone) }, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Default.Call, contentDescription = "Pre-Order Call", modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pre-Order", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CoastalCycloneReadinessModuleSection(state: SmartCitizenHubState, isOdia: Boolean) {
    val context = LocalContext.current
    val marine = state.marineAdvisory
    val checkedCount = state.checklist.count { it.isChecked }
    val totalChecklist = state.checklist.size.coerceAtLeast(1)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Live Balaramgadi & Kasaphal Marine Wind/Wave Advisory
        if (marine != null) {
            val verdictColor = when (marine.safetyVerdict) {
                "NO_FISHING_WARNING" -> Color(0xFFDC2626)
                "CAUTION_NEARSHORE" -> Color(0xFFD97706)
                else -> EmeraldGreen
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(OceanBlueDark, verdictColor)))
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Sailing, contentDescription = null, tint = Color.White)
                            Text(marine.harborName, color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall)
                        }
                        Surface(shape = RoundedCornerShape(999.dp), color = Color.White.copy(alpha = 0.22f)) {
                            Text(marine.safetyVerdict.replace("_", " "), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Wind: ${marine.windSpeedKmh} km/h", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text("Gusts: ${marine.windGustKmh} km/h", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        Text("Wave: ~${marine.waveHeightMeters}m", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(if (isOdia) marine.advisoryMessageOd else marine.advisoryMessageEn, color = Color.White.copy(alpha = 0.94f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // 2. One-Tap Offline SMS Location Share (Zero-Permission ACTION_SENDTO smsto:)
        Button(
            onClick = { launchOfflineSmsLocationShare(context) },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("smart_hub_offline_sms_sos_btn")
        ) {
            Icon(Icons.Default.Sms, contentDescription = "Offline SMS Location Share")
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isOdia) "ଅଫଲାଇନ୍ SMS ଲୋକେସନ୍ ସେୟାର୍ (ଡାଟା ନଥିଲେ)" else "One-Tap Offline SMS Location Share (No Data Needed)",
                fontWeight = FontWeight.Bold
            )
        }

        // 3. Offline Family Emergency Checklist
        Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, EmeraldGreen.copy(alpha = 0.35f))) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (isOdia) "ପରିବାର ବାତ୍ୟା ପ୍ରସ୍ତୁତି ତାଲିକା" else "Offline Family Cyclone Checklist", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall)
                    Text("$checkedCount/$totalChecklist Ready", color = EmeraldGreen, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                }
                LinearProgressIndicator(
                    progress = { checkedCount.toFloat() / totalChecklist.toFloat() },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                    color = EmeraldGreen
                )
                state.checklist.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { BalasoreSmartHubAutoUpdateEngine.toggleChecklistItem(context, item.id) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = item.isChecked,
                            onCheckedChange = { BalasoreSmartHubAutoUpdateEngine.toggleChecklistItem(context, item.id) }
                        )
                        Text(
                            text = if (isOdia) item.titleOd else item.titleEn,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 4. Nearest Cyclone Shelter Route Calculator
        Text(
            text = if (isOdia) "ନିକଟସ୍ଥ ବାତ୍ୟା ଆଶ୍ରୟସ୍ଥଳୀ ରୁଟ୍" else "Nearest Cyclone Shelter Route Calculator",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold
        )
        state.cycloneShelters.sortedBy {
            BalasoreMappingDirectionsHelper.haversineKm(
                BalasoreMappingDirectionsHelper.BALASORE_STATION_LAT,
                BalasoreMappingDirectionsHelper.BALASORE_STATION_LNG,
                it.latitude,
                it.longitude
            )
        }.forEach { shelter ->
            val distKm = BalasoreMappingDirectionsHelper.haversineKm(
                BalasoreMappingDirectionsHelper.BALASORE_STATION_LAT,
                BalasoreMappingDirectionsHelper.BALASORE_STATION_LNG,
                shelter.latitude,
                shelter.longitude
            )
            Card(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.25f))) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = OceanBlue, modifier = Modifier.size(16.dp))
                            Text(shelter.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        }
                        Text("${shelter.blockName} • Cap: ${shelter.capacityPeople} • ${distKm} km", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = { BalasoreMappingDirectionsHelper.launchGetDirections(context, shelter.name, shelter.latitude, shelter.longitude) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Directions, contentDescription = "Shelter Directions", modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Route", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

internal fun buildOfflineEmergencySmsBody(
    lat: Double = BalasoreMappingDirectionsHelper.BALASORE_STATION_LAT,
    lng: Double = BalasoreMappingDirectionsHelper.BALASORE_STATION_LNG
): String = "BALESHWAR 360 SOS: I need emergency/cyclone assistance in Balasore, Odisha. " +
    "My location: https://maps.google.com/?q=$lat,$lng (Control Room: 1077 / 112)"

private fun launchOfflineSmsLocationShare(context: Context) {
    val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).apply {
        putExtra("sms_body", buildOfflineEmergencySmsBody())
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(smsIntent) }.onFailure {
        Toast.makeText(context, "Open SMS app to send emergency location", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Compact, scannable dashboard card giving 1-tap access to all 7 auto-updating
 * Baleshwar Smart Citizen Hub tools directly from the main Discover screen.
 */
@Composable
fun BalasoreSmartCitizenHubLauncherCard(
    isOdia: Boolean,
    onOpenTab: (SmartCitizenHubTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("smart_citizen_hub_launcher_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(EmeraldGreen))
                        Text(
                            text = if (isOdia) "ସ୍ୱୟଂଚାଳିତ ଅପଡେଟ୍ • ୭ଟି ନୂଆ ସେବା" else "Auto-Updating • 7 Citizen Tools",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldGreen
                        )
                    }
                    Text(
                        text = if (isOdia) "ବାଲେଶ୍ୱର ସ୍ମାର୍ଟ ସିଟିଜେନ୍ ହବ୍" else "Baleshwar Smart Citizen Hub",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                TextButton(
                    onClick = { onOpenTab(SmartCitizenHubTab.TRAIN_TRACKER) },
                    modifier = Modifier.testTag("smart_hub_open_all_btn")
                ) {
                    Text(if (isOdia) "ସବୁ ଖୋଲନ୍ତୁ" else "Open Hub", fontWeight = FontWeight.Bold)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SmartCitizenHubTab.entries, key = { it.key }) { tab ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.22f)),
                        modifier = Modifier
                            .clickable { onOpenTab(tab) }
                            .testTag("smart_hub_launcher_chip_${tab.key}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = OceanBlue, modifier = Modifier.size(14.dp))
                            Text(
                                text = if (isOdia) tab.titleOd else tab.titleEn,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
