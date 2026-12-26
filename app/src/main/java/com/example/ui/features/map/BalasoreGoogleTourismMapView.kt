package com.example.ui.features.map

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.core.R
import com.example.data.local.CivicReportEntity
import com.example.data.local.HotspotEntity
import com.example.data.maps.BalasoreMapsApiKeyManager
import com.example.data.maps.BalasoreWeatherAlertZone
import com.example.data.maps.LiveAnimatedRadarGoogleTileProvider
import com.example.data.maps.OpenWeatherRadarLayer
import com.example.data.maps.OpenWeatherRadarTileEngine
import com.example.data.maps.RadarAnimationFrame
import com.example.data.maps.TourismHotspotSchema
import com.example.data.maps.toTourismHotspotSchema
import com.example.data.model.AppLanguage
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CircleOptions
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.TileOverlay
import com.google.android.gms.maps.model.TileOverlayOptions

/**
 * Checks whether a real Google Maps API key is configured via AI Studio Secrets / BuildConfig
 * (filtering out placeholder template values).
 */
fun hasValidGoogleMapsApiKey(context: Context): Boolean {
    val autoKey = runCatching { BalasoreMapsApiKeyManager.autoPopulateMapsApiKey(context) }
        .getOrDefault("")
        .trim()
    val buildKey = BuildConfig.MAPS_API_KEY.trim()
    val candidate = autoKey.ifBlank { buildKey }
    if (candidate.isBlank()) return false
    val upper = candidate.uppercase()
    if (upper.startsWith("YOUR_") || upper.contains("PLACEHOLDER") || upper.contains("DEFAULT_VALUE")) {
        return false
    }
    return candidate.length >= 16
}

/**
 * Typed payload attached to each Google Maps [Marker.tag] so marker click listeners and
 * custom [GoogleMap.InfoWindowAdapter] views can render location-specific details safely.
 */
sealed interface GoogleTourismMarkerTag {
    data class HotspotPin(val hotspot: HotspotEntity) : GoogleTourismMarkerTag
    data class CivicPin(val report: CivicReportEntity) : GoogleTourismMarkerTag
    data class ExtraPoiPin(val poi: BalasoreCivicPoi) : GoogleTourismMarkerTag
}

/**
 * Camera & InfoWindow controller for [BalasoreGoogleTourismMapView], allowing Compose buttons
 * (Zoom In, Zoom Out, Fit All, Recenter, Quick-Jump pills) to drive the active [GoogleMap].
 */
class BalasoreGoogleMapController {
    internal var googleMap: GoogleMap? = null
    internal val hotspotMarkers: MutableMap<String, Marker> = mutableMapOf()
    internal val civicMarkers: MutableMap<String, Marker> = mutableMapOf()

    fun animateTo(lat: Double, lng: Double, zoom: Float? = null) {
        val map = googleMap ?: return
        val target = LatLng(lat, lng)
        val update = if (zoom != null) {
            CameraUpdateFactory.newLatLngZoom(target, zoom)
        } else {
            CameraUpdateFactory.newLatLng(target)
        }
        runCatching { map.animateCamera(update) }
    }

    fun showHotspotInfoWindow(spotId: String) {
        runCatching { hotspotMarkers[spotId]?.showInfoWindow() }
    }

    fun zoomIn() {
        runCatching { googleMap?.animateCamera(CameraUpdateFactory.zoomIn()) }
    }

    fun zoomOut() {
        runCatching { googleMap?.animateCamera(CameraUpdateFactory.zoomOut()) }
    }

    fun fitBounds(
        points: List<LatLng>,
        fallbackCenter: LatLng = LatLng(21.4934, 86.9335),
        fallbackZoom: Float = 11.4f
    ) {
        val map = googleMap ?: return
        runCatching {
            if (points.size >= 2) {
                val builder = LatLngBounds.Builder()
                points.forEach { builder.include(it) }
                map.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 110))
            } else if (points.size == 1) {
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(points.first(), 13.5f))
            } else {
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(fallbackCenter, fallbackZoom))
            }
        }
    }
}

