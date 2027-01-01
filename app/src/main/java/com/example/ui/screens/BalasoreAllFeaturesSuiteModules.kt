package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.sync.BalasoreAllFeaturesAutoUpdateEngine
import com.example.data.sync.CommunityAlertPost
import com.example.data.sync.CommunityPostType
import com.example.data.sync.CycloneChecklistItem
import com.example.data.sync.MandiCategory
import com.example.data.sync.MandiPriceEntry
import com.example.data.sync.SyncManager
import com.example.data.sync.TripDuration
import com.example.data.sync.TripVibe
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.OceanBlueDark
import java.util.Locale

@Composable
internal fun MandiFishMarketSection(
    prices: List<MandiPriceEntry>,
    isOdia: Boolean
) {
    var selectedCat by remember { mutableStateOf(MandiCategory.ALL) }
    val filtered = remember(prices, selectedCat) {
        if (selectedCat == MandiCategory.ALL) prices else prices.filter { it.category == selectedCat }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(MandiCategory.entries, key = { it.name }) { cat ->
                FilterChip(
                    selected = selectedCat == cat,
                    onClick = { selectedCat = cat },
                    label = { Text(if (isOdia) cat.labelOd else cat.labelEn) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldGreen,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
        filtered.forEach { entry ->
            val deltaColor = when {
                entry.deltaInr > 0 -> Color(0xFFDC2626)
                entry.deltaInr < 0 -> EmeraldGreen
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val deltaLabel = when {
                entry.deltaInr > 0 -> "▲ +₹${entry.deltaInr}"
                entry.deltaInr < 0 -> "▼ ₹${entry.deltaInr}"
                else -> "━ Stable"
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                            text = if (isOdia) entry.itemOd else entry.itemEn,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "${entry.marketEn} • ${entry.blockName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "₹${entry.priceInrPerKg}${entry.unitLabel}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                        )
                        Text(
                            text = deltaLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = deltaColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SmartTripBuilderSection(
    isOdia: Boolean,
    onNavigate: (Double, Double, String) -> Unit,
    onShare: (String) -> Unit
) {
    var duration by remember { mutableStateOf(TripDuration.FULL_DAY) }
    var vibe by remember { mutableStateOf(TripVibe.BEACH) }
    val plan = remember(duration, vibe) {
        BalasoreAllFeaturesAutoUpdateEngine.buildDayTripPlan(duration, vibe)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = if (isOdia) "ସମୟ ବାଛନ୍ତୁ" else "Trip Duration",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TripDuration.entries, key = { it.name }) { d ->
                FilterChip(
                    selected = duration == d,
                    onClick = { duration = d },
                    label = { Text(if (isOdia) d.labelOd else d.labelEn) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = OceanBlueDark,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Text(
            text = if (isOdia) "ଭ୍ରମଣ ପ୍ରକାର ବାଛନ୍ତୁ" else "Travel Vibe",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TripVibe.entries, key = { it.name }) { v ->
                FilterChip(
                    selected = vibe == v,
                    onClick = { vibe = v },
                    label = { Text(if (isOdia) v.labelOd else v.labelEn) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberGold,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${plan.stops.size} Stops • ~${plan.totalDistanceKm} km • ${plan.estimatedHours} hrs",
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { onShare(plan.shareSummary) }) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share")
                }
            }
        }

        plan.stops.forEach { stop ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(shape = RoundedCornerShape(10.dp), color = OceanBlueDark) {
                        Text(
                            text = "${stop.order}",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stop.spot.nameEn,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${stop.suggestedSlot} • ${stop.driveMinFromPrev} min drive • ${stop.spot.timings}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { onNavigate(stop.spot.latitude, stop.spot.longitude, stop.spot.nameEn) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Directions, contentDescription = "Navigate", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun CommunityBloodAndLostFoundSection(
    posts: List<CommunityAlertPost>,
    isOdia: Boolean,
    onAddPost: (CommunityPostType, String, String, String, String, String) -> Unit,
    onToggleResolved: (String) -> Unit,
    onDial: (String) -> Unit,
    onShare: (String) -> Unit
) {
    var filterMode by remember { mutableStateOf("ALL") }
    var showCreateDialog by remember { mutableStateOf(false) }

    val filtered = remember(posts, filterMode) {
        when (filterMode) {
            "BLOOD" -> posts.filter { it.type == CommunityPostType.BLOOD_URGENT }
            "LF" -> posts.filter { it.type != CommunityPostType.BLOOD_URGENT }
            else -> posts
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                item {
                    FilterChip(selected = filterMode == "ALL", onClick = { filterMode = "ALL" }, label = { Text("All") })
                }
                item {
                    FilterChip(selected = filterMode == "BLOOD", onClick = { filterMode = "BLOOD" }, label = { Text("Blood") })
                }
                item {
                    FilterChip(selected = filterMode == "LF", onClick = { filterMode = "LF" }, label = { Text("Lost/Found") })
                }
            }
            Button(
                onClick = { showCreateDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Post")
            }
        }

        filtered.forEach { post ->
            val accent = when {
                post.isResolved -> EmeraldGreen
                post.type == CommunityPostType.BLOOD_URGENT -> Color(0xFFE11D48)
                else -> OceanBlueDark
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = RoundedCornerShape(999.dp), color = accent) {
                            Text(
                                text = if (post.isResolved) "RESOLVED" else if (post.bloodGroup.isNotBlank()) "${post.bloodGroup} URGENT" else post.type.labelEn.uppercase(Locale.US),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (post.verifiedBadge) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Verified", tint = EmeraldGreen, modifier = Modifier.size(14.dp))
                                Text("Verified", style = MaterialTheme.typography.labelSmall, color = EmeraldGreen)
                            }
                        }
                    }
                    Text(post.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Text(post.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("📍 ${post.location}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (post.contactPhone.isNotBlank()) {
                            Button(
                                onClick = { onDial(post.contactPhone) },
                                colors = ButtonDefaults.buttonColors(containerColor = accent),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Call")
                            }
                        }
                        OutlinedButton(
                            onClick = { onToggleResolved(post.id) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(if (post.isResolved) "Reopen" else "Resolve")
                        }
                        OutlinedButton(
                            onClick = { onShare("${post.title}\n${post.details}\nLocation: ${post.location}\nContact: ${post.contactPhone}") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share", modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var postType by remember { mutableStateOf(CommunityPostType.BLOOD_URGENT) }
        var title by remember { mutableStateOf("") }
        var details by remember { mutableStateOf("") }
        var location by remember { mutableStateOf("DHH Balasore") }
        var bloodGroup by remember { mutableStateOf("O+") }
        var phone by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(if (isOdia) "ନୂଆ ସୂଚନା ପୋଷ୍ଟ କରନ୍ତୁ" else "Post Community Alert") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CommunityPostType.entries.forEach { t ->
                            FilterChip(
                                selected = postType == t,
                                onClick = { postType = t },
                                label = { Text(t.labelEn, fontSize = 11.sp) }
                            )
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Headline") }, singleLine = true)
                    if (postType == CommunityPostType.BLOOD_URGENT) {
                        OutlinedTextField(value = bloodGroup, onValueChange = { bloodGroup = it }, label = { Text("Blood Group (e.g. O-, B+)") }, singleLine = true)
                    }
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Hospital / Area") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Contact Phone") }, singleLine = true)
                    OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Details") }, maxLines = 2)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank()) {
                            onAddPost(postType, title, details.ifBlank { title }, location, if (postType == CommunityPostType.BLOOD_URGENT) bloodGroup else "", phone)
                            showCreateDialog = false
                        }
                    }
                ) { Text("Publish") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
internal fun CyclonePreparednessSection(
    items: List<CycloneChecklistItem>,
    checkedIds: Set<String>,
    alertLevel: String,
    weatherSummary: String,
    isOdia: Boolean,
    onToggleItem: (String) -> Unit,
    onReset: () -> Unit,
    onDial: (String) -> Unit
) {
    val context = LocalContext.current
    var batterySaverOn by remember { mutableStateOf(SyncManager.isBatterySavingModeEnabled(context)) }
    val progress = if (items.isEmpty()) 0f else checkedIds.size.toFloat() / items.size
    val isElevated = alertLevel.uppercase(Locale.US) in setOf("CYCLONE_ALERT", "WARNING", "CRITICAL", "ADVISORY")
    val bannerColor = if (alertLevel in setOf("CYCLONE_ALERT", "WARNING", "CRITICAL")) Color(0xFFDC2626) else OceanBlueDark

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = bannerColor.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = bannerColor)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isElevated) "Live Alert: $alertLevel — Prepare Now" else "Weather Status: NORMAL — Ready Offline",
                        fontWeight = FontWeight.Bold,
                        color = bannerColor
                    )
                    Text(
                        text = "$weatherSummary • ${checkedIds.size}/${items.size} items ready",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        LinearProgressIndicator(
            progress = { progress },
            color = EmeraldGreen,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
        )

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = AmberGold)
                    Column {
                        Text("Low-Battery Emergency Guard", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                        Text("Throttles non-critical syncs during power outages", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(
                    checked = batterySaverOn,
                    onCheckedChange = {
                        batterySaverOn = it
                        SyncManager.setBatterySavingModeEnabled(context, it)
                    }
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onDial("1077") },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("1077 Control") }
            Button(
                onClick = { onDial("112") },
                colors = ButtonDefaults.buttonColors(containerColor = OceanBlueDark),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) { Text("112 SOS") }
            OutlinedButton(
                onClick = onReset,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Reset") }
        }

        items.forEach { item ->
            val checked = item.id in checkedIds
            Surface(
                onClick = { onToggleItem(item.id) },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = checked, onCheckedChange = { onToggleItem(item.id) })
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isOdia) item.titleOd else item.titleEn,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (item.criticalOnWarning) FontWeight.SemiBold else FontWeight.Normal
                        )
                        Text(
                            text = item.categoryEn + if (item.criticalOnWarning) " • Priority" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
