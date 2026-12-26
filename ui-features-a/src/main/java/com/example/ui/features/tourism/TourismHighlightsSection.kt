package com.example.ui.features.tourism

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.R
import com.example.data.local.AppDatabase
import com.example.data.local.ReviewEntity
import com.example.data.model.AppLanguage
import com.example.ui.components.LocalUltraHd4kState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.OceanBlue
import com.example.util.BalasoreHapticHelper
import com.example.util.UltraHd4kEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * High-resolution 4K photo asset model for a Balasore Tourism Highlight site.
 */
data class HighlightPhoto4kAsset(
    val id: String,
    val url4k: String,
    @param:DrawableRes val fallbackDrawableRes: Int,
    val captionEn: String,
    val captionOr: String,
    val resolutionLabel: String = "3840×2160 4K UHD"
)

/**
 * Chronological historical milestone in a site's heritage timeline.
 */
data class HistoricalMilestone(
    val periodLabel: String,
    val titleEn: String,
    val titleOr: String,
    val detailEn: String,
    val detailOr: String
)

/**
 * Rich historical context & architectural chronicle for a Balasore Tourism Highlight.
 */
data class HistoricalContextChronicle(
    val eraBadgeEn: String,
    val eraBadgeOr: String,
    val dynastyOrPatronEn: String,
    val dynastyOrPatronOr: String,
    val narrativeEn: String,
    val narrativeOr: String,
    val architecturalNotesEn: String,
    val architecturalNotesOr: String,
    val milestones: List<HistoricalMilestone>
)

/**
 * Complete Tourism Highlight schema model pairing map marker coordinates,
 * 4K image gallery, historical context, and visitor metadata.
 */
data class TourismHighlightSite(
    val id: String,
    val slug: String,
    val nameEn: String,
    val nameOr: String,
    val category: String,
    val latitude: Double,
    val longitude: Double,
    val distanceKmFromBls: Double,
    val mapPinLabelEn: String,
    val mapPinLabelOr: String,
    val mapPinColorHex: Long,
    val shortSummaryEn: String,
    val shortSummaryOr: String,
    val timings: String,
    val entryFee: String,
    val bestSeason: String,
    val images4k: List<HighlightPhoto4kAsset>,
    val historicalContext: HistoricalContextChronicle,
    val baseRating: Double = 4.8
)

/**
 * User review record for a Balasore Tourism Highlight.
 */
data class HighlightReviewRecord(
    val id: String,
    val highlightSlug: String,
    val reviewerName: String,
    val reviewerLocality: String,
    val visitType: String,
    val rating: Int,
    val comment: String,
    val timestampMillis: Long,
    val isVerifiedVisit: Boolean = true
)

/**
 * Aggregated rating statistics and star breakdown for a Tourism Highlight.
 */
data class HighlightReviewSummary(
    val highlightSlug: String,
    val averageRating: Double,
    val reviewCount: Int,
    val starCounts: Map<Int, Int>,
    val reviews: List<HighlightReviewRecord>
)

/**
 * Canonical repository of Balasore's Tourism Highlights with map coordinates,
 * 4K imagery, historical context timelines, and seeded visitor reviews.
 */
object BalasoreTourismHighlightsCatalog {

    // Bounding box covering Balasore district sites from Kuldiha (86.62E, 21.40N) to Talsari/Raibania (87.47E, 21.92N)
    const val MIN_LAT = 21.35
    const val MAX_LAT = 21.96
    const val MIN_LON = 86.56
    const val MAX_LON = 87.53

