# iOS app

The Compose UI is exported from `:shared` as the `Shared` framework
(`fun MainViewController()` in `shared/src/iosMain`).

To run on iOS (requires macOS + Xcode):
1. Open this `iosApp` folder in Xcode (create an iOS App target if no `.xcodeproj` yet).
2. Add the `Shared` framework: in Build Phases, link the framework produced by
   `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64` (or use the KMP Xcode integration
   `embedAndSignAppleFrameworkForXcode`).
3. `ContentView.swift` already bridges to `MainViewController()`.

The Kotlin iOS targets (iosX64 / iosArm64 / iosSimulatorArm64) are configured in
`shared/shared.gradle.kts`.
