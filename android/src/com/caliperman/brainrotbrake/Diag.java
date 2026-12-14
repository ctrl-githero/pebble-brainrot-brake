package com.caliperman.brainrotbrake;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Shared diagnostic state, shown on MainActivity. One screenshot pinpoints
 *  which link is broken: accessibility / listener bind / command / gesture.
 *  v0.2.2: persisted to SharedPreferences so process death (Honor killing
 *  the app between watch test and screenshot) no longer erases evidence. */
public final class Diag {
    public static volatile boolean listenerCreated;
    public static volatile String listenerCreatedAt = "-";
    public static volatile String listenerBindAt = "-";
    public static volatile String appOpenedAt = "-";
    public static volatile String appClosedAt = "-";
    public static volatile String watchName = "-";
    public static volatile int cmdCount;
    public static volatile String lastCmd = "-";
    public static volatile String lastCmdAt = "-";
    public static volatile String lastExecResult = "-";
    public static volatile String lastGestureResult = "-";
    public static volatile String lastStatusSent = "-";
    public static volatile String lastStatusResult = "-";
    public static volatile String lastTestResult = "-";
    public static volatile String launchResult = "-";
    public static volatile String pickerSelected = "(querying)";
    public static volatile String eligibleApps = "-";
    public static volatile String selfCheck = "-";
    public static volatile String serverState = "not started";
    public static volatile long serverStartedAtMs;

    public static String serverUptime() {
        if (serverStartedAtMs == 0) return "-";
        long s = (System.currentTimeMillis() - serverStartedAtMs) / 1000;
        return (s / 3600) + "h" + ((s % 3600) / 60) + "m" + (s % 60) + "s";
    }

    private static Context appContext;

    private Diag() {}

    public static String now() {
        return new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(new Date());
    }

    /** Call from MainActivity and the listener service. Loads persisted
     *  state once per process; later calls just refresh the context. */
    public static synchronized void init(Context ctx) {
        boolean first = appContext == null;
        appContext = ctx.getApplicationContext();
        if (!first) return;
        SharedPreferences p = prefs();
        listenerCreatedAt = p.getString("listenerCreatedAt", "-");
        listenerBindAt = p.getString("listenerBindAt", "-");
        appOpenedAt = p.getString("appOpenedAt", "-");
        appClosedAt = p.getString("appClosedAt", "-");
        watchName = p.getString("watchName", "-");
        cmdCount = p.getInt("cmdCount", 0);
        lastCmd = p.getString("lastCmd", "-");
        lastCmdAt = p.getString("lastCmdAt", "-");
        lastExecResult = p.getString("lastExecResult", "-");
        lastGestureResult = p.getString("lastGestureResult", "-");
        lastStatusSent = p.getString("lastStatusSent", "-");
        lastStatusResult = p.getString("lastStatusResult", "-");
        launchResult = p.getString("launchResult", "-");
    }

    public static synchronized void persist() {
        if (appContext == null) return;
        prefs().edit()
                .putString("listenerCreatedAt", listenerCreatedAt)
                .putString("listenerBindAt", listenerBindAt)
                .putString("appOpenedAt", appOpenedAt)
                .putString("appClosedAt", appClosedAt)
                .putString("watchName", watchName)
                .putInt("cmdCount", cmdCount)
                .putString("lastCmd", lastCmd)
                .putString("lastCmdAt", lastCmdAt)
                .putString("lastExecResult", lastExecResult)
                .putString("lastGestureResult", lastGestureResult)
                .putString("lastStatusSent", lastStatusSent)
                .putString("lastStatusResult", lastStatusResult)
                .putString("launchResult", launchResult)
                .apply();
    }

    private static SharedPreferences prefs() {
        return appContext.getSharedPreferences("diag", Context.MODE_PRIVATE);
    }
}