    val highlights: List<TourismHighlightSite> = listOf(
        TourismHighlightSite(
            id = "chandipur_beach",
            slug = "chandipur-beach",
            nameEn = "Chandipur Beach (Vanishing Sea)",
            nameOr = "ଚାନ୍ଦିପୁର ବେଳାଭୂମି (ଲୁଚକାଳି ସମୁଦ୍ର)",
            category = "BEACH",
            latitude = 21.4389,
            longitude = 87.0149,
            distanceKmFromBls = 16.0,
            mapPinLabelEn = "Chandipur • 16 km E",
            mapPinLabelOr = "ଚାନ୍ଦିପୁର • ୧୬ କି.ମି.",
            mapPinColorHex = 0xFF0284C7,
            shortSummaryEn = "World-renowned tidal beach where the Bay of Bengal recedes up to 5 km twice daily, revealing an intertidal seabed home to ancient horseshoe crabs.",
            shortSummaryOr = "ବିଶ୍ୱପ୍ରସିଦ୍ଧ ବେଳାଭୂମି ଯେଉଁଠାରେ ଦିନକୁ ଦୁଇଥର ସମୁଦ୍ର ପ୍ରାୟ ୫ କି.ମି. ପଛକୁ ଘୁଞ୍ଚିଯାଏ ଏବଂ ବିରଳ ଅଶ୍ୱଖୁରା କଙ୍କଡ଼ା ଦେଖାଯାଆନ୍ତି ।",
            timings = "Open 24 Hours (Best at Low Tide)",
            entryFee = "Free",
            bestSeason = "October – March",
            images4k = listOf(
                HighlightPhoto4kAsset(
                    id = "chandipur-4k-1",
                    url4k = "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=3840&q=95",
                    fallbackDrawableRes = R.drawable.img_chandipur_beach,
                    captionEn = "4K sunrise reflection across the 5 km receding tidal flats of Chandipur-on-Sea",
                    captionOr = "ଚାନ୍ଦିପୁର ବେଳାଭୂମିରେ ୫ କି.ମି. ପଛକୁ ଘୁଞ୍ଚିଯାଉଥିବା ସମୁଦ୍ର ଓ ସୂର୍ଯ୍ୟୋଦୟ"
                ),
                HighlightPhoto4kAsset(
                    id = "chandipur-4k-2",
                    url4k = "https://images.unsplash.com/photo-1519046904884-53103b34b206?auto=format&fit=crop&w=3840&q=95",
                    fallbackDrawableRes = R.drawable.img_balasore_hero_coastal,
                    captionEn = "Casuarina forest belt and red ghost crab trails along the Bay of Bengal shore",
                    captionOr = "ଝାଉଁବଣ ଓ ଲାଲ୍ କଙ୍କଡ଼ାଙ୍କ ବାସସ୍ଥଳୀ ଚାନ୍ଦିପୁର ସମୁଦ୍ର କୂଳ"
                ),
                HighlightPhoto4kAsset(
                    id = "chandipur-4k-3",
                    url4k = "https://images.unsplash.com/photo-1506744038136-46273834b3fb?auto=format&fit=crop&w=3840&q=95",
                    fallbackDrawableRes = R.drawable.img_talasari_beach,
                    captionEn = "Balaramgadi estuarine fishing boats near the Budhabalanga river mouth",
                    captionOr = "ବୁଢ଼ାବଳଙ୍ଗ ମୁହାଣ ନିକଟସ୍ଥ ବଳରାମଗଡ଼ି ମାଛଧରା ବନ୍ଦର"
                )
            ),
            historicalContext = HistoricalContextChronicle(
                eraBadgeEn = "17th Century Maritime Trade Era – Present",
                eraBadgeOr = "୧୭ଶ ଶତାବ୍ଦୀ ସାମୁଦ୍ରିକ ବାଣିଜ୍ୟ ଯୁଗ – ବର୍ତ୍ତମାନ",
                dynastyOrPatronEn = "Ancient Kalinga Maritime Guilds & Protected Horseshoe Crab Sanctuary",
                dynastyOrPatronOr = "ପ୍ରାଚୀନ କଳିଙ୍ଗ ନୌବାଣିଜ୍ୟ ଓ ଅଶ୍ୱଖୁରା କଙ୍କଡ଼ା ସଂରକ୍ଷଣ କ୍ଷେତ୍ର",
                narrativeEn = "Historically linked to the 1630s Baleshwar port anchorage at the mouth of the Budhabalanga river where Kalinga, Dutch, Danish, and British ships traded fine textiles. Its uniquely shallow continental shelf causes the sea to retreat up to 5 kilometers every low tide, preserving a 450-million-year-old living fossil horseshoe crab (Tachypleus gigas) breeding habitat.",
                narrativeOr = "ବୁଢ଼ାବଳଙ୍ଗ ନଦୀ ମୁହାଣ ନିକଟସ୍ଥ ଚାନ୍ଦିପୁର ୧୭ଶ ଶତାବ୍ଦୀର ବାଲେଶ୍ୱର ସାମୁଦ୍ରିକ ବାଣିଜ୍ୟ ବନ୍ଦର ସହ ଜଡ଼ିତ ଥିଲା । ଏହାର ଅগଭୀର ସମୁଦ୍ର ଶଯ୍ୟା ଯୋଗୁଁ ଜୁଆର ଭଟ୍ଟା ସମୟରେ ଜଳରାଶି ୫ କି.ମି. ପଛକୁ ଘୁଞ୍ଚିଯାଏ ଏବଂ ୪୫ କୋଟି ବର୍ଷ ପୁରାତନ ଅଶ୍ୱଖୁରା କଙ୍କଡ଼ା ଏଠାରେ ବଂଶବୃଦ୍ଧି କରନ୍ତି ।",
                architecturalNotesEn = "Natural low-gradient intertidal sand plain bordered by coastal casuarina shelterbelts and Balaramgadi estuarine jetty.",
                architecturalNotesOr = "ସମତଳ ବାଲୁକା ଶଯ୍ୟା ଓ ଉପକୂଳବର୍ତ୍ତୀ ଝାଉଁବଣ ବଳୟ ।",
                milestones = listOf(
                    HistoricalMilestone(
                        periodLabel = "1633–1676 CE",
                        titleEn = "Balasore Maritime Port Roadstead",
                        titleOr = "ବାଲେଶ୍ୱର ସାମୁଦ୍ରିକ ବନ୍ଦର ବାଣିଜ୍ୟ",
                        detailEn = "Merchant vessels anchored off the Chandipur–Budhabalanga coast for maritime trade across the Bay of Bengal.",
                        detailOr = "ବଙ୍ଗୋପସାଗରୀୟ ନୌବାଣିଜ୍ୟ ପାଇଁ ଜାହାଜଗୁଡ଼ିକ ଚାନ୍ଦିପୁର–ବୁଢ଼ାବଳଙ୍ଗ ମୁହାଣରେ ଲଙ୍ଗର ପକାଉଥିଲେ ।"
                    ),
                    HistoricalMilestone(
                        periodLabel = "1890s CE",
                        titleEn = "Fakir Mohan Senapati Literary Chronicles",
                        titleOr = "ଫକୀରମୋହନ ସେନାପତିଙ୍କ ସାହିତ୍ୟରେ ଚାନ୍ଦିପୁର",
                        detailEn = "Documented in Odia literary memoirs and Bengal district gazetteers as a premier coastal health resort.",
                        detailOr = "ବ्यासକବି ଫକୀରମୋହନଙ୍କ ରଚନା ଓ ତତ୍କାଳୀନ ଗେଜେଟିଅରରେ ଚାନ୍ଦିପୁର ଏକ ପ୍ରମୁଖ ସ୍ୱାସ୍ଥ୍ୟନିବାସ ଭାବେ ବର୍ଣ୍ଣିତ ।"
                    ),
                    HistoricalMilestone(
                        periodLabel = "Present Era",
                        titleEn = "Living Fossil Horseshoe Crab Eco-Zone",
                        titleOr = "ଅଶ୍ୱଖୁରା କଙ୍କଡ଼ା ଜୈବ-ସଂରକ୍ଷଣ କ୍ଷେତ୍ର",
                        detailEn = "Protected coastal stretch for prehistoric horseshoe crabs and winter migratory shorebirds.",
                        detailOr = "ବିରଳ ଅଶ୍ୱଖୁରା କଙ୍କଡ଼ା ଓ ଶୀତକାଳୀନ ବିଦେଶୀ ପକ୍ଷୀଙ୍କ ସୁରକ୍ଷିତ ଆଶ୍ରୟସ୍ଥଳୀ ।"
                    )
                )
            ),
            baseRating = 4.9
        ),
        TourismHighlightSite(
            id = "khirachora_gopinatha",
            slug = "remuna-khirachora-gopinath",
            nameEn = "Remuna Khirachora Gopinath Temple",
            nameOr = "ରେମୁଣା କ୍ଷୀରଚୋରା ଗୋପୀନାଥ ମନ୍ଦିର",
            category = "TEMPLE",
            latitude = 21.5313,
            longitude = 86.8726,
            distanceKmFromBls = 9.0,
            mapPinLabelEn = "Remuna • 9 km W",
            mapPinLabelOr = "ରେମୁଣା • ୯ କି.ମି.",
            mapPinColorHex = 0xFFE11D48,
            shortSummaryEn = "Revered 13th-century Eastern Ganga Vaishnava shrine celebrated across India for its divine Amrita Keli (condensed milk Khira) prasad.",
            shortSummaryOr = "୧୩ଶ ଶତାବ୍ଦୀର ପୂର୍ବ ଗଙ୍ଗ ବଂଶୀୟ ପ୍ରସିଦ୍ଧ ବୈଷ୍ଣବ ପୀଠ, ଯାହା ଦେଶବ୍ୟାପୀ ଦିବ୍ୟ 'ଅମୃତ କେଳି କ୍ଷୀର' ପ୍ରସାଦ ପାଇଁ ପରିଚିତ ।",
            timings = "05:00 AM – 09:00 PM",
            entryFee = "Free",
            bestSeason = "Year-round (Chandan Yatra & Janmashtami)",
            images4k = listOf(
                HighlightPhoto4kAsset(
                    id = "remuna-4k-1",
                    url4k = "https://images.unsplash.com/photo-1582510003544-4d00b7f74220?auto=format&fit=crop&w=3840&q=95",
                    fallbackDrawableRes = R.drawable.img_temple_balasore,
                    captionEn = "Kalinga temple Vimana and sacred courtyard of Khirachora Gopinath at Remuna",
                    captionOr = "ରେମୁଣା କ୍ଷୀରଚୋରା ଗୋପୀନାଥ ମନ୍ଦିରର କଳିଙ୍ଗ ଶୈଳୀ ବିମାନ ଓ ବେଢ଼ା"
                ),
                HighlightPhoto4kAsset(
                    id = "remuna-4k-2",
                    url4k = "https://images.unsplash.com/photo-1609766857041-ed402ea8069a?auto=format&fit=crop&w=3840&q=95",
                    fallbackDrawableRes = R.drawable.img_nilagiri_palace,
                    captionEn = "Traditional earthen pots of Amrita Keli Khira bhoga and evening Sandhya Alati lamps",
                    captionOr = "ପାରମ୍ପରିକ ମାଟି ହାଣ୍ଡିରେ ଅମୃତ କେଳି କ୍ଷୀର ଭୋଗ ଓ ସନ୍ଧ୍ୟା ଆଳତି"
                )
            ),
            historicalContext = HistoricalContextChronicle(
                eraBadgeEn = "13th Century CE • Eastern Ganga Dynasty",
                eraBadgeOr = "୧୩ଶ ଶତାବ୍ଦୀ • ପୂର୍ବ ଗଙ୍ଗ ରାଜବଂଶ",
                dynastyOrPatronEn = "King Langula Narasingha Deva I (Builder of Konark Sun Temple)",
                dynastyOrPatronOr = "ସମ୍ରାଟ ଲାଙ୍ଗୁଳା ନରସିଂହ ଦେବ (କୋଣାର୍କ ସୂର୍ଯ୍ୟ ମନ୍ଦିରର ନିର୍ମାତା)",
                narrativeEn = "Consecrated in the 13th century by the Eastern Ganga monarch Langula Narasingha Deva I, the sanctum houses the exquisitely carved black chlorite (Muguni) deity of Lord Gopinath flanked by Sri Govinda and Sri Madana Mohana. In the 15th century, Lord Gopinath famously tucked away a pot of condensed milk (Khira) for the saint Madhavendra Puri, earning the name 'Khirachora Gopinath'. Sri Chaitanya Mahaprabhu worshipped here in 1510 CE.",
                narrativeOr = "୧୩ଶ ଶତାବ୍ଦୀରେ ସମ୍ରାଟ ଲାଙ୍ଗୁଳା ନରସିଂହ ଦେବଙ୍କ ଦ୍ୱାରା ପ୍ରତିଷ୍ଠିତ ଏହି ମନ୍ଦିରରେ କଳା ମୁଗୁନି ପଥରର ଗୋପୀନାଥ, ଗୋବିନ୍ଦ ଓ ମଦନମୋହନ ପୂଜିତ ହୁଅନ୍ତି । ୧୫ଶ ଶତାବ୍ଦୀରେ ସାଧୁ ମାଧବେନ୍ଦ୍ର ପୁରୀଙ୍କ ପାଇଁ ପ୍ରଭୁ ଗୋପୀନାଥ ଗୋଟିଏ ହାଣ୍ଡି କ୍ଷୀର ଲୁଚାଇ ରଖିଥିବାରୁ 'କ୍ଷୀରଚୋରା ଗୋପୀନାଥ' ନାମରେ ପ୍ରସିଦ୍ଧ ହେଲେ ।",
                architecturalNotesEn = "Classic Kalinga Rekha Deula and Pidha Jagamohana featuring intricately sculpted black chlorite icons and Rasabali mandapa.",
                architecturalNotesOr = "କଳିଙ୍ଗ ରେଖା ଦେଉଳ ଓ ପୀଢ଼ ଜଗମୋହନ ସ୍ଥାପତ୍ୟ ସହ କଳା ମୁଗୁନି ପଥରର ବିଗ୍ରହ ।",
                milestones = listOf(
                    HistoricalMilestone(
                        periodLabel = "1238–1264 CE",
                        titleEn = "Foundation by King Langula Narasingha Deva I",
                        titleOr = "ଲାଙ୍ଗୁଳା ନରସିଂହ ଦେବଙ୍କ ଦ୍ୱାରା ପ୍ରତିଷ୍ଠା",
                        detailEn = "The Eastern Ganga monarch installed the deity of Gopinath and excavated the sacred Kutapokhari tank.",
                        detailOr = "ପୂର୍ବ ଗଙ୍ଗ ସମ୍ରାଟ ଗୋପୀନାଥ ବିଗ୍ରହ ସ୍ଥାପନ କରି ପବିତ୍ର କୁଟପୋଖରୀ ଖନନ କରାଇଥିଲେ ।"
                    ),
                    HistoricalMilestone(
                        periodLabel = "Late 15th Century",
                        titleEn = "Amrita Keli Khira Miracle of Madhavendra Puri",
                        titleOr = "ମାଧବେନ୍ଦ୍ର ପୁରୀ ଓ କ୍ଷୀରଚୋରା ଲୀଳା",
                        detailEn = "Lord Gopinath hid a pot of condensed milk bhoga for His devotee Madhavendra Puri and revealed it in a dream to the head priest.",
                        detailOr = "ଭକ୍ତ ମାଧବେନ୍ଦ୍ର ପୁରୀଙ୍କ ପାଇଁ ପ୍ରଭୁ ଅମୃତ କେଳି କ୍ଷୀର ଲୁଚାଇ ପୂଜାରୀଙ୍କୁ ସ୍ୱପ୍ନାଦେଶ ଦେଇଥିଲେ ।"
                    ),
                    HistoricalMilestone(
                        periodLabel = "1510 CE",
                        titleEn = "Pilgrimage of Sri Chaitanya Mahaprabhu",
                        titleOr = "ଶ୍ରୀ ଚୈତନ୍ୟ ମହାପ୍ରଭୁଙ୍କ ରେମୁଣା ଆଗମନ",
                        detailEn = "Sri Chaitanya stayed at Remuna on his journey to Puri, immortalizing the shrine in the Chaitanya Charitamrita.",
                        detailOr = "ପୁରୀ ଯାତ୍ରା ପଥରେ ଶ୍ରୀ ଚୈତନ୍ୟ ଏଠାରେ ଅବସ୍ଥାନ କରି ସଂକୀର୍ତ୍ତନ କରିଥିଲେ ।"
                    )
                )
            ),
            baseRating = 4.9
        ),
        TourismHighlightSite(
            id = "panchalingeswar",
            slug = "panchalingeswar-temple",
            nameEn = "Panchalingeswar Hill Shrine",
            nameOr = "ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ପାହାଡ଼ୀ ଶୈବପୀଠ",
            category = "TEMPLE",
            latitude = 21.4184,
            longitude = 86.7317,
            distanceKmFromBls = 30.0,
            mapPinLabelEn = "Panchalingeswar • 30 km SW",
            mapPinLabelOr = "ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର • ୩୦ କି.ମି.",
            mapPinColorHex = 0xFFD97706,
            shortSummaryEn = "Sacred hilltop Shiva shrine in the Nilagiri range where five Swayambhu Shivalingas lie submerged under a cool perennial mountain stream.",
            shortSummaryOr = "ନୀଳଗିରି ପାହାଡ଼ ଶିଖରରେ ଅବସ୍ଥିତ ପବିତ୍ର ଶୈବପୀଠ, ଯେଉଁଠାରେ ଚିରସ୍ରୋତା ପାହାଡ଼ୀ ଝରଣା ତଳେ ପାଞ୍ଚୋଟି ଶିବଲିଙ୍ଗ ପୂଜିତ ହୁଅନ୍ତି ।",
            timings = "05:30 AM – 07:30 PM",
            entryFee = "Free",
            bestSeason = "October – February",
            images4k = listOf(
                HighlightPhoto4kAsset(
                    id = "panchalingeswar-4k-1",
                    url4k = "https://images.unsplash.com/photo-1548013146-72479768bada?auto=format&fit=crop&w=3840&q=95",
                    fallbackDrawableRes = R.drawable.img_panchalingeswar_shrine,
                    captionEn = "260+ forest steps ascending to the perennial mountain stream sanctum of Panchalingeswar",
                    captionOr = "ପଞ୍ଚଲିଙ୍ଗେଶ୍ୱର ପାହାଡ଼ୀ ଝରଣା ପୀଠକୁ ଯାଇଥିବା ୨୬୦ରୁ ଅଧିକ ପାହାଚ"
                ),
                HighlightPhoto4kAsset(
                    id = "panchalingeswar-4k-2",
                    url4k = "https://images.unsplash.com/photo-1518709268805-4e9042af9f23?auto=format&fit=crop&w=3840&q=95",
                    fallbackDrawableRes = R.drawable.img_kuldiha_wildlife,
                    captionEn = "Misty Devagiri hills and Nilagiri deciduous forest canopy surrounding the shrine",
                    captionOr = "ମନ୍ଦିର ଚାରିପାଖରେ ଦେବଗିରି ପାହାଡ଼ ଓ ନୀଳଗିରି ଜଙ୍ଗଲର ମନୋରମ ଦୃଶ୍ୟ"
                )
            ),
            historicalContext = HistoricalContextChronicle(
                eraBadgeEn = "Ancient Shaivite Tradition & Nilagiri Royal Era",
                eraBadgeOr = "ପ୍ରାଚୀନ ଶୈବ ପରମ୍ପରା ଓ ନୀଳଗିରି ରାଜବଂଶ ଯୁଗ",
                dynastyOrPatronEn = "Mardaraj Rulers of Nilagiri Princely State",
                dynastyOrPatronOr = "ନୀଳଗିରି ଗଡ଼ଜାତ ରାଜ୍ୟର ମର୍ଦ୍ଦରାଜ ରାଜବଂଶ",
                narrativeEn = "Legend holds that Goddess Sita consecrated these five Shivalingas during her forest exile, while another puranic tradition credits King Banasura. Patronized for centuries by the Mardaraj rulers of the Nilagiri princely state, pilgrims lie prostrate across the rock ledge to touch and worship the five lingams beneath the rushing mountain spring.",
                narrativeOr = "ପୌରାଣିକ ମାନ୍ୟତା ଅନୁସାରେ ବନବାସ ସମୟରେ ଦେବୀ ସୀତା କିମ୍ବା ରାଜା ବାଣାସୁର ଏହି ପାଞ୍ଚୋଟି ଶିବଲିଙ୍ଗ ପ୍ରତିଷ୍ଠା କରିଥିଲେ । ନୀଳଗିରି ମର୍ଦ୍ଦରାଜ ରାଜବଂଶ ଦ୍ୱାରା ସଂରକ୍ଷିତ ଏହି ପୀଠରେ ଭକ୍ତମାନେ ଶୀତଳ ପାହାଡ଼ୀ ଝରଣା ଜଳ ତଳେ ପଞ୍ଚଲିଙ୍ଗଙ୍କୁ ସ୍ପର୍ଶ କରି ଦର୍ଶନ କରନ୍ତି ।",
                architecturalNotesEn = "Natural rock-cleft stream sanctum reached via 260+ dressed stone steps shaded by tropical sal and bamboo groves.",
                architecturalNotesOr = "ପ୍ରାକୃତିକ ପଥର ଝରଣା ଗର୍ଭଗୃହ ଓ ଶାଳ ଜଙ୍ଗଲ ମଧ୍ୟରେ ୨୬୦ ପାହାଚ ।",
                milestones = listOf(
                    HistoricalMilestone(
                        periodLabel = "Puranic Era",
                        titleEn = "Five Stream-Submerged Swayambhu Lingams",
                        titleOr = "ଝରଣା ତଳେ ପାଞ୍ଚୋଟି ସ୍ୱୟମ୍ଭୂ ଶିବଲିଙ୍ଗ",
                        detailEn = "Venerated as an eternal Jala-Linga Tirtha atop the Devagiri hill range.",
                        detailOr = "ଦେବଗିରି ପର୍ବତ ଶିଖରରେ ଚିରନ୍ତନ ଜଳ-ଲିଙ୍ଗ ତୀର୍ଥ ଭାବେ ପୂଜିତ ।"
                    ),
                    HistoricalMilestone(
                        periodLabel = "16th–19th Century",
                        titleEn = "Nilagiri Mardaraj Royal Endowments",
                        titleOr = "ନୀଳଗିରି ରାଜବଂଶର ପୃଷ୍ଠପୋଷକତା",
                        detailEn = "Rulers of Nilagiri built stone pathways, rest pavilions, and annual Shravana & Maha Shivaratri festivities.",
                        detailOr = "ନୀଳଗିରି ରାଜପରିବାର ଦ୍ୱାରା ପାହାଚ, ବିଶ୍ରାମ ମଣ୍ଡପ ଓ ଜାଗର ଯାତ୍ରା ପରମ୍ପରା ପ୍ରତିଷ୍ଠା ।"
                    )
                )
            ),
            baseRating = 4.8
        ),
        TourismHighlightSite(
            id = "raibania_fort",
            slug = "raibania-fort",
            nameEn = "Raibania Medieval Fort Complex",
            nameOr = "ରାଇବଣିଆ ପ୍ରାଚୀନ ଦୁର୍ଗ (ଜଳେଶ୍ୱର)",
            category = "HERITAGE",
            latitude = 21.9114,
            longitude = 87.1772,
            distanceKmFromBls = 62.0,
            mapPinLabelEn = "Raibania Fort • 62 km N",
            mapPinLabelOr = "ରାଇବଣିଆ ଦୁର୍ଗ • ୬୨ କି.ମି.",
            mapPinColorHex = 0xFF7C3AED,
            shortSummaryEn = "Eastern India's largest medieval laterite stone fortress complex built by the Eastern Ganga monarchs to guard Kalinga's northern frontier.",
            shortSummaryOr = "ପୂର୍ବ ଭାରତର ବୃହତ୍ତମ ମଧ୍ୟଯୁଗୀୟ ମାଙ୍କଡ଼ା ପଥର ଦୁର୍ଗ, ଯାହା କଳିଙ୍ଗ ସାମ୍ରାଜ୍ୟର ଉତ୍ତର ସୀମା ସୁରକ୍ଷା ପାଇଁ ନିର୍ମିତ ହୋଇଥିଲା ।",
            timings = "07:00 AM – 05:30 PM",
            entryFee = "Free",
            bestSeason = "October – February",
            images4k = listOf(
                HighlightPhoto4kAsset(
                    id = "raibania-4k-1",
                    url4k = "https://images.unsplash.com/photo-1599661046289-e31897846e41?auto=format&fit=crop&w=3840&q=95",
                    fallbackDrawableRes = R.drawable.img_nilagiri_palace,
                    captionEn = "Cyclopean dressed laterite stone ramparts and bastions of Raibania Gadha in Jaleswar",
                    captionOr = "ଜଳେଶ୍ୱର ରାଇବଣିଆ ଗଡ଼ର ବିଶାଳ ମାଙ୍କଡ଼ା ପଥର ପ୍ରାଚୀର ଓ ବୁରୁଜ"
                ),
                HighlightPhoto4kAsset(
                    id = "raibania-4k-2",
                    url4k = "https://images.unsplash.com/photo-1548013146-72479768bada?auto=format&fit=crop&w=3840&q=95",
                    fallbackDrawableRes = R.drawable.img_kuldiha_heritage_banner,
                    captionEn = "Ancient moat perimeter and Goddess Jayachandi shrine inside the fort precinct",
                    captionOr = "ଦୁର୍ଗ ପରିସରରେ ପ୍ରାଚୀନ ଗଡ଼ଖାଇ ଓ ଦେବୀ ଜୟଚଣ୍ଡୀଙ୍କ ପୀଠ"
                )
            ),
            historicalContext = HistoricalContextChronicle(
                eraBadgeEn = "13th–16th Century CE • Eastern Ganga & Gajapati Military Frontier",
                eraBadgeOr = "୧୩ଶ–୧୬ଶ ଶତାବ୍ଦୀ • ଗଙ୍ଗ ଓ ଗଜପତି ସାମରିକ ଦୁର୍ଗ",
                dynastyOrPatronEn = "King Langula Narasingha Deva I & Suryavamsi Gajapati Emperors",
                dynastyOrPatronOr = "ସମ୍ରାଟ ଲାଙ୍ଗୁଳା ନରସିଂହ ଦେବ ଓ ସୂର୍ଯ୍ୟବଂଶୀ ଗଜପତି ସମ୍ରାଟ",
                narrativeEn = "Constructed as the northern military bulwark of Odisha along the Subarnarekha river frontier, Raibania originally comprised four interconnected laterite stone forts surrounded by deep moats and 161 sacred water tanks. In 1872, Balasore Collector Sir John Beams surveyed its cyclopean walls for the Royal Asiatic Society.",
                narrativeOr = "ସୁବର୍ଣ୍ଣରେଖା ନଦୀ ସୀମାନ୍ତରେ ଉତ୍କଳର ଉତ୍ତର ଦ୍ୱାର ସୁରକ୍ଷା ପାଇଁ ନିର୍ମିତ ରାଇବଣିଆରେ ଚାରୋଟି ବିଶାଳ ଗଡ଼ ଓ ୧୬୧ଟି ପୋଖରୀ ରହିଥିଲା । ୧୮୭୨ ମସିହାରେ ବାଲେଶ୍ୱର କଲେକ୍ଟର ଜନ୍ ବିମ୍ସ ଏହାର ପ୍ରତ୍ନତାତ୍ତ୍ୱିକ ସର୍ବେକ୍ଷଣ କରିଥିଲେ ।",
                architecturalNotesEn = "Quadrangular laterite block ramparts rising up to 12 meters with watchtowers, secret tunnels, and Jayachandi sanctum.",
                architecturalNotesOr = "୧୨ ମିଟର ଉଚ୍ଚ ମାଙ୍କଡ଼ା ପଥର ପ୍ରାଚୀର, ପ୍ରହରୀ ସ୍ତମ୍ଭ ଓ ଜୟଚଣ୍ଡୀ ମନ୍ଦିର ।",
                milestones = listOf(
                    HistoricalMilestone(
                        periodLabel = "13th Century CE",
                        titleEn = "Eastern Ganga Frontier Fortress",
                        titleOr = "ପୂର୍ବ ଗଙ୍ଗ ସୀମାନ୍ତ ଦୁର୍ଗ ନିର୍ମାଣ",
                        detailEn = "Built under King Langula Narasingha Deva I to guard Kalinga's northern Subarnarekha border.",
                        detailOr = "କଳିଙ୍ଗର ଉତ୍ତର ସୀମା ରକ୍ଷା ପାଇଁ ଲାଙ୍ଗୁଳା ନରସିଂହ ଦେବଙ୍କ ଶାସନ କାଳରେ ନିର୍ମିତ ।"
                    ),
                    HistoricalMilestone(
                        periodLabel = "1872 CE",
                        titleEn = "Archaeological Documentation by John Beams",
                        titleOr = "ଜନ୍ ବିମ୍ସଙ୍କ ପ୍ରତ୍ନତାତ୍ତ୍ୱିକ ଗବେଷଣା",
                        detailEn = "Published in the Royal Asiatic Society journal as one of eastern India's grandest medieval stone forts.",
                        detailOr = "ରୟାଲ୍ ଏସିଆଟିକ୍ ସୋସାଇଟି ପତ୍ରିକାରେ ପୂର୍ବ ଭାରତର ଅନ୍ୟତମ ବୃହତ୍ ପ୍ରାଚୀନ ଦୁର୍ଗ ଭାବେ ପ୍ରକାଶିତ ।"
                    )
                )
            ),
            baseRating = 4.7
        ),
        TourismHighlightSite(
            id = "emami_jagannath",
            slug = "emami-jagannath-temple",
            nameEn = "Emami Jagannath Temple (Balgopalpur)",
            nameOr = "ଇମାମୀ ଜଗନ୍ନାଥ ମନ୍ଦିର (ବଳଗୋପାଳପୁର)",
            category = "TEMPLE",
            latitude = 21.5255,
            longitude = 86.8673,
            distanceKmFromBls = 11.0,
            mapPinLabelEn = "Emami Jagannath • 11 km W",
            mapPinLabelOr = "ଇମାମୀ ଜଗନ୍ନାଥ • ୧୧ କି.ମି.",
            mapPinColorHex = 0xFFEA580C,
            shortSummaryEn = "126-foot Kalinga pink sandstone architectural masterpiece inspired by the Puri Srimandira and Konark Sun Temple.",
            shortSummaryOr = "ପୁରୀ ଶ୍ରୀମନ୍ଦିର ଓ କୋଣାର୍କ ସୂର୍ଯ୍ୟ ମନ୍ଦିର ଶୈଳୀରେ ନିର୍ମିତ ୧୨୬ ଫୁଟ ଉଚ୍ଚ କଳିଙ୍ଗ ପ୍ରସ୍ତର ସ୍ଥାପତ୍ୟର ଅନନ୍ୟ କীর୍ତ୍ତି ।",
            timings = "06:00 AM – 08:30 PM",
            entryFee = "Free",
            bestSeason = "Year-round",
            images4k = listOf(
                HighlightPhoto4kAsset(
                    id = "emami-4k-1",
                    url4k = "https://images.unsplash.com/photo-1561361513-2d000a50f0dc?auto=format&fit=crop&w=3840&q=95",
                    fallbackDrawableRes = R.drawable.img_temple_balasore,
                    captionEn = "Hand-chiselled pink sandstone Rekha Deula and Konark chariot wheels at Balgopalpur",
                    captionOr = "ବଳଗୋପାଳପୁର ଇମାମୀ ଜଗନ୍ନାଥ ମନ୍ଦିରର କୋଣାର୍କ ଚକ୍ର ଓ ପ୍ରସ୍ତର କାରୁକାର୍ଯ୍ୟ"
                )
            ),
            historicalContext = HistoricalContextChronicle(
                eraBadgeEn = "2007–2015 CE • Modern Revival of Classical Kalinga Sthapatya",
                eraBadgeOr = "୨୦୦୭–୨୦୧୫ • ଶାସ୍ତ୍ରୀୟ କଳିଙ୍ଗ ସ୍ଥାପତ୍ୟର ପୁନରୁଦ୍ଧାର",
                dynastyOrPatronEn = "Master Shilpis under Padma Vibhushan Raghunath Mohapatra",
                dynastyOrPatronOr = "ପଦ୍ମବିଭୂଷଣ ରଘୁନାଥ ମହାପାତ୍ରଙ୍କ ମାର୍ଗଦର୍ଶନରେ ୩୦୦ ଓଡ଼ିଆ ଶିଳ୍ପୀ",
                narrativeEn = "Crafted over eight years by 300 traditional stone sculptors led by Padma Vibhushan Raghunath Mohapatra, this temple combines the sacred Chaturdha Murti sanctum of Puri with the 16-wheeled solar chariot base of Konark.",
                narrativeOr = "ପଦ୍ମବିଭୂଷଣ ରଘୁନାଥ ମହାପାତ୍ରଙ୍କ ତତ୍ତ୍ୱାବଧାନରେ ୩୦୦ ପାରମ୍ପରିକ ଶିଳ୍ପୀଙ୍କ ଦ୍ୱାରା ୮ ବର୍ଷ ଧରି ନିର୍ମିତ ଏହି ମନ୍ଦିରରେ ପୁରୀ ଓ କୋଣାର୍କର କାରୁକାର୍ଯ୍ୟର ଅପୂର୍ବ ସମନ୍ୱୟ ଦେଖିବାକୁ ମିଳେ ।",
                architecturalNotesEn = "Pink Chunar & Khondalite sandstone construction featuring 16 chariot wheels, 7 galloping horses, and Arunastambha.",
                architecturalNotesOr = "୧୬ଟି ରଥ ଚକ୍ର, ୭ଟି ଅଶ୍ୱ ଓ ଅରୁଣସ୍ତମ୍ଭ ସମନ୍ୱିତ ଗୋଲାପୀ ପଥର ମନ୍ଦିର ।",
                milestones = listOf(
                    HistoricalMilestone(
                        periodLabel = "2007–2015 CE",
                        titleEn = "Eight-Year Hand-Carved Stone Construction",
                        titleOr = "୮ ବର୍ଷର ହସ୍ତ-ଖୋଦিত ପ୍ରସ୍ତର ନିର୍ମାଣ",
                        detailEn = "Built using traditional interlocking stone masonry by master artisans from Raghurajpur and Konark.",
                        detailOr = "ରଘୁରାଜପୁର ଓ କୋଣାର୍କର ନିପୁଣ ଶିଳ୍ପୀଙ୍କ ଦ୍ୱାରା ପାରମ୍ପରିକ ଶৈଳୀରେ ନିର୍ମିତ ।"
                    )
                )
            ),
            baseRating = 4.8
        ),
        TourismHighlightSite(
            id = "kuldiha_sanctuary",
            slug = "kuldiha-wildlife-sanctuary",
            nameEn = "Kuldiha Wildlife Sanctuary",
            nameOr = "କୁଳଡ଼ିହା ବନ୍ୟପ୍ରାଣୀ ଅଭୟାରଣ୍ୟ",
            category = "NATURE",
            latitude = 21.4046,
            longitude = 86.6208,
            distanceKmFromBls = 42.0,
            mapPinLabelEn = "Kuldiha • 42 km SW",
            mapPinLabelOr = "କୁଳଡ଼ିହା • ୪୨ କି.ମି.",
            mapPinColorHex = 0xFF16A34A,
            shortSummaryEn = "272.75 sq km Eastern Ghats sal forest sanctuary connected to Similipal, home to wild Asian elephants, gaur, giant squirrels, and hornbills.",
            shortSummaryOr = "୨୭୨.୭୫ ବର୍ଗ କି.ମି. ବ୍ୟାପୀ ଘଞ୍ଚ ଶାଳ ଜଙ୍ଗଲ ଅଭୟାରଣ୍ୟ, ଯାହା ହାତୀ, ଗୟଳ, ଗୁଣ୍ଡୁଚିମୂଷା ଓ ଧନେଶ ପକ୍ଷୀଙ୍କ ପ୍ରାକୃତିକ ବାସସ୍ଥଳୀ ।",
            timings = "07:00 AM – 04:00 PM",
            entryFee = "Forest Dept Permit",
            bestSeason = "November – March",
            images4k = listOf(
                HighlightPhoto4kAsset(
                    id = "kuldiha-4k-1",
                    url4k = "https://images.unsplash.com/photo-1448375240586-882707db888b?auto=format&fit=crop&w=3840&q=95",
                    fallbackDrawableRes = R.drawable.img_kuldiha_wildlife,
                    captionEn = "Moist peninsular sal forest canopy and Rishia reservoir watchtower in Kuldiha",
                    captionOr = "କୁଳଡ଼ିହା ଅଭୟାରଣ୍ୟର ଶାଳ ଜଙ୍ଗଲ ଓ ରିଷିଆ ଜଳଭଣ୍ଡାର"
                )
            ),
            historicalContext = HistoricalContextChronicle(
                eraBadgeEn = "Nilagiri Royal Woodland • Gazetted Sanctuary on 4 Jan 1984",
                eraBadgeOr = "ନୀଳଗିରି ରାଜକୀୟ ବനାନୀ • ୪ ଜାନୁଆରୀ ୧୯୮୪ ରେ ଅଭୟାରଣ୍ୟ ଘୋଷିତ",
                dynastyOrPatronEn = "Odisha Forest & Wildlife Department (Mayurbhanj Elephant Reserve)",
                dynastyOrPatronOr = "ଓଡ଼ିଶା ଜଙ୍ଗଲ ଓ ବନ୍ୟପ୍ରାଣୀ ବିଭାଗ",
                narrativeEn = "Originally protected as the royal forest reserve of the Nilagiri rulers, Kuldiha was gazetted as a Wildlife Sanctuary on 4 January 1984. Linked to Similipal via the Nato–Sukhuapata hill corridor, its Rishia reservoir and Jorachua meadows support thriving herds of Asian elephants and gaur.",
                narrativeOr = "ନୀଳଗିରି ରାଜବଂଶର ସଂରକ୍ଷିତ ଜଙ୍ଗଲ ଭାବେ ପରିଚିତ କୁଳଡ଼ିହା ୪ ଜାନୁଆରୀ ୧୯୮୪ ରେ ବନ୍ୟପ୍ରାଣୀ ଅଭୟାରଣ୍ୟ ମାନ୍ୟତା ପାଇଲା । ଏହା ଶିମିଳିପାଳ ବ୍ୟାଘ୍ର ପ୍ରକଳ୍ପ ସହ ହାତୀ କରିଡର ଦ୍ୱାରା ସଂଯୁକ୍ତ ।",
                architecturalNotesEn = "Features Rishia earthen dam, colonial-era Jorachua forest bungalow, and Gada Simulia watchtowers.",
                architecturalNotesOr = "ରିଷିଆ ଜଳଭଣ୍ଡାର, ଜୋରଚୁଆ ବନ ବଙ୍ଗଳା ଓ ବନ୍ୟପ୍ରାଣୀ ନିରୀକ୍ଷଣ ସ୍ତମ୍ଭ ।",
                milestones = listOf(
                    HistoricalMilestone(
                        periodLabel = "4 Jan 1984",
                        titleEn = "Gazetted as Kuldiha Wildlife Sanctuary",
                        titleOr = "କୁଳଡ଼ିହା ବନ୍ୟପ୍ରାଣୀ ଅଭୟାରଣ୍ୟ ଘୋଷଣା",
                        detailEn = "272.75 sq km of Eastern Ghats forest notified under the Wildlife Protection Act.",
                        detailOr = "ବନ୍ୟପ୍ରାଣୀ ସୁରକ୍ଷା ଆଇନ ଅନୁଯାୟୀ ୨୭୨.୭୫ ବର୍ଗ କି.ମି. ଜଙ୍ଗଲ ସଂରକ୍ଷିତ ଘୋଷିତ ।"
                    )
                )
            ),
            baseRating = 4.7
        ),
        TourismHighlightSite(
            id = "talasari_beach",
            slug = "talsari-beach",
            nameEn = "Talsari Beach & Subarnarekha Estuary",
            nameOr = "ତାଳସାରୀ ବେଳାଭୂମି ଓ ସୁବର୍ଣ୍ଣରେଖା ମୁହାଣ",
            category = "BEACH",
            latitude = 21.6061,
            longitude = 87.4694,
            distanceKmFromBls = 88.0,
            mapPinLabelEn = "Talsari • 88 km NE",
            mapPinLabelOr = "ତାଳସାରୀ • ୮୮ କି.ମି.",
            mapPinColorHex = 0xFF0EA5E9,
            shortSummaryEn = "Odisha's northernmost palm-fringed beach where tidal backwaters and crimson red-crab sandbars meet the Subarnarekha estuary.",
            shortSummaryOr = "ଓଡ଼ିଶାର ଉତ୍ତରତମ ତାଳବଣ ଘେରା ବେଳାଭୂମି, ଯେଉଁଠାରେ ସୁବର୍ଣ୍ଣରେଖା ମୁହାଣ ଓ ଲାଲ୍ କଙ୍କଡ଼ା ବାଲୁକା ଶଯ୍ୟା ଦେଖିବାକୁ ମିଳେ ।",
            timings = "05:30 AM – 06:30 PM",
            entryFee = "Free",
            bestSeason = "October – March",
            images4k = listOf(
                HighlightPhoto4kAsset(
                    id = "talsari-4k-1",
                    url4k = "https://images.unsplash.com/photo-1506744038136-46273834b3fb?auto=format&fit=crop&w=3840&q=95",
                    fallbackDrawableRes = R.drawable.img_talasari_beach,
                    captionEn = "Palm rows and estuarine sandbar boat crossing at Talsari Beach",
                    captionOr = "ତାଳସାରୀ ବେଳାଭୂମିର ତାଳବଣ ଓ ନୌବିହାର"
                )
            ),
            historicalContext = HistoricalContextChronicle(
                eraBadgeEn = "Traditional Chandaneswar Coastal Pilgrimage & Maritime Shore",
                eraBadgeOr = "ପାରମ୍ପରିକ ଚନ୍ଦନେଶ୍ୱର ତୀର୍ଥ ଉପକୂଳ",
                dynastyOrPatronEn = "Bhograi Coastal Heritage & Odisha Tourism Circuit",
                dynastyOrPatronOr = "ଭୋଗରାଇ ଉପକୂଳ ପରମ୍ପରା ଓ ଓଡ଼ିଶା ପର୍ଯ୍ୟଟନ",
                narrativeEn = "Derived from 'Tala' (palmyra palms) and 'Sari' (rhythmic rows), Talsari has long served as the sacred sea-bath coast for devotees attending the historic Chaitra Chadak Mela at nearby Lord Chandaneswar temple.",
                narrativeOr = "'ତାଳ' ଓ 'ସାରୀ' (ଧାଡ଼ି) ଶବ୍ଦରୁ ନାମିତ ତାଳସାରୀ ଶତାବ୍ଦୀ ଧରି ପ୍ରସିଦ୍ଧ ଚନ୍ଦନେଶ୍ୱର ଶିବ ମନ୍ଦିରର ଚৈତ୍ର ମେଳା ତୀର୍ଥଯାତ୍ରୀଙ୍କ ପବିତ୍ର ସମୁଦ୍ର ସ୍ନାନ ତୀର୍ଥ ଭାବେ ପରିଚିତ ।",
                architecturalNotesEn = "Estuarine sand spit separated by a seasonal tidal creek crossed by wooden boats or walking at low tide.",
                architecturalNotesOr = "ଜୁଆର ନାଳ ଦ୍ୱାରା ବିଭକ୍ତ ସୁବର୍ଣ୍ଣରେଖା ମୁହାଣ ବାଲୁକା ଦ୍ୱୀପ ।",
                milestones = listOf(
                    HistoricalMilestone(
                        periodLabel = "Traditional Era",
                        titleEn = "Chandaneswar Shrine Sea-Bath Coast",
                        titleOr = "ଚନ୍ଦନେଶ୍ୱର ପୀଠର ପବିତ୍ର ସାଗର ତୀର୍ଥ",
                        detailEn = "Integrated with the centuries-old Chandaneswar pilgrimage trail in Bhograi block.",
                        detailOr = "ଭୋଗରାଇର ପ୍ରାଚୀନ ଚନ୍ଦନେଶ୍ୱର ଶୈବ ତୀର୍ଥ ପରମ୍ପରା ସହ ଅঙ্গাঙ্গୀ ଭାବେ ଜଡ଼ିତ ।"
                    )
                )
            ),
            baseRating = 4.7
        ),
        TourismHighlightSite(
            id = "bichitrapur_mangrove",
            slug = "bichitrapur-mangrove-sanctuary",
            nameEn = "Bichitrapur Mangrove Eco-Sanctuary",
            nameOr = "ବିଚିତ୍ରପୁର ହେନ୍ତାଳ ବନ ଇକୋ-ପାର୍କ",
            category = "ECO_TOURISM",
            latitude = 21.5778,
            longitude = 87.4258,
            distanceKmFromBls = 82.0,
            mapPinLabelEn = "Bichitrapur • 82 km NE",
            mapPinLabelOr = "ବିଚିତ୍ରପୁର • ୮୨ କି.ମି.",
            mapPinColorHex = 0xFF059669,
            shortSummaryEn = "563-hectare estuarine mangrove forest at the Subarnarekha river mouth offering guided boat safaris through tidal creeks and bird habitats.",
            shortSummaryOr = "ସୁବର୍ଣ୍ଣରେଖା ନଦୀ ମୁହାଣରେ ୫୬୩ ହେକ୍ଟର ବ୍ୟାପୀ ହେନ୍ତାଳ ବନ, ଯେଉଁଠାରେ ଜଳପଥ ନୌବିହାର ଓ ବିରଳ ପକ୍ଷୀ ଦର୍ଶନର ସୁବିଧା ରହିଛି ।",
            timings = "07:00 AM – 05:00 PM",
            entryFee = "Eco-Boat Ticket at Jetty",
            bestSeason = "November – February",
            images4k = listOf(
                HighlightPhoto4kAsset(
                    id = "bichitrapur-4k-1",
                    url4k = "https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?auto=format&fit=crop&w=3840&q=95",
                    fallbackDrawableRes = R.drawable.img_kuldiha_heritage_banner,
                    captionEn = "Tidal mangrove creeks of Avicennia and Rhizophora at Subarnarekha delta",
                    captionOr = "ସୁବର୍ଣ୍ଣରେଖା ମୁହାଣର ବିଚିତ୍ରପୁର ହେନ୍ତାଳ ବନ ଓ ଜଳପଥ"
                )
            ),
            historicalContext = HistoricalContextChronicle(
                eraBadgeEn = "Natural Estuarine Mangrove Bioshield • Community Eco-Reserve",
                eraBadgeOr = "ପ୍ରାକୃତିକ ହେନ୍ତାଳ ଜୈବ-ସୁରକ୍ଷା ବଳୟ",
                dynastyOrPatronEn = "Balasore Wildlife Division & Local Eco-Development Committees",
                dynastyOrPatronOr = "ବାଲେଶ୍ୱର ବନ୍ୟପ୍ରାଣୀ ବନଖଣ୍ଡ ଓ ସ୍ଥାନୀୟ ଇକୋ-ଟୁରିଜିମ୍ କମିଟି",
                narrativeEn = "Protecting 563 hectares of dense Avicennia and Sonneratia mangroves where the Subarnarekha meets the Bay of Bengal, Bichitrapur has acted as a natural cyclone barrier for northern Balasore for centuries while sheltering olive ridley turtles, kingfishers, and horseshoe crabs.",
                narrativeOr = "ସୁବର୍ଣ୍ଣରେଖା ଓ ବଙ୍ଗୋପସାଗର ସଙ୍ଗମସ୍ଥଳରେ ୫୬୩ ହେକ୍ଟର ବ୍ୟାପୀ ଏହି ହେନ୍ତାଳ ବନ ଶତାବ୍ଦୀ ଧରି ଉପକୂଳବର୍ତ୍ତୀ ଗ୍ରାମଗୁଡ଼ିକୁ ସାମୁଦ୍ରିକ ବାତ୍ୟାରୁ ସୁରକ୍ଷା ଦେଇଆସୁଛି ।",
                architecturalNotesEn = "Estuarine tidal creek channels equipped with a wooden eco-jetty and watchtower.",
                architecturalNotesOr = "ଜୁଆର ନାଳ ନୌବିହାର ଜେଟି ଓ ପକ୍ଷୀ ନିରୀକ୍ଷଣ କେନ୍ଦ୍ର ।",
                milestones = listOf(
                    HistoricalMilestone(
                        periodLabel = "2010s–Present",
                        titleEn = "Community-Led Mangrove Boat Safari",
                        titleOr = "ଗୋଷ୍ଠୀ-ପରିଚାଳିତ ହେନ୍ତାଳ ନୌବିହାର",
                        detailEn = "Operated by local Bhograi eco-guides for sustainable wetland conservation.",
                        detailOr = "ସ୍ଥାନୀୟ ଇକୋ-ଗାଇଡ୍ ମାନଙ୍କ ଦ୍ୱାରା ପରିଚାଳିତ ପରିବେଶ-ଅନୁକୂଳ ନୌବିହାର ।"
                    )
                )
            ),
            baseRating = 4.6
        )
    )

