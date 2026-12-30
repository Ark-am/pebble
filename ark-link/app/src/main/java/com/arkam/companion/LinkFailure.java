package com.arkam.companion;

import static android.companion.CompanionDeviceManager.*;

final class LinkFailure {
    private LinkFailure() {}

    static final int UNKNOWN = -2;
    static final String NEARBY = "Nearby devices access is off. Allow it in Android Settings or tap Link and choose Find watch.";

    static String message(int result, CharSequence detail, boolean paired, int sdk) {
        String retry = paired ? "Reconnect in Pebble or tap Link and choose Find watch."
                : "Check Bluetooth and Location, then make your watch discoverable."
                + (sdk >= 31 ? " Already paired? Tap Link and choose Paired devices." : "");
        String timeout = "Android couldn’t find the watch in time. " + retry;
        String declined = "Watch link declined. Tap Link to try again.";
        // Older Android versions report the reason as text, sometimes with RESULT_CANCELED.
        if (result == UNKNOWN || result == RESULT_CANCELED) {
            String reason = String.valueOf(detail);
            if ("discovery_timeout".equals(reason)) return timeout;
            if ("user_rejected".equals(reason)) return declined;
        }
        String message;
        switch (result) {
            case RESULT_USER_REJECTED: return declined;
            case RESULT_CANCELED: return "Watch linking was canceled. Tap Link to try again.";
            case RESULT_DISCOVERY_TIMEOUT: return timeout;
            case RESULT_SECURITY_ERROR: return securityError(detail);
            case RESULT_INTERNAL_ERROR:
                message = "Android’s companion service failed. " + retry;
                break;
            default:
                message = "Android couldn’t link the watch. " + retry;
        }
        return withDetail(message, detail);
    }

    static String securityError(CharSequence detail) {
        return withDetail("Android blocked the watch link. Check Ark-Link’s permissions in Settings.", detail);
    }

    private static String withDetail(String message, CharSequence detail) {
        if (detail == null || detail.toString().trim().isEmpty()) return message;
        String reason = detail.toString().trim().replaceAll("(?i)(?:[0-9a-f]{2}:){5}[0-9a-f]{2}", "[device]");
        return message + "\nAndroid reported “" + reason + "”";
    }
}
