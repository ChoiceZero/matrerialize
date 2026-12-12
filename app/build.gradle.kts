import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "dev.materialize"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "dev.materialize"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        // The release workflows pass these (see .github/scripts/next-version.sh).
        versionCode = providers.gradleProperty("materialize.versionCode").orNull?.toInt() ?: 1
        versionName = providers.gradleProperty("materialize.versionName").orNull ?: "0.0.0-dev"
    }

    val keystorePath = providers.environmentVariable("ANDROID_KEYSTORE_PATH").orNull
    signingConfigs {
        // A debug key kept in the repo, so debug APKs built anywhere (CI included) install over
        // each other. Not secret: it only signs debug builds.
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").orNull
                keyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

/**
 * Copies the template icon pack APK into the app's assets, after checking that its icon PNGs
 * kept readable paths (the app finds them by path when it repaints them on the device).
 */
abstract class BundlePackTemplate : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val apkDir: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun bundle() {
        val apk = apkDir.asFileTree.matching { include("*.apk") }.singleFile
        val iconEntry = Regex("""res/drawable-(night-)?nodpi(-v\d+)?/[a-z0-9_]+\.png""")
        val icons = ZipFile(apk).use { zip -> zip.entries().asSequence().count { iconEntry.matches(it.name) } }
        check(icons > 0) {
            "Template pack ${apk.name} has no readable icon paths; is resource path shortening on?"
        }
        val out = outputDir.get().asFile
        out.deleteRecursively()
        out.mkdirs()
        apk.copyTo(out.resolve("pack-template.apk"))
    }
}

val bundlePackTemplate = tasks.register<BundlePackTemplate>("bundlePackTemplate") {
    apkDir.from(project(":pack-template").layout.buildDirectory.dir("outputs/apk/release"))
    apkDir.builtBy(":pack-template:assembleRelease")
    outputDir.set(layout.buildDirectory.dir("generated/packTemplate"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(bundlePackTemplate, BundlePackTemplate::outputDir)
    }
}

// Unit tests repaint and re-sign the real template APK.
val packTemplateDir = bundlePackTemplate.flatMap { it.outputDir }
tasks.withType<Test>().configureEach {
    inputs.dir(packTemplateDir)
    val templatePath = packTemplateDir.map { it.file("pack-template.apk").asFile.absolutePath }
    jvmArgumentProviders += CommandLineArgumentProvider { listOf("-Dmaterialize.template=${templatePath.get()}") }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.material)
    implementation(libs.apksig)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    testImplementation(libs.junit)
}
