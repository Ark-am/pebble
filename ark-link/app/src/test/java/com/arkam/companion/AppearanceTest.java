package com.arkam.companion;

import android.content.res.Configuration;
import org.junit.Test;
import static org.junit.Assert.*;

public class AppearanceTest {
    private static final int DAY = Configuration.UI_MODE_NIGHT_NO | Configuration.UI_MODE_TYPE_NORMAL;
    private static final int NIGHT = Configuration.UI_MODE_NIGHT_YES | Configuration.UI_MODE_TYPE_NORMAL;

    @Test public void missingOrUnexpectedPreferencesFollowSystem() {
        assertEquals(Appearance.SYSTEM, Appearance.from(null));
        assertEquals(Appearance.SYSTEM, Appearance.from("invalid"));
    }
    @Test public void storedPreferencesRoundTrip() {
        for (Appearance option : Appearance.values()) assertEquals(option, Appearance.from(option.name()));
    }
    @Test public void systemHonorsNightFlagRegardlessOfDeviceType() {
        assertFalse(Appearance.SYSTEM.isDark(DAY));
        assertFalse(Appearance.SYSTEM.isDark(Configuration.UI_MODE_NIGHT_UNDEFINED));
        assertTrue(Appearance.SYSTEM.isDark(NIGHT));
        assertTrue(Appearance.SYSTEM.isDark(Configuration.UI_MODE_NIGHT_YES | Configuration.UI_MODE_TYPE_CAR));
    }
    @Test public void explicitThemeWinsOverSystemMode() {
        for (int mode : new int[]{DAY, NIGHT}) {
            assertFalse(Appearance.LIGHT.isDark(mode));
            assertTrue(Appearance.DARK.isDark(mode));
        }
    }
}
