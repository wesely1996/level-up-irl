import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Version comes from /version.properties. Bumping it on main publishes a release.
val versionProps = Properties().apply { rootProject.file("version.properties").inputStream().use(::load) }
val appVersionName: String = versionProps.getProperty("VERSION_NAME")
val appVersionCode: Int = appVersionName.split(".").map(String::toInt).let { (major, minor, patch) ->
    require(minor < 100 && patch < 100) { "minor and patch must be < 100" }
    major * 10_000 + minor * 100 + patch
}

// Release signing is provided by CI (see .github/workflows/release-apk.yml).
val keystorePath: String? = System.getenv("ANDROID_KEYSTORE_PATH")

android {
    namespace = "com.levelupirl.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.levelupirl.app"
        minSdk = 26
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName

        // GitHub repo used by Settings → Check for updates (github flavor).
        buildConfigField("String", "UPDATE_REPO", "\"wesely1996/level-up-irl\"")
        // Lesson library, downloaded on demand (see content/lessons in this repository).
        buildConfigField("String", "LESSONS_URL", "\"https://raw.githubusercontent.com/wesely1996/level-up-irl/main/content/lessons\"")
        // Pre-filled link of the private Google Form for reports about AI lessons (see docs/PLAY_STORE.md). Empty = no report button.
        buildConfigField("String", "REPORT_FORM", "\"https://docs.google.com/forms/d/e/1FAIpQLScPqUdM8u0uxcmh9MhGmPi9KdD11UjM-II7skQhdXNFi7MjiA/viewform?usp=pp_url&entry.2122376985=reason&entry.1532202198=note&entry.1781396408=lesson&entry.2112627682=version\"")
    }

    // "github": sideloaded APK from GitHub Releases, updates via the GitHub release check.
    // "play": Google Play build (AAB), updates via Play's in-app update API.
    flavorDimensions += "distribution"
    productFlavors {
        create("github") {
            dimension = "distribution"
            isDefault = true
            buildConfigField("String", "DISTRIBUTION", "\"github\"")
        }
        create("play") {
            dimension = "distribution"
            buildConfigField("String", "DISTRIBUTION", "\"play\"")
        }
    }

    androidResources {
        // Only ship translations we actually have (see docs/LOCALIZATION.md).
        localeFilters += listOf("en")
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystorePath != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Test classes run next to each other; the screens take most of the time.
        unitTests.all { it.maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(1) }
    }

    lint {
        // aapt2 still needs mipmap-anydpi-v26 for adaptive icons, despite minSdk 26.
        disable += "ObsoleteSdkInt"
        // mockwebserver (tests) is pinned to the OkHttp version the Anthropic SDK ships with.
        disable += "NewerVersionAvailable"
        warningsAsErrors = true
    }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:data"))
    implementation(libs.work.runtime)
    implementation(libs.glance.appwidget)
    // Installs the baseline profiles that Compose and AndroidX ship, for faster startup.
    implementation(libs.androidx.profileinstaller)
    "playImplementation"(libs.play.app.update)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
    // Real org.json for JVM unit tests (the Android stub throws).
    testImplementation(libs.org.json)
}
