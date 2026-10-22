import java.util.Properties

plugins {
    id("com.android.application")
}

// Release signing: the key lives outside the project (default ~/.orchard-keystore/keystore.properties, or the file named
// by the ORCHARD_KEYSTORE_PROPERTIES environment variable) and is never committed. Without it, release builds are unsigned.
val keystoreProps = Properties().apply {
    val file = System.getenv("ORCHARD_KEYSTORE_PROPERTIES")?.let { File(it) }
        ?: File(System.getProperty("user.home"), ".orchard-keystore/keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "app.orchard.keyboard"
    compileSdk = 34

    defaultConfig {
        applicationId = "app.orchard.keyboard"
        minSdk = 28
        targetSdk = 34
        versionCode = 11
        versionName = "1.10"
    }

    buildFeatures {
        resValues = true
    }

    signingConfigs {
        if (keystoreProps.containsKey("storeFile")) {
            create("release") {
                storeFile = File(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
            // For trying a release build next to the installed one: -PtestIdSuffix=.rc installs it as a separate app.
            (project.findProperty("testIdSuffix") as String?)?.let { applicationIdSuffix = it }
        }
    }

    flavorDimensions += "edition"
    productFlavors {
        // Only the bundled word lists. Nothing is asked of any other app or service.
        create("offline") {
            dimension = "edition"
            applicationIdSuffix = ".offline"
            resValue("string", "app_name", "Orchard")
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
            resValue("string", "app_name", "Orchard G")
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
