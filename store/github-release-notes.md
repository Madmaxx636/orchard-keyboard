# GitHub release notes: copy and paste

**Title:** Orchard Keyboard 1.13

```
## Orchard Keyboard 1.13

An Android keyboard with the feel of the iPhone keyboard: three looks (Flat, Modern, Glass), spelling that reads the word before, and no internet access. It asks Android for no permissions.

### Download (pick one)
- **Orchard-Offline-1.13.apk**: uses only the word lists inside the app.
- **Orchard-G-Google-1.13.apk**: the same, and also asks Android's built-in spell checker (switchable).

They install side by side. Android 9 or newer.

### Install
1. Download the APK and open it (allow installs from your browser or file manager if asked).
2. Open **Orchard** (or **Orchard G**), tap **Enable Keyboard** and turn it on, then tap **Switch Keyboard** and pick it.

### Verify the download (optional)
Both files are signed with the same key (certificate SHA-256 `a57471a0671c06606aa081206cb6b34c55c6c609e827c731c1e418d7c796f1eb`).
`SHA256SUMS` lists each file's checksum: `sha256sum -c SHA256SUMS`.

### What's new since 1.12
- Screen readers: TalkBack can now find and press every key, the suggestions, the mic key and the emoji panel (checked by tests only, not yet with a real screen reader)
- No learning, and no words sent to the system spell checker, in fields that ask for no personalised learning (incognito tabs)
- Emoji your phone can't draw are left out; new Objects and Flags tabs
- The empty space around the keys no longer presses keys; no key pop-up bubble in password fields
- Typos that matched a small place name are corrected again
- Backup rules exclude all app data on Android 12 and newer
- See CHANGELOG.md for everything

### Known limits
English (US) spelling only, no swipe typing, the looks are inspired by each era and not exact copies, and tested so far on one phone (Android 16).
Not affiliated with, endorsed by or sponsored by Apple Inc. iPhone and iOS are trademarks of Apple Inc.
```
