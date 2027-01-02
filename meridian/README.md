# Meridian

A clean analog watchface that shows everything the watch can report in four
complications around the dial. Each position can show any of them, or nothing,
from the settings; by default they are:

| Position | Shows |
| --- | --- |
| 12 o'clock | Current temperature (°C or °F) and conditions for the phone's location |
| 3 o'clock | Date and day of the week |
| 6 o'clock | Today's health data: steps, distance, active calories, active minutes, sleep, and heart rate (on watches with a sensor). **Tap the watch** to cycle through them. |
| 9 o'clock | Battery percentage and gauge (red when low, green while charging), plus alerts for a disconnected phone and Quiet Time |

**Positions** in the settings moves them round to 10, 2, 4 and 8 o'clock, in
that order: what was at 12 goes to 10, 3 to 2, 6 to 4 and 9 to 8. The name on
the dial then has the space at 12 to itself.

The watch vibrates twice if the phone disconnects, except during Quiet Time.
Aplite has no health data, so its health position shows the month and year.

Below the 12 o'clock marker the dial shows a name, "PEBBLE" by default. Set
any text under **Name on the dial** in the settings, or leave it empty to show
no name. Long names are cut off with "…". When nothing is shown at 12
o'clock, the name moves down into that space. **Name size** makes it
small, medium or large, and **Bold name** makes it bolder. Where a size does
not fit between the numbers and the information, the next smaller one that fits
is used instead.

On rectangular watches the minute track follows the edge of the screen; on
round watches it follows the circle. Turn off **Show minute lines** to leave
only the hour marks. When a Timeline Quick View appears, it covers the bottom
of the dial, which stays the same size and in the same place.

**Accent colour** is used for the date, the 12 o'clock marker (or the 12) and
the second hand with its centre. **None** draws them like the rest of the face,
white on the dark background and black on the light one.

**Hour numbers** shows all of them, every 2nd (2, 4, 6…), every 3rd (3, 6, 9
and 12) or none. Turn off **Show 12, 3, 6 and 9** to leave those four out of
them. Where one of the four shows next to information, the information (and
the name, at 12) moves in to make room.
**Hour number size** makes the numbers small, medium or large.
Where the 12, the name and the information do not all fit, as with large
numbers on the 144 by 168 screens or on a turned rectangular dial, the name is
left out. Information at 10, 2,
4 and 8 makes room for those numbers too, but where it would be pushed
together in the middle (medium and large numbers on the 144 by 168 screens,
large ones on Chalk) those four are left out instead.

The whole face can be turned to suit how the watch is worn: set **Rotate the
dial** in the settings to an angle up to 180 degrees either way, in steps of
5. The hands turn with the dial, so a turned face can look like it shows the
wrong time, mostly on rectangular watches, where the text stays upright. On
round watches (Chalk and Gabbro, the Pebble Round 2) the face turns as one
piece: the ticks, 12 o'clock marker, hour numbers, information, icons and
hands, with the text turned too. The ticks, marker and hands are drawn at the
angle directly, so they stay smooth. Pebble cannot draw turned text, so each
hour number and each piece of information (with its icons) is drawn upright,
copied into a small image, and drawn back turned in its place, each pixel
blending its nearest neighbours so the edges stay soft. With the watch's 64
colours the text is still a little less crisp than upright text. On
rectangular watches the ticks, numbers, information and hands move around the
dial and the text stays upright.

## Weather

