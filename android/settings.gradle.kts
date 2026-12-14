pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // Graine's SDK comes from Graine's own Maven repository: asked first, and only for ai.graine. What it does
        // not have (versions before 0.15.7) comes from Maven Central, as every other library does.
        maven("https://maven.graine.ai") { content { includeGroup("ai.graine") } }
        google()
        mavenCentral()
    }
}

rootProject.name = "graine-demo-android"
include(":app")

/*
 * THE LOCAL-SDK SWITCH. The app depends on the published ai.graine:inapp-android:0.15.7 and its WebRTC
 * module, ai.graine:inapp-android-rtc:0.15.7. To build it against SDK sources on this machine instead (a
 * version that is not published yet), set in local.properties — for a checkout of
 * https://github.com/GraineAI/inapp-android beside this repository:
 *
 *     graine.sdkDir=../../inapp-android
 *
 * (or -Pgraine.sdkDir=… / GRAINE_ANDROID_SDK_DIR). Gradle then builds the SDK and its WebRTC module from
 * that checkout as part of this build and uses them in place of the published artifacts — both, so the two
 * are always the same version. Remove the line to go back.
 */
val localProps = java.util.Properties().apply {
    val f = file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val sdkDir: String? = providers.gradleProperty("graine.sdkDir").orNull
    ?: localProps.getProperty("graine.sdkDir")
    ?: System.getenv("GRAINE_ANDROID_SDK_DIR")
if (!sdkDir.isNullOrBlank()) {
    val dir = file(sdkDir)
    require(dir.resolve("graine-inapp").isDirectory) { "graine.sdkDir=$sdkDir has no graine-inapp module" }
    includeBuild(dir) {
        dependencySubstitution {
            substitute(module("ai.graine:inapp-android")).using(project(":graine-inapp"))
            // The WebRTC module from the same checkout, when it has one: the two are always one version.
            if (dir.resolve("graine-inapp-rtc").isDirectory) {
                substitute(module("ai.graine:inapp-android-rtc")).using(project(":graine-inapp-rtc"))
            }
        }
    }
}
