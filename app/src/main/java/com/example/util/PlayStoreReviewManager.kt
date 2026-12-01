package com.example.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.google.android.play.core.review.ReviewManagerFactory

/**
 * Handles Google Play Store Rating, Official In-App Review API (`ReviewManagerFactory`),
 * and direct Play Store listing / app sharing for Baleshwar 360.
 *
 * Strictly complies with Google Play Developer Program policies:
 * - No incentivized reviews or star-rating gating.
 * - Uses official Google Play In-App Review API with clean Play Store URI fallback.
 */
object PlayStoreReviewManager {

    private const val TAG = "PlayStoreReviewMgr"
    private const val PREFS_NAME = "baleshwar360_play_review_prefs"
    private const val KEY_HAS_RATED = "has_rated_on_play_store"
    private const val KEY_DISMISSED_UNTIL_MS = "rate_card_dismissed_until_ms"
    private const val KEY_SELECTED_STARS = "last_selected_stars"

    const val PLAY_STORE_PACKAGE_ID = "com.niharsales.baleshwar360"
    const val PLAY_STORE_WEB_URL =
        "https://play.google.com/store/apps/details?id=$PLAY_STORE_PACKAGE_ID"
    const val PLAY_STORE_MARKET_URI =
        "market://details?id=$PLAY_STORE_PACKAGE_ID"

    fun hasRatedOnPlayStore(context: Context): Boolean {
        return runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_HAS_RATED, false)
        }.getOrDefault(false)
    }

    fun markRatedOnPlayStore(context: Context, stars: Int = 5) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_HAS_RATED, true)
                .putInt(KEY_SELECTED_STARS, stars.coerceIn(1, 5))
                .apply()
        }
    }

    fun getLastSelectedStars(context: Context): Int {
        return runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(KEY_SELECTED_STARS, 0)
        }.getOrDefault(0)
    }

    fun isRatePromptSnoozed(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        return runCatching {
            val until = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_DISMISSED_UNTIL_MS, 0L)
            until > nowMs
        }.getOrDefault(false)
    }

    fun snoozeRatePrompt(context: Context, durationDays: Int = 14) {
        val untilMs = System.currentTimeMillis() + durationDays * 24L * 60L * 60L * 1000L
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_DISMISSED_UNTIL_MS, untilMs)
                .apply()
        }
    }

    /**
     * Opens the Baleshwar 360 listing directly in the Google Play Store app,
     * falling back to the Play Store HTTPS URL in a browser if needed.
     */
    fun openPlayStoreListing(context: Context, markAsRated: Boolean = true) {
        if (markAsRated) {
            markRatedOnPlayStore(context)
        }
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_STORE_MARKET_URI)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(marketIntent)
        } catch (_: ActivityNotFoundException) {
            openWebListing(context)
        } catch (t: Throwable) {
            Log.w(TAG, "Market URI failed, trying web URL: ${t.message}")
            openWebListing(context)
        }
    }

    private fun openWebListing(context: Context) {
        runCatching {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_STORE_WEB_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
        }.onFailure { err ->
            Log.w(TAG, "Could not open Play Store web listing: ${err.message}")
        }
    }

    /**
     * Launches the official Google Play In-App Review sheet when available.
     * Falls back cleanly to opening the Google Play Store listing if the
     * device/environment cannot show the Play In-App Review overlay.
     */
    fun launchInAppReview(
        activity: Activity?,
        context: Context,
        stars: Int = 5,
        fallbackToPlayStore: Boolean = true,
        onCompleted: (Boolean) -> Unit = {}
    ) {
        if (activity == null) {
            if (fallbackToPlayStore) {
                openPlayStoreListing(context)
            }
            onCompleted(false)
            return
        }

        try {
            val manager = ReviewManagerFactory.create(context)
            val request = manager.requestReviewFlow()
            request.addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val reviewInfo = task.result
                    val flow = manager.launchReviewFlow(activity, reviewInfo)
                    flow.addOnCompleteListener {
                        markRatedOnPlayStore(context, stars)
                        onCompleted(true)
                    }
                } else {
                    Log.i(TAG, "In-App Review unavailable (${task.exception?.message}); opening Play Store.")
                    if (fallbackToPlayStore) {
                        openPlayStoreListing(context)
                    }
                    onCompleted(false)
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "ReviewManagerFactory fallback to Play Store: ${t.message}")
            if (fallbackToPlayStore) {
                openPlayStoreListing(context)
            }
            onCompleted(false)
        }
    }

    /**
     * Shares the official Google Play Store link for Baleshwar 360.
     */
    fun sharePlayStoreApp(context: Context) {
        val shareText = "Explore Baleshwar 360 — live Chandipur sea tides, Balasore daily news, weather alerts, temple timings & civic services! Download on Google Play: $PLAY_STORE_WEB_URL"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Baleshwar 360 on Google Play")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching {
            val chooser = Intent.createChooser(sendIntent, "Share Baleshwar 360").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
