package com.arkam.companion;

import android.app.NotificationManager;
import android.companion.AssociationRequest;
import android.companion.CompanionDeviceManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.telecom.TelecomManager;

/** Android grants belong to the package. A grant alone never opts in another watch app. */
public final class Access {
    private Access() {}

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("watch_access", Context.MODE_PRIVATE);
    }

    public static boolean enabled(Context context, WatchApp app) {
        return prefs(context).getBoolean(app.key(null), false);
    }

    public static boolean allowed(Context context, WatchApp app, Capability capability) {
        return app.supports(capability, Build.VERSION.SDK_INT)
                && enabled(context, app)
                && prefs(context).getBoolean(app.key(capability), false)
                && granted(context, app, capability);
    }

    static boolean granted(Context context, WatchApp app, Capability capability) {
        if (!app.supports(capability, Build.VERSION.SDK_INT)) return false;
        if (capability == Capability.SOUND) {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            return manager != null && manager.isNotificationPolicyAccessGranted();
        }
        if (capability == Capability.LINK) return linkProblem(context, app) == null;
        return context.checkSelfPermission(capability.permission) == PackageManager.PERMISSION_GRANTED;
    }

    /** Null only when Android has granted everything this particular link needs. */
    @SuppressWarnings("deprecation")
    static String linkProblem(Context context, WatchApp app) {
        String unavailable = "Android watch linking is unavailable on this phone.";
        if (Build.VERSION.SDK_INT < 29 || !app.supports(Capability.LINK, Build.VERSION.SDK_INT)) return unavailable;
        try {
            CompanionDeviceManager manager = context.getSystemService(CompanionDeviceManager.class);
            if (manager == null) return unavailable;
            String missing = "Android hasn’t saved the watch link. Tap Link to try again.";
            if (Build.VERSION.SDK_INT >= 33) {
                java.util.List<android.companion.AssociationInfo> links = manager.getMyAssociations();
                if (links.isEmpty()) return missing;
                if (app.needsCallProfile() && links.stream().noneMatch(info ->
                        AssociationRequest.DEVICE_PROFILE_WATCH.equals(info.getDeviceProfile()))) {
                    return "The watch is linked without call controls. Tap Link and approve the Android watch profile.";
                }
            } else if (manager.getAssociations().isEmpty()) return missing;
            if (app.needsCallProfile()) {
                if (Build.VERSION.SDK_INT < 31) return unavailable;
                // A wearable profile can grant access through Telecom's app-op.
                TelecomManager telecom = context.getSystemService(TelecomManager.class);
                if (telecom == null) return "This phone doesn’t support Android call controls.";
                if (!telecom.hasManageOngoingCallsPermission()) {
                    return "The watch is linked, but Android hasn’t allowed Ark-Link to manage ongoing calls. Tap Link and check the watch profile.";
                }
            }
            return null;
        } catch (SecurityException denied) {
            return "Android blocked access to the watch link. Check Ark-Link’s permissions in Settings.";
        } catch (UnsupportedOperationException unsupported) {
            return unavailable;
        }
    }

    static void select(Context context, WatchApp app, boolean enabled) {
        SharedPreferences.Editor edit = prefs(context).edit().putBoolean(app.key(null), enabled);
        if (!enabled) {
            for (Capability capability : app.capabilities) edit.remove(app.key(capability));
        }
        edit.apply();
    }

    static void consent(Context context, WatchApp app, Capability capability, boolean on) {
        if (!enabled(context, app) || !app.supports(capability, Build.VERSION.SDK_INT)) return;
        prefs(context).edit().putBoolean(app.key(capability), on && granted(context, app, capability)).apply();
    }
}
