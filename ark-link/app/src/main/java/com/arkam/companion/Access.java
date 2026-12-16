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
        if (capability == Capability.LINK) return linked(context, app);
        return context.checkSelfPermission(capability.permission) == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressWarnings("deprecation")
    private static boolean linked(Context context, WatchApp app) {
        if (Build.VERSION.SDK_INT < 29) return false;
        try {
            CompanionDeviceManager manager = context.getSystemService(CompanionDeviceManager.class);
            if (manager == null) return false;
            boolean controls = app.needsCallProfile();
            if (controls) {
                if (Build.VERSION.SDK_INT < 31) return false;
                // A wearable profile can grant access through Telecom's app-op.
                TelecomManager telecom = context.getSystemService(TelecomManager.class);
                if (telecom == null || !telecom.hasManageOngoingCallsPermission()) return false;
            }
            if (Build.VERSION.SDK_INT >= 33) {
                for (android.companion.AssociationInfo info : manager.getMyAssociations()) {
                    if (!controls || AssociationRequest.DEVICE_PROFILE_WATCH.equals(info.getDeviceProfile())) {
                        return true;
                    }
                }
                return false;
            }
            return !manager.getAssociations().isEmpty();
        } catch (SecurityException | UnsupportedOperationException unavailable) {
            return false;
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
