# To-Do

Simple lists for keypad and flip phones. Part of T9Tools by riddlesdumbapps. Works with the D-pad and number keys. No ads, account or internet. The only permissions are for reminders: notifications, exact alarms and starting again after a restart. Android 7 and up; designed for the Sonim XP3+ 5G (X320), and scales down to 240x320 screens.

Sharing: a list goes out as a clean numbered text with an optional, friendly request to hear back. Lists other people text you can be pasted in.

- `core/` the app itself, plain Java with no Android code
- `android/` the thin Android layer
- `desktop/` a desktop simulator that runs the same app code, plus tests
- `build.sh` builds the APK (its first lines list what to install)

Signing: set `KEYSTORE` and `KEYPASS` to your own key (alias `app`) before running `build.sh`. Without them it signs with a throwaway test key, and that APK will not install over an official one. Never commit a keystore or password.

## Soft keys and the tutorial
`Guide.java` draws the labels above the three soft keys, sets the keys up on first start, and shows people around using the real screens with made-up data. `SoftKeys.java` works out which key was pressed, the same way as Launchpad. Both are shared by the T9Tools apps. Tests are in `desktop/New.java`.

## Reminders
A reminder belongs to an item (`at` and `id` in `Store.Item`) and is saved on an `R` line under it, which 1.6 and older skip. Times are kept as they read on a clock (`When.java`), so they hold through time zones and clock changes. `Remind.run()` on the phone side does everything: shows what's due, clears what no longer applies and sets one alarm for the next. It is safe to call at any time. Each new or changed reminder gets a new number, so an old notification can't touch a newer one.

## Themes
`Store.look`: 0 Minimal Light, 1 Minimal Dark, 2 Material You, 3 Material You Dark. `Dark.java` and `You.java` swap colours on the way to the screen; `You.java` also has the colours by role and the row and button shapes. The colours are worked out as in Launchpad's Modern theme, and the sizes match Weigh-In, Nutrition Buddy and Pocketbook. "From phone" uses Android's own accent colour (Android 12 and up).

## The bar at the bottom
The Sonim has a label bar of its own that stays black in most apps. This app hides it (full screen, sticky) and shows its own soft key labels, or, with Settings > Soft key labels on "Phone's", sends its words there with the `android.intent.action.CHANGE_NAV_BAR` broadcast, the way Launchpad does. Whose bar is used is decided in `App.phoneBar()`; the phone side is in `MainActivity`.
