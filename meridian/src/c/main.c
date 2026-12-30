#include <pebble.h>

#include "font_styles.h"

// An analog watchface with four complication slots around the dial, at 12, 3,
// 6 and 9 o'clock. Each slot can show the weather, the date, the battery (with
// Bluetooth and Quiet Time alerts) or health data; tap the watch to cycle the
// health metric. Everything is configurable from the phone (see src/pkjs).

#define PERSIST_KEY_METRIC 1
#define PERSIST_KEY_TEMPERATURE 2
#define PERSIST_KEY_CONDITION 3
#define PERSIST_KEY_SETTINGS 4

#define WEATHER_REFRESH_MINUTES 30
#define LOW_BATTERY_PERCENT 20
#define NO_TEMPERATURE INT32_MIN
#define DEFAULT_DIAL_NAME "PEBBLE"

#if PBL_DISPLAY_WIDTH >= 200
  #define VALUE_FONT FONT_KEY_GOTHIC_24_BOLD
  #define LABEL_FONT FONT_KEY_GOTHIC_18
  // Visible glyph heights and the blank space Pebble's fonts leave above them
  // (the bundled font styles have their own, in font_styles.h).
  #define VALUE_HEIGHT 17
  #define VALUE_PAD 7
  #define LABEL_HEIGHT 13
  #define LABEL_PAD 5
  #define SLOT_SIDE_WIDTH 64
  #define HOUR_HAND_WIDTH 9
  #define MINUTE_HAND_WIDTH 7
  #define HOUR_TICK_LENGTH 12
  #define HOUR_TICK_WIDTH 5
  #define CORNER_RADIUS 36
  #define MINUTE_TICK_LENGTH 6
#else
  #define VALUE_FONT FONT_KEY_GOTHIC_18_BOLD
  #define LABEL_FONT FONT_KEY_GOTHIC_14
  #define VALUE_HEIGHT 13
  #define VALUE_PAD 5
  #define LABEL_HEIGHT 10
  #define LABEL_PAD 4
  #define SLOT_SIDE_WIDTH 48
  #define HOUR_HAND_WIDTH 7
  #define MINUTE_HAND_WIDTH 5
  #define HOUR_TICK_LENGTH 9
  #define HOUR_TICK_WIDTH 4
  #define CORNER_RADIUS 28
  #define MINUTE_TICK_LENGTH 4
#endif

#define SLOT_WIDE_WIDTH 90
// How far out from the centre the 12 and 6 o'clock information sits, as a
// percentage of the distance to the edge.
#define SLOT_DISTANCE_PERCENT 50
// The same for the information at 10, 2, 4 and 8.
#define DIAGONAL_DISTANCE_PERCENT 56
#define LINE_GAP 2
#define EDGE_INSET 2

typedef enum {
  SLOT_NONE,
  SLOT_WEATHER,
  SLOT_DATE,
  SLOT_BATTERY,
  SLOT_HEALTH,
  SLOT_KIND_COUNT,
} SlotKind;

// Slot positions, clockwise from 12 o'clock (see slot_hour()).
enum { POSITION_TOP, POSITION_RIGHT, POSITION_BOTTOM, POSITION_LEFT, POSITION_COUNT };

// Where the slot positions sit: at 12, 3, 6 and 9 o'clock, or moved round to
// 10, 2, 4 and 8.
enum { LAYOUT_STRAIGHT, LAYOUT_DIAGONAL, LAYOUT_COUNT };

// Keeps a function's variables off the stack until it is called.
#define NOINLINE __attribute__((noinline))

// Sizes for the name on the dial: the information's label or value size.
enum { NAME_SMALL, NAME_MEDIUM, NAME_LARGE, NAME_SIZE_COUNT };

// The shapes of the hour and minute hands; values match src/pkjs/config.js.
enum { HANDS_TAPERED, HANDS_DAUPHINE, HANDS_LEAF, HANDS_BATON, HANDS_BREGUET, HANDS_COUNT };

// Sizes for the hour numbers; values match src/pkjs/config.js.
enum { NUMBERS_SMALL, NUMBERS_MEDIUM, NUMBERS_LARGE, NUMBERS_SIZE_COUNT };

// When the second hand shows; values match src/pkjs/config.js.
enum { SECONDS_NEVER, SECONDS_ALWAYS, SECONDS_FOR_A_MINUTE, SECONDS_COUNT };

// The hour numbers can show as few as every 3rd one.
#define MAX_NUMBER_STEP 3

#define NO_ACCENT GColorClearARGB8

// Saved with persist_write_data, so only append fields and bump the version.
#define SETTINGS_VERSION 12
typedef struct {
  uint8_t version;
  bool light_theme;
  uint8_t accent_argb;  // Or NO_ACCENT.
  // Which hour numbers show: every one (1), every 2nd or every 3rd, counted
  // from 12, or none (0). It used to be a bool, which reads the same.
  uint8_t hour_numbers;
  // When the second hand shows, SECONDS_NEVER and so on. It used to be a bool,
  // which reads as never or always.
  uint8_t second_hand;
  bool disconnect_vibe;
  uint8_t slots[POSITION_COUNT];
  // Added in version 2: degrees the whole dial is turned, clockwise.
  int16_t rotation;
  // Added in version 3: font styles for the hour numbers and for the
  // information (see font_styles.h).
  uint8_t number_font;
  uint8_t info_font;
  // Added in version 4: the name shown below 12 o'clock; empty shows none.
  char dial_name[32];
  // Added in version 5: light catches the face as the watch moves (see
  // "Shine"), and the name's size, NAME_SMALL and so on.
  bool shine;
  uint8_t name_size;
  // Added in version 6 as a setting of its own, and part of shine since. It
  // keeps its place here; load_saved_state() carries it over.
  bool rim_glint;
  // Added in version 7: whether the small lines between the hour ticks show.
  // It sits where version 6 had a padding byte (see settings_size()).
  bool minute_ticks;
  // Added in version 8: the shape of the hands, HANDS_TAPERED and so on.
  uint8_t hand_style;
  // Added in version 9: whether 12, 3, 6 and 9 are among the hour numbers. It
  // sits where version 8 had a padding byte.
  bool quarter_numbers;
  // Added in version 10: the size of the hour numbers, NUMBERS_SMALL and so on.
  uint8_t number_size;
  // Added in version 11: LAYOUT_STRAIGHT or LAYOUT_DIAGONAL. It sits where
  // version 10 had a padding byte.
  uint8_t info_layout;
  // Added in version 12: whether the name is bold.
  bool name_bold;
} Settings;

// How much of the settings each version saved, so older settings carry over
// and the fields added since keep their defaults.
static int settings_size(uint8_t version) {
  switch (version) {
    case 1: return offsetof(Settings, rotation);
    case 2: return offsetof(Settings, number_font);
    case 3: return offsetof(Settings, dial_name);
    case 4: return offsetof(Settings, shine);
    case 5: return offsetof(Settings, rim_glint);
    // Version 6 ended in a byte of padding after rim_glint, to keep the size
    // a multiple of rotation's 2 bytes.
    case 6: return (offsetof(Settings, minute_ticks) + 1) & ~1;
    case 7: return offsetof(Settings, hand_style);
    // Version 8 ended in a byte of padding too.
    case 8: return (offsetof(Settings, quarter_numbers) + 1) & ~1;
    case 9: return offsetof(Settings, number_size);
    // And so did version 10.
    case 10: return (offsetof(Settings, info_layout) + 1) & ~1;
    case 11: return offsetof(Settings, name_bold);
    case SETTINGS_VERSION: return sizeof(Settings);
    default: return -1;
  }
}

static Settings s_settings;

// Whether any of the four positions shows a kind of information.
static bool slot_shown(SlotKind kind) {
  for (int i = 0; i < POSITION_COUNT; i++) {
    if (s_settings.slots[i] == kind) {
      return true;
    }
  }
  return false;
}

// Runs while the second hand shows for a minute (see "Second hand").
static AppTimer *s_seconds_timer;

static bool seconds_shown(void) {
  return s_settings.second_hand == SECONDS_ALWAYS || s_seconds_timer;
}

// Whether the information at 10, 2, 4 and 8 leaves no room for those numbers.
static bool s_crowded;

// The hour a slot position sits at.
static int slot_hour(int position) {
  static const uint8_t HOURS[LAYOUT_COUNT][POSITION_COUNT] = {
    [LAYOUT_STRAIGHT] = { 0, 3, 6, 9 },
    [LAYOUT_DIAGONAL] = { 10, 2, 4, 8 },
  };
  return HOURS[s_settings.info_layout][position];
}

// Whether information shows at an hour.
static bool info_at(int hour) {
  for (int i = 0; i < POSITION_COUNT; i++) {
    if (s_settings.slots[i] != SLOT_NONE && slot_hour(i) == hour) {
      return true;
    }
  }
  return false;
}

// Whether an hour's number shows. Information at the same hour moves in to
// make room (see slot_distance()), except where there is only room for the
// information.
static bool number_shown(int hour) {
  const int step = s_settings.hour_numbers;
  return step && hour % step == 0 && (hour % 3 || s_settings.quarter_numbers)
    && !(s_crowded && info_at(hour));
}

typedef struct {
  GColor background;
  GColor foreground;
  GColor label;
  GColor minor_tick;
  GColor accent;
} Palette;

static Palette s_palette;

#define COLOR_WARNING PBL_IF_COLOR_ELSE(GColorRed, s_palette.foreground)
#define COLOR_CHARGING PBL_IF_COLOR_ELSE(GColorGreen, s_palette.foreground)

static Window *s_window;
static Layer *s_canvas;
static StyledFont s_numeral_font;
static StyledFont s_value_font;
static StyledFont s_label_font;
// The chosen size of the name and those below it, for where that does not fit.
static StyledFont s_name_fonts[NAME_SIZE_COUNT];

static BatteryChargeState s_battery;
static bool s_bluetooth_connected;
static int32_t s_temperature = NO_TEMPERATURE;
static char s_condition[16];

// ---------------------------------------------------------------------------
// Health metrics

#if defined(PBL_HEALTH)
typedef enum {
  METRIC_STEPS,
  METRIC_DISTANCE,
  METRIC_CALORIES,
  METRIC_ACTIVE,
  METRIC_SLEEP,
  METRIC_HEART_RATE,
  METRIC_COUNT,
} Metric;

static Metric s_metric;

static bool metric_available(Metric metric) {
  const time_t now = time(NULL);
  HealthMetric health_metric;
  time_t start = time_start_of_today();
  switch (metric) {
    case METRIC_STEPS: health_metric = HealthMetricStepCount; break;
    case METRIC_DISTANCE: health_metric = HealthMetricWalkedDistanceMeters; break;
    case METRIC_CALORIES: health_metric = HealthMetricActiveKCalories; break;
    case METRIC_ACTIVE: health_metric = HealthMetricActiveSeconds; break;
    case METRIC_SLEEP: health_metric = HealthMetricSleepSeconds; break;
    case METRIC_HEART_RATE:
      // Only watches with a heart-rate sensor report this.
      health_metric = HealthMetricHeartRateBPM;
      start = now;
      break;
    default:
      return false;
  }
  return health_service_metric_accessible(health_metric, start, now)
    & HealthServiceAccessibilityMaskAvailable;
}

// Writes a whole number with thousands separators, e.g. 12,345.
static void format_thousands(char *buffer, size_t size, int32_t value) {
  if (value >= 1000) {
    snprintf(buffer, size, "%d,%03d", (int)(value / 1000), (int)(value % 1000));
  } else {
    snprintf(buffer, size, "%d", (int)value);
  }
}

