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
            resValue("string", "edition_name", "Offline edition")
            resValue("bool", "spell_system_default", "false")
            resValue(
                "string", "edition_note",
                "Offline edition: spelling uses the word lists inside this app. The system spell checker switch " +
                    "(Spelling section) is off by default, so nothing is asked of any other app unless you turn it on.",
            )
            resValue(
                "string", "system_check_note",
                "Off by default in this edition. When on, each word you type is also given to the system spell checker app.",
            )
        }
        // Also asks Android's system spell checker (Google's, on most phones) about the words you type.
        create("google") {
            dimension = "edition"
            applicationIdSuffix = ".google"
            resValue("string", "app_name", "Orchard Keyboard (Google)")
            resValue("string", "edition_name", "Google edition")
            resValue("bool", "spell_system_default", "true")
            resValue(
                "string", "edition_note",
                "Google edition: spelling also asks the Android system spell checker (Settings, System, Languages, Spell checker). " +
                    "This app itself has no internet access, but that checker is a separate app and may handle words its own way.",
            )
            resValue(
                "string", "system_check_note",
                "On by default in this edition. Each word you type is also given to the system spell checker app.",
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
