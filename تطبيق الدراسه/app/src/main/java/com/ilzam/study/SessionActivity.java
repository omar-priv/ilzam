package com.ilzam.study;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * شاشة الجلسة.
 * الوقت محسوب من ساعة تشغيل الجهاز + محفوظ، فالجلسة ما بتضيع لو النظام قتل التطبيق.
 * أي خروج بينحسب فورًا (من هنا أو من خدمة إمكانية الوصول)، وتعطيل الخدمة أو تغيير الساعة بينحسب مخالفة.
 *
 * الحركة: عدّاد الحلقة بينرسم كل ٤٠ms (25fps للحلقة فقط، مش للشاشة كلها)،
 * وفحوصات السلامة كل ثانية، وكل الأنيميشنات بتتوقف بـ onPause.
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
    private View photoRow;
    private TextView doneTitle;
    private TextView doneSub;
    private TextView doneRank;
    private TextView doneClean;
    private TextView doneNote;
    private TextView doneStudent;
    private TextView doneCoach;
    private View coach;
    private TextView coachText;
    private TextView cardTag;
    private TextView beforeLabel;
    private TextView afterLabel;
    private ImageView beforeShot;
    private ImageView afterShot;

    private final Runnable ringTick = new Runnable() {
        @Override
        public void run() {
            if (finished) return;
            long left = store.sessionLeft();
            if (left <= 0L) {
                complete();
                return;
            }
            long total = Math.max(1L, act.plannedMin * 60000L);
            float p = 1f - (left / (float) total);
            ring.setProgress(p);
            ring.setHot(p > 0.85f);
            String c = Ui.clock(left);
            if (!c.contentEquals(clock.getText())) clock.setText(c);
            h.postDelayed(this, 40L);
        }
    };

    private final Runnable slowTick = new Runnable() {
        @Override
        public void run() {
            if (finished) return;

            long total = Math.max(1L, act.plannedMin * 60000L);
            float p = 1f - (store.sessionLeft() / (float) total);
            phase.setText(p < 0.12f ? "START" : p < 0.5f ? "FOCUS"
                    : p < 0.85f ? "HALFWAY" : "FINAL");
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
                Store.Active cur = store.active();
                pushCoach(cur != null && cur.exits >= 3
                        ? Motivation.DIRTY : Motivation.ESCAPE);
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
        animateEntrance();

        store = Store.get(this);
        store.dropStale();
        act = store.active();

        boolean resumed = act != null;
        if (act == null) {
            if (!getIntent().hasExtra(EXTRA_MIN)) {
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
            Dnd.disable(this);
            showCard(r);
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

        if (store.dnd()) Dnd.enable(this);

        refresh();
        guardWasOn = FocusAccessibilityService.enabled(this);
        guardWarn.setVisibility(guardWasOn ? View.GONE : View.VISIBLE);

        // رسالة البداية/الرجوع مرتبطة بالحلم
        if (resumed && act.exits > 0) {
            pushCoach(act.exits >= 3 ? Motivation.DIRTY : Motivation.ESCAPE);
        } else {
            pushCoach(Motivation.START);
        }
    }

    /** يحطّ رسالة الرسائل بشريط تحت عنوان الدرس (وتختفي بعد ١٥ ثانية). */
    private Motivation.Msg pushCoach(int cat) {
        if (store == null || coach == null || finished) return null;
        Motivation.Msg m = store.coach(cat);
        coachText.setText(m.text);
        coach.setVisibility(View.VISIBLE);
        Anim.fadeUp(coach, 80L);
        h.removeCallbacks(hideCoach);
        h.postDelayed(hideCoach, 15000L);
        return m;
    }

    private final Runnable hideCoach = new Runnable() {
        @Override
        public void run() {
            if (coach != null) coach.setVisibility(View.GONE);
        }
    };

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
        photoRow = findViewById(R.id.photoRow);
        doneTitle = findViewById(R.id.doneTitle);
        doneSub = findViewById(R.id.doneSub);
        doneRank = findViewById(R.id.doneRank);
        doneClean = findViewById(R.id.doneClean);
        doneNote = findViewById(R.id.doneNote);
        doneStudent = findViewById(R.id.doneStudent);
        doneCoach = findViewById(R.id.doneCoach);
        coach = findViewById(R.id.coach);
        coachText = findViewById(R.id.coachText);
        cardTag = findViewById(R.id.cardTag);
        beforeLabel = findViewById(R.id.beforeLabel);
        afterLabel = findViewById(R.id.afterLabel);
        beforeShot = findViewById(R.id.beforeShot);
        afterShot = findViewById(R.id.afterShot);

        View shot2 = findViewById(R.id.shot2);
        View giveUp = findViewById(R.id.giveUp);
        View doneBtn = findViewById(R.id.doneBtn);

        shot2.setOnClickListener(v -> shoot());
        phoneAway.setOnClickListener(v -> togglePhoneAway());
        giveUp.setOnClickListener(v -> onGiveUp());
        endShot.setOnClickListener(v -> shoot());
        guardWarn.setOnClickListener(v -> FocusAccessibilityService.openSettings(this));

        doneBtn.setOnClickListener(v -> {
            v.setEnabled(false);
            Review.show(this, reviewRec, () -> {
                store.clearPendingReview();
                finish();
            });
        });

        Anim.press(shot2);
        Anim.press(phoneAway);
        Anim.press(giveUp);
        Anim.press(endShot);
        Anim.press(doneBtn);
    }

    private void animateEntrance() {
        Anim.popIn(findViewById(R.id.ring), 40L);
        Anim.fadeUp(clock, 120L);
        Anim.fadeUp(phase, 180L);
        Anim.fadeUp(hint, 260L);
        Anim.fadeUp(exitsLabel, 320L);
        Anim.fadeUp(findViewById(R.id.shot2), 380L);
        Anim.fadeUp(findViewById(R.id.giveUp), 440L);
        Anim.fadeUp(subjectView, 0L);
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
        Anim.bump(phoneAway);
        if (a.phoneAway) toast("منيح. بلا تلفون، بلا مبررات");
    }

    @Override
    protected void onResume() {
        super.onResume();
        shooting = false;
        if (!finished && store != null) {
            // رجعنا للدراسة: الوقت يكمل من وين وقف (ويترتب عليه إعادة جدولة منبّه النهاية)
            store.resumeSession();
            store.resetEscapeThrottle();
            refresh();
            h.removeCallbacks(ringTick);
            h.removeCallbacks(slowTick);
            h.post(ringTick);
            h.post(slowTick);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(ringTick);
        h.removeCallbacks(slowTick);
        Anim.stopAll();
    }

    @Override
    protected void onStart() {
        super.onStart();
        h.removeCallbacks(exitStamp);
    }

    @Override
    protected void onStop() {
        super.onStop();
        h.removeCallbacks(ringTick);
        h.removeCallbacks(slowTick);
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
        h.removeCallbacks(ringTick);
        h.removeCallbacks(slowTick);
        h.removeCallbacks(exitStamp);
        store.aliveClear();
        Dnd.disable(this);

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

        showCard(r);
    }

    private void logTamper() {
        Store.Active a = store.active();
        if (a == null) return;
        a.tampered = true;
        store.setActive(a);
        store.violation("تغيير ساعة الجهاز أثناء الجلسة", 10);
        toast("ساعة الجهاز تغيّرت — انحسبت مخالفة، الوقت محسوب من ساعة التشغيل");
        refresh();
        pushCoach(Motivation.TAMPER);
    }

    private void logGuardOff() {
        Store.Active a = store.active();
        if (a == null) return;
        a.guardOff++;
        store.setActive(a);
        store.violation("تعطيل خدمة القفل أثناء الجلسة", 10);
        Motivation.Msg warn = pushCoach(Motivation.TAMPER);
        new AlertDialog.Builder(this)
                .setTitle("خدمة القفل انطفت")
                .setMessage((warn == null ? "" : warn.text + "\n\n")
                        + "انحسبت مخالفة. بدون الخدمة التطبيقات ما بتنحجب.\n"
                        + "رجّع تفعيل «إلزام — قفل السوشال» من إعدادات إمكانية الوصول.")
                .setNegativeButton("لاحقًا", null)
                .setPositiveButton("افتح الإعدادات",
                        (d, w) -> FocusAccessibilityService.openSettings(this))
                .show();
    }

    // ------------------------------------------------------------- النهاية

    private void complete() {
        finished = true;
        h.removeCallbacks(ringTick);
        h.removeCallbacks(slowTick);
        h.removeCallbacks(exitStamp);
        store.aliveClear();
        Dnd.disable(this);

        Store.Rec r = store.finishActive();
        Alarms.cancelSessionEnd(this);
        stopService(new Intent(this, SessionService.class));
        if (r == null) {
            finish();
            return;
        }
        showCard(r);
    }

    /** بطاقة إنجاز نهاية الجلسة: وقت، رتبة، شارة نظيفة، قبل/بعد، وملاحظة صادقة. */
    private void showCard(Store.Rec r) {
        reviewRec = r;
        if (r == null) {
            finish();
            return;
        }

        cardTag.setText(r.failed ? "SESSION BROKEN" : "SESSION CARD");
        doneTitle.setText(Achieve.title(r));
        doneRank.setText("+" + Achieve.sessionPoints(r) + " نقطة  ·  "
                + store.rankName() + "  ·  " + store.points() + " نقطة");

        boolean clean = Achieve.clean(r);
        doneClean.setVisibility(clean ? View.VISIBLE : View.GONE);

        Bitmap b1 = Photos.load(this, r.photo, 320);
        if (b1 != null) beforeShot.setImageBitmap(b1);
        beforeLabel.setText(r.start > 0 ? "BEFORE " + Store.hourLabel(r.start) : "BEFORE");

        Bitmap b2 = Photos.load(this, r.photoEnd, 320);
        if (b2 != null) {
            afterShot.setImageBitmap(b2);
            afterLabel.setText("AFTER " + (r.end > 0 ? Store.hourLabel(r.end) : ""));
        } else {
            afterLabel.setText("بلا صورة بعد");
        }

        StringBuilder sb = new StringBuilder();
        if (!r.subject.isEmpty()) {
            sb.append(r.subject);
            if (!r.lesson.isEmpty()) sb.append(" · ").append(r.lesson);
            sb.append("\n");
        }
        sb.append("السلسلة: ").append(store.streak()).append(" يوم · رتبتك ").append(store.rankName());
        sb.append(r.exits == 0 ? "\nما خرجت ولا مرة." : "\nخرجت " + r.exits + " مرة.");
        if (r.exits >= 3) sb.append(" (ما بتحسب للسلسلة)");
        if (r.guardOff > 0) sb.append("\nانطفت خدمة القفل " + r.guardOff + " مرة.");
        if (r.tampered) sb.append("\nساعة الجهاز تغيّرت أثناء الجلسة.");
        if (r.photoEnd == null || r.photoEnd.isEmpty()) sb.append("\nما في صورة نهاية.");
        doneSub.setText(sb.toString());

        // ملاحظة النظام تتولّد مرة واحدة وتنحفظ مع الجلسة، منفصلة عن ملاحظة الطالب
        if (r.sysNote == null || r.sysNote.isEmpty()) {
            r.sysNote = Achieve.note(store, r);
            store.save(r);
        }

        doneNote.setText(r.sysNote);

        // رسالة نهاية الجلسة: إشادة نظيفة أو تقييم صريح
        Motivation.Msg endMsg = store.coach(r.failed || !clean
                ? Motivation.FAILED : Motivation.CLEAN);
        doneCoach.setText(endMsg.text + "\n— حلمك: " + store.dream());
        doneCoach.setVisibility(View.VISIBLE);
        if (r.note != null && !r.note.isEmpty()) {
            doneStudent.setText("ملاحظتك: " + r.note);
            doneStudent.setVisibility(View.VISIBLE);
        } else {
            doneStudent.setVisibility(View.GONE);
        }

        endShot.setVisibility(r.photoEnd == null || r.photoEnd.isEmpty()
                ? View.VISIBLE : View.GONE);
        doneOverlay.setVisibility(View.VISIBLE);

        Anim.popIn(doneTitle, 40L);
        Anim.fadeUp(doneRank, 120L);
        Anim.popIn(doneClean, 160L);
        Anim.popIn(photoRow, 200L);
        Anim.fadeUp(doneSub, 280L);
        Anim.fadeUp(doneNote, 340L);
        Anim.fadeUp(doneCoach, 360L);
        Anim.fadeUp(doneStudent, 370L);
        Anim.fadeUp(endShot, 400L);
        Anim.fadeUp(findViewById(R.id.doneBtn), 460L);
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
            Bitmap b2 = Photos.load(this, pendingShot, 320);
            if (b2 != null) afterShot.setImageBitmap(b2);
            afterLabel.setText("AFTER " + Store.hourLabel(System.currentTimeMillis()));
            Anim.bump(photoRow);
            reviewRec.sysNote = Achieve.note(store, reviewRec);
            store.save(reviewRec);
            doneNote.setText(reviewRec.sysNote);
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
