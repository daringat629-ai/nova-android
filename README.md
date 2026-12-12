# Nova — AI coding agent for Android

A native Android app (Kotlin + Jetpack Compose) — a chat + agent in your pocket.

- **Any model**: Anthropic API, or any OpenAI-compatible endpoint (OpenAI, OpenRouter, Groq, Ollama on your LAN, …). Switch models from the top bar.
- **Agent mode**: the model can list/read/write/edit/search files in a private on-device workspace and fetch web pages, in a multi-step tool loop. Tool calls show up as live, expandable cards.
- **Streaming** answers with Markdown, syntax-highlighted code blocks and one-tap copy.
- **Animated UI**: drifting aurora background, living orb, bouncing thinking dots, animated tool cards, springy send button.
- Chat history, settings and keys are stored only on the device.

## Get the APK (built on GitHub)

1. Push this folder to a GitHub repository (branch `main`).
2. Open the **Actions** tab → *Build APK* → open the latest run → download the **Nova-apk** artifact (`Nova.apk`).
   - Or tag a release (`git tag v1.0.0 && git push --tags`) and the APK is attached to the GitHub Release.
3. Copy `Nova.apk` to the phone and install it (allow "install unknown apps" for your file manager/browser).
4. Open Nova → ☰ → Settings → edit a profile and paste your API key.

## Build locally

Requires JDK 17 and the Android SDK:

```bash
gradle assembleDebug   # APK: app/build/outputs/apk/debug/app-debug.apk
```

## Layout

| Path | What |
|------|------|
| `ai/Llm.kt` | Streaming clients for Anthropic and OpenAI-compatible APIs (SSE, tool calls) |
| `ai/Tools.kt` | Sandboxed workspace tools for the agent |
| `vm/ChatViewModel.kt` | Agent loop, sessions, settings |
| `ui/` | Compose screens: chat, settings, files, markdown renderer, animations |
