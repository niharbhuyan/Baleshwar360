package com.example.ui.features.civic

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.WaterDamage
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.R
import com.example.util.BalasoreHapticHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Encodes and decodes multi-photo attachments inside existing single-string `photoUri` /
 * `photoBase64` fields using the `|||` delimiter so Room DB and Firestore schemas remain
 * 100% backward compatible with single-photo reports.
 */
object CivicPhotoCodec {
    const val DELIMITER = "|||"
    const val MAX_PHOTOS = 4

    fun parsePhotos(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(DELIMITER)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_PHOTOS)
    }

    fun encodePhotos(photos: List<String>): String? {
        val cleaned = photos
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_PHOTOS)
        return cleaned.takeIf { it.isNotEmpty() }?.joinToString(DELIMITER)
    }

    fun mergePhotoSources(photoBase64: String?, photoUrl: String?): List<String> {
        val base64Items = parsePhotos(photoBase64)
        if (base64Items.isNotEmpty()) return base64Items
        return parsePhotos(photoUrl)
    }
}

/**
 * Swipeable multi-photo gallery for Civic Eye report cards.
 * - Renders a smooth `HorizontalPager` with animated pill indicators, `1 / N` counter badge,
 *   and accessible left/right navigation controls when 2+ photos are attached.
 * - Renders a clean single-photo preview when only 1 photo is attached.
 * - Tapping any photo opens a full-screen swipeable lightbox viewer.
 */
@Composable
fun CivicReportPhotoGallery(
    photos: List<String>,
    reportId: String,
    reportTitle: String,
    wardLocation: String = "",
    height: Dp = 184.dp,
    modifier: Modifier = Modifier
) {
    val cleanPhotos = remember(photos) {
        photos.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(CivicPhotoCodec.MAX_PHOTOS)
    }
    if (cleanPhotos.isEmpty()) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var lightboxInitialIndex by remember(reportId, cleanPhotos.size) { mutableIntStateOf(-1) }

    val hasMultiple = cleanPhotos.size > 1
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { cleanPhotos.size }
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .testTag("civic_report_gallery_${reportId}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (hasMultiple) {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("civic_report_gallery_pager_${reportId}")
                ) { pageIndex ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable {
                                BalasoreHapticHelper.vibrateButtonClick(context)
                                lightboxInitialIndex = pageIndex
                            }
                            .testTag("civic_report_gallery_slide_${reportId}_${pageIndex}")
                    ) {
                        CivicEvidencePhotoView(
                            photoSource = cleanPhotos[pageIndex],
                            contentDescription = stringResource(
                                R.string.civic_eye_gallery_photo_cd,
                                pageIndex + 1,
                                cleanPhotos.size,
                                reportTitle
                            ),
                            wardLocation = wardLocation,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable {
                            BalasoreHapticHelper.vibrateButtonClick(context)
                            lightboxInitialIndex = 0
                        }
                        .testTag("civic_report_gallery_single_${reportId}")
                ) {
                    CivicEvidencePhotoView(
                        photoSource = cleanPhotos.first(),
                        contentDescription = stringResource(
                            R.string.civic_eye_gallery_photo_cd,
                            1,
                            1,
                            reportTitle
                        ),
                        wardLocation = wardLocation,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Bottom subtle dark gradient scrim for crisp indicator legibility
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(54.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f))
                        )
                    )
            )

            // Top-right gallery counter pill (e.g. "1 / 3") or zoom badge
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.68f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .testTag("civic_report_gallery_counter_${reportId}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (hasMultiple) Icons.Default.Collections else Icons.Default.Fullscreen,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (hasMultiple) {
                            "${pagerState.currentPage + 1} / ${cleanPhotos.size}"
                        } else {
                            stringResource(R.string.civic_eye_gallery_single_badge)
                        },
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (hasMultiple) {
                // Top-left subtle swipe cue pill on first photo
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.54f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Swipe,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = stringResource(R.string.civic_eye_gallery_swipe_hint, cleanPhotos.size),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Accessible Left Arrow Button (48.dp touch target)
                if (pagerState.currentPage > 0) {
                    IconButton(
                        onClick = {
                            BalasoreHapticHelper.vibrateButtonClick(context)
                            scope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .minimumInteractiveComponentSize()
                            .testTag("civic_report_gallery_prev_${reportId}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.56f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.civic_eye_gallery_prev_cd),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Accessible Right Arrow Button (48.dp touch target)
                if (pagerState.currentPage < cleanPhotos.lastIndex) {
                    IconButton(
                        onClick = {
                            BalasoreHapticHelper.vibrateButtonClick(context)
                            scope.launch {
                                pagerState.animateScrollToPage(
                                    (pagerState.currentPage + 1).coerceAtMost(cleanPhotos.lastIndex)
                                )
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .minimumInteractiveComponentSize()
                            .testTag("civic_report_gallery_next_${reportId}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.56f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.civic_eye_gallery_next_cd),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Animated spring dot indicators at bottom center
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.42f))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag("civic_report_gallery_dots_${reportId}"),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(cleanPhotos.size) { dotIdx ->
                        val isSelected = pagerState.currentPage == dotIdx
                        val dotWidth by animateDpAsState(
                            targetValue = if (isSelected) 18.dp else 6.dp,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "gallery_dot_width"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (isSelected) Color.White else Color.White.copy(alpha = 0.48f),
                            label = "gallery_dot_color"
                        )
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(dotColor)
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(dotIdx) }
                                }
                        )
                    }
                }
            }
        }
    }

    // Full-screen swipeable lightbox dialog
    if (lightboxInitialIndex >= 0) {
        CivicPhotoLightboxDialog(
            photos = cleanPhotos,
            initialPage = lightboxInitialIndex.coerceIn(0, cleanPhotos.lastIndex),
            reportTitle = reportTitle,
            wardLocation = wardLocation,
            onDismiss = { lightboxInitialIndex = -1 }
        )
    }
}