    val seededReviews: List<HighlightReviewRecord> = listOf(
        HighlightReviewRecord(
            id = "seed-rev-chandipur-1",
            highlightSlug = "chandipur-beach",
            reviewerName = "Subrat Mohanty",
            reviewerLocality = "Sahadevkhunta, Balasore",
            visitType = "FAMILY",
            rating = 5,
            comment = "Walking nearly 4 km on the wet seabed during morning low tide at Chandipur is unforgettable. Saw horseshoe crabs and red ghost crabs near the casuarina trees!",
            timestampMillis = 1764312000000L
        ),
        HighlightReviewRecord(
            id = "seed-rev-chandipur-2",
            highlightSlug = "chandipur-beach",
            reviewerName = "Ananya Pattnaik",
            reviewerLocality = "Bhubaneswar, Odisha",
            visitType = "PHOTOGRAPHY",
            rating = 5,
            comment = "The 4K golden sunrise reflections over the vanishing sea tide pools make Chandipur a paradise for landscape photography.",
            timestampMillis = 1764484800000L
        ),
        HighlightReviewRecord(
            id = "seed-rev-remuna-1",
            highlightSlug = "remuna-khirachora-gopinath",
            reviewerName = "Debabrata Das",
            reviewerLocality = "Remuna, Balasore",
            visitType = "PILGRIMAGE",
            rating = 5,
            comment = "Historic 13th-century shrine built by King Langula Narasingha Deva I. The divine Amrita Keli Khira prasad in earthen pots is truly out of this world.",
            timestampMillis = 1764571200000L
        ),
        HighlightReviewRecord(
            id = "seed-rev-panchalingeswar-1",
            highlightSlug = "panchalingeswar-temple",
            reviewerName = "Priyanka Behera",
            reviewerLocality = "Nilagiri, Balasore",
            visitType = "PILGRIMAGE",
            rating = 5,
            comment = "Touching the five Shivalingas beneath the cold perennial mountain stream atop the lush Nilagiri hills fills the heart with peace.",
            timestampMillis = 1764657600000L
        ),
        HighlightReviewRecord(
            id = "seed-rev-raibania-1",
            highlightSlug = "raibania-fort",
            reviewerName = "Siddharth Jena",
            reviewerLocality = "Jaleswar, Balasore",
            visitType = "HERITAGE_TRAIL",
            rating = 5,
            comment = "Eastern India's largest medieval laterite fort! Walking along the Eastern Ganga stone ramparts and Goddess Jayachandi sanctum brings Kalinga military history alive.",
            timestampMillis = 1764744000000L
        ),
        HighlightReviewRecord(
            id = "seed-rev-emami-1",
            highlightSlug = "emami-jagannath-temple",
            reviewerName = "Monalisa Panda",
            reviewerLocality = "Fakir Mohan Nagar, Balasore",
            visitType = "FAMILY",
            rating = 5,
            comment = "The hand-carved Konark chariot wheels and pink sandstone spire glow beautifully during evening Sandhya Alati.",
            timestampMillis = 1764830400000L
        ),
        HighlightReviewRecord(
            id = "seed-rev-kuldiha-1",
            highlightSlug = "kuldiha-wildlife-sanctuary",
            reviewerName = "Rakesh Nayak",
            reviewerLocality = "Soro, Balasore",
            visitType = "PHOTOGRAPHY",
            rating = 5,
            comment = "Spotted Malabar giant squirrels, pied hornbills, and elephant herds near the Rishia dam waterhole inside Kuldiha forest.",
            timestampMillis = 1764916800000L
        ),
        HighlightReviewRecord(
            id = "seed-rev-talsari-1",
            highlightSlug = "talsari-beach",
            reviewerName = "Satyajit Kar",
            reviewerLocality = "Jaleswar, Balasore",
            visitType = "SOLO",
            rating = 5,
            comment = "Peaceful boat ride across the Subarnarekha backwater channel onto a crimson carpet of red crabs and swaying palm trees.",
            timestampMillis = 1765003200000L
        ),
        HighlightReviewRecord(
            id = "seed-rev-bichitrapur-1",
            highlightSlug = "bichitrapur-mangrove-sanctuary",
            reviewerName = "Lopamudra Rout",
            reviewerLocality = "Bhograi, Balasore",
            visitType = "ECO_TOURISM",
            rating = 5,
            comment = "The eco-boat safari through the Subarnarekha mangrove creeks at high tide is serene and full of kingfishers and egrets.",
            timestampMillis = 1765046400000L
        )
    )

