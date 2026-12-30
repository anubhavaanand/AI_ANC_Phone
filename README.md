# AI-Powered Real-Time Noise Suppression for Any Bluetooth Earbuds

![License](https://img.shields.io/badge/license-MIT-blue.svg)
![Android](https://img.shields.io/badge/Android-10%2B-green.svg)
![Kotlin](https://img.shields.io/badge/Kotlin-1.9-purple.svg)

## 🎧 The Problem

Hardware Active Noise Cancellation (ANC) in consumer earbuds has fundamental limitations: it struggles to filter human voices, mid-to-high frequency sounds, and sudden noises. Manufacturers lock firmware improvements, leaving users with no way to enhance ANC quality after purchase.

## 💡 Our Solution

We've built a **phone-native Android app** that runs a real-time AI noise suppression engine as a 24/7 foreground service, augmenting existing earbud ANC without any hardware modifications. Using **RNNoise**—a lightweight deep learning model proven effective for audio noise reduction—the system processes audio through the phone's CPU before sending it to Bluetooth earbuds.

## 🏗️ Technical Architecture

### Audio Pipeline

```
Microphone Input (AudioRecord API)
    ↓
Real-time capture (10ms frames)
    ↓
RNNoise AI Processing (C++ via JNI)
    ↓
Cleaned Audio Output (AudioTrack API)
    ↓
Bluetooth Earbuds + Hardware ANC
```

### Core Technologies

- **Language**: Kotlin + C/C++ (Android NDK)
- **AI Model**: RNNoise (38KB, BSD license, processes frames in <1ms)
- **Service Type**: Android Foreground Service with microphone type
- **Audio APIs**: AudioRecord/AudioTrack for low-latency real-time processing
- **Build System**: Gradle + CMake for native library compilation

## ✨ Key Features

✅ **Universal Compatibility**: Works with any Bluetooth earbuds (AirPods, Sony, Samsung, etc.)  
✅ **Background Operation**: Keeps running with the screen off as a foreground service. After a reboot, Android 14+ blocks starting a microphone foreground service from `BOOT_COMPLETED`; the app then posts a tap-to-start notification instead of auto-starting (see issue #6)  
✅ **Privacy-First**: 100% on-device processing, zero cloud dependency  
✅ **Battery-Optimized**: Runs as a foreground service with no wake lock; long-run battery drain is not yet measured  
✅ **Low Latency**: Design target <50ms on the phone-local path (mic → RNNoise → AudioTrack); Bluetooth output adds its own codec and radio latency, which is not included  
✅ **Lightweight**: 38KB AI model, CPU usage target <10% on a mid-range phone (unmeasured)  

## 🎯 Implementation Highlights

### Foreground Service Design

The app implements a foreground service with `FOREGROUND_SERVICE_MICROPHONE` type, which is required for continuous audio capture on Android 14+. This ensures the service remains active even when the app is backgrounded or the phone enters Doze mode.

### Real-Time Audio Processing

We use Android's `AudioRecord` API to capture microphone audio at 48kHz sample rate, process it in 480-sample frames (10ms windows) through RNNoise, and output via `AudioTrack`. The JNI bridge follows modern NDK best practices for efficient native-Java communication.

### Auto-Start & Persistence

A `BOOT_COMPLETED` broadcast receiver tries to restart the service after a reboot when the user enables "Auto-start on Boot". On Android 14+ the platform forbids starting a `FOREGROUND_SERVICE_MICROPHONE` service from `BOOT_COMPLETED`, so the receiver catches the failure and posts a tap-to-restart notification instead (issue #6). On older versions the start is attempted directly. The service is configured with `START_STICKY` so the OS may restart it if it is killed; Android may still impose background-start restrictions when it does, and vendor battery savers can stop it outright — allow the app to run unrestricted battery if it stops.

## 🎯 Performance Targets (not yet benchmarked)

| Metric | Value |
|--------|-------|
| **Latency** | 35-50ms target, phone-local path only (Bluetooth output not included) |
| **CPU Usage** | 6-10% (Snapdragon 888 equivalent) (target) |
| **Battery Impact** | 5-15% additional drain per hour (target) |
| **Model Size** | 38KB (RNNoise) |
| **Memory Footprint** | <80MB heap |

No published benchmark methodology yet — latency, CPU and battery figures are design targets pending measurement (tracking in issue #18).

## 🎯 Use Cases

- ✅ Denoised ambient listening ("hear the world, minus the noise") through your earbuds — useful in offices, commutes, while studying
- ✅ Improved focus during study/work sessions with ambient noise, heard locally through your earbuds
- ✅ A testbed for on-device real-time AI audio processing (RNNoise, 10ms frames, <1ms inference)

> ⚠️ **Limitation:** Your voice sent to call/meeting apps is NOT processed — Android provides no API for an app to filter the microphone stream other apps receive. See ARCHITECTURE.md.

## 🚀 Installation & Setup

### Prerequisites

- Android 10+ device (API 29)
- Android Studio Hedgehog 2023.1.1+
- Android NDK 25.0+
- Bluetooth earbuds

### Build Steps

```bash
# Clone repository
git clone https://github.com/anubhavaanand/AI_ANC_Phone.git
cd AI_ANC_Phone

# Get RNNoise library (if not already present)
# v0.1.1 is required: v0.2+ removed rnn_data.c, which the CMake build needs
cd app/src/main/cpp
git clone --branch v0.1.1 --depth 1 https://github.com/xiph/rnnoise.git
cd ../../../

# Build in Android Studio
# File → Open → Select project folder
# Build → Make Project
# Run on device
```

### Required Permissions

- `RECORD_AUDIO`: Microphone access
- `BLUETOOTH_CONNECT`: Bluetooth routing (Android 12+)
- `FOREGROUND_SERVICE_MICROPHONE`: Continuous capture (Android 14+)
- `POST_NOTIFICATIONS`: Persistent notification (Android 13+)

## 🛠️ Technical Challenges Solved

1. **Low-Latency Processing**: Target <50ms on the phone-local path (mic → RNNoise → AudioTrack) by keeping frames at 480 samples and processing in native C++ — not measured yet, and Bluetooth output latency is additional
2. **Battery Efficiency**: Runs as a plain foreground service with no wake lock and no polling loop; long-run drain is unmeasured
3. **JNI Integration**: Created efficient float array passing between Kotlin and C++
4. **Service Persistence**: Used foreground service with proper type declaration for Android 14+ compliance

## 🔮 Future Enhancements

- [ ] Adaptive noise suppression based on environment detection
- [ ] Mode presets (Call/Study/Travel) with different suppression strengths
- [ ] Support for additional AI models (DeepFilterNet, NSNet2)
- [ ] Statistics dashboard showing processing metrics
- [ ] Internal audio routing for capturing app audio (Android 10+)

## 📈 Project Status

✅ **MVP Complete** - All core functionality implemented and ready for testing  
⏳ **In Progress** - Device testing and battery optimization  
📅 **Next Milestone** - Google Play Store alpha release  

## 🙏 Acknowledgments

- **RNNoise AI Model**: [Xiph.Org Foundation](https://github.com/xiph/rnnoise)
- **Android Audio Architecture**: Inspired by real-time audio processing research
- **Community Support**: Stack Overflow audio processing community

## 📄 License

MIT License - Open source and free to use

## 📧 Contact & Links

- **GitHub**: [github.com/anubhavaanand/AI_ANC_Phone](https://github.com/anubhavaanand/AI_ANC_Phone)
- **Email**: anubhavanand354@gmail.com

---

**Built for hackathons. Engineered for production. Designed for everyone who wants better audio.** 🎧

*This project demonstrates that software-based AI audio processing can meaningfully enhance consumer earbud ANC quality without hardware modification, making premium audio experiences accessible to everyone with a smartphone.*