// Fills in the value and label for a metric. Pebble's printf has no floating
// point, so decimals are built from integers.
static void format_metric(Metric metric, char *value, size_t size, const char **label) {
  switch (metric) {
    case METRIC_STEPS:
      format_thousands(value, size, health_service_sum_today(HealthMetricStepCount));
      *label = "STEPS";
      break;
    case METRIC_DISTANCE: {
      const int32_t meters = health_service_sum_today(HealthMetricWalkedDistanceMeters);
      const bool imperial = health_service_get_measurement_system_for_display(
        HealthMetricWalkedDistanceMeters) == MeasurementSystemImperial;
      // Tenths of a kilometre or mile.
      const int32_t tenths = imperial ? meters * 10 / 1609 : meters / 100;
      snprintf(value, size, "%d.%d", (int)(tenths / 10), (int)(tenths % 10));
      *label = imperial ? "MILES" : "KM";
      break;
    }
    case METRIC_CALORIES:
      format_thousands(value, size, health_service_sum_today(HealthMetricActiveKCalories));
      *label = "KCAL";
      break;
    case METRIC_ACTIVE:
      snprintf(value, size, "%dm", (int)(health_service_sum_today(HealthMetricActiveSeconds) / 60));
      *label = "ACTIVE";
      break;
    case METRIC_SLEEP: {
      const int32_t minutes = health_service_sum_today(HealthMetricSleepSeconds) / 60;
      snprintf(value, size, "%dh %02dm", (int)(minutes / 60), (int)(minutes % 60));
      *label = "SLEEP";
      break;
    }
    case METRIC_HEART_RATE:
      snprintf(value, size, "%d",
               (int)health_service_peek_current_value(HealthMetricHeartRateBPM));
      *label = "BPM";
      break;
    default:
      value[0] = '\0';
      *label = "";
      break;
  }
}

// Steps are always shown if nothing else is available.
static Metric next_available_metric(Metric from) {
  for (int i = 1; i <= METRIC_COUNT; i++) {
    const Metric candidate = (from + i) % METRIC_COUNT;
    if (metric_available(candidate)) {
      return candidate;
    }
  }
  return METRIC_STEPS;
}

static void health_handler(HealthEventType event, void *context) {
  if (slot_shown(SLOT_HEALTH) && (event != HealthEventSleepUpdate || s_metric == METRIC_SLEEP)) {
    layer_mark_dirty(s_canvas);
  }
}

static void show_next_metric(void) {
  if (!slot_shown(SLOT_HEALTH)) {
    return;
  }
  s_metric = next_available_metric(s_metric);
  persist_write_int(PERSIST_KEY_METRIC, s_metric);
  layer_mark_dirty(s_canvas);
}
#endif

// ---------------------------------------------------------------------------
// Settings

static void settings_set_defaults(Settings *settings) {
  *settings = (Settings) {
    .version = SETTINGS_VERSION,
    .light_theme = false,
    .accent_argb = GColorChromeYellowARGB8,
    .hour_numbers = 0,
    .second_hand = SECONDS_NEVER,
    .disconnect_vibe = true,
    .slots = { SLOT_WEATHER, SLOT_DATE, SLOT_HEALTH, SLOT_BATTERY },
    .dial_name = DEFAULT_DIAL_NAME,
    .shine = false,
    .name_size = NAME_SMALL,
    .minute_ticks = true,
    .hand_style = HANDS_TAPERED,
    .quarter_numbers = true,
    .number_size = NUMBERS_MEDIUM,
    .info_layout = LAYOUT_STRAIGHT,
    .name_bold = false,
  };
}

static void apply_palette(void) {
  const bool light = s_settings.light_theme;
  s_palette.background = light ? GColorWhite : GColorBlack;
  s_palette.foreground = light ? GColorBlack : GColorWhite;
#if defined(PBL_COLOR)
  s_palette.label = light ? GColorDarkGray : GColorLightGray;
  s_palette.minor_tick = light ? GColorLightGray : GColorDarkGray;
  s_palette.accent = s_settings.accent_argb == NO_ACCENT
    ? s_palette.foreground : (GColor) { .argb = s_settings.accent_argb };
#else
  s_palette.label = s_palette.foreground;
  s_palette.minor_tick = s_palette.foreground;
  s_palette.accent = s_palette.foreground;
#endif
}

// ---------------------------------------------------------------------------
// Geometry

static GPoint ray_point(GPoint centre, int32_t angle, int32_t distance) {
  return GPoint(
    centre.x + sin_lookup(angle) * distance / TRIG_MAX_RATIO,
    centre.y - cos_lookup(angle) * distance / TRIG_MAX_RATIO
  );
}

// The whole-number square root, rounded down.
static uint32_t square_root(uint64_t value) {
  uint64_t root = 0;
  uint64_t bit = (uint64_t)1 << 62;
  while (bit > value) {
    bit >>= 2;
  }
  while (bit) {
    if (value >= root + bit) {
      value -= root + bit;
      root = (root >> 1) + bit;
    } else {
      root >>= 1;
    }
    bit >>= 2;
  }
  return root;
}

// Distance from the centre to the screen edge along an angle. Round screens
// use a circle; rectangular ones follow the display's edge with rounded
// corners, like a cushion case, so the minute track fills the whole face.
static int32_t edge_distance(GRect bounds, int32_t angle) {
  const int32_t half_w = bounds.size.w / 2 - EDGE_INSET;
  const int32_t half_h = bounds.size.h / 2 - EDGE_INSET;
#if defined(PBL_ROUND)
  (void)angle;
  return half_w < half_h ? half_w : half_h;
#else
  const int32_t sin_abs = abs(sin_lookup(angle));
  const int32_t cos_abs = abs(cos_lookup(angle));
  const int32_t to_side = sin_abs ? half_w * TRIG_MAX_RATIO / sin_abs : INT32_MAX;
  const int32_t to_top = cos_abs ? half_h * TRIG_MAX_RATIO / cos_abs : INT32_MAX;
  const int32_t to_edge = to_side < to_top ? to_side : to_top;

  // Where the ray meets a corner, it stops at the corner's quarter circle
  // instead. Lengths here are in 256ths of a pixel.
  const int32_t corner_x = half_w - CORNER_RADIUS;
  const int32_t corner_y = half_h - CORNER_RADIUS;
  if (to_edge * sin_abs / TRIG_MAX_RATIO <= corner_x
      || to_edge * cos_abs / TRIG_MAX_RATIO <= corner_y) {
    return to_edge;
  }
  // Along the ray, the nearest point to the circle's centre, then on to the
  // circle: the root of along² - |centre|² + radius².
  const int64_t along = ((int64_t)sin_abs * corner_x + (int64_t)cos_abs * corner_y) * 256
    / TRIG_MAX_RATIO;
  const int64_t beyond = along * along
    - ((int64_t)corner_x * corner_x + (int64_t)corner_y * corner_y
       - CORNER_RADIUS * CORNER_RADIUS) * 65536;
  return (along + square_root(beyond > 0 ? beyond : 0) + 128) / 256;
#endif
}

// An angle on the dial, measured from 12 o'clock, turned by the rotation the
// wearer has chosen.
static int32_t dial_angle(int32_t angle) {
  return angle + TRIG_MAX_ANGLE * s_settings.rotation / 360;
}

// ---------------------------------------------------------------------------
// Turned text
//
// Pebble cannot draw text at an angle. On round watches, when the dial is
// turned, each piece of text (an hour number, or a slot's information with
// its icons) is drawn upright in the middle of the screen, copied into a
// small image and cleared. Once the ticks are drawn, the images are drawn
// back turned at their places, blending neighbouring pixels so the edges
// stay smooth. Everything else is drawn turned directly.
//
// Code that draws a piece calls piece_begin() for where to draw it, draws it
// there, then calls piece_end(). Without a turn they do nothing.

#if defined(PBL_ROUND)
// Twelve hour numbers, the name and the information.
#define MAX_PIECES (12 + 1 + POSITION_COUNT)

typedef struct {
  GBitmap *image;
  GPoint at;
} Piece;

static Piece s_pieces[MAX_PIECES];
static int s_piece_count;
static bool s_collecting;
static GPoint s_scratch;
static GSize s_piece_size;
static GBitmap *s_piece_image;

// Where to draw a piece of the given size that belongs at a point.
static GPoint piece_begin(GPoint at, GSize size) {
  s_piece_image = NULL;
  if (!s_collecting || s_piece_count == MAX_PIECES) {
    return at;
  }
  // Without memory for the copy, the piece is drawn upright where it goes.
  s_piece_image = gbitmap_create_blank(size, GBitmapFormat8Bit);
  if (!s_piece_image) {
    return at;
  }
  s_piece_size = size;
  s_pieces[s_piece_count].at = at;
  return s_scratch;
}

// Copies the piece just drawn and clears it from the screen.
static void piece_end(GContext *ctx) {
  if (!s_piece_image) {
    return;
  }
  const GSize size = s_piece_size;
  const GPoint origin = GPoint(s_scratch.x - size.w / 2, s_scratch.y - size.h / 2);
  uint8_t *copy = gbitmap_get_data(s_piece_image);
  const uint16_t stride = gbitmap_get_bytes_per_row(s_piece_image);
  const uint8_t background = s_palette.background.argb;
  GBitmap *screen = graphics_capture_frame_buffer(ctx);
  if (!screen) {
    // The piece stays drawn upright in the middle; leave it rather than lose it.
    gbitmap_destroy(s_piece_image);
    s_piece_image = NULL;
    return;
  }
  const int16_t screen_h = gbitmap_get_bounds(screen).size.h;
  for (int16_t y = 0; y < size.h; y++) {
    uint8_t *out = copy + y * stride;
    const int16_t sy = origin.y + y;
    if (sy < 0 || sy >= screen_h) {
      memset(out, background, size.w);
      continue;
    }
    const GBitmapDataRowInfo row = gbitmap_get_data_row_info(screen, sy);
    for (int16_t x = 0; x < size.w; x++) {
      const int16_t sx = origin.x + x;
      out[x] = sx >= row.min_x && sx <= row.max_x ? row.data[sx] : background;
    }
  }
  graphics_release_frame_buffer(ctx, screen);

  // Text can run past the piece's box, so clear a margin around it too.
  graphics_context_set_fill_color(ctx, s_palette.background);
  graphics_fill_rect(ctx, GRect(origin.x - 24, origin.y - 12, size.w + 48, size.h + 24),
                     0, GCornerNone);
  s_pieces[s_piece_count++].image = s_piece_image;
  s_piece_image = NULL;
}

// Colour channels run from 0 to 3, two bits each in a GColor. The top two
// bits are alpha, which a screen may not keep, so colours are compared
// without them.
#define CHANNEL(argb, shift) (((argb) >> (shift)) & 3)
#define SAME_COLOUR(a, b) ((((a) ^ (b)) & 0x3F) == 0)

