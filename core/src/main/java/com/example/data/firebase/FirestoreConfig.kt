package com.example.data.firebase

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

fun getFirestoreDatabaseId(context: Context): String {
    val resId = context.resources.getIdentifier("firestore_database_id", "string", context.packageName)
    return if (resId != 0) context.getString(resId)
    else "ai-studio-android-balasore-011eecca-ad37-48d7-9ed9-0ca2c072c765"
}

fun getDefaultWebClientId(context: Context): String {
    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    return if (resId != 0) context.getString(resId) else ""
}

fun getAppVersionCode(context: Context): Long = try {
    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
    else @Suppress("DEPRECATION") info.versionCode.toLong()
} catch (_: Exception) {
    8L
}

object CoreModuleBridges {
    @Volatile
    var onSyncOfflinePack: (suspend (Context) -> Unit)? = null

    @Volatile
    var onRegisterSubmittedReview: (suspend (
        context: Context,
        reviewDbId: Long,
        targetType: String,
        targetId: String,
        targetTitle: String,
        userId: String,
        userName: String,
        rating: Int,
        comment: String
    ) -> Unit)? = null

    fun triggerWidgetUpdate(context: Context, providerClassName: String) {
        runCatching {
            val appCtx = context.applicationContext
            val component = ComponentName(appCtx, providerClassName)
            val ids = AppWidgetManager.getInstance(appCtx).getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
                    setComponent(component)
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                appCtx.sendBroadcast(intent)
            }
        }
    }
}
