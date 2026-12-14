package com.caliperman.brainrotbrake;

import android.content.Context;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import io.rebble.pebblekit2.client.java.DefaultJavaPebbleSender;

/** PebbleKit2 startAppOnTheWatch auto-launch.
 *
 *  History corrected 2026-12-14: v0.5.1/v0.5.2 "no callback on Honor"
 *  was NOT Honor blocking IPC. The hand-rolled APK was missing
 *  kotlinx-coroutines-android (+ androidx.core etc.), so the library
 *  coroutine died with "Main dispatcher is missing" before any bind.
 *  Probe v0.1.3 with the full dependency set: bind + startApp Success
 *  in ~200 ms on the same Honor Magic V5, watch app opened instantly.
 *  Keep the full dep set + META-INF/services in the build script. */
public final class WatchLauncher {
    private static final String TAG = "WatchLauncher";
    private static final UUID WATCH_UUID =
            UUID.fromString("c606a3c7-4b97-447c-b483-85e344c29f61");

    private WatchLauncher() {}

    /** Fire-and-forget; safe from background (accessibility/foreground
     *  service) and foreground alike. Result lands in Diag.launchResult. */
    public static void launch(Context ctx, String source) {
        final Context app = ctx.getApplicationContext();
        Diag.init(app);
        final AtomicBoolean done = new AtomicBoolean(false);
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (done.compareAndSet(false, true)) {
                record("startApp NO callback 10s"
                        + ("")
                        + " (" + source + ")");
            }
        }, 10_000);
        new Thread(() -> {
            try {
                DefaultJavaPebbleSender sender =
                        new DefaultJavaPebbleSender(app);
                sender.startAppOnTheWatch(WATCH_UUID, result -> {
                    try {
                        if (done.compareAndSet(false, true)) {
                            String r = String.valueOf(result);
                            record("startApp " + r + " (" + source + ")");
                        }
                    } catch (Throwable t) {
                        if (done.compareAndSet(false, true)) {
                            record("startApp callback ERROR "
                                    + t.getClass().getSimpleName()
                                    + " (" + source + ")");
                        }
                    }
                });
            } catch (Throwable t) {
                if (done.compareAndSet(false, true)) {
                    record("startApp ERROR "
                            + t.getClass().getSimpleName() + ": "
                            + t.getMessage() + " (" + source + ")");
                }
            }
        }, "watch-launch").start();
    }

    private static void record(String result) {
        Log.i(TAG, result);
        Diag.launchResult = result + " " + Diag.now();
        Diag.persist();
    }
}
