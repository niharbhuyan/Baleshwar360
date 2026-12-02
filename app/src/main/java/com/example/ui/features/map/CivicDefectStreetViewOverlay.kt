package com.example.ui.features.map

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Streetview
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.data.local.CivicReportEntity
import com.example.data.model.AppLanguage
import com.google.android.gms.maps.StreetViewPanorama
import com.google.android.gms.maps.StreetViewPanoramaView
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.StreetViewPanoramaCamera
import com.google.android.gms.maps.model.StreetViewSource
import java.util.Locale

/**
 * Embedded Google Maps Street View API overlay for inspecting a selected Balasore road defect
 * marker at street level. Automatically uses [StreetViewPanoramaView] when `MAPS_API_KEY` is
 * configured via AI Studio Secrets, and falls back gracefully to launching the exact GPS
 * panorama in Google Maps Street View when unconfigured or when outdoor imagery is unavailable.
 */
@Composable
fun CivicDefectStreetViewOverlay(
    selectedReport: CivicReportEntity,
    allReports: List<CivicReportEntity>,
    language: AppLanguage,
    onSelectReport: (CivicReportEntity) -> Unit,
    onExitStreetView: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isOdia = language == AppLanguage.ODIA

    val lat = selectedReport.latitude ?: 21.4934
    val lng = selectedReport.longitude ?: 86.9135
    val hasMapsApiKey = remember {
        val k = BuildConfig.MAPS_API_KEY.trim()
        k.length >= 16 &&
            !k.startsWith("YOUR_", ignoreCase = true) &&
            !k.contains("PLACEHOLDER", ignoreCase = true)
    }

    var headingDeg by remember { mutableFloatStateOf(34f) }
    var panoramaInstance by remember { mutableStateOf<StreetViewPanorama?>(null) }
    var panoramaUnavailable by remember(selectedReport.id) { mutableStateOf(false) }

    val streetViewPanoramaView = remember(hasMapsApiKey) {
        if (hasMapsApiKey) {
            runCatching {
                StreetViewPanoramaView(context).apply { onCreate(Bundle()) }
            }.getOrNull()
        } else {
            null
        }
    }

    DisposableEffect(lifecycleOwner, streetViewPanoramaView) {
        if (streetViewPanoramaView == null) {
            return@DisposableEffect onDispose {}
        }
        val observer = LifecycleEventObserver { _, event ->
            runCatching {
                when (event) {
                    Lifecycle.Event.ON_START -> streetViewPanoramaView.onStart()
                    Lifecycle.Event.ON_RESUME -> streetViewPanoramaView.onResume()
                    Lifecycle.Event.ON_PAUSE -> streetViewPanoramaView.onPause()
                    Lifecycle.Event.ON_STOP -> streetViewPanoramaView.onStop()
                    Lifecycle.Event.ON_DESTROY -> streetViewPanoramaView.onDestroy()
                    else -> Unit
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        runCatching {
            streetViewPanoramaView.onStart()
            streetViewPanoramaView.onResume()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                streetViewPanoramaView.onPause()
                streetViewPanoramaView.onStop()
                streetViewPanoramaView.onDestroy()
            }
        }
    }

    LaunchedEffect(panoramaInstance, lat, lng) {
        val pano = panoramaInstance ?: return@LaunchedEffect
        panoramaUnavailable = false
        pano.setPosition(LatLng(lat, lng), 150, StreetViewSource.OUTDOOR)
    }

    LaunchedEffect(panoramaInstance, headingDeg) {
        val pano = panoramaInstance ?: return@LaunchedEffect
        val camera = StreetViewPanoramaCamera.Builder()
            .bearing(headingDeg)
            .tilt(-5f)
            .zoom(0.5f)
            .build()
        pano.animateTo(camera, 350L)
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("civic_defect_street_view_overlay"),
        color = Color(0xFF0F172A)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar with defect info, heading controls, and exit back to Map View
            Surface(
                color = Color(0xFF1E293B),
                border = BorderStroke(1.dp, Color(0xFF334155))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Streetview,
                                contentDescription = "Google Maps Street View",
                                tint = Color(0xFFA78BFA),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (isOdia) "ଗୁଗୁଲ୍ ଷ୍ଟ୍ରିଟ୍ ଭ୍ୟୁ (ରାସ୍ତା ଯାଞ୍ଚ)" else "Google Maps Street View",
                                    color = Color(0xFFC4B5FD),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${selectedReport.title} • ${selectedReport.wardLocation}",
                                    color = Color(0xFFF8FAFC),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onExitStreetView,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("street_view_exit_to_map_btn"),
                            border = BorderStroke(1.dp, Color(0xFFF87171)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFCA5A5))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Return to Civic Eye Map View",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isOdia) "ମାନଚିତ୍ର" else "Map View",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Quick defect marker switcher strip
                    if (allReports.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            allReports.take(8).forEach { report ->
                                val isCurrent = report.id == selectedReport.id
                                FilterChip(
                                    selected = isCurrent,
                                    onClick = { onSelectReport(report) },
                                    modifier = Modifier.heightIn(min = 36.dp),
                                    label = {
                                        Text(
                                            text = report.title.take(26),
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF7C3AED),
                                        selectedLabelColor = Color.White,
                                        containerColor = Color(0xFF0F172A),
                                        labelColor = Color(0xFFCBD5E1)
                                    )
                                )
                            }
                        }
                    }

                    // Heading & External Google Street View controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { headingDeg = (headingDeg - 45f + 360f) % 360f },
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("street_view_rotate_left_btn"),
                            border = BorderStroke(1.dp, Color(0xFF475569)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE2E8F0))
                        ) {
                            Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = "Rotate Street View left", modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("-45°", fontSize = 11.5.sp)
                        }
                        OutlinedButton(
                            onClick = { headingDeg = (headingDeg + 45f) % 360f },
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("street_view_rotate_right_btn"),
                            border = BorderStroke(1.dp, Color(0xFF475569)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFE2E8F0))
                        ) {
                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate Street View right", modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("+45°", fontSize = 11.5.sp)
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Button(
                            onClick = { launchNativeStreetView(context, lat, lng, headingDeg) },
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("street_view_open_external_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED))
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open in Google Street View", modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isOdia) "ଖୋଲନ୍ତୁ" else "Open App",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Panorama Viewport or Fallback Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFF0B1120))
            ) {
                if (streetViewPanoramaView != null && !panoramaUnavailable) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("google_street_view_panorama_canvas"),
                        factory = {
                            streetViewPanoramaView.apply {
                                getStreetViewPanoramaAsync { pano ->
                                    panoramaInstance = pano
                                    pano.isPanningGesturesEnabled = true
                                    pano.isZoomGesturesEnabled = true
                                    pano.isUserNavigationEnabled = true
                                    pano.isStreetNamesEnabled = true
                                    pano.setOnStreetViewPanoramaChangeListener { location ->
                                        val isUnavailable = runCatching {
                                            location.panoId.isBlank()
                                        }.getOrDefault(true)
                                        if (isUnavailable) {
                                            panoramaUnavailable = true
                                        }
                                    }
                                    pano.setPosition(LatLng(lat, lng), 150, StreetViewSource.OUTDOOR)
                                }
                            }
                        }
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Streetview,
                            contentDescription = "Street View panorama preview",
                            tint = Color(0xFFA78BFA),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = selectedReport.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (!hasMapsApiKey) {
                                "Add MAPS_API_KEY in AI Studio Secrets to render embedded Google Maps Street View panoramas directly inside this panel, or open the exact road defect viewpoint in Google Street View below."
                            } else {
                                "No outdoor Google Street View imagery was found within 150m of this Balasore lane. Open Google Street View directly to inspect nearest road coverage."
                            },
                            color = Color(0xFFCBD5E1),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "GPS %.5f, %.5f • Heading %.0f° • %s",
                                    lat,
                                    lng,
                                    headingDeg,
                                    selectedReport.status
                                ),
                                color = Color(0xFF38BDF8),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { launchNativeStreetView(context, lat, lng, headingDeg) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("street_view_fallback_launch_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED))
                        ) {
                            Icon(Icons.Default.Streetview, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isOdia) "ଗୁଗୁଲ୍ ଷ୍ଟ୍ରିଟ୍ ଭ୍ୟୁ ରେ ଦେଖନ୍ତୁ" else "Inspect in Google Street View",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun launchNativeStreetView(
    context: Context,
    lat: Double,
    lng: Double,
    headingDeg: Float = 34f
) {
    val streetViewUri = Uri.parse(
        String.format(Locale.US, "google.streetview:cbll=%.6f,%.6f&cbp=0,%.0f,0,0,-5", lat, lng, headingDeg)
    )
    val mapsIntent = Intent(Intent.ACTION_VIEW, streetViewUri).apply {
        setPackage("com.google.android.apps.maps")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(mapsIntent)
    } catch (_: Exception) {
        val webPanoUrl = String.format(
            Locale.US,
            "https://www.google.com/maps/@?api=1&map_action=pano&viewpoint=%.6f,%.6f&heading=%.0f&pitch=-5",
            lat,
            lng,
            headingDeg
        )
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(webPanoUrl))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
