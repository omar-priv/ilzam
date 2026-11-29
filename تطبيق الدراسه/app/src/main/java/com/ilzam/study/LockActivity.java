package com.ilzam.study;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

/**
 * الشاشة اللي تطلع فوق التطبيق المحجوب.
 * بالوضع الصارم ما في إلغاء إطلاقًا؛ بغيره إلغاء بضغط ٥ ثواني وبينحسب كسر + دين.
 */
public class LockActivity extends Activity {

    public static final String EXTRA_BLOCKED = "blocked";

    private final Handler h = new Handler(Looper.getMainLooper());

    private TextView clock;
    private TextView cancelBlock;
    private long holdAt = 0L;
    private boolean stopped = false;
    private boolean strict = false;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            Store s = Store.get(LockActivity.this);
            long left = s.lockLeft();
            clock.setText(Ui.clock(left));
            if (left <= 0L) {
                finish();
                return;
            }
            h.postDelayed(this, 500L);
        }
    };

    private final Runnable holdTick = new Runnable() {
        @Override
        public void run() {
            if (stopped) return;
            long held = System.currentTimeMillis() - holdAt;
            if (held >= 5000L) {
                breach();
                return;
            }
            long sec = (5000L - held) / 1000L + 1L;
            cancelBlock.setText("كمّل ضغط… " + sec);
            h.postDelayed(this, 120L);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_lock);
        Ui.chrome(this);
        Ui.keepAwake(this);

        Store s = Store.get(this);
        strict = s.strictNow();

        clock = findViewById(R.id.clock);
        cancelBlock = findViewById(R.id.cancelBlock);
        TextView appName = findViewById(R.id.appName);
        TextView subject = findViewById(R.id.subject);
        TextView strictTag = findViewById(R.id.strict);

        String pkg = getIntent().getStringExtra(EXTRA_BLOCKED);
        if (pkg != null && !pkg.isEmpty()) {
            try {
                ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0);
                CharSequence label = getPackageManager().getApplicationLabel(ai);
                appName.setText("«" + label + "» محجوب");
            } catch (Exception ignored) {
            }
        }

        Store.Active a = s.active();
        if (a != null && a.subject != null && !a.subject.isEmpty()) {
            String line = a.subject + (a.lesson == null || a.lesson.isEmpty() ? "" : " · " + a.lesson);
            subject.setText(line);
            subject.setVisibility(View.VISIBLE);
        }

        if (strict) {
            strictTag.setVisibility(View.VISIBLE);
            cancelBlock.setText("الوضع الصارم — القفل ما بينفتح");
            cancelBlock.setTextColor(Ui.DIM);
            cancelBlock.setAlpha(0.6f);
        } else {
            cancelBlock.setOnTouchListener((v, e) -> {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        holdAt = System.currentTimeMillis();
                        h.removeCallbacks(holdTick);
                        h.post(holdTick);
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        h.removeCallbacks(holdTick);
                        if (!stopped) cancelBlock.setText("إضغط 5 ثواني لإلغاء القفل");
                        return true;
                    default:
                        return true;
                }
            });
        }

        findViewById(R.id.goStudy).setOnClickListener(v -> {
            // رجوع لشاشة الدراسة: صفّرنا منطقة الأمان حتى المحاولة الجاية تنحسب فورًا
            Store.get(this).resetEscapeThrottle();
            Intent i = new Intent(this, HomeActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(i);
            finish();
        });

        clock.setText(Ui.clock(s.lockLeft()));

        Anim.stagger(findViewById(R.id.lockBody), 60L, 55L);
        Anim.press(findViewById(R.id.goStudy));
        // ما منحطّ Anim.press على زر الإلغاء لأنه عليه مستمع الضغط المطول (٥ ثواني)
    }

    @Override
    protected void onResume() {
        super.onResume();
        stopped = false;
        h.removeCallbacks(tick);
        h.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(tick);
        h.removeCallbacks(holdTick);
        Anim.stopAll();
    }

    @Override
    public void onBackPressed() {
        // الرجوع مقفول: الشاشة تختفي بس لما يخلص القفل
    }

    @Override
    protected void onDestroy() {
        stopped = true;
        h.removeCallbacks(tick);
        h.removeCallbacks(holdTick);
        super.onDestroy();
    }

    private void breach() {
        stopped = true;
        h.removeCallbacks(holdTick);
        Store s = Store.get(this);
        int lost = Math.max(1, (int) (s.lockLeft() / 60000L));
        s.addBreak(lost);
        s.violation("كسر القفل بالضغط المطول", 10);
        s.unlock();
        Toast.makeText(this, "انكسر القفل — +10 دقائق دين على الجلسة الجاية", Toast.LENGTH_LONG).show();
        finish();
    }
}
