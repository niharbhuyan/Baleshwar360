import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.core"
    compileSdk = 36

    defaultConfig {
        minSdk = 24

        val envProperties = Properties()
        listOf(rootProject.file(".env.example"), rootProject.file(".env")).forEach { candidate ->
            if (candidate.exists()) {
                FileInputStream(candidate).use { stream ->
                    envProperties.load(stream)
                }
            }
        }

        fun isPlaceholderSecret(value: String): Boolean {
            val v = value.trim()
            return v.isEmpty() ||
                v.startsWith("YOUR_", ignoreCase = true) ||
                v.startsWith("MY_", ignoreCase = true) ||
                v.endsWith("_DEFAULT_VALUE", ignoreCase = true) ||
                v.contains("PLACEHOLDER", ignoreCase = true) ||
                v.contains("REPLACE_ME", ignoreCase = true) ||
                v.equals("AIzaSyBalasore360MapsKey", ignoreCase = true) ||
                v.equals("AIzaSyBiQAArK-Hc0lYU35S41zBvPQnZT1S0d0k", ignoreCase = true)
        }

        fun resolveSecret(vararg names: String): String {
            for (name in names) {
                val fromEnv = System.getenv(name)?.trim()?.trim('"', '\'').orEmpty()
                if (!isPlaceholderSecret(fromEnv)) return fromEnv
            }
            for (name in names) {
                val fromFile = envProperties.getProperty(name)?.trim()?.trim('"', '\'').orEmpty()
                if (!isPlaceholderSecret(fromFile)) return fromFile
            }
            return ""
        }

        fun escapeBuildConfig(value: String): String =
            value.replace("\\", "\\\\").replace("\"", "\\\"")

        val geminiKey = resolveSecret("GEMINI_API_KEY")
        buildConfigField("String", "GEMINI_API_KEY", "\"${escapeBuildConfig(geminiKey)}\"")

        val openWeatherKey = resolveSecret("OPENWEATHERMAP_API_KEY", "OPENWEATHER_API_KEY")
        buildConfigField("String", "OPENWEATHERMAP_API_KEY", "\"${escapeBuildConfig(openWeatherKey)}\"")

        val newsApiKey = resolveSecret("NEWS_API_KEY", "NEWSAPI_KEY")
        buildConfigField("String", "NEWS_API_KEY", "\"${escapeBuildConfig(newsApiKey)}\"")

        val balasoreDbPath = resolveSecret("BALASORE_DB_PATH")
            .ifBlank { "balasore_database" }
        buildConfigField("String", "BALASORE_DB_PATH", "\"${escapeBuildConfig(balasoreDbPath)}\"")

        val googleServicesFile = rootProject.file("app/google-services.json")
        val firebaseConfigXml = rootProject.file("app/src/main/res/values/firebase_applet_config.xml")
        val googleServicesText = if (googleServicesFile.exists()) googleServicesFile.readText() else ""
        val autoFirebaseProjectId = Regex("\"project_id\"\\s*:\\s*\"([^\"]+)\"")
            .find(googleServicesText)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()
        val firebaseAutoConfigured = (googleServicesFile.exists() && firebaseConfigXml.exists()) ||
            autoFirebaseProjectId.isNotBlank()
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${escapeBuildConfig(autoFirebaseProjectId)}\"")
        buildConfigField("boolean", "FIREBASE_AUTO_CONFIGURED", firebaseAutoConfigured.toString())

        val autoGoogleServicesKey = Regex("\"current_key\"\\s*:\\s*\"([^\"]+)\"")
            .find(googleServicesText)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
            .orEmpty()

        val mapsApiKey = resolveSecret("MAPS_API_KEY", "GOOGLE_MAPS_API_KEY", "GOOGLE_MAPS_KEY")
            .ifBlank { autoGoogleServicesKey }
        buildConfigField("String", "MAPS_API_KEY", "\"${escapeBuildConfig(mapsApiKey)}\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
        aidl = false
        resValues = false
        shaders = false
    }
}

composeCompiler {
    includeSourceInformation = false
    includeTraceMarkers = false
}

dependencies {
    api(project(":core-db"))
    api(libs.androidx.core.ktx)
    api(libs.androidx.lifecycle.runtime.ktx)
    api(libs.androidx.lifecycle.viewmodel.compose)
    api(libs.androidx.lifecycle.runtime.compose)
    api(libs.androidx.activity.compose)
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.ui)
    api(libs.androidx.ui.graphics)
    api(libs.androidx.ui.tooling.preview)
    api(libs.androidx.material3)
    api(libs.androidx.material.icons.core)
    api(files("${rootDir}/libs/material-icons-used.jar"))
    api(libs.play.services.ads)
    api(libs.play.app.update)
    api(libs.play.app.update.ktx)
    api(libs.play.review)
    api(libs.play.review.ktx)
    api(libs.coil.compose)
    api(libs.retrofit)
    api(libs.retrofit.converter.moshi)
    api(libs.okhttp)
    api(libs.okhttp.logging)
    api(libs.moshi)
    api(libs.moshi.kotlin)
    api(libs.androidx.work.runtime.ktx)
    api(platform(libs.firebase.bom))
    api(libs.firebase.ai)
    api(libs.firebase.appcheck.recaptcha)
    api(libs.firebase.appcheck.debug)
    api(libs.firebase.auth)
    api(libs.firebase.firestore)
    api(libs.firebase.analytics)
    api(libs.firebase.messaging)
    api(libs.androidx.credentials)
    api(libs.androidx.credentials.play.services.auth)
    api(libs.googleid)
    api(libs.play.services.maps)
    api(libs.kotlinx.coroutines.play.services)
    api(libs.mlkit.barcode.scanning)
    api(libs.play.services.code.scanner)
    api(libs.osmdroid.android)
    api(libs.zxing.core)
}