The companion JavaScript runs in the Pebble phone app. It asks the phone for
its location and fetches the weather from [Open-Meteo](https://open-meteo.com/),
which needs no account or API key. The watch requests an update every 30
minutes and keeps the last reading if the phone is unavailable. When no
position shows the weather, the phone does not ask for the location at all.

## Second hand

**Second hand** in the settings shows it never (the default), always, or for a
minute at a time: from a tap on the watch or a flick of the wrist, and when
the face opens. Another tap starts the minute again. Drawing the face every
second is what uses the battery, so between those minutes the face updates
once a minute, as it does without a second hand. A tap also moves the health
data on, where that is shown.

## Hands

**Hour and minute hands** in the settings chooses their shape:

| Style | Shape |
| --- | --- |
| Tapered (default) | slim points, widest at the centre |
| Dauphine | long kites with a light side and a dark side |
| Leaf | fine stems that swell into a slender leaf |
| Baton | straight bars with an inlay down the outer half |
| Breguet | fine needles, each with an open ring near the tip |

On black and white watches the dark side of the Dauphine hands is left open.
On the smaller screens only the Baton's hour hand is wide enough for the inlay.

Each shape is a short list of points in `hand_side()` in `src/c/main.c`.
Drawing the hands uses most of the watch's small app stack. Chalk runs out
first and shows "not responding", so test any change to them there.

## Font styles

Two settings choose the fonts: **Hour number font** and
**Information font** (the weather, date, battery and health information). Each offers:

| Style | Font |
| --- | --- |
| Default | the watch's own Gothic |
| Serif | IBM Plex Serif |
| Rounded | Varela Round |
| Mono | DM Mono |

The bundled fonts are in `resources/fonts`, under the SIL Open Font License
(the `OFL-*.txt` files there). Pebble's own fonts are very narrow, so the
others are sized by `tools/make_fonts.py` to match their capital height
without running much wider, and the layout still fits; where space is tight
they come out a little smaller. Each piece of text and the font it normally
uses are listed in `tools/fonts.json`. After changing either, regenerate the
font resources (it needs Python with Pillow):

```sh
python3 tools/make_fonts.py
```

It rewrites the font entries in `package.json` and `src/c/font_styles.h`.
Drawing text in a bundled font needs more of the watch's small app stack
than Pebble's own fonts, so keep large local variables out of the drawing
code's path to the text.

## Shine

Turn on **Shine** in the settings and light seems to catch the whole face as
the wrist turns. One light moves round the dial, towards whichever side of
the watch is raised, like the highlight on a domed glass:

- a streak runs round the rim, thickest and brightest in the middle, with a
  fainter one opposite
- the hour mark it passes sparkles, or turns grey on the light background
- each hand shows a lit side and a shaded side, which swap over as the light
  goes round; the fine Breguet hands brighten and dim as a whole

The light fades in as the watch moves and out after about three still
seconds. Turned away from face up, the face goes back to plain at once.

While the watch is still, the face checks the accelerometer twice a second.
Movement switches it to about eight updates a second until the watch is
still again, so Shine mostly costs battery while the wrist is moving with
the face turned up. It is off by default, and only colour watches have it;
the setting is hidden on black and white ones.

Shine used to be two settings, Shine and Rim glint. Whoever had either one on
now has Shine on.

How readily the shine starts, how far the light moves for a given tilt and how
soon it fades are set by the `SHINE_*` constants in the "Motion" section of
`src/c/main.c`; the streak's length is `STREAK_HALF` in the "Shine" section.

## Build

From this directory:

```sh
pebble build
```

The installable bundle is created at `build/meridian.pbw`.

## Test in the emulator

```sh
pebble install --emulator basalt --logs   # rectangular, colour
pebble install --emulator chalk           # round
pebble install --emulator aplite          # black and white, no health
pebble install --emulator emery           # large rectangular
```

Useful checks in a second terminal:

```sh
pebble emu-battery --emulator basalt --percent 15          # low battery (red)
pebble emu-battery --emulator basalt --percent 60 --charging
pebble emu-bt-connection --emulator basalt --connected no  # disconnected alert
pebble emu-steps --emulator basalt 8432                    # set today's steps
pebble emu-heart-rate --emulator emery 72                  # heart rate (emery)
pebble emu-tap --emulator basalt                           # cycle health metric
pebble emu-set-timeline-quick-view --emulator basalt on    # Quick View over the dial
pebble emu-accel --emulator basalt custom swivel.txt       # move the light (Shine on)
```

For Shine, `swivel.txt` holds one accelerometer reading per line as `x,y,z`
in thousandths of g, for example `0,0,-1000` for face up, then readings that
swing x between about -300 and 300. The face only shines while the
readings keep changing, so take screenshots while they play.

The emulator's location lookup may fail, in which case the weather shows
`--°` until a location is available.

Disconnecting Bluetooth also cuts the SDK's own link to the emulator, so check
the alert in the emulator window rather than with `pebble screenshot`. If later
commands time out, run `pebble kill` and install again.

## Install

Install `build/meridian.pbw` through the Pebble phone app, or directly from a
computer on the same network as the phone:

```sh
pebble install --phone <ip>
```
