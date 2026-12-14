// Brainrot Brake — Pebble watch app (emery + gabbro)
// Shows today's short-video minutes / swipes / budget from the
// independent Brainrot Brake companion (port 18766). Long-press SELECT (3 s) unlocks +5 minutes
// when the daily budget friction overlay is up. Short SELECT refreshes.
#include <pebble.h>

#define KEY_CMD 10000
#define KEY_STATUS 10001
#define KEY_TODAY 10002
#define KEY_SWIPES 10003
#define KEY_BUDGET 10004
#define KEY_SESSION 10005
#define KEY_LOCKED 10006
#define KEY_THRESHOLD 10007
#define KEY_BIBI 10008
#define KEY_VIBE 10009

static Window *s_window;
static TextLayer *s_title, *s_big, *s_detail, *s_hint, *s_status;
static Layer *s_bar;
static int s_today = -1, s_swipes = 0, s_budget = 30, s_session = 0, s_locked = 0;
static int s_threshold = 10, s_bibi = 1, s_prev_locked = 0, s_prev_session = 0;
static int s_vibe_mode = 2;  // companion-selected: 0 short, 1 long, 2 double
static bool s_zh = false;
static char s_big_buf[32], s_detail_buf[96];

static void send_cmd(int cmd) {
  DictionaryIterator *iter;
  if (app_message_outbox_begin(&iter) != APP_MSG_OK) return;
  dict_write_int32(iter, KEY_CMD, cmd);
  app_message_outbox_send();
}

static void bar_draw(Layer *layer, GContext *ctx) {
  GRect b = layer_get_bounds(layer);
  graphics_context_set_fill_color(ctx, GColorDarkGray);
  graphics_fill_rect(ctx, b, 4, GCornersAll);
  if (s_today >= 0 && s_budget > 0) {
    int pct = s_today * 100 / s_budget;
    if (pct > 100) pct = 100;
    GRect fill = GRect(0, 0, b.size.w * pct / 100, b.size.h);
    graphics_context_set_fill_color(ctx,
        pct >= 100 ? GColorRed : (pct >= 70 ? GColorOrange : GColorGreen));
    graphics_fill_rect(ctx, fill, 4, GCornersAll);
  }
}

static void refresh_ui(void) {
  if (s_today < 0) {
    snprintf(s_big_buf, sizeof(s_big_buf), "-- min");
    snprintf(s_detail_buf, sizeof(s_detail_buf), "%s",
        s_zh ? "等待伴侣…" : "Waiting for companion…");
  } else {
    snprintf(s_big_buf, sizeof(s_big_buf), "%d/%d min", s_today, s_budget);
    snprintf(s_detail_buf, sizeof(s_detail_buf),
        s_zh ? "滑动 %d 次 · 本次连续 %d 分钟%s"
             : "%d swipes · session %d min%s",
        s_swipes, s_session,
        s_locked ? (s_zh ? "\n预算用完！" : "\nBUDGET USED UP!") : "");
  }
  text_layer_set_text(s_big, s_big_buf);
  text_layer_set_text(s_detail, s_detail_buf);
  // Always show the unlock gesture (Jay 2026-12-14: "SELECT: refresh"
  // hid the +5 action; short-press still refreshes, unadvertised).
  text_layer_set_text(s_hint, s_zh
      ? "长按选择键 3 秒\n预算 +5 分钟"
      : "Hold SELECT 3s\nfor +5 min budget");
  layer_mark_dirty(s_bar);
}

// Bibi: watch speaker beeps while the app is open (background alerts
// cannot carry custom sound; companion phone beep is the fallback).
static void play_bibi(void) {
#ifdef PBL_SPEAKER
  static const SpeakerNote notes[] = {
    {88, SpeakerWaveformSquare, 180, 127, 0},  // E6 beep
    {0,  SpeakerWaveformSquare, 120, 0, 0},    // rest
    {88, SpeakerWaveformSquare, 180, 127, 0},
    {0,  SpeakerWaveformSquare, 120, 0, 0},
    {88, SpeakerWaveformSquare, 300, 127, 0},
  };
  speaker_play_notes(notes, 5, 100);
#endif
}

