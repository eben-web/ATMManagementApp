plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.eben.atmmanagement"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.eben.atmmanagement"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}
