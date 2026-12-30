# Changelog

All notable changes to AI-Powered Real-Time Noise Suppression will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Fixed
- Fixed the stop path crashing with `ForegroundServiceDidNotStartInTimeException`: every intent now enters the foreground before any early return, and `MainActivity` stops the service with `stopService()` instead of starting it via `startForegroundService()` (#5)
- Marked `AudioService.isRunning` as `@Volatile` so the audio processing thread reliably observes stop requests from the main thread (#9)
- Pinned NDK to 28.2.13676358 in Gradle and CI so native builds are reproducible across environments (#11)
- Added the missing `proguard-rules.pro` (referenced by the release build type) with JNI keep rules so R8 minification can be enabled safely (#12)
- Pinned the RNNoise clone to v0.1.1 in all local build docs — v0.2+ removed `rnn_data.c`, which the CMake build requires (#14)
- Replaced the placeholder `yourusername` repository URL with the real repo in README, BUILD and QUICKSTART (#17)
- Corrected the ARCHITECTURE.md buffer-strategy description to match the actual single-buffer, single-threaded implementation (partial, #18)
- Scoped the latency claim to the phone-local path (Bluetooth output latency is excluded) and marked latency, CPU, battery and heap figures as unmeasured targets in README, ARCHITECTURE and CHANGELOG (#18)
- Reworded the reboot/24-7 claim: on Android 14+ the `BOOT_COMPLETED` receiver falls back to a tap-to-start notification because the platform blocks starting a microphone foreground service from boot (#18)
- Removed the unverified "Doze-aware scheduling and minimal wake-lock usage" claim — the service takes no wake lock (#18)

### Added
- Robolectric unit tests for `BootReceiver` auto-start behavior (enabled / disabled / non-boot intent / default-off) (#19)
- Unit test step (`testDebugUnitTest`) in CI (#19)

## [1.0.0] - 2025-12-19

### Added - MVP Release ✅

#### Core Features
- Real-time AI noise suppression using RNNoise model
- Foreground service with `FOREGROUND_SERVICE_MICROPHONE` type
- Low-latency audio pipeline (<50ms target on the phone-local path; Bluetooth output latency excluded)
- 24/7 operation support with screen-off handling (Android 14+ blocks boot-time start of a microphone foreground service; the app then posts a tap-to-start notification — see #6)
- Universal Bluetooth earbud compatibility

#### User Interface
- Main activity with service toggle button
- Real-time service status indicator
- Auto-start on boot preference toggle
- Modern card-based UI design
- Feature highlights display

#### Permissions & Compatibility
- Runtime permission handling for Android 10+
- Android 14+ foreground service compliance
- Android 13+ notification permissions
- Android 12+ Bluetooth connect permissions

#### Auto-Start & Persistence
- Boot receiver for automatic service restart
- User-configurable auto-start preference
- `START_STICKY` service flag for memory resilience
- SharedPreferences for settings persistence

#### Native Integration
- JNI wrapper for RNNoise library
- CMake build configuration
- Android NDK integration
- Efficient float array passing between Kotlin and C++

#### Documentation
- Comprehensive README.md
- Architecture documentation (ARCHITECTURE.md)
- Contributing guidelines (CONTRIBUTING.md)
- MIT License

### Technical Specifications

- **Language**: Kotlin + C/C++
- **Min SDK**: API 29 (Android 10)
- **Target SDK**: API 34 (Android 14)
- **AI Model**: RNNoise (38KB)
- **Sample Rate**: 48kHz
- **Frame Size**: 480 samples (10ms)
- **Latency**: 35-50ms target (phone-local path only — Bluetooth output excluded)
- **CPU Usage**: 6-10% (mid-range devices) — target, unmeasured

### Dependencies

- androidx.core:core-ktx:1.12.0
- androidx.appcompat:appcompat:1.6.1
- com.google.android.material:material:1.11.0
- androidx.constraintlayout:constraintlayout:2.1.4
- androidx.cardview:cardview:1.0.0

## [Unreleased]

### Planned Features

#### High Priority
- [ ] Battery optimization improvements
- [ ] Statistics dashboard (CPU, latency, noise metrics)
- [ ] Environment-based adaptive suppression
- [ ] Multiple AI model support (DeepFilterNet, NSNet2)

#### Medium Priority
- [ ] Mode presets (Call/Study/Travel)
- [ ] Dark mode support
- [ ] Material Design 3 migration
- [ ] Internal audio routing

#### Low Priority
- [ ] Multi-language support
- [ ] In-app tutorials
- [ ] Custom noise profiles
- [ ] Accessibility improvements

### Known Issues

- Audio pipeline may have slight delay on older devices (<Android 12)
- Battery drain varies based on device manufacturer optimizations
- Some devices may kill foreground service aggressively (Xiaomi, Oppo)

### Compatibility Notes

- Tested on Android 10, 12, 13, 14
- Works with AirPods, Sony WH-1000XM series, Samsung Galaxy Buds
- Requires Bluetooth connection for optimal experience

---

## Version History

### Version Format
- **Major.Minor.Patch** (Semantic Versioning)
- Major: Breaking changes or major feature additions
- Minor: New features, backward compatible
- Patch: Bug fixes, minor improvements

### Release Tags
- `v1.0.0`: MVP Release (Current)
- Future releases will follow semantic versioning

---

**Project Status**: ✅ MVP Complete  
**Next Milestone**: Google Play Store Alpha Release  
**Last Updated**: December 19, 2025
