package com.arkam.companion;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class GuideActivity extends Screen {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        bar("Setup guide");
        add(text("Set up your Pebble", 27, BOLD, ink), 18);
        step(1, "Pair your watch", "Connect your Pebble to this phone in the official Pebble app.", "Open Pebble", () -> {
            Intent intent = getPackageManager().getLaunchIntentForPackage(WatchService.PEBBLE_PACKAGE);
            if (intent != null) launch(intent);
            else open("https://play.google.com/store/apps/details?id=" + WatchService.PEBBLE_PACKAGE);
        });
        step(2, "Install or update your apps", "Get the latest Ark-am watch apps. Older versions still look for the separate Android companions.", "Browse Pebble apps", () -> open(STORE));
        step(3, "Choose what to enable", "Turn on the watch apps you installed. Open each one here to choose its permissions, then try it on your watch.", "Choose watch apps", () -> launch(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)));
        paragraph("Once your updated watch apps work, you can uninstall the old Android companions.");
    }

    private void step(int n, String name, String summary, String link, Runnable run) {
        LinearLayout block = row();
        block.setGravity(Gravity.TOP);
        block.setBackground(round(surface, 19));
        pad(block, 16, 16, 16, 5);
        TextView number = text(Integer.toString(n), 16, BOLD, accent);
        number.setBackground(round(tint, 17));
        number.setGravity(Gravity.CENTER);
        block.addView(number, dp(34), dp(34));
        gap(block, 13);
        LinearLayout details = column();
        add(details, text(name, 17, MEDIUM, ink), 5);
        add(details, text(summary, 14.5f, NORMAL, muted), 6);
        LinearLayout button = row();
        button.setMinimumHeight(dp(48));
        button.addView(text(link, 15, MEDIUM, accent));
        gap(button, 6);
        button.addView(icon(n == 3 ? R.drawable.forward : R.drawable.outside, accent, 18, 0));
        add(details, button, 0);
        grow(block, details);
        tap(block, 19, run);
        add(block, n == 1 ? 20 : 12);
    }
}
