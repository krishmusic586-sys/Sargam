# Contributing to Sargam

Thank you for your interest in contributing to Sargam! Sargam is an open-source, dark-first Android music player built with Jetpack Compose, AndroidX Media3, and Room.

## Development Setup

### Requirements
- **JDK 17** (e.g., Microsoft OpenJDK 17 or Temurin 17)
- **Android SDK** with build tools and API 35
- **Android Studio Ladybug** or newer

### Building the Project
Clone the repository and run:
```bash
# Debug build
./gradlew assembleDebug

# Run unit tests
./gradlew testDebugUnitTest

# Release build (minified with R8)
./gradlew assembleRelease
```

## Architecture Guidelines

Sargam follows Android modern architecture principles:
1. **Presentation Layer**: 100% Jetpack Compose with unidirectional data flow (UDF).
   - Domain models passed to Compose components must be annotated with `@Immutable` to ensure Compose runtime skip optimizations.
   - All `LazyColumn` and `LazyRow` items must define unique, stable keys.
   - Do not perform disk, database, or network I/O on the main thread.
2. **Domain Layer**: Clean interfaces and models (`Song`, `Album`, `Artist`, `Playlist`, `MusicSource`).
3. **Data Layer**:
   - Local database persistence via Room (`SargamDatabase`).
   - Preferences via Jetpack DataStore (`SettingsRepository`).
   - Remote extraction and APIs strictly isolated behind the `MusicSource` interface (`YouTubeMusicSource`).
4. **Playback Engine**: AndroidX Media3 `MediaController` connecting to a foreground `PlaybackService`.

## Coding Style & Standards

- **Kotlin**: Idiomatic Kotlin using standard Kotlin coding conventions.
- **Material 3**: Use Material 3 theming, real Material icons (`Icons.Rounded`), and standard spacing tokens (`SargamSpacing`).
- **No Analytics / Telemetry**: Sargam is 100% privacy-respecting and offline-first. Never introduce third-party trackers, ad SDKs, or invasive analytics.
- **Extractor Updates**: When updating the online extractor, update the version in `gradle/libs.versions.toml` and test that local playback continues to function seamlessly even if the extractor encounters network faults.

## Pull Request Guidelines

1. Fork the repo and create a branch from `master` (e.g., `feature/my-feature` or `fix/my-bug`).
2. Verify all unit tests pass: `./gradlew testDebugUnitTest`.
3. Verify both debug and release builds compile cleanly: `./gradlew assembleDebug` and `./gradlew assembleRelease`.
4. Submit your pull request with a clear description of changes and test steps.
5. All contributions must be licensed under the **GNU General Public License v3.0 (GPL-3.0)**.
