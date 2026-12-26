package com.example.util

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import android.view.Display
import android.view.WindowManager
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Full-app 4K UHD resolution and color fidelity tiers.
 */
enum class ResolutionQualityTier(
    val id: String,
    val labelEn: String,
    val labelOr: String,
    val shortBadge: String,
    val targetWidthPx: Int,
    val targetHeightPx: Int,
    val maxGalleryZoomScale: Float,
    val jpegQuality: Int,
    val allowRgb565: Boolean
) {
    ULTRA_HD_4K(
        id = "ultra_hd_4k",
        labelEn = "4K Ultra HD (2160p)",
        labelOr = "୪K ଅଲ୍ଟ୍ରା HD (୨୧୬୦p)",
        shortBadge = "4K UHD",
        targetWidthPx = 3840,
        targetHeightPx = 2160,
        maxGalleryZoomScale = 6.0f,
        jpegQuality = 95,
        allowRgb565 = false
    ),
    QHD_2K(
        id = "qhd_2k",
        labelEn = "2K QHD (1440p)",
        labelOr = "୨K QHD (୧୪୪୦p)",
        shortBadge = "2K QHD",
        targetWidthPx = 2560,
        targetHeightPx = 1440,
        maxGalleryZoomScale = 5.0f,
        jpegQuality = 90,
        allowRgb565 = false
    ),
    HD_DATA_SAVER(
        id = "hd_data_saver",
        labelEn = "HD Saver (720p)",
        labelOr = "HD ସେଭର୍ (୭୨୦p)",
        shortBadge = "HD 720p",
        targetWidthPx = 1280,
        targetHeightPx = 720,
        maxGalleryZoomScale = 4.0f,
        jpegQuality = 82,
        allowRgb565 = true
    )
}

/**
 * Responsive viewport layout buckets scaling smoothly from compact phones to 4K monitors & TVs.
 */
enum class Viewport4kWindowClass(
    val maxContentWidthDp: Int,
    val gridColumns: Int,
    val usesNavigationRail: Boolean
) {
    COMPACT(maxContentWidthDp = Int.MAX_VALUE, gridColumns = 1, usesNavigationRail = false),
    MEDIUM(maxContentWidthDp = 820, gridColumns = 2, usesNavigationRail = true),
    EXPANDED(maxContentWidthDp = 1120, gridColumns = 2, usesNavigationRail = true),
    ULTRA_WIDE_4K(maxContentWidthDp = 1440, gridColumns = 3, usesNavigationRail = true);

    companion object {
        fun fromWidthDp(widthDp: Int): Viewport4kWindowClass = when {
            widthDp >= 1200 -> ULTRA_WIDE_4K
            widthDp >= 840 -> EXPANDED
            widthDp >= 600 -> MEDIUM
            else -> COMPACT
        }
    }
}

data class UltraHd4kCapabilities(
    val physicalWidthPx: Int = 1080,
    val physicalHeightPx: Int = 2400,
    val refreshRateHz: Float = 60f,
    val isNative4kDisplay: Boolean = false,
    val supportsWideColorGamut: Boolean = false,
    val preferredDisplayModeId: Int? = null
) {
    val resolutionSummary: String
        get() = "${physicalWidthPx}×${physicalHeightPx} @ ${refreshRateHz.toInt()}Hz"
}

data class UltraHd4kState(
    val activeTier: ResolutionQualityTier = ResolutionQualityTier.ULTRA_HD_4K,
    val capabilities: UltraHd4kCapabilities = UltraHd4kCapabilities(),
    val wideColorGamutActive: Boolean = false,
    val diskCacheMaxMb: Int = 250,
    val memoryCachePercent: Double = 0.25
)

/**
 * Full-App 4K UHD Rendering, Wide Color Gamut & High-Resolution Coil Pipeline Engine.
 * Default tier is 4K Ultra HD (3840x2160, ARGB_8888, FilterQuality.High) with optional
 * 2K QHD or HD Data Saver override in Settings.
 */
object UltraHd4kEngine {

    private const val TAG = "UltraHd4kEngine"
    private const val PREFS_NAME = "baleshwar_4k_uhd_prefs"
    private const val KEY_QUALITY_TIER = "active_4k_quality_tier"

    private val _state = MutableStateFlow(UltraHd4kState())
    val state: StateFlow<UltraHd4kState> = _state.asStateFlow()

