package com.chriz.droidhtop;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Process;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads Digital Wellbeing foreground time and recently active app tasks via UsageStatsManager.
 */
public final class UsageTracker {

    public static final class AppUsageEntry {
        public final String packageName;
        public final String label;
        public final long foregroundMs;
        public final long lastUsedMs;
        public final boolean activeNow;

        public AppUsageEntry(String packageName, String label, long foregroundMs, long lastUsedMs, boolean activeNow) {
            this.packageName = packageName;
            this.label = label;
            this.foregroundMs = foregroundMs;
            this.lastUsedMs = lastUsedMs;
            this.activeNow = activeNow;
        }
    }

    public static final class UsageSnapshot {
        public final boolean hasPermission;
        public final long totalScreenTimeMs;
        public final List<AppUsageEntry> topAppsToday;
        public final List<AppUsageEntry> recentTasks;

        public UsageSnapshot(boolean hasPermission, long totalScreenTimeMs,
                             List<AppUsageEntry> topAppsToday, List<AppUsageEntry> recentTasks) {
            this.hasPermission = hasPermission;
            this.totalScreenTimeMs = totalScreenTimeMs;
            this.topAppsToday = topAppsToday;
            this.recentTasks = recentTasks;
        }
    }

    private UsageTracker() {
    }

    public static boolean hasUsagePermission(Context context) {
        AppOpsManager appOps = (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
        if (appOps == null) {
            return false;
        }
        int mode = appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.getPackageName());
        if (mode == AppOpsManager.MODE_DEFAULT) {
            return context.checkCallingOrSelfPermission("android.permission.PACKAGE_USAGE_STATS")
                    == PackageManager.PERMISSION_GRANTED;
        }
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    public static UsageSnapshot readToday(Context context) {
        if (!hasUsagePermission(context)) {
            return new UsageSnapshot(false, 0L, Collections.emptyList(), Collections.emptyList());
        }
        UsageStatsManager usm = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
        if (usm == null) {
            return new UsageSnapshot(true, 0L, Collections.emptyList(), Collections.emptyList());
        }

        long now = System.currentTimeMillis();
        long startOfDay = getStartOfTodayMillis();

        Map<String, Long> fgDurationMap = new HashMap<>();
        Map<String, Long> activeStartMap = new HashMap<>();
        Map<String, Long> lastSeenMap = new HashMap<>();

        UsageEvents events = usm.queryEvents(startOfDay, now);
        UsageEvents.Event event = new UsageEvents.Event();
        while (events != null && events.hasNextEvent()) {
            events.getNextEvent(event);
            String pkg = event.getPackageName();
            if (pkg == null || isExcludedSystemNoise(pkg)) {
                continue;
            }
            int type = event.getEventType();
            long ts = event.getTimeStamp();
            if (type == UsageEvents.Event.ACTIVITY_RESUMED) {
                activeStartMap.put(pkg, ts);
                lastSeenMap.put(pkg, ts);
            } else if (type == UsageEvents.Event.ACTIVITY_PAUSED
                    || type == UsageEvents.Event.ACTIVITY_STOPPED) {
                Long startTs = activeStartMap.remove(pkg);
                if (startTs != null && ts > startTs) {
                    fgDurationMap.put(pkg, fgDurationMap.getOrDefault(pkg, 0L) + (ts - startTs));
                }
                if (ts > lastSeenMap.getOrDefault(pkg, 0L)) {
                    lastSeenMap.put(pkg, ts);
                }
            } else if (type == UsageEvents.Event.FOREGROUND_SERVICE_START
                    || type == UsageEvents.Event.USER_INTERACTION) {
                if (ts > lastSeenMap.getOrDefault(pkg, 0L)) {
                    lastSeenMap.put(pkg, ts);
                }
            }
        }

        // Add any still-open foreground activity up to now
        for (Map.Entry<String, Long> open : activeStartMap.entrySet()) {
            long delta = now - open.getValue();
            if (delta > 0 && delta < 12 * 3600_000L) {
                fgDurationMap.put(open.getKey(),
                        fgDurationMap.getOrDefault(open.getKey(), 0L) + delta);
            }
        }

        // Merge with queryUsageStats for apps opened before midnight or missing event edges
        List<UsageStats> statsList = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfDay, now);
        if (statsList != null) {
            for (UsageStats us : statsList) {
                String pkg = us.getPackageName();
                if (pkg == null || isExcludedSystemNoise(pkg)) {
                    continue;
                }
                long lastUsed = us.getLastTimeUsed();
                if (lastUsed >= startOfDay && lastUsed > lastSeenMap.getOrDefault(pkg, 0L)) {
                    lastSeenMap.put(pkg, lastUsed);
                }
                if (!fgDurationMap.containsKey(pkg) && us.getTotalTimeInForeground() > 0 && lastUsed >= startOfDay) {
                    fgDurationMap.put(pkg, us.getTotalTimeInForeground());
                }
            }
        }

        PackageManager pm = context.getPackageManager();
        long totalScreenMs = 0L;
        List<AppUsageEntry> usageList = new ArrayList<>();
        for (Map.Entry<String, Long> e : fgDurationMap.entrySet()) {
            long ms = e.getValue();
            if (ms < 1000L) {
                continue;
            }
            String pkg = e.getKey();
            totalScreenMs += ms;
            long last = lastSeenMap.getOrDefault(pkg, 0L);
            boolean activeNow = activeStartMap.containsKey(pkg);
            usageList.add(new AppUsageEntry(pkg, resolveLabel(pm, pkg), ms, last, activeNow));
        }

        usageList.sort(new Comparator<AppUsageEntry>() {
            @Override
            public int compare(AppUsageEntry a, AppUsageEntry b) {
                return Long.compare(b.foregroundMs, a.foregroundMs);
            }
        });

        List<AppUsageEntry> recentList = new ArrayList<>();
        for (Map.Entry<String, Long> e : lastSeenMap.entrySet()) {
            String pkg = e.getKey();
            long last = e.getValue();
            if (last <= 0) {
                continue;
            }
            long fgMs = fgDurationMap.getOrDefault(pkg, 0L);
            boolean activeNow = activeStartMap.containsKey(pkg);
            recentList.add(new AppUsageEntry(pkg, resolveLabel(pm, pkg), fgMs, last, activeNow));
        }
        recentList.sort(new Comparator<AppUsageEntry>() {
            @Override
            public int compare(AppUsageEntry a, AppUsageEntry b) {
                if (a.activeNow != b.activeNow) {
                    return a.activeNow ? -1 : 1;
                }
                return Long.compare(b.lastUsedMs, a.lastUsedMs);
            }
        });

        return new UsageSnapshot(true, totalScreenMs, usageList, recentList);
    }

    private static long getStartOfTodayMillis() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    private static boolean isExcludedSystemNoise(String pkg) {
        return "com.android.systemui".equals(pkg)
                || "com.gogo.launcher".equals(pkg)
                || "android".equals(pkg)
                || "com.android.permissioncontroller".equals(pkg);
    }

    private static String resolveLabel(PackageManager pm, String pkg) {
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence label = pm.getApplicationLabel(ai);
            if (label != null && label.length() > 0) {
                return label.toString();
            }
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        int lastDot = pkg.lastIndexOf('.');
        return (lastDot >= 0 && lastDot + 1 < pkg.length()) ? pkg.substring(lastDot + 1) : pkg;
    }
}
