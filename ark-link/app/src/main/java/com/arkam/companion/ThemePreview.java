package com.arkam.companion;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.view.View;

/** A small rendering of the home page. System shows the same layout in both palettes. */
@android.annotation.SuppressLint("ViewConstructor") // Programmatic only, never inflated from XML.
final class ThemePreview extends View {
    private final Appearance mode;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable watch;

    ThemePreview(Screen context, Appearance mode) {
        super(context);
        this.mode = mode;
        watch = context.getDrawable(R.drawable.watch);
        setBackground(context.round(0xffffffff, 9));
        setClipToOutline(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float scale = getHeight() / 64f;
        canvas.scale(scale, scale);
        float width = getWidth() / scale;
        drawPage(canvas, width, mode == Appearance.DARK);
        if (mode == Appearance.SYSTEM) {
            canvas.clipRect(width / 2, 0, width, 64);
            drawPage(canvas, width, true);
        }
    }

    private void drawPage(Canvas canvas, float w, boolean night) {
        canvas.drawColor(getContext().getColor(night ? R.color.paper_dark : R.color.paper_light));
        rect(canvas, 5, 5, w - 5, 34, 5, night ? Screen.NIGHT_BLUE : Screen.BLUE);
        rect(canvas, 10, 12, w * .49f, 15, 1.5f, 0xffffffff);
        rect(canvas, 10, 18, w * .43f, 20, 1, 0xffb3c2ff);
        rect(canvas, 10, 25, w * .35f, 27, 1, Screen.LIME);
        canvas.save();
        canvas.clipRect(w * .49f, 5, w - 7, 34);
        watch.setBounds((int) w - 34, 2, (int) w - 8, 38);
        watch.draw(canvas);
        canvas.restore();
        for (int y : new int[]{38, 51}) {
            rect(canvas, 5, y, w - 5, y + 10, 4, night ? 0xff262c3a : 0xffffffff);
            rect(canvas, 8, y + 2, 14, y + 8, 2, night ? 0xff829def : 0xffb7ccff);
            rect(canvas, 18, y + 4, w * .58f, y + 6, 1, night ? 0xffb3bbce : 0xff798399);
            rect(canvas, w - 20, y + 3, w - 9, y + 7, 2, night ? 0xff555e73 : 0xffc9d0df);
        }
    }

    private void rect(Canvas canvas, float l, float t, float r, float b, float radius, int color) {
        paint.setColor(color);
        canvas.drawRoundRect(l, t, r, b, radius, radius, paint);
    }
}
