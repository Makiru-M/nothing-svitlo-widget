import java.util.Properties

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
        google()
        mavenCentral()
    }
}

rootProject.name = "nothing-svitlo-widget"
include(":core")

val localProps = Properties().apply {
    val file = file("local.properties")
    if (file.isFile) {
        file.inputStream().use { load(it) }
    }
}
val hasAndroidSdk =
    !System.getenv("ANDROID_HOME").isNullOrBlank() ||
        !System.getenv("ANDROID_SDK_ROOT").isNullOrBlank() ||
        !localProps.getProperty("sdk.dir").isNullOrBlank() ||
        providers.gradleProperty("includeApp").orNull?.toBoolean() == true

if (hasAndroidSdk) {
    include(":app")
}
