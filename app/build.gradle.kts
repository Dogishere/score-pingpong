plugins {
    id("com.android.application")
}

android {
    namespace = "com.pingpong.score"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.pingpong.score"
        minSdk = 26
        targetSdk = 35
        versionCode = 16
        versionName = "2.5"
    }

    // Signature fixe : les nouvelles versions s'installent par-dessus les anciennes
    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("keystore/pingpong.jks")
            storePassword = "pingpong"
            keyAlias = "pingpong"
            keyPassword = "pingpong"
            // Les deux formats de signature : certains installeurs Android 7-8 ne lisent que v1
            enableV1Signing = true
            enableV2Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
