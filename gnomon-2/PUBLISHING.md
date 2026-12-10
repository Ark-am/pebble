# Gnomon 2 publishing files

## Release

Title: **Gnomon 2**  
Type: **Watchface**  
Author: **ark-am**  
Version: **1.2.0**

UUID: `c48a1c35-5c23-4575-9873-06e3b1032345`

| File | Purpose |
| --- | --- |
| `build/gnomon-2.pbw` | Installable release bundle for Aplite, Basalt, Chalk, Diorite, Emery, Flint, and Gabbro. |
| `gnomon-2-icon.png` | Store icon with transparency. |
| `store/screenshots/` | Light and dark screenshots for each supported platform. |

The PBW is generated output and is ignored by Git. Rebuild with `npm ci`
followed by `pebble build` from this directory.

## Release notes for 1.2.0

On colour Pebbles, the weather icon now shows conditions in colour, and the
temperature changes from blue on cold days to red on hot ones. The colours
work in both Celsius and Fahrenheit. Open **Weather colours** in the watchface
settings to keep the temperature in the dial’s text colour or switch back to
the classic icons.

## Store description

Gnomon 2 brings a classic analog dial to Pebble, with tapered hands, a minute track
that follows the screen, and a choice of turned classic or upright modern hour
numbers.

See local weather, the date, and battery and connection status at a glance.
Tap the watch to cycle through steps, distance, active calories, active minutes,
sleep, and heart rate where supported. Health data is unavailable on Aplite.

Choose a light or dark background, personalize the name on the dial, select
Celsius or Fahrenheit, and optionally enable a second hand. A disconnect alert
respects Quiet Time. Weather uses the paired phone's location and requires
internet access; no weather account or API key is needed.

## Verification and submission

- `pebble build` passed using Pebble Tool 5.0.40 and SDK 4.33.1 for all seven platforms.
- Both companion JavaScript source files passed `node --check`.
- The bundle contains all seven watch binaries and the bundled JavaScript;
  its ZIP integrity check passed.
- Open the existing Gnomon 2 listing in the developer dashboard, add a release,
  upload `build/gnomon-2.pbw`, and paste the release notes above.

Screenshot framing and asset collections follow the
[Pebble submission guide](https://developer.rebble.io/guides/appstore-publishing/preparing-a-submission/)
and [asset guide](https://developer.rebble.io/guides/appstore-publishing/appstore-assets/).

## Icon provenance

Created using the built-in ImageGen tool with this prompt:

> Use case: logo-brand
> Asset type: square Pebble app-store icon for the Epoch analog watchface.
> Primary request: Create one polished, minimal icon of a classic analog watch dial. Ivory-white circular dial, charcoal thin minute marks, longer hour marks, elegant tapered charcoal leaf hands pointing to 10:10, a small teal centre hub and subtle teal detail. A clean charcoal circular outline. The clock fills roughly 78 percent of the square with generous clear margins. Flat, crisp vector-like artwork, strong legibility at small sizes, understated and timeless. No watch strap, no phone, no typography, no letters, no numbers, no complications, no extra symbols, no shadows, no gradients, no watermark. Fully transparent background outside the dial. One icon only, square composition.
