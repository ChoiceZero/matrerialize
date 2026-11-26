plugins {
    alias(libs.plugins.android.application)
}

// The icon pack that Materialize repaints on the device. Its PNGs under res/drawable-*nodpi are
// placeholders (written by tools/generate.py). The app finds them by file path inside this APK,
// so resource paths must stay readable: no minification, no resource shrinking or shortening.
android {
    namespace = "dev.materialize.pack"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "dev.materialize.pack"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        // Rewritten on the device every time the pack is rebuilt.
        versionCode = 1
        versionName = "custom"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// Plain Java, one tiny activity: keep the Kotlin standard library out of the pack.
configurations
    .matching { it.name.endsWith("CompileClasspath") || it.name.endsWith("RuntimeClasspath") }
    .configureEach { exclude(group = "org.jetbrains.kotlin") }