// Draws a piece turned about its centre, which lands on a point. Each screen
// pixel takes a blend of the four nearest pixels of the piece, weighted by
// how close they are; where the piece is only background, what is already on
// the screen shows through, so the piece sits cleanly over the ticks.
static void blend_piece(GBitmap *screen, const Piece *piece, int32_t angle, uint8_t background) {
  const GSize size = gbitmap_get_bounds(piece->image).size;
  const uint8_t *data = gbitmap_get_data(piece->image);
  const uint16_t stride = gbitmap_get_bytes_per_row(piece->image);
  const int32_t sin = sin_lookup(angle);
  const int32_t cos = cos_lookup(angle);
  // Far enough from the centre to cover the turned piece.
  const int16_t reach = (size.w + size.h) / 2 + 1;
  const int16_t screen_h = gbitmap_get_bounds(screen).size.h;
  for (int16_t dy = -reach; dy <= reach; dy++) {
    // A piece near the edge can reach past the screen; there are no rows there.
    const int16_t y = piece->at.y + dy;
    if (y < 0 || y >= screen_h) {
      continue;
    }
    const GBitmapDataRowInfo row = gbitmap_get_data_row_info(screen, y);
    for (int16_t dx = -reach; dx <= reach; dx++) {
      const int16_t x = piece->at.x + dx;
      if (x < row.min_x || x > row.max_x) {
        continue;
      }
      // The point in the piece, in 256ths of a pixel, found by turning back.
      const int32_t px = ((dx * cos + dy * sin) >> 8) + (size.w / 2) * 256;
      const int32_t py = ((dy * cos - dx * sin) >> 8) + (size.h / 2) * 256;
      const int32_t x0 = px >> 8;
      const int32_t y0 = py >> 8;
      if (x0 < -1 || y0 < -1 || x0 >= size.w || y0 >= size.h) {
        continue;
      }
      const int32_t fx = px & 255;
      const int32_t fy = py & 255;
      const int32_t weights[4] = {
        (256 - fx) * (256 - fy), fx * (256 - fy), (256 - fx) * fy, fx * fy,
      };
      const uint8_t under = row.data[x];
      int32_t r = 0, g = 0, b = 0;
      bool any = false;
      for (int i = 0; i < 4; i++) {
        const int32_t sx = x0 + (i & 1);
        const int32_t sy = y0 + (i >> 1);
        uint8_t colour = background;
        if (sx >= 0 && sy >= 0 && sx < size.w && sy < size.h) {
          colour = data[sy * stride + sx];
        }
        if (SAME_COLOUR(colour, background)) {
          colour = under;
        } else if (weights[i]) {
          any = true;
        }
        r += CHANNEL(colour, 4) * weights[i];
        g += CHANNEL(colour, 2) * weights[i];
        b += CHANNEL(colour, 0) * weights[i];
      }
      if (any) {
        row.data[x] = 0xC0 | ((r + 32768) >> 16) << 4 | ((g + 32768) >> 16) << 2
          | ((b + 32768) >> 16);
      }
    }
  }
}

static NOINLINE void draw_pieces(GContext *ctx) {
  GBitmap *screen = graphics_capture_frame_buffer(ctx);
  const int32_t angle = TRIG_MAX_ANGLE * s_settings.rotation / 360;
  for (int i = 0; i < s_piece_count; i++) {
    if (screen) {
      blend_piece(screen, &s_pieces[i], angle, s_palette.background.argb);
    }
    gbitmap_destroy(s_pieces[i].image);
  }
  if (screen) {
    graphics_release_frame_buffer(ctx, screen);
  }
  s_piece_count = 0;
}
#else
static GPoint piece_begin(GPoint at, GSize size) {
  return at;
}

static void piece_end(GContext *ctx) {
}
#endif

// ---------------------------------------------------------------------------
// Shine
//
// While the watch moves, one light plays over the whole face. It falls from
// some direction round the dial, which follows the tilt of the wrist (see
// "Motion" below), and everything catches it from there: a streak runs round
// the rim like the edge of a watch glass, with a fainter one opposite; the
// hour mark it passes flares; and each hand shows a lit and a shaded side,
// like polished metal. The light fades in as the watch moves and out once it
// is still, leaving the face as it was.
//
// Colour watches only, since black and white watches have no lighter shades.

#if defined(PBL_COLOR)
#define LIGHT_FULL 256
#define DEGREES(angle) (TRIG_MAX_ANGLE * (angle) / 360)

#if PBL_DISPLAY_WIDTH >= 200
  #define SPARKLE_ARM 8
#else
  #define SPARKLE_ARM 6
#endif
// An hour mark flares while the light is within this angle of it. The marks
// are 30 degrees apart, so one flares at a time.
#define SPARKLE_SPAN DEGREES(13)
// Half the length of the streak on the rim, in the strongest light, and how
// finely it follows a rectangular edge.
#define STREAK_HALF DEGREES(28)
#define RIM_STEP DEGREES(4)

// Where the light falls from, clockwise from the top of the screen, and how
// strong it is, from 0 (none) to LIGHT_FULL.
static int32_t s_light_angle;
static int32_t s_light;

// How squarely the light falls on something facing an angle: LIGHT_FULL when
// it faces the light, 0 when it is side on, and negative when turned away.
static int32_t light_on(int32_t facing) {
  return cos_lookup(facing - s_light_angle) * s_light / TRIG_MAX_RATIO;
}

// A colour moved some steps lighter, or darker when negative, in each channel.
static GColor shaded(GColor colour, int step) {
  uint8_t out = 0xC0;
  for (int shift = 0; shift <= 4; shift += 2) {
    const int channel = ((colour.argb >> shift) & 3) + step;
    out |= (channel < 0 ? 0 : channel > 3 ? 3 : channel) << shift;
  }
  return (GColor) { .argb = out };
}

// A star of light: four long rays and four short diagonal ones around a
// bright middle. The rays fade from white to light grey at their tips.
static void draw_sparkle(GContext *ctx, GPoint at, int16_t arm) {
  const int16_t inner = arm / 2;
  const int16_t diagonal = arm / 3;
  graphics_context_set_stroke_width(ctx, 1);
  graphics_context_set_stroke_color(ctx, GColorLightGray);
  graphics_draw_line(ctx, GPoint(at.x - arm, at.y), GPoint(at.x + arm, at.y));
  graphics_draw_line(ctx, GPoint(at.x, at.y - arm), GPoint(at.x, at.y + arm));
  graphics_draw_line(ctx, GPoint(at.x - diagonal, at.y - diagonal),
                     GPoint(at.x + diagonal, at.y + diagonal));
  graphics_draw_line(ctx, GPoint(at.x - diagonal, at.y + diagonal),
                     GPoint(at.x + diagonal, at.y - diagonal));
  graphics_context_set_stroke_color(ctx, GColorWhite);
  graphics_draw_line(ctx, GPoint(at.x - inner, at.y), GPoint(at.x + inner, at.y));
  graphics_draw_line(ctx, GPoint(at.x, at.y - inner), GPoint(at.x, at.y + inner));
  graphics_context_set_fill_color(ctx, GColorWhite);
  graphics_fill_rect(ctx, GRect(at.x - 1, at.y - 1, 3, 3), 0, GCornerNone);
}

// The hour mark nearest the light flares as the light passes it. A white
// sparkle would vanish on the light face and cut the black mark, so there
// the mark itself washes out to grey instead.
static void draw_lit_mark(GContext *ctx, GRect bounds, GPoint centre) {
  for (int hour = 0; hour < 12; hour++) {
    const int32_t angle = dial_angle(TRIG_MAX_ANGLE * hour / 12);
    const int32_t turn = (angle - s_light_angle) & (TRIG_MAX_ANGLE - 1);
    const int32_t apart = turn > TRIG_MAX_ANGLE / 2 ? TRIG_MAX_ANGLE - turn : turn;
    if (apart >= SPARKLE_SPAN) {
      continue;
    }
    const int32_t flare = s_light * (SPARKLE_SPAN - apart) / SPARKLE_SPAN;
    const int32_t outer = edge_distance(bounds, angle);
    if (!s_settings.light_theme) {
      draw_sparkle(ctx, ray_point(centre, angle, outer - HOUR_TICK_LENGTH / 2),
                   2 + SPARKLE_ARM * flare / LIGHT_FULL);
    } else if (flare > LIGHT_FULL / 4) {
      graphics_context_set_stroke_color(ctx, flare > LIGHT_FULL * 5 / 8 ? GColorLightGray
                                                                      : GColorDarkGray);
      graphics_context_set_stroke_width(ctx, HOUR_TICK_WIDTH);
      graphics_draw_line(ctx, ray_point(centre, angle, outer - HOUR_TICK_LENGTH),
                         ray_point(centre, angle, outer));
    }
  }
}

// Fills the rim between two angles, inwards from the edge of the dial.
static void fill_rim(GContext *ctx, GRect bounds, GPoint centre, int32_t from, int32_t to,
                     int16_t width, GColor colour) {
#if defined(PBL_ROUND)
  graphics_context_set_fill_color(ctx, colour);
  graphics_fill_radial(ctx, bounds, GOvalScaleModeFitCircle, width, from, to);
#else
  // Short lines follow the edge round its corners.
  const int32_t out = EDGE_INSET - 1 - width / 2;
  graphics_context_set_stroke_color(ctx, colour);
  graphics_context_set_stroke_width(ctx, width);
  GPoint last = ray_point(centre, from, edge_distance(bounds, from) + out);
  for (int32_t angle = from; angle < to;) {
    angle = angle + RIM_STEP < to ? angle + RIM_STEP : to;
    const GPoint next = ray_point(centre, angle, edge_distance(bounds, angle) + out);
    graphics_draw_line(ctx, last, next);
    last = next;
  }
#endif
}

// A streak of light on the rim, thickest and brightest in the middle and
// thinning to nothing at its ends.
static void draw_streak(GContext *ctx, GRect bounds, GPoint centre, int32_t at, int32_t light) {
  static const struct { uint8_t percent, width, dark_argb, light_argb; } LAYERS[] = {
    { 100, 1, GColorDarkGrayARGB8, GColorLightGrayARGB8 },
    { 82, 2, GColorDarkGrayARGB8, GColorLightGrayARGB8 },
    { 62, 3, GColorLightGrayARGB8, GColorLightGrayARGB8 },
    { 40, 4, GColorWhiteARGB8, GColorDarkGrayARGB8 },
  };
  // A faint light is dimmer as well as shorter: it leaves the brightest out.
  const int layers = light > LIGHT_FULL * 5 / 8 ? 4 : light > LIGHT_FULL / 4 ? 3 : 2;
  for (int i = 0; i < layers; i++) {
    const int32_t half = STREAK_HALF * light / LIGHT_FULL * LAYERS[i].percent / 100;
    if (half > 0) {
      fill_rim(ctx, bounds, centre, at - half, at + half, LAYERS[i].width,
               (GColor) { .argb = s_settings.light_theme ? LAYERS[i].light_argb
                                                         : LAYERS[i].dark_argb });
    }
  }
}

// Everything the light adds on top of the finished face.
static NOINLINE void draw_shine(GContext *ctx, GRect bounds, GPoint centre) {
  draw_streak(ctx, bounds, centre, s_light_angle, s_light);
  draw_streak(ctx, bounds, centre, s_light_angle + TRIG_MAX_ANGLE / 2, s_light / 2);
  draw_lit_mark(ctx, bounds, centre);
}

#endif

// ---------------------------------------------------------------------------
// Drawing

static void draw_ticks(GContext *ctx, GRect bounds, GPoint centre) {
  for (int i = 0; i < 60; i++) {
    const bool hour = i % 5 == 0;
    if (!hour && !s_settings.minute_ticks) {
      continue;
    }
    const int32_t angle = dial_angle(TRIG_MAX_ANGLE * i / 60);
    const int32_t outer = edge_distance(bounds, angle);
    const int32_t length = hour ? HOUR_TICK_LENGTH : MINUTE_TICK_LENGTH;
    graphics_context_set_stroke_color(ctx, hour ? s_palette.foreground : s_palette.minor_tick);
    graphics_context_set_stroke_width(ctx, hour ? HOUR_TICK_WIDTH : 1);
    graphics_draw_line(ctx, ray_point(centre, angle, outer - length),
                       ray_point(centre, angle, outer));
  }

  if (number_shown(0)) {
    return;  // The accent "12" numeral marks the top instead.
  }

  // An accent triangle marks 12 o'clock, pointing in to the centre.
  const int32_t up = dial_angle(0);
  const int32_t top = edge_distance(bounds, up);
  const int16_t size = HOUR_TICK_LENGTH / 2 + 2;
  const GPoint tip = ray_point(centre, up, top - HOUR_TICK_LENGTH - 3);
  const GPoint base = ray_point(centre, up, top - HOUR_TICK_LENGTH - 3 + size);
  GPathInfo info = {
    .num_points = 3,
    .points = (GPoint[]) {
      ray_point(base, up - TRIG_MAX_ANGLE / 4, size),
      ray_point(base, up + TRIG_MAX_ANGLE / 4, size),
      tip,
    },
  };
  GPath *marker = gpath_create(&info);
  graphics_context_set_fill_color(ctx, s_palette.accent);
  gpath_draw_filled(ctx, marker);
  gpath_destroy(marker);
}

