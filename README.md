# Orchard Keyboard

An Android keyboard modelled on the iPhone keyboard: custom-drawn keys, key pop-ups, long-press accents,
flick-down numbers and symbols, emoji panel, auto-correction with undo, smart punctuation, one-handed mode,
space-bar trackpad and light/dark themes.

Build (needs an Android SDK with platform 34; set `sdk.dir` in `local.properties`):

- `./gradlew assembleOfflineDebug` - **Offline edition**: spelling uses the word lists bundled in the app. The
  "Also ask the system spell checker" switch exists here too but is **off by default**; while it is off the keyboard never
  opens a session with that checker.
- `./gradlew assembleGoogleDebug` - **Google edition**: the same code, with that switch **on by default**.

With the switch on, each word you type is also given to Android's system spell checker (`Speller.kt`). Which checker that is depends
on the phone's setting (Settings > System > Languages > Spell checker); it is a separate app and handles words its own way.
Neither edition requests the INTERNET permission.

### Release builds
`./gradlew assembleOfflineRelease assembleGoogleRelease` produces signed, shrunk APKs in `app/build/outputs/apk/*/release/`.
Signing reads a private key from `~/.orchard-keystore/keystore.properties` (or the file named by `ORCHARD_KEYSTORE_PROPERTIES`);
the key and its password are never in the repository, and without them the release APKs come out unsigned.
**Back up `~/.orchard-keystore/`: an installed app can only be updated by an APK signed with the same key.**
To try a release build beside an installed one, add `-PtestIdSuffix=.rc` so it installs as a separate app.
A release APK cannot replace a debug-signed install of the same app, so uninstall the debug one first (this clears its settings).

The editions have different application ids, so both can be installed side by side.

## Word lists
Third-party data and licenses: see [NOTICE.md](NOTICE.md). Built from several sources by a one-off script (not shipped; the results are the two files in `app/src/main/assets/`):

- `words_alpha.txt` from [dwyl/english-words](https://github.com/dwyl/english-words) (Unlicense / public domain), about 370,000 words.
- Debian's `wamerican` and `wbritish` lists (`/usr/share/dict`), built from [SCOWL](http://wordlist.aspell.net/).
- The word *ranking* (not the counts) from Peter Norvig's [`count_1w.txt`](https://norvig.com/ngrams/), derived from the Google Web
  Trillion Word Corpus. Norvig's page licenses his code under MIT; it does not state a separate license for the data files, so
  check before redistributing this app.

What the app ships:

- `names.txt`: about 53,000 first names, common surnames, cities and countries (US Census 1990 and GeoNames, see NOTICE.md). They are never
  flagged as typos, and complete only when a word is started with a capital letter. Built by `tools/build_words.py`.
- `casing.txt`: about 330 words with fixed capitals (brands, acronyms, days, months, languages, countries, big cities), written by hand. `Casing.kt`
  rewrites a lowercase word to its proper form when you press space (and names in `names.txt` that are not ordinary words get a capital).
  Words that are also everyday words are left out on purpose. Backspace right after the fix undoes it.
- `words.txt`: about 97,500 real words, most frequent first. Drives completions; the commonest 50,000 also rank typo fixes.
  Only words that appear in the real-word lists are included, which keeps the web corpus's spam and junk out of suggestions.
  Suggestions are not otherwise filtered for offensive words.
- `misspellings.txt`: about 4,250 known misspellings and their usual fixes, from Wikipedia's list of common misspellings (CC BY-SA 4.0).
  Entries whose "misspelling" is a real word are removed. Used after the hand-written table.
- `bigrams.txt`: for about 15,000 common words, the 8 words that most often follow them. Drives next-word prediction when the bar is
  empty, orders completions, and helps pick between spelling fixes.
- `dictionary.txt`: about 375,000 words, sorted, used only to decide what counts as a real word. It also includes about 2,600
  frequent web words that are not in the real-word lists (brands, slang), so they are not "corrected". Frequent web
  misspellings ("definately") are deliberately left out so they can be corrected. Loaded as one byte array and binary-searched
  (`WordLists.kt`), tested in `WordListsTest`.

## Learning
The keyboard learns the words you type and which word usually follows which (`Learner.kt`). Learned words rank first in
completions and drive next-word prediction. It is skipped in password, email and URL fields and in fields that turn
suggestions off. Data lives in `files/learned.txt` in the app's private storage and is excluded from backups. Turn it
off, or delete it, from the app's settings ("Learn from what I type" / "Forget learned words").

## Spelling correction
Common misspellings (`accomodate`, `definately`, ...) are fixed from a hand-written table in `AutoCorrect.kt` before anything else, because
the loose word lists themselves contain some of them. Everything below handles the rest.

`Spelling.kt` fixes words that are one edit away from a common word, or two edits for words of 7+ letters (same first letter;
fewest edits wins, a second edit costing as much as a word 16 times rarer). Completions fall back to the full dictionary, so rare
words that are not in the frequency list still complete.
It only touches words of 5+ letters that are not in the dictionary and not learned by the user, and it
leaves capitalised mid-sentence words (names) and ALL-CAPS words alone. Backspace right after a correction undoes it and the
word is left alone for the rest of the session.

## Context ("reads what you type")
`Spelling.contextFix` looks at the word before the one you just finished. If that pair never occurs in ordinary text
(`bigrams.txt`), a word one keyboard-plausible slip away does occur after it, and that word is many times more common, it swaps
it in: `This ia a teat` becomes `This is a test`. It only second-guesses words that are rare in absolute terms, ignores a
missing or extra last letter (own/owns), accepts a substituted letter only if the keys are neighbours (teat to test, not to
team), and never touches capitalised mid-sentence words or words you have taught the keyboard (typed twice or more).
Run over about 16,000 words of correct English it changed 2 words (both the legitimate `i` to `I`).
It cannot judge grammar, only the previous word, and it needs a previous word, so the first word of a sentence is left alone.

## Suggestion bar
The middle slot (bold) shows what pressing space would do: the context fix (`teat` shows `test`), or, when nothing starts with what you
typed, the correction table's fix first, then the system checker's own suggestions (if its switch is on), then our own spelling fix.
Otherwise it shows ordinary completions. Turn the fixes off with "Show spelling fix in the suggestion bar".

## Looks
Settings → Appearance → **Keyboard Look** restyles the keyboard, and this app's own screens, as an era of the iPhone
(`Looks.kt` for the keyboard, `UiKit.kt` for the app). They are drawn from memory, so they are inspired by each era, not copies:

| Look | Years | Keyboard | App |
| --- | --- | --- | --- |
| Flat | 2013–2018 | flat keys, thin lettering | flat full-width rows, title bar |
| Modern | 2019–2025 | today's keyboard (the default) | grouped rounded rows, large title |
| Glass | 2025 | translucent rounded keys with light edges | soft gradient page, glass cards, wide capsule switch |

Each look has a light and a dark ("alert") variant, chosen by Theme. Automated tests check that text is readable in every
look and mode (`LooksTest`, `UiThemeTest`); how they actually look has to be judged on a phone.
The looks are named for their style, and the years are when that style was current.

## License

The source code is released under the [MIT License](LICENSE). Bundled data and the font keep their own licenses; see
[NOTICE.md](NOTICE.md). In particular `misspellings.txt` is CC BY-SA 4.0 and `Inter.ttf` is under the SIL Open Font License.
