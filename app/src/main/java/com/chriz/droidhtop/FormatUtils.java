package com.chriz.droidhtop;

import java.util.Locale;

/**
 * Formatting helpers for htop bars, byte counts, durations, and labels.
 */
public final class FormatUtils {

    private FormatUtils() {
    }

    /**
     * Render an ASCII htop-style meter bar, e.g. "[||||||----] 62%".
     */
    public static String asciiBar(int percent, int width) {
        int clamped = Math.max(0, Math.min(100, percent));
        int safeWidth = Math.max(4, width);
        int filled = (int) Math.round((clamped / 100.0) * safeWidth);
        StringBuilder sb = new StringBuilder(safeWidth + 8);
        sb.append('[');
        for (int i = 0; i < safeWidth; i++) {
            sb.append(i < filled ? '|' : '-');
        }
        sb.append("] ");
        sb.append(clamped).append('%');
        return sb.toString();
    }

    /**
     * Format bytes into compact human-readable units (B, K, M, G).
     */
    public static String formatBytes(long bytes) {
        if (bytes < 0) {
            return "--";
        }
        if (bytes < 1024L) {
            return bytes + "B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024.0) {
            return String.format(Locale.US, "%.0fK", kb);
        }
        double mb = kb / 1024.0;
        if (mb < 1024.0) {
            return String.format(Locale.US, "%.0fM", mb);
        }
        double gb = mb / 1024.0;
        return String.format(Locale.US, "%.1fG", gb);
    }

    /**
     * Format milliseconds into compact duration ("2h 14m", "18m", "42s", "0m").
     */
    public static String formatDuration(long millis) {
        if (millis <= 0) {
            return "0m";
        }
        long totalSec = millis / 1000L;
        if (totalSec < 60L) {
            return totalSec + "s";
        }
        long totalMin = totalSec / 60L;
        long hours = totalMin / 60L;
        long mins = totalMin % 60L;
        if (hours > 0) {
            return mins > 0 ? (hours + "h " + mins + "m") : (hours + "h");
        }
        return mins + "m";
    }

    /**
     * Format relative age since an event timestamp.
     */
    public static String formatAge(long ageMillis) {
        if (ageMillis < 0) {
            return "--";
        }
        if (ageMillis < 45_000L) {
            return "now";
        }
        long mins = ageMillis / 60_000L;
        if (mins < 60L) {
            return mins + "m";
        }
        long hours = mins / 60L;
        if (hours < 24L) {
            return hours + "h";
        }
        return (hours / 24L) + "d";
    }

    /**
     * Truncate or right-pad a label to a fixed display width for aligned monospace rows.
     */
    public static String fitLabel(String text, int maxLen) {
        if (text == null) {
            text = "";
        }
        String clean = text.replace('\n', ' ').trim();
        if (clean.length() > maxLen) {
            if (maxLen <= 1) {
                return clean.substring(0, maxLen);
            }
            return clean.substring(0, maxLen - 1) + "…";
        }
        StringBuilder sb = new StringBuilder(maxLen);
        sb.append(clean);
        while (sb.length() < maxLen) {
            sb.append(' ');
        }
        return sb.toString();
    }

    public static int safePercent(long used, long total) {
        if (total <= 0 || used <= 0) {
            return 0;
        }
        return (int) Math.min(100L, Math.round((used * 100.0) / total));
    }
}
