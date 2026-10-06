plugins {
    id("com.android.application")
}

android {
    namespace = "app.orchard.keyboard"
    compileSdk = 34

    defaultConfig {
        applicationId = "app.orchard.keyboard"
        minSdk = 28
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
