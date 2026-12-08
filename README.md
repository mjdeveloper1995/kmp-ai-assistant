<div align="center">

# ✨ Saathi

**A pocket AI assistant for Android, iOS and Desktop from one Kotlin codebase. Streaming chat with Claude, Gemini or any OpenAI-compatible model (including Ollama on your laptop), with your own key kept safely on your device.**

[![CI](https://github.com/mjdeveloper1995/kmp-ai-assistant/actions/workflows/ci.yml/badge.svg)](https://github.com/mjdeveloper1995/kmp-ai-assistant/actions/workflows/ci.yml)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![Compose Multiplatform](https://img.shields.io/badge/Compose%20Multiplatform-1.13-4285F4?logo=jetpackcompose&logoColor=white)
![Platforms](https://img.shields.io/badge/platforms-Android%20·%20iOS%20·%20Desktop-3DDC84)
![License](https://img.shields.io/badge/license-MIT-7c3aed)

</div>

<p align="center">
  <img src="docs/screenshots/showcase.png" alt="Saathi screens: streaming answer with code, smart action summary, saved chats, dark mode and provider settings" width="100%"/>
</p>

*Saathi* means "companion" in Hindi. Open the app and it works straight away in **demo mode**, no key needed. Add your own Claude or Gemini key, or point it at a model running on your laptop, and it becomes a real assistant. There is no Saathi server: messages go straight from your device to the provider you pick, and your chats never leave the device.

## ✨ Features

| | Feature |
| :---: | --- |
| ⚡ | **Streaming answers** token by token over Server-Sent Events, with a live cursor, a Stop button and Regenerate |
| 🔀 | **Three kinds of providers**: Claude (Anthropic Messages API), Gemini (`streamGenerateContent`) and anything that speaks `/chat/completions`: Ollama, LM Studio, OpenRouter, Groq, OpenAI |
| 🪄 | **Smart actions**: one tap to Summarize, Translate to Hindi, Fix grammar, Make it professional, Explain code or Draft a reply. The chat shows what you typed, not the long prompt |
| 🧾 | **Markdown that looks right**: headings, lists, quotes, links, inline code and code blocks with syntax colours and a copy button. Half-written Markdown renders cleanly while it streams |
| 💾 | **Saved chats** in Room (KMP) with auto titles, previews, rename and delete. An answer cut off by closing the app is marked *Stopped*, not lost |
| 🔐 | **Your key, your device**: Android Keystore (AES-256-GCM), iOS Keychain, or an owner-only file on desktop. Keys are never in the settings file, the database, logs or backups |
| 🩺 | **Test connection** button and friendly errors: wrong key, rate limit (with retry time), unknown model, offline, refusals and length limits each get a clear message |
| 🖥️ | **Adaptive layout**: list → chat on phones; chat list + chat side by side on tablets and desktop. Enter sends on desktop, Shift+Enter for a new line |
| 📤 | **Share to Saathi** from any Android app: shared text opens a new chat, ready to summarize or translate |
| 🌗 | Light, dark or system theme, editable system prompt ("personality") |

## 📱 Screens

| New chat | Streaming | Smart action | Chats | Settings | Dark | Error |
| :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/06_new_chat.png" width="120"/> | <img src="docs/screenshots/02_streaming.png" width="120"/> | <img src="docs/screenshots/03_smart_action.png" width="120"/> | <img src="docs/screenshots/04_chat_list.png" width="120"/> | <img src="docs/screenshots/05_settings.png" width="120"/> | <img src="docs/screenshots/07_chat_dark.png" width="120"/> | <img src="docs/screenshots/09_error.png" width="120"/> |

**Desktop** (rendered by an end-to-end test that drives the real app):

<p align="center"><img src="docs/screenshots/10_desktop.png" width="85%" alt="Saathi on desktop: chat list on the left, a chat on the right"/></p>

<details>
<summary>▶️ Quick tour (GIF)</summary>
<p align="center"><img src="docs/screenshots/demo.gif" width="300"/></p>
</details>

Phone screenshots are rendered from the real shared composables with [Roborazzi](https://github.com/takahirom/roborazzi) on the JVM (`./gradlew :androidApp:recordRoborazziDebug`), so they always match the code.

## 🏗️ Architecture

All logic and UI live in Kotlin Multiplatform modules. The platform apps are thin shells.

```mermaid
graph TD
    android[":androidApp<br/>Activity · share intent"]
    desktop[":desktopApp<br/>Compose for Desktop window"]
    ios["iosApp (SwiftUI)<br/>hosts ComposeUIViewController"]
    shared[":shared<br/>Compose UI · ViewModels · Navigation · Koin · Markdown"]
    data[":core:data<br/>Room KMP · DataStore · Keystore / Keychain / file secrets"]
    ai[":core:ai<br/>Ktor · SSE parser · Claude · Gemini · OpenAI-compatible · Demo"]

    android --> shared
    desktop --> shared
    ios --> shared
    shared --> data
    data --> ai
```

**How a message flows:** `ChatViewModel` saves your message in Room, inserts an empty assistant message, and collects `ChatProvider.stream()`. Each provider POSTs with Ktor, reads the response line by line through a small `SseParser`, and turns provider events into `Delta` / `Done(reason)`. Text is shown live from memory and written to Room once when the answer ends, stops or fails, so the database isn't hit on every token.

| Layer | What's inside |
| --- | --- |
| **UI** | Compose Multiplatform 1.13 + Material 3. Stateless `XxxScreen(state, actions)` plus a thin route that wires the Koin ViewModel. Type-safe Navigation on phones, a two-pane layout from 840 dp. |
| **State** | `StateFlow` + `combine` / `flatMapLatest`, `stateIn(WhileSubscribed)`, cancellation-safe streaming (`NonCancellable` save on Stop). |
| **AI** | Ktor 3 with OkHttp (Android, Desktop) and Darwin (iOS). Hand-built JSON with kotlinx.serialization. Typed `AiError`s from HTTP codes and mid-stream error events. Claude requests use API version `2026-10-21` and server-side refusal fallbacks on models that support them. |
| **Data** | Room KMP with the bundled SQLite driver (same SQLite on every platform), foreign keys with cascade delete, exported schema. DataStore Preferences for settings. |
| **Secrets** | `SecretStore` interface with three real implementations: `KeystoreSecretStore` (Android), `KeychainSecretStore` (iOS, Security framework via cinterop), `FileSecretStore` (desktop, `chmod 600`). Android backups are disabled for app data. |
| **Build** | Version catalog, a convention plugin for the KMP targets, AGP 9 with the new `com.android.kotlin.multiplatform.library` plugin, R8 for release. |

## 🧪 Tests

70 tests run on every push by GitHub Actions, plus the common tests again on the iOS simulator:

- **Providers** (Ktor `MockEngine`): SSE parsing edge cases, request headers and bodies for each API, thinking/thought parts skipped, refusals and length limits, 401/404/429/400 mapping, `Retry-After`, mid-stream errors, offline
- **Data** (in-memory Room + real DataStore): ordering and previews, cascade delete, recovering interrupted streams, keys never written to the settings file, owner-only desktop secret file
- **ViewModels** (fakes): streaming, stop, retry after an error, smart actions, history sent to the model, "needs a key" banner, test connection
- **Markdown and dates**: blocks, inline styles, unclosed code fences, relative times
- **Screenshots** (Roborazzi on Robolectric): every phone screen in light and dark
- **Desktop end to end**: real Koin graph, Room, DataStore and demo provider, driven through the UI

```bash
./gradlew desktopTest :desktopApp:test :androidApp:testDebugUnitTest   # JVM + Android
./gradlew iosSimulatorArm64Test                                         # on a Mac
```

## 🚀 Getting started

Requirements: JDK 17+, Android Studio (latest) for Android, Xcode 16+ on a Mac for iOS.

```bash
git clone https://github.com/mjdeveloper1995/kmp-ai-assistant.git
cd kmp-ai-assistant

./gradlew :androidApp:installDebug   # Android
./gradlew :desktopApp:run            # Desktop (macOS, Windows, Linux)
```

**iOS:** the Xcode project is generated with [XcodeGen](https://github.com/yonaskolb/XcodeGen):

```bash
brew install xcodegen
cd iosApp && xcodegen && open Saathi.xcodeproj
```

**Add a model** in Settings (or stay in demo mode):

| Provider | What to enter |
| --- | --- |
| Claude | A key from [platform.claude.com](https://platform.claude.com). Default model `claude-opus-5-5` |
| Gemini | A key from [aistudio.google.com](https://aistudio.google.com). Default model `gemini-3.8-flash` |
| Ollama (free, local) | `ollama pull llama3.2`, then base URL `http://localhost:11434/v1` (desktop) or `http://10.0.2.2:11434/v1` (Android emulator). No key |
| OpenRouter / Groq / OpenAI | Their base URL, your key and a model name |

No key or secret is needed to build, and none is ever committed.

## 🧰 Tech stack

Kotlin 2.4 · Compose Multiplatform 1.13 · Material 3 · Navigation Compose · Lifecycle ViewModel (KMP) · Ktor 3 · kotlinx.serialization · Coroutines & Flow · Room KMP · SQLite bundled · DataStore · Koin 4 · kotlinx-datetime · Android Keystore · iOS Keychain · AGP 9 · JUnit · Ktor MockEngine · Turbine · Robolectric · Roborazzi · Compose UI Test · GitHub Actions (Linux + macOS)

## 👋 Need AI features in your app?

I'm **Mayur Jain**, a Senior Mobile Developer with 10+ years of building Android (Kotlin, Java) and Flutter apps that real people use every day. I add AI features to apps too: chat assistants, smart search, summaries, Claude and Gemini integration.

- 🌐 [mayur-bio.web.app](https://mayur-bio.web.app)
- 💼 [LinkedIn](https://www.linkedin.com/in/mayurjain-mobile)
- ✉️ mjdeveloper.ind@gmail.com

Also see: [Repo Radar](https://github.com/mjdeveloper1995/android-repo-radar) (GitHub release alerts, Paging 3 + WorkManager), [Pocket Ledger](https://github.com/mjdeveloper1995/android-expense-tracker) (offline-first expense tracker) and [Flutter Realtime Chat](https://github.com/mjdeveloper1995/flutter-realtime-chat).

## 📄 License

[MIT](LICENSE)
