import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    // agp 9 has built-in kotlin support — do NOT apply org.jetbrains.kotlin.android.
    id("org.jetbrains.kotlin.plugin.compose")
}

// optional release signing, kept outside the repo (d1 § signing plan).
// pass -Pm3e.signing.properties=/path/outside/repo/m3e-signing.properties
// that file (never commit it) contains:
//   storeFile=/path/outside/repo/m3e-release.jks
//   storePassword=...
//   keyAlias=m3e
//   keyPassword=...
// without the property (or if the file is missing) release builds stay
// unsigned and debug builds use the normal debug key — both still build.
val signingPropsFile = providers.gradleProperty("m3e.signing.properties")
    .orNull
    ?.let { rootProject.file(it) }
    ?.takeIf { it.isFile }

val signingProps = signingPropsFile?.let { file ->
    Properties().apply { FileInputStream(file).use { load(it) } }
}

android {
    namespace = "lol.djungelskog.applemusic.m3e"

    // material3 1.5.0 requires compileSdk 37 + agp >= 9.1 (r4 §1).
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "lol.djungelskog.applemusic.m3e"
        minSdk = 30
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    if (signingProps != null) {
        signingConfigs {
            create("release") {
                storeFile = file(requireNotNull(signingProps.getProperty("storeFile")) {
                    "storeFile missing in $signingPropsFile"
                })
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // v1 keeps shrinking off (d1 product pipeline step 2).
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (signingProps != null) {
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
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.core)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // host bridge transport (d1): plain MediaController against the
    // unmodified apple music app's MediaPlaybackService.
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.common)

    // artwork (d2 §5.0): artworkUri remote urls.
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
}
