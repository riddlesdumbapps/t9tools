# T9Tools

Apps for keypad phones, made to be used without a touch screen. Everything works with the D-pad, number keys and soft keys. No ads and no accounts of ours. Built for and tested on the Sonim XP3+ 5G (X320); most scale to other keypad phones, but that is untested.

| App | What it does | Version |
| --- | --- | --- |
| [Launchpad](launchpad) | Home screen: a 3x3 grid, quick launch keys, notifications, themes | 1.0.3 |
| [Pigeon](pigeon) | Signal messages, groups and calls with keys only | 0.2.0 |
| [Tapedeck](tapedeck) | Music player with cassettes and mixtapes | 0.5.1 |
| [Weigh-In](weigh-in) | Daily weight, trend chart and goal | 2.1 |
| [To-Do](to-do) | Lists with reminders | 1.7 |
| [Nutrition Buddy](nutrition-buddy) | Food log, barcode scanning, fasting and keto | 4.0 |
| [Pocketbook](pocketbook) | Spending, budgets and receipt scanning | 2.0 |
| [Sidekick](sidekick) | Ask a question out loud, hear a short answer | 1.7.1 |
| [Podbooth](podbooth) | Podcasts in an 80s recording booth, with trending shows and top picks | 0.1.0 (beta) |
| [Atlas](atlas) | Offline maps and directions, with BC Transit times | 0.2.0 (beta) |

The games, Dumb Mining, Dumb Snake and Dumb Bricks, are in [riddlesdumbapps](https://github.com/riddlesdumbapps/riddlesdumbapps).

## Install
The easiest way is the [starter kit](starter-kit): one download that puts everything on the phone from a computer.

Or one app at a time: download the APKs from [Releases](https://github.com/riddlesdumbapps/t9tools/releases) and install them from a computer with `adb install -r <file>.apk`.

## Build
Each folder has its own README and, except for Pigeon, a `build.sh`. Except for Pigeon and Atlas, there is no Gradle and no Android Studio: on Ubuntu, a handful of apt packages named at the top of `build.sh`. Without your own signing key you get a test build, which can't update an official one.

Pigeon is a patch on top of Signal-Android; its README has the steps. Nutrition Buddy's food lists are too big for the repository: `make-lists.sh` rebuilds them, or `get-lists.sh` copies them from the released APK.

## How it was made
These apps are vibecoded: the ideas, testing and feedback are mine, and AI wrote the code.

## Help and ideas
The forum is at [t9tools.discourse.group](https://t9tools.discourse.group).

## Licence
[GPL-3.0](LICENSE), with these exceptions:

- **Pigeon** is [AGPL-3.0](pigeon/LICENSE), like the Signal code it is built on. It is an independent app, not made or supported by Signal Messenger.
- **Atlas** is built on the [CoMaps](https://github.com/comaps/comaps) engine, which is [Apache-2.0](atlas/LICENSE-CoMaps.txt). It is not made or supported by the CoMaps project. Its maps are © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors. Its bus times come from [BC Transit's open data](https://www.bctransit.com/open-data/terms-of-use/); BC Transit did not make or check it.
- **Sidekick's woman's voice** (hfc_female) is CC BY-NC-SA 4.0: free to share with credit, not for sale. [Sources of both voices](sidekick/assets/voices/ABOUT.txt).
- **Nutrition Buddy's food lists** contain information from [Open Food Facts](https://world.openfoodfacts.org) and are under the [Open Database License](https://opendatacommons.org/licenses/odbl/1-0/).
- **Podbooth** shows charts and search results from Apple Podcasts. It is not made or supported by Apple, and the podcasts belong to their makers.
- Fonts, icons and libraries made by others keep their own licences, in each app's `licenses` folder or README.

Sonim, Signal, Android and other names belong to their owners. T9Tools is not connected to them.
