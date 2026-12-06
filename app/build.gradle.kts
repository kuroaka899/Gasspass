plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Diisi otomatis oleh GitHub Actions (dari tag vX.Y.Z dan nomor run)
val appVersionName: String = (project.findProperty("appVersionName") as String?) ?: "1.0.0"
val appVersionCode: Int = (project.findProperty("appVersionCode") as String?)?.toIntOrNull() ?: 1

android {
    namespace = "com.jelan.gaspass"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.jelan.gaspass"
        minSdk = 26
        targetSdk = 34
        versionCode = appVersionCode
        versionName = appVersionName
    }

    signingConfigs {
        // Key tetap supaya setiap versi bisa saling meng-update
        create("release") {
            storeFile = file("gaspass.jks")
            storePassword = "gaspass123"
            keyAlias = "gaspass"
            keyPassword = "gaspass123"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
}