/**
 * Reusable Google Maps SDK [MapView] composable for Balasore Tourism Maps.
 *
 * Renders interactive location markers with custom category pin artwork and a rich custom
 * [GoogleMap.InfoWindowAdapter] displaying each spot's **description, entry fee, and timings**
 * on tap, alongside optional Civic Eye status pins, Weather Alert zone circles, proximity
 * filter rings, and supporting civic POIs.
 */
@Composable
fun BalasoreGoogleTourismMapView(
    hotspots: List<HotspotEntity>,
    civicReports: List<CivicReportEntity> = emptyList(),
    extraPois: List<BalasoreCivicPoi> = emptyList(),
    weatherZones: List<BalasoreWeatherAlertZone> = emptyList(),
    heritageGeofenceSpots: List<HotspotEntity> = emptyList(),
    triggeredHeritageIds: Set<String> = emptySet(),
    heritageGeofenceRadiusMeters: Double = 500.0,
    radiusCenter: LatLng? = null,
    radiusKm: Double? = null,
    selectedHotspotId: String? = null,
    selectedCivicReportId: String? = null,
    language: AppLanguage = AppLanguage.ENGLISH,
    mapType: Int = GoogleMap.MAP_TYPE_NORMAL,
    showPrecipitationRadar: Boolean = false,
    radarLayer: OpenWeatherRadarLayer = OpenWeatherRadarLayer.PRECIPITATION,
    radarOpacity: Float = 0.75f,
    radarRefreshNonce: Int = 0,
    animatedRadarFrame: RadarAnimationFrame? = null,
    initialCenter: LatLng = LatLng(21.4934, 86.9335),
    initialZoom: Float = 11.2f,
    controller: BalasoreGoogleMapController = remember { BalasoreGoogleMapController() },
    onHotspotSelected: (HotspotEntity) -> Unit = {},
    onHotspotInfoWindowClick: (HotspotEntity) -> Unit = {},
    onCivicReportSelected: (CivicReportEntity) -> Unit = {},
    onExtraPoiSelected: (BalasoreCivicPoi) -> Unit = {},
    onWeatherZoneClick: (BalasoreWeatherAlertZone) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentHotspotSelected by rememberUpdatedState(onHotspotSelected)
    val currentHotspotInfoClick by rememberUpdatedState(onHotspotInfoWindowClick)
    val currentCivicSelected by rememberUpdatedState(onCivicReportSelected)
    val currentExtraPoiSelected by rememberUpdatedState(onExtraPoiSelected)
    val currentWeatherZoneClick by rememberUpdatedState(onWeatherZoneClick)
    val currentLanguage by rememberUpdatedState(language)

    var googleMapInstance by remember { mutableStateOf<GoogleMap?>(null) }
    var hasInitializedCamera by remember { mutableStateOf(false) }
    val radarTileProvider = remember(context, radarLayer, radarRefreshNonce) {
        OpenWeatherRadarTileEngine.buildGoogleTileProvider(
            context = context.applicationContext ?: context,
            layer = radarLayer
        )
    }
    val animatedRadarTileProvider = remember(context, animatedRadarFrame?.id) {
        animatedRadarFrame?.let { frame ->
            LiveAnimatedRadarGoogleTileProvider(
                context = context.applicationContext ?: context,
                frame = frame
            )
        }
    }

    val mapView = remember(context) {
        runCatching { MapsInitializer.initialize(context.applicationContext) }
        MapView(context).apply {
            onCreate(Bundle())
        }
    }

    // Properly tie Google Maps SDK MapView lifecycle to Compose LifecycleOwner
    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            runCatching {
                when (event) {
                    Lifecycle.Event.ON_START -> mapView.onStart()
                    Lifecycle.Event.ON_RESUME -> mapView.onResume()
                    Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                    Lifecycle.Event.ON_STOP -> mapView.onStop()
                    Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                    else -> Unit
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        // Ensure active visible MapView starts & resumes when mounted inside an already-resumed screen
        runCatching {
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                mapView.onStart()
            }
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                mapView.onResume()
            }
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.googleMap = null
            controller.hotspotMarkers.clear()
            controller.civicMarkers.clear()
            runCatching {
                mapView.onPause()
                mapView.onStop()
                mapView.onDestroy()
            }
        }
    }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = {
            mapView.apply {
                getMapAsync { gMap ->
                    googleMapInstance = gMap
                    controller.googleMap = gMap
                    gMap.uiSettings.apply {
                        isZoomControlsEnabled = false
                        isCompassEnabled = true
                        isMapToolbarEnabled = true
                        isRotateGesturesEnabled = true
                        isTiltGesturesEnabled = true
                    }
                    gMap.setInfoWindowAdapter(
                        TourismGoogleInfoWindowAdapter(
                            context = context,
                            languageProvider = { currentLanguage }
                        )
                    )
                    gMap.setOnMarkerClickListener { marker ->
                        marker.showInfoWindow()
                        gMap.animateCamera(CameraUpdateFactory.newLatLng(marker.position))
                        when (val tag = marker.tag) {
                            is GoogleTourismMarkerTag.HotspotPin -> currentHotspotSelected(tag.hotspot)
                            is GoogleTourismMarkerTag.CivicPin -> currentCivicSelected(tag.report)
                            is GoogleTourismMarkerTag.ExtraPoiPin -> currentExtraPoiSelected(tag.poi)
                        }
                        true
                    }
                    gMap.setOnInfoWindowClickListener { marker ->
                        when (val tag = marker.tag) {
                            is GoogleTourismMarkerTag.HotspotPin -> currentHotspotInfoClick(tag.hotspot)
                            is GoogleTourismMarkerTag.CivicPin -> currentCivicSelected(tag.report)
                            is GoogleTourismMarkerTag.ExtraPoiPin -> currentExtraPoiSelected(tag.poi)
                        }
                    }
                    gMap.setOnCircleClickListener { circle ->
                        val wx = circle.tag as? BalasoreWeatherAlertZone
                        if (wx != null) {
                            currentWeatherZoneClick(wx)
                        }
                    }
                    if (!hasInitializedCamera) {
                        hasInitializedCamera = true
                        gMap.moveCamera(CameraUpdateFactory.newLatLngZoom(initialCenter, initialZoom))
                    }
                }
            }
        },
        update = {
            val gMap = googleMapInstance ?: return@AndroidView
            gMap.mapType = mapType
            gMap.clear()
            controller.hotspotMarkers.clear()
            controller.civicMarkers.clear()

            // 0. Optional Live Animated Doppler / OpenWeatherMap Precipitation Radar Tile Overlay
            if (showPrecipitationRadar) {
                val activeProvider = if (radarLayer == OpenWeatherRadarLayer.PRECIPITATION && animatedRadarTileProvider != null) {
                    animatedRadarTileProvider
                } else {
                    radarTileProvider
                }
                gMap.addTileOverlay(
                    TileOverlayOptions()
                        .tileProvider(activeProvider)
                        .transparency((1.0f - radarOpacity).coerceIn(0f, 0.9f))
                        .zIndex(1.5f)
                )
            }

            // 1. Optional proximity filter radius ring (5km / 10km / 25km)
            if (radiusCenter != null && radiusKm != null && radiusKm > 0.0) {
                gMap.addCircle(
                    CircleOptions()
                        .center(radiusCenter)
                        .radius(radiusKm * 1000.0)
                        .strokeColor(Color.rgb(2, 132, 199))
                        .strokeWidth(4f)
                        .fillColor(Color.argb(32, 56, 189, 248))
                        .zIndex(1f)
                )
            }

            // 2. Optional Weather Alert zone circles
            weatherZones.forEach { wx ->
                val stroke = when (wx.severity) {
                    "CRITICAL" -> Color.rgb(220, 38, 38)
                    "SEVERE" -> Color.rgb(234, 88, 12)
                    else -> Color.rgb(217, 119, 6)
                }
                val fill = when (wx.severity) {
                    "CRITICAL" -> Color.argb(54, 220, 38, 38)
                    "SEVERE" -> Color.argb(46, 234, 88, 12)
                    else -> Color.argb(40, 217, 119, 6)
                }
                val circle = gMap.addCircle(
                    CircleOptions()
                        .center(LatLng(wx.centerLat, wx.centerLng))
                        .radius(wx.radiusMeters)
                        .strokeColor(stroke)
                        .strokeWidth(4.5f)
                        .fillColor(fill)
                        .clickable(true)
                        .zIndex(2f)
                )
                circle.tag = wx
            }

            // 2b. Heritage 500-meter Geofence radius zones
            heritageGeofenceSpots.forEach { spot ->
                val isTriggered = spot.id in triggeredHeritageIds
                val stroke = if (isTriggered) Color.rgb(5, 150, 105) else Color.rgb(79, 70, 229)
                val fill = if (isTriggered) Color.argb(66, 16, 185, 129) else Color.argb(42, 99, 102, 241)
                gMap.addCircle(
                    CircleOptions()
                        .center(LatLng(spot.latitude, spot.longitude))
                        .radius(heritageGeofenceRadiusMeters)
                        .strokeColor(stroke)
                        .strokeWidth(if (isTriggered) 5.5f else 4f)
                        .fillColor(fill)
                        .zIndex(3f)
                )
            }

            // 3. Interactive Tourist Location Markers (description, entry fee, timings in InfoWindow)
            var markerToShowWindow: Marker? = displayTourismHotspotsOnInteractiveMap(
                googleMap = gMap,
                context = context,
                hotspots = hotspots.map { it.toTourismHotspotSchema() },
                selectedHotspotId = if (selectedCivicReportId == null) selectedHotspotId else null,
                language = language,
                controller = controller
            )

            // 4. Civic Eye Reported Issues Layer (distinct Pending / In-Progress / Resolved pins)
            civicReports.forEach { report ->
                val lat = report.latitude ?: return@forEach
                val lon = report.longitude ?: return@forEach
                val isSelected = report.id == selectedCivicReportId
                val style = CivicPinStatusStyle.resolve(report.status)
                val iconDescriptor = createCivicBitmapDescriptor(
                    context = context,
                    rawStatus = report.status,
                    isSelected = isSelected
                )
                val marker = gMap.addMarker(
                    MarkerOptions()
                        .position(LatLng(lat, lon))
                        .title("[${if (language == AppLanguage.ODIA) style.labelOr else style.labelEn}] ${report.title}")
                        .snippet("${report.wardLocation} • ${report.category}")
                        .icon(iconDescriptor)
                        .anchor(0.5f, 1.0f)
                        .zIndex(if (isSelected) 18f else 8f)
                )
                if (marker != null) {
                    marker.tag = GoogleTourismMarkerTag.CivicPin(report)
                    controller.civicMarkers[report.id] = marker
                    if (isSelected) {
                        markerToShowWindow = marker
                    }
                }
            }

            // 5. Optional supporting Civic POIs (News, Weather, Shelters, Police, Hospitals)
            extraPois.forEach { poi ->
                val hue = when (poi.layer) {
                    BalasoreMapLayer.NEWS_LOCATIONS -> BitmapDescriptorFactory.HUE_VIOLET
                    BalasoreMapLayer.WEATHER_ALERTS -> BitmapDescriptorFactory.HUE_ORANGE
                    BalasoreMapLayer.CYCLONE_SHELTERS -> BitmapDescriptorFactory.HUE_GREEN
                    BalasoreMapLayer.POLICE_STATIONS -> BitmapDescriptorFactory.HUE_BLUE
                    BalasoreMapLayer.HOSPITALS -> BitmapDescriptorFactory.HUE_RED
                    else -> BitmapDescriptorFactory.HUE_AZURE
                }
                val marker = gMap.addMarker(
                    MarkerOptions()
                        .position(LatLng(poi.latitude, poi.longitude))
                        .title(poi.name)
                        .snippet("${poi.subtitle} • ${poi.contactPhone}")
                        .icon(BitmapDescriptorFactory.defaultMarker(hue))
                        .zIndex(5f)
                )
                if (marker != null) {
                    marker.tag = GoogleTourismMarkerTag.ExtraPoiPin(poi)
                }
            }

            markerToShowWindow?.let { m ->
                runCatching { m.showInfoWindow() }
            }
        }
    )
}

