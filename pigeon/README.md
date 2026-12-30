# Pigeon 0.2.0
A keypad app for Signal messages, for flip phones without touch. An independent app, not made or supported by Signal Messenger. Licence: AGPL-3.0, like the Signal code it is built on. Anyone who gets the APK must be able to get this source.

This is Signal-Android tag v8.40.2 plus one patch. Our screens are in app/src/main/java/org/thoughtcrime/securesms/keypad, the key handling and the pointer in core/ui/src/main/java/org/signal/core/ui/keypad.

## Build
1. `git clone -b v8.40.2 --depth 1 https://github.com/signalapp/Signal-Android && cd Signal-Android`
2. `git apply --index ../pigeon-0.2.0-on-signal-v8.40.2.patch`
3. Needs JDK 17 and 21, the Android SDK (platform android-37.0, build tools 36.0.0, NDK 28.0.13004108) and a local.properties with sdk.dir. Network: Maven Central, Google Maven, build-artifacts.signal.org, dl.cloudsmith.io.
4. `./gradlew --max-workers=2 -Pkotlin.compiler.execution.strategy=in-process -Dorg.gradle.jvmargs="-Xmx10g -XX:MaxMetaspaceSize=1g" :Signal-Android:assembleGithubProdRelease`
   With 16 GB of memory the separate Kotlin process makes the shrinking step run out, hence in-process.
5. zipalign (-P 16 4) and sign the arm64-v8a APK with your own key.

## Test
`./gradlew :Signal-Android:testGithubProdReleaseUnitTest --tests '*KeypadScreensTest*'` drives the screens with keys only and saves pictures in /tmp/keypad-pictures. Run newGroupLooksLikeOurPages by itself: after the others its contact list stays on loading, in the test only. `./gradlew :feature:registration:testDebugUnitTest --tests '*KeypadSignUpTest*'` does the same for signing up.

## Good to know
- Signal builds stop sending about 90 days after the date of the commit they are built from. Move the patch to a newer Signal tag every two to three months.
- The version inside the APK stays Signal's (8.40.2), because Signal's servers read it. Pigeon's own number is in the file name and the About screen.
- One look: colours come from the phone's wallpaper through core/ui values-v31 and are read by both kinds of screens. KeypadBar is the soft key bar, keypad_focus the highlight, KeypadLeftKey puts a page's Next or Done on the left soft key.
- Screens still drawn by Signal get a pointer: right soft key shows or hides it, D-pad moves, OK taps.
