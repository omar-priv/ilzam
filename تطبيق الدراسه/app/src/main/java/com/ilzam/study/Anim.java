package com.ilzam.study;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * حركة موحّدة للتطبيق.
 *
 * بصراحة تقنية: الحركات هنا (alpha/translation/scale) بتتغيّر على خيط الواجهة، والعرض بينعمل
 * على الـ render thread والتركيب على الـ GPU، فما في إعادة قياس (layout) لهالعناصر.
 * بس مش كل شي مجاني:
 * — `count()` بتنادي setText كل إطار، وهذا يعمل measure/layout للـ TextView (شغل CPU).
 *   لهيك مدتها قصيرة (٥٦٠ms) ومحصورة بأرقام قليلة بالشاشة.
 * — حلقة الجلسة (Ring) بترسم Canvas على CPU ٢٥ مرة بالثانية، مش GPU خالص.
 * — كل شي بيتوقف بـ onPause: ولا أنيميشن بيضل شغّال بالخلفية.
 */
public final class Anim {

    public static final TimeInterpolator SOFT = new DecelerateInterpolator();
    public static final TimeInterpolator OUT = new DecelerateInterpolator(1.7f);
    public static final TimeInterpolator POP = new OvershootInterpolator(1.15f);
    public static final TimeInterpolator NATURAL = new AccelerateDecelerateInterpolator();

    /** سقف عدد العناصر اللي بتدخل متدرجة — بعد هيك بتظهر فورًا (بلا تكديس أنيميشن). */
    private static final int STAGGER_MAX = 16;

    private static final List<Animator> RUNNING = new ArrayList<>();
    private static final Map<TextView, ValueAnimator> COUNTERS = new WeakHashMap<>();

    private Anim() {
    }

    private static void track(final Animator a) {
        RUNNING.add(a);
        a.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                RUNNING.remove(a);
            }
        });
    }

    /** يوقف كل الحركات الجارية (onPause) — ما بيستهلك بطارية بالخلفية. */
    public static void stopAll() {
        for (Animator a : new ArrayList<>(RUNNING)) {
            try {
                a.removeAllListeners();
                a.cancel();
            } catch (Exception ignored) {
            }
        }
        RUNNING.clear();
        for (ValueAnimator v : new ArrayList<>(COUNTERS.values())) {
            try {
                v.cancel();
            } catch (Exception ignored) {
            }
        }
        COUNTERS.clear();
    }

    /** دخول متدرج لعناصر الحاوية (بحد أقصى ١٦ عنصر). */
    public static void stagger(View root, long startDelay, long step) {
        if (root == null) return;
        if (!(root instanceof ViewGroup)) {
            fadeUp(root, startDelay);
            return;
        }
        ViewGroup g = (ViewGroup) root;
        long d = startDelay;
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v == null) continue;
            if (v.getVisibility() == View.GONE) continue;
            if (i < STAGGER_MAX) {
                fadeUp(v, d);
                d += step;
            } else {
                v.setAlpha(1f);
                v.setTranslationY(0f);
            }
        }
    }

    public static void fadeUp(final View v, long delay) {
        if (v == null) return;
        v.animate().cancel();
        v.setAlpha(0f);
        v.setTranslationY(Ui.dp(v.getContext(), 14));
        v.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(delay)
                .setDuration(360L)
                .setInterpolator(OUT)
                .start();
    }

    public static void fadeIn(final View v, long delay, long duration) {
        if (v == null) return;
        v.animate().cancel();
        v.setAlpha(0f);
        v.animate().alpha(1f).setStartDelay(delay).setDuration(duration).setInterpolator(SOFT).start();
    }

    /** دخول بنبض مرن (كروت النتيجة). */
    public static void popIn(final View v, long delay) {
        if (v == null) return;
        v.animate().cancel();
        v.setAlpha(0f);
        v.setScaleX(0.94f);
        v.setScaleY(0.94f);
        v.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setStartDelay(delay).setDuration(380L).setInterpolator(POP).start();
    }

    /**
     * استجابة ضغط ناعمة. بيرجع false فما بيبلع اللمسة —
     * يعني السكرول والضغط على العناصر بيضلوا شغالين طبيعي.
     */
    @SuppressLint("ClickableViewAccessibility")
    public static void press(final View v) {
        if (v == null) return;
        final Runnable release = new Runnable() {
            @Override
            public void run() {
                if (v.getParent() == null) return;
                v.animate().scaleX(1f).scaleY(1f).setDuration(170L).setInterpolator(SOFT).start();
            }
        };
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    view.removeCallbacks(release);
                    view.animate().cancel();
                    view.animate().scaleX(0.965f).scaleY(0.965f)
                            .setDuration(90L).setInterpolator(SOFT).start();
                    view.postDelayed(release, 260L);
                }
                return false;
            }
        });
    }

    /** عدّاد رقمي ناعم — بينطلق من القيمة الحالية وما بينقفز. */
    public static void count(final TextView tv, final int to) {
        if (tv == null) return;
        ValueAnimator prev = COUNTERS.get(tv);
        if (prev != null) {
            prev.cancel();
            COUNTERS.remove(tv);
        }

        int from;
        try {
            from = Integer.parseInt(tv.getText().toString().trim());
        } catch (Exception e) {
            from = 0;
        }
        if (from == to) {
            tv.setText(String.valueOf(to));
            return;
        }

        final ValueAnimator va = ValueAnimator.ofInt(from, to);
        va.setDuration(560L);
        va.setInterpolator(OUT);
        va.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                tv.setText(String.valueOf(a.getAnimatedValue()));
            }
        });
        va.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                tv.setText(String.valueOf(to));
                COUNTERS.remove(tv);
            }
        });
        COUNTERS.put(tv, va);
        track(va);
        va.start();
    }

    /** تكبير بسيط عند التحديث (شارة/رقم). */
    public static void bump(final View v) {
        if (v == null) return;
        v.animate().cancel();
        v.setScaleX(0.9f);
        v.setScaleY(0.9f);
        v.animate().scaleX(1f).scaleY(1f).setDuration(300L).setInterpolator(POP).start();
    }

    /** رسم الأعمدة: تنمو من الأسفل بـ scaleY (بلا إعادة قياس). */
    public static void growUp(final View bar, long delay) {
        if (bar == null) return;
        bar.post(new Runnable() {
            @Override
            public void run() {
                bar.setPivotY(bar.getHeight());
                bar.setScaleY(0f);
                bar.animate().scaleY(1f).setStartDelay(delay)
                        .setDuration(500L).setInterpolator(OUT).start();
            }
        });
    }
}
