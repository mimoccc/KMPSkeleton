@file:Suppress("UnstableApiUsage")

rootProject.name = "kmp-skeleton"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        mavenLocal()
        gradlePluginPortal()
        mavenCentral()
        google()
        maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
        maven("https://central.sonatype.com/repository/maven-snapshots")
    }
    plugins {
        id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    }
}

dependencyResolutionManagement {
    repositories {
        mavenLocal()
        gradlePluginPortal()
        mavenCentral()
        google()
        maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
        maven("https://central.sonatype.com/repository/maven-snapshots")
    }
}

include(":shared")
include(":androidApp")
include(":desktopApp")
include(":webApp")

// Each module uses its own name as the build file name (shared/shared.gradle.kts, …).
rootProject.children.forEach { project ->
    fun configure(p: ProjectDescriptor) {
        p.buildFileName = "${p.name}.gradle.kts"
        p.children.forEach(::configure)
    }
    configure(project)
}
