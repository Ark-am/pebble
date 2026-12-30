package com.arkam.companion;

import org.junit.Test;
import static android.companion.CompanionDeviceManager.*;
import static org.junit.Assert.*;

public class LinkFailureTest {
    @Test public void olderAndroidTimeoutCallbackIsExplainedEvenWithAGenericResult() {
        String reason = LinkFailure.message(LinkFailure.UNKNOWN, "discovery_timeout", false, 33);
        assertTrue(reason.contains("in time"));
        assertFalse(reason.contains("discovery_timeout"));
        assertEquals(reason, LinkFailure.message(RESULT_CANCELED, "discovery_timeout", false, 33));
    }

    @Test public void timeoutPointsToTheOtherWayToLinkOnlyIfAvailable() {
        assertTrue(LinkFailure.message(RESULT_DISCOVERY_TIMEOUT, null, true, 34).contains("Find watch"));
        assertTrue(LinkFailure.message(RESULT_DISCOVERY_TIMEOUT, null, false, 34).contains("Paired devices"));
        assertFalse(LinkFailure.message(RESULT_DISCOVERY_TIMEOUT, null, false, 30).contains("Paired devices"));
    }

    @Test public void rejectionIsDifferentFromAnInterruptedOrBlockedRequest() {
        assertTrue(LinkFailure.message(RESULT_USER_REJECTED, null, true, 36).contains("declined"));
        assertTrue(LinkFailure.message(RESULT_CANCELED, null, true, 36).contains("canceled"));
        assertTrue(LinkFailure.message(RESULT_SECURITY_ERROR, null, true, 36).contains("permission"));
    }

    @Test public void callbackIncludesAndroidsReasonWithoutDeviceAddresses() {
        String message = LinkFailure.message(RESULT_INTERNAL_ERROR, "Adapter busy for AA:BB:CC:DD:EE:FF", true, 35);
        assertTrue(message.contains("Adapter busy"));
        assertFalse(message.contains("AA:BB:CC:DD:EE:FF"));
    }
}
