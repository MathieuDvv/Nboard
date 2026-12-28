# Nboard · New Year update

## [1.6.0] New Year 2027

### Settings and AI
- Keep the rounded settings groups and show quick profiles under their label. Open Typing, Appearance or AI tools for detailed controls.
- Choose built-in, community and imported layouts from one list, and typing languages from another. Each row shows whether it is active, installed or available to download.
- Keep up to six quick profiles instead of two. Each can use a downloaded language.
- View the words Nboard learned from your typing. Forget one, or clear them all.
- Links and pages use right-facing chevrons.
- Connect with OpenAI through browser sign-in. Choose a provider and use checked model pills for Gemini, Claude and DeepSeek.

### Typing
- Download and activate six community layouts in Settings. Spanish QWERTY includes ñ.
- Select an offline dictionary per profile. Arabic, German, Italian, Portuguese, Russian and Spanish join the built-in English and French options.
- Hold the space bar and slide up to choose a profile. Swiping sideways still moves the cursor.
- A compact frequency model suggests completions and ranks one-edit repairs, including transposed letters.
- Overlapping taps no longer feed two different fingers into one swipe. Correction skips selections and the middle of a word.

### Keyboard and clipboard
- Keep the same overall keyboard height during clipboard, emoji, search, number and AI mode changes. The clipboard now scrolls.
- Browse emoji in a scrolling grid with recents first. Search by French or English name, offline and with or without accents.
- Send 609 animated emoji from Google as stickers, with no key. Search them offline in French or English.
- Browse and search GIFs and more stickers from KLIPY with a free key. The GIF and sticker tabs are hidden in private and password fields.
- Show the keyboard's messages inside the keyboard. Android 13 and later hid them when notifications were off.
- Fix emoji search, which hid the keys and could type into the app instead of the search box.
- Preview and paste up to four recent images in compatible editors. Sensitive clips are excluded.
- Show inline password-manager suggestions on Android 11+ and exclude password fields from word learning.
- Fix the Android 9 settings crash caused by loading a text-color selector as a drawable.

### Platform
- Target Android 16 (API 36), retain Android 8 (API 26) support and update Gradle, Kotlin and AndroidX.
- Add Gemini 3.8 Flash, Claude Sonnet 5.6, Haiku 5.5 and Opus 5.6 while keeping previously saved choices.
- Use the Gemini API key header and the OpenAI completion-token parameter for OpenAI requests. Compatible providers retain their existing token parameter where appropriate.
