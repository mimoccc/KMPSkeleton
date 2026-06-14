import com.github.benmanes.gradle.versions.updates.DependencyUpdatesTask
import org.jlleitschuh.gradle.ktlint.KtlintExtension
import org.jlleitschuh.gradle.ktlint.reporter.ReporterType

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.qodana)
    alias(libs.plugins.gradle.ktlint)
    alias(libs.plugins.manes.versions)
    id("AiAgentPlugin")
}

// ============================================================================
//  Code quality + dependency reporting  ->  /reports
//  - ben-manes: stable-only dependency-update report (rejects alpha/rc/dev/snapshot)
//  - ktlint:    auto-format after build + report; report-only (never breaks the build)
//  Dependency check is ON by default; disable with  -PdepCheck=false
// ============================================================================

fun isNonStable(version: String): Boolean {
    val stableKeyword = listOf("RELEASE", "FINAL", "GA").any { version.uppercase().contains(it) }
    val regex = "^[0-9,.v-]+(-r)?$".toRegex()
    return !(stableKeyword || regex.matches(version))
}

val depCheckEnabled: Boolean = (findProperty("depCheck") as String?)?.toBooleanStrictOrNull() ?: true
val reportsDir: Directory = rootProject.layout.projectDirectory.dir("reports")

allprojects {
    apply(plugin = "com.github.ben-manes.versions")
    apply(plugin = "org.jlleitschuh.gradle.ktlint")

    extensions.configure<KtlintExtension> {
        ignoreFailures.set(true) // report only — never fail the build
        android.set(true)
        filter {
            exclude { it.file.path.contains("${File.separator}build${File.separator}") }
            exclude { it.file.path.contains("generated") }
        }
        reporters {
            reporter(ReporterType.PLAIN)
            reporter(ReporterType.HTML)
            reporter(ReporterType.CHECKSTYLE)
        }
    }

    tasks.withType<DependencyUpdatesTask>().configureEach {
        rejectVersionIf { isNonStable(candidate.version) && !isNonStable(currentVersion) }
        outputDir = reportsDir.dir("dependencies").asFile.absolutePath
        reportfileName = "dependency-updates"
        outputFormatter = "plain,html"
    }
}

val collectKtlintReports by tasks.registering(Copy::class) {
    group = "reporting"
    description = "Collects ktlint reports from all modules into /reports/ktlint"
    allprojects.forEach { p ->
        from(p.layout.buildDirectory.dir("reports/ktlint")) { into(p.name) }
    }
    into(reportsDir.dir("ktlint"))
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    mustRunAfter(allprojects.flatMap { p -> p.tasks.matching { it.name == "ktlintCheck" || it.name == "ktlintFormat" } })
}

val postBuildCodeCheck by tasks.registering {
    group = "verification"
    description = "Auto-formats code (ktlintFormat) and runs the gated dependency-update report into /reports"
    // .editorconfig disables no-unused-imports so auto-format never strips used receiver/extension imports.
    dependsOn(":shared:ktlintFormat")
    if (depCheckEnabled) dependsOn(":shared:dependencyUpdates")
    finalizedBy(collectKtlintReports)
}

allprojects {
    tasks.matching { it.name == "build" }.configureEach {
        finalizedBy(rootProject.tasks.named("postBuildCodeCheck"))
    }
}

// ============================================================================
//  buildAll -> releases/ (versioned)
//   desktop: deb/rpm/AppImage (+ exe on Windows, dmg on macOS)
//   android: release apk
//   web:     wasmJs browser distribution (zipped)
//   ios:     wired only when an iOS target/host is available (skipped otherwise)
// ============================================================================

val appNameV = libs.versions.app.name.get()
val versionV = libs.versions.app.pkg.version.get()
val pkgDirV = rootDir.resolve("packages/main-release")
val appImageToolPath = rootDir.resolve(".gradle/tools/appimagetool-x86_64.AppImage").absolutePath

