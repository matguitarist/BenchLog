import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.github.matguitarist.benchlog"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.matguitarist.benchlog"
        minSdk = 31
        targetSdk = 36
        versionCode = 4
        versionName = "0.1.3"
        // The release's name; debug and test copies set their own below.
        manifestPlaceholders["appLabel"] = "@string/app_name"
    }

    // The release key: android/keystore.properties (git-ignored, pointing to ~/Library/Developer/BenchLog/),
    // else the BENCHLOG_RELEASE_KEYSTORE and BENCHLOG_RELEASE_PASSWORD environment variables.
    val keystoreFile = rootProject.file("keystore.properties")
    val props = Properties().apply { if (keystoreFile.exists()) keystoreFile.inputStream().use { load(it) } }
    val releaseKey = props.getProperty("storeFile") ?: System.getenv("BENCHLOG_RELEASE_KEYSTORE")
    signingConfigs {
        if (releaseKey != null) create("release") {
            storeFile = file(releaseKey)
            storeType = "PKCS12"
            storePassword = props.getProperty("storePassword") ?: System.getenv("BENCHLOG_RELEASE_PASSWORD")
            keyAlias = props.getProperty("keyAlias") ?: "benchlog"
            keyPassword = props.getProperty("keyPassword") ?: System.getenv("BENCHLOG_RELEASE_PASSWORD")
        }
    }

    buildTypes {
        release {
            if (releaseKey != null) signingConfig = signingConfigs.getByName("release")
        }
        debug {
            applicationIdSuffix = if (project.hasProperty("testCopy")) ".test" else ".debug"
            // Never mistaken for the release: its own name, and amber stripes behind the icon (src/debug/res).
            manifestPlaceholders["appLabel"] = if (project.hasProperty("testCopy")) "BenchLog Test" else "BenchLog Debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")
    implementation("androidx.work:work-runtime-ktx:2.11.0")
    implementation("io.github.matguitarist.androidlib:qr:0.2.1")
    implementation("io.github.matguitarist.androidlib:store:0.2.1")
    testImplementation("junit:junit:4.13.2")
}