    /**
     * Projects a site's GPS (latitude, longitude) into normalized [0.08..0.92] canvas coordinates
     * for the interactive Balasore map.
     */
    fun projectHighlightPinNormalized(latitude: Double, longitude: Double): Pair<Float, Float> {
        val normX = ((longitude - MIN_LON) / (MAX_LON - MIN_LON)).coerceIn(0.0, 1.0)
        // Latitude increases northward (upwards on map, so invert Y)
        val normY = (1.0 - ((latitude - MIN_LAT) / (MAX_LAT - MIN_LAT))).coerceIn(0.0, 1.0)
        val paddedX = (0.08 + normX * 0.84).toFloat()
        val paddedY = (0.10 + normY * 0.80).toFloat()
        return paddedX to paddedY
    }

    /**
     * Validates user review form fields before persisting to Room SQLite.
     */
    fun validateHighlightReviewInput(
        reviewerName: String,
        rating: Int,
        comment: String
    ): Pair<Boolean, String?> {
        if (reviewerName.trim().length < 2) {
            return false to "Please enter your name (at least 2 characters)."
        }
        if (rating !in 1..5) {
            return false to "Please select a star rating between 1 and 5."
        }
        if (comment.trim().length < 4) {
            return false to "Please share a brief review comment (at least 4 characters)."
        }
        return true to null
    }

