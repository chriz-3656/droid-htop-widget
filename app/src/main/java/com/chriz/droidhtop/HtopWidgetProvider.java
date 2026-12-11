package com.chriz.droidhtop;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Home screen widget displaying htop-style phone health, Digital Wellbeing usage, and recent tasks.
 */
public class HtopWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_REFRESH = "com.chriz.droidhtop.ACTION_REFRESH";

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
        String timeStr = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());

        for (int appWidgetId : widgetIds) {
            RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_htop);

            rv.setTextViewText(R.id.tv_header,
                    "htop | up " + FormatUtils.formatDuration(health.uptimeMs));
            rv.setTextViewText(R.id.tv_updated, timeStr);

            rv.setTextViewText(R.id.tv_mem, SystemHealthReader.formatMemoryLine(health));
            rv.setTextViewText(R.id.tv_cpu, SystemHealthReader.formatCpuLine(health));
            rv.setTextViewText(R.id.tv_dsk, SystemHealthReader.formatStorageLine(health));
            rv.setTextViewText(R.id.tv_bat, SystemHealthReader.formatBatteryLine(health));

            if (!usage.hasPermission) {
                rv.setTextViewText(R.id.tv_usage_title, "TOP APPS TODAY • Permission needed");
                rv.setTextViewText(R.id.tv_usage_lines, "Tap widget to enable Usage Access");
                rv.setTextViewText(R.id.tv_tasks_title, "RECENT TASKS");
                rv.setTextViewText(R.id.tv_tasks_lines, "Waiting for Usage Access");
            } else {
                rv.setTextViewText(R.id.tv_usage_title,
                        "TOP APPS TODAY • Screen: " + FormatUtils.formatDuration(usage.totalScreenTimeMs));
                rv.setTextViewText(R.id.tv_usage_lines, buildTopUsageText(usage.topAppsToday, usage.totalScreenTimeMs));
                rv.setTextViewText(R.id.tv_tasks_title,
                        "RECENT TASKS (" + usage.recentTasks.size() + " today)");
                rv.setTextViewText(R.id.tv_tasks_lines, buildRecentTasksText(usage.recentTasks));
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

    private static String buildTopUsageText(List<UsageTracker.AppUsageEntry> apps, long totalMs) {
        if (apps.isEmpty()) {
            return "No foreground app usage recorded today";
        }
        StringBuilder sb = new StringBuilder();
        int limit = Math.min(5, apps.size());
        for (int i = 0; i < limit; i++) {
            UsageTracker.AppUsageEntry e = apps.get(i);
            int pct = FormatUtils.safePercent(e.foregroundMs, totalMs);
            if (i > 0) {
                sb.append('\n');
            }
            sb.append(FormatUtils.fitLabel(e.label, 12))
              .append(' ')
              .append(FormatUtils.fitLabel(FormatUtils.formatDuration(e.foregroundMs), 7))
              .append(' ')
              .append(FormatUtils.asciiBar(pct, 6));
        }
        return sb.toString();
    }

    private static String buildRecentTasksText(List<UsageTracker.AppUsageEntry> tasks) {
        if (tasks.isEmpty()) {
            return "No recent tasks today";
        }
        long now = System.currentTimeMillis();
        StringBuilder sb = new StringBuilder();
        int limit = Math.min(3, tasks.size());
        for (int i = 0; i < limit; i++) {
            UsageTracker.AppUsageEntry e = tasks.get(i);
            if (i > 0) {
                sb.append('\n');
            }
            String age = e.activeNow ? "ACT" : FormatUtils.formatAge(Math.max(0L, now - e.lastUsedMs));
            sb.append(FormatUtils.fitLabel(e.label, 14))
              .append(" [")
              .append(age)
              .append("] ")
              .append(FormatUtils.formatDuration(e.foregroundMs));
        }
        return sb.toString();
    }
}
