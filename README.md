# LINGUA AI - Offline AI Translator & Language Learning App

**LINGUA AI** is a privacy-first, 100% offline Android application for **real-time translation and interactive language learning** across **Kazakh (`kk`)** and the **6 official UN languages** (`ru`, `en`, `fr`, `es`, `zh`, `ar`, including full RTL support).

Engineered to run smoothly on **6 GB RAM** smartphones, it combines on-device neural translation, speech recognition, and hybrid camera OCR with a complete AI-powered learning suite—no internet connection, cloud APIs, or subscriptions required once models are downloaded.

## Core Capabilities

### 1. Offline AI Translation
- **Text Translation**: Neural offline translation (NLLB via ONNX Runtime) with word-by-word breakdown and dual-speed TTS playback (`1.0x` normal / `0.65x` slow for learning).
- **Voice Translator**: Real-time offline speech-to-speech pipeline powered by Vosk ASR and Android TTS with animated microphone energy feedback.
- **Hybrid Camera OCR**: Two-stage CameraX pipeline combining **ML Kit** line detection with **PaddleOCR** recognition (`paddle_ocr_multi` for Cyrillic + Latin and `paddle_ocr_arabic` for Arabic), filtering low-confidence noise for clean mixed-script reading.

### 2. Interactive Language Learning («Learn» Module)
- **Thematic Curriculum (`A1–C2`)**: Structured lessons across all 6 CEFR proficiency levels with interactive quizzes, audio playback, and one-tap saving to the personal dictionary.
- **Personal Dictionary & SM-2**: Built-in word bank with offline NLLB auto-translation and **SM-2 spaced repetition** scheduling.
- **AI Coach**:
  - **Pronunciation Check**: Offline Vosk speech recognition paired with word-level Levenshtein alignment (`CORRECT`, `CLOSE`, `MISSING`, `EXTRA`) and error feedback.
  - **Adaptive Exercises**: Dynamically prioritizes personal dictionary words with past mistakes or due SM-2 reviews.
  - **Roleplay Dialogues**: Multi-turn conversational scenarios (`A1–C1`) with instant line translation, quick-reply options, and voice input.
- **Progress Tracking**: Daily quests and unlockable achievements stored locally in Room.

### 3. Localization, UI & 6 GB RAM Optimization
- **Full 7-Language UI**: Instant in-app language switching (`Қазақша`, `Русский`, `English`, `Français`, `Español`, `中文`, `العربية`) with automatic RTL layout mirroring for Arabic.
- **Emerald Material 3 Design**: Custom light/dark theme, adaptive launcher icon, and smooth Compose transitions.
- **6 GB RAM Memory Management**: `MemoryManager` coordinates active ML engines by app mode to avoid OOM crashes; models are downloaded on demand via `ModelsManager` and WorkManager.

## Supported Languages

| Code | Language | Translation | Voice (Vosk) | Camera OCR | UI & RTL |
| :--- | :--- | :---: | :---: | :---: | :---: |
| `kk` | Kazakh (Қазақша) | Yes | Yes | Cyrillic + Latin | Yes |
| `ru` | Russian (Русский) | Yes | Yes | Cyrillic + Latin | Yes |
| `en` | English | Yes | Yes | Latin | Yes |
| `fr` | French (Français) | Yes | Yes | Latin | Yes |
| `es` | Spanish (Español) | Yes | Yes | Latin | Yes |
| `zh` | Chinese (中文) | Yes | Yes | CJK + Latin | Yes |
| `ar` | Arabic (العربية) | Yes | Yes | Arabic | Yes (RTL) |

## Tech Stack

- **UI & Architecture**: Kotlin, Jetpack Compose (Material 3), Clean Architecture + MVVM, Hilt DI
- **Local Persistence**: Room (KSP, v2 with schema migration), Jetpack DataStore, WorkManager
- **On-Device ML & Vision**: ONNX Runtime Mobile, Vosk Speech Recognition, ML Kit Text Recognition, PaddleOCR ONNX, MediaPipe, CameraX

## Project Structure

```text
app/src/main/java/com/lingua/ai/
├── data/          # Room database, DAOs, DataStore settings, WorkManager downloaders
├── domain/        # Language models, CEFR curriculum, dialogue scenarios
├── ml/            # ONNX translation, hybrid Camera OCR, Vosk, PronunciationEvaluator, AdaptiveExerciseEngine, MemoryManager
└── ui/            # Material 3 theme, 7-language localization (AppStrings/LearnStrings), screens, ViewModels
```

## Getting Started

1. Clone the repository:
   ```bash
   git clone [https://github.com/mozaika228/lingua-ai.git](https://github.com/mozaika228/lingua-ai.git)
   ```
2. Open the project in **Android Studio** (JDK 17 required).
3. Sync Gradle and build the debug APK:
   ```bash
   ./gradlew :app:assembleDebug
   ```
4. Install on an Android device (6 GB RAM or higher recommended) and download the desired language/OCR packs inside the **Models** tab.

## License

This project's application source code is licensed under the [MIT License](LICENSE). Third-party ML model weights downloaded at runtime remain subject to their respective upstream licenses.
