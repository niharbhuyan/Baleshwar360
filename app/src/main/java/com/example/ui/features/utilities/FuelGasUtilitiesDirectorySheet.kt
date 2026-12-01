package com.example.ui.features.utilities

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.data.model.AppLanguage
import com.example.data.repository.BalasoreFuelGasRepository
import com.example.data.repository.FuelGasCategory
import com.example.data.repository.FuelGasUtilityEntry
import com.example.ui.components.openInGoogleMaps
import com.example.ui.theme.LocalAppTheme

private fun dialPhoneNumber(context: Context, number: String) {
    val sanitized = number.filter { it.isDigit() || it == '+' }
    if (sanitized.isBlank()) return
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$sanitized")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}

@Composable
fun FuelGasUtilitiesPreviewCard(
    language: AppLanguage,
    onOpenDirectory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA
    val isDark = LocalAppTheme.current.isDark
    val counts = remember { BalasoreFuelGasRepository.categoryCounts() }
    val gasCount = counts[FuelGasCategory.GAS_AGENCY] ?: 0
    val pumpCount = counts[FuelGasCategory.PETROL_PUMP] ?: 0
    val cngCount = counts[FuelGasCategory.CNG_STATION] ?: 0
    val evCount = counts[FuelGasCategory.EV_CHARGING] ?: 0

    val containerBrush = if (isDark) {
        Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A)))
    } else {
        Brush.linearGradient(listOf(Color(0xFFFFF7ED), Color(0xFFFEF3C7)))
    }
    val borderColor = if (isDark) Color(0xFFFB923C).copy(alpha = 0.45f) else Color(0xFFFDBA74)
    val titleColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val subtitleColor = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenDirectory)
            .testTag("essentials_fuel_gas_directory_card"),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.5.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(containerBrush)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFEA580C)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalGasStation,
                            contentDescription = "Gas Agencies and Petrol Pumps",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isOdia) {
                                "ଗ୍ୟାସ୍ ଏଜେନ୍ସି, ପେଟ୍ରୋଲ୍ ପମ୍ପ, CNG ଓ EV"
                            } else {
                                "Gas Agencies, Petrol Pumps, CNG & EV"
                            },
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.5.sp,
                            color = titleColor
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isOdia) {
                                "ଇଣ୍ଡେନ୍, ଭାରତ ଗ୍ୟାସ୍, HP • ୨୪x୭ NH-16 ପମ୍ପ ଓ ୧୯୦୬ ହେଲ୍ପଲାଇନ୍"
                            } else {
                                "Indane, Bharatgas, HP Gas • 24x7 NH-16 Pumps, CNG & EV Chargers"
                            },
                            fontSize = 12.sp,
                            color = subtitleColor
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Open Fuel & Gas Directory",
                    tint = Color(0xFFEA580C)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FuelMetricPill("🔥", "$gasCount", if (isOdia) "ଗ୍ୟାସ୍" else "LPG", isDark, Modifier.weight(1f))
                FuelMetricPill("⛽", "$pumpCount", if (isOdia) "ପମ୍ପ" else "Pumps", isDark, Modifier.weight(1f))
                FuelMetricPill("🟢", "$cngCount", "CNG", isDark, Modifier.weight(1f))
                FuelMetricPill("⚡", "$evCount", "EV", isDark, Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenDirectory,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C)),
                    modifier = Modifier
                        .weight(1.3f)
                        .minimumInteractiveComponentSize()
                        .testTag("open_fuel_gas_directory_btn")
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isOdia) "ସମସ୍ତ ତାଲିକା ଦେଖନ୍ତୁ" else "Browse All ${BalasoreFuelGasRepository.allEntries.size}",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = { dialPhoneNumber(context, BalasoreFuelGasRepository.LPG_LEAK_EMERGENCY_NUMBER) },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFDC2626)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("fuel_card_lpg_1906_btn")
                ) {
                    Icon(Icons.Default.Warning, contentDescription = "LPG Leak Emergency 1906", modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isOdia) "ଲିକ୍ ୧୯୦୬" else "LPG SOS 1906",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun FuelMetricPill(
    emoji: String,
    value: String,
    label: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (isDark) Color(0xFF0F172A).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFFED7AA))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$emoji $value",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.5.sp,
                color = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
            )
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FuelGasUtilitiesDirectorySheet(
    language: AppLanguage,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA
    val isDark = LocalAppTheme.current.isDark

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<FuelGasCategory?>(null) }
    var selectedBlock by remember { mutableStateOf("All Blocks") }
    var only24x7 by remember { mutableStateOf(false) }
    var showHotlinesPanel by remember { mutableStateOf(true) }

    val categoryCounts = remember { BalasoreFuelGasRepository.categoryCounts() }
    val filteredEntries = remember(searchQuery, selectedCategory, selectedBlock, only24x7) {
        BalasoreFuelGasRepository.filterEntries(
            query = searchQuery,
            category = selectedCategory,
            blockOrZone = selectedBlock,
            only24x7 = only24x7
        )
    }

    val titleColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.94f)
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("fuel_gas_directory_sheet")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFEDD5)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalGasStation,
                        contentDescription = null,
                        tint = Color(0xFFEA580C),
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (isOdia) "ବାଲେଶ୍ୱର ଗ୍ୟାସ୍, ପେଟ୍ରୋଲ୍, CNG ଓ EV" else "Balasore Gas, Petrol, CNG & EV",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = titleColor
                        )
                    )
                    Text(
                        text = if (isOdia) {
                            "${BalasoreFuelGasRepository.allEntries.size}ଟି ଯାଞ୍ଚକୃତ କେନ୍ଦ୍ର • ଜିଲ୍ଲା ବ୍ୟାପୀ ତାଲିକା"
                        } else {
                            "${BalasoreFuelGasRepository.allEntries.size} Verified Stations • All Balasore Blocks & NH-16"
                        },
                        fontSize = 12.sp,
                        color = Color(0xFFEA580C),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("close_fuel_gas_sheet_btn")
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close Directory", tint = mutedColor)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = if (isOdia) {
                        "ଖୋଜନ୍ତୁ: ଇଣ୍ଡେନ୍, HP, ପେଟ୍ରୋଲ୍, CNG, EV, ସୋରୋ, ଜଳେଶ୍ୱର..."
                    } else {
                        "Search Indane, Bharatgas, HP, IOCL, CNG, EV, Soro, NH-16..."
                    },
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = "Search", tint = Color(0xFFEA580C))
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear Search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFFEA580C),
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("fuel_gas_search_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = {
                        Text(
                            text = if (isOdia) "ସମସ୍ତ (${BalasoreFuelGasRepository.allEntries.size})" else "All (${BalasoreFuelGasRepository.allEntries.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFFEA580C),
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("fuel_cat_all")
                )
            }
            items(FuelGasCategory.entries) { cat ->
                val count = categoryCounts[cat] ?: 0
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                    label = {
                        Text(
                            text = "${cat.emoji} ${if (isOdia) cat.labelOd else cat.labelEn} ($count)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFFEA580C),
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("fuel_cat_${cat.id.lowercase()}")
                )
            }
            item {
                FilterChip(
                    selected = only24x7,
                    onClick = { only24x7 = !only24x7 },
                    label = {
                        Text(
                            text = if (isOdia) "🕒 ୨୪x୭ ଖୋଲା" else "🕒 24x7 Open",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF059669),
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("fuel_filter_24x7")
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(BalasoreFuelGasRepository.blockZones) { block ->
                val isSelected = selectedBlock == block
                Surface(
                    onClick = { selectedBlock = block },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent),
                    modifier = Modifier.testTag("fuel_block_${block.lowercase().replace(" ", "_")}")
                ) {
                    Text(
                        text = block,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else mutedColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("fuel_gas_results_list"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDark) Color(0xFF2B1316) else Color(0xFFFEF2F2)
                    ),
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showHotlinesPanel = !showHotlinesPanel },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (isOdia) "LPG ଗ୍ୟାସ୍ ଲିକ୍ ଜରୁରୀକାଳୀନ: ୧୯୦୬ (୨୪x୭)" else "LPG Gas Leak Emergency: 1906 (24x7)",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.sp,
                                        color = if (isDark) Color(0xFFFECACA) else Color(0xFF991B1B)
                                    )
                                    Text(
                                        text = if (isOdia) "ଇଣ୍ଡେନ୍ / ଭାରତ ଗ୍ୟାସ୍ / HP ତ୍ୱରିତ ରିଫିଲ୍ ବୁକିଂ ନମ୍ବର" else "One-tap Indane, Bharatgas & HP Gas IVRS Refill Booking",
                                        fontSize = 11.sp,
                                        color = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                                    )
                                }
                            }
                            Button(
                                onClick = { dialPhoneNumber(context, BalasoreFuelGasRepository.LPG_LEAK_EMERGENCY_NUMBER) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("sheet_dial_lpg_1906_btn")
                            ) {
                                Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("1906", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }

                        AnimatedVisibility(visible = showHotlinesPanel) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BalasoreFuelGasRepository.officialLpgHotlines.forEach { hotline ->
                                    Surface(
                                        onClick = { dialPhoneNumber(context, hotline.ivrsBookingNumber) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isDark) Color(0xFF1E293B) else Color.White,
                                        border = BorderStroke(1.dp, Color(0xFFFECACA)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = if (isOdia) hotline.odiaBrand else hotline.brand.substringBefore(" "),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = titleColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = hotline.ivrsBookingNumber,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFFEA580C),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = if (isOdia) "${filteredEntries.size}ଟି ଫଳାଫଳ ମିଳିଲା ($selectedBlock)" else "Showing ${filteredEntries.size} locations • $selectedBlock",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = mutedColor,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }

            if (filteredEntries.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.LocalGasStation, contentDescription = null, tint = mutedColor, modifier = Modifier.size(36.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (isOdia) "କୌଣସି କେନ୍ଦ୍ର ମିଳିଲା ନାହିଁ" else "No matching stations found",
                                fontWeight = FontWeight.Bold,
                                color = titleColor
                            )
                            Text(
                                text = if (isOdia) "ଅନ୍ୟ ବ୍ଲକ୍ କିମ୍ବା ସମସ୍ତ ବର୍ଗ ବାଛନ୍ତୁ।" else "Try clearing your search or switching to All Blocks.",
                                fontSize = 12.sp,
                                color = mutedColor
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    searchQuery = ""
                                    selectedCategory = null
                                    selectedBlock = "All Blocks"
                                    only24x7 = false
                                }
                            ) {
                                Text(if (isOdia) "ଫିଲ୍ଟର୍ ରିସେଟ୍ କରନ୍ତୁ" else "Reset Filters")
                            }
                        }
                    }
                }
            } else {
                items(filteredEntries, key = { it.id }) { entry ->
                    FuelGasUtilityItemCard(
                        entry = entry,
                        isOdia = isOdia,
                        isDark = isDark,
                        onCall = { dialPhoneNumber(context, entry.phone ?: entry.bookingOrHelpline) },
                        onNavigate = {
                            openInGoogleMaps(
                                context = context,
                                latitude = entry.latitude,
                                longitude = entry.longitude,
                                label = entry.name
                            )
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FuelGasUtilityItemCard(
    entry: FuelGasUtilityEntry,
    isOdia: Boolean,
    isDark: Boolean,
    onCall: () -> Unit,
    onNavigate: () -> Unit
) {
    val accentColor = when (entry.category) {
        FuelGasCategory.GAS_AGENCY -> Color(0xFFEA580C)
        FuelGasCategory.PETROL_PUMP -> Color(0xFF0284C7)
        FuelGasCategory.CNG_STATION -> Color(0xFF16A34A)
        FuelGasCategory.EV_CHARGING -> Color(0xFF7C3AED)
        FuelGasCategory.OXYGEN_ROADSIDE -> Color(0xFFDC2626)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fuel_entry_${entry.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = if (isDark) Color(0xFF1E293B) else Color.White),
        border = BorderStroke(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFE2E8F0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = if (isDark) 0.25f else 0.12f)
                    ) {
                        Text(
                            text = "${entry.category.emoji} ${entry.brand}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = entry.blockOrZone,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                if (entry.is24x7) {
                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFDCFCE7)) {
                        Text(
                            text = "24x7",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF166534),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (isOdia) entry.odiaName else entry.name,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (isOdia) entry.name else entry.odiaName,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp).padding(top = 2.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "${entry.address} • PIN ${entry.pinCode}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AccessTime, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = entry.timings,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (entry.highlightEn.isNotBlank()) {
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = if (isOdia && entry.highlightOd.isNotBlank()) entry.highlightOd else entry.highlightEn,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                    lineHeight = 16.sp
                )
            }

            if (entry.services.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    entry.services.forEach { svc ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = svc,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val dialLabel = if (entry.phone != null) {
                    if (isOdia) "କଲ୍ (${entry.phone})" else "Call ${entry.phone}"
                } else if (entry.category == FuelGasCategory.GAS_AGENCY) {
                    if (isOdia) "ବୁକିଂ IVRS" else "Book Refill IVRS"
                } else {
                    if (isOdia) "ହେଲ୍ପଲାଇନ୍" else "Care Helpline"
                }

                OutlinedButton(
                    onClick = onCall,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accentColor),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accentColor),
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (entry.category == FuelGasCategory.EV_CHARGING) Icons.Default.ElectricBolt else Icons.Default.Call,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = dialLabel,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onNavigate,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (isOdia) "ମ୍ୟାପ୍ ରାସ୍ତା" else "Navigate",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
