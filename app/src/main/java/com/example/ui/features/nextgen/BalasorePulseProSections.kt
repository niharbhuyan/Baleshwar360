package com.example.ui.features.nextgen

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.sync.BalasorePulseProAutoEngine
import com.example.data.sync.BalasorePulseProState
import kotlinx.coroutines.launch

@Composable
internal fun StreetFoodTrailSection(
    context: Context,
    state: BalasorePulseProState,
    isOdia: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = if (isOdia) "🍽️ ବାଲେଶ୍ୱର ସ୍ଟ୍ରିଟ୍ ଫୁଡ୍ ଓ ଛେନା ଗଜା ଟ୍ରେଲ୍"
            else "🍽️ Balasore Street Food & Chhena Gaja Trail",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        state.streetFoodTrail.forEach { stop ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isOdia) stop.nameOd else stop.nameEn,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "📍 ${stop.area} • 🕒 ${stop.timings}",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFFEF3C7)
                        ) {
                            Text(
                                text = "⭐ ${stop.rating} (${stop.userRatingCount})",
                                color = Color(0xFF92400E),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = stop.dishHighlight,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "💰 ${stop.priceRangeInr}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFF059669)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    BalasorePulseProAutoEngine.rateStreetFoodStop(context, stop.id, 5)
                                    Toast.makeText(context, "Rated ${stop.nameEn} 5★!", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("rate_food_${stop.id}")
                            ) {
                                Icon(Icons.Default.Star, contentDescription = "Rate 5 stars", modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isOdia) "ରେଟ୍ 5★" else "Rate 5★", fontSize = 11.sp)
                            }
                            Button(
                                onClick = {
                                    runCatching {
                                        val uri = Uri.parse("geo:${stop.latitude},${stop.longitude}?q=${stop.latitude},${stop.longitude}(${Uri.encode(stop.nameEn)})")
                                        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("navigate_food_${stop.id}")
                            ) {
                                Icon(Icons.Default.LocationOn, contentDescription = "Navigate", modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isOdia) "ମ୍ୟାପ୍" else "Map", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LocalJobsSkillAlertsSection(
    context: Context,
    state: BalasorePulseProState,
    isOdia: Boolean
) {
    var selectedType by remember { mutableStateOf("All") }
    val types = listOf("All", "Walk-In", "Full-Time", "Govt Exam", "Skill Drive")
    val filtered = remember(state.localJobs, selectedType) {
        if (selectedType == "All") state.localJobs else state.localJobs.filter { it.jobType == selectedType }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = if (isOdia) "💼 ବାଲେଶ୍ୱର ଚାକିରି, ୱାକ୍-ଇନ୍ ଓ ଦକ୍ଷତା ତାଲିମ୍"
            else "💼 Balasore Jobs, Walk-Ins & Skill Alerts",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            types.take(4).forEach { t ->
                FilterChip(
                    selected = selectedType == t,
                    onClick = { selectedType = t },
                    label = { Text(t, fontSize = 11.sp) }
                )
            }
        }
        filtered.forEach { job ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFDBEAFE)) {
                                Text(
                                    text = job.jobType,
                                    color = Color(0xFF1D4ED8),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFFEE2E2)) {
                                Text(
                                    text = "${job.daysLeft}d left • ${job.deadlineLabel}",
                                    color = Color(0xFFB91C1C),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(job.title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                        Text("${job.employer} • ${job.zone}", fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("💵 ${job.salaryOrStipend}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF059669))
                    }
                    IconButton(
                        onClick = { BalasorePulseProAutoEngine.toggleJobSaved(context, job.id) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("save_job_${job.id}")
                    ) {
                        Icon(
                            imageVector = if (job.isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (job.isSaved) "Remove bookmark" else "Save job reminder",
                            tint = if (job.isSaved) Color(0xFF2563EB) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LostFoundCommunityBoardSection(
    context: Context,
    state: BalasorePulseProState,
    isOdia: Boolean
) {
    var selectedCategory by remember { mutableStateOf("All") }
    var showComposer by remember { mutableStateOf(false) }
    var postCategory by remember { mutableStateOf("Urgent Blood") }
    var postTitle by remember { mutableStateOf("") }
    var postLocation by remember { mutableStateOf("") }
    var postPhone by remember { mutableStateOf("") }

    val categories = listOf("All", "Urgent Blood", "Lost & Found", "Community Event")
    val filtered = remember(state.communityPosts, selectedCategory) {
        if (selectedCategory == "All") state.communityPosts else state.communityPosts.filter { it.category == selectedCategory }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isOdia) "🤝 ହଜିବା-ମିଳିବା ଓ ଜରୁରୀ ରକ୍ତ ବୋର୍ଡ"
                else "🤝 Lost & Found + Urgent Needs",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { showComposer = !showComposer },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("community_board_compose_toggle_btn")
            ) {
                Text(if (showComposer) "Cancel" else "+ Post", fontSize = 12.sp)
            }
        }

        if (showComposer) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Urgent Blood", "Lost & Found", "Community Event").forEach { cat ->
                            FilterChip(
                                selected = postCategory == cat,
                                onClick = { postCategory = cat },
                                label = { Text(cat, fontSize = 10.5.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = postTitle,
                        onValueChange = { postTitle = it },
                        label = { Text("Headline (e.g., A+ Blood needed at DHH)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("community_post_title_input")
                    )
                    OutlinedTextField(
                        value = postLocation,
                        onValueChange = { postLocation = it },
                        label = { Text("Balasore Area / Hospital") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = postPhone,
                        onValueChange = { postPhone = it },
                        label = { Text("Contact Phone") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (postTitle.isNotBlank()) {
                                BalasorePulseProAutoEngine.addCommunityPost(
                                    context = context,
                                    category = postCategory,
                                    title = postTitle,
                                    details = "Posted by verified Baleshwar 360 resident",
                                    location = postLocation,
                                    contactPhone = postPhone
                                )
                                postTitle = ""
                                postLocation = ""
                                postPhone = ""
                                showComposer = false
                                Toast.makeText(context, "Posted to Balasore Community Board!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("community_post_submit_btn")
                    ) {
                        Text("Publish Alert")
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat, fontSize = 10.5.sp) }
                )
            }
        }

        filtered.forEach { post ->
            val badgeBg = when (post.category) {
                "Urgent Blood" -> Color(0xFFFEE2E2)
                "Lost & Found" -> Color(0xFFFEF3C7)
                else -> Color(0xFFDBEAFE)
            }
            val badgeFg = when (post.category) {
                "Urgent Blood" -> Color(0xFFB91C1C)
                "Lost & Found" -> Color(0xFF92400E)
                else -> Color(0xFF1D4ED8)
            }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                            Text(
                                text = post.category,
                                color = badgeFg,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(post.postedAtLabel, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(post.title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    Text(post.details, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("📍 ${post.location}", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${post.contactPhone}")).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(dial)
                                }
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Default.Call, contentDescription = "Call contact", modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(post.contactPhone, fontSize = 11.5.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun BlockGramPanchayatSection(
    context: Context,
    state: BalasorePulseProState,
    isOdia: Boolean
) {
    val pinned = state.blocks.firstOrNull { it.id == state.pinnedBlockId } ?: state.blocks.first()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = if (isOdia) "🏛️ ବାଲେଶ୍ୱର ୧୨ ବ୍ଲକ୍ ଓ ଗ୍ରାମ ପଞ୍ଚାୟତ ଟ୍ରାକର୍"
            else "🏛️ All 12 Balasore Blocks & Municipal Tracker",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp
        )
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isOdia) "📌 ଆପଣଙ୍କ ପିନ୍ ବ୍ଲକ୍: ${pinned.nameOd} (${pinned.gramPanchayatsCount} GP)"
                    else "📌 Pinned Home Block: ${pinned.nameEn} (${pinned.gramPanchayatsCount} Gram Panchayats)",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.5.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "🌤️ ${pinned.weatherNote}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "📢 ${pinned.civicNotice}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        state.blocks.forEach { block ->
            val isPinned = block.id == state.pinnedBlockId
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(
                    width = if (isPinned) 1.5.dp else 1.dp,
                    color = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${if (isOdia) block.nameOd else block.nameEn} • ${block.gramPanchayatsCount} GPs",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp
                            )
                            Text(block.weatherNote, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isPinned) {
                            Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFD1FAE5)) {
                                Text(
                                    text = "✓ Pinned",
                                    color = Color(0xFF065F46),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    BalasorePulseProAutoEngine.pinHomeBlock(context, block.id)
                                    Toast.makeText(context, "Pinned ${block.nameEn} Block!", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pin_block_${block.id}")
                            ) {
                                Icon(Icons.Default.PushPin, contentDescription = "Pin block", modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Pin", fontSize = 11.sp)
                            }
                        }
                    }
                    Text(block.civicNotice, fontSize = 12.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (block.isCoastalOrFloodProne) "🌊 Coastal/River Watch Zone" else "🌳 Inland Block Zone",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "📞 BDO: ${block.bdoHelpline}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ExploreBalasorePassportSection(
    context: Context,
    state: BalasorePulseProState,
    isOdia: Boolean
) {
    val collected = state.heritageStamps.count { it.isCollected }
    val total = state.heritageStamps.size.coerceAtLeast(1)
    val points = state.heritageStamps.filter { it.isCollected }.sumOf { it.points }
    val rank = when {
        collected >= 7 -> "🏆 Baleshwar Legend"
        collected >= 4 -> "🌟 Kalinga Explorer"
        collected >= 1 -> "🌊 Coastal Traveller"
        else -> "🧭 New Explorer"
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isOdia) "🛂 ବାଲେଶ୍ୱର ଐତିହ୍ୟ ପାସପୋର୍ଟ" else "🛂 Explore Balasore Heritage Passport",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "$points pts",
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text("$rank • $collected / $total Landmarks Stamped", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                LinearProgressIndicator(
                    progress = { collected.toFloat() / total.toFloat() },
                    modifier = Modifier.fillMaxWidth().height(8.dp)
                )
            }
        }

        state.heritageStamps.forEach { stamp ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (stamp.isCollected) Color(0xFFECFDF5) else MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(
                    1.dp,
                    if (stamp.isCollected) Color(0xFF10B981) else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stamp.badgeEmoji, fontSize = 26.sp)
                        Column {
                            Text(
                                text = if (isOdia) stamp.landmarkOd else stamp.landmarkEn,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                color = if (stamp.isCollected) Color(0xFF065F46) else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${stamp.zone} • +${stamp.points} pts" +
                                    if (stamp.isCollected && stamp.collectedDateLabel.isNotBlank()) " • ${stamp.collectedDateLabel}" else "",
                                fontSize = 11.sp,
                                color = if (stamp.isCollected) Color(0xFF047857) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = { BalasorePulseProAutoEngine.toggleHeritageStamp(context, stamp.id) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (stamp.isCollected) Color(0xFF059669) else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("passport_stamp_${stamp.id}")
                    ) {
                        Text(
                            text = if (stamp.isCollected) "Stamped ✓" else "Check In",
                            fontSize = 11.5.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun OfflineEmergencyPackSection(
    context: Context,
    state: BalasorePulseProState,
    isOdia: Boolean
) {
    val scope = rememberCoroutineScope()
    var isDownloading by remember { mutableStateOf(false) }
    val pack = state.offlineEmergencyPack

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (pack.isDownloaded) Color(0xFFECFDF5) else Color(0xFFFEF2F2)
            ),
            border = BorderStroke(
                1.2.dp,
                if (pack.isDownloaded) Color(0xFF10B981) else Color(0xFFEF4444)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (pack.isDownloaded) Icons.Default.CheckCircle else Icons.Default.CloudDownload,
                        contentDescription = null,
                        tint = if (pack.isDownloaded) Color(0xFF059669) else Color(0xFFDC2626),
                        modifier = Modifier.size(26.dp)
                    )
                    Column {
                        Text(
                            text = if (isOdia) "🛡️ ୧-ଟ୍ୟାପ୍ ଅଫଲାଇନ୍ ଜରୁରୀକାଳୀନ ପ୍ୟାକ୍"
                            else "🛡️ 1-Tap Offline Cyclone & Flood Pack",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = if (pack.isDownloaded) Color(0xFF065F46) else Color(0xFF991B1B)
                        )
                        Text(
                            text = "${pack.downloadedAtLabel} • Bundle size ${pack.packSizeLabel}",
                            fontSize = 11.5.sp,
                            color = if (pack.isDownloaded) Color(0xFF047857) else Color(0xFFB91C1C)
                        )
                    }
                }

                Text(
                    text = "• ${pack.sheltersCachedCount} Balasore Cyclone Shelters (GPS coordinates & capacities)\n" +
                        "• ${pack.helplinesCachedCount} Verified Emergency Helplines (112, 1077, 108, Coast Guard, Flood Room)\n" +
                        "• Offline OSM Map Cache Config: ${pack.mapZonesCachedLabel}\n" +
                        "• First-Aid, Snakebite Anti-Venom & Cyclone Evacuation Checklists",
                    fontSize = 12.sp,
                    color = Color(0xFF1E293B),
                    lineHeight = 18.sp
                )

                Button(
                    onClick = {
                        if (!isDownloading) {
                            isDownloading = true
                            scope.launch {
                                BalasorePulseProAutoEngine.downloadOfflineEmergencyPack(context)
                                isDownloading = false
                                Toast.makeText(
                                    context,
                                    "Offline Emergency Pack saved for zero-network access!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (pack.isDownloaded) Color(0xFF059669) else Color(0xFFDC2626)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("download_offline_emergency_pack_btn")
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Caching Offline Pack...")
                    } else {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (pack.isDownloaded) {
                                if (isOdia) "ଅଫଲାଇନ୍ ପ୍ୟାକ୍ ଅପଡେଟ୍ କରନ୍ତୁ ✓" else "Re-Sync Offline Pack ✓"
                            } else {
                                if (isOdia) "୧-ଟ୍ୟାପ୍ ଅଫଲାଇନ୍ ପ୍ୟାକ୍ ଡାଉନଲୋଡ୍" else "Download 1-Tap Offline Pack"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
