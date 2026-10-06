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

    buildFeatures {
        resValues = true
    }

    flavorDimensions += "edition"
    productFlavors {
        // Only the bundled word lists. Nothing is asked of any other app or service.
        create("offline") {
            dimension = "edition"
            applicationIdSuffix = ".offline"
            resValue("string", "app_name", "Orchard Keyboard (Offline)")
            resValue(
                "string", "edition_note",
                "Offline edition: spelling uses only the word lists inside this app. Nothing is sent anywhere.",
            )
        }
        // Also asks Android's system spell checker (Google's, on most phones) about the words you type.
        create("google") {
            dimension = "edition"
            applicationIdSuffix = ".google"
            resValue("string", "app_name", "Orchard Keyboard (Google)")
            resValue(
                "string", "edition_note",
                "Google edition: spelling also asks the Android system spell checker (Settings, System, Languages, Spell checker). " +
                    "This app itself has no internet access, but that checker is a separate app and may handle words its own way.",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
