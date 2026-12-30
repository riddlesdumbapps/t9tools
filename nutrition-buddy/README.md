# Nutrition Buddy

Food log, calorie and macro goals, barcode scanning, reports, water, a fasting timer, a keto mode and a buddy that helps with all of it for keypad and flip phones. Part of T9Tools by riddlesdumbapps. D-pad and number keys only. No ads and no account. Android 7 and up; designed for the Sonim XP3+ 5G (X320), and scales down to 240x320 screens.

928,000 foods are stored in the app, so scanning and search work offline. The internet is only used for "Check for updates", for meal photos, and, if turned on, to look up a barcode that isn't in the list.

- `core/` the app, plain Java. `android/` the thin Android layer. `desktop/` simulator and tests
- `make-lists.sh` rebuilds the food lists (run it first; they are too big to include here)
- `build.sh` builds the APK

## Meal photos
Scan, then OK, switches from barcodes to a photo of the meal (* chooses a saved one). `Meal.java` sends it to Google's Gemini with the person's own free key and gets back foods with weights and nutrition per 100 g. It tries several models, because each has its own free limit and Google retires them now and then. Each gets 25 seconds, and no new try starts after 75. Google's forum has reports of `gemini-3.8-flash` stalling, so a slow or dropped answer moves on to the next model. When the offline list has the same plain food and the numbers agree, the list's numbers are used. The review screen (`drawPlate` in `App.java`) lets people change amounts, swap, remove and add foods. Only "Add all" logs anything.

- Only the part of the camera picture that's on screen is sent. `Photos.java` makes a new JPEG, so the place and time stored in a saved photo aren't sent. The app never saves photos.
- On Google's free plan, photos may be used to improve its products and people may see them. The app says so before the first photo. Google's terms also ask that users are 18 or older, and allow only the paid plan for apps offered in the EEA, UK and Switzerland: https://ai.google.dev/gemini-api/terms
- Estimates are rough. In one study of 52 photos, the best general AI models were off by about 36% on calories, and large portions were guessed too low: https://pmc.ncbi.nlm.nih.gov/articles/PMC12513282/
- `Door.java` is the page on the phone's own Wi-Fi that takes the key from a tablet or computer. `Vault.java` keeps it encrypted. Both come from Sidekick, and so does `Json.java`. The key isn't in the CSV backup.
- `phonetest/PhoneTest.java` runs the camera and photo code on a simulated Android 14 phone (Robolectric 4.16.1). `test.sh` doesn't run it.

