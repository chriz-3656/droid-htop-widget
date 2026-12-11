package com.chriz.droidhtop;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Nothing OS inspired Bento home screen widget showing hardware health, Digital Wellbeing, and tasks.
 */
public class HtopWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_REFRESH = "com.chriz.droidhtop.ACTION_REFRESH";

    private static final int[] APP_ROW_IDS = {
            R.id.app_row_0, R.id.app_row_1, R.id.app_row_2, R.id.app_row_3, R.id.app_row_4
    };
    private static final int[] APP_ICON_IDS = {
            R.id.iv_app_0, R.id.iv_app_1, R.id.iv_app_2, R.id.iv_app_3, R.id.iv_app_4
    };
    private static final int[] APP_NAME_IDS = {
            R.id.tv_app_name_0, R.id.tv_app_name_1, R.id.tv_app_name_2, R.id.tv_app_name_3, R.id.tv_app_name_4
    };
    private static final int[] APP_TIME_IDS = {
            R.id.tv_app_time_0, R.id.tv_app_time_1, R.id.tv_app_time_2, R.id.tv_app_time_3, R.id.tv_app_time_4
    };
    private static final int[] APP_PB_IDS = {
            R.id.pb_app_0, R.id.pb_app_1, R.id.pb_app_2, R.id.pb_app_3, R.id.pb_app_4
    };
    private static final int[] TASK_ROW_IDS = {
            R.id.tv_task_row_0, R.id.tv_task_row_1, R.id.tv_task_row_2
    };

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        updateWidgets(context, appWidgetManager, appWidgetIds);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent != null && ACTION_REFRESH.equals(intent.getAction())) {
            refreshAll(context);
        }
    }

    public static void refreshAll(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        ComponentName cn = new ComponentName(context, HtopWidgetProvider.class);
        int[] ids = mgr.getAppWidgetIds(cn);
        if (ids != null && ids.length > 0) {
            updateWidgets(context, mgr, ids);
        }
    }

    private static void updateWidgets(Context context, AppWidgetManager mgr, int[] widgetIds) {
        SystemHealthReader.HealthSnapshot health = SystemHealthReader.read(context);
        UsageTracker.UsageSnapshot usage = UsageTracker.readToday(context);
        PackageManager pm = context.getPackageManager();
        String timeStr = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());

        Bitmap logoBmp = NothingGraphics.drawDotMatrixText(
                "DROID·HTOP", NothingGraphics.COLOR_WHITE, NothingGraphics.COLOR_NOTHING_RED, 3);
        Bitmap ramDots = NothingGraphics.drawDotBar(
                health.ramPercent, 14, 210, 18,
                NothingGraphics.thresholdColor(health.ramPercent, 75, 90));
        int cpuPct = health.cpuMaxMhz > 0 ? health.cpuFreqPercent : 50;
        Bitmap cpuDots = NothingGraphics.drawDotBar(
                cpuPct, 14, 210, 18,
                NothingGraphics.thresholdColor(cpuPct, 80, 95));
        Bitmap dskDots = NothingGraphics.drawDotBar(
                health.intPercent, 14, 210, 18,
                NothingGraphics.thresholdColor(health.intPercent, 75, 90));
        int batColor = health.batteryCharging
                ? NothingGraphics.COLOR_GREEN
                : (health.batteryLevel <= 20 ? NothingGraphics.COLOR_NOTHING_RED : NothingGraphics.COLOR_WHITE);
        Bitmap batDots = NothingGraphics.drawDotBar(health.batteryLevel, 14, 210, 18, batColor);

        for (int appWidgetId : widgetIds) {
            RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_htop);

            // Header
            rv.setImageViewBitmap(R.id.iv_logo, logoBmp);
            rv.setTextViewText(R.id.tv_uptime, "UP " + FormatUtils.formatDuration(health.uptimeMs));
            rv.setTextViewText(R.id.tv_updated, timeStr);

            // RAM Card
            rv.setTextViewText(R.id.tv_ram_pct, health.ramPercent + "%");
            String ramSub = FormatUtils.formatBytes(health.ramUsedBytes) + "/" + FormatUtils.formatBytes(health.ramTotalBytes);
            if (health.swapTotalBytes > 0) {
                ramSub += " • Z:" + FormatUtils.formatBytes(health.swapUsedBytes);
            }
            rv.setTextViewText(R.id.tv_ram_sub, ramSub);
            rv.setImageViewBitmap(R.id.iv_ram_dots, ramDots);

            // CPU Card
            if (health.cpuMaxMhz > 0) {
                rv.setTextViewText(R.id.tv_cpu_pct, health.cpuFreqPercent + "%");
                rv.setTextViewText(R.id.tv_cpu_sub, health.cpuCurMhz + " MHz • " + health.cpuCores + " cores");
            } else {
                rv.setTextViewText(R.id.tv_cpu_pct, health.cpuCores + "C");
                rv.setTextViewText(R.id.tv_cpu_sub,
                        health.loadAvg != null ? ("LOAD " + health.loadAvg) : "ACTIVE");
            }
            rv.setImageViewBitmap(R.id.iv_cpu_dots, cpuDots);

            // Storage Card
            rv.setTextViewText(R.id.tv_dsk_pct, health.intPercent + "%");
            String dskSub = "INT " + FormatUtils.formatBytes(health.intUsedBytes) + "/" + FormatUtils.formatBytes(health.intTotalBytes);
            if (health.hasSdCard) {
                dskSub = "INT " + FormatUtils.formatBytes(health.intUsedBytes) + " | SD " + FormatUtils.formatBytes(health.sdUsedBytes);
            }
            rv.setTextViewText(R.id.tv_dsk_sub, dskSub);
            rv.setImageViewBitmap(R.id.iv_dsk_dots, dskDots);

            // Battery Card
            rv.setTextViewText(R.id.tv_bat_label, health.batteryCharging ? "BAT • CHG" : "BATTERY");
            rv.setTextColor(R.id.tv_bat_label,
                    health.batteryCharging ? NothingGraphics.COLOR_NOTHING_RED : 0xFF8E9299);
            rv.setTextViewText(R.id.tv_bat_pct, health.batteryLevel + "%");
            rv.setTextViewText(R.id.tv_bat_sub,
                    String.format(Locale.US, "%.1f°C • %.2fV • %s", health.batteryTempC, health.batteryVolts, health.batteryHealth));
            rv.setImageViewBitmap(R.id.iv_bat_dots, batDots);

            // Digital Wellbeing Card
            if (!usage.hasPermission) {
                rv.setTextViewText(R.id.tv_screen_pill, "PERMISSION NEEDED");
                rv.setViewVisibility(R.id.tv_usage_empty, View.VISIBLE);
                rv.setTextViewText(R.id.tv_usage_empty, "Tap widget to enable Usage Access");
                for (int id : APP_ROW_IDS) {
                    rv.setViewVisibility(id, View.GONE);
                }
                rv.setTextViewText(R.id.tv_tasks_count, "--");
                for (int i = 0; i < TASK_ROW_IDS.length; i++) {
                    rv.setViewVisibility(TASK_ROW_IDS[i], i == 0 ? View.VISIBLE : View.GONE);
                }
                rv.setTextViewText(TASK_ROW_IDS[0], "Waiting for Usage Access permission");
            } else {
                rv.setTextViewText(R.id.tv_screen_pill,
                        FormatUtils.formatDuration(usage.totalScreenTimeMs).toUpperCase(Locale.US) + " TODAY");
                bindTopApps(rv, pm, usage.topAppsToday, usage.totalScreenTimeMs);
                bindRecentTasks(rv, usage.recentTasks);
            }

            // Tap body -> open MainActivity
            Intent openIntent = new Intent(context, MainActivity.class);
            openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent openPi = PendingIntent.getActivity(
                    context, 0, openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            rv.setOnClickPendingIntent(R.id.widget_root, openPi);

            // Tap refresh icon -> broadcast ACTION_REFRESH
            Intent refreshIntent = new Intent(context, HtopWidgetProvider.class);
            refreshIntent.setAction(ACTION_REFRESH);
            PendingIntent refreshPi = PendingIntent.getBroadcast(
                    context, 1, refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            rv.setOnClickPendingIntent(R.id.btn_refresh, refreshPi);

            mgr.updateAppWidget(appWidgetId, rv);
        }
    }

    private static void bindTopApps(RemoteViews rv, PackageManager pm,
                                    List<UsageTracker.AppUsageEntry> apps, long totalMs) {
        if (apps.isEmpty()) {
            rv.setViewVisibility(R.id.tv_usage_empty, View.VISIBLE);
            rv.setTextViewText(R.id.tv_usage_empty, "No foreground app usage recorded today");
            for (int id : APP_ROW_IDS) {
                rv.setViewVisibility(id, View.GONE);
            }
            return;
        }
        rv.setViewVisibility(R.id.tv_usage_empty, View.GONE);
        for (int i = 0; i < APP_ROW_IDS.length; i++) {
            if (i < apps.size()) {
                UsageTracker.AppUsageEntry e = apps.get(i);
                int pct = FormatUtils.safePercent(e.foregroundMs, totalMs);
                rv.setViewVisibility(APP_ROW_IDS[i], View.VISIBLE);
                rv.setImageViewBitmap(APP_ICON_IDS[i], NothingGraphics.loadAppIconBitmap(pm, e.packageName, 40));
                rv.setTextViewText(APP_NAME_IDS[i], e.label);
                rv.setTextViewText(APP_TIME_IDS[i],
                        FormatUtils.formatDuration(e.foregroundMs) + " • " + pct + "%");
                rv.setProgressBar(APP_PB_IDS[i], 100, Math.max(2, pct), false);
            } else {
                rv.setViewVisibility(APP_ROW_IDS[i], View.GONE);
            }
        }
    }

    private static void bindRecentTasks(RemoteViews rv, List<UsageTracker.AppUsageEntry> tasks) {
        rv.setTextViewText(R.id.tv_tasks_count, tasks.size() + " TODAY");
        if (tasks.isEmpty()) {
            for (int i = 0; i < TASK_ROW_IDS.length; i++) {
                rv.setViewVisibility(TASK_ROW_IDS[i], i == 0 ? View.VISIBLE : View.GONE);
            }
            rv.setTextViewText(TASK_ROW_IDS[0], "No recent tasks today");
            return;
        }
        long now = System.currentTimeMillis();
        for (int i = 0; i < TASK_ROW_IDS.length; i++) {
            if (i < tasks.size()) {
                UsageTracker.AppUsageEntry e = tasks.get(i);
                String age = e.activeNow ? "ACT" : FormatUtils.formatAge(Math.max(0L, now - e.lastUsedMs));
                String marker = e.activeNow ? "● " : "○ ";
                String line = marker + FormatUtils.fitLabel(e.label, 14)
                        + " [" + FormatUtils.fitLabel(age, 3).trim() + "]  "
                        + FormatUtils.formatDuration(e.foregroundMs);
                rv.setViewVisibility(TASK_ROW_IDS[i], View.VISIBLE);
                rv.setTextViewText(TASK_ROW_IDS[i], line);
                rv.setTextColor(TASK_ROW_IDS[i],
                        e.activeNow ? NothingGraphics.COLOR_WHITE : 0xFFC2C6CE);
            } else {
                rv.setViewVisibility(TASK_ROW_IDS[i], View.GONE);
            }
        }
    }
}
