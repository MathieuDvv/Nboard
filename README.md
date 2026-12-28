<p align="center"><img src="docs/media/logo.png" width="100" alt="Nboard keyboard icon"></p>
<h1 align="center">Nboard</h1>
<p align="center"><b>An Android keyboard with offline suggestions, image paste and optional AI tools.</b></p>
<p align="center">
  <img alt="Version 1.6.0" src="https://img.shields.io/badge/version-1.6.0-F7BE00?labelColor=111111">
  <img alt="Android 8 or later" src="https://img.shields.io/badge/Android-8.0%2B-444444?labelColor=111111">
  <img alt="AGPL 3.0" src="https://img.shields.io/badge/license-AGPL--3.0-444444?labelColor=111111">
</p>
<p align="center">
  <img src="docs/promo/typing.png" width="30%" alt="French suggestions for the start of année">
  <img src="docs/promo/settings.png" width="30%" alt="Typing languages, quick profiles and keyboard layouts in Settings">
  <img src="docs/promo/ai-settings.png" width="30%" alt="OpenAI connection and Gemini model selection">
</p>
<p align="center">
  <a href="https://github.com/MathieuDvv/Nboard/releases/latest"><b>Latest release</b></a> ·
  <a href="#build-locally"><b>Build locally</b></a> ·
  <a href="#features"><b>Features</b></a> ·
  <a href="#privacy--security"><b>Privacy</b></a>
</p>

## New Year 2027 · 1.6.0

Nboard started as a keyboard for my Nothing Phone. It runs on Android 8 and later. This update fixes letters that swapped or disappeared during fast two-thumb typing. It also adds GIFs and stickers, up to six language profiles, downloadable layouts and dictionaries, inline password suggestions and a clipboard that stays level with the keyboard. See the [changelog](CHANGELOG.md) for the full release notes.

The project remains in maintenance mode. I’ll fix critical bugs. For major new features, please fork the project or read the [contribution guide](CONTRIBUTING.md) first.

## A closer look

### Layouts and dictionaries

<p align="center">
  <img src="docs/promo/layouts.png" width="30%" alt="Built-in and community layouts in one list">
  <img src="docs/promo/languages.png" width="30%" alt="Built-in and downloadable typing languages, with Italian active">
  <img src="docs/promo/typing-settings.png" width="30%" alt="Typing controls for predictions, punctuation and gestures">
</p>

Choose the keys you want and the language you type in independently. Open **Typing** for punctuation and gestures, **Appearance** for fonts and key controls, or **AI tools** to choose a provider.

### Switch language from the space bar

<p align="center">
  <img src="docs/promo/profiles.png" width="32%" alt="Russian, English and French profiles above the space bar">
  <img src="docs/promo/learned-words.png" width="32%" alt="Learned words, each with a Forget button">
</p>

Hold the space bar, slide up to a profile and release. Open **Typing → Learned words** to see what the keyboard remembers and remove it.

### From the clipboard to your note

<p align="center">
  <img src="docs/promo/image-history.png" width="32%" alt="Nboard clipboard with a logo ready to paste">
  <img src="docs/promo/image-paste.png" width="32%" alt="The pasted logo above a French greeting">
</p>

Tap an image in the clipboard to paste it into an editor that accepts images. The example uses a temporary notes app on an Android 15 emulator. The keyboard returns to typing at the same height.

### Find an emoji, GIF or sticker

<p align="center">
  <img src="docs/promo/emoji.png" width="32%" alt="Emoji grid with the emoji, GIF and sticker switch">
  <img src="docs/promo/emoji-search.png" width="32%" alt="Party emoji found by typing fete">
  <img src="docs/promo/stickers.png" width="32%" alt="Animated emoji stickers, with KLIPY as a second source">
</p>