static void draw_text_line(GContext *ctx, const char *text, GFont font, GColor color,
                           GPoint centre, int16_t visible_top, int16_t pad,
                           int16_t height, int16_t width) {
  graphics_context_set_text_color(ctx, color);
  graphics_draw_text(ctx, text, font,
                     GRect(centre.x - width / 2, visible_top - pad, width, height + pad * 2),
                     GTextOverflowModeFill, GTextAlignmentCenter, NULL);
}

// Draws a bold value above a small label, centred on a point.
static void draw_complication(GContext *ctx, GPoint centre, int16_t width,
                              const char *value, GColor value_color,
                              const char *label) {
  const int16_t top = centre.y - (VALUE_HEIGHT + LINE_GAP + LABEL_HEIGHT) / 2;
  draw_text_line(ctx, value, s_value_font.font, value_color, centre,
                 top, s_value_font.pad, VALUE_HEIGHT, width);
  if (label) {
    draw_text_line(ctx, label, s_label_font.font, s_palette.label, centre,
                   top + VALUE_HEIGHT + LINE_GAP, s_label_font.pad, LABEL_HEIGHT, width);
  }
}

#define BATTERY_OUTLINE 2

static void draw_battery_icon(GContext *ctx, GPoint centre) {
  const GRect body = GRect(centre.x - 10, centre.y - 5, 18, 11);
  const GColor fill = s_battery.is_charging
    ? COLOR_CHARGING
    : s_battery.charge_percent <= LOW_BATTERY_PERCENT ? COLOR_WARNING : s_palette.foreground;

  // graphics_draw_rect ignores the stroke width, so the thick outline is a
  // filled body with its inside cleared.
  graphics_context_set_fill_color(ctx, s_palette.foreground);
  graphics_fill_rect(ctx, body, 0, GCornerNone);
  graphics_fill_rect(ctx, GRect(body.origin.x + body.size.w, centre.y - 2, 2, 5), 0, GCornerNone);
  const GRect inside = grect_inset(body, GEdgeInsets(BATTERY_OUTLINE));
  graphics_context_set_fill_color(ctx, s_palette.background);
  graphics_fill_rect(ctx, inside, 0, GCornerNone);

  // The level sits a pixel in from the outline.
  const GRect gauge = grect_inset(inside, GEdgeInsets(1));
  const int16_t level = gauge.size.w * s_battery.charge_percent / 100;
  graphics_context_set_fill_color(ctx, fill);
  graphics_fill_rect(ctx, GRect(gauge.origin.x, gauge.origin.y,
                                level > 0 ? level : 1, gauge.size.h), 0, GCornerNone);
}

// Bluetooth rune, struck through, shown only while the phone is disconnected.
static void draw_bluetooth_off_icon(GContext *ctx, GPoint origin) {
  graphics_context_set_stroke_color(ctx, COLOR_WARNING);
  graphics_context_set_stroke_width(ctx, 1);
  const GPoint p[] = {
    { 0, 3 }, { 6, 9 }, { 3, 12 }, { 3, 0 }, { 6, 3 }, { 0, 9 },
  };
  for (size_t i = 1; i < ARRAY_LENGTH(p); i++) {
    graphics_draw_line(ctx, GPoint(origin.x + p[i - 1].x, origin.y + p[i - 1].y),
                       GPoint(origin.x + p[i].x, origin.y + p[i].y));
  }
  graphics_draw_line(ctx, GPoint(origin.x - 1, origin.y + 12),
                     GPoint(origin.x + 7, origin.y));
}

// Crescent moon for Quiet Time.
static void draw_quiet_time_icon(GContext *ctx, GPoint origin) {
  const GPoint centre = GPoint(origin.x + 6, origin.y + 6);
  graphics_context_set_fill_color(ctx, s_palette.foreground);
  graphics_fill_circle(ctx, centre, 6);
  graphics_context_set_fill_color(ctx, s_palette.background);
  graphics_fill_circle(ctx, GPoint(centre.x + 3, centre.y - 2), 5);
}

static void draw_status_icons(GContext *ctx, GPoint centre) {
  const bool quiet = quiet_time_is_active();
  const bool disconnected = !s_bluetooth_connected;
  const int16_t icon_w = 12;
  const int16_t spacing = 4;
  const int count = (quiet ? 1 : 0) + (disconnected ? 1 : 0);
  if (count == 0) {
    return;
  }

  int16_t x = centre.x - (count * icon_w + (count - 1) * spacing) / 2;
  const int16_t y = centre.y - 6;
  if (disconnected) {
    draw_bluetooth_off_icon(ctx, GPoint(x + 3, y));
    x += icon_w + spacing;
  }
  if (quiet) {
    draw_quiet_time_icon(ctx, GPoint(x, y));
  }
}

// ---------------------------------------------------------------------------
// Hands
//
// Every hand is the same on both sides of its spine, so a style is only the
// outline of one side: points from the tail to the tip, each so far along the
// hand from the centre and so far out from the spine. A short tail balances
// the hand on the other side of the centre.
//
// Drawing these outlines takes most of the watch's 2 KB app stack, above all
// on Chalk, so the points are static and NOINLINE keeps other code's
// variables off the stack while the hands are drawn.

#define MAX_SIDE 7

typedef struct {
  int16_t along;
  int16_t across;
} SidePoint;

// Writes one side of the chosen hands and returns how many points it has. The
// outline is drawn a pixel wide around these, so a hand comes out two pixels
// wider than twice `across`.
static int hand_side(SidePoint side[MAX_SIDE], int16_t length, int16_t width, int16_t tail) {
  const int16_t half = width / 2;
  int count = 0;
#define SIDE(a, b) side[count++] = (SidePoint) { (a), (b) }
  switch (s_settings.hand_style) {
    case HANDS_DAUPHINE:
      // A long kite, broadest a little way out.
      SIDE(-tail - 2, 0);
      SIDE(length * 20 / 100, half + 1);
      SIDE(length, 0);
      break;
    case HANDS_LEAF:
      // A fine stem that swells into a long leaf and closes to a point.
      SIDE(-tail, 0);
      SIDE(length * 10 / 100, 0);
      SIDE(length * 26 / 100, half * 2 / 3);
      SIDE(length * 38 / 100, half);
      SIDE(length * 52 / 100, half);
      SIDE(length * 72 / 100, half / 2);
      SIDE(length, 0);
      break;
    case HANDS_BATON:
      // A slim bar with its corners just taken off, and no tail.
      SIDE(0, half - 1);
      SIDE(length - half, half - 1);
      SIDE(length - 1, half - 2);
      break;
    case HANDS_BREGUET:
      // A fine needle; draw_hand() adds its ring.
      SIDE(-tail, 0);
      SIDE(0, 1);
      SIDE(length * 45 / 100, 0);
      SIDE(length, 0);
      break;
    default:
      // Widest at the centre and tapering to its tip, so it covers little of
      // the information it passes over.
      SIDE(-tail, half / 2);
      SIDE(0, half);
      SIDE(length, 0);
      break;
  }
#undef SIDE
  return count;
}

// A point on a hand, so far along it and out from its spine. Positive is the
// clockwise side.
static GPoint hand_point(GPoint centre, int32_t angle, int16_t along, int16_t across) {
  if (s_settings.hand_style == HANDS_TAPERED) {
    return ray_point(ray_point(centre, angle, along), angle + TRIG_MAX_ANGLE / 4, across);
  }
  // Rounded to the nearest pixel, which keeps the two sides of the finer
  // shapes even.
  const int32_t sin = sin_lookup(angle);
  const int32_t cos = cos_lookup(angle);
  const int32_t x = sin * along + cos * across;
  const int32_t y = sin * across - cos * along;
  const int32_t half = TRIG_MAX_RATIO / 2;
  return GPoint(centre.x + (x + (x < 0 ? -half : half)) / TRIG_MAX_RATIO,
                centre.y + (y + (y < 0 ? -half : half)) / TRIG_MAX_RATIO);
}

// Fills one side of a hand, from its spine out. With `edge`, the outline on
// that side is drawn in the colour too, which fills in a narrow tip.
static NOINLINE void draw_facet(GContext *ctx, GPoint centre, int32_t angle, const SidePoint *side,
                                int count, int turn, GColor colour, bool edge) {
  static GPoint points[MAX_SIDE + 2];
  points[0] = hand_point(centre, angle, side[0].along, 0);
  for (int i = 0; i < count; i++) {
    points[i + 1] = hand_point(centre, angle, side[i].along, side[i].across * turn);
  }
  points[count + 1] = hand_point(centre, angle, side[count - 1].along, 0);
  GPathInfo info = { .num_points = count + 2, .points = points };
  GPath *facet = gpath_create(&info);
  graphics_context_set_fill_color(ctx, colour);
  gpath_draw_filled(ctx, facet);
  gpath_destroy(facet);
  if (edge) {
    graphics_context_set_stroke_color(ctx, colour);
    graphics_context_set_stroke_width(ctx, 2);
    for (int i = 1; i < count; i++) {
      graphics_draw_line(ctx, points[i], points[i + 1]);
    }
  }
}

#if defined(PBL_COLOR)
// How many steps lighter something is drawn for the light on it, or darker
// when it is negative.
static int light_steps(int32_t light) {
  const int32_t size = abs(light);
  const int steps = size > LIGHT_FULL * 3 / 4 ? 2 : size > LIGHT_FULL / 4 ? 1 : 0;
  return light < 0 ? -steps : steps;
}
#endif

// How many steps lighter the clockwise side of a hand is than its plain
// colour; the other side is as many darker. The light of the shine sets it by
// how squarely the side faces it, and a hand pointing along the light is lit
// evenly. Dauphine hands always show their two sides: without the shine they
// are lit from the upper left.
static int facet_step(int32_t angle) {
  const int32_t facing = angle + TRIG_MAX_ANGLE / 4;
  int step = 0;
#if defined(PBL_COLOR)
  step = light_steps(light_on(facing));
#endif
  if (step == 0 && s_settings.hand_style == HANDS_DAUPHINE) {
    int32_t light = cos_lookup(facing + TRIG_MAX_ANGLE / 8);
#if defined(PBL_COLOR)
    light = s_light ? light_on(facing) : light;
#endif
    step = light < 0 ? -1 : 1;
  }
  return step;
}

