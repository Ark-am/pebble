package com.arkam.companion;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.StateListAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.view.ViewAnimationUtils;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.PathInterpolator;

/** Short movements that follow input. No looping animations or timers that delay a tap. */
final class Motion {
    static final PathInterpolator SETTLE = new PathInterpolator(.2f, 0f, .12f, 1f);
    private Motion() {}

    static boolean enabled(Context context) {
        if (Build.VERSION.SDK_INT >= 26) return ValueAnimator.areAnimatorsEnabled();
        return Settings.Global.getFloat(context.getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
    }

    static void press(View target) {
        if (!enabled(target.getContext())) return;
        StateListAnimator states = new StateListAnimator();
        states.addState(new int[]{android.R.attr.state_pressed}, scale(.978f, 85));
        states.addState(new int[]{}, scale(1f, 165));
        target.setStateListAnimator(states);
    }

    private static ObjectAnimator scale(float end, long duration) {
        ObjectAnimator anim = ObjectAnimator.ofPropertyValuesHolder((Object) null,
                PropertyValuesHolder.ofFloat(View.SCALE_X, end),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, end));
        anim.setInterpolator(SETTLE);
        return anim.setDuration(duration);
    }

    static void appear(View view, float offset, int delay) {
        if (!enabled(view.getContext())) return;
        view.setAlpha(0f);
        view.setTranslationY(offset);
        view.animate().alpha(1f).translationY(0f).setDuration(290).setStartDelay(delay)
                .setInterpolator(SETTLE).start();
    }

    /** Reveal the new, live view tree over the old one. The page is interactive throughout. */
    static void changeTheme(ViewGroup stage, View oldPage, View newPage, int x, int y, boolean changeColors) {
        int scrollY = oldPage.getScrollY();
        oldPage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        newPage.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                newPage.getViewTreeObserver().removeOnPreDrawListener(this);
                newPage.scrollTo(0, scrollY);
                if (newPage.getParent() != stage || !enabled(stage.getContext()) || !changeColors) {
                    stage.removeView(oldPage);
                    return true;
                }
                float radius = (float) Math.hypot(Math.max(x, newPage.getWidth() - x),
                        Math.max(y, newPage.getHeight() - y));
                Animator reveal = ViewAnimationUtils.createCircularReveal(newPage, x, y, 0, radius);
                reveal.setDuration(365);
                reveal.setInterpolator(SETTLE);
                reveal.addListener(new AnimatorListenerAdapter() {
                    @Override public void onAnimationEnd(Animator animation) {
                        stage.removeView(oldPage);
                    }
                });
                reveal.start();
                return true;
            }
        });
    }
}
