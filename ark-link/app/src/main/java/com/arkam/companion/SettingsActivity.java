package com.arkam.companion;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.TextView;
import android.provider.Settings;
import android.widget.LinearLayout;

import com.arkam.companion.dialer.RecentCalls;

public final class SettingsActivity extends Screen {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        drawSettings(false);
    }

    private void drawSettings(boolean changed) {
        bar("Settings");
        heading("Appearance");
        LinearLayout options = row();
        Appearance current = Appearance.read(this);
        for (Appearance mode : Appearance.values()) {
            if (options.getChildCount() != 0) gap(options, 10);
            boolean selected = mode == current;
            LinearLayout option = column();
            pad(option, 9, 9, 9, 10);
            GradientDrawable border = round(selected ? tint : surface, 16);
            if (selected) border.setStroke(dp(2), accent);
            option.setBackground(border);
            option.setSelected(selected);
            option.addView(new ThemePreview(this, mode), LinearLayout.LayoutParams.MATCH_PARENT, dp(64));
            TextView label = text(mode.label, 15, MEDIUM, selected ? accent : ink);
            label.setGravity(Gravity.CENTER);
            add(option, label, 8);
            grow(options, option);
            tap(option, 16, () -> chooseTheme(mode, option, () -> drawSettings(true)));
            if (changed && selected) Motion.appear(label, dp(4), 0);
        }
        add(options, 14);

        heading("Permissions and data");
        paragraph("Turning off a watch app clears its access here. Android permissions apply to Ark-Link as a whole.");
        LinearLayout privacy = panel();
        add(privacy, action(R.drawable.settings, "Android app settings", true, () ->
            launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())))), 0);
        rule(privacy);
        if (Access.enabled(this, WatchApp.RINGER)
                || Access.granted(this, WatchApp.RINGER, Capability.SOUND)) {
            add(privacy, action(R.drawable.bell, "Do Not Disturb access", true, () ->
                    launch(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))), 0);
            rule(privacy);
        }
        add(privacy, action(R.drawable.trash, "Clear recent watch calls", false, () ->
            dialog().setTitle("Clear recent watch calls?")
                .setMessage("This removes all the numbers and times saved by Phone Dialer on this phone. Your Android call history stays unchanged.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear", (d,w) -> { RecentCalls.clear(this); note("Recent watch calls cleared."); })
                .show()), 0);
        rule(privacy);
        add(privacy, action(R.drawable.lock, "Privacy policy", false, () -> launch(new Intent(this, PrivacyActivity.class))), 0);
        add(privacy, 15);
        heading("Help");
        LinearLayout help = panel();
        add(help, action(R.drawable.book, "Setup guide", false, () -> launch(new Intent(this, GuideActivity.class))), 0);
        rule(help);
        add(help, action(R.drawable.watch_icon, "Pebble apps by Ark-am", true, () -> open("https://ark-am.com/projects/pebble-apps")), 0);
        rule(help);
        add(help, action(R.drawable.email, "Contact support", true, () ->
            launch(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:contact@ark-am.com?subject=Ark-Link")))), 0);
        add(help, 13);
        add(text(getString(R.string.app_name) + "  " + BuildConfig.VERSION_NAME + "   ·   Ark-am LLC", 14, MEDIUM, muted), 26);
    }
}