@Composable
fun CivicPhotoLightboxDialog(
    photos: List<String>,
    initialPage: Int,
    reportTitle: String,
    wardLocation: String,
    onDismiss: () -> Unit
) {
    if (photos.isEmpty()) return
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = initialPage.coerceIn(0, photos.lastIndex),
        pageCount = { photos.size }
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
            border = BorderStroke(1.dp, Color(0xFF334155)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("civic_photo_lightbox_dialog")
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = reportTitle,
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                R.string.civic_eye_gallery_lightbox_subtitle,
                                pagerState.currentPage + 1,
                                photos.size
                            ),
                            color = Color(0xFF94A3B8),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("civic_photo_lightbox_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.civic_eye_gallery_close_cd),
                            tint = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 260.dp, max = 420.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF020617))
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        CivicEvidencePhotoView(
                            photoSource = photos[page],
                            contentDescription = stringResource(
                                R.string.civic_eye_gallery_photo_cd,
                                page + 1,
                                photos.size,
                                reportTitle
                            ),
                            wardLocation = wardLocation,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    if (photos.size > 1) {
                        if (pagerState.currentPage > 0) {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = stringResource(R.string.civic_eye_gallery_prev_cd),
                                        tint = Color.White
                                    )
                                }
                            }
                        }

                        if (pagerState.currentPage < photos.lastIndex) {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = stringResource(R.string.civic_eye_gallery_next_cd),
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                if (photos.size > 1) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(photos.size) { idx ->
                            val active = pagerState.currentPage == idx
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .height(7.dp)
                                    .width(if (active) 20.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(if (active) Color(0xFF38BDF8) else Color(0xFF475569))
                                    .clickable {
                                        scope.launch { pagerState.animateScrollToPage(idx) }
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Renders a single Civic Eye evidence image from any supported source:
 * Base64 Data URI, `http(s)://` URL, `content://`/`file://` URI, local file path, or
 * bundled `preset://` civic evidence scene cards.
 */
@Composable
fun CivicEvidencePhotoView(
    photoSource: String,
    contentDescription: String,
    wardLocation: String = "",
    contentScale: ContentScale = ContentScale.Crop,
    modifier: Modifier = Modifier
) {
    if (photoSource.startsWith("preset://", ignoreCase = true)) {
        CivicPresetEvidenceCard(
            presetKey = photoSource.removePrefix("preset://"),
            wardLocation = wardLocation,
            modifier = modifier
        )
        return
    }

    val isRemoteUrl = photoSource.startsWith("http://", ignoreCase = true) ||
        photoSource.startsWith("https://", ignoreCase = true)

    if (isRemoteUrl) {
        AsyncImage(
            model = photoSource,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
        return
    }

    val context = LocalContext.current
    val decodedBitmap by produceState<Bitmap?>(initialValue = null, key1 = photoSource) {
        value = withContext(Dispatchers.IO) {
            when {
                photoSource.startsWith("data:image", ignoreCase = true) ->
                    CivicEyeMediaAndLocationHelper.decodeBase64Photo(photoSource)
                photoSource.startsWith("content://", ignoreCase = true) ||
                    photoSource.startsWith("file://", ignoreCase = true) ->
                    CivicEyeMediaAndLocationHelper.decodeSampledBitmap(
                        context = context,
                        uri = Uri.parse(photoSource),
                        maxDimPx = 960
                    )
                else -> {
                    val file = File(photoSource)
                    if (file.exists()) {
                        CivicEyeMediaAndLocationHelper.decodeSampledBitmap(
                            context = context,
                            file = file,
                            maxDimPx = 960
                        )
                    } else {
                        CivicEyeMediaAndLocationHelper.decodeBase64Photo(photoSource)
                    }
                }
            }
        }
    }

    val resolvedBitmap = decodedBitmap
    if (resolvedBitmap != null) {
        Image(
            bitmap = resolvedBitmap.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        AsyncImage(
            model = photoSource,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    }
}

private data class PresetEvidenceVisual(
    val angleTag: String,
    val title: String,
    val detail: String,
    val icon: ImageVector,
    val gradient: List<Color>,
    val accent: Color
)

@Composable
private fun CivicPresetEvidenceCard(
    presetKey: String,
    wardLocation: String,
    modifier: Modifier = Modifier
) {
    val visual = remember(presetKey) {
        when (presetKey.lowercase()) {
            "pothole_ot_road" -> PresetEvidenceVisual(
                angleTag = "WIDE ROAD VIEW",
                title = "OT Road Surface Cluster",
                detail = "Asphalt subsidence across 4m northbound lane near Phandi Chhak",
                icon = Icons.Default.Traffic,
                gradient = listOf(Color(0xFF431407), Color(0xFF9A3412), Color(0xFFEA580C)),
                accent = Color(0xFFFDBA74)
            )
            "pothole_ot_road_closeup" -> PresetEvidenceVisual(
                angleTag = "DEPTH CLOSE-UP",
                title = "Crater Depth ~18 cm",
                detail = "Standing rainwater obscuring sharp aggregate edge for two-wheelers",
                icon = Icons.Default.ReportProblem,
                gradient = listOf(Color(0xFF1E293B), Color(0xFF7C2D12), Color(0xFFC2410C)),
                accent = Color(0xFFFED7AA)
            )
            "pothole_ot_road_traffic" -> PresetEvidenceVisual(
                angleTag = "COMMUTER IMPACT",
                title = "Peak-Hour Bottleneck",
                detail = "Auto-rickshaws & school buses swerving into opposite shoulder",
                icon = Icons.Default.Build,
                gradient = listOf(Color(0xFF0F172A), Color(0xFF334155), Color(0xFFB45309)),
                accent = Color(0xFFFDE68A)
            )
            "streetlight_fm_road" -> PresetEvidenceVisual(
                angleTag = "NIGHT OUTAGE VIEW",
                title = "Dark 6-Pole Corridor",
                detail = "Unlit solar LED poles along FM University approach stretch",
                icon = Icons.Default.FlashlightOn,
                gradient = listOf(Color(0xFF0F172A), Color(0xFF1E3A8A), Color(0xFF312E81)),
                accent = Color(0xFFFDE047)
            )
            "streetlight_fm_road_restored" -> PresetEvidenceVisual(
                angleTag = "AFTER REPAIR ✓",
                title = "Solar Controller Restored",
                detail = "TPNODL lineman replaced charge unit; full night illumination verified",
                icon = Icons.Default.FlashlightOn,
                gradient = listOf(Color(0xFF064E3B), Color(0xFF047857), Color(0xFF0D9488)),
                accent = Color(0xFFA7F3D0)
            )
            "water_supply_motiganj" -> PresetEvidenceVisual(
                angleTag = "PIPELINE LEAK VIEW",
                title = "Motiganj Main Line Seepage",
                detail = "Treated potable water pooling along east bazaar shoulder",
                icon = Icons.Default.Opacity,
                gradient = listOf(Color(0xFF0C4A6E), Color(0xFF0369A1), Color(0xFF0284C7)),
                accent = Color(0xFFBAE6FD)
            )
            "water_supply_motiganj_valve" -> PresetEvidenceVisual(
                angleTag = "VALVE CHAMBER ANGLE",
                title = "Damaged Gate-Valve Seal",
                detail = "WATCO pressure drop affecting adjacent residential taps",
                icon = Icons.Default.WaterDamage,
                gradient = listOf(Color(0xFF172554), Color(0xFF1D4ED8), Color(0xFF0EA5E9)),
                accent = Color(0xFFE0F2FE)
            )
            "drain_cinema_chhak" -> PresetEvidenceVisual(
                angleTag = "CULVERT INFLOW",
                title = "Blocked Storm Grating",
                detail = "Silt & plastic debris backing up monsoon runoff at Cinema Chhak",
                icon = Icons.Default.WaterDamage,
                gradient = listOf(Color(0xFF164E63), Color(0xFF0E7490), Color(0xFF0369A1)),
                accent = Color(0xFFA5F3FC)
            )
            "drain_cinema_chhak_overflow" -> PresetEvidenceVisual(
                angleTag = "STREET WATERLOGGING",
                title = "Storefront Runoff Spillover",
                detail = "Ankle-deep rainwater spilling across pedestrian walkway",
                icon = Icons.Default.ReportProblem,
                gradient = listOf(Color(0xFF1E1B4B), Color(0xFF3730A3), Color(0xFF0284C7)),
                accent = Color(0xFFC7D2FE)
            )
            else -> PresetEvidenceVisual(
                angleTag = "FIELD EVIDENCE",
                title = "Geo-Tagged Civic Photo",
                detail = "Citizen-submitted visual record for Balasore municipal verification",
                icon = Icons.Default.PhotoCamera,
                gradient = listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF0369A1)),
                accent = Color(0xFF7DD3FC)
            )
        }
    }

    Box(
        modifier = modifier
            .background(Brush.linearGradient(visual.gradient))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        // Large translucent decorative icon watermark
        Icon(
            imageVector = visual.icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.12f),
            modifier = Modifier
                .size(104.dp)
                .align(Alignment.CenterEnd)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 26.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = visual.accent.copy(alpha = 0.22f),
                border = BorderStroke(1.dp, visual.accent.copy(alpha = 0.5f))
            ) {
                Text(
                    text = visual.angleTag,
                    color = visual.accent,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = visual.title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = visual.detail,
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (wardLocation.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = visual.accent,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = wardLocation,
                        color = visual.accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
