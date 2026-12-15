package com.caliperman.brainrotbrake;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

/** Foreground service keeping the Brainrot Brake companion (session
 *  timer + localhost server) alive in background. Without it Honor
 *  kills the process and the brake silently stops working. */
public class KeepAliveService extends Service {
    static final String ACTION_LAUNCH_WATCH_SILENT =
            "com.caliperman.brainrotbrake.LAUNCH_WATCH_SILENT";
    static final String ACTION_REPOST_NOTIFICATION =
            "com.caliperman.brainrotbrake.REPOST_NOTIFICATION";
    private PowerManager.WakeLock wakeLock;

    public static void start(Context ctx) {
        try {
            Intent i = new Intent(ctx, KeepAliveService.class);
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
            else ctx.startService(i);
        } catch (Throwable ignored) {}
    }

    /** v0.1.7 (Jay): FGS notification is dismissible on Android 14+;
     *  it was only posted in onCreate, so once swiped away it never
     *  came back (start() on a running service is a no-op). Restore
     *  re-delivers onStartCommand, which re-posts it. */
    public static void restoreNotification(Context ctx) {
        try {
            Intent i = new Intent(ctx, KeepAliveService.class);
            i.setAction(ACTION_REPOST_NOTIFICATION);
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
            else ctx.startService(i);
        } catch (Throwable ignored) {}
    }

    private Notification buildNotification() {
        NotificationManager nm = (NotificationManager)
                getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null && Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(
                    "keepalive", getString(R.string.notif_channel),
                    NotificationManager.IMPORTANCE_LOW));
        }
        // Notification tap is SILENT — launch the watch app via
        // PebbleKit2 startApp in the background, no companion UI.
        Intent launch = new Intent(this, KeepAliveService.class);
        launch.setAction(ACTION_LAUNCH_WATCH_SILENT);
        PendingIntent pi = PendingIntent.getService(this, 0, launch,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this, "keepalive")
                .setContentTitle(getString(R.string.notif_title))
                .setContentText(getString(R.string.notif_text))
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
    }

    private void postForeground() {
        try {
            Notification n = buildNotification();
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(1, n,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(1, n);
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void onCreate() {
        super.onCreate();
        try { Diag.init(this); } catch (Throwable ignored) {}
        postForeground();
        try {
            PowerManager pm = (PowerManager)
                    getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                wakeLock = pm.newWakeLock(
                        PowerManager.PARTIAL_WAKE_LOCK, "BrainrotBrake:keepalive");
                wakeLock.setReferenceCounted(false);
                wakeLock.acquire();
            }
        } catch (Throwable ignored) {}
        CmdServer.ensureStarted(this);
        Brake.init(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // Re-post every start: if the user swiped the FGS notification
        // away, opening the app / tapping Restore brings it back.
        postForeground();
        CmdServer.ensureStarted(this);
        if (intent != null
                && ACTION_LAUNCH_WATCH_SILENT.equals(intent.getAction())) {
            WatchLauncher.launch(this, "notification-silent");
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        try { if (wakeLock != null && wakeLock.isHeld()) wakeLock.release(); }
        catch (Throwable ignored) {}
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
