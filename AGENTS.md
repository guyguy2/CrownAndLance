# Crown & Lance - AGENTS.md

Repo-specific contract for **Crown & Lance** (`com.happypuppy.crownandlance`). Workspace rules in [../AGENTS.md](../AGENTS.md) and [../common_ui/STANDARDS.md](../common_ui/STANDARDS.md) also apply.

## Identity
- **Package / Bundle ID:** `com.happypuppy.crownandlance` (`cicd/apps.json` alias: `crownandlance`)
- **Stack:** libGDX `1.14.2` (Kotlin) across `:core` (JVM 11), `:app` (Android JVM 17, `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`), and `:ios` (MobiVM/RoboVM `3.0.2`, JVM 11, Universal iPhone + iPad)
- **Orientation & Viewport:** `sensorLandscape` (`ExtendViewport(960f, 540f)` Y-up, full `SafeInsets(left, top, right, bottom)` support)
- **Permissions:** Zero `INTERNET` permission (100% offline-first; `VIBRATE` only for haptics)

## Architecture & Invariants
- `:core` MUST contain zero `android.*`, `androidx.*`, or `BuildConfig` references.
- `core/src/main/kotlin/com/happypuppy/crownandlance/sim/` MUST contain zero `com.badlogic.gdx.*`, `android.*`, or `androidx.*` imports so `./gradlew :core:test` (and `:app:testDebugUnitTest`) executes deterministically on the JVM.
- All randomness inside `sim/` uses deterministic `SplitMix64` PRNG seeded per campaign/event.
- Re-enable `GL_BLEND` after `SpriteBatch.end()` before blended `ShapeRenderer` draws (`GameUiPrimitives.enableAlphaBlend()`), keep `render()` allocation-free, and dispose all textures, pixmaps, fonts, and audio assets in `dispose()`.
- Minimal JNI-only R8 rules in `app/proguard-rules.pro` (no blanket `com.badlogic.gdx.**` `-keep` wildcards).
- Every Settings toggle must be wired to actual behavior; `onPause()` and Android `BACK` must transition active gameplay/vignettes cleanly to `PAUSED`, stop looping audio, and commit atomic auto-save.

## Build & Verify
- Always run Gradle with Android Studio JBR or JDK 21:
  `JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease`
- Target `Pixel_10` explicitly with `-s emulator-5564` (never bare `adb`, never physical phones).

## Workflow & Agent Execution
Follow [../AGENTS.md](../AGENTS.md) for feature/bug workflows, icons-over-text controls, agent execution, and prompting; local CI/CD: `/Users/guy/dev/android/cicd/scripts/local-ci.sh`.
