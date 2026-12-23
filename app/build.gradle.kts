plugins {
    id("com.android.application")
}

android {
    namespace = "com.pally.floatinginst"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.pally.floatinginst"
        minSdk = 26
        targetSdk = 34
        versionCode = 7
        versionName = "1.2.4"
    }

    signingConfigs {
        // A committed debug key keeps the signature stable so a new build installs
        // straight over the previous one instead of needing an uninstall.
        getByName("debug") {
            val ks = rootProject.file("keystore/debug.keystore")
            if (ks.exists()) {
                storeFile = ks
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
