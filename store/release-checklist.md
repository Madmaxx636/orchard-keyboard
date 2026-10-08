# Release checklist

What is ready, what is not, and what only you can decide. Nothing here has been published anywhere.

## Ready
- [x] Signed release APKs for both editions: `release/Orchard-Offline-<version>.apk`, `release/Orchard-G-Google-<version>.apk`, with `release/SHA256SUMS`.
- [x] Store text, privacy policy and data-safety answers: `store/listing.md`, `store/privacy-policy.md`, `store/data-safety.md`.
- [x] Screenshots of every look in light and dark, plus feature shots: `store/screenshots/`.
- [x] Release notes: `CHANGELOG.md`, `store/github-release-notes.md`.
- [x] Credits and license texts inside the app (Settings → About) and in `NOTICE.md`.
- [x] No permissions, no network code, backups off (checked on the release APKs).
- [x] Automated tests pass for both editions (`./gradlew testOfflineDebugUnitTest testGoogleDebugUnitTest`).

## Decide before releasing publicly
1. **Source license.** The repository has no `LICENSE` file, so by default nobody else may reuse the code. Choose one (MIT, Apache-2.0, GPL-3.0, or keep it private).
2. **Apple trademarks.** The look names and the store text use "iPhone", "iPhone OS" and "iOS", and the app imitates Apple's design. Naming
   things after another company's product and imitating its look can be refused or removed by app stores, and Apple may object. Mitigations, in
   order of safety: neutral look names ("2007 Gloss", "Flat", "Modern", "Glass"); keep "inspired by" and the disclaimer; avoid the words in the title and
   icon. For a GitHub or F-Droid release the risk is lower than for Google Play. This is a legal question I cannot settle.
3. **Norvig's data.** `words.txt` and `bigrams.txt` use the ranking from Peter Norvig's word-count files. His page licenses his code (MIT) but states no
   license for those data files. Ask him, or replace them with a list whose license is clear, before distributing widely.
4. **Wikipedia misspellings list.** It is CC BY-SA 4.0. The shipped `misspellings.txt` is an adaptation and must be shared under the same license, with
   attribution (done in the in-app credits). Decide whether that is acceptable for the rest of the project.

## Google Play only
- [ ] **Target API level.** The app targets Android 14 (API 34). Play requires newer targets for new apps and updates, so raise `targetSdk`
  (and `compileSdk`). That needs the matching Android SDK platform installed (a large download) and a re-test.
- [ ] **App Bundle.** Play wants an `.aab`, not an `.apk`: `./gradlew bundleOfflineRelease bundleGoogleRelease`.
- [ ] **Signing.** Use Play App Signing; the key in `~/.orchard-keystore/` can be the upload key. **Back that folder up.**
- [ ] Developer account, content rating questionnaire, the data-safety form (answers in `store/data-safety.md`), and a hosted privacy policy URL.
- [ ] Check the current policy for input methods/keyboards, and whether a new developer account needs a closed test first.

## Not tested yet (be honest about these in the listing if asked)
- Only one phone: Moto G Power (2021) on Android 16, in portrait. Not tested on tablets, landscape, foldables, or Android 9 to 15.
- TalkBack and other accessibility services (a keyboard that screen-reader users cannot use is a real gap).
- Right-to-left languages and non-English text. Spelling and suggestions are English (US) only; there is no swipe typing.
- Google's own spell checker (the phone tested only has Android's built-in one), and voice keyboards other than Google's.
- Every look was checked by eye on the phone and by automated readability tests, but the looks are drawn from memory of each iPhone era.

## Release steps
1. `git status` clean, then `./gradlew clean assembleOfflineRelease assembleGoogleRelease testOfflineDebugUnitTest testGoogleDebugUnitTest`.
2. Copy the APKs to `release/` with the version in the name, then `cd release && sha256sum Orchard-*-<version>.apk > SHA256SUMS`.
3. Verify: `apksigner verify --print-certs <apk>` shows certificate SHA-256 `a57471a0…f1eb`.
4. Update `CHANGELOG.md`; bump `versionCode` and `versionName` in `app/build.gradle.kts`.
5. `git tag -a v<version> -m "Orchard <version>"` and push the tag (not done for you).
6. Publish: GitHub release with the two APKs and `SHA256SUMS` (use `store/github-release-notes.md`), or the store pages (use `store/listing.md`).
