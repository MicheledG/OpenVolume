import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.roborazzi)
}

// CI passes configuration as environment variables; a local build falls back
// to local.properties, then to defaults.
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun conf(name: String): String = System.getenv(name) ?: localProps.getProperty(name) ?: ""

android {
    namespace = "io.github.micheledg.openvolume"
    compileSdk = 37
    defaultConfig {
        applicationId = "io.github.micheledg.openvolume"
        minSdk = 31
        // 37 would make Android ignore presets applied from the tile (adr/0014).
        targetSdk = 36
        // The release workflow derives both from the android-vX.Y.Z tag.
        versionCode = conf("OPENVOLUME_VERSION_CODE").toIntOrNull() ?: 1
        versionName = conf("OPENVOLUME_VERSION_NAME").ifEmpty { "0.0.0" }
    }

    // The release key never enters the repository: the release workflow restores it
    // from secrets (see adr/0003-signed-releases-from-tags.md). Without it a
    // release build is unsigned.
    val keystore = conf("OPENVOLUME_KEYSTORE")
    signingConfigs {
        if (keystore.isNotEmpty()) {
            create("release") {
                storeFile = file(keystore)
                storePassword = conf("OPENVOLUME_KEYSTORE_PASSWORD")
                keyAlias = conf("OPENVOLUME_KEY_ALIAS")
                keyPassword = conf("OPENVOLUME_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystore.isNotEmpty()) signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    // The system's per-app language list comes from the values-* folders (adr/0010).
    androidResources {
        generateLocaleConfig = true
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // GitHub's machines have the memory for it; a shared workstation may not.
        if (System.getenv("CI") != null) unitTests.all { it.maxParallelForks = 3 }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.mediarouter)
    // Installs the baseline profile (app/src/main/baseline-prof.txt) on a sideloaded APK too.
    implementation(libs.androidx.profileinstaller)

    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.mockk)
}

roborazzi {
    // Screenshots of the volume dialog, rendered on the JVM.
    outputDir.set(file("build/outputs/roborazzi"))
}
