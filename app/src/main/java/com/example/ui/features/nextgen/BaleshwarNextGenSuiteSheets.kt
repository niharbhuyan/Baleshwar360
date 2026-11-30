package com.example.ui.features.nextgen

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import java.util.Locale

private fun openGoogleMapsNavigation(context: Context, lat: Double, lon: Double, label: String) {
    val uri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lon&travelmode=driving")
    val intent = Intent(Intent.ACTION_VIEW, uri)
    runCatching { context.startActivity(intent) }
}

private fun dialPhoneNumberZeroPermission(context: Context, phone: String) {
    val clean = phone.filter { it.isDigit() || it == '+' }
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
    runCatching { context.startActivity(intent) }
}

// ============================================================================
// 1. SUBARNAREKHA & BUDHABALANGA FLOOD & CYCLONE EARLY-WARNING TRACKER
// ============================================================================

private data class BlockEvacuationRoute(
    val blockId: String,
    val blockNameEn: String,
    val blockNameOd: String,
    val riverBasin: String,
    val alertLevel: String,
    val currentGaugeMeters: Double,
    val dangerLevelMeters: Double,
    val primaryRouteEn: String,
    val primaryRouteOd: String,
    val shelterName: String,
    val shelterCapacity: Int,
    val helpline: String,
    val shelterLat: Double,
    val shelterLon: Double
)