    /**
     * Merges Room-persisted [ReviewEntity] records with seeded reviews for a site
     * and computes the live average rating & 1–5 star distribution.
     */
    fun calculateHighlightReviewSummary(
        site: TourismHighlightSite,
        roomReviews: List<ReviewEntity>
    ): HighlightReviewSummary {
        val convertedRoom = roomReviews
            .filter { entity ->
                entity.targetType.equals("HOTSPOT", ignoreCase = true) &&
                    (entity.targetId.equals(site.slug, ignoreCase = true) ||
                        entity.targetId.equals(site.id, ignoreCase = true))
            }
            .map { entity ->
                HighlightReviewRecord(
                    id = "room-${entity.id}",
                    highlightSlug = site.slug,
                    reviewerName = entity.userName.ifBlank { "Baleshwar Explorer" },
                    reviewerLocality = entity.userLocality.ifBlank { "Balasore, Odisha" },
                    visitType = "VERIFIED_VISITOR",
                    rating = entity.rating.coerceIn(1, 5),
                    comment = entity.comment,
                    timestampMillis = entity.timestamp,
                    isVerifiedVisit = true
                )
            }

        val siteSeeded = seededReviews.filter { it.highlightSlug == site.slug }
        val allReviews = (convertedRoom + siteSeeded)
            .distinctBy { "${it.reviewerName.lowercase(Locale.US)}|${it.comment.lowercase(Locale.US)}" }
            .sortedByDescending { it.timestampMillis }

        val counts = mutableMapOf(5 to 0, 4 to 0, 3 to 0, 2 to 0, 1 to 0)
        for (rev in allReviews) {
            val r = rev.rating.coerceIn(1, 5)
            counts[r] = (counts[r] ?: 0) + 1
        }

        val avg = if (allReviews.isNotEmpty()) {
            val rawAvg = allReviews.sumOf { it.rating }.toDouble() / allReviews.size.toDouble()
            (rawAvg * 100.0).roundToInt() / 100.0
        } else {
            site.baseRating
        }

        return HighlightReviewSummary(
            highlightSlug = site.slug,
            averageRating = avg,
            reviewCount = allReviews.size,
            starCounts = counts,
            reviews = allReviews
        )
    }
}

