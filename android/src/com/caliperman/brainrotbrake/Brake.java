package com.caliperman.brainrotbrake;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Brainrot Brake: watches short-video foreground time via the
 *  accessibility service, buzzes the Pebble hard (mirrored notifications +
 *  PebbleKit2 startApp auto-launch of the watch app, v0.1.4) after a continuous session threshold, and throws a
 *  friction overlay when the daily budget is used up. Unlock = long-press
 *  SELECT in the Brainrot Brake watch app (+5 min). All local, no upload. */
public final class Brake {
    private static final String TAG = "Brake";
    private static final String PREFS = "brake";
    static final Set<String> TARGETS = new HashSet<>();
    static {
        TARGETS.add("com.ss.android.ugc.aweme");        // Douyin
        TARGETS.add("com.smile.gifmaker");              // Kuaishou
        TARGETS.add("com.zhiliaoapp.musically");        // TikTok
        TARGETS.add("com.ss.android.ugc.trill");        // TikTok (alt)
        TARGETS.add("com.instagram.android");           // Instagram Reels
        TARGETS.add("com.google.android.youtube");      // YouTube Shorts
        TARGETS.add("com.facebook.katana");             // Facebook Reels
    }

    private static Context ctx;
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static volatile boolean ticking;
    private static volatile String foreground = "";
    private static volatile long sessionSec;
    private static volatile long awaySinceMs;
    private static volatile long lastBuzzSessionSec = -1;
    private static volatile long lastSwipeMs;
    private static volatile long lastOverlayMs;
    private static android.view.View overlayView;

    private Brake() {}

    private static SharedPreferences prefs() {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized void init(Context c) {
        ctx = c.getApplicationContext();
        rollDay();
        if (ticking) return;
        ticking = true;
        Thread t = new Thread(() -> {
            while (true) {
                try { Thread.sleep(1000); tick(); }
                catch (Throwable ignored) {}
            }
        }, "brake-tick");
        t.setDaemon(true);
        t.start();
    }

    // ---- settings ----
    public static boolean enabled() { return prefs().getBoolean("enabled", true); }
    public static int thresholdMin() { return Math.max(1, prefs().getInt("thresholdMin", 10)); }
    public static int budgetMin() { return Math.max(1, prefs().getInt("budgetMin", 30)); }
    /** Extra minutes earned today via watch long-press (+5 each).
     *  Effective budget = base + extra, so the watch/phone number
     *  visibly goes 30 -> 35 -> 40 (v0.1.2; before, unlock was a
     *  silent 5-min wall-clock window and the number never moved). */
    public static int extraMin() { rollDay(); return prefs().getInt("extraMin", 0); }
    public static int effectiveBudgetMin() { return budgetMin() + extraMin(); }
    public static boolean bibi() { return prefs().getBoolean("bibi", true); }
    /** Watch firmware vibration pattern (Jay 2026-12-14: selectable in
     *  companion): 0=short pulse, 1=long pulse, 2=double pulse.
     *  Sent to the watch via pkjs; background notification mirroring
     *  still follows the firmware notification pattern. */
    public static int vibeMode() {
        int v = prefs().getInt("vibeMode", 2);
        return (v >= 0 && v <= 2) ? v : 2;
    }
    public static void save(boolean en, int threshold, int budget, boolean bibi,
                            int vibeMode) {
        // Saving settings resets today's earned extra: the number the
        // user typed is the budget again, no hidden +5s on top.
        prefs().edit().putBoolean("enabled", en)
                .putInt("thresholdMin", Math.max(1, threshold))
                .putInt("budgetMin", Math.max(1, budget))
                .putInt("extraMin", 0)
                .putBoolean("bibi", bibi)
                .putInt("vibeMode", Math.max(0, Math.min(2, vibeMode))).apply();
        lastBuzzSessionSec = -1;
    }

    // ---- counters ----
    private static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }
    private static void rollDay() {
        SharedPreferences p = prefs();
        if (!today().equals(p.getString("day", ""))) {
            p.edit().putString("day", today()).putLong("todaySec", 0)
                    .putLong("todaySwipes", 0).putInt("extraMin", 0).apply();
            sessionSec = 0; lastBuzzSessionSec = -1;
        }
    }
    public static long todaySec() { rollDay(); return prefs().getLong("todaySec", 0); }
    public static long todaySwipes() { rollDay(); return prefs().getLong("todaySwipes", 0); }
    public static long sessionSec() { return sessionSec; }
    public static boolean locked() {
        return enabled() && todaySec() >= effectiveBudgetMin() * 60L;
    }

