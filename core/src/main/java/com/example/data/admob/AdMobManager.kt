package com.example.data.admob

import android.content.Context
import android.os.Build
import android.util.Log
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

object AdMobManager {
    private const val TAG = "AdMobManager"

    // Official user AdMob IDs
    const val ADMOB_APP_ID = "ca-app-pub-4880243637225183~4742987253"
    const val PUBLISHER_ID = "pub-4880243637225183"
    const val APP_ADS_TXT_RECORD = "google.com, pub-4880243637225183, DIRECT, f08c47fec0942fa0"
    const val DEVELOPER_WEBSITE_URL = "https://niharbhuyan.github.io"
    const val APP_ADS_TXT_URL = "https://niharbhuyan.github.io/app-ads.txt"
    const val PRIVACY_POLICY_URL = "https://gen-lang-client-0068979333.web.app/privacy"

    // Official user Ad Units (App ID: ca-app-pub-4880243637225183~4742987253)
    const val AD_UNIT_BANNER_ESSENTIALS = "ca-app-pub-4880243637225183/5617085220"
    const val AD_UNIT_BANNER_NEWS = "ca-app-pub-4880243637225183/5208736161"
    const val AD_UNIT_BANNER_WEATHER = "ca-app-pub-4880243637225183/5669056116"
    const val AD_UNIT_BANNER_TOURISM = "ca-app-pub-4880243637225183/9503204396"
    const val AD_UNIT_BANNER_CIVIC_EYE = "ca-app-pub-4880243637225183/5972308440"
    const val AD_UNIT_BANNER_MAP = "ca-app-pub-4880243637225183/8857492089"

    val PRODUCTION_AD_UNITS: List<Pair<String, String>> = listOf(
        "Essentials" to AD_UNIT_BANNER_ESSENTIALS,
        "News" to AD_UNIT_BANNER_NEWS,
        "Weather" to AD_UNIT_BANNER_WEATHER,
        "Tourism" to AD_UNIT_BANNER_TOURISM,
        "Civic Eye" to AD_UNIT_BANNER_CIVIC_EYE,
        "Maps" to AD_UNIT_BANNER_MAP
    )

    // Standard Google test ad unit ID for banners (prevents test policy violations in test builds)
    const val TEST_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"

    var activeBannerAdUnitId: String = TEST_BANNER_AD_UNIT_ID

    /**
     * Resolves the production ad unit for a given screen section.
     */
    fun getScreenAdUnitId(screenName: String): String {
        return when (screenName.lowercase()) {
            "essentials" -> AD_UNIT_BANNER_ESSENTIALS
            "news" -> AD_UNIT_BANNER_NEWS
            "weather" -> AD_UNIT_BANNER_WEATHER
            "tourism" -> AD_UNIT_BANNER_TOURISM
            "civic_eye", "civic" -> AD_UNIT_BANNER_CIVIC_EYE
            "map", "maps" -> AD_UNIT_BANNER_MAP
            else -> AD_UNIT_BANNER_ESSENTIALS
        }
    }

    fun copyAppAdsTxtSnippet(context: Context): Boolean {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val clip = android.content.ClipData.newPlainText("app-ads.txt", APP_ADS_TXT_RECORD)
            clipboard.setPrimaryClip(clip)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun shareAppAdsTxt(context: Context) {
        try {
            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_SUBJECT, "Baleshwar 360 app-ads.txt record")
                putExtra(android.content.Intent.EXTRA_TEXT, APP_ADS_TXT_RECORD)
            }
            val chooser = android.content.Intent.createChooser(intent, "Share app-ads.txt snippet").apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: Throwable) {}
    }

    private val initStarted = AtomicBoolean(false)

    @Volatile
    var isInitialized: Boolean = false
        private set

    @Volatile
    var isAvailable: Boolean = false
        private set

    fun initialize(context: Context) {
        if (isInitialized || !initStarted.compareAndSet(false, true)) return

        val appContext = context.applicationContext ?: context

        // Detect emulator environment to prevent measurement service and Mesa rendernode errors
        val isEmulator = (
            Build.FINGERPRINT.startsWith("generic")
            || Build.FINGERPRINT.startsWith("unknown")
            || Build.MODEL.contains("google_sdk")
            || Build.MODEL.contains("Emulator")
            || Build.MODEL.contains("Android SDK built for x86")
            || Build.MANUFACTURER.contains("Genymotion")
            || Build.HARDWARE.contains("goldfish")
            || Build.HARDWARE.contains("ranchu")
            || Build.PRODUCT.contains("sdk_gphone")
            || Build.PRODUCT.contains("google_sdk")
            || Build.PRODUCT.contains("emulator")
            || Build.PRODUCT.contains("simulator")
            || Build.BOARD.lowercase().contains("goldfish")
            || Build.BOARD.lowercase().contains("ranchu")
        )

        if (isEmulator) {
            Log.i(TAG, "Running in emulator environment. AdMob Live View paused to prevent adservices binding and Mesa rendernode logs.")
            isAvailable = false
            isInitialized = true
            return
        }

        // Verify Google Play Services is available on physical devices
        try {
            val availability = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(appContext)
            if (availability != ConnectionResult.SUCCESS) {
                Log.i(TAG, "Google Play Services not ready ($availability). Operating in safe sponsor fallback mode.")
                isAvailable = false
                isInitialized = true
                return
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Play Services check caught: ${t.message}. Safe fallback active.")
            isAvailable = false
            isInitialized = true
            return
        }

        // Initialize asynchronously on IO dispatcher to prevent main thread blocking
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val reqConfig = RequestConfiguration.Builder()
                    .setTestDeviceIds(listOf(AdRequest.DEVICE_ID_EMULATOR))
                    .build()
                MobileAds.setRequestConfiguration(reqConfig)

                MobileAds.initialize(appContext) { status ->
                    isInitialized = true
                    isAvailable = true
                    Log.d(TAG, "AdMob MobileAds initialized successfully: $status")
                }
            } catch (t: Throwable) {
                Log.w(TAG, "AdMob init error: ${t.message}. Falling back gracefully.")
                isAvailable = false
                isInitialized = true
            }
        }
    }
}
