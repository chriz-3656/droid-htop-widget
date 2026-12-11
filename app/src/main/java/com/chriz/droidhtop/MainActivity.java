package com.chriz.droidhtop;

import android.app.Activity;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

/**
 * Foreground htop & Digital Wellbeing dashboard activity. Refreshes only while visible.
 */
public class MainActivity extends Activity {

    private static final long FOREGROUND_REFRESH_MS = 3000L;

    private TextView tvTitle;
    private TextView tvSysHealth;
    private TextView tvWellbeingHeader;
    private LinearLayout llUsageList;
    private LinearLayout llTasksList;
    private Button btnUsagePerm;
    private Button btnPinWidget;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refreshTick = new Runnable() {
        @Override
        public void run() {
            renderDashboard();
            handler.postDelayed(this, FOREGROUND_REFRESH_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvTitle = findViewById(R.id.tv_title);
        tvSysHealth = findViewById(R.id.tv_sys_health);
        tvWellbeingHeader = findViewById(R.id.tv_wellbeing_header);
        llUsageList = findViewById(R.id.ll_usage_list);
        llTasksList = findViewById(R.id.ll_tasks_list);
        btnUsagePerm = findViewById(R.id.btn_usage_perm);
        btnPinWidget = findViewById(R.id.btn_pin_widget);
        Button btnRefreshNow = findViewById(R.id.btn_refresh_now);

        btnUsagePerm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
            }
        });

        btnPinWidget.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pinWidgetToHome();
            }
        });

        btnRefreshNow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                renderDashboard();
                HtopWidgetProvider.refreshAll(MainActivity.this);
                Toast.makeText(MainActivity.this, "Refreshed", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.removeCallbacks(refreshTick);
        handler.post(refreshTick);
        HtopWidgetProvider.refreshAll(this);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(refreshTick);
    }

    private void pinWidgetToHome() {
        AppWidgetManager mgr = getSystemService(AppWidgetManager.class);
        ComponentName provider = new ComponentName(this, HtopWidgetProvider.class);
        if (mgr != null && mgr.isRequestPinAppWidgetSupported()) {
            Intent cb = new Intent(this, HtopWidgetProvider.class);
            cb.setAction(HtopWidgetProvider.ACTION_REFRESH);
            PendingIntent pi = PendingIntent.getBroadcast(
                    this, 2, cb, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            mgr.requestPinAppWidget(provider, null, pi);
            return;
        }
        Toast.makeText(this, "Long-press home screen -> Widgets -> Droid htop", Toast.LENGTH_LONG).show();
    }

    private void renderDashboard() {
        SystemHealthReader.HealthSnapshot health = SystemHealthReader.read(this);
        UsageTracker.UsageSnapshot usage = UsageTracker.readToday(this);

        tvTitle.setText("droid-htop • up " + FormatUtils.formatDuration(health.uptimeMs));

        StringBuilder sys = new StringBuilder();
        sys.append(SystemHealthReader.formatMemoryLine(health)).append('\n');
        sys.append(SystemHealthReader.formatCpuLine(health)).append('\n');
        sys.append(SystemHealthReader.formatStorageLine(health)).append('\n');
        sys.append(SystemHealthReader.formatBatteryLine(health));
        if (health.batteryCurrentMa != 0) {
            sys.append(String.format(Locale.US, " | %dmA", health.batteryCurrentMa));
        }
        if (health.lowMemory) {
            sys.append("\nWARN: Low RAM state active");
        }
        tvSysHealth.setText(sys.toString());

        btnUsagePerm.setVisibility(usage.hasPermission ? View.GONE : View.VISIBLE);

        if (!usage.hasPermission) {
            tvWellbeingHeader.setText("DIGITAL WELLBEING • USAGE ACCESS REQUIRED");
            llUsageList.removeAllViews();
            llUsageList.addView(makeInfoRow("Tap USAGE PERM above and enable Droid htop", 0xFFD29922));
            llTasksList.removeAllViews();
            llTasksList.addView(makeInfoRow("Waiting for Usage Access permission", 0xFF8B949E));
            return;
        }

        tvWellbeingHeader.setText("DIGITAL WELLBEING TODAY • Total: "
                + FormatUtils.formatDuration(usage.totalScreenTimeMs));
        renderAppRows(llUsageList, usage.topAppsToday, usage.totalScreenTimeMs, false);
        renderAppRows(llTasksList, usage.recentTasks, usage.totalScreenTimeMs, true);
    }

    private void renderAppRows(LinearLayout container, List<UsageTracker.AppUsageEntry> items,
                               long totalMs, boolean showAge) {
        container.removeAllViews();
        if (items.isEmpty()) {
            container.addView(makeInfoRow("No entries recorded today", 0xFF8B949E));
            return;
        }
        long now = System.currentTimeMillis();
        int limit = Math.min(25, items.size());
        for (int i = 0; i < limit; i++) {
            final UsageTracker.AppUsageEntry e = items.get(i);
            String text;
            if (showAge) {
                String tag = e.activeNow ? "ACTIVE" : FormatUtils.formatAge(Math.max(0L, now - e.lastUsedMs));
                text = String.format(Locale.US, "%s [%6s] %s",
                        FormatUtils.fitLabel(e.label, 15),
                        tag,
                        FormatUtils.formatDuration(e.foregroundMs));
            } else {
                int pct = FormatUtils.safePercent(e.foregroundMs, totalMs);
                text = String.format(Locale.US, "%s %7s %s",
                        FormatUtils.fitLabel(e.label, 14),
                        FormatUtils.formatDuration(e.foregroundMs),
                        FormatUtils.asciiBar(pct, 8));
            }
            int color = e.activeNow ? 0xFF3FB950 : 0xFFE6EDF3;
            TextView row = makeInfoRow(text, color);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openAppDetails(e.packageName);
                }
            });
            container.addView(row);
        }
    }

    private TextView makeInfoRow(String text, int color) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(11.5f);
        tv.setTypeface(Typeface.MONOSPACE);
        int padH = dp(8);
        int padV = dp(5);
        tv.setPadding(padH, padV, padH, padV);
        return tv;
    }

    private void openAppDetails(String pkg) {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.fromParts("package", pkg, null));
        startActivity(intent);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
