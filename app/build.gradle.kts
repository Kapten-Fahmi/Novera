plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.novera.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.novera.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 2
        versionName = "0.9.1-demo"
        vectorDrawables { useSupportLibrary = true }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Keystore DEBUG tetap (bukan rahasia; password default 'android'; HANYA untuk build debug) agar APK dari tiap run CI
    // bertanda tangan sama -> dapat meng-update aplikasi terpasang tanpa uninstall. Rilis memakai GitHub Secrets (Milestone 9).
    // Bila berkas tidak ada, AGP otomatis memakai keystore debug bawaan (tidak gagal build).
    signingConfigs {
        getByName("debug") {
            val fixedDebugKeystore = file("debug.keystore")
            if (fixedDebugKeystore.exists()) {
                storeFile = fixedDebugKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { viewBinding = false } // prototype memakai findViewById eksplisit agar mudah ditelusuri
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.recyclerview:recyclerview:1.3.2")

    testImplementation("junit:junit:4.13.2")

    // Tes instrumentasi (UI) — dijalankan di emulator lewat workflow manual 'Android instrumented tests'.
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
}
