# Data safety answers (Google Play)

These are the answers that match how the app actually works (checked against the release APK and the source).
Re-check them if the app changes, and against the current wording of the form.

| Question | Answer | Why |
| --- | --- | --- |
| Does your app collect or share any of the required user data types? | **No** | Nothing is sent off the phone by the app. |
| Is all of the user data collected by your app encrypted in transit? | Not applicable | No data is transmitted. |
| Do you provide a way for users to request that their data is deleted? | Not applicable (nothing is collected) | Users can also delete learned words in the app (Learned Words, Forget All), or uninstall. |
| Does the app request any permissions? | **None** | `aapt dump permissions` on both release APKs prints none. |
| Network access | None | No INTERNET permission, no networking code. |
| Ads / in-app purchases / accounts | None | |

Notes for the reviewer, if asked: the app is an input method (keyboard). It sees text typed into other apps in order to offer
suggestions and fix spelling, entirely on the device. It does not log, transmit or store typed text except the learned word list
described in the privacy policy, which stays in app-private storage and is excluded from backup.

The optional "System Spell Checker" switch hands the word being typed to Android's own spell checker service. That is the
operating system's component, not a third-party SDK bundled in the app. Say so in any free-text field that asks about it.
