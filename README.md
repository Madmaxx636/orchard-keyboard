# Orchard Keyboard

An Android keyboard modelled on the iPhone keyboard: custom-drawn keys, key pop-ups, long-press accents,
flick-down numbers and symbols, emoji panel, auto-correction with undo, smart punctuation, one-handed mode,
space-bar trackpad and light/dark themes.

Build (needs an Android SDK with platform 34; set `sdk.dir` in `local.properties`):

- `./gradlew assembleOfflineDebug` - **Offline edition**: only the word lists bundled in the app.
- `./gradlew assembleGoogleDebug` - **Google edition**: the same, plus it asks Android's system spell checker about each word
  (`Speller.kt` in `src/google`). Which checker that is depends on the phone's setting
  (Settings > System > Languages > Spell checker); neither edition requests the INTERNET permission.

The editions have different application ids, so both can be installed side by side.

## Word list
`app/src/main/assets/words.txt` is the 20,000 most common English words in frequency order, taken from the
[google-10000-english](https://github.com/first20hours/google-10000-english) project (`20k.txt`). It drives the suggestion bar.

## Learning
The keyboard learns the words you type and which word usually follows which (`Learner.kt`). Learned words rank first in
completions and drive next-word prediction. It is skipped in password, email and URL fields and in fields that turn
suggestions off. Data lives in `files/learned.txt` in the app's private storage and is excluded from backups. Turn it
off, or delete it, from the app's settings ("Learn from what I type" / "Forget learned words").

## Spelling correction
`Spelling.kt` fixes words that are one edit away from a common word (same first letter, most frequent candidate wins).
It only touches words of 5+ letters that are not in `app/src/main/assets/dictionary.txt` and not learned by the user, and it
leaves capitalised mid-sentence words (names) and ALL-CAPS words alone. Backspace right after a correction undoes it and the
word is left alone for the rest of the session.

`dictionary.txt` is the lowercase words of Debian's `wamerican` package (`/usr/share/dict/american-english`), built from the
[SCOWL](http://wordlist.aspell.net/) word lists. It is used only to decide what counts as a real word.
