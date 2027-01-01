# Tapedeck

An 80s cassette player for keypad phones, made for the Sonim XP3+ 5G (X320, 480x854, no touch screen). Part of T9Tools by riddlesdumbapps.

## Design rules
- Everything works with the D-pad, OK, Back, numbers and soft keys. Nothing important hides behind a hold.
- Album art is the star: on the jacket and spine. The tape is realistic plastic with printed song names.
- Side A and Side B, with a quick flip that never interrupts the music.
- Music is in a "music" folder on the SD card, one subfolder per album.
- Missing covers are found from the menu.
- Three looks: Midnight, Hi-Fi and Daylight, chosen in the menu.
- Kind, simple wording. The version number is in the file name.

## Keys
Shelf: Left/Right one tape, Up/Down five, 2-9 jump by letter (1 = numbers), 0 pause/play, * find a cover, # the other shelf (albums or mixtapes), OK takes the tape out. Soft keys: Menu, Open, Now playing (opens the tape in the deck).
A tape that is out to look at: nothing about the music changes. Up/Down pick a song, OK plays it, * and # keep that song (see mixtapes), Flip turns it, 0 pauses what is playing, Back puts it away.
Playing tape: OK or 0 pause, Left/Right song (hold to wind), Up/Down volume, * favourite, # add to a mixtape, Flip looks at the other side and OK then plays that side. Soft keys: Songs, Pause, Flip. Back returns to the shelf, music plays on. The tape turns itself when side A ends.

## How it is put together
Plain Java, no Gradle. MainActivity (keys and pages), Hud (text drawn over the scene), Scene (OpenGL ES 2 tapes, only redraws while something moves), Art (jackets, spines, labels, blank mixtape), Library (scan, saved in tapes.json), Deck (gapless playing, media session), Mixes (mixtapes and Favourites, saved in mixtapes.json), PlayService (keeps playing when closed), Levels (the light bars, read from the song itself, no microphone), Covers and Hunt (cover finder), SoftKeys (same as To-Do).
Covers come from MusicBrainz and the Cover Art Archive: no key, one request a second. The pictures belong to the labels and are only kept on the phone.
assets/shapes.bin and the icons are generated: see tools/ (three.js; the scene source is in tools/concept).

## Build and test
    KEYSTORE=<your keystore, alias app> KEYPASS=<password> ./build.sh
    ./test.sh            (all, about 100 s)   ./test.sh browse   (one)
New version: versionCode and versionName in AndroidManifest.xml, VERSION in MainActivity.
Tests need TOOLS with Robolectric 4.16.1 and its jars in rl/lib, and lwjgl, lwjgl-egl and lwjgl-opengles with natives. test/stubs replaces androidx.test.

## Not proven until tried on a real X320
Smoothness; sound and gapless changes; light bars; SD card scan and permission prompts; soft keys; playing with the lid closed; real cover searches (tested against a local stand-in); the folder picker with a D-pad.

Font licences are in licenses/ (SIL Open Font License; Permanent Marker is Apache 2.0).

## 0.2.0
- Tapes are realistic: matte black, off-white, clear or smoky plastic, picked from the album's folder name so an album always has the same one (Art.shell). No album art on the tape itself, only on the jacket. Album, artist and that side's songs are printed on the shell; albums without a cover get a handwritten paper label.
- See-through shells show the reels, rollers, felt pad and the tape's path (shapes "guts" and "strip").
- Picking another album while one plays opens the jacket once (test anotherTapeOpensOnce).
- Cover searches try each site four times and skip a picture that won't come (test covers answers "busy" first). The contact sent to MusicBrainz is github.com/riddlesdumbapps.

## 0.3.0
- Opening a tape only shows it; OK plays (tests playing, anotherTapeOpensOnce). MainActivity.view is the tape being looked at.
- Tape drawn 9% larger (Scene.OUT), song print as large as the side's song count allows (Art.size).
- Now playing soft key instead of Songs on the shelf; 0 pauses, with the hint on screen.

## 0.5.1 (on the X320, the box for a mixtape's name was white with white words and no instructions)
- Ask is the page for typing, for mixtape names and cover searches. It sets every colour itself: never use the phone's own pop-ups (AlertDialog), the X320 draws them white whatever the theme says. All of it sits in the top half, clear of TT9. Test: typing (checks the contrast in all three looks).
- TT9's OK first finishes the word that is being typed, and only the next one arrives here.

## 0.5.0
- While a song plays: * puts it on Favourites or takes it off, # opens the list of mixtapes with the last used one chosen (so # then OK). Same keys work on the chosen song of a tape that is only out to look at, and in the song list. # used to be a second Flip key; Flip is on the right soft key only now.
- Shelf: # swaps between albums and mixtapes; Back on the mixtapes goes to the albums. Left soft key there is the mixtape's own menu (change songs, rename, new, delete).
- A mixtape is an Album with folder "mix:..." (Mixes.is). Albums in Mixes are never changed in place, because the painter thread reads them: every change makes a new one with a higher version.
- Taking off the song that is playing lets it finish (Deck.edited, Deck.prune). Songs are found back after their folder is renamed (Mixes.follow).
- Tests: mixtapes, mixHifi, mixDaylight, mixMidnight.

## 0.4.1
- Playing is notification 1 (foreground service), paused is notification 2 (ordinary, clearable, times out after 10 minutes). They must never share an ID: Android 14 removes the foreground flag later on its own thread, and an update with the same ID can inherit it and FLAG_NO_CLEAR. Robolectric doesn't model that, so a test passing with one ID proves nothing.
- One minute after the music stops, the service stops, both players are released and audio focus is given back (`Deck.rest`). Leaving the app while paused releases the players at once. Playing again reopens the song at the same place.
- A short interruption that never ends (transient focus loss) held the service forever. Now it ends after a minute, except during a call.
- A paused tape on screen isn't redrawn. Test: quietWhenPaused.

## 0.4.0
- Themes: Midnight, Hi-Fi, Daylight (menu, Theme). Scene.MIDNIGHT/HIFI/DAYLIGHT: each has its own light, reflections and background in the shaders; Scene.rack() draws all of Hi-Fi (rack, table, metal deck, needles: left is bass, right is treble). Hud.a() turns Midnight's colours into the others'. In Hi-Fi the shelf is a stack, so Up/Down go one tape and Left/Right five.
- "Save in the album folder too": the folder picker's choose button can't be reached with a D-pad on the X320, so Android 11+ uses the All files access switch instead (MANAGE_EXTERNAL_STORAGE). Covers.beside only ever adds a new cover.jpg. Turning it on also copies covers found earlier. Android 10 and older keep the picker.
- Paused, the notification was meant to be dismissible (did not hold on the phone, see 0.4.1). Launchpad shows "is still using this one" while Android's isClearable() is false. After a dismissal it stays away until music plays again.
