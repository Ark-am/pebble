package com.arkam.companion;

import android.content.Context;
import android.content.res.Configuration;

/** This preference is entirely local to Ark-Link, independent of each watch's theme. */
enum Appearance {
    SYSTEM("System"), LIGHT("Light"), DARK("Dark");

    final String label;
    Appearance(String label) { this.label = label; }

    static Appearance from(String name) {
        for (Appearance item : values()) if (item.name().equals(name)) return item;
        return SYSTEM;
    }

    static Appearance read(Context context) {
        return from(context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
                .getString("mode", null));
    }

    void save(Context context) {
        context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
                .edit().putString("mode", name()).apply();
    }

    boolean isDark(int uiMode) {
        return this == DARK || (this == SYSTEM &&
                (uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES);
    }
}