    public static void onForeground(String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        if (!pkg.equals(foreground)) {
            foreground = pkg;
            Log.i(TAG, "foreground=" + pkg);
        }
    }

    /** Scroll/content events from a target app prove it is in the
     *  foreground. Window-state alone is fragile: a transient system
     *  window (shade, popup) overwrites foreground and nothing ever
     *  restores it, so the timer silently stops (v0.1.0 field bug:
     *  swipes counted, session stuck at 0). */
    public static void onEvidence(String pkg) {
        if (pkg != null && TARGETS.contains(pkg)) onForeground(pkg);
    }

    public static void onScrolled(String pkg) {
        if (!enabled() || !TARGETS.contains(pkg)) return;
        onForeground(pkg);
        long now = System.currentTimeMillis();
        if (now - lastSwipeMs < 800) return;
        lastSwipeMs = now;
        rollDay();
        prefs().edit().putLong("todaySwipes", todaySwipes() + 1).apply();
    }

    private static void tick() {
        if (ctx == null || !enabled()) return;
        rollDay();
        boolean inTarget = TARGETS.contains(foreground);
        if (!inTarget) {
            if (awaySinceMs == 0) awaySinceMs = System.currentTimeMillis();
            if (System.currentTimeMillis() - awaySinceMs > 60_000) {
                sessionSec = 0; lastBuzzSessionSec = -1;
            }
            return;
        }
        awaySinceMs = 0;
        sessionSec++;
        prefs().edit().putLong("todaySec", todaySec() + 1).apply();

        long thresholdSec = thresholdMin() * 60L;
        if (sessionSec >= thresholdSec
                && (lastBuzzSessionSec < 0
                    || sessionSec - lastBuzzSessionSec >= 300)) {
            lastBuzzSessionSec = sessionSec;
            buzzBurst((int) (sessionSec / 60));
            // v0.1.4: auto-open watch app so firmware vibe + bibi fire
            // and long-press SELECT is one step away. Background trigger
            // from this tick thread (accessibility/FGS process).
            WatchLauncher.launch(ctx, "threshold");
        }
        if (locked() && System.currentTimeMillis() - lastOverlayMs > 30_000) {
            lastOverlayMs = System.currentTimeMillis();
            main.post(Brake::showOverlay);
            // v0.1.4: budget lock also auto-opens the watch app.
            WatchLauncher.launch(ctx, "budget-lock");
        }
    }

