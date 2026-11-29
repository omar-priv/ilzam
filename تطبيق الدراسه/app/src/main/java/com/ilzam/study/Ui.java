package com.ilzam.study;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;

/**
 * هوية بصرية واحدة لكل التطبيق: خلفية حبر داكنة، ورق كريمي، ووميض قرمزي واحد.
 */
public final class Ui {

    public static final int BG = 0xFF0D0C0B;
    public static final int SURFACE = 0xFF161412;
    public static final int RAISED = 0xFF1F1B16;
    public static final int LINE = 0xFF302B24;
    public static final int TEXT = 0xFFF1E9D8;
    public static final int DIM = 0xFF9B9182;
    public static final int ACCENT = 0xFFFF4A26;
    public static final int OK = 0xFF8AA36A;
    public static final int WARN = 0xFFE0A44A;
    public static final int DANGER = 0xFFE5573F;

    private Ui() {
    }

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics()));
    }

    public static Typeface display() {
        return Typeface.create("sans-serif-condensed", Typeface.BOLD);
    }

    public static Typeface mono() {
        return Typeface.create("monospace", Typeface.NORMAL);
    }

    public static Typeface body() {
        return Typeface.create("sans-serif", Typeface.NORMAL);
    }

    public static Typeface bodyMed() {
        return Typeface.create("sans-serif-medium", Typeface.NORMAL);
    }

    public static void chrome(Activity a) {
        Window w = a.getWindow();
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(BG);
        View d = w.getDecorView();
        d.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    public static void keepAwake(Activity a) {
        a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    /** تحويل ثواني إلى mm:ss */
    public static String clock(long millisLeft) {
        long total = Math.max(0L, millisLeft) / 1000L;
        long m = total / 60L;
        long s = total % 60L;
        return (m < 10 ? "0" : "") + m + ":" + (s < 10 ? "0" : "") + s;
    }

    /** نص مدة عربي مقروء */
    public static String span(int minutes) {
        if (minutes < 60) return minutes + " دقيقة";
        int h = minutes / 60;
        int m = minutes % 60;
        if (m == 0) return h + " ساعة";
        return h + " س " + m + " د";
    }

    /** شريحة اختيار موحّدة: قرمزي لمّا تكون مختارة، إطار رقيق لمّا لا. */
    public static TextView chip(Activity a, String text, float sizeSp) {
        TextView t = new TextView(a);
        t.setText(text);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(sizeSp);
        t.setTypeface(bodyMed());
        t.setBackgroundResource(R.drawable.chip_state);
        t.setTextColor(new ColorStateList(
                new int[][]{{android.R.attr.state_selected}, {}},
                new int[]{BG, TEXT}));
        t.setPadding(dp(a, 8), 0, dp(a, 8), 0);
        t.setClickable(true);
        t.setFocusable(true);
        t.setSingleLine(true);
        return t;
    }
}
