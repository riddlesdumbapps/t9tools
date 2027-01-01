# Atlas 0.1.0 (beta)

Offline maps and directions for the Sonim XP3+ 5G (X320), by keypad only. Part of T9Tools by riddlesdumbapps.
Package com.t9tools.atlas. Our own screens (the `atlas/` folder) on the CoMaps map engine (Apache 2.0).

## What's here
- `atlas/`: our Android module, plain Java. Goes in `android/atlas` of the CoMaps source.
- `engine.patch`: our small changes to CoMaps itself:
  - only the `:sdk` and `:atlas` modules are built (CoMaps' own app isn't included);
  - a practice drive can be started away from where you are, and stopped (`LocationHelper`, `routing_session`);
  - "Nearby" on a map zoomed far out means near the user (`libs/search/processor`).
- `build.sh`: the build command.

## Rules for the app
- Everything works without touch. Back is the phone's Back key, never a soft key.
- On the map: arrows move, # zooms in, * zooms out, OK or the middle soft key picks what's in the circle.
  Left soft key Search, right soft key Menu. 0 is where I am, and 1 to 9 do the same as the Menu numbers.
- Everything is drawn on one Canvas in units of 1/240 of the screen's width, in T9Tools' shared colours.
- Map data is © OpenStreetMap contributors; the map shows it and About says it. Don't remove either.

## Build
1. `git clone https://github.com/comaps/comaps && cd comaps && git checkout 285bba1d`, then fetch the submodules
   (not needed: jndcrash, osmctools, googletest; freetype can come from github.com/freetype/freetype).
2. `git apply engine.patch`, copy `atlas/` to `android/atlas`, and run CoMaps' `configure.sh`
   (needs ICU dev files, uconv, optipng and Qt 6 with qt6-positioning).
3. Put `World.mwm` and `WorldCoasts.mwm` (version 261225) and `data/copyright.html` in
   `android/atlas/src/main/assets/`. Map files are at `<server>/maps/2026.10.27/261225/<Name>.mwm`.
4. Android SDK with NDK 28.2.13676358, platform 36, build-tools 36.0.0 and CMake 3.31.6, named in `android/local.properties`.
5. Set `T9_KEYSTORE` and `T9_KEYPASS`, then `bash build.sh arm64`. Without a key the APK is unsigned. The key is not in
   this archive and must never be. Check with `apksigner verify --print-certs`: the SHA-256 starts 69ae0a8c.
New version: raise versionCode and versionName in `atlas/build.gradle.kts`.

## Test on a simulated phone
`bash build.sh x64` and an Android 11 (API 30) x86_64 emulator at 480x854, 320 dpi. Without KVM it works but is very slow
(set `ANDROID_I_WANT_MY_TCG=yes`; a search takes 30 s). On the "ATD" image run `adb shell setprop debug.hwui.drawing_enabled 1`
after each start, or our screens stay invisible over the map. Push a map to
`/data/media/0/Android/data/com.t9tools.atlas/files/261225/` as root and give it the app's owner.
The x64 build alone may use a plain http map server: set the preference `CustomMapDownloadUrl`.

## What was and wasn't tested
On the simulated phone: map, search, Nearby, routes, the list of turns, live directions, a practice drive, downloading a map
(from a local copy of the server), GPS page, settings, light and dark. Changed after the last simulated run, so unproven:
street names without "[BC 99]", and the map keeping its colours while a route is up (the blue line vanished when it was
restyled; see `mapLook`). Never provable there: the Sonim soft keys, the voice, real GPS, smoothness, the lid, CoMaps' servers.

## Map server
The beta downloads maps from CoMaps' servers, which volunteers run. CoMaps' docs (`docs/DEPLOY_OWN_MAP_SERVER.md`) say a
fork will want its own map server, so settle that with CoMaps, or host our own, before a finished version.
