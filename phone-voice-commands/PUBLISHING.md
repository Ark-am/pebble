# Phone Voice Commands publishing files

## Release 1.2.0

Use [Ark-Link](../ark-link/) for Android. From this directory,
run `python3 ../ark-link/tools/build-watches.py` to build and verify
all supported watch platforms. Once Ark-Link is available on Google
Play, use the PBW, release notes and store description under
`../ark-link/watch-output/` to update the existing watch listing.

## Release 1.1.1 archive

The rest of this file documents the previous standalone Android release.
Use these instructions only with the matching 1.1.1 sources.

| Field | Value |
| --- | --- |
| Title | Phone Voice Commands |
| Type | Watchapp |
| Author | ark-am |
| Version | 1.1.1 (Android versionCode 3) |
| UUID | `01430625-332e-46aa-b212-89d36377c0a5` |
| Android package | `com.arkam.pebblevoicecommands` |

| File | Purpose |
| --- | --- |
| `dist/phone-voice-commands-1.1.1.pbw` | Watch app for Basalt, Chalk, Diorite, Emery, Flint and Gabbro. Aplite has no microphone and is not a target. |
| `dist/phone-voice-commands-1.1.1-android.apk` | Android companion for direct installation. The watch contact picker requires this update. |
| `dist/SHA256SUMS.txt` | Checksums of the two files above. |
| `phone-voice-commands-icon.png` | 1254 × 1254 RGBA store icon with transparency. |
| `phone-voice-commands-icon.svg` | Source of the icon. |
| `store/icon-large-144.png`, `store/icon-small-80.png` | The icon at the dashboard's recommended large (144 × 144) and small (80 × 80) sizes, cropped to the artwork so it stays legible. |
| `store/screenshots/` | Four screenshots for each watch, named by watch model (for example `pebble-time_3_which_one.png`), native size without a watch frame: `1_timer`, `2_quick_commands`, `3_which_one` and `4_did_you_mean`. Pebble Time, Time Round, 2, 2 Duo and Round 2; none yet for the Pebble Time 2 (Emery). |
| `phone-voice-commands-screenshot.png` | The Pebble Time timer screenshot, for the README. |

`build/` and `dist/` are generated and ignored by Git. To rebuild them, from
this directory:

```sh
npm ci
pebble build

cd android
./gradlew assembleDebug testDebugUnitTest lintDebug
cd ..

mkdir -p dist
cp build/phone-voice-commands.pbw dist/phone-voice-commands-1.1.1.pbw
cp android/app/build/outputs/apk/debug/app-debug.apk dist/phone-voice-commands-1.1.1-android.apk
(cd dist && shasum -a 256 *.apk *.pbw > SHA256SUMS.txt)
```

Gradle needs JDK 21 or newer; Android Studio's bundled JDK works:
`export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`.

## Android companion signing

Like Phone Dialer, the APK is a sideload build signed with the build machine's
Android debug key (certificate SHA-256
`c481f15e86e829c632d78d486c30fc8a047fde7644483f4532df41990a30623d`).
Updates install over it only when built on the same machine; a build signed
with any other key needs the old app uninstalled first, which resets its
permissions and Pebble link. Google Play would need a private release key
and a review of the SMS, Phone and Contacts permissions.

Before each new APK, increase `versionCode` and `versionName` in
`android/app/build.gradle.kts`, and `version` in `package.json` for the PBW.

## Store submission

1. Host the APK at the companion link the store description gives,
   https://ark-am.com/projects/pebble-apps. The PBW's `companionApp.android.url`
   in `package.json` points to https://github.com/ark-am/pebble-phone-voice-commands;
   make sure that page exists or change it to the same link and rebuild.
2. Publish the watch app, either through the developer dashboard with the
   PBW, `STORE_DESCRIPTION.txt` and the artwork above, or with the Pebble tool:

   ```sh
   mkdir -p build/screenshots
   for pair in pebble-time:basalt pebble-time-round:chalk pebble-2:diorite \
               pebble-2-duo:flint pebble-round-2:gabbro; do
     for shot in store/screenshots/${pair%%:*}_[1-4]_*.png; do
       cp "$shot" "build/screenshots/${pair##*:}_${shot##*/${pair%%:*}_}"
     done
   done
   pebble publish --non-interactive --no-gif-all-platforms \
     --description "$(cat STORE_DESCRIPTION.txt)" \
     --icon-large store/icon-large-144.png \
     --icon-small store/icon-small-80.png \
     --screenshots build/screenshots/*.png \
     --release-notes "When several contacts match a call or text, you can now pick the right person on your watch. Update the Android companion to 1.1.1 to use this feature. Longer replies fit better on round watches, and quick commands now preserve accented characters and other scripts."
   ```

   `--screenshots` only works with `--non-interactive`, and each file name
   must start with its platform, so the screenshots, which are named after
   the watches, are first copied under their platforms' names. Set the category on the dashboard, or pass
   the store's key with `--category`. The release stays hidden until it is
   published, unless `--is-published` is passed.

## Verification

- `pebble build` passed with Pebble Tool 5.0.40 and SDK 4.33.1 for all six
  platforms. The PBW passed a ZIP integrity check, and its `appinfo.json`
  has the UUID, version 1.1.1 and the companion package above.
- `./gradlew assembleDebug testDebugUnitTest lintDebug` passed all 51 unit
  tests. Lint reported no errors and four warnings about newer dependency,
  build tool and SDK versions.
- `apksigner verify` passed (APK Signature Scheme v2).
- The screenshots are emulator captures of the watch app with the default
  settings and dark theme. The timer shot runs the "Set a timer for 5
  minutes" quick command, which shows the same quoted text as dictating it
  (the emulator's `pebble transcribe` hands out queued transcriptions out of
  order). The phone's replies are the texts the companion sends ("Timer: 5
  min", a **Which one?** list for "Call Sam", and "Pause the music" for the
  misheard "Paws the music"), delivered with `pebble send-app-message`. The
  Emery emulator fails every install on the build machine, so there is no
  Pebble Time 2 screenshot yet.
- Not yet tested on a physical watch and phone, or uploaded to the store.

## Icon provenance

Drawn as SVG to match `../phone-dialer/phone-dialer-icon.png` and
`../phone-sound-mode/phone-sound-mode-icon.png`: the same charcoal phone with a
transparent screen, a teal microphone, and an amber speech bubble with a voice
waveform in place of Phone Dialer's clock badge. Rendered to PNG with headless
Chrome; the store sizes were cropped to the artwork and resized with ImageMagick.