static NOINLINE void draw_hand(GContext *ctx, GPoint centre, int32_t angle,
                               int16_t length, int16_t width, int16_t tail) {
  static SidePoint side[MAX_SIDE];
  const int count = hand_side(side, length, width, tail);
  // Out along one side and back along the other. A point on the spine is
  // shared by both.
  static GPoint points[MAX_SIDE * 2];
  int total = 0;
  for (int i = 0; i < count; i++) {
    points[total++] = hand_point(centre, angle, side[i].along, side[i].across);
  }
  for (int i = count - 1; i >= 0; i--) {
    if (side[i].across) {
      points[total++] = hand_point(centre, angle, side[i].along, -side[i].across);
    }
  }
  GPathInfo info = { .num_points = total, .points = points };
  GPath *hand = gpath_create(&info);

  // The open ring of a Breguet hand.
  const bool ringed = s_settings.hand_style == HANDS_BREGUET;
  const int16_t radius = width / 2 + 2;
  const GPoint ring = hand_point(centre, angle, length * 66 / 100, 0);
  GColor colour = s_palette.foreground;
#if defined(PBL_COLOR)
  if (ringed) {
    // Too fine to show two sides, so it glows as a whole when the light
    // falls across it and dims when it points along the light.
    colour = shaded(colour, light_steps(2 * abs(light_on(angle + TRIG_MAX_ANGLE / 4)) - s_light));
  }
#endif

  // A thin dark border keeps the hands legible where they cross text. The
  // outline in the hand's colour fills the narrow tip, which a fill alone
  // leaves gaps in.
  graphics_context_set_stroke_color(ctx, s_palette.background);
  graphics_context_set_stroke_width(ctx, 4);
  gpath_draw_outline(ctx, hand);
  if (ringed) {
    graphics_context_set_fill_color(ctx, s_palette.background);
    graphics_fill_circle(ctx, ring, radius + 1);
  }
  graphics_context_set_fill_color(ctx, colour);
  gpath_draw_filled(ctx, hand);
  graphics_context_set_stroke_color(ctx, colour);
  graphics_context_set_stroke_width(ctx, 2);
  gpath_draw_outline(ctx, hand);
  gpath_destroy(hand);

  const int step = ringed ? 0 : facet_step(angle);
  if (step) {
#if defined(PBL_COLOR)
    draw_facet(ctx, centre, angle, side, count, 1, shaded(s_palette.foreground, step), true);
    draw_facet(ctx, centre, angle, side, count, -1, shaded(s_palette.foreground, -step), true);
#else
    // Without greys, the side in shade is left open inside its outline.
    draw_facet(ctx, centre, angle, side, count, step > 0 ? -1 : 1, s_palette.background, false);
#endif
  }

  // The baton's inlay, where the hand is wide enough for one.
  const int16_t inlay = width / 2 - 1;
  if (ringed) {
    graphics_context_set_fill_color(ctx, colour);
    graphics_fill_circle(ctx, ring, radius);
    graphics_context_set_fill_color(ctx, s_palette.background);
    graphics_fill_circle(ctx, ring, radius - 2);
  } else if (s_settings.hand_style == HANDS_BATON && inlay > 1) {
    // Down the outer half, like a watch's luminous strip.
    graphics_context_set_stroke_color(ctx, s_palette.background);
    graphics_context_set_stroke_width(ctx, inlay);
    graphics_draw_line(ctx, hand_point(centre, angle, length * 45 / 100, 0),
                       hand_point(centre, angle, length - width / 2 - 2, 0));
  }
}

// The angle of an hour's line from the centre of the dial, as its text sees
// it. On round watches text turns with the dial; on rectangular ones it stays
// upright.
static int32_t text_angle(int hour) {
  const int32_t angle = TRIG_MAX_ANGLE * hour / 12;
  return PBL_IF_ROUND_ELSE(angle, dial_angle(angle));
}

// How far text at an hour reaches from its middle, along the hour's line.
static int32_t text_reach(int hour, GSize size) {
  const int32_t angle = text_angle(hour);
  return (abs(sin_lookup(angle)) * size.w / 2
    + abs(cos_lookup(angle)) * size.h / 2) / TRIG_MAX_RATIO;
}

// The hour numbers in each size: Pebble's own font for them, the blank space
// it leaves above the digits, the digits' height, how far a number reaches
// from its middle, and the bundled fonts of that size.
static const struct {
  const char *font;
  int8_t pad;
  int8_t height;
  int8_t radius;
  const CustomFont *custom;
} NUMBERS[NUMBERS_SIZE_COUNT] = {
#if PBL_DISPLAY_WIDTH >= 200
  [NUMBERS_SMALL] = { FONT_KEY_GOTHIC_18_BOLD, 5, 13, 9, FONTS_NUMERAL_S },
  [NUMBERS_MEDIUM] = { FONT_KEY_GOTHIC_24_BOLD, 7, 17, 12, FONTS_NUMERAL },
  [NUMBERS_LARGE] = { FONT_KEY_GOTHIC_28_BOLD, 8, 20, 14, FONTS_NUMERAL_L },
#else
  [NUMBERS_SMALL] = { FONT_KEY_GOTHIC_14_BOLD, 4, 10, 7, FONTS_NUMERAL_S },
  [NUMBERS_MEDIUM] = { FONT_KEY_GOTHIC_18_BOLD, 5, 13, 9, FONTS_NUMERAL },
  [NUMBERS_LARGE] = { FONT_KEY_GOTHIC_24_BOLD, 7, 17, 12, FONTS_NUMERAL_L },
#endif
};

// How far out the middle of an hour number is.
static int32_t number_distance(GRect bounds, int32_t angle) {
  return edge_distance(bounds, angle) - HOUR_TICK_LENGTH - 3
    - NUMBERS[s_settings.number_size].radius;
}

// How far out the 12, 3, 6 or 9 begins.
static int32_t quarter_edge(GRect bounds, int hour) {
  const int32_t angle = dial_angle(TRIG_MAX_ANGLE * hour / 12);
  const int16_t radius = NUMBERS[s_settings.number_size].radius;
  const GSize size = GSize(hour == 0 ? radius * 2 : radius,
                           NUMBERS[s_settings.number_size].height);
  return number_distance(bounds, angle) - text_reach(hour, size);
}

// About the size of a slot's information: as wide as a step count, so that its
// place does not change with the text.
#define INFO_SIZE GSize(SLOT_SIDE_WIDTH * 4 / 5, VALUE_HEIGHT + LINE_GAP + LABEL_HEIGHT)

// How far out the middle of the information at 2, 4, 8 or 10 can be beside its
// number. They pass each other at a corner, so they are clear of each other
// once they are far enough apart either across or down.
static int32_t beside_number(GRect bounds, int hour) {
  const int32_t angle = text_angle(hour);
  const int32_t across = abs(sin_lookup(angle));
  const int32_t down = abs(cos_lookup(angle));
  const GSize info = INFO_SIZE;
  const int16_t radius = NUMBERS[s_settings.number_size].radius;
  const int32_t width = info.w / 2 + radius + 3;
  const int32_t height = (info.h + NUMBERS[s_settings.number_size].height) / 2 + 3;
  const int32_t by_width = across ? width * TRIG_MAX_RATIO / across : INT32_MAX;
  const int32_t by_height = down ? height * TRIG_MAX_RATIO / down : INT32_MAX;
  return number_distance(bounds, dial_angle(TRIG_MAX_ANGLE * hour / 12))
    - (by_width < by_height ? by_width : by_height);
}

// Whether making room for the 2, 4, 8 and 10 would push the information there
// into each other. At those hours it is half as far up or down as it is out,
// so it needs to be its own height out, and a little more to look clear.
static bool numbers_crowd_info(GRect bounds) {
  if (s_settings.info_layout != LAYOUT_DIAGONAL) {
    return false;
  }
  for (int i = 0; i < POSITION_COUNT; i++) {
    if (beside_number(bounds, slot_hour(i)) < INFO_SIZE.h + 3) {
      return true;
    }
  }
  return false;
}

// Hour numbers sit just inside the ticks.
static NOINLINE void draw_hour_numbers(GContext *ctx, GRect bounds, GPoint centre) {
  const int16_t height = NUMBERS[s_settings.number_size].height;
  const int16_t radius = NUMBERS[s_settings.number_size].radius;
  for (unsigned int hour = 0; hour < 12; hour += s_settings.hour_numbers) {
    if (!number_shown(hour)) {
      continue;
    }
    const int32_t angle = dial_angle(TRIG_MAX_ANGLE * hour / 12);
    const GPoint at = piece_begin(ray_point(centre, angle, number_distance(bounds, angle)),
                                  GSize(radius * 3, height + 8));
    char text[3];
    snprintf(text, sizeof(text), "%u", (hour + 11) % 12 + 1);
    draw_text_line(ctx, text, s_numeral_font.font,
                   hour == 0 ? s_palette.accent : s_palette.foreground,
                   at, at.y - height / 2, s_numeral_font.pad, height, radius * 4);
    piece_end(ctx);
  }
}

// The name on the dial in each size, plain and bold: Pebble's own font for it,
// the blank space above its letters, their height, and the bundled fonts of
// that size.
typedef struct {
  const char *font;
  int8_t pad;
  int8_t height;
  const CustomFont *custom;
} NameFont;

static const NameFont NAMES[NAME_SIZE_COUNT][2] = {
#if PBL_DISPLAY_WIDTH >= 200
  [NAME_SMALL] = { { FONT_KEY_GOTHIC_18, 5, 13, FONTS_LABEL },
                   { FONT_KEY_GOTHIC_18_BOLD, 5, 13, FONTS_NAME_S_BOLD } },
  [NAME_MEDIUM] = { { FONT_KEY_GOTHIC_24, 7, 17, FONTS_NAME_M },
                    { FONT_KEY_GOTHIC_24_BOLD, 7, 17, FONTS_VALUE } },
  [NAME_LARGE] = { { FONT_KEY_GOTHIC_28, 8, 20, FONTS_NAME_L },
                   { FONT_KEY_GOTHIC_28_BOLD, 8, 20, FONTS_NAME_L_BOLD } },
#else
  [NAME_SMALL] = { { FONT_KEY_GOTHIC_14, 4, 10, FONTS_LABEL },
                   { FONT_KEY_GOTHIC_14_BOLD, 4, 10, FONTS_NAME_S_BOLD } },
  [NAME_MEDIUM] = { { FONT_KEY_GOTHIC_18, 5, 13, FONTS_NAME_M },
                    { FONT_KEY_GOTHIC_18_BOLD, 5, 13, FONTS_VALUE } },
  [NAME_LARGE] = { { FONT_KEY_GOTHIC_24, 7, 17, FONTS_NAME_L },
                   { FONT_KEY_GOTHIC_24_BOLD, 7, 17, FONTS_NAME_L_BOLD } },
#endif
};

#if PBL_RECT
// Whether the name, with its middle `distance` from the centre, is clear of
// the information at 12 o'clock and of the 11 and the 1. On a turned dial the
// text stays upright, so these may be beside it as well as below it.
static NOINLINE bool name_is_clear(GRect bounds, GSize name, int32_t distance) {
  const GPoint at = ray_point(GPointZero, dial_angle(0), distance);
  const int16_t radius = NUMBERS[s_settings.number_size].radius;
  for (int hour = -1; hour <= 1; hour++) {
    const int32_t angle = dial_angle(TRIG_MAX_ANGLE * hour / 12);
    GSize size = GSize(radius * 2, NUMBERS[s_settings.number_size].height);
    int32_t out = number_distance(bounds, angle);
    if (hour == 0) {
      size = INFO_SIZE;
      out = text_reach(0, size) + HOUR_HAND_WIDTH / 2 + 2;  // As far in as it goes.
    }
    if (hour != 0 && !number_shown((hour + 12) % 12)) {
      continue;
    }
    const GPoint other = ray_point(GPointZero, angle, out);
    if (abs(at.x - other.x) < (name.w + size.w) / 2 + 2
        && abs(at.y - other.y) < (name.h + size.h) / 2 + 2) {
      return false;
    }
  }
  return true;
}
#endif

