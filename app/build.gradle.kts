import java.util.Properties
import java.io.FileInputStream
import java.util.Base64
import java.time.Duration

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
}

android {
    namespace = "com.example"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.niharsales.baleshwar360"
        minSdk = 24
        targetSdk = 36
        versionCode = 8
        versionName = "8.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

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

        val googleServicesFile = file("google-services.json")
        val firebaseConfigXml = file("src/main/res/values/firebase_applet_config.xml")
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
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
        buildConfigField("String", "MAPS_API_KEY", "\"${escapeBuildConfig(mapsApiKey)}\"")
    }

    val uploadKeystoreFile = file("${rootDir}/my-upload-key.jks")
    val uploadKeystoreBase64File = file("${rootDir}/my-upload-key.jks.base64")
    if (!uploadKeystoreFile.exists() && uploadKeystoreBase64File.exists()) {
        try {
            val decoded = Base64.getDecoder().decode(uploadKeystoreBase64File.readText().trim())
            uploadKeystoreFile.writeBytes(decoded)
        } catch (_: Exception) {}
    }

    signingConfigs {
        create("release") {
            storeFile = uploadKeystoreFile
            storePassword = "android"
            keyAlias = "upload"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            isCrunchPngs = false
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            isCrunchPngs = false
            isMinifyEnabled = true
            isShrinkResources = false
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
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
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

composeCompiler {
    includeSourceInformation = false
    includeTraceMarkers = false
}

dependencies {
    implementation(project(":core"))
    implementation(project(":ui-components"))
    implementation(project(":ui-features-a"))
    implementation(project(":ui-features-b"))

    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}

tasks.withType<Test> {
    failFast = false
    timeout.set(Duration.ofMinutes(3))
    testLogging {
        events("passed", "failed", "skipped")
    }
}

tasks.configureEach {
    if (
        name.startsWith("package") ||
        name.startsWith("bundle") ||
        name.startsWith("sign") ||
        name.startsWith("minify") ||
        name.startsWith("shrink")
    ) {
        outputs.doNotCacheIf("Avoid slow tar-packing of large APK/AAB outputs into local build cache") { true }
    }
}

