# Launchpad

By T9Tools. An Android home screen for keypad phones: D-pad first, no touch needed. Built for the Sonim XP3+ 5G (X320, 480x854, Android 14); it scales to other sizes and needs Android 8 or newer.

## Install

Sideload `Launchpad.apk`, or with a computer: `adb install -r Launchpad.apk`

Setup asks for the two things it needs. If the phone's settings pages get in the way, these do the same from a computer:

    adb shell cmd package set-home-activity com.t9tools.launchpad/.HomeActivity
    adb shell cmd notification allow_listener com.t9tools.launchpad/com.t9tools.launchpad.NoteService

Android may call notification access a "restricted setting" for sideloaded apps. App info > menu > Allow restricted settings lifts that.

To go back to the old home screen: Settings > Apps > Default apps > Home app.

## Keys

| Key | Home screen | Lists |
| --- | --- | --- |
| Arrows | Move | Move; left/right jump a page in All Apps as a list |
| OK | Open | Select |
| Hold OK | Change, move or remove the tile | Options (All Apps, notifications) |
| Left / right softkey | Notifications / All Apps (can be changed) | See the labels |
| Hold 0-9, *, # | Quick launch. Until changed, 1-9 open the matching tile and # opens Launchpad settings | |
| Tap a number | Start dialling and find contacts by name or number (can be changed) | T9 search in All Apps; open that place in a folder |
| * and # in notifications | | Clear one / clear all |

## Build

`./build.sh` needs no Gradle or Android SDK; the packages are listed at the top of the file. `./test.sh` runs the tests; `./test.sh pttButton` only the named ones.

## How it fits together

- `HomeActivity` holds a stack of `Screen`s, turns key events into presses and holds, and draws.
- `Ptt` opens something after a long hold of the push-to-talk button, also with the phone closed. The button can arrive as a broadcast (`PttReceiver`), as a key, or by opening `PttActivity`. All of it is off until something is assigned.
- `SoftKeys` deals with the X320 sending a softkey's own code *and* MENU for one press.
- `ListScreen` is every list; `Grid` is every page of icons; `Slot` is anything a tile, key or softkey can hold; `Actions` runs it.
- `AppsScreen` is All Apps, a list or a grid of icons; `AppsLook` sets the view and the size of each. `ListScreen.scale` enlarges a list's names and icons.
- `QuickScreen` is the quick settings page (the X320 will not open its own panel) and `QuickEditScreen` arranges it.
- `Theme` holds the colours. `OldPc` and `PcIcons` draw the Old PC look, `OldPhone` the Nostalgic one, `Modern` the Material You one (palette, shapes, motion), with `Paper` for its wallpaper and glass, set in `GlassScreen`. `GalleryScreen` shows the ten built-in wallpapers, which `tools/make_wallpapers.py` draws from code. All artwork is original.
- `Backup` writes and reads the setup as JSON in Download/Launchpad. `Glance` is the optional line under the date. `Sounds` plays the theme sounds, which `tools/make_sounds.py` generates.
- `QuickScreen` draws tiles or a list; `QuickLook` sets which, the size, and `Frost`, the glass behind it and behind open folders in Modern (`FrostLook` sets its opacity and blur; `Frost.work` picks inks and panels that can be read on any picture). `AppsLook` and `QuickLook` are both a `LookScreen`, controls above a live preview.
- Apps open through `HomeActivity.leave`: Android 14 ignores custom animations between apps, but follows scale-up and none.
- Pages move in `HomeActivity.animate`: both are drawn once into pictures and only those move, for at most 0.3 s, and any key ends it. In Modern each kind of page (`Modern.MOVERS`) has its own setting; All Apps and Notifications start with none.
- A folder (`FolderScreen`) opens in the place of the home screen's tiles (`HomeScreen.place`), and `HomeScreen.above` draws the clock and all else over it.
- Silent notifications and music players' controls (`NoteService.sort`) are not counted beside Notifs or on tiles, and take one line each at the end of the Notifications page.
- `HomeScreen.ticker` is the line beside the notification icons (`NoteService.summary`). It scrolls twice when something new arrives or the home screen comes back, and only where it does not fit. Then it rests, for the battery.
- No softkey says Back: the phone has a key for it (a design rule).
- Battery: nothing runs, listens or wakes up while the launcher is off screen, except the notification listener Android itself keeps connected and, once assigned, the PTT button. On screen, a redraw needs a key press, a new minute or a value that looks different; the test `idleCostsNothing` guards this.
- Drawing reads only what is already known (`Store.look`, `HomeActivity.note`, `senders`, `clock`): never ask Android for something from inside `draw` or `softLabel`.
- `NoteService` is the notification listener. `Store` is all saved settings. `Ic` makes icons suit the theme.

## Credits

Jersey 10 font: SIL Open Font License. Material Icons: Apache 2.0. See `licenses/`.