    @Volatile
    private var installedTierId: String? = null

    fun initialize(activity: Activity?, appContext: Context) {
        val ctx = appContext.applicationContext
        val savedTier = loadSavedTier(ctx)
        val capabilities = detectDisplayCapabilities(activity ?: ctx)

        var wideGamutEnabled = false
        if (activity != null) {
            wideGamutEnabled = configureActivityWindowFor4k(activity, savedTier, capabilities)
        }

        _state.value = UltraHd4kState(
            activeTier = savedTier,
            capabilities = capabilities,
            wideColorGamutActive = wideGamutEnabled,
            diskCacheMaxMb = if (savedTier == ResolutionQualityTier.HD_DATA_SAVER) 96 else 250,
            memoryCachePercent = if (savedTier == ResolutionQualityTier.HD_DATA_SAVER) 0.15 else 0.25
        )
        installGlobal4kImageLoader(ctx, savedTier)
    }

    fun setQualityTier(context: Context, tier: ResolutionQualityTier, activity: Activity? = null) {
        val ctx = context.applicationContext
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_QUALITY_TIER, tier.id)
            .apply()

        val capabilities = detectDisplayCapabilities(activity ?: ctx)
        val wideGamutEnabled = if (activity != null) {
            configureActivityWindowFor4k(activity, tier, capabilities)
        } else {
            capabilities.supportsWideColorGamut && tier != ResolutionQualityTier.HD_DATA_SAVER
        }