    /** Strong repeated buzz: burst of high-importance notifications.
     *  Pebble mirrors each one with its own vibration — hard to ignore. */
    private static void buzzBurst(int sessionMin) {
        NotificationManager nm = (NotificationManager)
                ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(
                    "brake", "Brainrot Brake", NotificationManager.IMPORTANCE_HIGH);
            ch.enableVibration(true);
            ch.setVibrationPattern(new long[]{0, 800, 200, 800, 200, 1200});
            nm.createNotificationChannel(ch);
        }
        boolean zh = "zh".equals(prefs().getString("lang", "en"));
        String title = zh ? "🧠🛑 Brainrot Brake 刹车！" : "🧠🛑 Brainrot Brake!";
        String text = zh
                ? "已连续刷 " + sessionMin + " 分钟，今天共 " + (todaySec() / 60) + " 分钟。停一下？"
                : sessionMin + " min straight, " + (todaySec() / 60) + " min today. Take a break?";
        for (int i = 0; i < 5; i++) {
            final int id = 2000 + i;
            main.postDelayed(() -> {
                try {
                    Notification n = new Notification.Builder(ctx, "brake")
                            .setContentTitle(title)
                            .setContentText(text)
                            .setSmallIcon(android.R.drawable.ic_dialog_alert)
                            .setPriority(Notification.PRIORITY_HIGH)
                            .setVibrate(new long[]{0, 800, 200, 800, 200, 1200})
                            .setAutoCancel(true)
                            .build();
                    nm.notify(id, n);
                } catch (Throwable ignored) {}
            }, i * 1500L);
        }
        if (bibi()) phoneBeep();
        Log.i(TAG, "buzz burst sessionMin=" + sessionMin);
    }

    /** Bibi fallback: phone speaker beeps (background notifications
     *  cannot carry a custom watch sound; watch speaker tone plays
     *  only while the watch app is open). Toggle in settings. */
    private static void phoneBeep() {
        new Thread(() -> {
            android.media.ToneGenerator tg = null;
            try {
                tg = new android.media.ToneGenerator(
                        android.media.AudioManager.STREAM_ALARM, 100);
                for (int i = 0; i < 3; i++) {
                    tg.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 350);
                    Thread.sleep(550);
                }
            } catch (Throwable ignored) {
            } finally { if (tg != null) tg.release(); }
        }, "brake-bibi").start();
    }

    private static void showOverlay() {
        BrakeService svc = BrakeService.instance;
        if (svc == null || overlayView != null) return;
        try { svc.performGlobalAction(
                android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME); }
        catch (Throwable ignored) {}
        boolean zh = "zh".equals(prefs().getString("lang", "en"));
        LinearLayout box = new LinearLayout(svc);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackgroundColor(Color.parseColor("#0B0B0F"));
        box.setPadding(64, 64, 64, 64);
        TextView t = new TextView(svc);
        t.setText("🧠🛑\nBrainrot Brake");
        t.setTextSize(34); t.setTextColor(Color.WHITE); t.setGravity(Gravity.CENTER);
        box.addView(t);
        TextView body = new TextView(svc);
        body.setText(zh
                ? "\n今天预算 " + effectiveBudgetMin() + " 分钟已用完（已刷 " + (todaySec() / 60) + " 分钟）。\n\n想再刷 5 分钟？打开手表 Brainrot Brake，长按选择键 3 秒。\n手别只在手机上。"
                : "\nDaily budget of " + effectiveBudgetMin() + " min used up (" + (todaySec() / 60) + " min today).\n\nWant 5 more minutes? Open Brainrot Brake on your watch and long-press SELECT for 3 s.\nHands off the phone.");
        body.setTextSize(18); body.setTextColor(Color.parseColor("#F2F2F5"));
        body.setGravity(Gravity.CENTER);
        box.addView(body);
        Button close = new Button(svc);
        close.setText(zh ? "好，我停了" : "OK, I'm stopping");
        close.setOnClickListener(v -> hideOverlay());
        box.addView(close);
        WindowManager wm = (WindowManager) svc.getSystemService(Context.WINDOW_SERVICE);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        try {
            wm.addView(box, lp);
            overlayView = box;
        } catch (Throwable e) { Log.e(TAG, "overlay failed", e); }
    }

    public static void hideOverlay() {
        main.post(() -> {
            try {
                if (overlayView != null) {
                    WindowManager wm = (WindowManager)
                            ctx.getSystemService(Context.WINDOW_SERVICE);
                    wm.removeView(overlayView);
                    overlayView = null;
                }
            } catch (Throwable ignored) { overlayView = null; }
        });
    }

    /** Watch long-press SELECT unlock: budget +5 minutes, cumulative.
     *  Returns the new effective budget so the watch number moves. */
    public static String unlock() {
        rollDay();
        int extra = prefs().getInt("extraMin", 0) + 5;
        prefs().edit().putInt("extraMin", extra).apply();
        hideOverlay();
        Log.i(TAG, "unlock extraMin=" + extra
                + " effectiveBudget=" + effectiveBudgetMin());
        return "OK unlocked budget=" + effectiveBudgetMin()
                + " extra=" + extra;
    }

    public static String status() {
        return "OK todayMin=" + (todaySec() / 60)
                + " swipes=" + todaySwipes()
                + " budget=" + effectiveBudgetMin()
                + " baseBudget=" + budgetMin()
                + " extra=" + extraMin()
                + " session=" + (sessionSec / 60)
                + " sessionSec=" + sessionSec
                + " fg=" + foreground
                + " locked=" + (locked() ? 1 : 0)
                + " enabled=" + (enabled() ? 1 : 0)
                + " bibi=" + (bibi() ? 1 : 0)
                + " vibe=" + vibeMode()
                + " threshold=" + thresholdMin();
    }
}
