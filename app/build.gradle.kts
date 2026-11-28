plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.forge.game"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.forge.minimal.game"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        create("release") {
            storeFile = file(System.getenv("FORGE_KEYSTORE") ?: "../forge.keystore")
            storePassword = System.getenv("FORGE_STORE_PASS") ?: "forge123"
            keyAlias = System.getenv("FORGE_KEY_ALIAS") ?: "forge"
            keyPassword = System.getenv("FORGE_KEY_PASS") ?: "forge123"
        }
    }

    buildTypes {
        getByName("release") {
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
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
}