        _state.value = UltraHd4kState(
            activeTier = tier,
            capabilities = capabilities,
            wideColorGamutActive = wideGamutEnabled,
            diskCacheMaxMb = if (tier == ResolutionQualityTier.HD_DATA_SAVER) 96 else 250,
            memoryCachePercent = if (tier == ResolutionQualityTier.HD_DATA_SAVER) 0.15 else 0.25
        )
        installGlobal4kImageLoader(ctx, tier, forceReinstall = true)
    }

    fun loadSavedTier(context: Context): ResolutionQualityTier {
        val id = runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_QUALITY_TIER, ResolutionQualityTier.ULTRA_HD_4K.id)
        }.getOrNull()
        return ResolutionQualityTier.entries.firstOrNull { it.id == id } ?: ResolutionQualityTier.ULTRA_HD_4K
    }

    fun detectDisplayCapabilities(context: Context): UltraHd4kCapabilities {
        return runCatching {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            @Suppress("DEPRECATION")
            val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && context is Activity) {
                context.display
            } else {
                wm?.defaultDisplay
            }

            val supportsWideGamut = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.resources.configuration.isScreenWideColorGamut
            } else {
                false
            }

            if (display != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val modes = display.supportedModes
                val highestResMode = modes.maxByOrNull {
                    (it.physicalWidth.toLong() * it.physicalHeight.toLong()) * 1000L + it.refreshRate.toLong()
                } ?: display.mode
                val w = highestResMode.physicalWidth
                val h = highestResMode.physicalHeight
                val is4k = maxOf(w, h) >= 3840 || minOf(w, h) >= 2160
                UltraHd4kCapabilities(
                    physicalWidthPx = w,
                    physicalHeightPx = h,
                    refreshRateHz = highestResMode.refreshRate,
                    isNative4kDisplay = is4k,
                    supportsWideColorGamut = supportsWideGamut,
                    preferredDisplayModeId = highestResMode.modeId
                )
            } else {
                val dm = context.resources.displayMetrics
                val w = dm.widthPixels.coerceAtLeast(1080)
                val h = dm.heightPixels.coerceAtLeast(1920)
                UltraHd4kCapabilities(
                    physicalWidthPx = w,
                    physicalHeightPx = h,
                    refreshRateHz = 60f,
                    isNative4kDisplay = maxOf(w, h) >= 3840 || minOf(w, h) >= 2160,
                    supportsWideColorGamut = supportsWideGamut,
                    preferredDisplayModeId = null
                )
            }
        }.getOrElse {
            UltraHd4kCapabilities()
        }
    }

    fun configureActivityWindowFor4k(
        activity: Activity,
        tier: ResolutionQualityTier = _state.value.activeTier,
        capabilities: UltraHd4kCapabilities = detectDisplayCapabilities(activity)
    ): Boolean {
        var wideGamutSet = false
        runCatching {
            val window = activity.window ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                window.colorMode = if (capabilities.supportsWideColorGamut && tier != ResolutionQualityTier.HD_DATA_SAVER) {
                    wideGamutSet = true
                    ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT
                } else {
                    ActivityInfo.COLOR_MODE_DEFAULT
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && tier == ResolutionQualityTier.ULTRA_HD_4K) {
                val preferredModeId = capabilities.preferredDisplayModeId
                if (preferredModeId != null) {
                    val params = window.attributes
                    if (params.preferredDisplayModeId != preferredModeId) {
                        params.preferredDisplayModeId = preferredModeId
                        window.attributes = params
                    }
                }
            }
        }.onFailure { err ->
            Log.w(TAG, "Non-fatal 4K window optimization note: ${err.message}")
        }
        return wideGamutSet
    }

    /**
     * Installs a global Coil ImageLoader calibrated for 32-bit ARGB_8888 high-resolution rendering
     * across every AsyncImage / SubcomposeAsyncImage in the app.
     */
    fun installGlobal4kImageLoader(
        context: Context,
        tier: ResolutionQualityTier = _state.value.activeTier,
        forceReinstall: Boolean = false
    ) {
        if (!forceReinstall && installedTierId == tier.id) return
        val appCtx = context.applicationContext
        runCatching {
            val memPercent = if (tier == ResolutionQualityTier.HD_DATA_SAVER) 0.15 else 0.25
            val diskBytes = (if (tier == ResolutionQualityTier.HD_DATA_SAVER) 96L else 250L) * 1024L * 1024L

            val loader = ImageLoader.Builder(appCtx)
                .allowRgb565(tier.allowRgb565)
                .allowHardware(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                .bitmapConfig(if (tier.allowRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888)
                .crossfade(true)
                .respectCacheHeaders(true)
                .diskCachePolicy(CachePolicy.ENABLED)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .memoryCache {
                    MemoryCache.Builder(appCtx)
                        .maxSizePercent(memPercent)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(File(appCtx.cacheDir, "baleshwar_4k_image_cache"))
                        .maxSizeBytes(diskBytes)
                        .build()
                }
                .build()

            Coil.setImageLoader(loader)
            installedTierId = tier.id
        }.onFailure { err ->
            Log.w(TAG, "Coil 4K loader setup note: ${err.message}")
        }
    }

    /**
     * Upgrades remote image CDN width/quality query parameters (e.g., Unsplash, Wikimedia, News CDNs)
     * when running in 4K UHD or 2K QHD tiers so remote photos load crisp at native 4K ceiling.
     */
    fun upgradeImageUrlForQuality(
        rawUrl: String,
        tier: ResolutionQualityTier = _state.value.activeTier
    ): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || !trimmed.startsWith("http", ignoreCase = true)) return rawUrl

        val targetW = tier.targetWidthPx
        var updated = trimmed

        // Unsplash CDN ?w=...&q=...
        if (updated.contains("images.unsplash.com", ignoreCase = true)) {
            updated = updated
                .replace(Regex("([?&])w=\\d+"), "$1w=$targetW")
                .replace(Regex("([?&])q=\\d+"), "$1q=${tier.jpegQuality}")
            if (!updated.contains("w=")) {
                val sep = if (updated.contains("?")) "&" else "?"
                updated = "$updated${sep}w=$targetW&q=${tier.jpegQuality}&auto=format&fit=max"
            }
            return updated
        }

        // Wikimedia / Wikipedia thumbnails /.../800px-Name.jpg
        if (updated.contains("upload.wikimedia.org", ignoreCase = true)) {
            updated = updated.replace(Regex("/(\\d{2,4})px-"), "/${targetW}px-")
            return updated
        }

        return updated
    }

    /**
     * Builds an ImageRequest configured for the active 4K/2K/HD quality tier.
     */
    fun build4kImageRequest(
        context: Context,
        data: Any?,
        tier: ResolutionQualityTier = _state.value.activeTier,
        crossfadeMs: Int = 250
    ): ImageRequest {
        val resolvedData = if (data is String) upgradeImageUrlForQuality(data, tier) else data
        return ImageRequest.Builder(context)
            .data(resolvedData)
            .size(tier.targetWidthPx, tier.targetHeightPx)
            .precision(Precision.INEXACT)
            .bitmapConfig(if (tier.allowRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888)
            .allowHardware(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            .crossfade(crossfadeMs)
            .build()
    }
}
