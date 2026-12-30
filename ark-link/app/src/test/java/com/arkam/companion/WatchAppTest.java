package com.arkam.companion;

import org.junit.Test;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import static com.arkam.companion.Capability.*;
import static com.arkam.companion.WatchApp.*;
import static org.junit.Assert.*;

public class WatchAppTest {
    @Test public void routingRequiresAKnownId() {
        for (WatchApp app : WatchApp.values()) assertSame(app, WatchApp.from(app.uuid));
        assertNull(WatchApp.from(new UUID(0, 0)));
        assertNull(WatchApp.from(null));
    }

    @Test public void noEnableOrConsentKeyIsShared() {
        Set<String> keys = new HashSet<>();
        for (WatchApp app : WatchApp.values()) {
            assertTrue(keys.add(app.key(null)));
            for (Capability cap : app.capabilities) assertTrue(keys.add(app.key(cap)));
        }
    }

    @Test public void ringerUsesOnlyPolicyAccess() {
        assertEquals(java.util.Collections.singleton(SOUND), RINGER.capabilities);
        assertEquals(SOUND, RINGER.required);
        assertFalse(DIALER.supports(SOUND, 36));
        assertFalse(VOICE.supports(SOUND, 36));
    }

    @Test public void voiceWorksWithoutPhonePermissions() {
        assertNull(VOICE.required);
        assertFalse(VOICE.supports(END_CALLS, 36));
        assertTrue(VOICE.supports(CALLS, 36));
        assertTrue(VOICE.supports(CONTACTS, 36));
        assertEquals(CALLS, DIALER.required);
    }

    @Test public void showOnlySupportedAssociationOptions() {
        assertFalse(DIALER.supports(END_CALLS, 27));
        assertTrue(DIALER.supports(END_CALLS, 28));
        assertFalse(DIALER.supports(LINK, 30));
        assertTrue(DIALER.supports(LINK, 31));
        assertFalse(VOICE.supports(LINK, 28));
        assertTrue(VOICE.supports(LINK, 29));
    }

    @Test public void onlyDialerRequestsTheCallProfile() {
        assertTrue(DIALER.needsCallProfile());
        assertFalse(VOICE.needsCallProfile());
        assertFalse(RINGER.needsCallProfile());
    }

    @Test public void bothLinkScreensCanScanWithoutNearbyPermissionOrUsePairedDevices() {
        for (int sdk : new int[]{24, 29, 30, 31, 33, 36}) {
            assertFalse(DIALER.usesPairedPicker(sdk, false));
            assertEquals(sdk >= 31, DIALER.usesPairedPicker(sdk, true));
            assertFalse(VOICE.usesPairedPicker(sdk, false));
            assertEquals(sdk >= 31, VOICE.usesPairedPicker(sdk, true));
            assertFalse(RINGER.usesPairedPicker(sdk, true));
        }
    }
}
