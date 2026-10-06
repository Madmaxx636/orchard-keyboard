# Orchard Keyboard

An Android keyboard modelled on the iPhone keyboard: custom-drawn keys, key pop-ups, long-press accents,
flick-down numbers and symbols, emoji panel, auto-correction with undo, smart punctuation, one-handed mode,
space-bar trackpad and light/dark themes.

Build: `./gradlew assembleDebug` (needs an Android SDK with platform 34; set `sdk.dir` in `local.properties`).

## Word list
`app/src/main/assets/words.txt` is the 20,000 most common English words in frequency order, taken from the
[google-10000-english](https://github.com/first20hours/google-10000-english) project (`20k.txt`). It drives the suggestion bar.
