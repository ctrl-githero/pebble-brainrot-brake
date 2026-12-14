package com.caliperman.brainrotbrake;

import android.accessibilityservice.AccessibilityService;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;

/** Brainrot Brake accessibility service: foreground package + scroll
 *  counting only. Never reads window content, never injects gestures.
 *  The friction overlay is drawn from here (TYPE_ACCESSIBILITY_OVERLAY). */
public class BrakeService extends AccessibilityService {
    private static final String TAG = "BrainrotBrake";
    public static volatile BrakeService instance;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        CmdServer.ensureStarted(this);
        Brake.init(this);
        KeepAliveService.start(this);
        Log.i(TAG, "Accessibility service connected");
    }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        if (instance == this) instance = null;
        return super.onUnbind(intent);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        try {
            CharSequence pkg = event.getPackageName();
            if (pkg == null) return;
            if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                Brake.onForeground(pkg.toString());
            } else if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
                Brake.onEvidence(pkg.toString());
            } else if (event.getEventType() == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
                Brake.onScrolled(pkg.toString());
            }
        } catch (Throwable ignored) {}
    }

    @Override
    public void onInterrupt() { /* not used */ }
}
