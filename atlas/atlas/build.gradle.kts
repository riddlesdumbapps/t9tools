// Atlas (T9Tools): a keypad front end on the CoMaps map engine (:sdk).
plugins { id("com.android.application") }

val ks = System.getenv("T9_KEYSTORE")

android {
    namespace = "com.t9tools.atlas"
    compileSdk = providers.gradleProperty("propCompileSdkVersion").get().toInt()
    ndkVersion = "28.2.13676358"
    buildFeatures { buildConfig = true }
    defaultConfig {
        applicationId = "com.t9tools.atlas"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        // only the test build for the emulator may fetch maps from a plain http server on this computer
        manifestPlaceholders["plainHttp"] = project.hasProperty("x64")
        versionName = "0.2.0"
        ndk { abiFilters += if (project.hasProperty("x64")) "x86_64" else "arm64-v8a" }
    }
    signingConfigs {
        if (ks != null) create("t9") {
            storeFile = file(ks); storePassword = System.getenv("T9_KEYPASS"); keyAlias = "app"; keyPassword = System.getenv("T9_KEYPASS")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            if (ks != null) signingConfig = signingConfigs["t9"]
        }
    }
    dependenciesInfo { includeInApk = false; includeInBundle = false }
    // The engine reads these straight out of the APK, so they must not be compressed.
    androidResources {
        ignoreAssetsPattern = "!.svn:!.git:!.DS_Store:!*.scc:.*:<dir>_*:!CVS:!thumbs.db:!picasa.ini:!*~"
        noCompress += listOf("txt", "bin", "html", "png", "json", "mwm", "ttf", "sdf", "ui", "config", "csv", "spv", "obj")
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { checkReleaseBuilds = false; abortOnError = false }
}

dependencies {
    implementation(project(":sdk"))
    implementation(libs.androidx.core)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.lifecycle.process)
    coreLibraryDesugaring(libs.android.tools.desugar)
}
