# T9Tools

The app store for the T9Tools apps: pictures, descriptions, installing and updating, all on the phone itself. It looks like the website, riddlesdumbapps.github.io. Made for the Sonim XP3+ 5G (X320) and its keys: D-pad, OK, Back and the three soft keys. It can also install the T9Tools apps that aren't on the phone yet, and two apps by other makers that work well on it: the [TT9 keyboard](https://github.com/sspanak/tt9) and [Parakeetype](https://github.com/theScrabi/Parakeetype), straight from their own pages.

## How it works
1. `updates.txt`, at the top of this repository, lists the newest version of every app. The app fetches it when it's opened and once a day (or week, or never).
2. "Update all" downloads what's newer than what's on the phone. A download that breaks off goes on where it stopped.
3. Each file has to match the size and SHA-256 in the list, be the right app and version, and be signed with its maker's key. Those keys are in `Trust.java`, inside the app, so not even someone who could change the list could get anything else installed.
4. Android installs it. It asks the user the first time for each app; after that it usually doesn't (Android 12 and up).

Nothing is ever sent, apart from the requests for these files.

## The store

The front page lists every app like the website's page with all the apps: the drawn phone with the app on it, its icon, name and one line. Up and Down go from app to app, and each app's key on the website (1 to 9, star and 0) jumps to it. An app's page has its own colours, its pictures (OK opens one over the whole screen), the full description and what's good to know. "My apps" on the left soft key is the short list with what's installed and what's new.

The words and pictures are in `store/`, one text file per app, and `make-updates.py` puts them in `updates.txt`. So a new picture or a better description reaches phones without a new version of this app. The words are: `app`, `key`, `tag`, `colors` (top, bottom, text, text on the button), `game`, `icon`, `line`, `intro`, `pic <file> <caption>`, `feat <title> | <words>` and `note`. Pictures are WebP, 480x854, icons 144x144. After changing one, run `store/name.py`: a picture's name ends in a piece of its checksum, and phones keep it for good under that name.

"Install all T9Tools apps" leaves out the apps by other makers unless they're ticked. Android asks about each new app once. Afterwards the app offers to open what needs setting up (`TIPS` and `tip` in `make-updates.py`); Launchpad comes last and its own setup does the home screen and notification access.

The lettering is Archivo and, for the games, Jersey 10, both under the SIL Open Font License (`assets/FONTS.txt`). The pictures of TT9 and Parakeetype come from their makers' own pages.

## First install
From a computer, like the other apps, and with the switch Android wants turned on at the same time:

    adb install -r T9Tools-2.1.apk
    adb shell appops set com.t9tools.updater REQUEST_INSTALL_PACKAGES allow

Without the second line the app opens Android's own screen for it. On a plain Android 14 that screen's switch can't be reached with the arrows, only with a Tab key. Apps put on with `adb install -r -i com.t9tools.updater <file>.apk` can be updated without a question from the start.

## Publishing an update
Publish a release here with the APK in it, named like `To-Do-1.8.apk`. That's all: `.github/workflows/updates.yml` then rewrites the list, usually within minutes. To say what's new, put a line like this in the release's text:

    - To-Do 1.8: lists can have their own colour

Use a colon after the version. More lines can go under it, indented and starting with a dash. A file signed with the wrong key stops the list from being changed.

Or without the website: commit and push the app's source first, then

    python3 updater/publish.py send to-do-1.8 "To-Do 1.8" notes.md To-Do-1.8.apk

This checks the files (right key, higher version code, a line about what's new) and sends them on a branch named `publish/to-do-1.8`. `.github/workflows/publish.yml` checks them again, makes the release, deletes the branch and updates the list. It's public at once. An APK over 90 MB is sent in parts and put together again there. Other big files, such as the starter kit, still need the website. These releases are not marked as the latest one, because the games page links to that for Dumb Mining.

### Betas
A pre-release is a beta. It goes into `betas.txt`, which T9Tools 2.1 and newer read once "Beta apps" is turned on in Settings; nobody else sees it there, but the release itself is public. Send one with `--beta`:

    python3 updater/publish.py send --beta atlas-0.1.0 "Atlas 0.1.0 beta" notes.md Atlas-0.1.0.apk

An ordinary release with the same version code or a higher one ends the beta.

By hand: `python3 updater/make-updates.py`, then commit `updates.txt`, `betas.txt` and `updater/seen.json`.

A new app of ours gets in by itself; give it a name and a few words in `APPS` in `make-updates.py`. An app by another maker needs a line in `Trust.java`, one in `OTHERS` and one under `queries` in the manifest, so also a new version of this app.

## Code
- `core/` the screens, plain Java with no Android code; `android/` the phone side: `Net` (downloads), `Work` (updating), `Daily` (the daily look and its notification), `Phone` (what's installed), `Pics` (the store's pictures)
- `build.sh` builds the APK. `KEYSTORE=<file> KEYPASS=<password> ./build.sh`
- `test.sh` runs the checks on a computer and leaves pictures of every screen in `out/shots`
- New version: raise `versionCode` and `versionName` in the manifest and `VERSION` in `App.java`
