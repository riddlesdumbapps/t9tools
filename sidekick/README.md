# Sidekick
Ask a question on a keypad phone and get a short answer in big text. Part of T9Tools by riddlesdumbapps. Voice first: one press, talk, and it searches when you stop. D-pad, OK and soft keys only. No ads and no account needed. Android 7 and up; designed for the Sonim XP3+ 5G (X320).

## How it finds answers
- **Without a key:** Tavily's free web search writes a short answer (keyless mode, with a small shared limit).
- **With a free Gemini key:** Gemini decides whether a question needs the web. If it does, Tavily searches, and Gemini writes the answer from the results. `Engine.java` tries several small free models and asks Google for a current list if they've all been retired.
- If one service is down or out of free questions, the other one answers, and the app says so with the error code.

## Voice
`Ear.java` hears when someone starts and stops talking. It ignores the low rumble of a road, keeps measuring the background while someone talks, and only counts sounds that have the pitch of a voice and are about as loud as the person has been so far. It waits 1.3 seconds of quiet, or 1.65 when it's noisy. After 7 seconds it gets stricter, so a radio can't hold the microphone open. Settings, Ignore background, makes it stricter from the start. That only applies when Gemini listens, because voice apps decide for themselves when to stop. The recording goes to Gemini to be written down and is never saved on the phone. Settings, Listen with, lists every voice app on the phone that others can use, both background services and apps that open their own window. They need microphone permission of their own. The microphone is only on between pressing Speak and the end of the question.

A soft bell, made in `Ear.bell`, goes low to high just before the microphone opens and high to low when it closes. The first one rings before recording starts, so it's never part of the recording. It can be turned off.

Answers are read out by Sidekick's own voices, Woman (the usual one) and Man, which are made on the phone with no internet. Settings, Reading voice, lists them with the phone's own voice and any voice apps: OK plays one, OK again keeps it. `Voicebox.java` copies the chosen voice out of the app, gets it ready while the person is asking, and makes one sentence while the last one plays. `Engine.spell` writes out times, dates and phone numbers so they're read properly. If a voice can't start, the phone's own one reads instead. When to read: never, when the question was spoken (the default), or always. `Engine.aloud` turns signs and lists into something that sounds right.

## Colours
`Skin.java` works out a whole Material You palette from one colour. Writing and background always differ enough in lightness to read, in light and dark.

## Keys
Each person uses their own key. Never build one into the app. `Door.java` shows a page on the phone's own Wi-Fi so the key can be pasted from a tablet or computer. The phone goes through it in three steps and moves on by itself when the page is opened. The page only runs while that screen is open and asks for a four-digit code. The page isn't encrypted, so use it on a home network, not public Wi-Fi. `Vault.java` keeps keys encrypted, and they are never in the save file.

## Good to know
Google's terms say its API is for people 18 and over. On the free plan, Google may use questions to improve its products and people may read them. Answers can be wrong.

## The built-in voices
`engine/` is the Java side of sherpa-onnx 1.12.26, `lib/` its Android libraries, and `assets/voices/` the voices; ABOUT.txt there lists sources and licences. In short: free to share with credit, not for sale, and anyone given the app must be able to get this source code (eSpeak NG is GPL). To add a voice: take a `vits-piper-en_US-*-medium` file from the sherpa-onnx tts-models release, run `tools/halve.py` on its .onnx, put the .onnx and tokens.txt in `assets/voices/`, and add it to `OWN` in `App.java` and, if it's quiet or loud, to `Engine.louder`. Stay on sherpa-onnx 1.12: version 2 no longer includes eSpeak and can't read these voices.

## Building
`./build.sh` makes the APK and `./run.sh` runs the tests and screenshots. The tests use stand-ins for Google and Tavily.

`phonetest/BoxTest.java` runs the real app and voices on a simulated Android 14 phone (Robolectric 4.16.1, with the linux-x64 native library from the same sherpa-onnx release on java.library.path). `test.sh` doesn't run it.

## Signing
Set `KEYSTORE` and `KEYPASS` to your own key (alias `app`) before running `build.sh`. Without them it signs with a throwaway test key, and that APK will not install over an official one. Never commit a keystore or password.
