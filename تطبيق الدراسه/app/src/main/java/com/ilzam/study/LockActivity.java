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

/** الشاشة اللي تطلع فوق التطبيق المحجوب. */
public class LockActivity extends Activity {

    public static final String EXTRA_BLOCKED = "blocked";

    private final Handler h = new Handler(Looper.getMainLooper());

    private TextView clock;
    private TextView cancelBlock;
    private long holdAt = 0L;
    private boolean stopped = false;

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

        clock = findViewById(R.id.clock);
        cancelBlock = findViewById(R.id.cancelBlock);
        TextView appName = findViewById(R.id.appName);

        String pkg = getIntent().getStringExtra(EXTRA_BLOCKED);
        if (pkg != null && !pkg.isEmpty()) {
            try {
                ApplicationInfo ai = getPackageManager().getApplicationInfo(pkg, 0);
                CharSequence label = getPackageManager().getApplicationLabel(ai);
                appName.setText("«" + label + "» محجوب");
            } catch (Exception ignored) {
            }
        }

        findViewById(R.id.goStudy).setOnClickListener(v -> {
            Intent i = new Intent(this, HomeActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(i);
            finish();
        });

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

        clock.setText(Ui.clock(Store.get(this).lockLeft()));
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
    }

    @Override
    public void onBackPressed() {
        // الرجوع مقفول: الشاشة تختفي بس لما يخلص القفل أو تكسره بالضغط المطوّل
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
        s.unlock();
        Toast.makeText(this, "انكسر القفل — انحسبت عليك", Toast.LENGTH_SHORT).show();
        finish();
    }
}
