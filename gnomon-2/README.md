# Gnomon 2

A classic analog watchface. The minute track follows the edge of the screen,
the hands have a tapered leaf around the centre, and four small complications
sit around the centre:

| Position | Shows |
| --- | --- |
| Upper left | Current temperature for the phone's location, with an icon for the conditions: sun (or moon at night), sun or moon behind a cloud, cloud, fog, drizzle, rain, snow, or a storm. Conditions without an icon are written out. |
| Upper right | Today's health data: steps, distance, active calories, active minutes, sleep, and heart rate (on watches with a sensor). **Tap the watch** to cycle through them. Not shown on Aplite, which has no health data. |
| Lower left | Day of the week and day of the month |
| Lower right | Battery level as a ring of ten segments, green when full and black when empty. The dot in the middle is light blue while the phone is connected and red with a white bar across it when it is not (filled, or empty with a bar, on black-and-white watches). During Quiet Time it shows a crescent moon, unless the phone is disconnected. |

The watch vibrates twice if the phone disconnects, except during Quiet Time.

On rectangular watches the dial has rounded corners with black behind them,
and the minute track follows the curve.

## Settings

Open the watchface's settings in the Pebble phone app:

| Setting | Options |
| --- | --- |
| Background | Light (default) or Dark |
| Hour numbers | Classic: 12, 2, 4, 6, 8 and 10, turned to follow the dial (default). Modern: 12, 3, 6 and 9, upright. Both use the same condensed serif numbers. |
| Hour and minute hands | Leaf (default): a fine line from a leaf-shaped base. Baton: slim solid bars with a grey inlay (on the larger watches) and pointed ends. Dauphine: faceted spears, half light and half dark. Breguet: fine needles that taper to a point through an open ring. Sword: narrow blades that widen two thirds of the way out, then sweep to a point. |
| Show minute lines | On (default) or off. Off leaves only the hour ticks around the edge. |
| Hour and minute hand colour | The same black or white as the text (default), or Red, Orange, Amber, Green, Teal, Blue, Violet or Rose. It colours the hands' outlines and solid parts and the ring of the centre cap. Colour watches only. |
| Colour inside the hands | Grey (default), the same colour as the hands, or any of the hand colours, for the leaf, inlay, facet or blade, depending on the hand style, and the middle of the centre cap. Breguet hands are solid with an open ring, so they have no inside to colour. Colour watches only. |
| Second hand | Off (default) or on. It updates every second, which uses more battery. |
| Second hand colour | Red (default), Orange, Amber, Green, Teal, Blue, Violet, Rose, or the same black or white as the text. Colour watches only. |
| Name on the dial | Any text, shown below the 12 (default "Pebble"). Leave it empty to show no name. Long names are cut off with "…". |
| Weather, Health, Date, Battery and connection | Each can be turned off to hide that item; all are on by default |
| Move information around the hands | Off (default) or on. The items travel round the dial with the hands. The two hands split the dial into two spaces; each takes the share of the items that leaves them the most room, spaced evenly across it, however many items are shown. An item still in the way moves round or outward a little. When there is no room it may be partly covered by a hand, but it keeps clear of the hour numbers and the other items. |
| Temperature | Celsius (default) or Fahrenheit |
| Vibrate when the phone disconnects | On (default) or off |

Hours without a number get a long index line instead. Any hour number or index
line that would run into the information or the name is left out.

Pebble's fonts cannot be rotated and are drawn without smoothing, so on colour
watches the hour numbers, classic and modern, are images with soft edges,
already turned to follow the dial (the modern ones stay upright). `tools/make_numerals.py` renders them from Noto Serif Display
Bold, narrowed to a condensed shape, into `resources/images/numerals/`; run it
again after changing the font, sizes or angles. Black-and-white watches cannot
show soft edges, so they draw the numbers as line strokes from glyph outlines
in `src/c/main.c`, where only the digits 0, 1, 2, 3, 4, 6, 8 and 9 are defined.
The taller condensed numbers are images on every watch, hard-edged masks on
black-and-white ones, also made by `tools/make_numerals.py`.

## Shadows

**Show shadows**, off by default, adds shadows falling to the lower right under
the hour numbers, dial marks, battery ring and hands. Colour watches draw them
in grey; black-and-white watches have no grey, so theirs are a pattern of every
other pixel.

## Weather

The companion JavaScript runs in the Pebble phone app. It asks the phone for
its location and fetches the weather from [Open-Meteo](https://open-meteo.com/),
which needs no account or API key. The watch requests an update every 30
minutes and keeps the last reading if the phone is unavailable. Until the first
reading arrives, the temperature shows `--°`.

On colour watches, **Weather colours** chooses how the weather looks:

| Choice | Icon | Temperature |
| --- | --- | --- |
| Colourful (default) | Yellow sun with orange rays, pale yellow moon, grey clouds with a darker rim (darker still for rain and storms), blue rain, icy blue snow, grey-blue fog and a yellow lightning bolt | Coloured by warmth: icy blue at 0 °C (32 °F) and below, blue to 9 °C, green to 19 °C, orange to 27 °C, then red |
| Colourful icon | As above | The text colour |
| Classic | Black or white, with a yellow sun and blue rain | The text colour |

The phone sends its temperature unit with each reading so that the colours
follow the same bands in °F.

## Font styles

**Information font** chooses the font for the date, weather, health
information and the name on the dial. It offers:

| Style | Font |
| --- | --- |
| Default | the watch's own Gothic |
| Serif | IBM Plex Serif |
| Rounded | Varela Round |
| Mono | DM Mono |
| Condensed | Antonio |

**Hour number font** chooses between the classic narrow serif and tall,
straight-sided Antonio figures. The condensed numbers take up more of the dial,
so the name on the dial shrinks to the smaller text size to make room.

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

## Build

From this directory:

```sh
npm install     # settings page library (Clay), first time only
pebble build
```

The installable bundle is created at `build/gnomon-2.pbw`.

## Test in the emulator

```sh
pebble install --emulator emery     # large rectangular, colour
pebble install --emulator chalk     # round
pebble install --emulator aplite    # black and white
pebble emu-app-config --emulator emery   # open the settings page
pebble emu-battery --emulator emery --percent 30
pebble emu-steps --emulator emery 8432      # set today's steps
pebble emu-tap --emulator emery             # cycle the health metric
pebble emu-bt-connection --emulator emery --connected no
```

## Install

Install `build/gnomon-2.pbw` through the Pebble phone app, or directly from a
computer on the same network as the phone:

```sh
pebble install --phone <ip>
```
