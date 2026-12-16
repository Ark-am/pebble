package com.arkam.companion;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.WindowInsetsController;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

abstract class Screen extends Activity {
    static final String STORE = "https://apps.repebble.com/apps/dev/ark-am_4f730a52c778b612530490bf";
    static final int BLUE = 0xff2948ce, NIGHT_BLUE = 0xff213986, LIME = 0xffd1f489;
    static final int NORMAL = 0, MEDIUM = 1, BOLD = 2;
    boolean dark;
    int paper, ink, muted, accent, surface, divider, tint, green;
    LinearLayout body;
    ScrollView scroll;
    private FrameLayout stage;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        stage = new FrameLayout(this);
        stage.setFitsSystemWindows(true);
        applyPalette();
        newPage();
        setContentView(stage);
    }

    private boolean night() {
        return Appearance.read(this).isDark(getResources().getConfiguration().uiMode);
    }

    @Override protected void onStart() {
        super.onStart();
        // Refresh the home screen before returning from Settings.
        if (night() != dark) {
            applyPalette();
            scroll.setBackgroundColor(paper);
        }
        NavigationMotion.prepare(this);
    }

    @SuppressWarnings("deprecation")
    private void applyPalette() {
        dark = night();
        setTheme(dark ? R.style.AppDark : R.style.AppLight);
        paper = getColor(dark ? R.color.paper_dark : R.color.paper_light);
        ink = dark ? 0xfff3f4fc : 0xff141b32;
        muted = dark ? 0xffb3bbce : 0xff58647a;
        accent = getColor(dark ? R.color.accent_dark : R.color.accent_light);
        surface = dark ? 0xff1e222e : Color.WHITE;
        divider = dark ? 0xff343a48 : 0xffe4e7ef;
        tint = dark ? 0xff283559 : 0xffeaf0ff;
        green = dark ? 0xff89e5be : 0xff0a7053;
        getWindow().setBackgroundDrawable(new ColorDrawable(paper));
        if (Build.VERSION.SDK_INT < 35) {
            getWindow().setStatusBarColor(paper);
            getWindow().setNavigationBarColor(Build.VERSION.SDK_INT < 27 ? Color.BLACK : paper);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            int flags = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getDecorView(); // Install the decor before requesting the controller.
            WindowInsetsController bars = getWindow().getInsetsController();
            if (bars != null) bars.setSystemBarsAppearance(dark ? 0 : flags, flags);
        } else {
            int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 27) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            getWindow().getDecorView().setSystemUiVisibility(dark ? 0 : flags);
        }
    }

    private void newPage() {
        scroll = new ScrollView(this);
        scroll.setId(R.id.page_scroll);
        scroll.setBackgroundColor(paper);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(true);
        scroll.setVerticalScrollBarEnabled(false);
        body = column();
        int inset = Math.max(20, (getResources().getConfiguration().screenWidthDp - 560) / 2);
        pad(body, inset, 6, inset, 28);
        scroll.addView(body, MATCH_PARENT, WRAP_CONTENT);
        stage.addView(scroll, MATCH_PARENT, MATCH_PARENT);
    }

    void chooseTheme(Appearance choice, View preview, Runnable drawSettings) {
        if (choice == Appearance.read(this)) return;
        int[] point = new int[2], origin = new int[2];
        preview.getLocationInWindow(point);
        scroll.getLocationInWindow(origin);
        int x = point[0] - origin[0] + preview.getWidth() / 2;
        int y = point[1] - origin[1] + preview.getHeight() / 2;
        boolean previous = dark;
        ScrollView prior = scroll;
        prior.setId(View.NO_ID);
        choice.save(this);
        applyPalette();
        NavigationMotion.prepare(this);
        newPage();
        drawSettings.run();
        Motion.changeTheme(stage, prior, scroll, x, y, previous != dark);
    }

    AlertDialog.Builder dialog() {
        return new AlertDialog.Builder(this, dark ? android.R.style.Theme_Material_Dialog_Alert
                : android.R.style.Theme_Material_Light_Dialog_Alert);
    }

    int dp(int v) { return Math.round(getResources().getDisplayMetrics().density * v); }
    void pad(View view, int l, int t, int r, int b) { view.setPadding(dp(l),dp(t),dp(r),dp(b)); }
    LinearLayout row() {
        LinearLayout result = new LinearLayout(this);
        result.setGravity(Gravity.CENTER_VERTICAL);
        return result;
    }
    LinearLayout column() {
        LinearLayout result = new LinearLayout(this);
        result.setOrientation(LinearLayout.VERTICAL);
        return result;
    }
    void add(LinearLayout parent, View v, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.topMargin = dp(top);
        parent.addView(v, params);
    }
    void add(View v, int top) { add(body, v, top); }
    void grow(LinearLayout row, View child) {
        row.addView(child, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
    }
    void gap(LinearLayout row, int size) { row.addView(new View(this), dp(size), 1); }

    TextView text(String copy, float size, int weight, int color) {
        TextView v = new TextView(this);
        v.setText(copy);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setTypeface(Typeface.create(weight == MEDIUM ? "sans-serif-medium" : "sans-serif",
                weight == BOLD ? Typeface.BOLD : Typeface.NORMAL));
        v.setIncludeFontPadding(false);
        v.setLineSpacing(dp(size < 17 ? 3 : 1), 1);
        if (size > 17) v.setLetterSpacing(-.027f);
        return v;
    }

    GradientDrawable round(int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }

    void tap(View view, int radius, Runnable action) {
        view.setForeground(new RippleDrawable(ColorStateList.valueOf(dark ? 0x23ffffff : 0x1c2446aa),
                null, round(Color.WHITE, radius)));
        if (!(view instanceof AppSwitch)) Motion.press(view);
        view.setFocusable(true);
        view.setOnClickListener(v -> action.run());
    }

    ImageView icon(int id, int color, int size, int padding) {
        ImageView image = new ImageView(this);
        image.setImageResource(id);
        image.setColorFilter(color);
        pad(image, padding, padding, padding, padding);
        image.setLayoutParams(new LinearLayout.LayoutParams(dp(size),dp(size)));
        return image;
    }

    ImageView tile(WatchApp app, int size) {
        int color = accent, bg = tint;
        if (app == WatchApp.RINGER) {
            color = dark ? 0xffffc38f : 0xffae490e;
            bg = dark ? 0xff4b3026 : 0xffffead8;
        } else if (app == WatchApp.VOICE) {
            color = dark ? 0xff92e6d0 : 0xff07755d;
            bg = dark ? 0xff193f3c : 0xffd5f5ea;
        }
        ImageView image = icon(app.icon, color, size, size / 4 - 1);
        image.setBackground(round(bg, size / 3));
        return image;
    }

    void bar(String title) {
        LinearLayout bar = row();
        ImageView back = icon(R.drawable.back, ink, 48, 11);
        back.setContentDescription("Back");
        tap(back, 24, this::finish);
        bar.addView(back);
        gap(bar, 6);
        grow(bar, text(title, 19, MEDIUM, ink));
        add(bar, 0);
        ((LinearLayout.LayoutParams) bar.getLayoutParams()).leftMargin = -dp(11);
    }

    void heading(String copy) { add(text(copy, 20, BOLD, ink), 26); }

    void paragraph(String copy) {
        TextView v = text(copy, 15, NORMAL, muted);
        v.setLineSpacing(dp(5),1);
        add(v, 9);
    }

    LinearLayout panel() {
        LinearLayout box = column();
        box.setBackground(round(surface, 20));
        box.setClipToOutline(true);
        return box;
    }

    void rule(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(divider);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH_PARENT, dp(1));
        params.setMargins(dp(18), 0, dp(18), 0);
        parent.addView(line, params);
    }

    LinearLayout action(int id, String copy, boolean external, Runnable run) {
        LinearLayout line = row();
        pad(line, 16, 14, 16, 14);
        line.setMinimumHeight(dp(58));
        line.addView(icon(id, muted, 22, 0));
        gap(line, 13);
        grow(line, text(copy, 16, MEDIUM, ink));
        line.addView(icon(external ? R.drawable.outside : R.drawable.next_row, muted, 20, 0));
        tap(line, 14, run);
        return line;
    }

    void open(String url) { launch(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
    void launch(Intent intent) {
        try {
            startActivity(intent);
            if (intent.getComponent() != null && getPackageName().equals(intent.getComponent().getPackageName())) {
                if ((intent.getFlags() & Intent.FLAG_ACTIVITY_CLEAR_TOP) != 0) NavigationMotion.closed(this);
                else NavigationMotion.opened(this);
            }
        }
        catch (ActivityNotFoundException | SecurityException unavailable) {
            note("No app is available to open this on your phone.");
        }
    }
    void note(String message) { Toast.makeText(this, message, Toast.LENGTH_LONG).show(); }

    @Override public void finish() {
        super.finish();
        if (!(this instanceof MainActivity)) NavigationMotion.closed(this);
    }
}
