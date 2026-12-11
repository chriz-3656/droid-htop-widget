package com.chriz.droidhtop;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class FormatUtilsTest {

    @Test
    public void asciiBar_clampsAndFormats() {
        assertEquals("[----------] 0%", FormatUtils.asciiBar(-5, 10));
        assertEquals("[|||||-----] 50%", FormatUtils.asciiBar(50, 10));
        assertEquals("[||||||||||] 100%", FormatUtils.asciiBar(120, 10));
    }

    @Test
    public void formatBytes_handlesUnits() {
        assertEquals("512B", FormatUtils.formatBytes(512L));
        assertEquals("2K", FormatUtils.formatBytes(2048L));
        assertEquals("15M", FormatUtils.formatBytes(15L * 1024L * 1024L));
        assertEquals("3.7G", FormatUtils.formatBytes((long) (3.7 * 1024 * 1024 * 1024)));
    }

    @Test
    public void formatDuration_formatsHoursMinutesSeconds() {
        assertEquals("0m", FormatUtils.formatDuration(0L));
        assertEquals("45s", FormatUtils.formatDuration(45_000L));
        assertEquals("18m", FormatUtils.formatDuration(18 * 60_000L));
        assertEquals("2h 15m", FormatUtils.formatDuration((2 * 60 + 15) * 60_000L));
    }

    @Test
    public void fitLabel_truncatesAndPads() {
        assertEquals("Demo      ", FormatUtils.fitLabel("Demo", 10));
        assertEquals("VeryLongA…", FormatUtils.fitLabel("VeryLongAppName", 10));
    }

    @Test
    public void thresholdColor_mapsNothingPalette() {
        assertEquals(NothingGraphics.COLOR_WHITE, NothingGraphics.thresholdColor(40, 75, 90));
        assertEquals(NothingGraphics.COLOR_AMBER, NothingGraphics.thresholdColor(80, 75, 90));
        assertEquals(NothingGraphics.COLOR_NOTHING_RED, NothingGraphics.thresholdColor(92, 75, 90));
    }
}
