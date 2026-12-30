# Weigh-In

A simple daily weight tracker for keypad and flip phones. Part of T9Tools by riddlesdumbapps. D-pad and number keys only. No ads, account, internet or permissions. Android 7 and up; designed for the Sonim XP3+ 5G (X320), and scales down to 240x320 screens.

- `core/` the app itself, plain Java with no Android code
- `android/` the thin Android layer
- `desktop/` a desktop simulator that runs the same app code, plus tests
- `build.sh` builds the APK (its first line lists what to install)

Signing: set `KEYSTORE` and `KEYPASS` to your own key (alias `app`) before running `build.sh`. Without them it signs with a throwaway test key, and that APK will not install over an official one. Never commit a keystore or password.

## Soft keys and the tutorial
`Guide.java` draws the labels above the three soft keys, sets the keys up on first start, and shows people around using the real screens with made-up data. `SoftKeys.java` works out which key was pressed, the same way as Launchpad. Both are shared by the T9Tools apps. Tests are in `desktop/New.java`.

## The bar at the bottom
The Sonim has a label bar of its own that stays black in most apps. This app hides it (full screen, sticky) and shows its own soft key labels, or, with Settings > Soft key labels on "Phone's", sends its words there with the `android.intent.action.CHANGE_NAV_BAR` broadcast, the way Launchpad does. Whose bar is used is decided in `App.phoneBar()`; the phone side is in `MainActivity`.

## The daily reminder
`Reminder.java` holds the 50 messages, one a day in order, skipped when there is already a weigh-in for the day. `Remind.java` is the alarm and the notification. It uses the exact alarm permission so it comes on time; Google Play limits that permission to alarm and calendar style apps, so it would need removing for a Play release.

## The coach chat
`Chat.java` keeps the conversation (the latest messages, the person's name, the coach's name, how they said they felt). The screen is `CHAT` in `App.java`, laid out like text messages, with replies to choose with the D-pad. `Remind.java` puts the message into the notification, and `MainActivity` hands it to `App.fromCoach`, so opening it shows the same words in the chat.

`Words.java` has what the coach texts, grouped by when it fits (the time, the weekday, what's in the log, yesterday, how long it's been). `Friend.java` picks a line that suits and hasn't been used in the last 120, sometimes with a hello, and keeps track of the contact: when the person was last around, what was sent, whether to follow up, and when to say goodbye. Its notes are kept apart from the log (`Host.friend()`), because reminders write them while the app is closed. Lines can use facts as `{key}`; a line whose fact is missing is left out. To add lines, add them to a group. `desktop/Days.java` runs weeks of messages for people who log, only look, only reply or go silent; `Days x say` prints them.

With the coach turned off, reminders are plain and open where they did before. Tests: `desktop/Talk.java`.

`phonetest/CoachTap.java` runs the real reminder, notification and app on a simulated Android 14 phone (Robolectric 4.16.1): `phonetest/run.sh`, whose first lines say what it needs. `PhoneVet.java` runs with it. `test.sh` doesn't run it.

## Sharing the weights
`Share.java` is a content provider that answers with one text: the unit, then a line for each weigh-in with the day (counted from January 1, 1970) and the weight in kg (`Store.share()`). Nutrition Buddy asks for it each time it opens and keeps no copy. An app signed with another key gets nothing.

## Keeping it light and safe
- There are no timers, no background work and no internet. The phone is woken once a day for the reminder, and once more when the coach follows up.
- Saving writes the file at once, but only when something changed (`MainActivity.save`). Settings that only change the look or wording call `App.saved()`; `App.changed()` also works out the trend again and is for changes to the log, goal or height.
- Holding a key on "Reminder time" saves and sets the alarm once, when you leave the row or the app (`App.pause()`).
- `App.newDay()` moves to today after midnight. A day that was picked by hand stays, and so does the day of a weight that's being typed.
- `App.fixStart()` keeps the start of the progress bar right when the first weigh-in is corrected or deleted. Call it before changing or removing an entry.
- `weights.bak.csv` is a spare copy of the log, made at most once a day when the app is opened. The app and the reminders use it when the log is missing or damaged. "Erase everything" deletes it.
- `Store.fixed()` writes numbers the way `String.format` does, only faster. `App.wrap()` remembers its line breaks.
- `desktop/Vet.java` holds a test for what was fixed in 2.0, and presses random keys. `desktop/Perf.java` times the common jobs. `phonetest/PhoneVet.java` checks the spare copy, alarms, blocked notifications, redraws and writes on a simulated phone.

## Themes
`Material.java` works out the Material You colours from one chosen colour (Settings > Colour). `Dark.java` holds the Minimal Dark ones. `desktop/Look.java` makes pictures of the main screens in each theme. To-Do uses the same `Material.java`.
