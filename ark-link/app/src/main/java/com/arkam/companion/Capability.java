package com.arkam.companion;

import android.Manifest;

public enum Capability {
    CALLS(Manifest.permission.CALL_PHONE),
    CONTACTS(Manifest.permission.READ_CONTACTS),
    // WatchApp.supports only offers this on Android 9 or newer.
    @android.annotation.SuppressLint("InlinedApi")
    END_CALLS(Manifest.permission.ANSWER_PHONE_CALLS),
    LINK(null),
    SOUND(null);

    final String permission;
    Capability(String permission) { this.permission = permission; }
}