/**
 * Displays normalized [TourismHotspotSchema] entries on an interactive [GoogleMap] with
 * category-coded icons, coordinate pins, rich description snippets, optional controller tracking,
 * and camera bounds fitting. Returns the [Marker] matching [selectedHotspotId], if any.
 */
fun displayTourismHotspotsOnInteractiveMap(
    googleMap: GoogleMap,
    context: Context,
    hotspots: List<TourismHotspotSchema>,
    selectedHotspotId: String? = null,
    language: AppLanguage = AppLanguage.ENGLISH,
    controller: BalasoreGoogleMapController? = null,
    markerRegistry: MutableMap<String, Marker>? = null,
    fitCameraToBounds: Boolean = false
): Marker? {
    var selectedMarker: Marker? = null
    val validPoints = mutableListOf<LatLng>()

    hotspots.filter { it.coordinates.isValid() }.forEach { schema ->
        val isSelected = selectedHotspotId != null && schema.id == selectedHotspotId
        val iconDescriptor = createTourismBitmapDescriptor(
            context = context,
            category = schema.category,
            spotName = schema.name,
            isSelected = isSelected,
            isFavorite = schema.isFavorite
        )
        val displayTitle = if (language == AppLanguage.ODIA && schema.odiaName.isNotBlank()) {
            schema.odiaName
        } else {
            schema.name
        }
        val entryText = schema.entryFee.ifBlank { "Free Entry" }
        val timingText = schema.timings.ifBlank { "6:00 AM - 6:00 PM" }
        val descSnippet = schema.effectiveDescription.take(72)
        val position = LatLng(schema.latitude, schema.longitude)
        validPoints.add(position)

        val marker = googleMap.addMarker(
            MarkerOptions()
                .position(position)
                .title(displayTitle)
                .snippet("$descSnippet • $timingText • $entryText")
                .icon(iconDescriptor)
                .anchor(0.5f, 1.0f)
                .zIndex(if (isSelected) 20f else 10f)
        )
        if (marker != null) {
            marker.tag = GoogleTourismMarkerTag.HotspotPin(schema.toHotspotEntity())
            controller?.hotspotMarkers?.set(schema.id, marker)
            markerRegistry?.set(schema.id, marker)
            if (isSelected) {
                selectedMarker = marker
            }
        }
    }

    if (fitCameraToBounds && validPoints.isNotEmpty()) {
        runCatching {
            if (validPoints.size >= 2) {
                val builder = LatLngBounds.Builder()
                validPoints.forEach { builder.include(it) }
                googleMap.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 100))
            } else {
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(validPoints.first(), 13.5f))
            }
        }
    }

    return selectedMarker
}

