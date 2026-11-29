package com.ilzam.study;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/** شاشة الجلسة: عدّاد، تقدّم، وعدّاد خروجات. */
public class SessionActivity extends Activity {

    public static final String EXTRA_MIN = "minutes";
    public static final String EXTRA_PHOTO = "photo";

    private static final int REQ_SHOT2 = 52;

    private final Handler h = new Handler(Looper.getMainLooper());

    private Store.Rec rec;
    private long endAt;
    private boolean finished = false;
    private boolean shooting = false;
    private String pendingShot;

    private Ring ring;
    private TextView clock;
    private TextView phase;
    private TextView hint;
    private TextView exitsLabel;
    private TextView planned;
    private TextView doneTitle;
    private TextView doneSub;
    private View doneOverlay;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (finished) return;
            long left = endAt - System.currentTimeMillis();
            if (left <= 0L) {
                complete();
                return;
            }
            clock.setText(Ui.clock(left));
            float p = 1f - (left / (float) (rec.plannedMin * 60000L));
            ring.setProgress(p);
            ring.setHot(p > 0.85f);

            if (p < 0.12f) {
                phase.setText("START");
                hint.setText("حطّ التلفون بعيد عن يدك، إفتح الكتاب، وإبدأ.");
            } else if (p < 0.45f) {
                phase.setText("FOCUS");
                hint.setText("أول ربع ساعة هي الأصعب. إنت تعدّيتها.");
            } else if (p < 0.8f) {
                phase.setText("HALFWAY");
                hint.setText("نص الطريق. لا تفتح ولا تطبيق، ولا «دقيقة بس».");
            } else {
                phase.setText("FINAL");
                hint.setText("آخر الدقايق. لا توقف هلق.");
            }
            h.postDelayed(this, 500L);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_session);
        Ui.chrome(this);
        Ui.keepAwake(this);

        int min = getIntent().getIntExtra(EXTRA_MIN, 25);
        String photo = getIntent().getStringExtra(EXTRA_PHOTO);

        ring = findViewById(R.id.ring);
        clock = findViewById(R.id.clock);
        phase = findViewById(R.id.phase);
        hint = findViewById(R.id.hint);
        exitsLabel = findViewById(R.id.exitsLabel);
        planned = findViewById(R.id.planned);
        doneTitle = findViewById(R.id.doneTitle);
        doneSub = findViewById(R.id.doneSub);
        doneOverlay = findViewById(R.id.doneOverlay);

        Store s = Store.get(this);
        rec = new Store.Rec();
        rec.id = "r" + System.currentTimeMillis();
        rec.date = Store.dayKey();
        rec.start = System.currentTimeMillis();
        rec.plannedMin = min;
        rec.photo = photo == null ? "" : photo;
        rec.doneMin = 0;
        rec.failed = true;
        s.save(rec);

        endAt = rec.start + min * 60000L;
        s.lock(min);

        Intent svc = new Intent(this, SessionService.class);
        svc.putExtra(SessionService.EXTRA_END, endAt);
        startForegroundService(svc);

        planned.setText(min + " MIN");
        clock.setText(Ui.clock(min * 60000L));
        updateExits();

        findViewById(R.id.giveUp).setOnClickListener(v -> confirmGiveUp());
        findViewById(R.id.shot2).setOnClickListener(v -> shootAgain());
        findViewById(R.id.doneBtn).setOnClickListener(v -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        shooting = false;
        if (!finished) {
            h.removeCallbacks(tick);
            h.post(tick);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        h.removeCallbacks(tick);
        if (!finished && !shooting && !isFinishing()) {
            rec.exits++;
            Store.get(this).save(rec);
            updateExits();
        }
    }

    @Override
    public void onBackPressed() {
        if (finished) {
            finish();
            return;
        }
        confirmGiveUp();
    }

    private void updateExits() {
        exitsLabel.setText("EXITS " + rec.exits);
        exitsLabel.setTextColor(rec.exits == 0 ? Ui.LINE : Ui.WARN);
    }

    private void complete() {
        finished = true;
        h.removeCallbacks(tick);

        Store s = Store.get(this);
        rec.doneMin = rec.plannedMin;
        rec.failed = false;
        s.save(rec);
        s.unlock();
        stopService(new Intent(this, SessionService.class));

        doneTitle.setText("خلصت " + Ui.span(rec.plannedMin));
        StringBuilder sb = new StringBuilder();
        sb.append("السلسلة: ").append(s.streak()).append(" يوم متواصل");
        sb.append(rec.exits == 0 ? "\nما خرجت من التطبيق ولا مرة." : "\nخرجت من التطبيق " + rec.exits + " مرة.");
        if (rec.photo2 == null || rec.photo2.isEmpty()) sb.append("\nبدون صورة تأكيد — بس الصورة الأولى محفوظة.");
        doneSub.setText(sb.toString());
        doneOverlay.setVisibility(View.VISIBLE);
    }

    private void confirmGiveUp() {
        int elapsed = (int) Math.max(0L,
                (System.currentTimeMillis() - rec.start) / 60000L);

        new AlertDialog.Builder(this)
                .setTitle("تستسلم؟")
                .setMessage("رح تنحسب جلسة فاشلة (" + Ui.span(elapsed) + ")، والسلسلة بترجع صفر. القفل بينفتح.")
                .setNegativeButton("كمّل", null)
                .setPositiveButton("أستسلم", (d, w) -> {
                    finished = true;
                    h.removeCallbacks(tick);
                    Store s = Store.get(this);
                    rec.failed = true;
                    rec.doneMin = elapsed;
                    s.save(rec);
                    s.unlock();
                    stopService(new Intent(this, SessionService.class));
                    finish();
                })
                .show();
    }

    private void shootAgain() {
        shooting = true;
        pendingShot = Photos.newName();
        Uri target = ShotProvider.uriFor(this, pendingShot);
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        i.putExtra(MediaStore.EXTRA_OUTPUT, target);
        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri("shot", target));
        try {
            startActivityForResult(i, REQ_SHOT2);
        } catch (Exception e) {
            shooting = false;
            Toast.makeText(this, "ما لقيت تطبيق كاميرا", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        shooting = false;
        if (req != REQ_SHOT2 || pendingShot == null) return;
        File f = Photos.file(this, pendingShot);
        if (res == RESULT_OK && f.exists() && f.length() > 0L) {
            rec.photo2 = pendingShot;
            Store.get(this).save(rec);
            Toast.makeText(this, "صورة التأكيد انحفظت", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "ما انحفظت، جرّب مرة ثانية", Toast.LENGTH_SHORT).show();
        }
        pendingShot = null;
    }
}
