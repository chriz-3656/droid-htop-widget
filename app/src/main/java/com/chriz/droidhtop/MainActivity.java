package com.chriz.droidhtop;

import android.app.Activity;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

/**
 * Nothing OS style foreground htop & Digital Wellbeing dashboard. Refreshes only while visible.
 */
public class MainActivity extends Activity {

    private static final long FOREGROUND_REFRESH_MS = 3000L;

    private TextView tvTitle;
    private TextView tvRamPct, tvRamSub, tvCpuPct, tvCpuSub, tvDskPct, tvDskSub, tvBatLabel, tvBatPct, tvBatSub;
    private ImageView ivRamDots, ivCpuDots, ivDskDots, ivBatDots;
    private TextView tvWellbeingHeader;
    private LinearLayout llUsageList;
    private LinearLayout llTasksList;
    private Button btnUsagePerm;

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

        ImageView ivLogo = findViewById(R.id.iv_main_logo);
        ivLogo.setImageBitmap(NothingGraphics.drawDotMatrixText(
                "DROID·HTOP", NothingGraphics.COLOR_WHITE, NothingGraphics.COLOR_NOTHING_RED, 4));

        tvTitle = findViewById(R.id.tv_title);
        tvRamPct = findViewById(R.id.tv_m_ram_pct);
        tvRamSub = findViewById(R.id.tv_m_ram_sub);
        ivRamDots = findViewById(R.id.iv_m_ram_dots);

        tvCpuPct = findViewById(R.id.tv_m_cpu_pct);
        tvCpuSub = findViewById(R.id.tv_m_cpu_sub);
        ivCpuDots = findViewById(R.id.iv_m_cpu_dots);

        tvDskPct = findViewById(R.id.tv_m_dsk_pct);
        tvDskSub = findViewById(R.id.tv_m_dsk_sub);
        ivDskDots = findViewById(R.id.iv_m_dsk_dots);

        tvBatLabel = findViewById(R.id.tv_m_bat_label);
        tvBatPct = findViewById(R.id.tv_m_bat_pct);
        tvBatSub = findViewById(R.id.tv_m_bat_sub);
        ivBatDots = findViewById(R.id.iv_m_bat_dots);

        tvWellbeingHeader = findViewById(R.id.tv_wellbeing_header);
        llUsageList = findViewById(R.id.ll_usage_list);
        llTasksList = findViewById(R.id.ll_tasks_list);
        btnUsagePerm = findViewById(R.id.btn_usage_perm);
        Button btnPinWidget = findViewById(R.id.btn_pin_widget);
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
        PackageManager pm = getPackageManager();

        tvTitle.setText("UP " + FormatUtils.formatDuration(health.uptimeMs).toUpperCase(Locale.US));

        // RAM
        tvRamPct.setText(health.ramPercent + "%");
        String ramSub = FormatUtils.formatBytes(health.ramUsedBytes) + " / " + FormatUtils.formatBytes(health.ramTotalBytes);
        if (health.swapTotalBytes > 0) {
            ramSub += " • Z:" + FormatUtils.formatBytes(health.swapUsedBytes);
        }
        tvRamSub.setText(ramSub);
        ivRamDots.setImageBitmap(NothingGraphics.drawDotBar(
                health.ramPercent, 14, 240, 20,
                NothingGraphics.thresholdColor(health.ramPercent, 75, 90)));

        // CPU
        int cpuPct = health.cpuMaxMhz > 0 ? health.cpuFreqPercent : 50;
        tvCpuPct.setText(health.cpuMaxMhz > 0 ? (cpuPct + "%") : (health.cpuCores + "C"));
        tvCpuSub.setText(health.cpuMaxMhz > 0
                ? (health.cpuCurMhz + "/" + health.cpuMaxMhz + "MHz • " + health.cpuCores + "c")
                : (health.loadAvg != null ? ("LOAD " + health.loadAvg) : "ACTIVE"));
        ivCpuDots.setImageBitmap(NothingGraphics.drawDotBar(
                cpuPct, 14, 240, 20,
                NothingGraphics.thresholdColor(cpuPct, 80, 95)));

        // Storage
        tvDskPct.setText(health.intPercent + "%");
        String dskSub = "INT " + FormatUtils.formatBytes(health.intUsedBytes) + "/" + FormatUtils.formatBytes(health.intTotalBytes);
        if (health.hasSdCard) {
            dskSub = "INT " + FormatUtils.formatBytes(health.intUsedBytes) + " | SD " + FormatUtils.formatBytes(health.sdUsedBytes);
        }
        tvDskSub.setText(dskSub);
        ivDskDots.setImageBitmap(NothingGraphics.drawDotBar(
                health.intPercent, 14, 240, 20,
                NothingGraphics.thresholdColor(health.intPercent, 75, 90)));

        // Battery
        tvBatLabel.setText(health.batteryCharging ? "BAT • CHG" : "BATTERY");
        tvBatLabel.setTextColor(health.batteryCharging ? NothingGraphics.COLOR_NOTHING_RED : 0xFF8E9299);
        tvBatPct.setText(health.batteryLevel + "%");
        String batSub = String.format(Locale.US, "%.1f°C • %.2fV • %s",
                health.batteryTempC, health.batteryVolts, health.batteryHealth);
        if (health.batteryCurrentMa != 0) {
            batSub += " • " + health.batteryCurrentMa + "mA";
        }
        tvBatSub.setText(batSub);
        int batColor = health.batteryCharging
                ? NothingGraphics.COLOR_GREEN
                : (health.batteryLevel <= 20 ? NothingGraphics.COLOR_NOTHING_RED : NothingGraphics.COLOR_WHITE);
        ivBatDots.setImageBitmap(NothingGraphics.drawDotBar(health.batteryLevel, 14, 240, 20, batColor));

