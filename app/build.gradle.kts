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
        versionCode = 2
        versionName = "1.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
