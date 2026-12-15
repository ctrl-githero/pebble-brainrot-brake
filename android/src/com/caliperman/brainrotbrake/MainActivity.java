package com.caliperman.brainrotbrake;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Brainrot Brake companion (independent app, EN primary / ZH optional).
 *  Settings: manual threshold + daily budget + bibi toggle, explicit
 *  SAVE button. Chain: accessibility foreground detection -> strong
 *  mirrored-notification buzz + optional phone beep -> friction
 *  overlay at budget -> watch long-press SELECT unlock via pkjs. */
public class MainActivity extends Activity {
    private static final int BG = Color.parseColor("#0B0B0F");
    private static final int CARD = Color.parseColor("#17171F");
    private static final int CARD_EDGE = Color.parseColor("#26262F");
    private static final int TEXT = Color.parseColor("#F2F2F5");
    private static final int MUTED = Color.parseColor("#9A9AA6");
    private static final int ACCENT = Color.parseColor("#FF3B30");
    private static final int GREEN = Color.parseColor("#2ECC71");
    private static final int RED = Color.parseColor("#E74C3C");
    private static final int AMBER = Color.parseColor("#F5A623");

    private TextView accValue, serverValue, cmdValue, diagText, brakeStatus;
    private TextView chkAppInfo, chkAcc, chkBattery, chkNotif;
    private CheckBox brakeEnabled, bibiEnabled;
    private RadioGroup vibeGroup;
    private EditText brakeThreshold, brakeBudget;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresher = new Runnable() {
        @Override public void run() {
            refresh();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void attachBaseContext(android.content.Context base) {
        String lang = base.getSharedPreferences("brake", MODE_PRIVATE)
                .getString("lang", "en");
        java.util.Locale locale = new java.util.Locale(lang);
        android.content.res.Configuration cfg =
                new android.content.res.Configuration(base.getResources().getConfiguration());
        cfg.setLocale(locale);
        super.attachBaseContext(base.createConfigurationContext(cfg));
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable rounded(int fill, int stroke, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp((int) radiusDp));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(CARD, CARD_EDGE, 16));
        c.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        c.setLayoutParams(lp);
        return c;
    }

    private LinearLayout statusRow(String label, TextView value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(5), 0, dp(5));
        TextView l = text(label, 15, MUTED, false);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        llp.rightMargin = dp(12);
        l.setLayoutParams(llp);
        row.addView(l);
        value.setGravity(Gravity.END);
        value.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        row.addView(value);
        return row;
    }

