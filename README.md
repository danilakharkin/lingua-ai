# LINGUA AI - Offline AI Translator

Native offline Android translator optimized for 6 GB RAM devices.

## Features
- **Text Translation:** NLLB-200-distilled-600M (INT8 ONNX) supporting 7 languages: Kazakh (`kk`), Russian (`ru`), English (`en`), French (`fr`), Spanish (`es`), Chinese (`zh`), and Arabic (`ar`, RTL).
- **Voice Translation:** Streaming speech recognition (Vosk + VAD) with two-way conversation mode and offline TTS playback (normal and slow speeds).
- **Camera (OCR & Sign Language):**
  - Text recognition via ML Kit (Latin/Chinese) and PaddleOCR ONNX (Cyrillic/Arabic).
  - Real-time ASL fingerspelling recognition (`A–Z` + space) powered by MediaPipe Hand Landmarker.
- **Model Manager & Memory Optimization:** On-demand model downloads with resume support (`WorkManager`) and dynamic unloading of inactive ML engines (`MemoryManager`).

## Tech Stack
- Kotlin, Jetpack Compose (Material 3), Coroutines & Flow
- Hilt, Room (KSP), DataStore Preferences, WorkManager
- CameraX, ONNX Runtime Mobile, Vosk, MediaPipe Tasks Vision, ML Kit

## Build & Setup
1. Open the project in Android Studio or build via Gradle: `./gradlew :app:assembleDebug`
2. Target ABI: `arm64-v8a`
3. Download required offline models directly from the in-app **Models** tab.
