package com.ilzam.study;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

/**
 * شاشة الجلسة.
 * الوقت محسوب من ساعة تشغيل الجهاز + محفوظ بالكامل، فالجلسة ما بتضيع لو النظام قتل التطبيق.
 * أي خروج بينحسب فورًا (من هنا أو من خدمة إمكانية الوصول)، وتعطيل الخدمة أو تغيير الساعة بينحسب مخالفة.
 */
public class SessionActivity extends Activity {

    public static final String EXTRA_MIN = "minutes";
    public static final String EXTRA_SUBJECT = "subject";
    public static final String EXTRA_LESSON = "lesson";
    public static final String EXTRA_PHOTO = "photo";
    public static final String EXTRA_STRICT = "strict";

    private static final int REQ_SHOT = 61;
    private static final long EXIT_GRACE_MS = 4000L;
    private static final long KILL_GAP_MS = 120000L;

    private final Handler h = new Handler(Looper.getMainLooper());

    private Store store;
    private Store.Active act;
    private Store.Rec reviewRec;

    private boolean finished = false;
    private boolean shooting = false;
    private boolean guardWasOn = true;
    private boolean tamperLogged = false;
    private String pendingShot;

    private Ring ring;
    private TextView clock;
    private TextView phase;
    private TextView hint;
    private TextView exitsLabel;
    private TextView subjectView;
    private TextView lessonView;
    private TextView planned;
    private TextView phoneAway;
    private View guardWarn;
    private View doneOverlay;
    private View endShot;
    private TextView doneTitle;
    private TextView doneSub;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (finished) return;

            long left = store.sessionLeft();
            if (left <= 0L) {
                complete();
                return;
            }
            clock.setText(Ui.clock(left));
            long total = Math.max(1L, act.plannedMin * 60000L);
            float p = 1f - (left / (float) total);
            ring.setProgress(p);
            ring.setHot(p > 0.85f);
            hint.setText(phaseHint(p));

            if (!tamperLogged && store.clockJumped(120000L)) {
                tamperLogged = true;
                logTamper();
            }

            boolean guard = FocusAccessibilityService.enabled(SessionActivity.this);
            if (guardWasOn && !guard) {
                guardWasOn = false;
                logGuardOff();
            }
            guardWarn.setVisibility(guard ? View.GONE : View.VISIBLE);
            store.aliveMark();