    private Button actionButton(String label, boolean primary) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(15);
        b.setAllCaps(false);
        b.setTextColor(primary ? Color.WHITE : TEXT);
        b.setBackground(rounded(primary ? ACCENT : CARD_EDGE, 0, 12));
        b.setMinHeight(dp(50));
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        b.setLayoutParams(lp);
        return b;
    }

    private LinearLayout checkRow(String title, String desc,
                                  TextView state, View.OnClickListener go) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(7), 0, dp(7));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(text(title, 15, TEXT, true));
        texts.addView(text(desc, 13, MUTED, false));
        row.addView(texts);
        state.setGravity(Gravity.END);
        state.setPadding(dp(10), 0, 0, 0);
        row.addView(state);
        if (go != null) row.setOnClickListener(go);
        return row;
    }

    private EditText brakeInput(String hint, int value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(MUTED);
        e.setText(String.valueOf(value));
        e.setTextColor(TEXT);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setBackground(rounded(CARD_EDGE, 0, 10));
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        e.setLayoutParams(lp);
        return e;
    }

    private int parseMin(EditText e, int fallback) {
        try {
            int v = Integer.parseInt(e.getText().toString().trim());
            return Math.max(1, Math.min(600, v));
        } catch (Throwable t) { return fallback; }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try { Diag.init(this); } catch (Throwable ignored) {}
        try { CmdServer.ensureStarted(this); } catch (Throwable ignored) {}
        Brake.init(this);
        KeepAliveService.start(this);
        try {
            if (android.os.Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{
                        android.Manifest.permission.POST_NOTIFICATIONS}, 1);
            }
        } catch (Throwable ignored) {}
        try {
            getWindow().setStatusBarColor(BG);
            getWindow().setNavigationBarColor(BG);
        } catch (Throwable ignored) {}

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(20), dp(28), dp(20), dp(28));

        // Header: BB icon + name + version (dynamic, never hardcoded)
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(20));
        ImageView icon = new ImageView(this);
        try { icon.setImageDrawable(getPackageManager()
                .getApplicationIcon(getPackageName())); } catch (Throwable ignored) {}
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(56)));
        header.addView(icon);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(14), 0, 0, 0);
        titles.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        titles.addView(text("Brainrot Brake", 24, TEXT, true));
        String ver = "?";
        try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Throwable ignored) {}
        titles.addView(text(getString(R.string.subtitle, ver), 13, MUTED, false));
        header.addView(titles);
        root.addView(header);

        // Setup guide
        LinearLayout guide = card();
        guide.addView(text(getString(R.string.guide_title), 13, ACCENT, true));
        chkAppInfo = text("-", 14, MUTED, true);
        chkAcc = text("-", 14, MUTED, true);
        chkBattery = text("-", 14, MUTED, true);
        chkNotif = text("-", 14, MUTED, true);
        guide.addView(checkRow(getString(R.string.step1_title),
                getString(R.string.step1_desc), chkAppInfo,
                v -> safeStart(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())))));
        guide.addView(checkRow(getString(R.string.step2_title),
                getString(R.string.step2_desc), chkAcc,
                v -> safeStart(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        guide.addView(checkRow(getString(R.string.step3_title),
                getString(R.string.step3_desc), chkBattery,
                v -> requestBatteryExemption()));
        guide.addView(checkRow(getString(R.string.step4_title),
                getString(R.string.step4_desc), chkNotif,
                v -> requestNotif()));
        guide.addView(checkRow(getString(R.string.step5_title),
                getString(R.string.step5_desc),
                text(getString(R.string.go_settings), 14, RED, true),
                v -> openStartupManager()));
        TextView guideNote = text(getString(R.string.guide_note), 13, MUTED, false);
        guideNote.setPadding(0, dp(8), 0, 0);
        guide.addView(guideNote);
        root.addView(guide);

        // Brake settings: manual input + explicit SAVE
        LinearLayout brake = card();
        brake.addView(text(getString(R.string.brake_title), 13, ACCENT, true));
        TextView brakeDesc = text(getString(R.string.brake_desc), 13, MUTED, false);
        brakeDesc.setPadding(0, dp(6), 0, dp(6));
        brake.addView(brakeDesc);
        brakeEnabled = new CheckBox(this);
        brakeEnabled.setText(getString(R.string.brake_enable));
        brakeEnabled.setTextColor(TEXT);
        brakeEnabled.setChecked(Brake.enabled());
        brake.addView(brakeEnabled);
        bibiEnabled = new CheckBox(this);
        bibiEnabled.setText(getString(R.string.bibi_enable));
        bibiEnabled.setTextColor(TEXT);
        bibiEnabled.setChecked(Brake.bibi());
        brake.addView(bibiEnabled);
        // Firmware vibration pattern: 0 short / 1 long / 2 double
        TextView vibeLabel = text(getString(R.string.vibe_title), 13, MUTED, false);
        vibeLabel.setPadding(0, dp(8), 0, 0);
        brake.addView(vibeLabel);
        vibeGroup = new RadioGroup(this);
        vibeGroup.setOrientation(RadioGroup.HORIZONTAL);
        int[] vibeLabels = {R.string.vibe_short, R.string.vibe_long, R.string.vibe_double};
        for (int i = 0; i < vibeLabels.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setId(100 + i);
            rb.setText(getString(vibeLabels[i]));
            rb.setTextColor(TEXT);
            rb.setTextSize(14);
            rb.setPadding(0, dp(6), dp(4), dp(6));
            rb.setLayoutParams(new RadioGroup.LayoutParams(
                    0, RadioGroup.LayoutParams.WRAP_CONTENT, 1f));
            vibeGroup.addView(rb);
        }
        vibeGroup.check(100 + Brake.vibeMode());
        brake.addView(vibeGroup);
        TextView vibeNote = text(getString(R.string.vibe_note), 12, MUTED, false);
        vibeNote.setPadding(0, 0, 0, dp(8));
        brake.addView(vibeNote);
        TextView thLabel = text(getString(R.string.brake_threshold), 13, MUTED, false);
        brake.addView(thLabel);
        brakeThreshold = brakeInput(getString(R.string.brake_threshold), Brake.thresholdMin());
        brake.addView(brakeThreshold);
        TextView bgLabel = text(getString(R.string.brake_budget), 13, MUTED, false);
        brake.addView(bgLabel);
        brakeBudget = brakeInput(getString(R.string.brake_budget), Brake.budgetMin());
        brake.addView(brakeBudget);
        Button brakeSave = actionButton(getString(R.string.brake_save), true);
        brakeSave.setOnClickListener(v -> {
            int th = parseMin(brakeThreshold, 10);
            int bg = parseMin(brakeBudget, 30);
            int vibe = vibeGroup.getCheckedRadioButtonId() - 100;
            Brake.save(brakeEnabled.isChecked(), th, bg, bibiEnabled.isChecked(),
                    (vibe >= 0 && vibe <= 2) ? vibe : 2);
            brakeThreshold.setText(String.valueOf(th));
            brakeBudget.setText(String.valueOf(bg));
            Toast.makeText(this, getString(R.string.brake_saved), Toast.LENGTH_SHORT).show();
        });
        brake.addView(brakeSave);
        Button langBtn = actionButton(getString(R.string.brake_lang), false);
        langBtn.setOnClickListener(v -> {
            android.content.SharedPreferences sp = getSharedPreferences("brake", MODE_PRIVATE);
            String cur = sp.getString("lang", "en");
            sp.edit().putString("lang", "en".equals(cur) ? "zh" : "en").apply();
            recreate();
        });
        brake.addView(langBtn);
        Button restoreNotifBtn = actionButton(getString(R.string.restore_notif), false);
        restoreNotifBtn.setOnClickListener(v -> {
            KeepAliveService.restoreNotification(this);
            Toast.makeText(this, getString(R.string.restore_notif_done),
                    Toast.LENGTH_SHORT).show();
        });
        brake.addView(restoreNotifBtn);
        Button openWatchBtn = actionButton(getString(R.string.open_watch_app), false);
        openWatchBtn.setOnClickListener(v -> {
            WatchLauncher.launch(this, "companion-button");
            Toast.makeText(this, getString(R.string.open_watch_done),
                    Toast.LENGTH_SHORT).show();
        });
        brake.addView(openWatchBtn);
        brakeStatus = text("-", 14, TEXT, false);
        brake.addView(brakeStatus);
        root.addView(brake);

        // Status card
        LinearLayout statusCard = card();
        statusCard.addView(text(getString(R.string.status_title), 13, ACCENT, true));
        accValue = text("-", 15, TEXT, true);
        serverValue = text("-", 15, TEXT, true);
        cmdValue = text("-", 15, TEXT, true);
        statusCard.addView(statusRow(getString(R.string.status_acc), accValue));
        statusCard.addView(statusRow(getString(R.string.status_server), serverValue));
        statusCard.addView(statusRow(getString(R.string.status_cmds), cmdValue));
        root.addView(statusCard);

        // How it works
        LinearLayout usage = card();
        usage.addView(text(getString(R.string.usage_title), 13, ACCENT, true));
        TextView usageBody = text(getString(R.string.usage_body), 14, TEXT, false);
        usageBody.setPadding(0, dp(6), 0, 0);
        usage.addView(usageBody);
        root.addView(usage);

        // Diagnostics
        LinearLayout diag = card();
        diag.addView(text(getString(R.string.diag_title), 13, ACCENT, true));
        diagText = text("-", 12, MUTED, false);
        diagText.setTypeface(Typeface.MONOSPACE);
        diagText.setPadding(0, dp(6), 0, 0);
        diag.addView(diagText);
        root.addView(diag);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.addView(root);
        setContentView(scroll);
    }

    private void safeStart(Intent i) {
        try { startActivity(i); } catch (Throwable ignored) {}
    }

    private void openStartupManager() {
        String[][] candidates = {
                {"com.hihonor.systemmanager",
                 "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
                {"com.hihonor.systemmanager",
                 "com.hihonor.systemmanager.appcontrol.activity.StartupAppControlActivity"},
                {"com.huawei.systemmanager",
                 "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
                {"com.huawei.systemmanager",
                 "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"},
                {"com.huawei.systemmanager",
                 "com.huawei.systemmanager.optimize.process.ProtectActivity"},
        };
        for (String[] c : candidates) {
            try {
                Intent i = new Intent();
                i.setComponent(new ComponentName(c[0], c[1]));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                if (getPackageManager().resolveActivity(i, 0) != null) {
                    startActivity(i);
                    return;
                }
            } catch (Throwable ignored) {}
        }
        safeStart(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName())));
    }

    private void requestNotif() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{
                        android.Manifest.permission.POST_NOTIFICATIONS}, 1);
                return;
            }
        } catch (Throwable ignored) {}
        safeStart(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
    }

    private void requestBatteryExemption() {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
                safeStart(new Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())));
                return;
            }
        } catch (Throwable ignored) {}
        safeStart(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName())));
    }

    private boolean batteryExempt() {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    private void setState(TextView t, boolean ok, String okText, String badText) {
        t.setText(ok ? okText : badText);
        t.setTextColor(ok ? GREEN : RED);
    }

    private void refresh() {
        try {
            boolean acc = BrakeService.instance != null;
            setState(accValue, acc, getString(R.string.on), getString(R.string.off));
            boolean listening = Diag.serverState != null
                    && Diag.serverState.contains("listening");
            serverValue.setText(listening
                    ? getString(R.string.running) + Diag.serverUptime() : Diag.serverState);
            serverValue.setTextColor(listening ? GREEN : AMBER);
            cmdValue.setText(Diag.cmdCount + getString(R.string.cmd_unit)
                    + (Diag.lastCmd.equals("-") ? ""
                       : " · " + Diag.lastCmd + " " + Diag.lastCmdAt));
            cmdValue.setTextColor(TEXT);

            setState(chkAppInfo, acc, getString(R.string.done), getString(R.string.go_unrestrict));
            setState(chkAcc, acc, getString(R.string.on), getString(R.string.go_enable));
            setState(chkBattery, batteryExempt(), getString(R.string.exempt), getString(R.string.go_settings));
            boolean notif = android.os.Build.VERSION.SDK_INT < 33
                    || checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                            == android.content.pm.PackageManager.PERMISSION_GRANTED;
            setState(chkNotif, notif, getString(R.string.allowed), getString(R.string.go_allow));

            if (brakeStatus != null) {
                String bs = getString(R.string.brake_today,
                        Brake.todaySec() / 60, Brake.effectiveBudgetMin(),
                        Brake.todaySwipes(), Brake.sessionSec() / 60);
                if (Brake.extraMin() > 0) {
                    bs += " (+" + Brake.extraMin() + " unlocked)";
                }
                brakeStatus.setText(bs);
            }
            diagText.setText(
                    "server  " + Diag.serverState + "  up " + Diag.serverUptime() + "\n"
                    + "last    " + Diag.lastCmd + " @ " + Diag.lastCmdAt + "\n"
                    + "exec    " + Diag.lastExecResult + "\n"
                    + "launch  " + Diag.launchResult);
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Opening the app auto-restores a swiped-away notification.
        KeepAliveService.restoreNotification(this);
        handler.post(refresher);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(refresher);
    }
}