@Composable
fun SubarnarekhaBudhabalangaEarlyWarningSheet(
    language: AppLanguage,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA

    val blockRoutes = remember {
        listOf(
            BlockEvacuationRoute(
                blockId = "BHOGRAI",
                blockNameEn = "Bhograi Block (Lower Subarnarekha)",
                blockNameOd = "ଭୋଗରାଇ ବ୍ଲକ (ସୁବର୍ଣ୍ଣରେଖା ଅବବାହିକା)",
                riverBasin = "Subarnarekha @ Rajghat",
                alertLevel = "WATCH",
                currentGaugeMeters = 8.92,
                dangerLevelMeters = 10.36,
                primaryRouteEn = "Kamarda → Jaleswar-Chandaneshwar SH-57 High Embankment → Bhograi Multipurpose Cyclone Shelter",
                primaryRouteOd = "କମର୍ଦ୍ଦା → ଜଳେଶ୍ୱର-ଚନ୍ଦନେଶ୍ୱର SH-57 ଉଚ୍ଚ ବନ୍ଧ → ଭୋଗରାଇ ବହୁମୁଖୀ ବାତ୍ୟା ଆଶ୍ରୟସ୍ଥଳୀ",
                shelterName = "Bhograi OSDMA Multipurpose Cyclone Shelter, Chandaneshwar",
                shelterCapacity = 1200,
                helpline = "06781-232244",
                shelterLat = 21.6318,
                shelterLon = 87.4312
            ),
            BlockEvacuationRoute(
                blockId = "BALIAPAL",
                blockNameEn = "Baliapal Block (Subarnarekha Floodplain)",
                blockNameOd = "ବାଲିଆପାଳ ବ୍ଲକ (ସୁବର୍ଣ୍ଣରେଖା ତଳିଆ ଅଞ୍ଚଳ)",
                riverBasin = "Subarnarekha @ Rajghat",
                alertLevel = "WATCH",
                currentGaugeMeters = 8.92,
                dangerLevelMeters = 10.36,
                primaryRouteEn = "Jamkunda / Pratappur → Baliapal College Elevated Arterial → Baliapal OSDMA Shelter Tower",
                primaryRouteOd = "ଜାମକୁଣ୍ଡା / ପ୍ରତାପପୁର → ବାଲିଆପାଳ କଲେଜ ଉଚ୍ଚ ରାସ୍ତା → ବାଲିଆପାଳ ବାତ୍ୟା ଆଶ୍ରୟସ୍ଥଳୀ",
                shelterName = "Baliapal High School OSDMA Cyclone & Flood Shelter",
                shelterCapacity = 1050,
                helpline = "06781-253210",
                shelterLat = 21.6485,
                shelterLon = 87.2820
            ),
            BlockEvacuationRoute(
                blockId = "BASTA",
                blockNameEn = "Basta Block (Jalaka & Subarnarekha Corridor)",
                blockNameOd = "ବସ୍ତା ବ୍ଲକ (ଜଳକା ଓ ସୁବର୍ଣ୍ଣରେଖା ଅବବାହିକା)",
                riverBasin = "Jalaka @ Mathani / Subarnarekha",
                alertLevel = "ADVISORY",
                currentGaugeMeters = 5.45,
                dangerLevelMeters = 6.50,
                primaryRouteEn = "Mathani Lowlands → Basta NH-16 Flyover Ramp → Basta Model Cyclone Shelter",
                primaryRouteOd = "ମଥାନୀ ତଳିଆ ଅଞ୍ଚଳ → ବସ୍ତା NH-16 ଫ୍ଲାଏଓଭର → ବସ୍ତା ଆଦର୍ଶ ବାତ୍ୟା ଆଶ୍ରୟସ୍ଥଳୀ",
                shelterName = "Basta NH-16 Multipurpose Disaster Shelter",
                shelterCapacity = 950,
                helpline = "06781-235222",
                shelterLat = 21.6902,
                shelterLon = 87.0628
            ),
            BlockEvacuationRoute(
                blockId = "SADAR",
                blockNameEn = "Balasore Sadar & Chandipur Coast (Budhabalanga)",
                blockNameOd = "ବାଲେଶ୍ୱର ସଦର ଓ ଚାନ୍ଦିପୁର ଉପକୂଳ (ବୁଢ଼ାବଳଙ୍ଗ)",
                riverBasin = "Budhabalanga @ NH-16 Govindpur",
                alertLevel = "NORMAL",
                currentGaugeMeters = 6.18,
                dangerLevelMeters = 8.13,
                primaryRouteEn = "Balaramgadi / Parikhi → Chandipur DRDO Four-Lane Road → Remuna / ITI Square Shelter",
                primaryRouteOd = "ବଳରାମଗଡ଼ି / ପରିଖି → ଚାନ୍ଦିପୁର ୪-ଲେନ୍ ରାସ୍ତା → ଆଇଟିଆଇ ଛକ ବାତ୍ୟା ଆଶ୍ରୟସ୍ଥଳୀ",
                shelterName = "Chandipur Parikhi OSDMA Coastal Cyclone Shelter",
                shelterCapacity = 1400,
                helpline = "06782-262004",
                shelterLat = 21.4512,
                shelterLon = 87.0085
            )
        )
    }

    var selectedBlock by remember { mutableStateOf(blockRoutes.first()) }
    val checkedItems = remember { mutableStateListOf("kit_water", "kit_torch") }

    val checklist = remember {
        listOf(
            "kit_water" to ("3-Day Drinking Water & Dry Chuda/Gur Ration" to "୩ ଦିନର ପାନୀୟ ଜଳ ଓ ଶୁଖିଲା ଚୁଡ଼ା/ଗୁଡ଼ ଖାଦ୍ୟ"),
            "kit_torch" to ("Charged Powerbank, Solar Torch & FM Radio" to "ଚାର୍ଜ ହୋଇଥିବା ପାୱାରବ୍ୟାଙ୍କ, ଟର୍ଚ୍ଚ ଓ ରେଡିଓ"),
            "kit_docs" to ("Aadhaar, Land Records & Medicines in Waterproof Bag" to "ଜଳরোধୀ ବ୍ୟାଗରେ ଆଧାର କାର୍ଡ ଓ ଜରୁରୀ ଔଷଧ"),
            "kit_cattle" to ("Untie Livestock & Move Fishing Boats Above High-Tide Line" to "ଗୃହପାଳିତ ପଶୁ ଓ ଡଙ୍ଗାକୁ ସୁରକ୍ଷିତ ଉଚ୍ଚ ସ୍ଥାନରେ ରଖନ୍ତୁ"),
            "kit_sos" to ("Save Balasore Collectorate DEOC Helpline (06782-262004)" to "ଜିଲ୍ଲା ଜରୁରୀକାଳୀନ ନିୟନ୍ତ୍ରଣ କକ୍ଷ ନମ୍ବର (06782-262004) ସେଭ୍ କରନ୍ତୁ")
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("flood_cyclone_early_warning_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isOdia) "ସୁବର୍ଣ୍ଣରେଖା ଓ ବୁଢ଼ାବଳଙ୍ଗ ବନ୍ୟା-ବାତ୍ୟା ସତର୍କତା" else "Subarnarekha & Budhabalanga Early-Warning Tracker",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )
                Text(
                    text = if (isOdia) "ରାଜଘାଟ ଓ ଗୋବିନ୍ଦପୁର ନଦୀ ଜଳস্তର • ବ୍ଲକ ସ୍ଥାନାନ୍ତର ମାର୍ଗ" else "Live River Gauges • Block Evacuation Routes • Offline Readiness",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }

        // Dual River Gauge Telemetry Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("SUBARNAREKHA (RAJGHAT)", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFB45309))
                    Text("8.92 m", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color(0xFF92400E))
                    Text("Warning: 9.45m • Danger: 10.36m", fontSize = 10.5.sp, color = Color(0xFF78350F))
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (8.92f / 10.36f).coerceIn(0f, 1f) },
                        color = Color(0xFFD97706),
                        trackColor = Color(0xFFFDE68A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFECFDF5)),
                border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("BUDHABALANGA (GOVINDPUR)", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF047857))
                    Text("6.18 m", fontSize = 20.sp, fontWeight = FontWeight.Black, color = Color(0xFF065F46))
                    Text("Warning: 7.21m • Danger: 8.13m", fontSize = 10.5.sp, color = Color(0xFF064E3B))
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (6.18f / 8.13f).coerceIn(0f, 1f) },
                        color = Color(0xFF059669),
                        trackColor = Color(0xFFA7F3D0),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
            }
        }

        // Block Selector Chips
        Text(
            text = if (isOdia) "ବ୍ଲକ ଅନୁଯାୟୀ ସୁରକ୍ଷିତ ସ୍ଥାନାନ୍ତର ମାର୍ଗ ଚୟନ କରନ୍ତୁ:" else "Select Block Evacuation Corridor:",
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            blockRoutes.forEach { route ->
                FilterChip(
                    selected = selectedBlock.blockId == route.blockId,
                    onClick = { selectedBlock = route },
                    label = {
                        Text(
                            text = route.blockId,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                )
            }
        }

        // Active Block Evacuation Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isOdia) selectedBlock.blockNameOd else selectedBlock.blockNameEn,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFFEF3C7)
                    ) {
                        Text(
                            text = selectedBlock.alertLevel,
                            color = Color(0xFFB45309),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = if (isOdia) "🛣️ ସ୍ଥାନାନ୍ତର ମାର୍ଗ: ${selectedBlock.primaryRouteOd}" else "🛣️ Evacuation Corridor: ${selectedBlock.primaryRouteEn}",
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
                Text(
                    text = "🏢 Nearest OSDMA Shelter: ${selectedBlock.shelterName} (Capacity: ${selectedBlock.shelterCapacity} citizens)",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            openGoogleMapsNavigation(
                                context,
                                selectedBlock.shelterLat,
                                selectedBlock.shelterLon,
                                selectedBlock.shelterName
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isOdia) "ଆଶ୍ରୟସ୍ଥଳୀ ମାର୍ଗ" else "Navigate to Shelter", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = { dialPhoneNumberZeroPermission(context, selectedBlock.helpline) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("DEOC ${selectedBlock.helpline}", fontSize = 12.sp)
                    }
                }
            }
        }

        // Offline Cyclone & Flood Readiness Checklist
        Text(
            text = if (isOdia) "অଫଲାଇନ୍ ବାତ୍ୟା ଓ ବନ୍ୟା ପ୍ରସ୍ତୁତି ତାଲିକା (${checkedItems.size}/${checklist.size})" else "Offline Cyclone & Flood Readiness Checklist (${checkedItems.size}/${checklist.size})",
            fontWeight = FontWeight.Bold,
            fontSize = 13.5.sp
        )
        checklist.forEach { (id, labels) ->
            val checked = checkedItems.contains(id)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (checked) Color(0xFFECFDF5) else MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, if (checked) Color(0xFF6EE7B7) else MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        if (checked) checkedItems.remove(id) else checkedItems.add(id)
                    }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (checked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (checked) Color(0xFF059669) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (isOdia) labels.second else labels.first,
                        fontSize = 13.sp,
                        fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal,
                        color = if (checked) Color(0xFF065F46) else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

// ============================================================================
// 2. BALASORE LOCAL HAAT, GI CRAFTS & CULINARY GUIDE
// ============================================================================

private data class HaatCraftCulinaryItem(
    val id: String,
    val nameEn: String,
    val nameOd: String,
    val category: String, // "CULINARY", "GI_CRAFT", "WEEKLY_HAAT"
    val hubLocation: String,
    val marketDays: String,
    val priceRange: String,
    val descriptionEn: String,
    val descriptionOd: String,
    val artisanContact: String,
    val lat: Double,
    val lon: Double
)

@Composable
fun BalasoreHaatGiCraftsCulinarySheet(
    language: AppLanguage,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA
    var selectedCategory by remember { mutableStateOf("ALL") }

    val items = remember {
        listOf(
            HaatCraftCulinaryItem(
                id = "remuna_khira_gaja",
                nameEn = "Remuna Khira Gaja & Amruta Keli Bhog",
                nameOd = "ରେମୁଣା କ୍ଷୀର ଗଜା ଓ ଅମୃତ କେଳି ଭୋଗ",
                category = "CULINARY",
                hubLocation = "Khirachora Gopinatha Temple Precinct, Remuna",
                marketDays = "Daily • Fresh Hot Batches at 11:30 AM & 06:30 PM",
                priceRange = "₹160 – ₹280 / kg",
                descriptionEn = "Authentic condensed-milk Khira Gaja and temple Amruta Keli prepared in traditional iron kadhais by hereditary Remuna sweet artisans.",
                descriptionOd = "ରେମୁଣା କ୍ଷୀରଚୋରା ଗୋପୀନାଥ ମନ୍ଦିର ନିକଟରେ ପାରମ୍ପରିକ ପଦ୍ଧତିରେ ପ୍ରସ୍ତୁତ ପ୍ରସିଦ୍ଧ କ୍ଷୀର ଗଜା ଓ ଅମୃତ କେଳି।",
                artisanContact = "06782-274210",
                lat = 21.5292,
                lon = 86.8711
            ),
            HaatCraftCulinaryItem(
                id = "nilagiri_stone_carving",
                nameEn = "Nilagiri Black-Chlorite & Soapstone Carving",
                nameOd = "ନୀଳଗିରି ପଥର ଖୋଦେଇ ଶିଳ୍ପ",
                category = "GI_CRAFT",
                hubLocation = "Baulagadia & Santaragadia Artisan Cluster, Nilagiri",
                marketDays = "Daily Workshop Visits (08:00 AM – 06:00 PM)",
                priceRange = "₹350 – ₹8,500",
                descriptionEn = "Centuries-old Kalinga stone sculptures, temple lamps, and fine kitchenware hand-carved by over 400 master artisan families in Baulagadia.",
                descriptionOd = "ନୀଳଗିରିର ବଉଳଗଡ଼ିଆ ଗ୍ରାମରେ ଶିଳ୍ପୀମାନଙ୍କ ଦ୍ୱାରା ହାତରେ ତିଆରି ସୁନ୍ଦର ପଥର ମୂର୍ତ୍ତି ଓ ବାସନକୁସନ।",
                artisanContact = "06782-233145",
                lat = 21.4622,
                lon = 86.7715
            ),
            HaatCraftCulinaryItem(
                id = "mirzapur_bell_metal",
                nameEn = "Remuna & Mirzapur Kansa / Brass & Bell-Metal",
                nameOd = "ରେମୁଣା ଓ ମିର୍ଜାପୁର କଂସା-पित्तଳ ଶିଳ୍ପ",
                category = "GI_CRAFT",
                hubLocation = "Remuna Bell-Metal Cooperative Cluster",
                marketDays = "Monday – Saturday • Direct Foundry Sales",
                priceRange = "₹450 – ₹5,200",
                descriptionEn = "Hand-beaten bronze (Kansa) thalis, temple bells, and ceremonial lamps forged using traditional charcoal pit-kilns.",
                descriptionOd = "ପାରମ୍ପରିକ ପଦ୍ଧତିରେ ନିର୍ମିତ ରେମୁଣା ଓ ମିର୍ଜାପୁରର ପ୍ରସିଦ୍ଧ କଂସା ଥାଳି, ଘଣ୍ଟି ଓ ଦୀପ।",
                artisanContact = "06782-274512",
                lat = 21.5260,
                lon = 86.8740
            ),
            HaatCraftCulinaryItem(
                id = "jaleswar_sabai_bamboo",
                nameEn = "Jaleswar & Baliapal Sabai Grass & Bamboo Weaves",
                nameOd = "ଜଳେଶ୍ୱର ଓ ବାଲିଆପାଳ ସବାଇ ଘାସ ଓ ବାଉଁଶ ଶିଳ୍ପ",
                category = "GI_CRAFT",
                hubLocation = "Mission Shakti Craft Haat, Jaleswar & Baliapal",
                marketDays = "Wednesday & Saturday Haat Days",
                priceRange = "₹120 – ₹1,400",
                descriptionEn = "Eco-friendly handwoven Sabai grass baskets, table runners, and bamboo household crafts produced by Women Self-Help Groups.",
                descriptionOd = "ମହିଳା ସ୍ୱୟଂ ସହାୟକ ଗୋଷ୍ଠୀ ଦ୍ୱାରା ପ୍ରସ୍ତୁତ ପରିବେଶ ଅନୁକୂଳ ସବାଇ ଘାସ ଓ ବାଉଁଶ ଟୋକେଇ ଏବଂ ଗୃହ ସଜ୍ଜା ସାମଗ୍ରୀ।",
                artisanContact = "06781-222318",
                lat = 21.7924,
                lon = 87.2215
            ),
            HaatCraftCulinaryItem(
                id = "chandipur_coastal_seafood_muan",
                nameEn = "Chandipur Mud Crab, Hilsa & Baleswari Kadamba Muan",
                nameOd = "ଚାନ୍ଦିପୁର କଙ୍କଡ଼ା, ଇଲିଶି ଓ ବାଲେଶ୍ୱରୀ କଦମ୍ବ ମୁଆଁ",
                category = "CULINARY",
                hubLocation = "Balaramgadi Landing Center & Motiganj Sweet Bazaar",
                marketDays = "Daily Morning Landing (06:30 AM) & Evening Bazaar",
                priceRange = "₹90 – ₹750",
                descriptionEn = "Fresh estuary mud crabs and Subarnarekha Hilsa paired with crisp jaggery-puffed rice Baleswari Kadamba Muan from Motiganj Bazaar.",
                descriptionOd = "ବଳରାମଗଡ଼ିର ତାଜା ସମୁଦ୍ର କଙ୍କଡ଼ା ଓ ଇଲିଶି ମାଛ ସହିତ ମୋତିଗଞ୍ଜ ବଜାରର ପ୍ରସିଦ୍ଧ ଗୁଡ଼ ମୁଆଁ।",
                artisanContact = "06782-262890",
                lat = 21.4648,
                lon = 87.0321
            ),
            HaatCraftCulinaryItem(
                id = "motiganj_remuna_weekly_haat",
                nameEn = "Remuna & Rupsa Weekly Rural Haat",
                nameOd = "ରେମୁଣା ଓ ରୂପ୍ସା ସାପ୍ତାହିକ ଗ୍ରାମୀଣ ହାଟ",
                category = "WEEKLY_HAAT",
                hubLocation = "Remuna Golei Haat Ground & Rupsa Junction Bazaar",
                marketDays = "Every Tuesday, Friday & Sunday (06:00 AM – 02:00 PM)",
                priceRange = "Farm-direct wholesale & retail",
                descriptionEn = "Bustling farmer and artisan market featuring fresh betel leaves (Baleswari Paan), aromatic Gobindabhog rice, palm jaggery, and terracotta pottery.",
                descriptionOd = "ମଙ୍ଗଳବାର, ଶୁକ୍ରବାର ଓ ରବିବାର ବସୁଥିବା ପାରମ୍ପରିକ ହାଟ ଯେଉଁଠାରେ ତାଜା ପାନ, ଚାଉଳ ଓ ମାଟି ପାତ୍ର ମିଳେ।",
                artisanContact = "06782-262110",
                lat = 21.5180,
                lon = 86.8890
            )
        )
    }

    val filtered = remember(selectedCategory, items) {
        if (selectedCategory == "ALL") items else items.filter { it.category == selectedCategory }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("haat_gi_crafts_culinary_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isOdia) "ବାଲେଶ୍ୱର ହାଟ, GI ହସ୍ତশିଳ୍ପ ଓ ଖାଦ୍ୟ ଗାଇଡ୍" else "Balasore Local Haat, GI Crafts & Culinary Guide",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )
                Text(
                    text = if (isOdia) "ରେମୁଣା କ୍ଷୀର ଗଜା • ନୀଳଗିରି ପଥର ଶିଳ୍ପ • କଂସା ଓ ସାପ୍ତାହିକ ହାଟ" else "Authentic Delicacies • Artisan Clusters • Weekly Haat Schedule",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }

        // Category Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "ALL" to (if (isOdia) "ସମସ୍ତ (6)" else "All (6)"),
                "CULINARY" to (if (isOdia) "🍛 ଖାଦ୍ୟ ଓ ମିଠା" else "🍛 Culinary & Sweets"),
                "GI_CRAFT" to (if (isOdia) "🏺 GI ହସ୍ତଶିଳ୍ପ" else "🏺 GI & Heritage Crafts"),
                "WEEKLY_HAAT" to (if (isOdia) "🧺 ସାପ୍ତାହିକ ହାଟ" else "🧺 Weekly Haats")
            ).forEach { (key, label) ->
                FilterChip(
                    selected = selectedCategory == key,
                    onClick = { selectedCategory = key },
                    label = { Text(label, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                )
            }
        }

        filtered.forEach { item ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isOdia) item.nameOd else item.nameEn,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFFFEF3C7)
                        ) {
                            Text(
                                text = item.priceRange,
                                color = Color(0xFFB45309),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = "📍 ${item.hubLocation} • 🗓️ ${item.marketDays}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = if (isOdia) item.descriptionOd else item.descriptionEn,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { openGoogleMapsNavigation(context, item.lat, item.lon, item.nameEn) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isOdia) "ମ୍ୟାପ୍ ଓ ଦିଗ" else "Workshop Map", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { dialPhoneNumberZeroPermission(context, item.artisanContact) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isOdia) "ଶିଳ୍ପୀ ସମ୍ପର୍କ" else "Contact Guild", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 3. CITIZEN WARD SCORECARD & BEFORE/AFTER RESOLUTION WALL
// ============================================================================

private data class WardAccountabilityScore(
    val rank: Int,
    val wardNumber: String,
    val localityEn: String,
    val localityOd: String,
    val resolvedPercent: Int,
    val avgResolutionHours: Int,
    val resolvedCount: Int,
    val pendingCount: Int,
    val recentBeforeSummary: String,
    val recentAfterSummary: String
)

@Composable
fun CitizenWardScorecardResolutionWallSheet(
    language: AppLanguage,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOdia = language == AppLanguage.ODIA
    var showAfterView by remember { mutableStateOf(true) }

    val wards = remember {
        listOf(
            WardAccountabilityScore(
                rank = 1,
                wardNumber = "Ward 12",
                localityEn = "Station Square & OT Road Commercial Corridor",
                localityOd = "ଷ୍ଟେସନ ଛକ ଓ ଓଟି ରୋଡ୍",
                resolvedPercent = 94,
                avgResolutionHours = 18,
                resolvedCount = 47,
                pendingCount = 3,
                recentBeforeSummary = "BEFORE: Waterlogged storm drain & broken slab near Balasore Railway Station entry gate.",
                recentAfterSummary = "AFTER (16h SLA): Precast RCC drain slab installed and high-pressure desilting completed by Municipal Jetting Unit."
            ),
            WardAccountabilityScore(
                rank = 2,
                wardNumber = "Ward 07",
                localityEn = "Fakir Mohan College Golei & Mallikashpur",
                localityOd = "ଏଫ.ଏମ କଲେଜ ଗୋଲେଇ ଓ ମଲ୍ଲିକାଶପୁର",
                resolvedPercent = 91,
                avgResolutionHours = 22,
                resolvedCount = 39,
                pendingCount = 4,
                recentBeforeSummary = "BEFORE: Dark street stretch due to 4 non-functional LED streetlight poles near FM College Hostel road.",
                recentAfterSummary = "AFTER (19h SLA): All 4 smart 45W LED luminaires & timer relays replaced and verified via night patrol photo."
            ),
            WardAccountabilityScore(
                rank = 3,
                wardNumber = "Ward 15",
                localityEn = "Remuna Golei & Industrial Estate Approach",
                localityOd = "ରେମୁଣା ଗୋଲେଇ ଓ ଶିଳ୍ପାଞ୍ଚଳ ରାସ୍ତା",
                resolvedPercent = 87,
                avgResolutionHours = 29,
                resolvedCount = 33,
                pendingCount = 5,
                recentBeforeSummary = "BEFORE: Deep monsoon pothole cluster on Remuna Golei service road causing two-wheeler skids.",
                recentAfterSummary = "AFTER (28h SLA): Cold-mix bituminous mastic patching and reflective thermoplastic edge marking completed."
            ),
            WardAccountabilityScore(
                rank = 4,
                wardNumber = "Ward 19",
                localityEn = "Sahadevkhunta Bus Stand & Motiganj Market",
                localityOd = "ସହଦେବଖୁଣ୍ଟା ବସ୍ ଷ୍ଟାଣ୍ଡ ଓ ମୋତିଗଞ୍ଜ ବଜାର",
                resolvedPercent = 83,
                avgResolutionHours = 34,
                resolvedCount = 41,
                pendingCount = 8,
                recentBeforeSummary = "BEFORE: Overflowing secondary garbage bin near vegetable mandi entrance after Sunday Haat.",
                recentAfterSummary = "AFTER (12h SLA): Cleared by Swachh Soto hopper tipper and twin covered compactor bins deployed."
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("citizen_ward_scorecard_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isOdia) "ୱାର୍ଡ ସ୍କୋରକାର୍ଡ ଓ ସମାଧାନ ପ୍ରମାଣ ୱାଲ୍" else "Citizen Ward Scorecard & Before/After Wall",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )
                Text(
                    text = if (isOdia) "ବାଲେଶ୍ୱର ପୌରପାଳିକା ୩୧ ୱାର୍ଡର Civic Eye ସମାଧାନ ମାନ୍ୟତା" else "Balasore Municipality Ward Accountability & Verified Repair Proof",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }

        // Before / After Comparison Toggle Banner
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (showAfterView) Color(0xFFECFDF5) else Color(0xFFFEF2F2)
            ),
            border = BorderStroke(1.dp, if (showAfterView) Color(0xFF6EE7B7) else Color(0xFFFECACA)),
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
                        text = if (showAfterView) "✅ Showing Verified AFTER Repair Proof" else "⚠️ Showing Reported BEFORE Defect State",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        color = if (showAfterView) Color(0xFF065F46) else Color(0xFF991B1B)
                    )
                    Text(
                        text = if (isOdia) "ପୂର୍ବ ଓ ପରବର୍ତ୍ତୀ ସ୍ଥିତି ତୁଳନା କରିବାକୁ ବଟନ୍ ଦବାନ୍ତୁ" else "Tap to toggle Before vs. After repair inspection logs across top wards",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showAfterView = !showAfterView },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (showAfterView) Color(0xFF059669) else Color(0xFFDC2626)
                    )
                ) {
                    Text(if (showAfterView) "View Before" else "View After", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        wards.forEach { ward ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF0284C7),
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("#${ward.rank}", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                }
                            }
                            Column {
                                Text(
                                    text = "${ward.wardNumber} • ${if (isOdia) ward.localityOd else ward.localityEn}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Avg SLA: ${ward.avgResolutionHours}h • ${ward.resolvedCount} Resolved / ${ward.pendingCount} Pending",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "${ward.resolvedPercent}%",
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp,
                            color = Color(0xFF059669)
                        )
                    }

                    LinearProgressIndicator(
                        progress = { ward.resolvedPercent / 100f },
                        color = Color(0xFF059669),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (showAfterView) Color(0xFFECFDF5) else Color(0xFFFEF2F2),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (showAfterView) ward.recentAfterSummary else ward.recentBeforeSummary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (showAfterView) Color(0xFF065F46) else Color(0xFF991B1B),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// 4. INTERACTIVE HERITAGE AUDIO WALKING TOURS & PASSPORT STAMPS
// ============================================================================

private data class HeritageAudioStop(
    val id: String,
    val titleEn: String,
    val titleOd: String,
    val stampBadge: String,
    val durationLabel: String,
    val storyEn: String,
    val storyOd: String,
    val lat: Double,
    val lon: Double
)

@Composable
fun HeritageAudioWalkingPassportSheet(
    language: AppLanguage,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOdia = language == AppLanguage.ODIA
    val prefs = remember { context.getSharedPreferences("balasore_heritage_passport_prefs", Context.MODE_PRIVATE) }

    val stops = remember {
        listOf(
            HeritageAudioStop(
                id = "stamp_chandipur",
                titleEn = "1. Chandipur Vanishing Sea & Horseshoe Crab Coast",
                titleOd = "୧. ଚାନ୍ଦିପୁର ଲୁଚକାଳି ସମୁଦ୍ର ଓ ନୀଳରକ୍ତ କଙ୍କଡ଼ା ଉପକୂଳ",
                stampBadge = "🌊 Vanishing Sea Explorer",
                durationLabel = "3 min Audio Walk",
                storyEn = "Welcome to Chandipur-on-Sea. Twice every day, the Bay of Bengal retreats nearly five kilometers over a gentle continental shelf, revealing living sandbars where ancient 450-million-year-old horseshoe crabs and red ghost crabs thrive.",
                storyOd = "ଚାନ୍ଦିପୁର ବେଳାଭୂମିକୁ ସ୍ୱାଗତ। ପ୍ରତିଦିନ ଦୁଇଥର ଏଠାରେ ସମୁଦ୍ର ପ୍ରାୟ ୫ କିଲୋମିଟର ପର୍ଯ୍ୟନ୍ତ ପଛକୁ ଘୁଞ୍ଚିଯାଏ ଏବଂ ବିରଳ ନୀଳରକ୍ତ କଙ୍କଡ଼ା ଓ ଲାଲ କଙ୍କଡ଼ା ଦେଖିବାକୁ ମିଳନ୍ତି।",
                lat = 21.4442,
                lon = 87.0147
            ),
            HeritageAudioStop(
                id = "stamp_remuna",
                titleEn = "2. Remuna Khirachora Gopinatha 13th-Century Sanctum",
                titleOd = "୨. ରେମୁଣା କ୍ଷୀରଚୋରା ଗୋପୀନାଥ ୧୩ଶ ଶତାବ୍ଦୀ ମନ୍ଦିର",
                stampBadge = "🛕 Amruta Keli Pilgrim",
                durationLabel = "4 min Audio Walk",
                storyEn = "Commissioned by Eastern Ganga Emperor Narasingha Deva I, this sacred shrine is celebrated across India for the legend of Lord Gopinatha hiding a pot of condensed milk Amruta Keli for saint Madhavendra Puri.",
                storyOd = "ସମ୍ରାଟ ପ୍ରଥମ ନରସିଂହ ଦେବଙ୍କ ଦ୍ୱାରା ନିର୍ମିତ ଏହି ପବିତ୍ର ପୀଠ ଭକ୍ତ ମାଧବେନ୍ଦ୍ର ପୁରୀଙ୍କ ପାଇଁ ପ୍ରଭୁ ଗୋପୀନାଥ କ୍ଷୀର ଲୁଚାଇ ରଖିଥିବା ଅମୃତ କେଳି କିମ୍ବଦନ୍ତୀ ପାଇଁ ପ୍ରସିଦ୍ଧ।",
                lat = 21.5292,
                lon = 86.8711
            ),
            HeritageAudioStop(
                id = "stamp_nilagiri",
                titleEn = "3. Nilagiri Royal Palace & Swarnachuda Foothills",
                titleOd = "୩. ନୀଳଗିରି ରାଜବାଟୀ ଓ ସ୍ୱର୍ଣ୍ଣଚୂଡ଼ ପର୍ବତ ପାଦଦେଶ",
                stampBadge = "🏰 Royal Nilagiri Historian",
                durationLabel = "3.5 min Audio Walk",
                storyEn = "Stand before the historic Nilagiri royal palace and Simhadwara gate, where Kalinga temple architecture meets princely court heritage at the foothills of the Kuldiha biosphere.",
                storyOd = "ସ୍ୱର୍ଣ୍ଣଚୂଡ଼ ପର୍ବତ ପାଦଦେଶରେ ଅବସ୍ଥିତ ଐତିହାସିକ ନୀଳଗିରି ରାଜବାଟୀ ଓ ଜଗନ୍ନାଥ ମନ୍ଦିର ଓଡ଼ିଶାର ରାଜକୀୟ ସ୍ଥାପତ୍ୟ ଓ ଇତିହାସର ଜୀବନ୍ତ ସାକ୍ଷୀ।",
                lat = 21.4622,
                lon = 86.7715
            ),
            HeritageAudioStop(
                id = "stamp_panchalingeswar",
                titleEn = "4. Panchalingeswar Perennial Stream Shrine",
                titleOd = "୪. ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ପାହାଡ଼ିଆ ଝରଣା ଶୈବ ପୀଠ",
                stampBadge = "⛰️ Nilagiri Stream Trekker",
                durationLabel = "3 min Audio Walk",
                storyEn = "Climb the shaded forest steps of the Devagiri hills to reach five natural Shiva Lingams perpetually bathed by a cool mountain stream flowing through dense Sal forests.",
                storyOd = "ନୀଳଗିରି ପର୍ବତର ସବୁଜ ବନାନୀ ମଧ୍ୟରେ ପ୍ରବାହିତ ଶୀତଳ ପାହାଡ଼ିଆ ଝରଣା ତଳେ ପୂଜା ପାଉଥିବା ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ମହାଦେବଙ୍କ ଦର୍ଶନ କରନ୍ତୁ।",
                lat = 21.4253,
                lon = 86.7441
            ),
            HeritageAudioStop(
                id = "stamp_raibania",
                titleEn = "5. Raibania Medieval Laterite Fortress Complex",
                titleOd = "୫. ରାଇବଣିଆ ମଧ୍ୟଯୁଗୀୟ ଦୁର୍ଗ",
                stampBadge = "🛡️ Eastern Frontier Guardian",
                durationLabel = "4 min Audio Walk",
                storyEn = "Explore eastern India's largest medieval laterite fort complex near the Subarnarekha frontier, built during the Eastern Ganga dynasty with moats, Jaya Chandi shrines, and watchtowers.",
                storyOd = "ସୁବର୍ଣ୍ଣରେଖା ନଦୀ କୂଳରେ ପୂର୍ବ ଗଙ୍ଗ ବଂଶ ସମୟରେ ନିର୍ମିତ ପୂର୍ବ ଭାରତର ଅନ୍ୟତମ ବୃହତ୍ତମ ମଧ୍ୟଯୁଗୀୟ ମାଙ୍କଡ଼ା ପଥର ଦୁର୍ଗ ରାଇବଣିଆ।",
                lat = 21.8410,
                lon = 87.1850
            )
        )
    }

    val collectedStamps = remember {
        mutableStateListOf<String>().apply {
            val saved = prefs.getStringSet("collected_stamps", setOf("stamp_chandipur")) ?: setOf("stamp_chandipur")
            addAll(saved)
        }
    }
    var playingStopId by remember { mutableStateOf<String?>(null) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val loc = if (isOdia) Locale.forLanguageTag("or-IN") else Locale.forLanguageTag("en-IN")
                val res = instance?.setLanguage(loc)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    instance?.setLanguage(Locale.US)
                }
            }
        }
        ttsEngine = instance
        onDispose {
            instance?.stop()
            instance?.shutdown()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("heritage_audio_walking_passport_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isOdia) "ଐତିହ୍ୟ ଅଡିଓ ଟୁର୍ ଓ ଡିଜିଟାଲ୍ ପାସପୋର୍ଟ ଷ୍ଟାମ୍ପ୍" else "Heritage Audio Walking Tours & Passport Stamps",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )
                Text(
                    text = if (isOdia) "ଓଡ଼ିଆ ଓ ଇଂରାଜୀ ଅଡିଓ କାହାଣୀ • ୫ଟି ଐତିହ୍ୟ ବ୍ୟାଜ୍ ସଂଗ୍ରହ କରନ୍ତୁ" else "Bilingual Odia & English GPS Audio Stories • Digital Explorer Passport",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }

        // Passport Progress Summary Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F3FF)),
            border = BorderStroke(1.dp, Color(0xFFDDD6FE)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isOdia) "🎖️ ଆପଣଙ୍କ ବାଲେଶ୍ୱର ୩୬୦ ପାସପୋର୍ଟ" else "🎖️ Your Baleshwar 360 Heritage Passport",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = Color(0xFF5B21B6)
                    )
                    Text(
                        text = "${collectedStamps.size} / ${stops.size} Stamps",
                        fontWeight = FontWeight.Black,
                        fontSize = 13.5.sp,
                        color = Color(0xFF6D28D9)
                    )
                }
                LinearProgressIndicator(
                    progress = { (collectedStamps.size.toFloat() / stops.size.toFloat()).coerceIn(0f, 1f) },
                    color = Color(0xFF7C3AED),
                    trackColor = Color(0xFFEDE9FE),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }

        stops.forEach { stop ->
            val isStamped = collectedStamps.contains(stop.id)
            val isPlaying = playingStopId == stop.id

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isOdia) stop.titleOd else stop.titleEn,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.5.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isStamped) Color(0xFFDCFCE7) else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = if (isStamped) "✓ ${stop.stampBadge}" else stop.durationLabel,
                                color = if (isStamped) Color(0xFF166534) else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = if (isOdia) stop.storyOd else stop.storyEn,
                        fontSize = 13.sp,
                        lineHeight = 18.5.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val tts = ttsEngine ?: return@Button
                                if (isPlaying) {
                                    tts.stop()
                                    playingStopId = null
                                } else {
                                    val loc = if (isOdia) Locale.forLanguageTag("or-IN") else Locale.forLanguageTag("en-IN")
                                    tts.setLanguage(loc)
                                    val narration = if (isOdia) stop.storyOd else stop.storyEn
                                    tts.speak(narration, TextToSpeech.QUEUE_FLUSH, null, stop.id)
                                    playingStopId = stop.id
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isPlaying) Color(0xFFDC2626) else Color(0xFF7C3AED)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.Headphones,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPlaying) {
                                    if (isOdia) "ଅଡିଓ ବନ୍ଦ" else "Stop Audio"
                                } else {
                                    if (isOdia) "ଓଡ଼ିଆ ଅଡିଓ ଶୁଣନ୍ତୁ" else "Play Audio Tour"
                                },
                                fontSize = 12.sp
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                if (isStamped) {
                                    collectedStamps.remove(stop.id)
                                } else {
                                    collectedStamps.add(stop.id)
                                }
                                prefs.edit().putStringSet("collected_stamps", collectedStamps.toSet()).apply()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isStamped) Icons.Default.Verified else Icons.Default.EmojiEvents,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isStamped) {
                                    if (isOdia) "ଷ୍ଟାମ୍ପ୍ ମିଳିଛି" else "Stamped ✓"
                                } else {
                                    if (isOdia) "ଚେକ୍-ଇନ୍ ଷ୍ଟାମ୍ପ୍" else "Claim Stamp"
                                },
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