// The name chosen in the settings, just inside the 12 o'clock marker (or below
// the "12" when that number shows instead), above the information at 12
// o'clock. A name too long for the dial is cut off with an ellipsis. Returns
// how far out the space left for that information ends.
static int32_t draw_dial_name(GContext *ctx, GRect bounds, GPoint centre) {
  const char *name = s_settings.dial_name;
  const int32_t angle = dial_angle(0);
  const bool numbered = number_shown(0);
  int32_t distance = numbered ? quarter_edge(bounds, 0)
                              : edge_distance(bounds, angle) - HOUR_TICK_LENGTH - 3;
  if (!name[0]) {
    return distance;
  }
  // Varela Round has no bold, so it is drawn twice, a pixel apart.
  const bool twice = s_settings.name_bold && s_settings.info_font == FONT_STYLE_ROUNDED;
  const bool alone = !info_at(0);
  // The 12, the name and the information may not all fit above the
  // information at 3 and 9 o'clock, which reaches half its height up from the
  // centre.
  const int16_t info = VALUE_HEIGHT + LINE_GAP + LABEL_HEIGHT;
  const bool turned = PBL_IF_RECT_ELSE(angle != 0, false);
  const int32_t room = numbered && !alone && !turned ? distance - 5 - info - info / 2 : INT16_MAX;
  // As far down as the 11 and the 1, it has to fit between them. They are as
  // far apart as they are from the centre, or a little more where the numbers
  // follow a straight edge.
  const int32_t out = number_distance(bounds, angle);
  const int32_t beside = PBL_IF_ROUND_ELSE(out * 87 / 100, out)
    + NUMBERS[s_settings.number_size].height / 2;
  const int16_t gap = PBL_IF_ROUND_ELSE(out, out * 115 / 100)
    - NUMBERS[s_settings.number_size].radius * 2 - 2;

  // The largest size that fits, up to the one chosen. A name too long even
  // when small is cut off, and one without the space for that is left out.
  const StyledFont *font;
  int16_t height, widest;
  GSize text;
  bool fits;
  int size = s_settings.name_size;
  while (true) {
    font = &s_name_fonts[size];
    height = NAMES[size][0].height;
    const bool between = !alone && s_settings.hour_numbers == 1 && distance - 3 - height < beside;
    widest = between ? gap : SLOT_WIDE_WIDTH;
    text = graphics_text_layout_get_content_size(
      name, font->font, GRect(0, 0, bounds.size.w, height + font->pad * 2),
      GTextOverflowModeTrailingEllipsis, GTextAlignmentCenter);
    fits = height <= room;
#if PBL_RECT
    if (turned && !alone) {
      const GSize cut = GSize(text.w < widest ? text.w : widest, height);
      fits = name_is_clear(bounds, cut, distance - 3 - text_reach(0, cut));
    }
#endif
    if (size == NAME_SMALL || (fits && (!between || text.w <= widest))) {
      break;
    }
    size--;
  }
  if (!fits) {
    return distance;
  }
  if (text.w > widest) {
    text = graphics_text_layout_get_content_size(
      name, font->font, GRect(0, 0, widest, height + font->pad * 2),
      GTextOverflowModeTrailingEllipsis, GTextAlignmentCenter);
  }
  // Keep the whole name clear of the marker or the 12.
  const int32_t reach = text_reach(0, GSize(text.w, height));
  distance -= 3 + reach;
  // With nothing shown at 12 o'clock, the name moves down into that space, but
  // stays above any information at 10 and 2, which is half as far up as it is
  // out.
  int32_t middle = edge_distance(bounds, angle) * SLOT_DISTANCE_PERCENT / 100;
  if (info_at(10) || info_at(2)) {
    const int32_t beside_info = edge_distance(bounds, dial_angle(TRIG_MAX_ANGLE / 6))
      * DIAGONAL_DISTANCE_PERCENT / 200 + info / 2 + 2 + reach;
    middle = middle > beside_info ? middle : beside_info;
  }
  if (alone && middle < distance) {
    distance = middle;
  }

  const int16_t width = text.w + 8;
  const GPoint at = piece_begin(ray_point(centre, angle, distance),
                                GSize(width, height + 8));
  const int16_t top = at.y - height / 2 - font->pad;
  graphics_context_set_text_color(ctx, s_palette.label);
  for (int i = 0; i <= twice; i++) {
    graphics_draw_text(ctx, name, font->font,
                       GRect(at.x - width / 2 + i, top, width, height + font->pad * 2),
                       GTextOverflowModeTrailingEllipsis, GTextAlignmentCenter, NULL);
  }
  piece_end(ctx);
  return distance - reach;
}

// How far out the middle of a position's information is. Where an hour number
// shows as well, the information moves in as far as it needs to: clear of the
// number, and of the name at 12 o'clock, which leaves the space up to
// `top_edge`.
static NOINLINE int32_t slot_distance(GRect bounds, int position, int32_t top_edge) {
  const int hour = slot_hour(position);
  const int32_t angle = dial_angle(TRIG_MAX_ANGLE * hour / 12);
  const int32_t distance = edge_distance(bounds, angle)
    * (hour % 3 ? DIAGONAL_DISTANCE_PERCENT : hour % 6 ? 52 : SLOT_DISTANCE_PERCENT) / 100;
  // At 12 it also keeps clear of a large name.
  if (!number_shown(hour) && hour) {
    return distance;
  }
  if (hour % 3) {
    const int32_t beside = beside_number(bounds, hour);
    return distance < beside ? distance : beside;
  }
  const int32_t reach = text_reach(hour, INFO_SIZE);
  int32_t furthest = (hour == 0 ? top_edge : quarter_edge(bounds, hour)) - 3 - reach;
  if (hour == 0 && s_settings.slots[position] == SLOT_BATTERY
      && (!s_bluetooth_connected || quiet_time_is_active())) {
    furthest -= 13;  // Room for the alerts above it.
  }
  // Not so far in that it runs into the middle of the hands. At 3 and 9 the
  // text is above and below that, so it can come closer.
  const int32_t nearest = reach + (hour % 6 ? 1 : HOUR_HAND_WIDTH / 2 + 2);
  if (furthest < nearest) {
    furthest = nearest;
  }
  return distance < furthest ? distance : furthest;
}

static void draw_weather(GContext *ctx, GPoint at, int16_t width) {
  char temperature[16];
  if (s_temperature == NO_TEMPERATURE) {
    snprintf(temperature, sizeof(temperature), "--\xc2\xb0");
  } else {
    snprintf(temperature, sizeof(temperature), "%d\xc2\xb0", (int)s_temperature);
  }
  draw_complication(ctx, at, width, temperature, s_palette.foreground,
                    s_condition[0] ? s_condition : "WEATHER");
}

static void draw_date(GContext *ctx, GPoint at, int16_t width, const struct tm *t) {
  char day[4];
  char date[4];
  strftime(day, sizeof(day), "%a", t);
  for (char *c = day; *c; c++) {
    if (*c >= 'a' && *c <= 'z') {
      *c -= 'a' - 'A';
    }
  }
  strftime(date, sizeof(date), "%d", t);
  draw_complication(ctx, at, width, date, s_palette.accent, day);
}

// Battery percentage and gauge, with any alerts above them.
static void draw_battery(GContext *ctx, GPoint at, int16_t width) {
  char percent[8];
  snprintf(percent, sizeof(percent), "%d%%", s_battery.charge_percent);
  const bool low = !s_battery.is_charging && s_battery.charge_percent <= LOW_BATTERY_PERCENT;
  draw_complication(ctx, at, width, percent,
                    low ? COLOR_WARNING : s_palette.foreground, NULL);
  draw_battery_icon(ctx, GPoint(at.x, at.y + VALUE_HEIGHT / 2 + LINE_GAP + 4));
  draw_status_icons(ctx, GPoint(at.x, at.y - VALUE_HEIGHT - 6));
}

// Health data, or the month and year on watches without it.
static void draw_health(GContext *ctx, GPoint at, int16_t width, const struct tm *t) {
  char value[16];
#if defined(PBL_HEALTH)
  const char *label;
  format_metric(s_metric, value, sizeof(value), &label);
#else
  char label[8];
  strftime(value, sizeof(value), "%b", t);
  strftime(label, sizeof(label), "%Y", t);
#endif
  draw_complication(ctx, at, width, value, s_palette.foreground, label);
}

static void draw_slot(GContext *ctx, SlotKind kind, GPoint at, int16_t width,
                      const struct tm *t) {
  switch (kind) {
    case SLOT_WEATHER: draw_weather(ctx, at, width); break;
    case SLOT_DATE: draw_date(ctx, at, width, t); break;
    case SLOT_BATTERY: draw_battery(ctx, at, width); break;
    case SLOT_HEALTH: draw_health(ctx, at, width, t); break;
    default: break;
  }
}

static void canvas_update_proc(Layer *layer, GContext *ctx) {
  // The whole screen, even while a Timeline Quick View covers the bottom of
  // it: the watch draws that over the face, which stays as it is.
  const GRect bounds = layer_get_bounds(layer);
  const GPoint centre = grect_center_point(&bounds);
  s_crowded = numbers_crowd_info(bounds);
  const time_t now = time(NULL);
  const struct tm *t = localtime(&now);

  graphics_context_set_antialiased(ctx, true);
  graphics_context_set_fill_color(ctx, s_palette.background);
  graphics_fill_rect(ctx, layer_get_bounds(layer), 0, GCornerNone);

#if defined(PBL_ROUND)
  // With the dial turned, the text is collected first (see "Turned text").
  s_collecting = s_settings.rotation != 0;
  if (s_collecting) {
    // Turning the text needs the screen's pixels; without them it stays upright.
    GBitmap *frame = graphics_capture_frame_buffer(ctx);
    s_collecting = frame != NULL;
    if (frame) {
      graphics_release_frame_buffer(ctx, frame);
    }
  }
  const GRect screen = layer_get_bounds(layer);
  s_scratch = grect_center_point(&screen);
  if (!s_collecting) {
    draw_ticks(ctx, bounds, centre);
  }
#else
  draw_ticks(ctx, bounds, centre);
#endif
  if (s_settings.hour_numbers) {
    draw_hour_numbers(ctx, bounds, centre);
  }
  const int32_t top_edge = draw_dial_name(ctx, bounds, centre);

  const int32_t reach_x = edge_distance(bounds, TRIG_MAX_ANGLE / 4);
  const int32_t reach_y = edge_distance(bounds, 0);

  // Each slot sits part of the way out towards the edge along its turned
  // direction. Its text is turned with it on round watches, and stays upright
  // on rectangular ones.
  for (int position = 0; position < POSITION_COUNT; position++) {
    if (s_settings.slots[position] == SLOT_NONE) {
      continue;
    }
    const int hour = slot_hour(position);
    const int32_t angle = dial_angle(TRIG_MAX_ANGLE * hour / 12);
    const int16_t width = hour % 3 ? SLOT_SIDE_WIDTH + 8
      : hour % 6 ? SLOT_SIDE_WIDTH : SLOT_WIDE_WIDTH;
    // Tall enough for the battery's icons above and gauge below its value.
    const GPoint at = piece_begin(
      ray_point(centre, angle, slot_distance(bounds, position, top_edge)),
      GSize(width + 4, VALUE_HEIGHT * 2 + 28));
    draw_slot(ctx, s_settings.slots[position], at, width, t);
    piece_end(ctx);
  }

#if defined(PBL_ROUND)
  if (s_collecting) {
    s_collecting = false;
    draw_ticks(ctx, bounds, centre);
    draw_pieces(ctx);
  }
#endif

  // Hands on top of everything.
  const int16_t minute_length = (reach_x < reach_y ? reach_x : reach_y) - HOUR_TICK_LENGTH - 4;
  const int16_t hour_length = minute_length * 62 / 100;
  const int32_t minute_angle = dial_angle(TRIG_MAX_ANGLE * t->tm_min / 60);
  const int32_t hour_angle = dial_angle(TRIG_MAX_ANGLE * ((t->tm_hour % 12) * 60 + t->tm_min) / 720);
  draw_hand(ctx, centre, hour_angle, hour_length, HOUR_HAND_WIDTH, 6);
  draw_hand(ctx, centre, minute_angle, minute_length, MINUTE_HAND_WIDTH, 8);

  if (seconds_shown()) {
    const int32_t second_angle = dial_angle(TRIG_MAX_ANGLE * t->tm_sec / 60);
    graphics_context_set_stroke_color(ctx, s_palette.accent);
    graphics_context_set_stroke_width(ctx, 1);
    graphics_draw_line(ctx, ray_point(centre, second_angle + TRIG_MAX_ANGLE / 2, 12),
                       ray_point(centre, second_angle, minute_length + 2));
  }

  graphics_context_set_fill_color(ctx, s_palette.accent);
  graphics_fill_circle(ctx, centre, HOUR_HAND_WIDTH / 2 + 2);
  graphics_context_set_fill_color(ctx, s_palette.background);
  graphics_fill_circle(ctx, centre, 2);

#if defined(PBL_COLOR)
  if (s_light) {
    draw_shine(ctx, bounds, centre);
  }
#endif
}


