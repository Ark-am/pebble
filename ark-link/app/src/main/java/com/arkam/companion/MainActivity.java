package com.arkam.companion;

import android.content.Intent;
import android.graphics.Color;
import android.view.Gravity;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class MainActivity extends Screen {
    private TextView countLabel;
    private boolean intro;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        intro = saved == null;
    }

    @Override protected void onResume() {
        super.onResume();
        WatchService.selectPebble(this);
        render();
    }

    private void render() {
        body.removeAllViews();
        LinearLayout bar = row();
        bar.addView(icon(R.drawable.ark, accent, 29, 0));
        gap(bar, 9);
        grow(bar, text(getString(R.string.app_name), 21, BOLD, ink));
        ImageView settings = icon(R.drawable.settings, ink, 48, 11);
        settings.setContentDescription("Settings");
        tap(settings, 24, () -> launch(new Intent(this, SettingsActivity.class)));
        bar.addView(settings);
        add(bar, 2);
        ((LinearLayout.LayoutParams) bar.getLayoutParams()).rightMargin = -dp(9);
        add(hero(), 15);

        LinearLayout heading = row();
        grow(heading, text("Watch apps", 21, BOLD, ink));
        countLabel = text("", 14, MEDIUM, muted);
        updateCount();
        heading.addView(countLabel);
        add(heading, 27);
        for (WatchApp app : WatchApp.values()) add(appRow(app), 12);
        LinearLayout store = row();
        store.setGravity(Gravity.CENTER);
        store.setMinimumHeight(dp(52));
        store.addView(icon(R.drawable.store, accent, 20, 0));
        gap(store, 9);
        store.addView(text("Browse Pebble apps", 15, MEDIUM, accent));
        gap(store, 5);
        store.addView(icon(R.drawable.outside, accent, 17, 0));
        tap(store, 16, () -> open(STORE));
        add(store, 15);
        if (intro) {
            for (int i = 1; i < body.getChildCount(); i++) {
                Motion.appear(body.getChildAt(i), dp(12), Math.min(120, 24 * (i - 1)));
            }
            intro = false;
        }
    }

    private void updateCount() {
        int count = 0;
        for (WatchApp app : WatchApp.values()) if (Access.enabled(this, app)) count++;
        countLabel.setText(getString(R.string.enabled_count, count, WatchApp.values().length));
    }

    private FrameLayout hero() {
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(round(dark ? NIGHT_BLUE : BLUE, 24));
        frame.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_LTR);
        frame.setClipToOutline(true);
        int w = Math.min(560, getResources().getConfiguration().screenWidthDp - 40);
        boolean compact = getResources().getConfiguration().fontScale > 1.25f || w < 310;
        int pic = compact ? 0 : Math.min(160, Math.round(w * .39f));
        ImageView image = new ImageView(this);
        image.setImageResource(R.drawable.watch);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams art = new FrameLayout.LayoutParams(dp(pic),dp(Math.round(pic*1.375f)),
                Gravity.END | Gravity.CENTER_VERTICAL);
        art.setMarginEnd(dp(5));
        if (!compact) {
            frame.addView(image, art);
            if (intro && Motion.enabled(this)) {
                image.setRotation(-8f);
                image.setTranslationY(-dp(10));
                image.animate().rotation(0f).translationY(0f).setDuration(490)
                        .setStartDelay(45).setInterpolator(Motion.SETTLE).start();
            }
        }

        LinearLayout copy = column();
        pad(copy, 21, 23, compact ? 21 : pic + 8, 11);
        add(copy, text("Your Pebble", 26, BOLD, Color.WHITE), 0);
        add(copy, text("Choose the apps you’ve installed on your watch.", 15, NORMAL, 0xffe7ecff), 8);
        LinearLayout guide = row();
        guide.setMinimumHeight(dp(48));
        grow(guide, text("Setup guide", 15, MEDIUM, LIME));
        gap(guide, 6);
        guide.addView(icon(R.drawable.forward, LIME, 19, 0));
        add(copy, guide, 8);
        guide.getLayoutParams().width = ViewGroup.LayoutParams.WRAP_CONTENT;
        frame.addView(copy, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tap(frame, 24, () -> launch(new Intent(this, GuideActivity.class)));
        return frame;
    }

    private LinearLayout appRow(WatchApp app) {
        boolean on = Access.enabled(this, app);
        LinearLayout line = row();
        line.setBackground(round(surface, 20));
        pad(line, 15, 14, 13, 14);
        line.setMinimumHeight(dp(90));
        line.addView(tile(app, 48));
        gap(line, 13);
        LinearLayout labels = column();
        add(labels, text(app.title, 16.5f, MEDIUM, ink), 0);
        LinearLayout status = row();
        updateStatus(status, app, on);
        add(labels, status, 5);
        grow(line, labels);
        gap(line, 4);
        Runnable open = () -> launch(new Intent(this, AppActivity.class).putExtra("app", app.name()));
        tap(line, 20, open);
        line.addView(new AppSwitch(this, "Enable " + app.title, on, enabled -> {
            Access.select(this, app, enabled);
            updateCount();
            updateStatus(status, app, enabled);
            if (enabled) open.run();
            else Motion.appear(status, dp(4), 0);
        }));
        return line;
    }

    private void updateStatus(LinearLayout status, WatchApp app, boolean on) {
        status.removeAllViews();
        boolean needsAccess = on && app.required != null && !Access.allowed(this, app, app.required);
        String caption = !on ? app.subtitle : needsAccess ? "Finish setup" : "Manage access";
        int color = needsAccess ? (dark ? 0xffffcb95 : 0xff9b4e0c) : on ? accent : muted;
        status.addView(text(caption, 13.5f, on ? MEDIUM : NORMAL, color));
        if (on) status.addView(icon(R.drawable.next_row, color, 16, 1));
    }
}
