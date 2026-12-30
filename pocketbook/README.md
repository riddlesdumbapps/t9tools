# Pocketbook

Spending, income and budgets for keypad and flip phones, with receipt scanning that works offline. Part of T9Tools by riddlesdumbapps. Android 7 and up; designed for the Sonim XP3+ 5G (X320) and its three soft keys, and scales down to 240x320 screens. No ads, no account, no internet permission.

- `core/` the app, plain Java. `Receipt.java` finds the total, date and store in the text. `SoftKeys.java` handles the three keys under the screen
- `android/` the thin Android layer: keys, text box, camera, files, and `Reader.java`, which runs the receipt reader in a hidden WebView
- `assets/ocr/` the receipt reader page and Tesseract
- `desktop/` simulator, tests and made-up receipts. `run.sh` runs the tests, `build.sh` builds the APK

Receipts: `python3 desktop/fake_receipts.py DIR SEED`, then `python3 desktop/phone_test.py UNPACKED_APK DIR`, then `Score DIR`.

The daily reminder is `Remind.java` (alarm and notification) and `Reminder.java` (its words). It uses the exact alarm permission so it comes on time; Google Play limits that permission to alarm and calendar style apps, so it would need removing for a Play release.

Date tests: `python3 desktop/date_receipts.py DIR SEED FONTDIR`.

`Coach.java` is the coach: fixed rules over the user's own entries, worked out on the phone. `Guide.java` draws the soft key setup and the tutorial, shared by the T9Tools apps. Their tests are in `desktop/New.java`.

## Credits
[Tesseract](https://github.com/tesseract-ocr/tesseract) and its English data, compiled by [tesseract.js-core](https://github.com/naptha/tesseract.js-core). Both Apache License 2.0.

## Keeping it light and safe
Rules from the 2.0 review. Please keep them.
- The log is in date order. Use `Data.from`, `between`, `on`, `any`, `last` and `part`, which search it by halves. Don't loop over the whole log while drawing.
- An entry keeps its line in the save file (cached), so clear that when an entry changes. The cached words in the chat, line wraps and soft key checks follow the same rule.
- Nothing runs while the app is closed except the reminder's one alarm. While it's open there is one timer, for midnight, and it goes when the app does.
- `App.clock()` and `App.newDay()` move an open app to the new day and month. Anything that remembers a day, month or row must survive that.
- `log.bak` is a spare copy of the log, made at most once a day and only from a log that reads well. The app and the reminders fall back to it.
- `Remind` always sets the next alarm, even if today's message fails.
- The coach only counts a message as sent if notifications, and the channel, are on.
- In `Snap`, anything can come late or never: every camera answer is checked against `over`, and there is a time limit.
- Restoring: a phone with an empty log and untouched categories takes over the backup's categories, budgets and month start. Otherwise entries are matched by day, amount and words, so renamed or deleted categories don't make copies.
- Deleting a category moves its entries to one of the same kind (spending or income). The last of a kind stays.

`desktop/Vet.java` tests all this and then presses 150,000 random keys (`Vet time` measures speed instead). `phonetest/PhoneVet.java` checks updating from 1.5, the spare copy, the camera and reminders on a simulated Android 14.

## The bar at the bottom
The Sonim has a label bar of its own that stays black in most apps. This app hides it (full screen, sticky) and shows its own soft key labels, or, with Settings > Soft key labels on "Phone's", sends its words there with the `android.intent.action.CHANGE_NAV_BAR` broadcast, the way Launchpad does. Whose bar is used is decided in `App.phoneBar()`; the phone side is in `MainActivity`.

## The coach chat
`Chat.java` keeps the conversation (the latest messages, the person's name, the coach's name, how they said they felt). The screen is `CHAT` in `App.java`, laid out like text messages, with replies to choose with the D-pad. `Remind.java` puts the message into the notification, and `MainActivity` hands it to `App.fromCoach`, so opening it shows the same words in the chat.

`Words.java` has what the coach texts, grouped by when it fits (the time, the weekday, what's in the log, yesterday, how long it's been). `Friend.java` picks a line that suits and hasn't been used in the last 120, sometimes with a hello, and keeps track of the contact: when the person was last around, what was sent, whether to follow up, and when to say goodbye. Its notes are kept apart from the log (`Host.friend()`), because reminders write them while the app is closed. Lines can use facts as `{key}`; a line whose fact is missing is left out. To add lines, add them to a group. `desktop/Days.java` runs weeks of messages for people who log, only look, only reply or go silent; `Days x say` prints them.

With the coach turned off, reminders are plain and open where they did before. Tests: `desktop/Talk.java`.

`test.sh` runs its five sets side by side, about 45 seconds. `phonetest/CoachTap.java` runs the real reminder, notification and app on a simulated Android 14 phone (Robolectric 4.16.1): `phonetest/run.sh`, whose first lines say what it needs. `test.sh` doesn't run it.

## Themes
`Material.java` works out the Material You colours from one chosen colour (Settings > Colour). `Dark.java` holds the Minimal Dark ones. `desktop/Look.java` makes pictures of the main screens in each theme. To-Do uses the same `Material.java`.

## Signing
Set `KEYSTORE` and `KEYPASS` to your own key (alias `app`) before running `build.sh`. Without them it signs with a throwaway test key, and that APK will not install over an official one. Never commit a keystore or password.
