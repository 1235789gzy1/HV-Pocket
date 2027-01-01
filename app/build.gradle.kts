import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

val signingProps = Properties().apply {
    val file = rootProject.file("secrets.properties")
    if (file.isFile) {
        file.inputStream().use { load(it) }
    }
}

val releaseStoreFilePath: String? = System.getenv("KEYSTORE_PATH")
    ?.takeIf { it.isNotBlank() }
    ?: signingProps.getProperty("storeFile")?.takeIf { it.isNotBlank() }
val releaseStorePassword: String? = System.getenv("KEYSTORE_PASSWORD")
    ?.takeIf { it.isNotBlank() }
    ?: signingProps.getProperty("storePassword")?.takeIf { it.isNotBlank() }
val releaseKeyAlias: String? = System.getenv("KEY_ALIAS")
    ?.takeIf { it.isNotBlank() }
    ?: signingProps.getProperty("keyAlias")?.takeIf { it.isNotBlank() }
val releaseKeyPassword: String? = System.getenv("KEY_PASSWORD")
    ?.takeIf { it.isNotBlank() }
    ?: signingProps.getProperty("keyPassword")?.takeIf { it.isNotBlank() }
val hasReleaseSigning: Boolean = !releaseStoreFilePath.isNullOrBlank() &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank() &&
    rootProject.file(releaseStoreFilePath).isFile

/**
 * 根据语义化 versionName 自动计算单调递增的结构化 versionCode：
 *   MAJOR * 1_000_000 + MINOR * 10_000 + PATCH * 100 + STAGE
 *   - alpha.N -> 01..49
 *   - beta.N  -> 50..79 (50 + N)
 *   - rc.N    -> 80..98 (80 + N)
 *   - stable  -> 99
 * 例如：1.6.1-beta.1 -> 1060151，1.6.1 -> 1060199，1.17.5 -> 1170599，2.0.0 -> 2000099。
 */
fun computeVersionCode(versionName: String): Int {
    val parts = versionName.trim().removePrefix("v").removePrefix("V").split("-", limit = 2)
    val nums = parts[0].split(".").map { it.toIntOrNull() ?: 0 }
    val major = nums.getOrElse(0) { 0 }.coerceIn(0, 2100)
    val minor = nums.getOrElse(1) { 0 }.coerceIn(0, 99)
    val patch = nums.getOrElse(2) { 0 }.coerceIn(0, 99)
    val pre = parts.getOrNull(1)?.lowercase().orEmpty()
    val stage = when {
        pre.isBlank() -> 99
        pre.startsWith("rc") -> (80 + (Regex("""(\d+)""").find(pre)?.groupValues?.get(1)?.toIntOrNull() ?: 1)).coerceIn(80, 98)
        pre.startsWith("beta") -> (50 + (Regex("""(\d+)""").find(pre)?.groupValues?.get(1)?.toIntOrNull() ?: 1)).coerceIn(50, 79)
        else -> (Regex("""(\d+)""").find(pre)?.groupValues?.get(1)?.toIntOrNull() ?: 1).coerceIn(1, 49)
    }
    return major * 1_000_000 + minor * 10_000 + patch * 100 + stage
}

val appVersionName = "1.7.2"

android {
    namespace = "com.hv.pocket"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.hv.pocket"
        minSdk = 26
        targetSdk = 35
        versionCode = computeVersionCode(appVersionName)
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Only build for arm64-v8a (Android 8.0+, 64-bit)
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFilePath!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
        )
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Disable Google's encrypted DependencyInfoBlock for F-Droid compliance & Reproducible Builds
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            pickFirsts += "lib/arm64-v8a/*.so"
        }
    }
}

dependencies {
    // AndroidX Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    // Navigation
    implementation(libs.androidx.navigation.compose)

    // Hilt DI
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // WorkManager
    implementation(libs.androidx.work.runtime.ktx)

    // Network & Parsing
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.kotlinx.serialization.json)
    // Parsing & WebView
    implementation(libs.jsoup)
    implementation(libs.androidx.webkit)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // DataStore
    implementation(libs.androidx.datastore.preferences)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Image Loading
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    // Logging
    implementation(libs.timber)

    // Debug
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

    // Testing
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
}