## Food data
Contains information from [Open Food Facts](https://world.openfoodfacts.org), made available under the [Open Database License (ODbL)](https://opendatacommons.org/licenses/odbl/1-0/), and USDA FoodData Central (public domain), as packaged by [CodeJetNet/food-data](https://github.com/CodeJetNet/food-data). The food lists in this app (`ca.pack`, `us.pack`) are a derived database, also offered under the ODbL. Changes: rows with missing or impossible numbers removed, names tidied, some nutrients left out.

Barcode reading uses [ZXing](https://github.com/zxing/zxing) (Apache License 2.0).

Signing: set `KEYSTORE` and `KEYPASS` to your own key (alias `app`) before running `build.sh`. Without them it signs with a throwaway test key, and that APK will not install over an official one. Never commit a keystore or password.

## Soft keys and the tutorial
`Guide.java` draws the labels above the three soft keys, sets the keys up on first start, and shows people around using the real screens with made-up data. `SoftKeys.java` works out which key was pressed, the same way as Launchpad. Both are shared by the T9Tools apps. Tests are in `desktop/New.java`.

## The bar at the bottom
The Sonim has a label bar of its own that stays black in most apps. This app hides it (full screen, sticky) and shows its own soft key labels, or, with Settings > Soft key labels on "Phone's", sends its words there with the `android.intent.action.CHANGE_NAV_BAR` broadcast, the way Launchpad does. Whose bar is used is decided in `App.phoneBar()`; the phone side is in `MainActivity`.

## Fasting hours
People choose when their fast starts and ends (8 to 22 hours). `Window.java` works out whether it's the fasting or the eating window. Food logged early in a fast makes the stages count again from then; food in the second half means the fast ended early. The notifications follow the windows: closing soon, fast begins, stages, encouragement, eating window opens.

## The notifications
`Plan.java` is the one plan for everything: meal check-ins, a look at how the day's going, the end of the day, the weekly look back, and the opening and closing of the eating window. People choose Off, Quiet, Normal or Chatty (`NOTIFY` in `App.java`), and can choose their own times. `Words.send` is the only way out for a planned message. It holds the day's limit, keeps 45 minutes between two, and sends nothing when there's nothing to say. After two quiet days there's one a day at most. `Remind.java` sets one alarm, for the next message in the plan, and one for a follow-up. The alarm only carries its time; what to say is worked out from the log when it rings. It uses the exact alarm permission, which Google Play limits to alarm and calendar style apps, so it would need removing for a Play release.

`Fast.java` holds the seven stages (hours are typical; the studies are named at the top of the file). `FastNote.java` has the messages about a fast: with Quiet only that the window closes soon, with Normal also that it opens, and with Chatty a stage and "nearly there" as well. `Reminder.java` holds 150 plain messages for when the coach is off. Settings from 3.3 and earlier (`#remind`, `#fastnote`, `#ketonote`) are turned into the new ones in `Data.fromCsv`.

## My progress
`Report.java` adds up a stretch of days in one go through the log: averages over full days (never today), macros, fasts, water, foods, meals, weekdays, and how much of the fibre, sugar and sodium is known. `Progress.java` draws the pages: Overview, Calories and macros, Fasting, Net carbs, Water, Weight, Foods, Patterns and More nutrients. Pages for things that are off aren't there. 1 to 5 choose the period, left and right the page, and OK goes into the chart, to a bar's days or to a day. A report is kept until something changes (`App.changes`). Three years take about 3 milliseconds on a computer.

## Goals, water and weight
`Need.java` works out a calorie goal with the Mifflin-St Jeor equation. `Aim.java` has the small goal for a week, always a step up from the week before, and `Recap.java` the weekly look back: days in the notification, numbers only in the chat. Water is a count of glasses for each day (`Data.drunk`). Weights are read from Weigh-In 2.1 or newer through its content provider (`MainActivity.weights`), which only answers apps signed with the same key.

## The coach chat
There's one coach, with one name, one conversation and one switch. Fasting and keto have no menus of their own in it: they change what's offered and what every answer takes into account. `Asks.java` is the one list of everything someone can say. `top()` picks the ones that suit this moment, `group()` sorts the rest under "How am I doing?", "What should I eat?", "I don't feel great" and "Explain something", and `find()` searches them (0 in the chat). The number keys send a reply.

`Chat.java` keeps the conversation (the latest messages, the person's name, the coach's name, how they said they felt). The screen is `CHAT` in `App.java`, laid out like text messages, with replies to choose with the D-pad. `Remind.java` puts the message into the notification, and `MainActivity` hands it to `App.fromCoach`, so opening it shows the same words in the chat.

`Today.java` works out what the log says about today: how much of the calorie goal is eaten, net carbs left, protein to go, whether it is a light day for this time, and whether a fast is on. Every answer in `Coach.java` starts from it. `desktop/Answers.java` asks every question in thousands of different days and checks that no answer goes against the log; `Answers x show` prints them.

`History.java` looks back over 28 days: averages for days that look complete, short protein, light days, carbs over the limit and which foods and meals they came from, weekends, streaks and fasts. It takes about a tenth of a millisecond on a computer with three years in the log. `Insight.java` turns it into lines: `say()` for notifications, without amounts, and `tell()` for the chat, with the numbers. They carry more weight than the everyday lines. `Advice.java` has the longer questions and answers, and the sources for what's said about keto. `desktop/Weeks.java` checks all of it for 4,000 made-up people against their logs. `desktop/Four.java` checks what came with 4.0, with the reports counted a second time the slow way.

`Praise.java` has the congratulations. `grade()` compares a day with the goals: met is 90 to 110% of the calories, 90% of the protein and, on keto, net carbs within the limit; close is a little wider. The end of the day message comes at 8:30 pm unless another time is set in Notification setup. Milestones are days in a row under the carb limit (5, 10, 14, 21, 30, 60, 90 days and so on) or with a finished fast (3, 5, 7, 10 and so on). Each is said once, in whatever message comes next, or in the app when it opens. `desktop/Cheers.java` tests it.

On screen the coach is called Nutrition Buddy. In the code and in these notes it is the coach.

`Words.java` has what the coach texts, grouped by when it fits (the time, the weekday, what's in the log, yesterday, how long it's been). `Friend.java` picks a line that suits and hasn't been used in the last 120, sometimes with a hello, and keeps track of the contact: when the person was last around, what was sent, whether to follow up, and when to say goodbye. Its notes are kept apart from the log (`Host.friend()`), because reminders write them while the app is closed. Lines can use facts as `{key}`; a line whose fact is missing is left out. To add lines, add them to a group. `desktop/Days.java` runs weeks of messages for people who log, only look, only reply or go silent; `Days x say` prints them.

With the coach turned off, reminders are plain and open where they did before. Tests: `desktop/Talk.java`.

`phonetest/CoachTap.java` runs the real reminder, notification and app on a simulated Android 14 phone (Robolectric 4.16.1): `phonetest/run.sh`, whose first lines say what it needs. `test.sh` doesn't run it.

## Keeping it light and safe
- Drawing should be cheap. `App.wrap`, `App.neat` and `fit` remember or halve their work, and nothing on screen reads the whole log. The log is in order of time, so `Data.from` finds a day by halves. Never add an entry to `Data.log` except through `Data.add`.
- A `Data.Entry` isn't changed once it's in the log: its line in the save file is kept. To edit a food, take the old entry out and add a new one.
- The app redraws once a minute, and only while it's open. Saving the log only moves the alarms that changed (`Remind.update`); opening the app, a restart and a clock change set them all again (`Remind.set`).
- The camera hands over a picture only when `Scanner.next()` asks for one.
- Android starts the camera while it draws the screen, so `Scanner` reports a problem only once the drawing is done. Changing the screen's views right then crashes the app.
- `App.newDay()` moves to today after midnight. A day that was picked by hand stays.
- `log.bak` is a spare copy of the log, made once a day when the app is opened. The app and the reminders use it when the log is missing or damaged.
- `desktop/Vet.java` holds a test for every bug fixed in 3.0, and presses random keys. `phonetest/PhoneVet.java` checks redraws, alarms, the camera and the spare copy on a simulated phone.

## Themes
`Material.java` works out the Material You colours from one chosen colour (Settings > Colour). `Dark.java` holds the Minimal Dark ones. `desktop/Try4.java` makes pictures of the main screens in each theme. To-Do uses the same `Material.java`.
