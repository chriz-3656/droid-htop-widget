package com.chriz.droidhtop;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.Locale;

/**
 * Reads phone hardware health metrics: RAM/ZRAM, CPU freq/cores, storage, battery, and uptime.
 */
public final class SystemHealthReader {

    public static final class HealthSnapshot {
        public long ramTotalBytes;
        public long ramUsedBytes;
        public int ramPercent;
        public boolean lowMemory;

        public long swapTotalBytes;
        public long swapUsedBytes;

        public int cpuCores;
        public int cpuFreqPercent;
        public long cpuCurMhz;
        public long cpuMaxMhz;
        public String loadAvg;

        public long intTotalBytes;
        public long intUsedBytes;
        public int intPercent;

        public boolean hasSdCard;
        public long sdTotalBytes;
        public long sdUsedBytes;
        public int sdPercent;

        public int batteryLevel;
        public boolean batteryCharging;
        public float batteryTempC;
        public float batteryVolts;
        public int batteryCurrentMa;
        public String batteryHealth;

        public long uptimeMs;
    }

    private SystemHealthReader() {
    }

    public static HealthSnapshot read(Context context) {
        HealthSnapshot s = new HealthSnapshot();
        readMemory(context, s);
        readCpu(s);
        readStorage(context, s);
        readBattery(context, s);
        s.uptimeMs = SystemClock.elapsedRealtime();
        return s;
    }

