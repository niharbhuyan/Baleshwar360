package com.example.ui.features.citizenplus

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CitizenPlusTab
import com.example.data.model.CommuterCarpoolItem
import com.example.data.model.EducationCalendarItem
import com.example.data.model.KrishiAdvisoryItem
import com.example.data.model.LostAndFoundItem
import com.example.data.model.BalasoreMappingDirectionsHelper
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.OceanBlue
import com.example.ui.theme.OceanBlueDark

// -------------------------------------------------------------------------
// MODULE 5: Balasore Krishi & Pan Baraja Farmer Desk
// -------------------------------------------------------------------------
@Composable
fun KrishiAndPanBarajaModuleSection(
    isOdia: Boolean,
    advisories: List<KrishiAdvisoryItem>
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isOdia) "ବାଲେଶ୍ୱର କୃଷି ଓ ପାନ ବରଜ ପରାମର୍ଶ" else "Balasore Krishi & Pan Baraja Advisory",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { dialCitizenPlusPhone(context, "18001801551") },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("krishi_kisan_call_btn")
            ) {
                Icon(Icons.Default.Call, contentDescription = "Kisan Call Centre", modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Kisan 1551", style = MaterialTheme.typography.labelSmall)
            }
        }

        advisories.forEach { adv ->
            Card(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, EmeraldGreen.copy(alpha = 0.32f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Agriculture, contentDescription = null, tint = EmeraldGreen)
                            Text(
                                text = if (isOdia) adv.cropNameOd else adv.cropNameEn,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Surface(shape = RoundedCornerShape(999.dp), color = EmeraldGreen.copy(alpha = 0.14f)) {
                            Text(
                                text = adv.seasonTag,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldGreen,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text("Blocks: ${adv.blockFocus}", style = MaterialTheme.typography.labelSmall, color = OceanBlue, fontWeight = FontWeight.SemiBold)
                    Text(adv.advisoryText, style = MaterialTheme.typography.bodySmall)
                    Text("Pest & Nutrient Tip: ${adv.pestOrFertilizerTip}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Surface(shape = RoundedCornerShape(10.dp), color = AmberGold.copy(alpha = 0.14f)) {
                        Text(
                            text = adv.mandiOrPacsNote,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------------------
// MODULE 6: FM University, Schools & Scholarship Calendar
// -------------------------------------------------------------------------
@Composable
fun EducationAndScholarshipModuleSection(
    isOdia: Boolean,
    items: List<EducationCalendarItem>
) {
    val context = LocalContext.current
    val cats = listOf("All", "Scholarship", "Exam", "Study Hub")
    var selectedCat by remember { mutableStateOf("All") }
    val filtered = remember(items, selectedCat) {
        if (selectedCat == "All") items else items.filter { it.category == selectedCat }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = if (isOdia) "ଫକୀର ମୋହନ ବିଶ୍ୱବିଦ୍ୟାଳୟ, ପରୀକ୍ଷା ଓ ବୃତ୍ତି" else "FM University, CHSE/BSE & Odisha Scholarships",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(cats) { cat ->
                FilterChip(
                    selected = selectedCat == cat,
                    onClick = { selectedCat = cat },
                    label = { Text(cat) }
                )
            }
        }

        filtered.forEach { item ->
            Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.28f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.School, contentDescription = null, tint = OceanBlue)
                            Column {
                                Text(
                                    text = if (isOdia) item.titleOd else item.titleEn,
                                    fontWeight = FontWeight.ExtraBold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(item.institution, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Surface(shape = RoundedCornerShape(999.dp), color = OceanBlue.copy(alpha = 0.14f)) {
                            Text(
                                text = item.category,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = OceanBlue,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text("Schedule / Status: ${item.deadlineLabel}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = EmeraldGreen)
                    Text("Eligibility / Venue: ${item.eligibilityOrVenue}", style = MaterialTheme.typography.labelSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(item.helplineOrUrl, style = MaterialTheme.typography.labelSmall, color = OceanBlue, fontWeight = FontWeight.Bold)
                        val lat = item.latitude
                        val lon = item.longitude
                        if (lat != null && lon != null) {
                            OutlinedButton(
                                onClick = {
                                    BalasoreMappingDirectionsHelper.launchGetDirections(
                                        context, item.institution, lat, lon
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Directions, contentDescription = "Campus Directions", modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Directions", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------------------
// MODULE 7: Daily Commuter Carpool & Lost-and-Found Board (Cloud Firestore)
// -------------------------------------------------------------------------
@Composable
fun CarpoolAndLostFoundModuleSection(
    isOdia: Boolean,
    carpoolRides: List<CommuterCarpoolItem>,
    lostAndFoundItems: List<LostAndFoundItem>,
    onPostCarpool: (String, String, String, String, String, Int, Int, String, String) -> Unit,
    onPostLostFound: (String, String, String, String, String, String) -> Unit
) {
    var activeBoard by remember { mutableStateOf("CARPOOL") }
    var showCarpoolDialog by remember { mutableStateOf(false) }
    var showLostFoundDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = activeBoard == "CARPOOL",
                onClick = { activeBoard = "CARPOOL" },
                label = { Text(if (isOdia) "NH-16 କାରପୁଲ୍ (${carpoolRides.size})" else "NH-16 Carpool (${carpoolRides.size})") },
                modifier = Modifier.testTag("community_tab_carpool")
            )
            FilterChip(
                selected = activeBoard == "LOST_FOUND",
                onClick = { activeBoard = "LOST_FOUND" },
                label = { Text(if (isOdia) "ହଜିଲା / ମିଳିଲା (${lostAndFoundItems.size})" else "Lost & Found (${lostAndFoundItems.size})") },
                modifier = Modifier.testTag("community_tab_lost_found")
            )
        }

        if (activeBoard == "CARPOOL") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isOdia) "ଦୈନିକ ଯାତ୍ରୀ କାରପୁଲ୍ (Google Sign-In)" else "Daily Commuter Carpool (Firestore Synced)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { showCarpoolDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("post_carpool_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Offer Ride")
                }
            }

            carpoolRides.forEach { ride ->
                Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.28f))) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.DirectionsCar, contentDescription = null, tint = OceanBlue, modifier = Modifier.size(18.dp))
                                Text("${ride.origin} → ${ride.destination}", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodyMedium)
                            }
                            Surface(shape = RoundedCornerShape(8.dp), color = EmeraldGreen.copy(alpha = 0.14f)) {
                                Text(
                                    text = "₹${ride.fareContributionInr}/seat",
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldGreen,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text("${ride.driverName} • ${ride.vehicleType} • ${ride.seatsAvailable} seats open", style = MaterialTheme.typography.labelSmall)
                        Text("Departure: ${ride.departureWindow} • ${ride.contactHint}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isOdia) "ବାଲେଶ୍ୱର ହଜିଲା ଓ ମିଳିଲା ବୋର୍ଡ" else "Balasore Lost & Found Alerts (Firestore Synced)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { showLostFoundDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = OceanBlueDark),
                    modifier = Modifier.testTag("post_lost_found_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Post Alert")
                }
            }

            lostAndFoundItems.forEach { post ->
                val badgeColor = if (post.postType == "FOUND") EmeraldGreen else MaterialTheme.colorScheme.error
                Card(shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f))) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Campaign, contentDescription = null, tint = badgeColor, modifier = Modifier.size(18.dp))
                                Text(post.itemTitle, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodyMedium)
                            }
                            Surface(shape = RoundedCornerShape(999.dp), color = badgeColor.copy(alpha = 0.16f)) {
                                Text(
                                    text = post.postType,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text("Area: ${post.locality}", style = MaterialTheme.typography.labelSmall, color = OceanBlue, fontWeight = FontWeight.SemiBold)
                        if (post.details.isNotBlank()) {
                            Text(post.details, style = MaterialTheme.typography.bodySmall)
                        }
                        Text("Contact / Handover: ${post.contactName} — ${post.contactHint}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showCarpoolDialog) {
        var driver by remember { mutableStateOf("") }
        var origin by remember { mutableStateOf("Station Chhak, Balasore") }
        var dest by remember { mutableStateOf("Balgopalpur Industrial Estate") }
        var dep by remember { mutableStateOf("Daily • 08:30 AM") }
        var fareText by remember { mutableStateOf("50") }
        var hint by remember { mutableStateOf("Pickup at Phandi Chhak") }

        AlertDialog(
            onDismissRequest = { showCarpoolDialog = false },
            title = { Text("Offer Daily Carpool Ride") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = driver, onValueChange = { driver = it }, label = { Text("Your Name") }, singleLine = true)
                    OutlinedTextField(value = origin, onValueChange = { origin = it }, label = { Text("Start Point") }, singleLine = true)
                    OutlinedTextField(value = dest, onValueChange = { dest = it }, label = { Text("Destination") }, singleLine = true)
                    OutlinedTextField(value = dep, onValueChange = { dep = it }, label = { Text("Departure Time") }, singleLine = true)
                    OutlinedTextField(value = fareText, onValueChange = { fareText = it.filter { c -> c.isDigit() } }, label = { Text("Fuel Share (₹)") }, singleLine = true)
                    OutlinedTextField(value = hint, onValueChange = { hint = it }, label = { Text("Pickup / Contact Hint") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (driver.isNotBlank() && origin.isNotBlank() && dest.isNotBlank()) {
                            onPostCarpool(
                                driver, origin, dest, "BALGOPALPUR_INDUSTRIAL", dep, 3,
                                fareText.toIntOrNull() ?: 50, "Car", hint
                            )
                            showCarpoolDialog = false
                        }
                    }
                ) { Text("Publish") }
            },
            dismissButton = { TextButton(onClick = { showCarpoolDialog = false }) { Text("Cancel") } }
        )
    }

    if (showLostFoundDialog) {
        var postType by remember { mutableStateOf("LOST") }
        var title by remember { mutableStateOf("") }
        var locality by remember { mutableStateOf("Station Square, Balasore") }
        var details by remember { mutableStateOf("") }
        var contactName by remember { mutableStateOf("") }
        var contactHint by remember { mutableStateOf("Sahadevkhunta PS Helpdesk") }

        AlertDialog(
            onDismissRequest = { showLostFoundDialog = false },
            title = { Text("Post Lost / Found Notice") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = postType == "LOST", onClick = { postType = "LOST" }, label = { Text("LOST") })
                        FilterChip(selected = postType == "FOUND", onClick = { postType = "FOUND" }, label = { Text("FOUND") })
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Item Title") }, singleLine = true)
                    OutlinedTextField(value = locality, onValueChange = { locality = it }, label = { Text("Balasore Area") }, singleLine = true)
                    OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Details") })
                    OutlinedTextField(value = contactName, onValueChange = { contactName = it }, label = { Text("Your Name") }, singleLine = true)
                    OutlinedTextField(value = contactHint, onValueChange = { contactHint = it }, label = { Text("Safe Handover / Contact Hint") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank() && contactName.isNotBlank()) {
                            onPostLostFound(postType, title, locality, details, contactName, contactHint)
                            showLostFoundDialog = false
                        }
                    }
                ) { Text("Publish") }
            },
            dismissButton = { TextButton(onClick = { showLostFoundDialog = false }) { Text("Cancel") } }
        )
    }
}

/**
 * Compact, scannable dashboard quick-launch card giving 1-tap access to all 7
 * auto-updating Baleshwar Citizen Plus modules directly from the Discover screen.
 */
@Composable
fun BalasoreCitizenPlusLauncherCard(
    isOdia: Boolean,
    onOpenTab: (CitizenPlusTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("citizen_plus_launcher_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        border = BorderStroke(1.dp, EmeraldGreen.copy(alpha = 0.28f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(OceanBlue))
                        Text(
                            text = if (isOdia) "ଲାଇଭ୍ ଅପଡେଟ୍ • ୭ଟି ଜିଲ୍ଲା ସେବା" else "Live Auto-Updates • 7 Civic & Utility Tools",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = OceanBlue
                        )
                    }
                    Text(
                        text = if (isOdia) "ବାଲେଶ୍ୱର ସିଟିଜେନ୍ ପ୍ଲସ୍" else "Baleshwar Citizen Plus",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                TextButton(
                    onClick = { onOpenTab(CitizenPlusTab.RIVER_FLOOD) },
                    modifier = Modifier.testTag("citizen_plus_open_all_btn")
                ) {
                    Text(if (isOdia) "ସବୁ ଖୋଲନ୍ତୁ" else "Open All", fontWeight = FontWeight.Bold)
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CitizenPlusTab.entries, key = { it.key }) { tab ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.50f),
                        border = BorderStroke(1.dp, EmeraldGreen.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .clickable { onOpenTab(tab) }
                            .testTag("citizen_plus_launcher_chip_${tab.key}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Default.Verified, contentDescription = null, tint = EmeraldGreen, modifier = Modifier.size(14.dp))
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