private fun createTourismBitmapDescriptor(
    context: Context,
    category: String,
    spotName: String,
    isSelected: Boolean,
    isFavorite: Boolean
): BitmapDescriptor {
    return runCatching {
        val drawable = BalasoreTourismMarkerIconFactory.createDrawable(
            context = context,
            category = category,
            spotName = spotName,
            isSelected = isSelected,
            isFavorite = isFavorite
        )
        BitmapDescriptorFactory.fromBitmap(drawable.bitmap)
    }.getOrElse {
        val hue = when (TourismPinCategory.resolve(category, spotName)) {
            TourismPinCategory.BEACH -> BitmapDescriptorFactory.HUE_AZURE
            TourismPinCategory.TEMPLE -> BitmapDescriptorFactory.HUE_ORANGE
            TourismPinCategory.PICNIC -> BitmapDescriptorFactory.HUE_GREEN
            TourismPinCategory.WILDLIFE -> BitmapDescriptorFactory.HUE_GREEN
            TourismPinCategory.HERITAGE -> BitmapDescriptorFactory.HUE_VIOLET
            TourismPinCategory.PORT -> BitmapDescriptorFactory.HUE_CYAN
        }
        BitmapDescriptorFactory.defaultMarker(hue)
    }
}

private fun createCivicBitmapDescriptor(
    context: Context,
    rawStatus: String?,
    isSelected: Boolean
): BitmapDescriptor {
    return runCatching {
        val drawable = BalasoreCivicPinIconFactory.createDrawable(
            context = context,
            rawStatus = rawStatus,
            isSelected = isSelected
        )
        BitmapDescriptorFactory.fromBitmap(drawable.bitmap)
    }.getOrElse {
        val hue = when (CivicPinStatusStyle.resolve(rawStatus)) {
            CivicPinStatusStyle.PENDING -> BitmapDescriptorFactory.HUE_ORANGE
            CivicPinStatusStyle.IN_PROGRESS -> BitmapDescriptorFactory.HUE_AZURE
            CivicPinStatusStyle.RESOLVED -> BitmapDescriptorFactory.HUE_GREEN
        }
        BitmapDescriptorFactory.defaultMarker(hue)
    }
}