Scroll the grid or search in French or English. Accents are optional, and emoji search works offline. The switch beside the search box opens GIFs and stickers. Stickers start with [Google's animated emoji](https://googlefonts.github.io/noto-emoji-animation/), and [KLIPY](https://klipy.com) adds GIFs and more stickers. Tap one to insert it in an app that accepts images.

## Features

- AZERTY and QWERTY layouts with classic and Gboard variants
- Smart shift behavior (auto-capitalize, one-shot shift, caps lock)
- Smart typing assists (auto-space after sentence punctuation, auto-capitalize after punctuation, return to letters after `number + space`)
- Local autocorrect + prediction (French / English / Both / Disabled) with dictionary + n-gram scoring and on-device learning
- Fast two-thumb typing: every finger is tracked separately, and taps between keys or at the screen edge count
- Long-press variants for letters and punctuation (`!`, `?`, `;`, accents)
- Gboard punctuation row improvements (`','`, `'.'`, and `'`) with adaptive left punctuation key (`/` in URL fields, `@` in email fields)
- Optional number row toggle in settings
- Spacebar cursor swipe
- Configurable key haptics (`Off`, `System`, `Light`, `Medium`, `Strong`) and press animations
- Up to six quick language profiles with custom names and special keys. Hold the space bar to choose one, or use the Language key
- Learned words you can view, forget one by one or clear
- Clipboard history with pin/delete + recent chip for text/images
- Emoji grid with recents first, and offline search in French and English
- 609 animated emoji stickers with offline search, no key needed
- GIFs and more stickers with search, from KLIPY (needs a free key)
- AI tools through ChatGPT, Gemini, Anthropic, or preset/custom OpenAI-compatible providers (Summarize, Fix Grammar, Expand, free prompt with selected-text context support, language preserved by default)
- Contextual action icon based on input field type
- Theme options: `System`, `Light`, `Dark`, `AMOLED Black`
- Font options: `Inter` / `Roboto`
- Configurable side mode keys (AI / Clipboard / Emoji / Language / Apostrophe) on classic layouts
- Language and apostrophe actions for configurable side keys
- Gboard tool key behavior with press-and-hold quick access for AI / Clipboard / Emoji / Language / Apostrophe

## Beta Features

- Swipe Typing *(experimental)*
- Voice recognition (hold send) *(experimental)*
- Word prediction *(experimental)*

These features are currently in beta and may have occasional issues.

## Layouts and typing languages

Open **Settings → Keyboard layouts** for the built-in, community and imported layouts in one list. Tap an installed layout to switch to it. You can also download Arabic, German QWERTZ, Hindi Inscript, Japanese Romaji, Chinese Pinyin or Russian. Tap **Download & use** to install and activate one. AZERTY, QWERTY and Spanish QWERTY with ñ are built in. Pinyin and Romaji are key arrangements without character conversion.

Open **Settings → Typing languages** to choose French, English, both, or **Off** for the current profile. Arabic, German, Italian, Portuguese, Russian and Spanish are in the same list as downloads. Tap a downloaded language to use or remove it. **Quick profiles** can use downloaded languages too. The optional language replaces the profile's built-in dictionary while selected. Swipe recognition and contextual bigrams are for the built-in languages.

Downloads come from pinned GitHub revisions and are checked with SHA-256. No typed text is sent to download a pack. The optional frequency lists come from [Hermit Dave’s FrequencyWords](https://github.com/hermitdave/FrequencyWords/tree/525f9b560de45753a5ea01069454e72e9aa541c6/content/2018), based on OpenSubtitles 2018 and licensed under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). Files are stored unchanged. The keyboard indexes up to 12,000 common words in memory. Emoji names come from Unicode CLDR under the [Unicode License v3](app/src/main/assets/UNICODE-LICENSE.txt).

## Layout Pack Import (XML)

Nboard now supports importing custom keyboard layout packs from a local XML file in settings:

- Open **Settings** and tap **Import layout pack**
- Select an XML file from storage

Expected XML shape:

```xml
<layout-pack id="community.qwerty.classic" name="Community QWERTY" bottomStyle="classic" qwertyLike="true">
  <row1>q w e r t y u i o p</row1>
  <row2>a s d f g h j k l</row2>
  <row3>z x c v b n m , '</row3>
  <variants>
    <key value="a">á à â ä</key>
    <key value="e">é è ê ë</key>
    <key value="'">’ ` ´</key>
  </variants>
</layout-pack>
```

- `bottomStyle`: `classic` or `gboard`
- `qwertyLike`: `true` or `false` (controls row shaping behavior)
- `variants` (optional): custom long-press options per key
- Variant format: `<key value="base">option1 option2 ...</key>`

Reference file: [`Community Layouts/layout_template.xml`](Community Layouts/layout_template.xml)

In the `Community Layouts/` folder, you will also find layouts contributed by the community (e.g., Arabic, German), as well as AI-generated layouts provided as examples (e.g., Hindi Inscript, Pinyin QWERTY).

## How Autocorrect and Prediction Work

### Autocorrect (local, on-device)

- Nboard loads French and English frequency dictionaries from local assets.
- When a typed word is unknown, it generates close candidates (1 edit away): deletion, swap, replacement, insertion.
- It ranks candidates by frequency first, then keeps the closest/shortest match.
- In bilingual mode, the previous word gives a lightweight language hint (French or English) to prioritize suggestions.
- A trie + in-memory cache are used to keep lookup speed fast while typing.

### Word prediction (local, on-device)

- Nboard uses unigram frequencies (single-word popularity) and bigram frequencies (next-word pairs).
- If there is a previous word, bigram candidates are preferred.
- If there is no strong previous-word match, it falls back to top unigram matches.
- In bilingual mode, French and English candidates are merged with simple frequency-based ranking.
- The prediction bar returns up to 3 suggestions.

## Language Support and APK Size

The APK includes **French** and **English**. Optional typing packs work offline after installation.

- **French** is first-class because I am French, the app is used by French users, and it supports **AZERTY** workflows.
- **English** is included because it is the most widely used language and improves everyday compatibility.

The app is bigger now mainly because of new local dictionary assets used by autocorrect and prediction:

- `app/src/main/assets/dictionaries/english_50k.txt`
- `app/src/main/assets/dictionaries/french_50k.txt`
- `app/src/main/assets/dictionaries/english_bigrams.txt`
- `app/src/main/assets/dictionaries/french_bigrams.txt`

These files increase APK size, but they keep correction/prediction fast and on-device (no network call required for core typing intelligence).

## Support Development

If you want to support Nboard development:

[![ko-fi](https://ko-fi.com/img/githubbutton_sm.svg)](https://ko-fi.com/dotslimy)

## Install APK (GitHub Releases)

1. Open [Releases](https://github.com/MathieuDvv/Nboard/releases).
2. Download the latest assets (`.apk` + source `.zip`).
3. Install on device:

```bash
adb install -r path/to/NBoard-v1.6.0-release.apk
```

4. On Android, enable **Nboard** in keyboard settings.
5. Select **Nboard** as your current keyboard.

Minimum Android version: **Android 8.0 (API 26)**.

## Build Locally

### Requirements

- Android SDK 36, Build Tools 35.0.0 and JDK 17 or 21
- `adb` available in PATH
- Android 8.0+ target device/emulator (API 26+)

### Build

```bash
./gradlew assembleDebug
```

APK output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Install debug APK:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Project Structure

- `app/src/main/java/com/nboard/ime/NboardImeService.kt` — IME lifecycle + composition root
- `app/src/main/java/com/nboard/ime/NboardImeTextInput.kt` — key commit/delete pipeline, shift logic, smart typing integration
- `app/src/main/java/com/nboard/ime/NboardImeAutoCorrection.kt` — dictionary/variant correction flow
- `app/src/main/java/com/nboard/ime/NboardImeEmojiPrediction.kt` — emoji + prediction row rendering
- `app/src/main/java/com/nboard/ime/Klipy.kt`, `AnimatedEmoji.kt` and `NboardImeMedia.kt` — GIF and sticker requests, grid and insertion
- `app/src/main/java/com/nboard/ime/NboardImeBottomModes.kt` — bottom mode state and UI transitions
- `app/src/main/java/com/nboard/ime/NboardImeVoice.kt` — voice capture and transcript commit flow
- `app/src/main/java/com/nboard/ime/NboardImeClipboard.kt` — clipboard UI/history interactions
- `app/src/main/java/com/nboard/ime/AutoCorrect.kt` and `app/src/main/java/com/nboard/ime/BigramPredictor.kt` — local typing intelligence engines
- `app/src/main/java/com/nboard/ime/MainActivity.kt` — settings app
- `app/src/main/java/com/nboard/ime/OnboardingActivity.kt` — onboarding flow

## Developer Guide

Architecture and contributor onboarding are documented in [`DEVELOPER_GUIDE.md`](DEVELOPER_GUIDE.md).

## AI Provider Setup (Optional)

Open **Settings → AI tools**. Tap **Connect with OpenAI**, then **Continue with ChatGPT** to authorize an eligible ChatGPT account in your browser. Return to Nboard to select a model or manage the connection. ChatGPT uses the [open-source sign-in flow](https://developers.openai.com/siwc/token-sharing-open-source/sign-in) and the [Responses API](https://developers.openai.com/siwc/token-sharing-open-source/models-and-inference). It does not require an API key.

For API-key access, choose Gemini, Anthropic or OpenAI-compatible under **Provider**. Tap a model pill to select it. The checkmark follows your selection.

For Gemini, choose a supported model and paste your Gemini API key in the app. Local builds may also provide a fallback key:

1. Copy `local.properties.example` to `local.properties`
2. Add your Gemini key:

```properties
GEMINI_API_KEY=YOUR_API_KEY_HERE
```

You can also set/update the key directly from the app settings.

For Anthropic, choose a Claude model and paste an Anthropic API key.

For an OpenAI-compatible provider:

- choose an endpoint preset for OpenAI, DeepSeek, Kimi, Groq, or OpenRouter;
- optionally adjust the preset model identifier;
- paste the API key issued by that service.

Choose `Custom` to enter a different HTTPS base URL and model identifier.

OpenAI-compatible API-key providers receive requests at `<base URL>/chat/completions`.

## GIF and Sticker Setup (Optional)

Animated emoji stickers work without setup. GIFs and the second sticker source come from KLIPY, which is free and needs a key:

1. Create a key in the [KLIPY Partner Panel](https://partner.klipy.com).
2. Paste it in **Settings → Typing → KLIPY key**, or add `KLIPY_API_KEY` to `local.properties` to include it in your own build.

A new key is in testing mode, limited to 100 requests an hour. Request production access in the panel to lift the limit. A key included in an APK can be extracted from it. Animated previews need Android 9 or later. Older versions show a still image.

## Privacy & Security

- Animated emoji images load from Google Fonts when you open the sticker tab. Google receives your IP address and which images load, not your search. The images are cached on the device.
- Nothing is sent to KLIPY until you open the GIF tab or choose KLIPY under stickers. An open search carries over when you switch. KLIPY then receives your searches, IP address, language and region. Nboard sends no user identifier. Both tabs are hidden in password fields and fields that ask keyboards not to learn. An inserted file is kept briefly in the app's cache so the other app can read it.
- Learned words stay on the device. Remove them in **Settings → Typing → Learned words**.
- ChatGPT credentials are encrypted with an Android Keystore key. Sign out from **Manage OpenAI connection**.
- AI features require internet access and send prompt text to the provider selected in settings.
- Text history stays local. Clips marked sensitive by Android are skipped. The clipboard panel holds up to four cached images of up to 16 MiB each. Removing an image deletes the cached copy. Restarting the keyboard service clears the image cache.
- Android 11+ password managers can display inline suggestions in compatible apps. Enable your autofill provider in Android settings. Password fields skip word prediction, typing corrections and learning.
- No telemetry or usage tracking is implemented.
- Nboard is open source, so behavior is fully auditable.

## Contributing & Feedback

- Contribution guidelines: [`CONTRIBUTING.md`](CONTRIBUTING.md)
- For bug fixes and feature PRs, read the scope and acceptance rules before starting work.
- Bug reports: [GitHub Issues](https://github.com/MathieuDvv/Nboard/issues)
- Feedback from real typing usage is very useful and helps prioritize improvements.

## Troubleshooting

- **Keyboard doesn't appear**
  - Open Android settings.
  - Go to keyboard/input method settings.
  - Enable **Nboard** and set it as active keyboard.
  - Re-open the target app input field.
- **AI features not working**
  - Confirm internet connection is available.
  - Verify the selected provider, model, URL, and API key.
  - Check the provider's quota or billing limits.
- **Swipe typing not working**
  - Swipe Typing is still beta.
  - Make sure it is enabled in settings.
  - Update to the latest release and retry.
- **App crashes**
  - Please report with steps and device info in [GitHub Issues](https://github.com/MathieuDvv/Nboard/issues).

## Notes

- Behavior depends on host app editor support.
- Image paste support depends on target input accepting rich content.
- Design is heavily inspired by Nothing and its aesthetic.

## Credits

Animated emoji stickers are [Noto animated emoji](https://googlefonts.github.io/noto-emoji-animation/) by Google, licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).

Settings use Inter and [Instrument Serif](app/src/main/assets/InstrumentSerif-OFL.txt), with design details from [dot.md](https://mathieudvv.github.io/dotmd/).

## License

Licensed under **AGPL-3.0** — see [`LICENSE`](LICENSE).

Free for personal use. For commercial licensing inquiries, contact: `dotslimy@proton.me`.