// ---------------------------------------------------------------------------
// Events

static void request_weather(void) {
  DictionaryIterator *iterator;
  if (app_message_outbox_begin(&iterator) != APP_MSG_OK) {
    return;
  }
  dict_write_uint8(iterator, MESSAGE_KEY_REQUEST_WEATHER, 1);
  app_message_outbox_send();
}

static void tick_handler(struct tm *tick_time, TimeUnits units_changed) {
  layer_mark_dirty(s_canvas);
  if (slot_shown(SLOT_WEATHER) && (units_changed & MINUTE_UNIT)
      && tick_time->tm_min % WEATHER_REFRESH_MINUTES == 0) {
    request_weather();
  }
}

// ---------------------------------------------------------------------------
// Second hand
//
// Drawing the face every second is what makes the second hand use battery. It
// can show for a minute at a time instead, from a tap or flick of the wrist or
// from the face opening; the rest of the time the face updates once a minute.

#define SECONDS_SHOWN_MS (60 * 1000)

static void subscribe_ticks(void) {
  tick_timer_service_subscribe(seconds_shown() ? SECOND_UNIT : MINUTE_UNIT, tick_handler);
}

static void hide_seconds(void *context) {
  s_seconds_timer = NULL;
  subscribe_ticks();
  layer_mark_dirty(s_canvas);
}

// Starts the minute, or starts it again while the hand is showing.
static void show_seconds(void) {
  if (s_seconds_timer) {
    app_timer_reschedule(s_seconds_timer, SECONDS_SHOWN_MS);
    return;
  }
  s_seconds_timer = app_timer_register(SECONDS_SHOWN_MS, hide_seconds, NULL);
  subscribe_ticks();
  layer_mark_dirty(s_canvas);
}

static void tap_handler(AccelAxisType axis, int32_t direction) {
  if (s_settings.second_hand == SECONDS_FOR_A_MINUTE) {
    show_seconds();
  }
#if defined(PBL_HEALTH)
  show_next_metric();
#endif
}

// Follows the settings. Taps are only watched for while they do something.
static void update_seconds(void) {
  static bool s_watching_taps;
  if (s_seconds_timer) {
    app_timer_cancel(s_seconds_timer);
    s_seconds_timer = NULL;
  }
  subscribe_ticks();
  bool taps = false;
#if defined(PBL_HEALTH)
  taps = slot_shown(SLOT_HEALTH);
#endif
  if (s_settings.second_hand == SECONDS_FOR_A_MINUTE) {
    taps = true;
    show_seconds();
  }
  if (taps && !s_watching_taps) {
    accel_tap_service_subscribe(tap_handler);
  } else if (!taps && s_watching_taps) {
    accel_tap_service_unsubscribe();
  }
  s_watching_taps = taps;
}

// ---------------------------------------------------------------------------
// Motion
//
// With the shine turned on, the accelerometer is read ten times a second and
// checked twice a second, which costs little. Moving the watch while its face
// is turned up switches to quick updates so the light can follow the wrist;
// after a few still seconds the light fades and the slow checks resume.
// Turning the face away ends it at once.
//
// Readings follow the pull of gravity, in thousandths of g: lowering 3
// o'clock makes x positive, lowering 12 o'clock makes y positive, and the
// watch lying face up reads a z of about -1000.

#if defined(PBL_COLOR)
#define SHINE_IDLE_SAMPLES 5      // per update at 10 a second: twice a second
#define SHINE_MOVING_SAMPLES 3    // per update at 25 a second: about 8 a second
#define SHINE_START_MG 80         // a movement this large starts the shine
#define SHINE_STILL_MG 40         // drifting less than this counts as still
#define SHINE_STILL_UPDATES 25    // about 3 seconds still fades the shine
#define SHINE_FACE_UP_MG -400     // z below this: the face is turned upwards
#define SHINE_TILT_MG 250         // the furthest the tilt counts from its rest
#define SHINE_SETTLE 20           // how slowly the resting tilt catches up
#define SHINE_FADE (LIGHT_FULL / 5) // change in strength per update
#define SHINE_REDRAW_ANGLE DEGREES(2) // light movement worth redrawing for
// Where the light falls from with the wrist at rest: a lamp above and a
// little to the left. Tilting the watch moves it from there. Nearer than
// SHINE_NEAR_MG to straight overhead, no side is lit and the light weakens.
#define SHINE_LAMP_X -60
#define SHINE_LAMP_Y 130
#define SHINE_NEAR_MG 110

static bool s_shine_subscribed;
static bool s_shine_moving;
static bool s_have_tilt;
static int16_t s_still_updates;
// Where the watch was when it last stopped moving. Comparing with this rather
// than the previous update lets a slow, steady turn count as movement.
static int32_t s_still_x, s_still_y;
// The last averaged reading, and the tilt the wrist is settling at. The light
// sits in the middle at the settled tilt and moves as the wrist turns from it.
static int32_t s_tilt_x, s_tilt_y;
static int32_t s_rest_x, s_rest_y;
// The smoothed direction of the light, and how far it has faded in.
static int32_t s_lamp_x, s_lamp_y;
static int32_t s_glow;

static void apply_shine_sampling(void *context) {
  if (!s_shine_subscribed) {
    return;
  }
  accel_service_set_sampling_rate(s_shine_moving ? ACCEL_SAMPLING_25HZ : ACCEL_SAMPLING_10HZ);
  accel_service_set_samples_per_update(s_shine_moving ? SHINE_MOVING_SAMPLES
                                                      : SHINE_IDLE_SAMPLES);
}

static void clear_light(void) {
  s_glow = 0;
  if (s_light) {
    s_light = 0;
    layer_mark_dirty(s_canvas);
  }
}

static void shine_set_moving(bool moving) {
  s_shine_moving = moving;
  s_still_updates = 0;
  // Changing the accelerometer's rate from inside its own handler crashes the
  // app, so the change waits until the handler has returned.
  app_timer_register(0, apply_shine_sampling, NULL);
  if (!moving) {
    clear_light();
  }
}

// Moves a resting tilt towards the current one. It never trails by more than
// SHINE_TILT_MG, so after a large movement, such as raising the wrist, the
// light still answers straight away.
static int32_t settle(int32_t rest, int32_t tilt) {
  rest += (tilt - rest) / SHINE_SETTLE;
  return rest < tilt - SHINE_TILT_MG ? tilt - SHINE_TILT_MG
    : rest > tilt + SHINE_TILT_MG ? tilt + SHINE_TILT_MG : rest;
}

// Points the light for the current tilt and redraws if it looks different.
// The light gathers on the side of the watch that is raised, as a highlight
// does on a domed glass. Halving the change each update smooths a shaky hand.
static void move_light(void) {
  s_lamp_x += (SHINE_LAMP_X - (s_tilt_x - s_rest_x) - s_lamp_x) / 2;
  s_lamp_y += (SHINE_LAMP_Y - (s_tilt_y - s_rest_y) - s_lamp_y) / 2;
  const int32_t reach = square_root(s_lamp_x * s_lamp_x + s_lamp_y * s_lamp_y);
  const int32_t light = reach < SHINE_NEAR_MG ? s_glow * reach / SHINE_NEAR_MG : s_glow;
  const int32_t angle = atan2_lookup(s_lamp_x, s_lamp_y);
  const int32_t turn = (angle - s_light_angle) & (TRIG_MAX_ANGLE - 1);
  if (abs(light - s_light) >= LIGHT_FULL / 16
      || (turn >= SHINE_REDRAW_ANGLE && turn <= TRIG_MAX_ANGLE - SHINE_REDRAW_ANGLE)) {
    s_light = light;
    s_light_angle = angle;
    layer_mark_dirty(s_canvas);
  }
}

static void shine_accel_handler(AccelData *data, uint32_t count) {
  int32_t sum_x = 0, sum_y = 0, sum_z = 0, readings = 0, swing = 0;
  for (uint32_t i = 0; i < count; i++) {
    // The vibration motor shakes the readings.
    if (data[i].did_vibrate) {
      continue;
    }
    sum_x += data[i].x;
    sum_y += data[i].y;
    sum_z += data[i].z;
    readings++;
    const int32_t moved = abs(data[i].x - s_tilt_x) + abs(data[i].y - s_tilt_y);
    swing = moved > swing ? moved : swing;
  }
  if (readings == 0) {
    return;
  }
  const int32_t x = sum_x / readings;
  const int32_t y = sum_y / readings;
  const bool face_up = sum_z / readings < SHINE_FACE_UP_MG;
  if (!s_have_tilt) {
    s_have_tilt = true;
    s_tilt_x = s_rest_x = x;
    s_tilt_y = s_rest_y = y;
    return;
  }

  if (!s_shine_moving) {
    if (swing < SHINE_START_MG || !face_up) {
      s_tilt_x = s_rest_x = x;
      s_tilt_y = s_rest_y = y;
      return;
    }
    // The resting tilt stays where the watch was before it moved.
    shine_set_moving(true);
    s_still_x = x;
    s_still_y = y;
    s_lamp_x = SHINE_LAMP_X;
    s_lamp_y = SHINE_LAMP_Y;
  } else {
    if (abs(x - s_still_x) + abs(y - s_still_y) < SHINE_STILL_MG) {
      s_still_updates++;
    } else {
      s_still_updates = 0;
      s_still_x = x;
      s_still_y = y;
    }
    // The light fades in while the watch moves and out once it has been still.
    s_glow += s_still_updates < SHINE_STILL_UPDATES ? SHINE_FADE : -SHINE_FADE;
    s_glow = s_glow > LIGHT_FULL ? LIGHT_FULL : s_glow;
    if (s_glow <= 0 || !face_up) {
      shine_set_moving(false);
      s_tilt_x = s_rest_x = x;
      s_tilt_y = s_rest_y = y;
      return;
    }
  }
  s_tilt_x = x;
  s_tilt_y = y;
  s_rest_x = settle(s_rest_x, x);
  s_rest_y = settle(s_rest_y, y);
  move_light();
}

// Reads the accelerometer only while the shine is turned on.
static void update_shine_subscription(void) {
  const bool wanted = s_settings.shine;
  if (wanted == s_shine_subscribed) {
    return;
  }
  s_shine_subscribed = wanted;
  s_have_tilt = false;
  s_shine_moving = false;
  clear_light();
  if (s_shine_subscribed) {
    accel_data_service_subscribe(SHINE_IDLE_SAMPLES, shine_accel_handler);
    accel_service_set_sampling_rate(ACCEL_SAMPLING_10HZ);
  } else {
    accel_data_service_unsubscribe();
  }
}
#else
static void update_shine_subscription(void) {
}
#endif

