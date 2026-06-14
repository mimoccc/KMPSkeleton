@file:Suppress("UnstableApiUsage")

rootProject.name = "KMPSkeleton"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

// ---- prebuild: sync project identity (ai-project.txt -> catalog + sources) ----
// Runs before the catalog and source sets are consumed, so a rebrand in ai-project.txt takes
// effect this build. The developer only edits ai-project.txt (name + package): this rewrites
// app-name / app-pkg-name in gradle/libs.versions.toml (from where namespaces, applicationId,
// mainClass, distributable names and the CI yaml derive) AND migrates the Kotlin sources to the
// new package (moves package dirs + rewrites `package`/`import` lines under every src/*/kotlin).
run {
    val idFile = rootDir.resolve("ai-project.txt")
    val catalog = rootDir.resolve("gradle/libs.versions.toml")
    if (!idFile.exists() || !catalog.exists()) return@run
    val props =
        idFile.readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains("=") }
            .associate { it.substringBefore("=").trim() to it.substringAfter("=").trim() }
    val name = props["name"]
    val pkg = props["package"]
    if (name.isNullOrBlank() || pkg.isNullOrBlank()) return@run

    val text = catalog.readText()
    val oldPkg = Regex("(?m)^app-pkg-name\\s*=\\s*\"(.*)\"\\s*$").find(text)?.groupValues?.get(1)
    val updated =
        text
            .replace(Regex("(?m)^app-name\\s*=.*$"), "app-name = \"$name\"")
            .replace(Regex("(?m)^app-pkg-name\\s*=.*$"), "app-pkg-name = \"$pkg\"")
    if (updated != text) {
        catalog.writeText(updated)
        println("syncProjectIdentity: catalog synced from ai-project.txt (name=$name, package=$pkg)")
    }

    // migrate Kotlin sources from oldPkg -> pkg (prefix-based: also moves sub-packages)
    if (!oldPkg.isNullOrBlank() && oldPkg != pkg) {
        val oldPath = oldPkg.replace('.', '/')
        val newPath = pkg.replace('.', '/')
        rootDir.walkTopDown()
            .filter { it.isDirectory && it.name == "kotlin" && it.parentFile?.parentFile?.name == "src" }
            .forEach { kotlinRoot ->
                val from = kotlinRoot.resolve(oldPath)
                if (from.isDirectory) {
                    val to = kotlinRoot.resolve(newPath)
                    to.parentFile.mkdirs()
                    if (to.exists()) from.copyRecursively(to, overwrite = true) else from.renameTo(to)
                    from.deleteRecursively()
                }
            }
        rootDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && !it.path.contains("/build/") }
            .forEach { f ->
                val src = f.readText()
                val out = src.replace("$oldPkg.", "$pkg.").replace(Regex("(?m)^(package|import)\\s+$oldPkg\\b"), "$1 $pkg")
                if (out != src) f.writeText(out)
            }
        println("syncProjectIdentity: sources migrated $oldPkg -> $pkg")
    }
}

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
