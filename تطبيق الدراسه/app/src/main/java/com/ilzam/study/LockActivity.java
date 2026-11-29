package com.ilzam.study;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

/**
 * شاشة الحجب — الهدف منها توقّف التسويف، مو بس تعترض:
 * الوقت يُوقف هنا (الجلسة بتضل موقوفة طول ما إنت برا)، والعبارة التحفيزية بتوصل قبل
 * ما يصير عندك حق تكسر القفل بالضغط ٥ ثواني.
 */
public class LockActivity extends Activity {

    public static final String EXTRA_BLOCKED = "blocked";

    private final Handler h = new Handler(Looper.getMainLooper());

    private TextView clock;
    private TextView clockLabel;
    private TextView cancelBlock;
    private TextView note;
    private long holdAt = 0L;
    private boolean stopped = false;
    private boolean strict = false;
    private boolean breached = false;
    private String appLabel = "التطبيق";

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            Store s = Store.get(LockActivity.this);
            Store.Active a = s.active();

            if (a != null && a.pausedAt > 0L) {
                // جلسة موقوفة: الرقم مجمّد — ما منحرّكه
                clock.setText(Ui.clock(s.sessionLeft()));
                clockLabel.setText("باقي بالجلسة · موقوف");
            } else if (a != null && s.sessionLeft() > 0L) {
                clock.setText(Ui.clock(s.sessionLeft()));
                clockLabel.setText("باقي بالجلسة");
            } else {
                long left = s.lockLeft();
                clock.setText(Ui.clock(left));
                clockLabel.setText("باقي على فتح القفل");
                if (left <= 0L) {
                    finish();
                    return;
                }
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
        clockLabel = findViewById(R.id.clockLabel);
        cancelBlock = findViewById(R.id.cancelBlock);
        note = findViewById(R.id.note);
        TextView appName = findViewById(R.id.appName);
        TextView subject = findViewById(R.id.subject);
        TextView strictTag = findViewById(R.id.strict);
        TextView phrase = findViewById(R.id.phrase);

        String pkg = getIntent().getStringExtra(EXTRA_BLOCKED);
        if (pkg != null && !pkg.isEmpty()) {
            try {
                ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0);
                CharSequence label = getPackageManager().getApplicationLabel(ai);
                appLabel = label == null ? "التطبيق" : label.toString();
                appName.setText("«" + appLabel + "»");
            } catch (Exception ignored) {
            }
        }

        // إيقاف الوقت فورًا (لو الخدمة ما وقّفته قبل)
        s.pauseSession();

        Store.Active a = s.active();
        if (a != null && a.subject != null && !a.subject.isEmpty()) {
            String line = a.subject + (a.lesson == null || a.lesson.isEmpty() ? "" : " · " + a.lesson);
            subject.setText(line);
            subject.setVisibility(View.VISIBLE);
        }

        // العبارة من محرك الرسائل: بهدلة/حزم حسب النبرة، وبتزيد حدتها مع الخروج المتكرر
        int cat = (a != null && a.exits >= 3) ? Motivation.DIRTY : Motivation.ESCAPE;
        Motivation.Msg m = s.coach(cat);
        phrase.setText(m.text);
        TextView dreamLine = findViewById(R.id.dreamLine);
        if (dreamLine != null && s.hasDream()) {
            dreamLine.setText("حلمك: " + s.dream());
            dreamLine.setVisibility(View.VISIBLE);
        }

        if (a != null) {
            note.setText("الجلسة موقوفة. وقتك ما بينحسب وإنت هون — "
                    + "ومحاولة الفتح بتنحسب كسر.");
        } else {
            note.setText("قفل شغّال. التطبيقات المحجوبة بتفتح بس بعد الضغط المطوّل.");
        }

        if (strict) {
            strictTag.setVisibility(View.VISIBLE);
            cancelBlock.setText("الوضع الصارم — ما بينفتح");
            cancelBlock.setTextColor(Ui.DIM);
            cancelBlock.setAlpha(0.55f);
        } else {
            cancelBlock.setText("إضغط 5 ثواني لفتح " + appLabel);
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
                        if (!stopped) cancelBlock.setText("إضغط 5 ثواني لفتح " + appLabel);
                        return true;
                    default:
                        return true;
                }
            });
        }

        findViewById(R.id.goStudy).setOnClickListener(v -> {
            Store.get(this).resumeSession();
            Store.get(this).resetEscapeThrottle();
            Intent i = new Intent(this, HomeActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(i);
            finish();
        });

        clock.setText(a != null ? Ui.clock(s.sessionLeft()) : Ui.clock(s.lockLeft()));

        // تنبيه مميز: اهتزازة قصيرة عند الظهور
        try {
            Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) v.vibrate(35L);
        } catch (Exception ignored) {
        }

        Anim.stagger(findViewById(R.id.lockBody), 40L, 45L);
        Anim.press(findViewById(R.id.goStudy));
        // ملاحظة: ما منحطّ Anim.press على زر الإلغاء لأنه عليه مستمع الضغط المطول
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
        // الرجوع مقفول: الشاشة تختفي بس لما تختار ترجع للدراسة أو تكسر القفل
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
        breached = true;
        h.removeCallbacks(holdTick);
        Store s = Store.get(this);
        int lost = Math.max(1, (int) (s.lockLeft() / 60000L));
        s.addBreak(lost);
        s.violation("كسر القفل بالضغط المطول", 10);
        s.unlock();
        // ما منرجّع الوقت: بيضل موقوف لحد ما ترجع لشاشة الدراسة
        Toast.makeText(this, "انكسر القفل — الوقت ضل موقوف، و+10 دقائق دين", Toast.LENGTH_LONG).show();
        finish();
    }
}