/**
 * Complete 'Tourism Highlights' Frontend Component for the Balasore App.
 * Combines:
 *  1. Interactive Balasore Map with clickable Location Markers & GPS telemetry
 *  2. High-Quality 4K UHD Image Gallery with bilingual captions
 *  3. Historical Context & Chronological Heritage Timeline Card
 *  4. Persistent User Review & Rating System backed by Room `ReviewDao`
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TourismHighlightsSection(
    language: AppLanguage = AppLanguage.ENGLISH,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isOdia = language == AppLanguage.ODIA
    val reviewDao = remember(context) { AppDatabase.getInstance(context).reviewDao() }
    val allRoomHotspotReviews by remember(reviewDao) {
        reviewDao.getReviewsByType("HOTSPOT")
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val sites = remember { BalasoreTourismHighlightsCatalog.highlights }
    var selectedSiteSlug by remember { mutableStateOf(sites.first().slug) }
    val selectedSite = remember(selectedSiteSlug, sites) {
        sites.firstOrNull { it.slug == selectedSiteSlug } ?: sites.first()
    }
    var selectedPhotoIndex by remember(selectedSiteSlug) { mutableIntStateOf(0) }
    var showReviewForm by remember { mutableStateOf(false) }

    // Review Form State
    var reviewerNameInput by remember { mutableStateOf("") }
    var reviewerLocalityInput by remember { mutableStateOf("Balasore, Odisha") }
    var selectedVisitType by remember { mutableStateOf("FAMILY") }
    var selectedStarRating by remember { mutableIntStateOf(5) }
    var reviewCommentInput by remember { mutableStateOf("") }
    var reviewValidationError by remember { mutableStateOf<String?>(null) }

    val reviewSummary = remember(selectedSite, allRoomHotspotReviews) {
        BalasoreTourismHighlightsCatalog.calculateHighlightReviewSummary(
            site = selectedSite,
            roomReviews = allRoomHotspotReviews
        )
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("tourism_highlights_section_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.24f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = OceanBlue.copy(alpha = 0.14f),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = "Tourism Highlights",
                                tint = OceanBlue,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = if (isOdia) "ବାଲେଶ୍ୱର ପର୍ଯ୍ୟଟନ ମୁଖ୍ୟ ଆକର୍ଷଣ" else "Balasore Tourism Highlights",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isOdia) {
                                "ମାନଚିତ୍ର ପିନ୍ • 4K ଫଟୋ ଗ୍ୟାଲେରୀ • ଐତିହାସିକ ପୃଷ୍ଠଭୂମି • ଯାତ୍ରୀ ସମୀକ୍ଷା"
                            } else {
                                "Interactive Map Markers • 4K Images • Historical Context • Reviews"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0284C7).copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "${sites.size} SITES • 4K",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF0284C7),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // 1. Horizontal Map Marker Selector Pills
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tourism_highlights_marker_selector_row")
            ) {
                items(sites, key = { it.slug }) { site ->
                    val isSelected = site.slug == selectedSite.slug
                    val accent = Color(site.mapPinColorHex)
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            BalasoreHapticHelper.vibrateToggle(context)
                            selectedSiteSlug = site.slug
                            selectedPhotoIndex = 0
                        },
                        label = {
                            Text(
                                text = if (isOdia) site.mapPinLabelOr else site.mapPinLabelEn,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = if (isSelected) Color.White else accent,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("highlight_marker_chip_${site.slug}")
                    )
                }
            }

            // 2. Interactive Balasore Map with Clickable Location Markers
            TourismHighlightsInteractiveMapCard(
                sites = sites,
                selectedSite = selectedSite,
                isOdia = isOdia,
                onSelectSite = { site ->
                    BalasoreHapticHelper.vibrateToggle(context)
                    selectedSiteSlug = site.slug
                    selectedPhotoIndex = 0
                },
                onNavigateToSite = { site ->
                    val geoUri = Uri.parse(
                        "geo:${site.latitude},${site.longitude}?q=${site.latitude},${site.longitude}(${Uri.encode(site.nameEn)})"
                    )
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                    }.onFailure {
                        Toast.makeText(context, "${site.nameEn}: ${site.latitude}, ${site.longitude}", Toast.LENGTH_SHORT).show()
                    }
                }
            )

            // 3. High-Quality 4K UHD Image Gallery & Site Overview
            TourismHighlight4kGalleryPanel(
                site = selectedSite,
                selectedPhotoIndex = selectedPhotoIndex,
                onSelectPhotoIndex = { selectedPhotoIndex = it },
                reviewSummary = reviewSummary,
                isOdia = isOdia
            )

            // 4. Historical Context & Chronological Heritage Timeline Card
            TourismHighlightHistoricalContextCard(
                site = selectedSite,
                isOdia = isOdia
            )

            // 5. User Reviews & Rating System (Live Room Persistence + Star Breakdown)
            TourismHighlightReviewsSection(
                site = selectedSite,
                summary = reviewSummary,
                isOdia = isOdia,
                showReviewForm = showReviewForm,
                onToggleReviewForm = {
                    showReviewForm = !showReviewForm
                    reviewValidationError = null
                },
                reviewerName = reviewerNameInput,
                onReviewerNameChange = {
                    reviewerNameInput = it
                    reviewValidationError = null
                },
                reviewerLocality = reviewerLocalityInput,
                onReviewerLocalityChange = { reviewerLocalityInput = it },
                selectedVisitType = selectedVisitType,
                onSelectVisitType = { selectedVisitType = it },
                selectedRating = selectedStarRating,
                onSelectRating = { selectedStarRating = it },
                comment = reviewCommentInput,
                onCommentChange = {
                    reviewCommentInput = it
                    reviewValidationError = null
                },
                validationError = reviewValidationError,
                onSubmitReview = {
                    val (isValid, errorMsg) = BalasoreTourismHighlightsCatalog.validateHighlightReviewInput(
                        reviewerName = reviewerNameInput,
                        rating = selectedStarRating,
                        comment = reviewCommentInput
                    )
                    if (!isValid) {
                        reviewValidationError = errorMsg
                    } else {
                        val nameToSave = reviewerNameInput.trim()
                        val localityToSave = reviewerLocalityInput.trim().ifBlank { "Balasore, Odisha" }
                        val commentToSave = "[${selectedVisitType}] ${reviewCommentInput.trim()}"
                        val ratingToSave = selectedStarRating
                        coroutineScope.launch {
                            withContext(Dispatchers.IO) {
                                reviewDao.insertReview(
                                    ReviewEntity(
                                        targetType = "HOTSPOT",
                                        targetId = selectedSite.slug,
                                        targetTitle = selectedSite.nameEn,
                                        userId = "citizen_${nameToSave.lowercase(Locale.US).replace(" ", "_")}",
                                        userName = nameToSave,
                                        userLocality = localityToSave,
                                        rating = ratingToSave,
                                        comment = commentToSave,
                                        timestamp = System.currentTimeMillis()
                                    )
                                )
                            }
                            reviewerNameInput = ""
                            reviewCommentInput = ""
                            selectedStarRating = 5
                            reviewValidationError = null
                            showReviewForm = false
                            BalasoreHapticHelper.vibrateSuccess(context)
                            Toast.makeText(
                                context,
                                if (isOdia) "✓ ଆପଣଙ୍କ ସମୀକ୍ଷା ସଫଳତାର ସହ ସଂରକ୍ଷିତ ହୋଇଛି!"
                                else "✓ Review saved for ${selectedSite.nameEn}!",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            )
        }
    }
}

/**
 * Interactive Balasore District Map Canvas rendering coastal topography,
 * Budhabalanga & Subarnarekha river courses, and clickable Location Markers.
 */
