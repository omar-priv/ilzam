package com.ilzam.study;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * عدّاد دائري بأسلوب جهاز قياس: 60 شرطة، قوس تقدّم قرمزي، حلقة داخلية رقيقة.
 */
public class Ring extends View {

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private float progress = 0f;
    private boolean hot = false;

    public Ring(Context c) {
        super(c);
        init();
    }

    public Ring(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        p.setStyle(Paint.Style.STROKE);
    }

    public void setProgress(float v) {
        progress = Math.max(0f, Math.min(1f, v));
        invalidate();
    }

    public void setHot(boolean h) {
        hot = h;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas cv) {
        Context c = getContext();
        int w = getWidth();
        int h = getHeight();
        float cx = w / 2f;
        float cy = h / 2f;
        float r = Math.min(w, h) / 2f - Ui.dp(c, 16);

        // شرطات القياس
        p.setStrokeWidth(Math.max(1f, Ui.dp(c, 1f)));
        for (int i = 0; i < 60; i++) {
            boolean major = (i % 5 == 0);
            p.setColor(major ? 0x40F1E9D8 : 0x1AF1E9D8);
            double ang = Math.toRadians(-90 + i * 6);
            float inner = r + Ui.dp(c, 6);
            float outer = inner + (major ? Ui.dp(c, 9) : Ui.dp(c, 5));
            cv.drawLine(
                    cx + inner * (float) Math.cos(ang),
                    cy + inner * (float) Math.sin(ang),
                    cx + outer * (float) Math.cos(ang),
                    cy + outer * (float) Math.sin(ang),
                    p);
        }

        // المسار
        p.setStrokeWidth(Ui.dp(c, 5));
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setColor(Ui.LINE);
        oval.set(cx - r, cy - r, cx + r, cy + r);
        cv.drawArc(oval, -90, 360, false, p);

        // التقدّم
        p.setColor(hot ? Ui.ACCENT : Ui.TEXT);
        if (progress > 0.002f) cv.drawArc(oval, -90, 360 * progress, false, p);

        // حلقة داخلية
        p.setStrokeWidth(Math.max(1f, Ui.dp(c, 1f)));
        p.setColor(0x1FF1E9D8);
        cv.drawCircle(cx, cy, r - Ui.dp(c, 12), p);
    }
}