// Firmware vibration patterns only (Jay 2026-12-14): the SDK exposes
// vibes_short_pulse / vibes_long_pulse / vibes_double_pulse; named
// system notification patterns are not callable from apps, so brake
// alerts repeat the firmware pulses instead of a custom waveform.
static AppTimer *s_vibe_timer = NULL;
static int s_vibe_left = 0;
static int s_vibe_pulse_mode = 2;

static void vibe_repeat_cb(void *data) {
  s_vibe_timer = NULL;
  if (s_vibe_left <= 0) return;
  switch (s_vibe_pulse_mode) {
    case 0: vibes_short_pulse(); break;
    case 1: vibes_long_pulse(); break;
    default: vibes_double_pulse(); break;
  }
  s_vibe_left--;
  if (s_vibe_left > 0)
    s_vibe_timer = app_timer_register(1000, vibe_repeat_cb, NULL);
}

static void play_brake_vibe(bool locked) {
  if (s_vibe_timer) app_timer_cancel(s_vibe_timer);
  s_vibe_timer = NULL;
  vibes_cancel();
  s_vibe_pulse_mode = s_vibe_mode;
  s_vibe_left = locked ? 5 : 3;  // budget used up repeats longer
  vibe_repeat_cb(NULL);
}

static void inbox(DictionaryIterator *iter, void *context) {
  Tuple *t;
  if ((t = dict_find(iter, KEY_TODAY))) s_today = t->value->int32;
  if ((t = dict_find(iter, KEY_SWIPES))) s_swipes = t->value->int32;
  if ((t = dict_find(iter, KEY_BUDGET))) s_budget = t->value->int32;
  if ((t = dict_find(iter, KEY_SESSION))) s_session = t->value->int32;
  if ((t = dict_find(iter, KEY_LOCKED))) s_locked = t->value->int32;
  if ((t = dict_find(iter, KEY_THRESHOLD))) s_threshold = t->value->int32;
  if ((t = dict_find(iter, KEY_BIBI))) s_bibi = t->value->int32;
  if ((t = dict_find(iter, KEY_VIBE))) {
    int v = t->value->int32;
    s_vibe_mode = (v >= 0 && v <= 2) ? v : 2;
  }
  // Alert moments while open: budget just locked, or session crossed
  // the threshold (and every +5 min after, mirroring companion buzz).
  if (s_today >= 0) {
    bool crossed = s_threshold > 0 && s_session >= s_threshold
        && (s_prev_session < s_threshold
            || (s_session - s_threshold) / 5 > (s_prev_session - s_threshold) / 5);
    bool locked_new = s_locked && !s_prev_locked;
    if (locked_new || crossed) {
      if (s_bibi) play_bibi();
      play_brake_vibe(locked_new);
    }
  }
  s_prev_locked = s_locked;
  s_prev_session = s_session;
  if ((t = dict_find(iter, KEY_STATUS))) {
    text_layer_set_text(s_status, t->value->cstring);
    if (strstr(t->value->cstring, "UNLOCKED")) vibes_double_pulse();
  }
  refresh_ui();
}

static void select_click(ClickRecognizerRef rec, void *context) {
  send_cmd(0);
}

static void select_long(ClickRecognizerRef rec, void *context) {
  // The friction is the point: deliberate 3 s hold on the watch,
  // hands off the phone, to earn 5 more minutes.
  vibes_short_pulse();
  text_layer_set_text(s_status, s_zh ? "解锁中…" : "Unlocking…");
  send_cmd(1);
}

static void up_click(ClickRecognizerRef rec, void *context) {
  play_bibi();  // bibi preview / test speaker
}

static void down_click(ClickRecognizerRef rec, void *context) {
  play_brake_vibe(false);  // preview selected firmware brake vibe
}

static void click_config(void *context) {
  window_single_click_subscribe(BUTTON_ID_UP, up_click);
  window_single_click_subscribe(BUTTON_ID_DOWN, down_click);
  window_single_click_subscribe(BUTTON_ID_SELECT, select_click);
  window_long_click_subscribe(BUTTON_ID_SELECT, 3000, select_long, NULL);
}

