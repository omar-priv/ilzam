package com.ilzam.study;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** شريط تقدّم رفيع مع علامة الهدف. */
public class Bar extends View {

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float progress = 0f;

    public Bar(Context c) {
        super(c);
    }

    public Bar(Context c, AttributeSet a) {
        super(c, a);
    }

    public void setProgress(float v) {
        progress = Math.max(0f, Math.min(1f, v));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas cv) {
        int w = getWidth();
        int h = getHeight();
        float lineH = Math.max(2f, Ui.dp(getContext(), 3));

        p.setStyle(Paint.Style.FILL);
        p.setColor(Ui.LINE);
        cv.drawRect(0, h / 2f - lineH / 2f, w, h / 2f + lineH / 2f, p);

        p.setColor(progress >= 1f ? Ui.OK : Ui.TEXT);
        cv.drawRect(0, h / 2f - lineH / 2f, w * progress, h / 2f + lineH / 2f, p);

        // علامة 100%
        p.setColor(Ui.ACCENT);
        float x = w - Ui.dp(getContext(), 1);
        cv.drawRect(x, h / 2f - lineH * 1.6f, w, h / 2f + lineH * 1.6f, p);
    }
}
