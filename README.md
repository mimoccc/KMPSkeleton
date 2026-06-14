# KMP Skeleton

A ready-to-use **Kotlin Multiplatform + Compose Multiplatform** template. Clone/use it
as a starting point for a new project — it ships with a full build pipeline, Claude AI
tooling, and no application code (just a minimal "Hello" app to verify every target builds).

## Targets

| Target  | Module       | Output                          |
|---------|--------------|---------------------------------|
| Android | `androidApp` | APK                             |
| Desktop | `desktopApp` | deb / rpm / AppImage (+ exe on Windows, dmg on macOS) |
| Web     | `webApp`     | wasmJs browser distribution     |
| iOS     | `iosApp`     | Shared framework (iosX64 / iosArm64 / iosSimulatorArm64) |
| shared  | `shared`     | common KMP library (all targets)|

Shared UI lives in `shared/src/commonMain` (`App()`), with `expect/actual platformName()`
demonstrating per-platform code.

## Build pipeline (in `build.gradle.kts` + `buildSrc/`)

- **`./gradlew buildAll`** — builds every distributable this host can produce, with
  versioned filenames, into **`releases/`** (desktop packages + APK + zipped web build;
  single-file `.AppImage` via auto-downloaded `appimagetool`). Windows/macOS/iOS targets
  build on their own host or are skipped + logged.
- **Reports** into `reports/` on every build — ktlint (auto-format, never breaks the build;
  `.editorconfig` disables the destructive `no-unused-imports` rule) + stable-only
  dependency-update report (ben-manes). Disable the dep scan with `-PdepCheck=false`.
- **Qodana** static analysis (`qodana.yml`, `./gradlew qodanaScan` — needs Docker).
- **`./gradlew runAiAgent`** — the `AiAgentPlugin` (in `buildSrc/`) reads `ai-todo.txt`
  and performs file-driven tasks via pluggable providers (ollama / claude-code / mistral);
  credentials in `ai-credentials.txt`, outcomes in `ai-done.txt` / `ai-suggestions.txt`.

## CI

`.github/workflows/release.yml` — matrix (ubuntu/windows/macos) producing versioned
artifacts into a GitHub Release; targets that can't build on a runner are skipped + logged.

## Claude

`.claude/skills/` bundles 20 Kotlin/Compose/KMP agent skills; `.claude/settings.local.json`
holds harness settings. `.run/` has IDE run configurations.

## Make it yours

1. **Edit `ai-project.txt`** (`name` + `package`) — the single source of truth for project
   identity. On the next Gradle command a prebuild sync (in `settings.gradle.kts`) automatically:
   writes `app-name` / `app-pkg-name` into `gradle/libs.versions.toml` (from where namespaces,
   `applicationId`, the desktop `mainClass`, distributable names and the CI workflow derive) **and
   migrates the Kotlin sources** to the new package (moves package dirs + rewrites `package`/`import`).
   Use a package with lower-case letters, digits and dots only — no underscores (Kotlin/Wasm).
2. Write what you want built into **`ai-todo.txt`**; the `runAiAgent` task (claude-code / mistral /
   ollama) reads it and edits the code for you. Or just edit the code yourself.
3. Replace `shared/src/commonMain/.../App.kt` with your UI; tune the rest of the `app-*` metadata in
   `gradle/libs.versions.toml`.
