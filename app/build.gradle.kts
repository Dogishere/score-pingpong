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
        versionCode = 13
        versionName = "2.2"
    }

    // Signature fixe : les nouvelles versions s'installent par-dessus les anciennes
    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("keystore/pingpong.jks")
            storePassword = "pingpong"
            keyAlias = "pingpong"
            keyPassword = "pingpong"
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