            h.postDelayed(this, 1000L);
        }
    };

    private final Runnable exitStamp = new Runnable() {
        @Override
        public void run() {
            if (finished) return;
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null && !pm.isInteractive()) return;
            if (store.recordEscape("خروج من التطبيق أثناء الجلسة", 12000L)) {
                refresh();
                toast("انحسب خروج — ارجع للدراسة");
            }
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_session);
        Ui.chrome(this);
        Ui.keepAwake(this);
        bind();

        store = Store.get(this);
        store.dropStale();
        act = store.active();

        boolean resumed = act != null;
        if (act == null) {
            if (!getIntent().hasExtra(EXTRA_MIN)) {
                // ما في جلسة حيّة وما في طلب بدء جديد — ما نبدأ شي من غير طلب
                finish();
                return;
            }
            createSession();
            act = store.active();
        }
        if (act == null) {
            finish();
            return;
        }

        if (store.sessionLeft() <= 0L) {
            Store.Rec r = store.finishActive();
            stopService(new Intent(this, SessionService.class));
            Alarms.cancelSessionEnd(this);
            Review.show(this, r, this::finish);
            return;
        }

        if (resumed) {
            boolean killed = store.detectSilentKill(KILL_GAP_MS);
            toast(killed
                    ? "رجعنا للجلسة — انحسب انقطاع التطبيق كمخالفة"
                    : "رجعت للجلسة، الوقت ما وقف");
        }

        store.aliveMark();
        Alarms.scheduleSessionEnd(this, act.endAt);
        try {
            startForegroundService(new Intent(this, SessionService.class));
        } catch (Exception ignored) {
            // قيود الخلفية (أندرويد ١٢+): الإشعار بينقص، بس العدّ ما بينكسر
            // لأن الوقت محسوب من ساعة التشغيل ومحفوظ.
        }

        refresh();
        guardWasOn = FocusAccessibilityService.enabled(this);
        guardWarn.setVisibility(guardWasOn ? View.GONE : View.VISIBLE);
    }

    private void bind() {
        ring = findViewById(R.id.ring);
        clock = findViewById(R.id.clock);
        phase = findViewById(R.id.phase);
        hint = findViewById(R.id.hint);
        exitsLabel = findViewById(R.id.exitsLabel);
        subjectView = findViewById(R.id.subject);
        lessonView = findViewById(R.id.lesson);
        planned = findViewById(R.id.planned);
        phoneAway = findViewById(R.id.phoneAway);
        guardWarn = findViewById(R.id.guardWarn);
        doneOverlay = findViewById(R.id.doneOverlay);
        endShot = findViewById(R.id.endShot);
        doneTitle = findViewById(R.id.doneTitle);
        doneSub = findViewById(R.id.doneSub);

        findViewById(R.id.shot2).setOnClickListener(v -> shoot());
        phoneAway.setOnClickListener(v -> togglePhoneAway());
        findViewById(R.id.giveUp).setOnClickListener(v -> onGiveUp());
        findViewById(R.id.doneBtn).setOnClickListener(v -> {
            TextView tv = (TextView) v;
            tv.setEnabled(false);
            Review.show(this, reviewRec, () -> {
                store.clearPendingReview();
                finish();
            });
        });
        endShot.setOnClickListener(v -> shoot());
        guardWarn.setOnClickListener(v -> FocusAccessibilityService.openSettings(this));
    }

    private void createSession() {
        int min = getIntent().getIntExtra(EXTRA_MIN, 25);
        int debt = store.consumeDebt();
        min += debt;

        Store.Active a = new Store.Active();
        a.id = "r" + System.currentTimeMillis();
        a.date = Store.dayKey();
        a.start = System.currentTimeMillis();
        a.wallStart = a.start;
        a.elapsedStart = SystemClock.elapsedRealtime();
        a.endAt = a.start + min * 60000L;
        a.plannedMin = min;
        a.subject = getIntent().getStringExtra(EXTRA_SUBJECT) == null
                ? "" : getIntent().getStringExtra(EXTRA_SUBJECT);
        a.lesson = getIntent().getStringExtra(EXTRA_LESSON) == null
                ? "" : getIntent().getStringExtra(EXTRA_LESSON);
        a.photo = getIntent().getStringExtra(EXTRA_PHOTO) == null
                ? "" : getIntent().getStringExtra(EXTRA_PHOTO);
        a.strict = getIntent().getBooleanExtra(EXTRA_STRICT, false);
        store.setActive(a);
        store.lock(min);
    }

    private String phaseHint(float p) {
        if (p < 0.12f) return "حطّ التلفون بعيد عن يدك، إفتح الكتاب، وإبدأ.";
        if (p < 0.45f) return "أول ربع ساعة هي الأصعب. إنت تعدّيتها.";
        if (p < 0.8f) return "نص الطريق. لا تفتح ولا تطبيق، ولا «دقيقة بس».";
        return "آخر الدقايق. لا توقف هلق.";
    }

    private void refresh() {
        act = store.active();
        if (act == null) return;

        planned.setText(act.plannedMin + " MIN");
        clock.setText(Ui.clock(store.sessionLeft()));

        String subj = act.subject == null ? "" : act.subject.trim();
        String les = act.lesson == null ? "" : act.lesson.trim();
        subjectView.setText(subj.isEmpty() ? "دراسة" : subj);
        lessonView.setText(les.isEmpty() ? "بلا درس محدد" : les);
        lessonView.setVisibility(les.isEmpty() ? View.GONE : View.VISIBLE);

        long total = Math.max(1L, act.plannedMin * 60000L);
        float p = 1f - (store.sessionLeft() / (float) total);
        ring.setProgress(p);
        phase.setText(p < 0.12f ? "START" : p < 0.5f ? "FOCUS" : p < 0.85f ? "HALFWAY" : "FINAL");
        hint.setText(phaseHint(p));

        exitsLabel.setText("EXITS " + act.exits + (act.strict ? "  ·  STRICT" : "")
                + (act.tampered ? "  ·  TAMPER" : ""));
        exitsLabel.setTextColor(act.exits == 0 && !act.tampered ? Ui.LINE : Ui.WARN);

        phoneAway.setText(act.phoneAway ? "التلفون بعيد ✓" : "بعّد التلفون");
        phoneAway.setTextColor(act.phoneAway ? Ui.OK : Ui.TEXT);
    }

    private void togglePhoneAway() {
        Store.Active a = store.active();
        if (a == null) return;
        a.phoneAway = !a.phoneAway;
        store.setActive(a);
        refresh();
        if (a.phoneAway) toast("منيح. بلا تلفون، بلا مبررات");
    }

    @Override
    protected void onResume() {
        super.onResume();
        shooting = false;
        if (!finished && store != null) {
            // رجع للstudy screen = محاولة الهروب الجاية لازم تنحسب فورًا
            store.resetEscapeThrottle();
            h.removeCallbacks(tick);
            h.post(tick);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        h.removeCallbacks(exitStamp);
    }

    @Override
    protected void onStop() {
        super.onStop();
        h.removeCallbacks(tick);
        if (!finished && !shooting && !isFinishing()) {
            h.postDelayed(exitStamp, EXIT_GRACE_MS);
        }
    }

    @Override
    public void onBackPressed() {
        if (finished) {
            finish();
            return;
        }
        onGiveUp();
    }

    // ------------------------------------------------------------- الهروب

    private void onGiveUp() {
        act = store.active();
        if (act == null) {
            finish();
            return;
        }
        store.addAttempt();

        long total = Math.max(1L, act.plannedMin * 60000L);
        long elapsed = Math.max(0L, total - store.sessionLeft());

        if (act.strict && elapsed < total / 2) {
            store.violation("محاولة استسلام قبل نص الوقت", 3);
            long need = total / 2 - elapsed;
            new AlertDialog.Builder(this)
                    .setTitle("الوضع الصارم")
                    .setMessage("ما عندك حق تستسلم قبل ما تمر نصف الجلسة.\n\nباقي "
                            + Ui.clock(need) + ".\nكل محاولة تنحسب عليك.")
                    .setPositiveButton("تمام", null)
                    .show();
            return;
        }

        int elapsedMin = (int) Math.max(0L, elapsed / 60000L);
        int debt = act.strict ? 10 : 5;

        new AlertDialog.Builder(this)
                .setTitle("تستسلم؟")
                .setMessage("خرجت " + act.exits + " مرة من التطبيق.\n"
                        + "الجلسة بتنحسب فاشلة (" + Ui.span(elapsedMin) + ")، "
                        + "والسلسلة بترجع صفر، وعليك " + debt + " دقائق دين على الجلسة الجاية.")
                .setNegativeButton("كمّل", null)
                .setPositiveButton("أستسلم", (d, w) -> failNow(elapsedMin, debt))
                .show();
    }

    private void failNow(int elapsedMin, int debt) {
        finished = true;
        h.removeCallbacks(tick);
        h.removeCallbacks(exitStamp);
        store.aliveClear();

        Store.Active a = store.active();
        if (a == null) {
            finish();
            return;
        }

        Store.Rec r = store.byId(a.id);
        if (r == null) {
            r = new Store.Rec();
            r.id = a.id;
            r.date = a.date;
            r.start = a.start;
            r.plannedMin = a.plannedMin;
        }
        r.subject = a.subject;
        r.lesson = a.lesson;
        r.photo = a.photo;
        r.photoEnd = a.photoEnd;
        r.exits = a.exits;
        r.strict = a.strict;
        r.phoneAway = a.phoneAway;
        r.tampered = a.tampered;
        r.guardOff = a.guardOff;
        r.doneMin = elapsedMin;
        r.end = System.currentTimeMillis();
        r.failed = true;
        r.finished = true;
        store.save(r);

        store.clearActive();
        store.unlock();
        store.addDebt(debt);
        Alarms.cancelSessionEnd(this);
        stopService(new Intent(this, SessionService.class));

        reviewRec = r;
        Review.show(this, r, this::finish);
    }

    private void logTamper() {
        Store.Active a = store.active();
        if (a == null) return;
        a.tampered = true;
        store.setActive(a);
        store.violation("تغيير ساعة الجهاز أثناء الجلسة", 10);
        toast("ساعة الجهاز تغيّرت — انحسبت مخالفة، الوقت محسوب من ساعة التشغيل");
        refresh();
    }

    private void logGuardOff() {
        Store.Active a = store.active();
        if (a == null) return;
        a.guardOff++;
        store.setActive(a);
        store.violation("تعطيل خدمة القفل أثناء الجلسة", 10);
        new AlertDialog.Builder(this)
                .setTitle("خدمة القفل انطفت")
                .setMessage("انحسبت مخالفة. بدون الخدمة التطبيقات ما بتنحجب.\n"
                        + "رجّع تفعيل «إلزام — قفل السوشال» من إعدادات إمكانية الوصول.")
                .setNegativeButton("لاحقًا", null)
                .setPositiveButton("افتح الإعدادات",
                        (d, w) -> FocusAccessibilityService.openSettings(this))
                .show();
    }

    // ------------------------------------------------------------- النهاية

    private void complete() {
        finished = true;
        h.removeCallbacks(tick);
        h.removeCallbacks(exitStamp);
        store.aliveClear();

        Store.Rec r = store.finishActive();
        Alarms.cancelSessionEnd(this);
        stopService(new Intent(this, SessionService.class));
        reviewRec = r;
        if (r == null) {
            finish();
            return;
        }

        doneTitle.setText("خلصت " + Ui.span(r.doneMin));

        StringBuilder sb = new StringBuilder();
        if (!r.subject.isEmpty()) {
            sb.append(r.subject);
            if (!r.lesson.isEmpty()) sb.append(" · ").append(r.lesson);
            sb.append("\n");
        }
        sb.append("السلسلة: ").append(store.streak()).append(" يوم متواصل");
        sb.append(r.exits == 0 ? "\nما خرجت ولا مرة." : "\nخرجت " + r.exits + " مرة.");
        if (r.exits >= 3) sb.append(" (ما بتحسب للسلسلة)");
        if (r.guardOff > 0) sb.append("\nانطفت خدمة القفل " + r.guardOff + " مرة.");
        if (r.tampered) sb.append("\nساعة الجهاز تغيّرت أثناء الجلسة.");
        if (r.photoEnd == null || r.photoEnd.isEmpty()) sb.append("\nما في صورة نهاية.");

        doneSub.setText(sb.toString());
        endShot.setVisibility(r.photoEnd == null || r.photoEnd.isEmpty()
                ? View.VISIBLE : View.GONE);
        doneOverlay.setVisibility(View.VISIBLE);
    }

    // ------------------------------------------------------------- الصور

    private void shoot() {
        shooting = true;
        pendingShot = Photos.newName();
        try {
            startActivityForResult(Capture.intent(this, pendingShot), REQ_SHOT);
        } catch (Exception e) {
            shooting = false;
            pendingShot = null;
            toast("ما لقيت تطبيق كاميرا على الجهاز");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        shooting = false;
        if (req != REQ_SHOT || pendingShot == null) return;

        boolean ok = res == RESULT_OK && Capture.saved(this, pendingShot);
        if (!ok) {
            toast("الصورة ما انحفظت، جرّب مرة ثانية");
            pendingShot = null;
            return;
        }

        if (reviewRec != null) {
            reviewRec.photoEnd = pendingShot;
            store.save(reviewRec);
            endShot.setVisibility(View.GONE);
            toast("صورة النهاية انحفظت");
        } else {
            Store.Active a = store.active();
            if (a != null) {
                a.photoEnd = pendingShot;
                store.setActive(a);
                toast("الصورة انحفظت — إثبات إنك هون");
            }
        }
        pendingShot = null;
    }

    private void toast(String m) {
        Toast.makeText(this, m, Toast.LENGTH_SHORT).show();
    }
}
