# Podbooth

A podcast player for keypad phones, set in a warm recording booth from the 80s. Made for the Sonim XP3+ 5G (X320): 480x854, no touch screen, Android 14. Package `com.t9tools.podbooth`.

## Screens and keys
Every page shows what the two softkeys and OK do. There is never a "Back" softkey: the phone has a Back key. 0 plays and pauses everywhere.

| Page | Keys |
| --- | --- |
| Home (microphone; the sign is lit while playing) | Up/Down choose, OK plays, left My shows, right Discover |
| Playing (tape machine) | OK pause, Left/Right jump (hold: wind), Up/Down volume, * marks the spot, # next part |
| My shows (shelf) | 1 to 9 open a show, left Menu (move a show, up next, downloads, marked spots, settings) |
| A show (clipboard) | OK plays, left or * options, right follows |
| Discover (top pick under the lamp, top 50) | Left/Right other picks, Up/Down the list, left Search, right Topics |
| Sound (mixing desk) | Left/Right pick a fader, Up/Down move it |

## Where things come from
- Trending and search: Apple Podcasts (`itunes.apple.com`, no key). Not made or supported by Apple.
- Shows and episodes: each show's own feed. Pictures: the feed's own.
- Top picks: `assets/picks.json`, replaced by `https://t9tools.github.io/podbooth/picks.json` when that exists, so picks can change without a new app.

## How it is made
Plain Java, no Gradle. One `View` draws everything on a 480x854 sheet (`MainActivity.Sheet`); each page is a `Page`. The rooms are pictures made in Blender (`assets/rooms`, scripts in `rooms-source/`), with reels, needles and fader caps drawn on top. Sound is Media3 ExoPlayer with our own chain: louder voices (`Voice`), shorter gaps, speed. Don't use phone pop-ups or its folder picker: the X320 draws the first white on white and can't finish the second.

`./build.sh` builds, `./test.sh` runs the real app with key presses on simulated Android (pictures in `out/shots`). Run `./get-libs.sh` once first: it fetches Media3 and what it needs into `libs/`. `KEYSTORE=<file> KEYPASS=<password> ./build.sh` signs it; the T9Tools key is never in this folder.

The tests can't see what R8 (the last build step) does to the app, so start the finished APK on a phone or an emulator before a release.

## Licences
Media3 and Guava: Apache 2.0. Rubik and DSEG7: SIL Open Font License. Permanent Marker: Apache 2.0. Their texts are in `licenses/`. The show covers in `test/data` are invented.
