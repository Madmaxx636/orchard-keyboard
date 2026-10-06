# Orchard Keyboard

An Android keyboard modelled on the iPhone keyboard: custom-drawn keys, key pop-ups, long-press accents,
flick-down numbers and symbols, emoji panel, auto-correction with undo, smart punctuation, one-handed mode,
space-bar trackpad and light/dark themes.

Build: `./gradlew assembleDebug` (needs an Android SDK with platform 34; set `sdk.dir` in `local.properties`).

## Word list
`app/src/main/assets/words.txt` is the 20,000 most common English words in frequency order, taken from the
[google-10000-english](https://github.com/first20hours/google-10000-english) project (`20k.txt`). It drives the suggestion bar.

## Learning
The keyboard learns the words you type and which word usually follows which (`Learner.kt`). Learned words rank first in
completions and drive next-word prediction. It is skipped in password, email and URL fields and in fields that turn
suggestions off. Data lives in `files/learned.txt` in the app's private storage and is excluded from backups. Turn it
off, or delete it, from the app's settings ("Learn from what I type" / "Forget learned words").