/**
 * Custom [GoogleMap.InfoWindowAdapter] reusing the rich Balasore callout card layout to display
 * each clicked tourist location's **description, entry fee, and timings**, or a Civic Eye
 * report summary when a Civic Eye pin is tapped.
 */
private class TourismGoogleInfoWindowAdapter(
    private val context: Context,
    private val languageProvider: () -> AppLanguage
) : GoogleMap.InfoWindowAdapter {

    override fun getInfoWindow(marker: Marker): View? {
        val tag = marker.tag as? GoogleTourismMarkerTag ?: return null
        val isOdia = languageProvider() == AppLanguage.ODIA
        return when (tag) {
            is GoogleTourismMarkerTag.HotspotPin -> inflateHotspotInfoWindow(tag.hotspot, isOdia)
            is GoogleTourismMarkerTag.CivicPin -> inflateCivicInfoWindow(tag.report, isOdia)
            is GoogleTourismMarkerTag.ExtraPoiPin -> null // Use clean default Google Maps bubble for auxiliary POIs
        }
    }

    override fun getInfoContents(marker: Marker): View? = null

    private fun inflateHotspotInfoWindow(spot: HotspotEntity, isOdia: Boolean): View {
        val view = LayoutInflater.from(context).inflate(R.layout.osm_tourism_callout, null)
        val style = TourismPinCategory.resolve(spot.category, spot.name)

        val tvCategory = view.findViewById<TextView>(R.id.tv_callout_category)
        val tvDistance = view.findViewById<TextView>(R.id.tv_callout_distance)
        val btnClose = view.findViewById<TextView>(R.id.btn_callout_close)
        val tvTitle = view.findViewById<TextView>(R.id.tv_callout_title)
        val tvSubtitle = view.findViewById<TextView>(R.id.tv_callout_subtitle)
        val tvDesc = view.findViewById<TextView>(R.id.tv_callout_description)
        val tvMeta = view.findViewById<TextView>(R.id.tv_callout_meta)
        val btnDetails = view.findViewById<TextView>(R.id.btn_callout_details)
        val btnDirections = view.findViewById<TextView>(R.id.btn_callout_directions)

        tvCategory.text = if (isOdia) style.labelOr else style.labelEn
        (tvCategory.background?.mutate() as? GradientDrawable)?.setColor(style.primaryColor)
        btnClose.visibility = View.GONE

        tvDistance.text = if (spot.distanceKmFromBls > 0) {
            if (isOdia) "ବାଲେଶ୍ୱରରୁ ${spot.distanceKmFromBls} କି.ମି." else "${spot.distanceKmFromBls} km from Balasore"
        } else {
            if (isOdia) "ବାଲେଶ୍ୱର ସହର" else "Balasore Town"
        }

        tvTitle.text = if (isOdia && spot.odiaName.isNotBlank()) spot.odiaName else spot.name
        val secondary = if (isOdia) spot.name else spot.odiaName
        if (secondary.isNotBlank() && secondary != tvTitle.text.toString()) {
            tvSubtitle.visibility = View.VISIBLE
            tvSubtitle.text = secondary
        } else {
            tvSubtitle.visibility = View.GONE
        }

        tvDesc.text = spot.shortDescription.ifBlank { spot.fullDescription }
        tvDesc.maxLines = 3

        val timings = spot.timings.ifBlank { "6:00 AM - 6:00 PM" }
        val entryFee = spot.entryFee.ifBlank { "Free Entry" }
        tvMeta.maxLines = 2
        tvMeta.text = if (isOdia) {
            "ସମୟ: $timings\nପ୍ରବେଶ ଶୁଳ୍କ: $entryFee"
        } else {
            "Timings: $timings\nEntry Fee: $entryFee"
        }

        btnDetails.text = if (isOdia) "ବିବରଣୀ ପାଇଁ ଟ୍ୟାପ୍ କରନ୍ତୁ" else "Tap for Full Details"
        btnDirections.visibility = View.GONE

        return view
    }

    private fun inflateCivicInfoWindow(report: CivicReportEntity, isOdia: Boolean): View {
        val view = LayoutInflater.from(context).inflate(R.layout.osm_tourism_callout, null)
        val style = CivicPinStatusStyle.resolve(report.status)

        val tvCategory = view.findViewById<TextView>(R.id.tv_callout_category)
        val tvDistance = view.findViewById<TextView>(R.id.tv_callout_distance)
        val btnClose = view.findViewById<TextView>(R.id.btn_callout_close)
        val tvTitle = view.findViewById<TextView>(R.id.tv_callout_title)
        val tvSubtitle = view.findViewById<TextView>(R.id.tv_callout_subtitle)
        val tvDesc = view.findViewById<TextView>(R.id.tv_callout_description)
        val tvMeta = view.findViewById<TextView>(R.id.tv_callout_meta)
        val btnDetails = view.findViewById<TextView>(R.id.btn_callout_details)
        val btnDirections = view.findViewById<TextView>(R.id.btn_callout_directions)

        tvCategory.text = "Civic Eye • ${if (isOdia) style.labelOr else style.labelEn}"
        (tvCategory.background?.mutate() as? GradientDrawable)?.setColor(style.primaryColor)
        btnClose.visibility = View.GONE
        tvDistance.text = report.category
        tvTitle.text = report.title
        tvSubtitle.text = report.wardLocation.ifBlank { "Balasore District" }
        tvDesc.text = report.description
        tvMeta.maxLines = 2
        tvMeta.text = "${report.assignedDepartment} • ▲ ${report.upvotesCount} upvotes"
        btnDetails.text = if (isOdia) "କାର୍ଡରେ ଦେଖନ୍ତୁ" else "View Issue Card"
        btnDirections.visibility = View.GONE

        return view
    }
}
