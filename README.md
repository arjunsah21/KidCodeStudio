# 🚀 KidCode Studio

<p align="center">
  <img src="app/src/main/assets/app_logo.svg" width="128" height="128" alt="KidCode Studio Logo" />
</p>

<p align="center">
  <b>A Kid-Friendly, 100% Offline Android Tablet & Laptop Coding Workspace Powered by Local Python 3 Execution!</b>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF.svg" alt="Kotlin" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4.svg" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Python-Chaquopy%2017.2.0-3776AB.svg" alt="Chaquopy" />
  <img src="https://img.shields.io/badge/Target%20SDK-35-green.svg" alt="Target SDK 35" />
  <img src="https://img.shields.io/badge/Privacy-100%25%20Offline-brightgreen.svg" alt="100% Offline" />
  <img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="License" />
</p>

---

## 🌟 Key Features

- 🐍 **Native Offline Python 3 Engine**: Execute Python scripts locally on device using Chaquopy with real-time stdout/stderr capture and interactive console input (`input()`).
- 📂 **VS Code-Style File Explorer**: Complete project file tree management featuring **Drag & Drop** to move files into subfolders or drag out to the Root directory, folder creation, renaming, and deletion.
- 📐 **Resizable Tablet Workspace**: Draggable vertical/horizontal splitters and layout switcher to toggle between **Side-by-Side** and **Stacked Top-Bottom** views.
- ⌨️ **Smart Automatic Python Indentation**: Automatic 4-space indent after block definitions (`def`, `for`, `while`, `if:`, `else:`) and indentation level preservation on Enter.
- 🔍 **Syntax Highlighting & Code Block Folding**: Colorized Python keywords, strings, numbers, comments, and builtins with gutter fold carets (`v` / `>`).
- 📜 **2D Overflow Scrolling**: Smooth 2D horizontal + vertical scrolling across the File Explorer, Code Editor, and Console Output cards.
- 🔒 **100% Kid-Safe & Privacy Compliant**: Zero data collection, no analytics, no external servers, and **NO Internet Permission** requested.

---

## 🛠️ Architecture & Tech Stack

| Component | Technology |
| :--- | :--- |
| **Language** | Kotlin 2.0.21 & Python 3.11 |
| **UI Framework** | Jetpack Compose (Material 3) |
| **Python Execution** | [Chaquopy 17.2.0](https://chaquo.com/chaquopy/) |
| **Android Alignment** | 16 KB Page Size Alignment enabled via Legacy Packaging |
| **Target API** | Android 15 (API Level 35) |
| **Min API** | Android 7.0 (API Level 24) |

---

## 📦 How to Build & Run

### Prerequisites
- **Android Studio 2024.1+** (Java 17/22 JDK)
- Android device or emulator running Android 7.0+

### Build Debug APK
```bash
./gradlew assembleDebug
```
The APK will be generated at: `app/build/outputs/apk/debug/app-debug.apk`

### Build Production Release Bundle (.aab)
```bash
./gradlew bundleRelease
```
The bundle will be generated at: `app/build/outputs/bundle/release/app-release.aab`

---

## 🔒 Privacy & Safety Statement

KidCode Studio is designed from the ground up for children, schools, and coding enthusiasts.
- Requires **zero network access** (`android.permission.INTERNET` is completely omitted).
- Collects **no telemetry, tracking, or personal data**.
- All files and Python scripts are stored locally within `context.filesDir/projects/`.

---

## 📄 License

Distributed under the MIT License. See `LICENSE` for details.
