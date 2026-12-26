package com.example.ui.features.map

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.CivicReportEntity
import com.example.data.local.HotspotEntity
import com.example.data.model.AppLanguage
import com.example.util.SafeWebViewClient
import org.json.JSONArray
import org.json.JSONObject

/**
 * Imperative controller for driving the embedded Leaflet map WebView from Compose controls.
 */
class BalasoreLeafletMapController {
    internal var webView: WebView? = null

    fun focusSpot(lat: Double, lng: Double, zoom: Int = 14) {
        evalJs("if(window.focusSpot){window.focusSpot($lat,$lng,$zoom);}")
    }

    fun zoomIn() {
        evalJs("if(window.map){window.map.zoomIn();}")
    }

    fun zoomOut() {
        evalJs("if(window.map){window.map.zoomOut();}")
    }

    fun fitAll() {
        evalJs("if(window.fitAllHotspots){window.fitAllHotspots();}")
    }

    private fun evalJs(script: String) {
        webView?.post {
            runCatching { webView?.evaluateJavascript(script, null) }
        }
    }
}

/**
 * Interactive Leaflet.js web map displaying Balasore tourist hotspots, Civic Eye pins,
 * a live animated precipitation radar `L.tileLayer`, subtle CSS entry bounce animations,
 * and dual expanding pulsing radar rings on every tourist hotspot marker.
 *
 * Uses [SafeWebViewClient] to prevent Chromium renderer crashes and safe JSON encoding
 * to eliminate injection issues.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BalasoreLeafletTourismMapView(
    hotspots: List<HotspotEntity>,
    civicReports: List<CivicReportEntity> = emptyList(),
    selectedHotspotId: String? = null,
    isDarkStyle: Boolean = false,
    showRadar: Boolean = false,
    radarTileTemplateUrl: String? = null,
    radarOpacity: Float = 0.75f,
    language: AppLanguage = AppLanguage.ENGLISH,
    controller: BalasoreLeafletMapController = remember { BalasoreLeafletMapController() },
    onHotspotSelected: (String) -> Unit = {},
    onCivicReportSelected: (String) -> Unit = {},
    onSwitchToOsmFallback: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isOdia = language == AppLanguage.ODIA
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isPageReady by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }

    val currentHotspotCallback by rememberUpdatedState(onHotspotSelected)
    val currentCivicCallback by rememberUpdatedState(onCivicReportSelected)

    val hotspotsJson = remember(hotspots, selectedHotspotId, language) {
        val arr = JSONArray()
        hotspots.forEach { spot ->
            val style = TourismPinCategory.resolve(spot.category, spot.name)
            val colorHex = String.format("#%06X", 0xFFFFFF and style.primaryColor)
            val obj = JSONObject()
            obj.put("id", spot.id)
            obj.put("name", if (isOdia && spot.odiaName.isNotBlank()) spot.odiaName else spot.name)
            obj.put("category", spot.category)
            obj.put("desc", spot.shortDescription)
            obj.put("lat", spot.latitude)
            obj.put("lng", spot.longitude)
            obj.put("distanceKm", spot.distanceKmFromBls)
            obj.put("timings", spot.timings)
            obj.put("color", colorHex)
            obj.put("selected", spot.id == selectedHotspotId)
            arr.put(obj)
        }
        arr.toString()
    }

    val civicJson = remember(civicReports, language) {
        val arr = JSONArray()
        civicReports.forEach { report ->
            val lat = report.latitude ?: return@forEach
            val lng = report.longitude ?: return@forEach
            val style = CivicPinStatusStyle.resolve(report.status)
            val colorHex = String.format("#%06X", 0xFFFFFF and style.primaryColor)
            val obj = JSONObject()
            obj.put("id", report.id)
            obj.put("title", report.title)
            obj.put("status", if (isOdia) style.labelOr else style.labelEn)
            obj.put("ward", report.wardLocation)
            obj.put("lat", lat)
            obj.put("lng", lng)
            obj.put("color", colorHex)
            arr.put(obj)
        }
        arr.toString()
    }

    val safeHtml = remember { buildLeafletHtml() }

    LaunchedEffect(isPageReady, hotspotsJson) {
        if (!isPageReady) return@LaunchedEffect
        val wv = webViewRef ?: return@LaunchedEffect
        val arg = JSONObject.quote(hotspotsJson)
        wv.evaluateJavascript("if(window.updateHotspots){window.updateHotspots($arg);}", null)
    }

    LaunchedEffect(isPageReady, civicJson) {
        if (!isPageReady) return@LaunchedEffect
        val wv = webViewRef ?: return@LaunchedEffect
        val arg = JSONObject.quote(civicJson)
        wv.evaluateJavascript("if(window.updateCivicPins){window.updateCivicPins($arg);}", null)
    }

    LaunchedEffect(isPageReady, isDarkStyle) {
        if (!isPageReady) return@LaunchedEffect
        val wv = webViewRef ?: return@LaunchedEffect
        wv.evaluateJavascript("if(window.setDarkStyle){window.setDarkStyle($isDarkStyle);}", null)
    }

    LaunchedEffect(isPageReady, showRadar, radarTileTemplateUrl, radarOpacity) {
        if (!isPageReady) return@LaunchedEffect
        val wv = webViewRef ?: return@LaunchedEffect
        val urlArg = JSONObject.quote(radarTileTemplateUrl.orEmpty())
        val op = radarOpacity.coerceIn(0f, 1f)
        wv.evaluateJavascript("if(window.setRadarFrame){window.setRadarFrame($urlArg,$op,$showRadar);}", null)
    }

    DisposableEffect(Unit) {
        onDispose {
            controller.webView = null
            runCatching {
                webViewRef?.stopLoading()
                webViewRef?.removeJavascriptInterface("AndroidBridge")
                webViewRef?.destroy()
            }
            webViewRef = null
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (loadFailed) {
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = if (isOdia) "Leaflet ମ୍ୟାପ୍ ଲୋଡ୍ ହେଲା ନାହିଁ" else "Leaflet map unavailable offline",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (isOdia) "ଇଣ୍ଟରନେଟ୍ ସଂଯୋଗ ଯାଞ୍ଚ କରନ୍ତୁ କିମ୍ବା ଅଫଲାଇନ୍ OSM ମ୍ୟାପ୍ ବ୍ୟବହାର କରନ୍ତୁ।"
                        else "Leaflet tiles require internet access. Switch to Offline OpenStreetMap anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (onSwitchToOsmFallback != null) {
                        Button(
                            onClick = onSwitchToOsmFallback,
                            modifier = Modifier.testTag("leaflet_fallback_osm_btn")
                        ) {
                            Text(if (isOdia) "OSM ମ୍ୟାପ୍ ଖୋଲନ୍ତୁ" else "Switch to OSM Map")
                        }
                    }
                }
            }
        } else {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("tourism_leaflet_webview"),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        controller.webView = this
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun onHotspotClick(spotId: String) {
                                    post { currentHotspotCallback(spotId) }
                                }

                                @JavascriptInterface
                                fun onCivicClick(reportId: String) {
                                    post { currentCivicCallback(reportId) }
                                }

                                @JavascriptInterface
                                fun onLeafletReady() {
                                    post { isPageReady = true }
                                }

                                @JavascriptInterface
                                fun onLeafletLoadError() {
                                    post { loadFailed = true }
                                }
                            },
                            "AndroidBridge"
                        )
                        webViewClient = object : SafeWebViewClient(
                            onCrashFallback = { loadFailed = true }
                        ) {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                isPageReady = true
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    loadFailed = true
                                }
                            }
                        }
                        loadDataWithBaseURL(
                            "https://unpkg.com/",
                            safeHtml,
                            "text/html",
                            "UTF-8",
                            null
                        )
                    }
                }
            )
        }
    }
}

private fun buildLeafletHtml(): String = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no"/>
<link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" crossorigin=""/>
<style>
  html, body, #map {
    width: 100%;
    height: 100%;
    margin: 0;
    padding: 0;
    background: #e2e8f0;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
  }
  .leaflet-container { background: #e2e8f0; }
  .leaflet-control-attribution { font-size: 9px !important; opacity: 0.72; }

  /* Subtle damped entry bounce for tourist hotspot markers */
  @keyframes hotspotBounceIn {
    0%   { opacity: 0; transform: translateY(-28px) scale(0.55); }
    52%  { opacity: 1; transform: translateY(4px) scale(1.12); }
    74%  { opacity: 1; transform: translateY(-4px) scale(0.97); }
    100% { opacity: 1; transform: translateY(0) scale(1); }
  }

  /* Dual expanding pulsing radar ring around each tourist hotspot */
  @keyframes radarRingPulse {
    0%   { transform: translate(-50%, -50%) scale(0.35); opacity: 0.72; }
    100% { transform: translate(-50%, -50%) scale(2.55); opacity: 0; }
  }

  .b360-hotspot-wrap {
    position: relative;
    width: 44px;
    height: 44px;
    display: flex;
    align-items: center;
    justify-content: center;
    pointer-events: auto;
  }

  .b360-radar-ring {
    position: absolute;
    left: 50%;
    top: 50%;
    width: 28px;
    height: 28px;
    border-radius: 50%;
    border: 2.5px solid var(--pin-color, #0284c7);
    background: radial-gradient(circle, var(--pin-glow, rgba(2,132,199,0.22)) 0%, rgba(2,132,199,0) 72%);
    animation: radarRingPulse 2.3s cubic-bezier(0.22, 1, 0.36, 1) infinite;
    pointer-events: none;
  }
  .b360-radar-ring.r2 {
    animation-delay: 1.15s;
  }
  .b360-hotspot-wrap.selected .b360-radar-ring {
    width: 34px;
    height: 34px;
    border-width: 3px;
    animation-duration: 1.75s;
  }

  .b360-pin-body {
    position: relative;
    z-index: 2;
    width: 26px;
    height: 26px;
    border-radius: 50% 50% 50% 0;
    transform: rotate(-45deg);
    background: var(--pin-color, #0284c7);
    border: 2.5px solid #ffffff;
    box-shadow: 0 4px 12px rgba(15,23,42,0.34);
    display: flex;
    align-items: center;
    justify-content: center;
    animation: hotspotBounceIn 560ms cubic-bezier(0.34, 1.56, 0.64, 1) both;
  }
  .b360-hotspot-wrap.selected .b360-pin-body {
    width: 32px;
    height: 32px;
    border-width: 3px;
    box-shadow: 0 6px 18px rgba(15,23,42,0.45);
  }
  .b360-pin-dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
    background: #ffffff;
    transform: rotate(45deg);
  }

  .b360-bounce-host {
    animation: hotspotBounceIn 560ms cubic-bezier(0.34, 1.56, 0.64, 1) both;
  }

  .b360-civic-dot {
    width: 16px;
    height: 16px;
    border-radius: 50%;
    border: 2px solid #fff;
    box-shadow: 0 2px 6px rgba(0,0,0,0.32);
  }

  .leaflet-popup-content-wrapper {
    border-radius: 14px;
    box-shadow: 0 8px 24px rgba(15,23,42,0.2);
  }
  .b360-popup-title { font-weight: 700; font-size: 13px; color: #0f172a; margin-bottom: 2px; }
  .b360-popup-meta { font-size: 11px; color: #475569; margin-bottom: 4px; }
  .b360-popup-desc { font-size: 11px; color: #334155; line-height: 1.35; }
</style>
</head>
<body>
<div id="map"></div>
<script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js" crossorigin=""></script>
<script>
  (function() {
    if (typeof L === 'undefined') {
      if (window.AndroidBridge && AndroidBridge.onLeafletLoadError) AndroidBridge.onLeafletLoadError();
      return;
    }

    var map = L.map('map', {
      center: [21.4934, 86.9335],
      zoom: 11,
      zoomControl: false
    });
    window.map = map;

    var lightTiles = L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap'
    });
    var darkTiles = L.tileLayer('https://{s}.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png', {
      maxZoom: 19,
      subdomains: 'abcd',
      attribution: '&copy; OSM &copy; CARTO'
    });
    lightTiles.addTo(map);

    var radarLayer = null;
    var lastRadarUrl = '';
    var hotspotLayer = L.layerGroup().addTo(map);
    var civicLayer = L.layerGroup().addTo(map);
    var seenHotspots = {};
    var hotspotCoords = [];

    function escapeHtml(str) {
      return String(str || '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
    }

    window.setDarkStyle = function(isDark) {
      if (isDark) {
        if (map.hasLayer(lightTiles)) map.removeLayer(lightTiles);
        if (!map.hasLayer(darkTiles)) darkTiles.addTo(map);
      } else {
        if (map.hasLayer(darkTiles)) map.removeLayer(darkTiles);
        if (!map.hasLayer(lightTiles)) lightTiles.addTo(map);
      }
      if (radarLayer && map.hasLayer(radarLayer)) {
        radarLayer.bringToFront();
      }
    };

    window.setRadarFrame = function(templateUrl, opacity, enabled) {
      if (!enabled || !templateUrl) {
        if (radarLayer && map.hasLayer(radarLayer)) {
          map.removeLayer(radarLayer);
        }
        return;
      }
      if (templateUrl !== lastRadarUrl || !radarLayer) {
        var nextLayer = L.tileLayer(templateUrl, {
          opacity: opacity,
          maxZoom: 19,
          tileSize: 256,
          zIndex: 250,
          updateWhenIdle: false
        }).addTo(map);
        var prev = radarLayer;
        radarLayer = nextLayer;
        lastRadarUrl = templateUrl;
        if (prev && map.hasLayer(prev)) {
          setTimeout(function() {
            if (prev && map.hasLayer(prev)) map.removeLayer(prev);
          }, 320);
        }
      } else {
        radarLayer.setOpacity(opacity);
        if (!map.hasLayer(radarLayer)) radarLayer.addTo(map);
      }
    };

    window.updateHotspots = function(jsonStr) {
      var list = [];
      try { list = JSON.parse(jsonStr) || []; } catch (e) { return; }
      hotspotLayer.clearLayers();
      hotspotCoords = [];
      var newSeen = {};

      list.forEach(function(spot, idx) {
        hotspotCoords.push([spot.lat, spot.lng]);
        var isNew = !seenHotspots[spot.id];
        newSeen[spot.id] = true;
        var delayMs = isNew ? Math.min(idx * 45, 360) : 0;
        var cls = 'b360-hotspot-wrap' + (spot.selected ? ' selected' : '');
        var color = spot.color || '#0284c7';
        var html =
          '<div class="' + cls + '" style="--pin-color:' + color + ';--pin-glow:' + color + '33;">' +
            '<span class="b360-radar-ring"></span>' +
            '<span class="b360-radar-ring r2"></span>' +
            '<span class="b360-pin-body" style="animation-delay:' + delayMs + 'ms;">' +
              '<span class="b360-pin-dot"></span>' +
            '</span>' +
          '</div>';
        var icon = L.divIcon({
          className: '',
          html: html,
          iconSize: [44, 44],
          iconAnchor: [22, 34],
          popupAnchor: [0, -28]
        });
        var marker = L.marker([spot.lat, spot.lng], { icon: icon, zIndexOffset: spot.selected ? 1000 : 500 });
        var metaParts = [escapeHtml(spot.category)];
        if (spot.distanceKm > 0) metaParts.push(Number(spot.distanceKm) + ' km');
        if (spot.timings) metaParts.push(escapeHtml(String(spot.timings).slice(0, 32)));
        var popupHtml =
          '<div class="b360-popup-title">' + escapeHtml(spot.name) + '</div>' +
          '<div class="b360-popup-meta">' + metaParts.join(' &bull; ') + '</div>' +
          '<div class="b360-popup-desc">' + escapeHtml((spot.desc || '').slice(0, 120)) + '</div>';
        marker.bindPopup(popupHtml);
        marker.on('click', function() {
          if (window.AndroidBridge && AndroidBridge.onHotspotClick) {
            AndroidBridge.onHotspotClick(String(spot.id));
          }
        });
        marker.addTo(hotspotLayer);
      });
      seenHotspots = newSeen;
    };

    window.updateCivicPins = function(jsonStr) {
      var list = [];
      try { list = JSON.parse(jsonStr) || []; } catch (e) { return; }
      civicLayer.clearLayers();
      list.forEach(function(item) {
        var icon = L.divIcon({
          className: '',
          html: '<div class="b360-civic-dot" style="background:' + (item.color || '#d97706') + ';"></div>',
          iconSize: [16, 16],
          iconAnchor: [8, 8]
        });
        var m = L.marker([item.lat, item.lng], { icon: icon, zIndexOffset: 200 });
        m.bindPopup(
          '<div class="b360-popup-title">' + escapeHtml(item.title) + '</div>' +
          '<div class="b360-popup-meta">' + escapeHtml(item.status) + ' &bull; ' + escapeHtml(item.ward) + '</div>'
        );
        m.on('click', function() {
          if (window.AndroidBridge && AndroidBridge.onCivicClick) {
            AndroidBridge.onCivicClick(String(item.id));
          }
        });
        m.addTo(civicLayer);
      });
    };

    window.focusSpot = function(lat, lng, zoom) {
      map.flyTo([lat, lng], zoom || 14, { duration: 0.7 });
    };

    window.fitAllHotspots = function() {
      if (hotspotCoords.length >= 2) {
        map.fitBounds(hotspotCoords, { padding: [56, 56] });
      } else {
        map.flyTo([21.4934, 86.9335], 11, { duration: 0.6 });
      }
    };

    if (window.AndroidBridge && AndroidBridge.onLeafletReady) {
      AndroidBridge.onLeafletReady();
    }
  })();
</script>
</body>
</html>
""".trimIndent()
