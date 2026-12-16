package com.arkam.companion;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;

import java.util.function.Consumer;

/** The checked value changes immediately. Only its visual position interpolates. */
@android.annotation.SuppressLint("ViewConstructor") // Programmatic only, never inflated from XML.
final class AppSwitch extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArgbEvaluator colors = new ArgbEvaluator();
    private final int offColor, onColor;
    private final float unit;
    private float position;
    private boolean checked;
    private ValueAnimator slide;

    AppSwitch(Screen screen, String label, boolean on, Consumer<Boolean> action) {
        super(screen);
        unit = getResources().getDisplayMetrics().density;
        onColor = screen.dark ? 0xff8ba8ff : Screen.BLUE;
        offColor = screen.dark ? 0xff555e73 : 0xffc9d0df;
        checked = on;
        position = on ? 1 : 0;
        setContentDescription(label);
        setLayoutParams(new LinearLayout.LayoutParams(screen.dp(50), screen.dp(52)));
        screen.tap(this, 24, () -> {
            setChecked(!checked);
            action.accept(checked);
        });
    }

    private void setChecked(boolean value) {
        if (value == checked) return;
        checked = value;
        if (slide != null) slide.cancel();
        float end = value ? 1 : 0;
        if (!Motion.enabled(getContext()) || !isLaidOut()) {
            position = end;
            invalidate();
            return;
        }
        slide = ValueAnimator.ofFloat(position, end);
        slide.setDuration(205);
        slide.setInterpolator(Motion.SETTLE);
        slide.addUpdateListener(animation -> {
            position = (float) animation.getAnimatedValue();
            invalidate();
        });
        slide.start();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.save();
        canvas.translate(getWidth() / 2f, getHeight() / 2f);
        canvas.scale(getLayoutDirection() == LAYOUT_DIRECTION_RTL ? -unit : unit, unit);
        paint.setColor((int) colors.evaluate(position, offColor, onColor));
        canvas.drawRoundRect(-23, -14, 23, 14, 14, 14, paint);
        float center = -9 + 18 * position;
        float radiusX = 11 + 9 * position * (1 - position);
        paint.setColor(Color.WHITE);
        canvas.drawRoundRect(center - radiusX, -11, center + radiusX, 11, 11, 11, paint);
        canvas.restore();
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Switch");
        info.setCheckable(true);
        info.setChecked(checked);
    }

    @Override protected void onDetachedFromWindow() {
        if (slide != null) slide.end();
        super.onDetachedFromWindow();
    }
}