        btnUsagePerm.setVisibility(usage.hasPermission ? View.GONE : View.VISIBLE);

        if (!usage.hasPermission) {
            tvWellbeingHeader.setText("DIGITAL WELLBEING • USAGE ACCESS REQUIRED");
            llUsageList.removeAllViews();
            llUsageList.addView(makeMessageRow("Tap USAGE above and enable Droid htop", 0xFFD71921));
            llTasksList.removeAllViews();
            llTasksList.addView(makeMessageRow("Waiting for Usage Access permission", 0xFF8E9299));
            return;
        }

        tvWellbeingHeader.setText("DIGITAL WELLBEING TODAY • "
                + FormatUtils.formatDuration(usage.totalScreenTimeMs).toUpperCase(Locale.US));
        renderUsageCards(pm, usage.topAppsToday, usage.totalScreenTimeMs);
        renderTaskRows(pm, usage.recentTasks);
    }

    private void renderUsageCards(PackageManager pm, List<UsageTracker.AppUsageEntry> items, long totalMs) {
        llUsageList.removeAllViews();
        if (items.isEmpty()) {
            llUsageList.addView(makeMessageRow("No foreground usage recorded today", 0xFF8E9299));
            return;
        }
        int limit = Math.min(25, items.size());
        for (int i = 0; i < limit; i++) {
            final UsageTracker.AppUsageEntry e = items.get(i);
            int pct = FormatUtils.safePercent(e.foregroundMs, totalMs);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(2), dp(6), dp(2), dp(6));

            ImageView icon = new ImageView(this);
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(24), dp(24));
            iconLp.setMarginEnd(dp(10));
            icon.setLayoutParams(iconLp);
            icon.setImageBitmap(NothingGraphics.loadAppIconBitmap(pm, e.packageName, dp(24)));
            row.addView(icon);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            LinearLayout topLine = new LinearLayout(this);
            topLine.setOrientation(LinearLayout.HORIZONTAL);

            TextView nameTv = new TextView(this);
            nameTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            nameTv.setText(e.label);
            nameTv.setTextColor(0xFFF4F4F4);
            nameTv.setTextSize(12.5f);
            if (i == 0) {
                nameTv.setTypeface(null, Typeface.BOLD);
            }
            topLine.addView(nameTv);

            TextView timeTv = new TextView(this);
            timeTv.setText(FormatUtils.formatDuration(e.foregroundMs) + " • " + pct + "%");
            timeTv.setTextColor(i == 0 ? 0xFFF4F4F4 : 0xFFA8ADB5);
            timeTv.setTextSize(11.5f);
            timeTv.setTypeface(Typeface.MONOSPACE);
            topLine.addView(timeTv);
            col.addView(topLine);

            ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(4));
            pbLp.topMargin = dp(4);
            pb.setLayoutParams(pbLp);
            pb.setMax(100);
            pb.setProgress(Math.max(2, pct));
            pb.setProgressDrawable(getDrawable(i == 0 ? R.drawable.progress_nothing_red : R.drawable.progress_nothing_white));
            col.addView(pb);

            row.addView(col);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openAppDetails(e.packageName);
                }
            });
            llUsageList.addView(row);
        }
    }

    private void renderTaskRows(PackageManager pm, List<UsageTracker.AppUsageEntry> items) {
        llTasksList.removeAllViews();
        if (items.isEmpty()) {
            llTasksList.addView(makeMessageRow("No recent tasks today", 0xFF8E9299));
            return;
        }
        long now = System.currentTimeMillis();
        int limit = Math.min(25, items.size());
        for (int i = 0; i < limit; i++) {
            final UsageTracker.AppUsageEntry e = items.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(2), dp(5), dp(2), dp(5));

            ImageView icon = new ImageView(this);
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(20), dp(20));
            iconLp.setMarginEnd(dp(10));
            icon.setLayoutParams(iconLp);
            icon.setImageBitmap(NothingGraphics.loadAppIconBitmap(pm, e.packageName, dp(20)));
            row.addView(icon);

            TextView nameTv = new TextView(this);
            nameTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            nameTv.setText(e.label);
            nameTv.setTextColor(e.activeNow ? 0xFFF4F4F4 : 0xFFD0D4DA);
            nameTv.setTextSize(12f);
            row.addView(nameTv);

            String tag = e.activeNow ? "ACTIVE" : FormatUtils.formatAge(Math.max(0L, now - e.lastUsedMs));
            TextView tagTv = new TextView(this);
            tagTv.setText(tag);
            tagTv.setTextColor(e.activeNow ? NothingGraphics.COLOR_NOTHING_RED : 0xFF8E9299);
            tagTv.setTextSize(11f);
            tagTv.setTypeface(Typeface.MONOSPACE);
            tagTv.setPadding(dp(8), 0, dp(10), 0);
            row.addView(tagTv);

            TextView durTv = new TextView(this);
            durTv.setText(FormatUtils.formatDuration(e.foregroundMs));
            durTv.setTextColor(0xFFA8ADB5);
            durTv.setTextSize(11f);
            durTv.setTypeface(Typeface.MONOSPACE);
            row.addView(durTv);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openAppDetails(e.packageName);
                }
            });
            llTasksList.addView(row);
        }
    }

    private TextView makeMessageRow(String text, int color) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(12f);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setPadding(dp(4), dp(6), dp(4), dp(6));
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
