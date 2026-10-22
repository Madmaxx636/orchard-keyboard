# Third-party data

The word data bundled in `app/src/main/assets/` was derived from these sources by `tools/build_words.py` (names, places and the hand-picked words in `tools/extra_words.txt`) and by earlier one-off scripts that are not shipped.

| File | Derived from | License |
| --- | --- | --- |
| `misspellings.txt` | [Wikipedia: Lists of common misspellings / For machines](https://en.wikipedia.org/wiki/Wikipedia:Lists_of_common_misspellings/For_machines), by Wikipedia contributors. Filtered: entries whose "misspelling" is a real word were removed, and where several fixes were listed the commonest was kept. | [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). **This file is an adaptation and is shared under the same license.** |
| `dictionary.txt` | [dwyl/english-words](https://github.com/dwyl/english-words) `words_alpha.txt`; Debian `wamerican` / `wbritish` (built from [SCOWL](http://wordlist.aspell.net/); the full copyright notice is bundled as `licenses/SCOWL-copyright.txt`) | Unlicense (public domain); SCOWL's permissive license |
| `words.txt` | Word *ranking* from Peter Norvig's [`count_1w.txt`](https://norvig.com/ngrams/), restricted to words in the dictionaries above | Norvig licenses his code under MIT; his page states no separate license for the data, which derives from the Google Web Trillion Word Corpus. Check before redistributing. |
| `names.txt` | First names and the 20,000 commonest surnames from the US Census Bureau's [1990 name lists](https://www2.census.gov/topics/genealogy/1990surnames/) (`dist.male.first`, `dist.female.first`, `dist.all.last`); city names (population 15,000 and up) and country names from [GeoNames](https://www.geonames.org/) (`cities15000.txt`, `countryInfo.txt`), reduced to lowercase letters | Census data: US government work, public domain. GeoNames: [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), credited in the app |
| `casing.txt` | Written by hand for this app (brand, acronym, place and calendar spellings). | Part of this project, MIT |
| `bigrams.txt` | Word-pair *ranking* from Norvig's [`count_2w.txt`](https://norvig.com/ngrams/), restricted to words in `words.txt` | Same as above |

| `fonts/Inter.ttf` | [Inter](https://github.com/rsms/inter) 4.001 by The Inter Project Authors, from the [Google Fonts repository](https://github.com/google/fonts/tree/main/ofl/inter) (`Inter[opsz,wght].ttf`) | [SIL Open Font License 1.1](https://openfontlicense.org); the license text is bundled as `fonts/Inter-OFL.txt` |

Inter is used because the iPhone's own typeface (SF Pro) is licensed only for Apple platforms and cannot be shipped in an Android app.

The app's own source code is separate from these data files.

These credits are also shown inside the app (Settings → About → Credits) from `app/src/main/assets/licenses/credits.txt`; keep the two in step.
