# Changelog

Dates are when the version was built. The two editions, Orchard (Offline) and Orchard G (Google), always ship together at the same version.

## 1.13 (code 14) — 2026-11-26
- The keyboard no longer learns words in fields that ask for no personalised learning (incognito tabs and similar).
- Screen readers: TalkBack and other accessibility services can now find and press every key, the suggestions, the mic key and the emoji panel. Punctuation is read as words ("period", "question mark"), shift says whether it is on, and the word as typed is read as "keep teh as typed". Only checked by tests and code so far, not yet with a real screen reader.
- Emoji your phone is too old to draw are left out, instead of showing as empty boxes.
- The emoji panel has two more tabs: Objects and Flags (the objects that were mixed into Activities moved there).
- Fixed: a correction table entry ("definately") was listed twice.
- Settings: the Learned Words row no longer builds and sorts the whole list just to count it, and the hint at the bottom no longer says hold-for-accents and swipe-down work before you have turned them on.
- Cleanup: Kotlin build logs (`.kotlin/`) were committed by mistake; they are removed and ignored.
- Tests for learned words (counting, completions, next words, forgetting, saving and loading, trimming), the correction table, the screen reader names and the emoji lists.
- The Bottom Spacing under the keys (and the strip above the first row) no longer presses anything. Before, a touch there counted as a tap on the nearest key, which could type space or return, and in the emoji panel could hit the ABC or delete buttons.
- In password fields (text, visible, web and numeric) the key pop-up bubble is no longer shown, so a shoulder-surfer can't read the password off the enlarged keys.
- Typos that happen to match a small place name (alfter, abong) are corrected again; about 9,000 such names were removed from the names list.
- Words are no longer sent to the system spell checker in fields that ask for no personalised learning.
- Backup rules: nothing the app stores (settings or learned words) is included in cloud backup or phone-to-phone transfer on Android 12 and newer, as it already wasn't on older versions.
- Internal cleanup: unused code and Gradle entries removed, fewer allocations while drawing Settings controls.

## 1.12 (code 13) — 2026-10-22
- Cleanup: code that only the removed Classic and Gradient looks needed (pinstripe pages, the ON/OFF switch, key gloss, the grey return key) is gone. Nothing changes on screen.

## 1.11 (code 12) — 2026-10-22
- Faster suggestions: completions are found by binary search in an alphabetical copy of the word list instead of scanning all 97,000 words on every key. On a laptop, ordinary typing went from about 14 ms to about 4 ms across a set of test words, and rare prefixes (where nothing matches) from 1 to 2 ms down to under 0.1 ms.
- Smoother drawing: the keyboard no longer looks up its font, reads settings or rebuilds its gradients on every frame; they are kept and refreshed only when a setting changes. A frame of keys takes about 2 ms to draw on the test phone.

## 1.10 (code 11) — 2026-10-22
- Common surnames (about 900 more, from the US Census) get a capital when typed in lowercase: smith becomes Smith, mcdonald becomes McDonald, obrien becomes O'Brien. Surnames that are also everyday words (baker, cook, white, brown, king, stone, price, burns and more) are left as typed.

## 1.9 (code 10) — 2026-10-22
- Common first names (about 640, from the US Census) get a capital when typed in lowercase: john becomes John, maria becomes Maria. Names that are also everyday words (mark, grace, rose, frank, bill, will, hope, dawn, jack and more) are left as typed. The list of those is `tools/ambiguous_names.txt`.

## 1.8 (code 9) — 2026-10-22
- Proper capitalisation: type youtube, iphone, usb, wifi, monday, paris or a place name in lowercase and it becomes YouTube, iPhone, USB, Wi-Fi, Monday, Paris. The suggestion bar shows the right capitals too.
- Only words typed in lowercase (or with just a first capital) are changed; ALL CAPS and your own mixed case are left alone. Words that are also everyday words (apple, windows, march, ram) are never capitalised. Backspace right after a fix puts back what you typed.
- Hand-picked brand and everyday words rank higher in suggestions (type iph and iPhone appears).

## 1.7 (code 8) — 2026-10-22
- 53,000 names and places (first names, common surnames, cities, countries) are no longer flagged as typos, and complete when you start them with a capital letter.
- About 200 more modern, texting and tech words (lol, tbh, wifi, podcast, brand and app names) join the dictionary, and the suggestion ranking.
- Credits list the new sources (US Census names, GeoNames under CC BY 4.0).

## 1.6 (code 7) — 2026-10-22
- Bottom Spacing goes up to 60 pt.
- Keyboard Height has a fourth size, Extra Tall.
- Bigger keys: taller standard keys, wider keys with slimmer gaps.
- Only three looks remain: Flat, Modern and Glass. A phone set to Flat, Modern or Glass keeps its look; Classic and Gradient fall back to Modern.
- Swipe Down for Numbers and Hold for Accents are now off by default, and the swipe needs a longer, straighter pull, so a slipping thumb cannot type a number or symbol. Turn them on under Settings → Typing.

## 1.5 (code 6) — 2026-10-15

- Bottom Spacing slider (0 to 40 pt) for room under the last row of keys.
- Hold the 123 key for a phone-style number pad; ABC returns to letters.
- New switches under Typing: Hold for Accents, Swipe Down for Numbers and Hold 123 for Number Pad, so each can be turned off.
- The five looks are renamed Classic, Gradient, Flat, Modern and Glass (no Apple product names).

## 1.4 (code 5) — 2026-10-08
- Credits & Licenses screen in Settings → About, with the Inter font license and the dictionary's copyright notice.
- Store listing text, privacy policy, data-safety answers and release checklist in `store/`.

## 1.3 (code 4) — 2026-10-08
- Font Preview in Settings: the same text in Inter and in the phone's own font, with the one in use marked.

## 1.2 (code 3) — 2026-10-08
- Text is now set in Inter, the closest free match to the iPhone's typeface, on the keyboard and in the app. A switch turns it off.

## 1.1 (code 2) — 2026-10-08
- Keyboard Look: five iPhone eras (iPhone OS 1–3, iOS 4–6, iOS 7–12, iOS 13–25, iOS 26 Liquid Glass) for the keyboard and for the app's own screens, each with a light and a dark version.
- The iPhone OS 1–3 look follows an iPhone OS 3.0 reference screenshot.
- Fixed: gradient backgrounds were drawn through a nearly transparent paint, so the early looks showed a pale background and the glass keys looked faint.
- Fixed: a very long word spilled out of its slot in the suggestion bar.
- Fixed: the slider knob was invisible on white cards.
- Slightly darker footer text in the default light look, to meet a 3:1 contrast minimum.

## 1.0 (code 1) — 2026-10-06
First signed release.
- iPhone-style keyboard: key pop-ups, long-press accents, swipe down for numbers and symbols, space-bar trackpad, emoji panel with recents, one-handed mode, microphone key that hands over to voice typing.
- Spelling: about 4,400 known misspellings, a 375,000-word dictionary, fixes for words two edits away, and fixes that read the previous word ("a teat" becomes "a test"). Backspace undoes a correction. Strength: Careful, Balanced or Eager.
- Suggestions from a 97,000-word list and next-word prediction from 237,000 word pairs; learns your words on the phone, with a screen to review and forget them.
- Click sounds in the iPhone style (Soft, Classic, Crisp, Deep) with volume and pitch, haptics, smart punctuation, auto-capitalization and a double-space period.
- Settings screen in an iOS style that follows the keyboard's theme and accent color.
- Two editions: Orchard (Offline) and Orchard G (Google, which also asks Android's spell checker). Release builds are signed and shrunk.
