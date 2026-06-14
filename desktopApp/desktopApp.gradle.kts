import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose)
    alias(libs.plugins.compose.compiler)
}

kotlin { jvmToolchain(libs.versions.java.language.version.get().toInt()) }

dependencies {
    implementation(projects.shared)
    implementation(compose.desktop.currentOs)
}

// IDE run-config compatibility alias.
tasks.register("desktopRun") {
    group = "compose desktop"
    description = "Alias for :desktopApp:run."
    dependsOn("run")
}

val appName = libs.versions.app.name.get()
val appPkg = libs.versions.app.pkg.name.get()
// jpackage deb/rpm package names must match ^[a-z][a-z0-9+.-]*$ (no upper-case / underscore).
val linuxPackageName = appName.lowercase().replace(Regex("[^a-z0-9+.-]"), "-")

compose.desktop {
    application {
        mainClass = "$appPkg.MainKt"
        nativeDistributions {
            packageName = appName
            packageVersion = libs.versions.app.pkg.version.get()
            description = libs.versions.app.description.get()
            copyright = libs.versions.app.copyright.get()
            outputBaseDir.set(rootProject.rootDir.resolve("packages"))
            linux {
                packageName = linuxPackageName
                appCategory = libs.versions.app.category.get()
                menuGroup = libs.versions.app.menu.group.get()
                vendor = libs.versions.app.vendor.get()
            }
            targetFormats(
                TargetFormat.Deb,
                TargetFormat.Rpm,
                TargetFormat.AppImage,
                TargetFormat.Exe, // Windows host only
                TargetFormat.Dmg, // macOS host only
            )
            // keep release packaging simple in the skeleton (no proguard)
            buildTypes.release.proguard { isEnabled.set(false) }
        }
    }
}