    private static void readMemory(Context context, HealthSnapshot s) {
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null) {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            s.ramTotalBytes = mi.totalMem;
            s.ramUsedBytes = Math.max(0L, mi.totalMem - mi.availMem);
            s.ramPercent = FormatUtils.safePercent(s.ramUsedBytes, s.ramTotalBytes);
            s.lowMemory = mi.lowMemory;
        }
        // Try reading ZRAM/Swap totals from /proc/meminfo if permitted by SELinux
        try (BufferedReader br = new BufferedReader(new FileReader("/proc/meminfo"))) {
            long swapTotalKb = 0;
            long swapFreeKb = 0;
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("SwapTotal:")) {
                    swapTotalKb = parseMeminfoKb(line);
                } else if (line.startsWith("SwapFree:")) {
                    swapFreeKb = parseMeminfoKb(line);
                }
            }
            if (swapTotalKb > 0) {
                s.swapTotalBytes = swapTotalKb * 1024L;
                s.swapUsedBytes = Math.max(0L, (swapTotalKb - swapFreeKb) * 1024L);
            }
        } catch (Throwable ignored) {
            // /proc/meminfo may be restricted on some devices; ActivityManager remains populated.
        }
    }

    private static long parseMeminfoKb(String line) {
        String[] parts = line.trim().split("\\s+");
        if (parts.length >= 2) {
            try {
                return Long.parseLong(parts[1]);
            } catch (NumberFormatException ignored) {
                return 0L;
            }
        }
        return 0L;
    }

    private static void readCpu(HealthSnapshot s) {
        s.cpuCores = Runtime.getRuntime().availableProcessors();
        long curSumKhz = 0;
        long maxSumKhz = 0;
        int sampled = 0;
        for (int i = 0; i < Math.min(s.cpuCores, 16); i++) {
            long cur = readLongFile("/sys/devices/system/cpu/cpu" + i + "/cpufreq/scaling_cur_freq");
            long max = readLongFile("/sys/devices/system/cpu/cpu" + i + "/cpufreq/cpuinfo_max_freq");
            if (cur > 0 && max > 0) {
                curSumKhz += cur;
                maxSumKhz += max;
                sampled++;
            }
        }
        if (sampled > 0 && maxSumKhz > 0) {
            s.cpuCurMhz = (curSumKhz / sampled) / 1000L;
            s.cpuMaxMhz = (maxSumKhz / sampled) / 1000L;
            s.cpuFreqPercent = FormatUtils.safePercent(curSumKhz, maxSumKhz);
        }

        String loadLine = readFirstLine("/proc/loadavg");
        if (loadLine != null && !loadLine.isEmpty()) {
            String[] parts = loadLine.trim().split("\\s+");
            if (parts.length >= 3) {
                s.loadAvg = parts[0] + " " + parts[1] + " " + parts[2];
            }
        }
    }

    private static void readStorage(Context context, HealthSnapshot s) {
        try {
            File dataDir = Environment.getDataDirectory();
            StatFs stat = new StatFs(dataDir.getPath());
            long total = stat.getTotalBytes();
            long avail = stat.getAvailableBytes();
            s.intTotalBytes = total;
            s.intUsedBytes = Math.max(0L, total - avail);
            s.intPercent = FormatUtils.safePercent(s.intUsedBytes, total);
        } catch (Throwable ignored) {
        }

        try {
            File[] extDirs = context.getExternalFilesDirs(null);
            if (extDirs != null) {
                for (File dir : extDirs) {
                    if (dir == null) {
                        continue;
                    }
                    boolean removable = Environment.isExternalStorageRemovable(dir);
                    if (removable) {
                        StatFs sdStat = new StatFs(dir.getPath());
                        long total = sdStat.getTotalBytes();
                        long avail = sdStat.getAvailableBytes();
                        if (total > 0) {
                            s.hasSdCard = true;
                            s.sdTotalBytes = total;
                            s.sdUsedBytes = Math.max(0L, total - avail);
                            s.sdPercent = FormatUtils.safePercent(s.sdUsedBytes, total);
                            break;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void readBattery(Context context, HealthSnapshot s) {
        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent intent = context.registerReceiver(null, filter);
        if (intent != null) {
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (level >= 0 && scale > 0) {
                s.batteryLevel = Math.round((level * 100f) / scale);
            }
            int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            s.batteryCharging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL;
            int tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
            s.batteryTempC = tempTenths / 10.0f;
            int mv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
            s.batteryVolts = mv / 1000.0f;
            int health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN);
            s.batteryHealth = mapBatteryHealth(health);
        }
        BatteryManager bm = (BatteryManager) context.getSystemService(Context.BATTERY_SERVICE);
        if (bm != null) {
            if (s.batteryLevel <= 0) {
                s.batteryLevel = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            }
            long currentMicroA = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            if (currentMicroA != Long.MIN_VALUE && currentMicroA != 0) {
                // Most Android devices report microamps; if magnitude looks like mA (<10000) keep as-is
                s.batteryCurrentMa = Math.abs(currentMicroA) > 10_000L
                        ? (int) (currentMicroA / 1000L)
                        : (int) currentMicroA;
            }
        }
    }

    private static String mapBatteryHealth(int health) {
        switch (health) {
            case BatteryManager.BATTERY_HEALTH_GOOD:
                return "GOOD";
            case BatteryManager.BATTERY_HEALTH_OVERHEAT:
                return "HOT";
            case BatteryManager.BATTERY_HEALTH_DEAD:
                return "DEAD";
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE:
                return "OVERV";
            case BatteryManager.BATTERY_HEALTH_COLD:
                return "COLD";
            default:
                return "OK";
        }
    }

    private static long readLongFile(String path) {
        String line = readFirstLine(path);
        if (line == null) {
            return -1L;
        }
        try {
            return Long.parseLong(line.trim());
        } catch (NumberFormatException ignored) {
            return -1L;
        }
    }

    private static String readFirstLine(String path) {
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            return br.readLine();
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static String formatMemoryLine(HealthSnapshot s) {
        String base = "MEM " + FormatUtils.asciiBar(s.ramPercent, 10)
                + " " + FormatUtils.formatBytes(s.ramUsedBytes)
                + "/" + FormatUtils.formatBytes(s.ramTotalBytes);
        if (s.swapTotalBytes > 0) {
            return base + " Z:" + FormatUtils.formatBytes(s.swapUsedBytes);
        }
        return base;
    }

    public static String formatCpuLine(HealthSnapshot s) {
        if (s.cpuMaxMhz > 0) {
            return "CPU " + FormatUtils.asciiBar(s.cpuFreqPercent, 10)
                    + " " + s.cpuCurMhz + "/" + s.cpuMaxMhz + "MHz (" + s.cpuCores + "c)";
        }
        if (s.loadAvg != null) {
            return "CPU " + s.cpuCores + " cores | load " + s.loadAvg;
        }
        return "CPU " + s.cpuCores + " cores active";
    }

    public static String formatStorageLine(HealthSnapshot s) {
        String intPart = String.format(Locale.US, "INT %s/%s (%d%%)",
                FormatUtils.formatBytes(s.intUsedBytes),
                FormatUtils.formatBytes(s.intTotalBytes),
                s.intPercent);
        if (s.hasSdCard) {
            return String.format(Locale.US, "DSK %s | SD %s/%s (%d%%)",
                    intPart,
                    FormatUtils.formatBytes(s.sdUsedBytes),
                    FormatUtils.formatBytes(s.sdTotalBytes),
                    s.sdPercent);
        }
        return "DSK " + intPart;
    }

    public static String formatBatteryLine(HealthSnapshot s) {
        String state = s.batteryCharging ? "CHG" : "BAT";
        return String.format(Locale.US, "BAT %d%% %s | %.1f°C | %.2fV | %s",
                s.batteryLevel, state, s.batteryTempC, s.batteryVolts, s.batteryHealth);
    }
}
