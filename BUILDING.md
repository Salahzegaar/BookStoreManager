# Gradle build-system repair

This patch adds a standard single-module Android Gradle build at the repository root.
The existing source layout (`src/main/...`), `google-services.json`, `module.toml`,
Firebase rules, and application source files are left in place.

## Toolchain

- JDK 17
- Gradle 8.7
- Android Gradle Plugin 8.6.1
- Kotlin 2.0.21 with the matching Compose compiler plugin

## Build locally

Install JDK 17, Android SDK (platform 34 and a compatible Build Tools package), and
Gradle 8.7. From the repository root run:

```bash
gradle --no-daemon clean assembleDebug testDebugUnitTest
```

The debug APK is written to:

`build/outputs/apk/debug/app-debug.apk`

## GitHub Actions

The workflow installs JDK 17 and Gradle 8.7 directly, so it does not depend on a
missing `gradlew` script or wrapper JAR. It builds the debug APK, runs unit tests,
and uploads the APK as the `BookStoreManager-debug-apk` artifact.

## Notes

- The existing `module.toml` is preserved for CodeAssist-compatible tooling.
- The app module is the repository root because the Android manifest and source sets
  already live under `src/main`.
- No Firebase security rules or application Kotlin files are modified.
- A successful CI run is still required to validate source-level compilation and
  dependency resolution; this environment did not execute an Android SDK build.
