# Ark-Link for Android

Ark-Link connects Ark-am’s Pebble watch apps to Android under the package ID `com.arkam.companion`. Pair the watch with the [Pebble app from Core Devices](https://play.google.com/store/apps/details?id=coredevices.coreapp). Install or update the watch apps, then turn on the matching apps in Ark-Link. You choose each app manually. Opening Ark-Link does not prompt for permissions.

| Watch update | Setup | Optional access |
| --- | --- | --- |
| [Phone Dialer 1.2.0](../phone-dialer/) | Phone calls to dial or redial | Contacts for names, favorites and photos. On Android 12+, approve the Android watch profile for call status, mute, hang-up and audio switching. Android 9+ can also enable unlinked hang-up, which affects the foreground call. |
| [Phone Sound Mode 1.1.0](../phone-sound-mode/) | Do Not Disturb access to change the ringer | None |
| [Phone Voice Commands 1.2.0](../phone-voice-commands/) | Media, volume and flashlight need no runtime prompt. Pebble handles dictation. | Contacts for names, Phone calls for dialing, and an Android 10+ device link for opening timers, maps, text drafts and other apps from the background. |

Android grants permissions to the entire package. `Access` also requires an enabled watch app, a supported feature and explicit consent stored under that watch app’s UUID. Turning an app off clears its choices. To revoke a system permission for all watch apps, open Settings in Ark-Link. Android grants normal permissions for audio settings and alarm intents at install time.

The launcher shows only supported apps. `WatchService` pins PebbleKit 2 to the official Pebble phone package and dispatches by UUID. Unknown or disabled UUIDs receive a negative acknowledgement. Phone Dialer stores up to 50 outgoing watch dials in private storage. Clear them under Settings. Texts open as drafts on the phone. This release requests no system call history, SMS, internet or microphone permission. See the [privacy policy](https://ark-am.com/ark-companion/privacy.html).

## Link your watch

Tap **Link** beside **Call controls** in Phone Dialer or **Watch link** in Phone Voice Commands. If Android already has a suitable link, choose **Allow** to use it for this feature. Otherwise, on Android 12 or later you have two options.

- **Paired devices** works even when a connected Pebble is no longer discoverable. Allow Nearby devices access. If one device looks like a Pebble or Core watch, Android asks you to confirm it. To choose a different watch, cancel and select **Paired devices** again. If several watches match, Ark-Link lists them first and shows the other devices below.
- **Find watch** asks Android to search for a discoverable Pebble or Core watch without giving Ark-Link Nearby devices access. Try this if your watch is missing from the paired list. On Android 10 and 11, Voice Commands uses this search alone.

Only Phone Dialer requests the Android watch profile. Approve it to use call controls with either option. If linking fails, check the message under **Link** for the reason and how to try again.

## Appearance

In Settings → Appearance, choose **System** to follow the phone’s theme or select **Light** or **Dark** to keep a fixed theme. The choice is stored on the phone. Short transitions help you follow changes between screens. Turn on **Remove animations** in Android settings to disable motion.

To check a release, switch themes, return to the home screen, open a watch app and restart Ark-Link. Verify that the chosen theme persists, System responds to changes in the phone’s theme, and navigation works with animations disabled.

## Build

Use the Gradle wrapper, Android SDK 36 and Build Tools 36.0.0. On this Mac the bundled Android Studio JDK works.

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export PATH="$JAVA_HOME/bin:$PATH"
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleDebug
```

The original projects under `phone-*/android` remain for historical builds. All changes to the shared Play app belong here.

## Production release

Version 1.0.4 uses version code 5. The production bundle is `Ark-Link-1.0.4-production.aab`. The Play title and Android launcher label are both **Ark-Link**. The seventh store screenshot shows **Dark** selected in Appearance.

1. Back up `.signing/upload.p12` and `.signing/upload.properties` privately in encrypted storage. They are ignored by Git and excluded from both ZIPs. Restore this same pair on a new build machine. The setup script was used once to generate the upload key. Do not generate a different key for future versions. Google Play manages the distribution key.
2. For a new release, increase the version in `app/build.gradle.kts`. Settings reads the version from BuildConfig. Update the Play Console instructions, listing, release notes, watch descriptions and version-specific reviewer notes. Update the in-app privacy text as needed, then run `python3 tools/policy.py` to render the same policy for the website.
3. Install Clay with `npm ci` in the Phone Dialer and Phone Voice Commands directories if needed. Run `python3 tools/build-watches.py` with the Pebble SDK available. This builds and verifies the three PBWs. Move older PBW versions out of `watch-output/` before a version change.
4. Git ignores the Play icon, feature graphic and store screenshots. After a fresh checkout, run `node tools/artwork.cjs` with `sharp` and `@napi-rs/canvas` available to regenerate the graphics. Create `store-screenshots/` and capture the signed app in light and dark modes. Save four to eight opaque RGB images at 1080 × 1920, numbered from `phone-1-watch-apps.png` onward. Match the order in `listing/alt-text.txt` and update that file if the screenshots change.
5. Run `./release.sh` from here. With a populated cache, `./release.sh --offline` works. The script runs tests, lint, R8, bundletool validation, signing and artifact checks. It checks the APK certificate, verifies bundle entries, native alignment and image sizes, and writes two ZIP files in `release-output/`.
6. Use the Play Store ZIP with the upload extension. Open the kit’s README and use the single AAB in its release-output folder for Production. The kit includes listing/store-listing.md, listing/first-release.md, the two store graphics and the numbered store-screenshots folder. Review account eligibility, territories, audience and Data safety with the publisher. The separate APK and mapping file are local records. The signed AAB includes the mapping.
7. The [PebbleKit package list](https://github.com/pebble-dev/PebbleKitAndroid2#reference-your-app-in-the-watchapp) in an old watch app only names its former Android companion. Coordinate all three Pebble Store updates with Play availability. Then use the website files from the second ZIP to switch the public page to the Play badge. The privacy page is already live.

## Verification on a paired phone

Use a non-emergency number you control. Check keypad dialing with Contacts off, then favorites, a photo, linked audio controls, a single hang-up and clearing Recents. Confirm that Sound Mode can switch to vibrate and restore normal while the other apps are off. On a microphone-equipped watch, check a media command, ambiguous contact selection, cancellation and a text draft. Check that disabling one app blocks its messages even when another app retains the same Android permission. Verify device linking with your exact Pebble model and Android release.

## Add a watch app

Register its stable UUID, title, link, icon and permitted capabilities in `WatchApp`. Add a handler and a routing case in `WatchService`. Recheck access immediately before sensitive actions and replies. Add the feature explanation and its narrow permission flow in `AppActivity` if needed. Keep the package ID, provide new capabilities only to the apps using them, and update the manifest, watch package metadata, build script, packaging checks, tests and disclosures together.