static TextLayer *make_text(Layer *root, GRect frame, const char *font,
                            GColor color, GTextAlignment align) {
  TextLayer *tl = text_layer_create(frame);
  text_layer_set_background_color(tl, GColorClear);
  text_layer_set_text_color(tl, color);
  text_layer_set_font(tl, fonts_get_system_font(font));
  text_layer_set_text_alignment(tl, align);
  layer_add_child(root, text_layer_get_layer(tl));
  return tl;
}

static void window_load(Window *window) {
  Layer *root = window_get_root_layer(window);
  GRect b = layer_get_bounds(root);
  int w = b.size.w, h = b.size.h;
  int margin = PBL_IF_ROUND_ELSE(28, 12);
  // Fixed layout sized for the worst case (locked detail = 3 lines:
  // swipes/session wraps to 2 + "BUDGET USED UP!"). GOTHIC_18 line
  // ~22 px, so detail gets 66 (3 lines) and hint 44 (2 lines); the
  // old %-based frames overlapped (emery: detail 123-175 vs hint
  // 168-212 vs status 205-227, status flush with the bottom edge).
  // Emery 200x228: title 2-32, big 32-72, bar 74-86, detail 88-154,
  // hint 156-200, status 202-222 (6 px bottom margin, 2 px gaps).
  // Gabbro 260x260 round: same stack shifted down 14 px so the
  // title/status stay inside the circle's chord (status 220-240,
  // 20 px bottom margin; chord at status centre ~170 px wide).
  (void)h;
  s_title = make_text(root, GRect(margin, PBL_IF_ROUND_ELSE(16, 2),
      w - 2 * margin, 30),
      FONT_KEY_GOTHIC_24_BOLD, GColorWhite, GTextAlignmentCenter);
  text_layer_set_text(s_title, "Brainrot Brake");
  s_big = make_text(root, GRect(margin, PBL_IF_ROUND_ELSE(46, 32),
      w - 2 * margin, 40),
      FONT_KEY_GOTHIC_28_BOLD, GColorPictonBlue, GTextAlignmentCenter);
  s_bar = layer_create(GRect(margin + 6, PBL_IF_ROUND_ELSE(90, 74),
      w - 2 * margin - 12, 12));
  layer_set_update_proc(s_bar, bar_draw);
  layer_add_child(root, s_bar);
  s_detail = make_text(root, GRect(margin, PBL_IF_ROUND_ELSE(106, 88),
      w - 2 * margin, 66),
      FONT_KEY_GOTHIC_18, GColorWhite, GTextAlignmentCenter);
  s_hint = make_text(root, GRect(margin, PBL_IF_ROUND_ELSE(174, 156),
      w - 2 * margin, 44),
      FONT_KEY_GOTHIC_18_BOLD, GColorYellow, GTextAlignmentCenter);
  // Round: narrower status box (170 px) matches the chord there, so
  // centred status text stays inside the circle instead of clipping.
  int status_margin = PBL_IF_ROUND_ELSE(45, 12);
  s_status = make_text(root, GRect(status_margin,
      PBL_IF_ROUND_ELSE(220, 202), w - 2 * status_margin, 20),
      FONT_KEY_GOTHIC_14, GColorLightGray, GTextAlignmentCenter);
  text_layer_set_text(s_status, "…");
  refresh_ui();
}

static void window_unload(Window *window) {
  text_layer_destroy(s_title); text_layer_destroy(s_big);
  text_layer_destroy(s_detail); text_layer_destroy(s_hint);
  text_layer_destroy(s_status); layer_destroy(s_bar);
}

static void init(void) {
  const char *locale = i18n_get_system_locale();
  s_zh = locale && strncmp(locale, "zh", 2) == 0;
  s_window = window_create();
  window_set_background_color(s_window, GColorBlack);
  window_set_click_config_provider(s_window, click_config);
  window_set_window_handlers(s_window, (WindowHandlers){
      .load = window_load, .unload = window_unload });
  app_message_register_inbox_received(inbox);
  app_message_open(512, 128);
  window_stack_push(s_window, true);
  send_cmd(0);
}

static void deinit(void) {
  if (s_vibe_timer) app_timer_cancel(s_vibe_timer);
  vibes_cancel();
  window_destroy(s_window);
}

int main(void) { init(); app_event_loop(); deinit(); }