val ensureAppImageTool = tasks.register<EnsureAppImageToolTask>("ensureAppImageTool") {
    group = "mjdev"
    description = "Downloads appimagetool (single-file .AppImage builder) if not already present."
    toolPath.set(appImageToolPath)
}

val packageAppImageFile = tasks.register<PackageAppImageTask>("packageAppImageFile") {
    group = "mjdev"
    description = "Builds a single-file .AppImage from the jpackage app-image (skips if appimagetool unavailable)."
    dependsOn(ensureAppImageTool, ":desktopApp:packageReleaseAppImage")
    appName.set(appNameV)
    appImagePath.set(pkgDirV.resolve("app/$appNameV").absolutePath)
    outputPath.set(pkgDirV.resolve("appimage/$appNameV.AppImage").absolutePath)
    toolPath.set(appImageToolPath)
}

// Zip the wasmJs browser distribution straight into releases/.
val packageWebZip = tasks.register<Zip>("packageWebZip") {
    group = "mjdev"
    description = "Zips the wasmJs browser distribution into releases/."
    dependsOn(":webApp:wasmJsBrowserDistribution")
    from(rootDir.resolve("webApp/build/dist/wasmJs/productionExecutable"))
    archiveFileName.set("$appNameV-$versionV-web.zip")
    destinationDirectory.set(layout.projectDirectory.dir("releases"))
}

val collectReleases = tasks.register<Copy>("collectReleases") {
    group = "mjdev"
    description = "Copies the built distributables into releases/ (versioned filenames)."
    dependsOn(
        ":desktopApp:packageReleaseDistributionForCurrentOS",
        ":androidApp:assembleRelease",
        packageAppImageFile,
    )
    val base = "$appNameV-$versionV"
    into(layout.projectDirectory.dir("releases"))
    from(pkgDirV.resolve("deb")) { include("*.deb"); rename { "$base.deb" } }
    from(pkgDirV.resolve("rpm")) { include("*.rpm"); rename { "$base.rpm" } }
    from(pkgDirV.resolve("exe")) { include("*.exe"); rename { "$base.exe" } } // Windows host only
    from(pkgDirV.resolve("dmg")) { include("*.dmg"); rename { "$base.dmg" } } // macOS host only
    from(pkgDirV.resolve("appimage")) { include("*.AppImage"); rename { "$base.AppImage" } }
    from(rootDir.resolve("androidApp/build/outputs/apk/release")) {
        include("*.apk"); rename { "$base.apk" }
    }
}

// Order web after the native collection so a wasm/web failure (e.g. a missing browser toolchain
// on the host) can't discard the desktop + android artifacts already written to releases/.
// (mustRunAfter, not finalizedBy — the wasm task chain carries its own finalizers and a
//  finalizer-of-finalizer graph deadlocks Gradle's scheduler.)
packageWebZip.configure { mustRunAfter(collectReleases) }

val buildAll = tasks.register("buildAll") {
    group = "mjdev"
    description = "Builds every distributable this host can produce into releases/ (desktop + android + web), plus reports."
    dependsOn(collectReleases, packageWebZip, postBuildCodeCheck)
}

// iOS framework build is wired only when an iOS target exists AND the host can build it
// (Kotlin/Native iOS requires macOS + Xcode); otherwise skipped.
project(":shared").afterEvaluate {
    val iosTask = tasks.names.firstOrNull {
        it.startsWith("linkReleaseFrameworkIos") || it == "embedAndSignAppleFrameworkForXcode"
    }
    if (iosTask != null && org.gradle.internal.os.OperatingSystem.current().isMacOsX) {
        buildAll.configure { dependsOn("${this@afterEvaluate.path}:$iosTask") }
        logger.lifecycle("buildAll: iOS target found on macOS — wiring ${this@afterEvaluate.path}:$iosTask")
    } else {
        logger.info("buildAll: iOS skipped (needs macOS + Xcode + an ios* target).")
    }
}