@Composable
private fun TourismHighlightsInteractiveMapCard(
    sites: List<TourismHighlightSite>,
    selectedSite: TourismHighlightSite,
    isOdia: Boolean,
    onSelectSite: (TourismHighlightSite) -> Unit,
    onNavigateToSite: (TourismHighlightSite) -> Unit
) {
    val projectedMarkers = remember(sites) {
        sites.map { site ->
            val (nx, ny) = BalasoreTourismHighlightsCatalog.projectHighlightPinNormalized(
                latitude = site.latitude,
                longitude = site.longitude
            )
            Triple(site, nx, ny)
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0A192F),
        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tourism_highlights_interactive_map")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Map Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF071120))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isOdia) "ବାଲେଶ୍ୱର ଜିଲ୍ଲା ପର୍ଯ୍ୟଟନ ମାନଚିତ୍ର (ପିନ୍ ଟ୍ୟାପ୍ କରନ୍ତୁ)"
                        else "Balasore District Map • Tap Any Location Marker",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFE0F2FE)
                    )
                }
                Text(
                    text = String.format(Locale.US, "%.4f°N, %.4f°E", selectedSite.latitude, selectedSite.longitude),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF7DD3FC)
                )
            }

            // Interactive Canvas with Clickable Markers
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .pointerInput(projectedMarkers) {
                        detectTapGestures { tapOffset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val nearest = projectedMarkers.minByOrNull { (_, nx, ny) ->
                                hypot(tapOffset.x - nx * w, tapOffset.y - ny * h)
                            }
                            if (nearest != null) {
                                val (site, nx, ny) = nearest
                                val distPx = hypot(tapOffset.x - nx * w, tapOffset.y - ny * h)
                                if (distPx <= 96f) {
                                    onSelectSite(site)
                                }
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Land & Bay of Bengal gradient background
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF0F2922), // Nilagiri / Kuldiha forested west
                                Color(0xFF102A43), // Central Balasore plain
                                Color(0xFF0C4A6E)  // Bay of Bengal east coast
                            )
                        )
                    )

                    // Coordinate Grid lines
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    for (i in 1..4) {
                        val y = h * (i / 5f)
                        drawLine(
                            color = Color.White.copy(alpha = 0.08f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1f,
                            pathEffect = dashEffect
                        )
                        val x = w * (i / 5f)
                        drawLine(
                            color = Color.White.copy(alpha = 0.08f),
                            start = Offset(x, 0f),
                            end = Offset(x, h),
                            strokeWidth = 1f,
                            pathEffect = dashEffect
                        )
                    }

                    // Bay of Bengal coastline curve along the eastern/southeastern edge
                    val coastPath = Path().apply {
                        moveTo(w * 0.94f, h * 0.25f)
                        cubicTo(w * 0.78f, h * 0.45f, w * 0.62f, h * 0.68f, w * 0.46f, h * 0.96f)
                        lineTo(w, h)
                        lineTo(w, h * 0.25f)
                        close()
                    }
                    drawPath(
                        path = coastPath,
                        color = Color(0xFF0284C7).copy(alpha = 0.26f)
                    )
                    drawPath(
                        path = coastPath,
                        color = Color(0xFF38BDF8).copy(alpha = 0.55f),
                        style = Stroke(width = 2.5f)
                    )

                    // Subarnarekha & Budhabalanga river paths
                    val riverPath = Path().apply {
                        moveTo(w * 0.15f, h * 0.52f)
                        cubicTo(w * 0.32f, h * 0.58f, w * 0.42f, h * 0.68f, w * 0.52f, h * 0.78f)
                    }
                    drawPath(
                        path = riverPath,
                        color = Color(0xFF38BDF8).copy(alpha = 0.42f),
                        style = Stroke(width = 3f)
                    )

                    // Draw connecting trail line from Balasore Town center to selected marker
                    val (blsX, blsY) = BalasoreTourismHighlightsCatalog.projectHighlightPinNormalized(21.4942, 86.9336)
                    val selectedMarker = projectedMarkers.firstOrNull { it.first.slug == selectedSite.slug }
                    if (selectedMarker != null) {
                        drawLine(
                            color = Color(0xFFFBBF24).copy(alpha = 0.75f),
                            start = Offset(blsX * w, blsY * h),
                            end = Offset(selectedMarker.second * w, selectedMarker.third * h),
                            strokeWidth = 3f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                        )
                    }

                    // Draw Balasore HQ reference dot
                    drawCircle(
                        color = Color.White,
                        radius = 6f,
                        center = Offset(blsX * w, blsY * h)
                    )

                    // Draw all 8 Tourism Highlight Location Markers
                    for ((site, nx, ny) in projectedMarkers) {
                        val cx = nx * w
                        val cy = ny * h
                        val isSelected = site.slug == selectedSite.slug
                        val pinColor = Color(site.mapPinColorHex)

                        if (isSelected) {
                            drawCircle(
                                color = pinColor.copy(alpha = 0.30f),
                                radius = 26f,
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 14f,
                                center = Offset(cx, cy),
                                style = Stroke(width = 3f)
                            )
                        }

                        drawCircle(
                            color = pinColor,
                            radius = if (isSelected) 11f else 8f,
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = if (isSelected) 4f else 2.8f,
                            center = Offset(cx, cy)
                        )
                    }
                }

                // Selected Marker Floating Overlay Badge inside Map
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color(0xFF06101E).copy(alpha = 0.88f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isOdia) selectedSite.nameOr else selectedSite.nameEn,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${selectedSite.distanceKmFromBls.toInt()} km from Balasore • ${selectedSite.timings}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF93C5FD),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = { onNavigateToSite(selectedSite) },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("highlight_map_directions_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Directions,
                            contentDescription = "Directions",
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isOdia) "ଦିଗ ନିର୍ଣ୍ଣୟ" else "Directions",
                            color = Color(0xFF38BDF8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * High-Quality 4K UHD Image Gallery & Site Summary Panel.
 */
@Composable
private fun TourismHighlight4kGalleryPanel(
    site: TourismHighlightSite,
    selectedPhotoIndex: Int,
    onSelectPhotoIndex: (Int) -> Unit,
    reviewSummary: HighlightReviewSummary,
    isOdia: Boolean
) {
    val context = LocalContext.current
    val ultraHd4kState = LocalUltraHd4kState.current
    val photos = site.images4k
    val activePhoto = photos.getOrElse(selectedPhotoIndex.coerceIn(0, (photos.size - 1).coerceAtLeast(0))) {
        photos.first()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tourism_highlight_4k_gallery_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Hero 4K Image Frame
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0F172A))
        ) {
            AsyncImage(
                model = UltraHd4kEngine.build4kImageRequest(
                    context = context,
                    data = activePhoto.url4k,
                    tier = ultraHd4kState.activeTier
                ),
                placeholder = painterResource(id = activePhoto.fallbackDrawableRes),
                error = painterResource(id = activePhoto.fallbackDrawableRes),
                contentDescription = if (isOdia) activePhoto.captionOr else activePhoto.captionEn,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.High,
                modifier = Modifier.fillMaxSize()
            )

            // Gradient scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.35f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.82f)
                            )
                        )
                    )
            )

            // Top Badges: Category + 4K UHD + Live Rating
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(site.mapPinColorHex)
                    ) {
                        Text(
                            text = site.category,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.68f),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = activePhoto.resolutionLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFE0F2FE)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.72f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f (%d)", reviewSummary.averageRating, reviewSummary.reviewCount),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
            }

            // Bottom Photo Caption Overlay
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
            ) {
                Text(
                    text = if (isOdia) site.nameOr else site.nameEn,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White
                )
                Text(
                    text = if (isOdia) activePhoto.captionOr else activePhoto.captionEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFE2E8F0),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Multi-Photo Thumbnail Strip (when multiple 4K images exist)
        if (photos.size > 1) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                itemsIndexed(photos) { idx, photo ->
                    val isSelected = idx == selectedPhotoIndex
                    Box(
                        modifier = Modifier
                            .size(width = 88.dp, height = 54.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) OceanBlue else Color.Gray.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectPhotoIndex(idx) }
                            .testTag("highlight_photo_thumb_${site.slug}_$idx")
                    ) {
                        Image(
                            painter = painterResource(id = photo.fallbackDrawableRes),
                            contentDescription = photo.captionEn,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        // Summary Description & Visitor Metadata Chips
        Text(
            text = if (isOdia) site.shortSummaryOr else site.shortSummaryEn,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetadataBadgeChip(
                label = if (isOdia) "ସମୟ: ${site.timings}" else "Hours: ${site.timings}",
                modifier = Modifier.weight(1f)
            )
            MetadataBadgeChip(
                label = if (isOdia) "ଋତୁ: ${site.bestSeason}" else "Best: ${site.bestSeason}",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MetadataBadgeChip(
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

/**
 * Historical Context & Chronological Heritage Timeline Card for the selected Balasore site.
 */
@Composable
private fun TourismHighlightHistoricalContextCard(
    site: TourismHighlightSite,
    isOdia: Boolean
) {
    val history = site.historicalContext

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFFFFFBEB),
        border = BorderStroke(1.dp, Color(0xFFD97706).copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tourism_highlight_historical_context_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.HistoryEdu,
                    contentDescription = "Historical Context",
                    tint = Color(0xFFB45309),
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = if (isOdia) "ଐତିହାସିକ ପୃଷ୍ଠଭୂମି ଓ କାଳକ୍ରମ" else "Historical Context & Heritage Chronicle",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color(0xFF78350F)
                    )
                    Text(
                        text = if (isOdia) history.eraBadgeOr else history.eraBadgeEn,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFB45309)
                    )
                }
            }

            // Dynasty / Patron Badge
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFFEF3C7)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalance,
                        contentDescription = null,
                        tint = Color(0xFF92400E),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (isOdia) "ରାଜବଂଶ / ପ୍ରତିଷ୍ଠାତା: ${history.dynastyOrPatronOr}"
                        else "Patron / Dynasty: ${history.dynastyOrPatronEn}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF92400E)
                    )
                }
            }

            // Historical Narrative
            Text(
                text = if (isOdia) history.narrativeOr else history.narrativeEn,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF451A03),
                lineHeight = 18.sp
            )

            // Architectural / Geomorphological Note
            Text(
                text = if (isOdia) "ସ୍ଥାପତ୍ୟ ବିଶେଷତ୍ୱ: ${history.architecturalNotesOr}"
                else "Architecture & Heritage Note: ${history.architecturalNotesEn}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFF78350F)
            )

            HorizontalDivider(color = Color(0xFFD97706).copy(alpha = 0.25f))

            // Chronological Milestones Timeline
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                history.milestones.forEach { milestone ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFD97706),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = milestone.periodLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isOdia) milestone.titleOr else milestone.titleEn,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFF78350F)
                            )
                            Text(
                                text = if (isOdia) milestone.detailOr else milestone.detailEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF57534E)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * User Review & Rating System for the selected Balasore Tourism Highlight.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TourismHighlightReviewsSection(
    site: TourismHighlightSite,
    summary: HighlightReviewSummary,
    isOdia: Boolean,
    showReviewForm: Boolean,
    onToggleReviewForm: () -> Unit,
    reviewerName: String,
    onReviewerNameChange: (String) -> Unit,
    reviewerLocality: String,
    onReviewerLocalityChange: (String) -> Unit,
    selectedVisitType: String,
    onSelectVisitType: (String) -> Unit,
    selectedRating: Int,
    onSelectRating: (Int) -> Unit,
    comment: String,
    onCommentChange: (String) -> Unit,
    validationError: String?,
    onSubmitReview: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }
    val visitTypes = remember { listOf("FAMILY", "PILGRIMAGE", "HERITAGE_TRAIL", "PHOTOGRAPHY", "SOLO") }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tourism_highlight_reviews_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header & Write Review CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.RateReview,
                        contentDescription = "User Reviews",
                        tint = OceanBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = if (isOdia) "ଯାତ୍ରୀ ସମୀକ୍ଷା ଓ ରେଟିଂ" else "Visitor Reviews & Ratings",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "★ %.2f average across %d verified reviews",
                                summary.averageRating,
                                summary.reviewCount
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = onToggleReviewForm,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = OceanBlue),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_write_highlight_review_btn")
                ) {
                    Text(
                        text = if (showReviewForm) {
                            if (isOdia) "ବନ୍ଦ କରନ୍ତୁ" else "Cancel"
                        } else {
                            if (isOdia) "+ ସମୀକ୍ଷା ଲେଖନ୍ତୁ" else "+ Leave Review"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Star Rating Distribution Summary Bar (5★ down to 3★)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f", summary.averageRating),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = OceanBlue
                    )
                    Row {
                        repeat(5) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (star in 5 downTo 3) {
                        val count = summary.starCounts[star] ?: 0
                        val fraction = if (summary.reviewCount > 0) {
                            (count.toFloat() / summary.reviewCount.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "$star★",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.width(22.dp)
                            )
                            LinearProgressIndicator(
                                progress = { fraction },
                                color = AmberGold,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.width(18.dp)
                            )
                        }
                    }
                }
            }

            // Expandable Write-a-Review Form
            AnimatedVisibility(visible = showReviewForm) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, OceanBlue.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("highlight_review_form_container")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isOdia) "${site.nameOr} ପାଇଁ ଆପଣଙ୍କ ଅନୁଭୂତି ଲେଖନ୍ତୁ"
                            else "Share Your Experience at ${site.nameEn}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )

                        // Interactive 1-5 Star Selector
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isOdia) "ରେଟିଂ:" else "Your Rating:",
                                style = MaterialTheme.typography.labelMedium
                            )
                            for (star in 1..5) {
                                IconButton(
                                    onClick = { onSelectRating(star) },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("highlight_review_star_$star")
                                ) {
                                    Icon(
                                        imageVector = if (star <= selectedRating) Icons.Default.Star else Icons.Outlined.StarBorder,
                                        contentDescription = "Rate $star stars",
                                        tint = if (star <= selectedRating) AmberGold else Color.Gray
                                    )
                                }
                            }
                        }

                        // Visit Type Chips
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            visitTypes.forEach { type ->
                                FilterChip(
                                    selected = selectedVisitType == type,
                                    onClick = { onSelectVisitType(type) },
                                    label = { Text(type.replace("_", " "), fontSize = 11.sp) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = reviewerName,
                            onValueChange = onReviewerNameChange,
                            label = { Text(if (isOdia) "ଆପଣଙ୍କ ନାମ" else "Your Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("highlight_review_name_input")
                        )

                        OutlinedTextField(
                            value = reviewerLocality,
                            onValueChange = onReviewerLocalityChange,
                            label = { Text(if (isOdia) "ସ୍ଥାନ / ସହର" else "Locality / City") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("highlight_review_locality_input")
                        )

                        OutlinedTextField(
                            value = comment,
                            onValueChange = onCommentChange,
                            label = {
                                Text(
                                    if (isOdia) "ଆପଣଙ୍କ ସମୀକ୍ଷା (ଐତିହାସିକ ମହତ୍ତ୍ୱ, ଦୃଶ୍ୟ, ସୁବିଧା)"
                                    else "Write your review (scenery, history, tips for visitors)"
                                )
                            },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("highlight_review_comment_input")
                        )

                        if (validationError != null) {
                            Text(
                                text = validationError,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Button(
                            onClick = onSubmitReview,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldGreen),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("submit_highlight_review_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Send,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isOdia) "ସମୀକ୍ଷା ଦାଖଲ କରନ୍ତୁ" else "Submit Verified Review",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Community Review Cards Feed
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                summary.reviews.take(5).forEach { review ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("highlight_review_item_${review.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = review.reviewerName,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Verified",
                                        tint = EmeraldGreen,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    repeat(review.rating) {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = null,
                                            tint = AmberGold,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "${review.reviewerLocality} • ${dateFormat.format(Date(review.timestampMillis))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Text(
                                text = review.comment,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
