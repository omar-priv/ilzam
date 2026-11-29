package com.ilzam.study;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/**
 * خلفية "ورق الحبر": خطوط مائلة رقيقة + حبيبات ثابتة.
 * بديل عن التدرجات اللامعة، يعطي إحساس ورقة دراسة مطبوعة.
 */
public class PaperField extends View {

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grain = new Paint(Paint.ANTI_ALIAS_FLAG);

    public PaperField(Context c) {
        super(c);
        init();
    }

    public PaperField(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        setWillNotDraw(false);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, Ui.dp(getContext(), 0.5f)));
        p.setColor(0x0DF1E9D8);
        grain.setStyle(Paint.Style.FILL);
        grain.setColor(0x08F1E9D8);
    }

    @Override
    protected void onDraw(Canvas cv) {
        int w = getWidth();
        int h = getHeight();
        cv.drawColor(Ui.BG);

        int step = Ui.dp(getContext(), 16);
        if (step < 6) step = 6;
        for (int x = -h; x < w + h; x += step) {
            cv.drawLine(x, 0, x + h, h, p);
        }

        // حبيبات ثابتة (بدون عشوائية متغيّرة كل رسم)
        int seed = 1234567;
        int count = Math.max(40, (w * h) / 14000);
        for (int i = 0; i < count; i++) {
            seed = seed * 1103515245 + 12345;
            int gx = Math.abs(seed % Math.max(1, w));
            seed = seed * 1103515245 + 12345;
            int gy = Math.abs(seed % Math.max(1, h));
            cv.drawCircle(gx, gy, Ui.dp(getContext(), 0.6f), grain);
        }

        // خط علوي دقيق
        p.setColor(0x1AF1E9D8);
        cv.drawLine(0, Ui.dp(getContext(), 0.5f), w, Ui.dp(getContext(), 0.5f), p);
        p.setColor(0x0DF1E9D8);
    }
}
