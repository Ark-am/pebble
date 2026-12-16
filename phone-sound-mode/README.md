# Phone Sound Mode for Pebble

A deliberately small Pebble watch app with three actions:

- Vibrate
- Normal
- Silent

The watch app sends the selected mode to [Ark-Link](../ark-link/).
The companion changes Android's ringer mode and returns the result to the watch.

## Requirements

- A Pebble-compatible Android companion app with PebbleKit Android 2 support
  (the current Pebble/Core app is supported).
- Android 7.0 or newer.
- [Ark-Link for Android](https://play.google.com/store/apps/details?id=com.arkam.companion).
- The user must grant **Do Not Disturb access** once. Android requires this for
  reliable transitions into and out of silent mode.

There is intentionally no PebbleKit JS component. Pebble routes AppMessages to
the native Android companion app declared in `package.json`.

## Build the watch app

From this directory:

```sh
pebble build
```

The installable bundle is created at:

```text
build/phone-sound-mode.pbw
```

## Install and use

Phone Sound Mode 1.1.0 uses [Ark-Link](../ark-link/). The project
in `android/` serves older watch builds. Install Ark-Link and update
the watch app through the Pebble app. In Ark-Link, enable **Phone
Sound Mode** and allow **Do Not Disturb** access. Open **Phone Sound Mode**
on the watch and choose one of the three modes. A short vibration confirms
the change. The app returns to the watchface after one second. If it fails,
the app stays open and shows why. If the phone does not answer within 10
seconds, select the same mode again to retry.

## Publishing

Run `python3 ../ark-link/tools/build-watches.py` to build all three watch
apps, verify the companion metadata and stage the updated store descriptions.
Publish the PBW on the existing listing once Ark-Link is available
through Google Play.

```text
Watch UUID:      9e7fbef8-d934-4538-ae25-11f29029b3a4
Android package: com.arkam.companion
```
