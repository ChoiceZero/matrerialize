rootProject.name = "Materialize"

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

// The configuration app, which is also the built-in "Materialize" (wallpaper colors) icon pack.
include(":app")
// A bare icon pack APK. The app ships it as an asset, repaints its icons and re-signs it on the
// device, producing the user's custom "Materialize Custom" pack.
include(":pack-template")