static void battery_handler(BatteryChargeState state) {
  s_battery = state;
  layer_mark_dirty(s_canvas);
}

static void bluetooth_handler(bool connected) {
  if (s_bluetooth_connected && !connected && s_settings.disconnect_vibe
      && !quiet_time_is_active()) {
    vibes_double_pulse();
  }
  s_bluetooth_connected = connected;
  layer_mark_dirty(s_canvas);
}

// Clay sends toggles as numbers and dropdown choices as strings.
static int32_t tuple_int(const Tuple *tuple) {
  return tuple->type == TUPLE_CSTRING ? atoi(tuple->value->cstring) : tuple->value->int32;
}

static void unload_fonts(void) {
  styled_font_unload(&s_numeral_font);
  styled_font_unload(&s_value_font);
  styled_font_unload(&s_label_font);
  for (int size = 0; size < NAME_SIZE_COUNT; size++) {
    styled_font_unload(&s_name_fonts[size]);
  }
}

// Loads the chosen font styles: one for the hour numbers, one for the
// information.
static void load_fonts(void) {
  unload_fonts();
  styled_font_load(&s_numeral_font, s_settings.number_font, NUMBERS[s_settings.number_size].font,
                   NUMBERS[s_settings.number_size].pad, NUMBERS[s_settings.number_size].custom);
  styled_font_load(&s_value_font, s_settings.info_font, VALUE_FONT, VALUE_PAD, FONTS_VALUE);
  styled_font_load(&s_label_font, s_settings.info_font, LABEL_FONT, LABEL_PAD, FONTS_LABEL);
  for (int size = 0; size < NAME_SIZE_COUNT && size <= s_settings.name_size; size++) {
    const NameFont *name = &NAMES[size][s_settings.name_bold];
    styled_font_load(&s_name_fonts[size], s_settings.info_font, name->font, name->pad, name->custom);
  }
}

static bool read_settings(DictionaryIterator *iterator) {
  static const uint32_t *slot_keys[POSITION_COUNT] = {
    &MESSAGE_KEY_SLOT_TOP, &MESSAGE_KEY_SLOT_RIGHT, &MESSAGE_KEY_SLOT_BOTTOM, &MESSAGE_KEY_SLOT_LEFT,
  };
  bool changed = false;
  const Tuple *tuple;

  if ((tuple = dict_find(iterator, MESSAGE_KEY_THEME))) {
    s_settings.light_theme = tuple_int(tuple) == 1;
    changed = true;
  }
  if ((tuple = dict_find(iterator, MESSAGE_KEY_ACCENT_COLOR))) {
    const int32_t colour = tuple_int(tuple);  // Negative for none.
    s_settings.accent_argb = colour < 0 ? NO_ACCENT : GColorFromHEX(colour).argb;
    changed = true;
  }
  if ((tuple = dict_find(iterator, MESSAGE_KEY_HOUR_NUMBERS))) {
    const int32_t step = tuple_int(tuple);
    s_settings.hour_numbers = step >= 0 && step <= MAX_NUMBER_STEP ? step : 0;
    changed = true;
  }
  if ((tuple = dict_find(iterator, MESSAGE_KEY_QUARTER_NUMBERS))) {
    s_settings.quarter_numbers = tuple_int(tuple) != 0;
    changed = true;
  }
  if ((tuple = dict_find(iterator, MESSAGE_KEY_MINUTE_TICKS))) {
    s_settings.minute_ticks = tuple_int(tuple) != 0;
    changed = true;
  }
  if ((tuple = dict_find(iterator, MESSAGE_KEY_HAND_STYLE))) {
    const int32_t style = tuple_int(tuple);
    s_settings.hand_style = style >= 0 && style < HANDS_COUNT ? style : HANDS_TAPERED;
    changed = true;
  }
  if ((tuple = dict_find(iterator, MESSAGE_KEY_SECOND_HAND))) {
    const int32_t when = tuple_int(tuple);
    s_settings.second_hand = when >= 0 && when < SECONDS_COUNT ? when : SECONDS_NEVER;
    changed = true;
  }
  if ((tuple = dict_find(iterator, MESSAGE_KEY_NAME_SIZE))) {
    const int32_t size = tuple_int(tuple);
    s_settings.name_size = size >= 0 && size < NAME_SIZE_COUNT ? size : NAME_SMALL;
    changed = true;
  }
  if ((tuple = dict_find(iterator, MESSAGE_KEY_NAME_BOLD))) {
    s_settings.name_bold = tuple_int(tuple) != 0;
    changed = true;
  }
  if ((tuple = dict_find(iterator, MESSAGE_KEY_SHINE))) {
    s_settings.shine = tuple_int(tuple) != 0;
    changed = true;
  }
  if ((tuple = dict_find(iterator, MESSAGE_KEY_DISCONNECT_VIBE))) {
    s_settings.disconnect_vibe = tuple_int(tuple) != 0;
    changed = true;
  }
  if ((tuple = dict_find(iterator, MESSAGE_KEY_NUMBER_FONT))) {
    s_settings.number_font = tuple_int(tuple) % FONT_STYLE_COUNT;
    changed = true;
  }
  if ((tuple = dict_find(iterator, MESSAGE_KEY_INFO_LAYOUT))) {
    s_settings.info_layout = tuple_int(tuple) == LAYOUT_DIAGONAL ? LAYOUT_DIAGONAL
                                                                 : LAYOUT_STRAIGHT;
    changed = true;
  }
  if ((tuple = dict_find(iterator, MESSAGE_KEY_NUMBER_SIZE))) {
    const int32_t size = tuple_int(tuple);
    s_settings.number_size = size >= 0 && size < NUMBERS_SIZE_COUNT ? size : NUMBERS_MEDIUM;
    changed = true;
  }
  if ((tuple = dict_find(iterator, MESSAGE_KEY_INFO_FONT))) {
    s_settings.info_font = tuple_int(tuple) % FONT_STYLE_COUNT;
    changed = true;
  }
  if ((tuple = dict_find(iterator, MESSAGE_KEY_ROTATION))) {
    const int32_t degrees = tuple_int(tuple) % 360;
    s_settings.rotation = degrees > 180 ? degrees - 360 : degrees < -180 ? degrees + 360 : degrees;
    changed = true;
  }
  if ((tuple = dict_find(iterator, MESSAGE_KEY_DIAL_NAME)) && tuple->type == TUPLE_CSTRING) {
    strncpy(s_settings.dial_name, tuple->value->cstring, sizeof(s_settings.dial_name) - 1);
    s_settings.dial_name[sizeof(s_settings.dial_name) - 1] = '\0';
    changed = true;
  }
  for (int i = 0; i < POSITION_COUNT; i++) {
    if ((tuple = dict_find(iterator, *slot_keys[i]))) {
      const int32_t kind = tuple_int(tuple);
      s_settings.slots[i] = kind >= 0 && kind < SLOT_KIND_COUNT ? kind : SLOT_NONE;
      changed = true;
    }
  }
  return changed;
}

static void inbox_received(DictionaryIterator *iterator, void *context) {
  const Tuple *temperature = dict_find(iterator, MESSAGE_KEY_TEMPERATURE);
  const Tuple *condition = dict_find(iterator, MESSAGE_KEY_CONDITION);
  if (temperature) {
    s_temperature = temperature->value->int32;
    persist_write_int(PERSIST_KEY_TEMPERATURE, s_temperature);
  }
  if (condition) {
    strncpy(s_condition, condition->value->cstring, sizeof(s_condition) - 1);
    s_condition[sizeof(s_condition) - 1] = '\0';
    persist_write_string(PERSIST_KEY_CONDITION, s_condition);
  }

  if (read_settings(iterator)) {
    persist_write_data(PERSIST_KEY_SETTINGS, &s_settings, sizeof(s_settings));
    apply_palette();
    load_fonts();
    window_set_background_color(s_window, s_palette.background);
    update_seconds();
    update_shine_subscription();
  }
  layer_mark_dirty(s_canvas);
}

// ---------------------------------------------------------------------------
// Lifecycle

static void window_load(Window *window) {
  Layer *root = window_get_root_layer(window);
  s_canvas = layer_create(layer_get_bounds(root));
  layer_set_update_proc(s_canvas, canvas_update_proc);
  layer_add_child(root, s_canvas);
}

static void window_unload(Window *window) {
  layer_destroy(s_canvas);
}

static void load_saved_state(void) {
  settings_set_defaults(&s_settings);
  if (persist_exists(PERSIST_KEY_SETTINGS)) {
    Settings saved;
    const int size = persist_read_data(PERSIST_KEY_SETTINGS, &saved, sizeof(saved));
    if (size == settings_size(saved.version)) {
      memcpy(&s_settings, &saved, size);
      if (saved.version < 7) {
        // Version 6 saved padding where this now sits.
        s_settings.minute_ticks = true;
      }
      if (saved.version == 8) {
        s_settings.quarter_numbers = true;
      }
      if (saved.version == 10) {
        s_settings.info_layout = LAYOUT_STRAIGHT;
      }
      if (saved.version < 12) {
        // The name was only bold in what is now the medium size, and always.
        s_settings.name_bold = s_settings.name_size == NAME_MEDIUM;
      }
      if (s_settings.rim_glint) {
        s_settings.shine = true;
        s_settings.rim_glint = false;
      }
      s_settings.version = SETTINGS_VERSION;
    }
  }
  apply_palette();

  if (persist_exists(PERSIST_KEY_TEMPERATURE)) {
    s_temperature = persist_read_int(PERSIST_KEY_TEMPERATURE);
  }
  if (persist_exists(PERSIST_KEY_CONDITION)) {
    persist_read_string(PERSIST_KEY_CONDITION, s_condition, sizeof(s_condition));
  }
#if defined(PBL_HEALTH)
  s_metric = persist_exists(PERSIST_KEY_METRIC)
    ? (Metric)persist_read_int(PERSIST_KEY_METRIC) % METRIC_COUNT
    : METRIC_STEPS;
  if (!metric_available(s_metric)) {
    s_metric = METRIC_STEPS;
  }
#endif
}

static void init(void) {
  load_saved_state();
  load_fonts();
  s_battery = battery_state_service_peek();
  s_bluetooth_connected = connection_service_peek_pebble_app_connection();

  s_window = window_create();
  window_set_background_color(s_window, s_palette.background);
  window_set_window_handlers(s_window, (WindowHandlers) {
    .load = window_load,
    .unload = window_unload,
  });
  window_stack_push(s_window, true);

  update_seconds();
  battery_state_service_subscribe(battery_handler);
  connection_service_subscribe((ConnectionHandlers) {
    .pebble_app_connection_handler = bluetooth_handler,
  });
#if defined(PBL_HEALTH)
  health_service_events_subscribe(health_handler, NULL);
#endif

  update_shine_subscription();

  // Settings from the phone arrive as one message with every option.
  app_message_register_inbox_received(inbox_received);
  // With a long dial name in a non-Latin script it nears 256 bytes, and a larger message is dropped without a word.
  app_message_open(512, 32);
}

static void deinit(void) {
  tick_timer_service_unsubscribe();
  battery_state_service_unsubscribe();
  connection_service_unsubscribe();
#if defined(PBL_HEALTH)
  health_service_events_unsubscribe();
#endif
  accel_tap_service_unsubscribe();
#if defined(PBL_COLOR)
  if (s_shine_subscribed) {
    accel_data_service_unsubscribe();
  }
#endif
  window_destroy(s_window);
  unload_fonts();
}

int main(void) {
  init();
  app_event_loop();
  deinit();
}
