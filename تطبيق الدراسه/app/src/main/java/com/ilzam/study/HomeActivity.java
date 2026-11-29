package com.ilzam.study;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** الرئيسية: اليوم، الجلسة الحيّة، التحدي، القفل، والإثبات. */
public class HomeActivity extends Activity {

    private static final int REQ_SHOT = 41;

    private final Handler h = new Handler(Looper.getMainLooper());
    private Store store;

    private TextView date;
    private TextView minutes;
    private TextView goalLine;
    private TextView streak;
    private TextView points;
    private TextView rankName;
    private TextView breaks;
    private TextView lockLine;
    private TextView schedLine;
    private TextView proofEmpty;
    private TextView chalLabel;
    private TextView chalStart;
    private TextView activeLine;
    private LinearLayout proofStrip;
    private LinearLayout chalStrip;
    private View a11yCard;
    private View activeCard;
    private Bar bar;

    private String pendingShot;
    private int pendingMin = 25;
    private String pendingSubject = "";
    private String pendingLesson = "";
    private boolean pendingStrict = false;
    private boolean reviewShowing = false;
    private boolean entered = false;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            tickUi();
            h.postDelayed(this, 1000L);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_home);
        Ui.chrome(this);

        store = Store.get(this);
        store.sanitize(this);
        store.dropStale();
        Notify.channels(this);
        Alarms.rescheduleAll(this);

        // لو التطبيق انقتل أثناء جلسة وهي كانت بتوقف الإزعاج، رجّع الإعداد الأصلي
        Dnd.restoreIfStale(this);

        date = findViewById(R.id.date);
        minutes = findViewById(R.id.minutes);
        goalLine = findViewById(R.id.goalLine);
        streak = findViewById(R.id.streak);
        points = findViewById(R.id.points);
        rankName = findViewById(R.id.rankName);
        breaks = findViewById(R.id.breaks);
        lockLine = findViewById(R.id.lockLine);
        schedLine = findViewById(R.id.schedLine);
        proofEmpty = findViewById(R.id.proofEmpty);
        proofStrip = findViewById(R.id.proofStrip);
        chalStrip = findViewById(R.id.chalStrip);
        chalLabel = findViewById(R.id.chalLabel);
        chalStart = findViewById(R.id.chalStart);
        activeCard = findViewById(R.id.activeCard);
        activeLine = findViewById(R.id.activeLine);
        a11yCard = findViewById(R.id.a11yCard);
        bar = findViewById(R.id.bar);

        findViewById(R.id.start).setOnClickListener(v -> startSheet());
        findViewById(R.id.lostCard).setOnClickListener(v -> lostDialog());
        findViewById(R.id.lock30).setOnClickListener(v -> startLock(30));
        findViewById(R.id.lock60).setOnClickListener(v -> startLock(60));
        findViewById(R.id.lock120).setOnClickListener(v -> startLock(120));
        findViewById(R.id.openLog).setOnClickListener(v ->
                startActivity(new Intent(this, ProofActivity.class)));
        findViewById(R.id.openStats).setOnClickListener(v ->
                startActivity(new Intent(this, StatsActivity.class)));
        findViewById(R.id.openSettings).setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
        findViewById(R.id.schedCard).setOnClickListener(v ->
                startActivity(new Intent(this, ScheduleActivity.class)));
        activeCard.setOnClickListener(v -> openSession());
        findViewById(R.id.activeGo).setOnClickListener(v -> openSession());
        a11yCard.setOnClickListener(v -> FocusAccessibilityService.openSettings(this));

        chalStart.setOnClickListener(v -> {
            store.startChallenge();
            refresh();
            toast("تحدي ٧ أيام بدأ — " + store.challengeNeed() + " دقيقة باليوم");
        });

        int[] press = {R.id.start, R.id.lock30, R.id.lock60, R.id.lock120,
                R.id.openLog, R.id.openStats, R.id.openSettings,
                R.id.schedCard, R.id.activeCard, R.id.chalStart};
        for (int id : press) {
            View v = findViewById(id);
            if (v != null) Anim.press(v);
        }

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            try {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 9);
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        reviewShowing = false;
        Store.Rec recovered = store.recoverIfExpired();
        if (recovered != null) {
            toast("خلصت جلسة أثناء غيابك — انحسبت كاملة");
        } else if (store.detectSilentKill(120000L)) {
            toast("انقطع التطبيق أثناء الجلسة — انحسبت مخالفة، والوقت محسوب");
        }
        refresh();
        h.post(ticker);
        h.postDelayed(this::showPendingReview, 600L);

        if (!entered) {
            entered = true;
            Anim.stagger(findViewById(R.id.homeList), 50L, 42L);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(ticker);
        Anim.stopAll();
        activeCard.animate().cancel();
    }

    // ---------------------------------------------------------------- عرض

    private void refresh() {
        date.setText(Store.dayLabel(Store.dayKey()));

        // عنوان بطاقة «مالي خلق» مربوط بالحلم
        TextView lostTitle = findViewById(R.id.lostTitle);
        if (lostTitle != null) {
            lostTitle.setText(store.hasDream()
                    ? "مالي خلق؟ " + store.dream() + " بستناك"
                    : "مالي خلق أبدأ");
        }

        int done = store.minutesToday();
        int goal = store.goal();
        Anim.count(minutes, done);
        bar.setProgress(goal > 0 ? done / (float) goal : 0f);
        goalLine.setText(goal > done
                ? "باقي " + (goal - done) + " دقيقة على هدف اليوم · " + Ui.span(goal)
                : "الهدف مكتمل · " + Ui.span(done) + " اليوم");

        Anim.count(streak, store.streak());
        Anim.count(points, store.points());
        Anim.count(breaks, store.attempts());
        rankName.setText(store.rankName() + " · " + Math.round(store.rankProgress() * 100) + "٪"
                + (store.cleanCount() > 0 ? " · " + store.cleanCount() + " نظيفة" : ""));

        a11yCard.setVisibility(FocusAccessibilityService.enabled(this) ? View.GONE : View.VISIBLE);

        refreshChallenge();
        buildProof();
        tickUi();
    }

    private void refreshChallenge() {
        chalStrip.removeAllViews();
        String start = store.challengeStart();
        boolean on = store.challengeOn() && !start.isEmpty();

        if (!on) {
            chalStart.setVisibility(View.VISIBLE);
            chalLabel.setText("٧ أيام · حد أدنى " + store.challengeNeed() + " دقيقة باليوم");
            for (int i = 0; i < 7; i++) {
                TextView cell = new TextView(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                        Ui.dp(this, 34), 1f);
                lp.setMarginEnd(i < 6 ? Ui.dp(this, 6) : 0);
                cell.setLayoutParams(lp);
                cell.setBackgroundResource(R.drawable.bg_btn_ghost);
                cell.setGravity(Gravity.CENTER);
                cell.setText("·");
                cell.setTextColor(Ui.LINE);
                cell.setTextSize(11);
                cell.setTypeface(Ui.mono());
                chalStrip.addView(cell);
            }
            return;
        }

        chalStart.setVisibility(View.GONE);
        int[] cells = store.challengeCells();
        int doneDays = store.challengeDoneDays();
        chalLabel.setText(doneDays + " من ٧ · "
                + (store.debt() > 0 ? store.debt() + " د دين" : "كمّل"));

        for (int i = 0; i < 7; i++) {
            TextView cell = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    Ui.dp(this, 34), 1f);
            lp.setMarginEnd(i < 6 ? Ui.dp(this, 6) : 0);
            cell.setLayoutParams(lp);
            cell.setGravity(Gravity.CENTER);
            cell.setText(Store.shortDay(Store.addDays(start, i)));
            cell.setTextSize(9.5f);
            cell.setTypeface(Ui.mono());
            cell.setSingleLine(true);

            if (cells[i] == 1) {
                cell.setBackgroundResource(R.drawable.bg_btn_primary);
                cell.setTextColor(Ui.BG);
            } else if (cells[i] == 3) {
                cell.setBackgroundResource(R.drawable.chip_state);
                cell.setTextColor(Ui.ACCENT);
            } else if (cells[i] == 2) {
                cell.setBackgroundResource(R.drawable.bg_btn_ghost);
                cell.setTextColor(Ui.LINE);
            } else {
                cell.setBackgroundResource(R.drawable.bg_btn_ghost);
                cell.setTextColor(Ui.DANGER);
            }
            chalStrip.addView(cell);
        }
    }

    private void buildProof() {
        proofStrip.removeAllViews();
        List<Store.Rec> today = store.todayRecs();
        int shown = 0;
        for (Store.Rec r : today) {
            String shot = (r.photoEnd != null && !r.photoEnd.isEmpty()) ? r.photoEnd : r.photo;
            if (shot == null || shot.isEmpty()) continue;
            Bitmap bmp = Photos.load(this, shot, 220);
            if (bmp == null) continue;

            FrameLayout cell = new FrameLayout(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 72));
            lp.setMarginEnd(Ui.dp(this, 8));
            cell.setLayoutParams(lp);
            cell.setBackgroundResource(R.drawable.bg_card);
            int p2 = Ui.dp(this, 2);
            cell.setPadding(p2, p2, p2, p2);

            ImageView iv = new ImageView(this);
            iv.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(bmp);
            cell.addView(iv);

            if (r.failed) {
                TextView tag = new TextView(this);
                tag.setText("✕");
                tag.setTextColor(Color.WHITE);
                tag.setBackgroundColor(0xCCE5573F);
                tag.setTextSize(9);
                tag.setGravity(Gravity.CENTER);
                tag.setTypeface(Ui.mono());
                tag.setLayoutParams(new FrameLayout.LayoutParams(
                        Ui.dp(this, 15), Ui.dp(this, 15), Gravity.END | Gravity.TOP));
                cell.addView(tag);
            }

            final String name = shot;
            final String caption = Store.hourLabel(r.start) + " · " + Ui.span(r.doneMin);
            cell.setOnClickListener(v -> showPhoto(name, caption));
            proofStrip.addView(cell);
            shown++;
        }
        proofEmpty.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
    }

    private void tickUi() {
        Store.Active a = store.active();
        if (a != null) {
            long left = store.sessionLeft();
            if (left > 0L) {
                activeCard.setVisibility(View.VISIBLE);
                String subj = a.subject == null || a.subject.isEmpty() ? "دراسة" : a.subject;
                activeLine.setText(store.isPaused()
                        ? "موقوف · " + subj + " · ارجع للدراسة"
                        : "باقي " + Ui.clock(left) + " · " + subj
                        + (a.strict ? " · صارم" : "") + " · خروج " + a.exits);
            } else {
                activeCard.setVisibility(View.GONE);
            }
        } else {
            activeCard.setVisibility(View.GONE);
        }

        Store.Win w = store.currentWindow();
        if (w != null) {
            schedLine.setText("شغّال هلق — باقي " + Ui.clock(store.lockLeft())
                    + " · " + Store.winLabel(w));
            schedLine.setTextColor(Ui.ACCENT);
        } else {
            List<Store.Win> ws = store.windows();
            if (ws.isEmpty()) {
                schedLine.setText("ما في جدول. ضيف نافذة (مثلًا ٧–١٠ مساءً كل يوم).");
                schedLine.setTextColor(Ui.DIM);
            } else {
                Store.Win f = ws.get(0);
                String label = f.label == null || f.label.isEmpty() ? "قفل" : f.label;
                schedLine.setText(ws.size() + " نافذة · " + label + " " + Store.winLabel(f)
                        + " · " + Store.daysLabel(f.days));
                schedLine.setTextColor(Ui.DIM);
            }
        }

        if (store.manualLocked()) {
            lockLine.setText("مقفل يدويًا — باقي " + Ui.clock(store.lockLeft())
                    + "  ·  " + store.blockedLabel());
            lockLine.setTextColor(Ui.ACCENT);
        } else if (store.blockedCount() == 0) {
            lockLine.setText("ما في تطبيقات محددة. إفتح «الإعدادات ← التطبيقات المحجوبة».");
            lockLine.setTextColor(Ui.WARN);
        } else {
            lockLine.setText("جاهز · " + store.blockedLabel()
                    + (store.strictNow() ? " · وضع صارم" : ""));
            lockLine.setTextColor(Ui.DIM);
        }
    }

    private void showPendingReview() {
        if (reviewShowing) return;
        String pending = store.pendingReview();
        if (pending.isEmpty()) return;
        Store.Rec r = store.byId(pending);
        if (r == null) {
            store.clearPendingReview();
            return;
        }
        reviewShowing = true;
        Review.show(this, r, () -> {
            store.clearPendingReview();
            reviewShowing = false;
            refresh();
        });
    }

    // ---------------------------------------------------------------- جلسة

    private void openSession() {
        startActivity(new Intent(this, SessionActivity.class));
    }

    private void startLock(int m) {
        store.lock(m);
        tickUi();
        toast("السوشال مقفل " + Ui.span(m));
        if (store.blockedCount() == 0) {
            new AlertDialog.Builder(this)
                    .setTitle("ما في تطبيقات محددة")
                    .setMessage("القفل شغّال، بس ما رح يحجب شي لحد ما تختار تطبيقات السوشال.")
                    .setNegativeButton("لاحقًا", null)
                    .setPositiveButton("اختار تطبيقات", (d, w) ->
                            startActivity(new Intent(this, BlockPickerActivity.class)))
                    .show();
        }
    }

    private void startSheet() {
        List<String> subjects = store.subjects();
        final String[] chosen = {subjects.isEmpty() ? "دراسة" : subjects.get(0)};
        final boolean[] strict = {false};
        final int[] chosenMin = {25};

        // ملخص سريع قبل البدء: المدة + المادة + الوضع + الدين
        final TextView summary = new TextView(this);
        summary.setTextSize(11.5f);
        summary.setLineSpacing(Ui.dp(this, 2), 1f);
        summary.setTextColor(Ui.ACCENT);
        summary.setPadding(0, Ui.dp(this, 10), 0, 0);

        final Runnable upd = new Runnable() {
            @Override
            public void run() {
                int d = Math.min(20, store.debt());
                int total = chosenMin[0] + d;
                summary.setText("رح تدرس " + Ui.span(total)
                        + (d > 0 ? " (" + chosenMin[0] + " + " + d + " دين)" : "")
                        + " · " + chosen[0] + (strict[0] ? " · صارم" : ""));
            }
        };

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(this, 22), Ui.dp(this, 20), Ui.dp(this, 22), Ui.dp(this, 18));
        content.setBackgroundResource(R.drawable.bg_card);

        TextView mono = new TextView(this);
        mono.setText("NEW SESSION");
        mono.setTextSize(10);
        mono.setLetterSpacing(0.3f);
        mono.setTypeface(Ui.mono());
        mono.setTextColor(Ui.ACCENT);
        content.addView(mono);

        TextView title = new TextView(this);
        title.setText("شنو رح تدرس؟");
        title.setTextSize(21);
        title.setTypeface(Ui.bodyMed());
        title.setTextColor(Ui.TEXT);
        title.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 12));
        content.addView(title);

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        final LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        for (String sub : subjects) {
            TextView c = Ui.chip(this, sub, 12f);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 40));
            lp.setMarginEnd(Ui.dp(this, 6));
            c.setLayoutParams(lp);
            c.setSelected(sub.equals(chosen[0]));
            c.setOnClickListener(v -> {
                chosen[0] = sub;
                for (int i = 0; i < chips.getChildCount(); i++) {
                    View ch = chips.getChildAt(i);
                    ch.setSelected(ch == v);
                }
                upd.run();
            });
            chips.addView(c);
        }
        hsv.addView(chips);
        content.addView(hsv);

        EditText lesson = new EditText(this);
        lesson.setHint("الدرس / الوحدة / الصفحة");
        lesson.setSingleLine(true);
        lesson.setBackgroundResource(R.drawable.bg_btn_ghost);
        lesson.setTextColor(Ui.TEXT);
        lesson.setHintTextColor(Ui.DIM);
        lesson.setTextSize(13f);
        int pad = Ui.dp(this, 12);
        lesson.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 46));
        llp.topMargin = Ui.dp(this, 10);
        lesson.setLayoutParams(llp);
        content.addView(lesson);

        TextView durLabel = new TextView(this);
        durLabel.setText("المدة");
        durLabel.setTextSize(10);
        durLabel.setLetterSpacing(0.24f);
        durLabel.setTypeface(Ui.mono());
        durLabel.setTextColor(Ui.DIM);
        durLabel.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 8));
        content.addView(durLabel);

        final java.util.List<TextView> durChips = new java.util.ArrayList<>();
        final int[][] durRows = {{10, 15, 25}, {45, 60, 90}};
        for (int r = 0; r < durRows.length; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            if (r > 0) {
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                rlp.topMargin = Ui.dp(this, 6);
                row.setLayoutParams(rlp);
            }
            for (int i = 0; i < durRows[r].length; i++) {
                final int m = durRows[r][i];
                TextView c = Ui.chip(this, m + " د", 13f);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1f);
                if (i < durRows[r].length - 1) lp.setMarginEnd(Ui.dp(this, 6));
                c.setLayoutParams(lp);
                c.setTag(m);
                c.setSelected(m == chosenMin[0]);
                c.setOnClickListener(v -> {
                    chosenMin[0] = m;
                    for (TextView t : durChips) {
                        t.setSelected(t.getTag() instanceof Integer
                                && ((Integer) t.getTag()) == m);
                    }
                    upd.run();
                });
                durChips.add(c);
                row.addView(c);
            }
            content.addView(row);
        }

        TextView customDur = Ui.chip(this, "وقت مخصص", 12.5f);
        LinearLayout.LayoutParams cdlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        cdlp.topMargin = Ui.dp(this, 6);
        customDur.setLayoutParams(cdlp);
        content.addView(customDur);
        customDur.setOnClickListener(v -> customDuration(chosenMin, durChips, customDur, upd));

        TextView strictChip = Ui.chip(this, "الوضع الصارم", 12f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        slp.topMargin = Ui.dp(this, 14);
        strictChip.setLayoutParams(slp);
        content.addView(strictChip);

        TextView strictNote = new TextView(this);
        strictNote.setTextSize(11.5f);
        strictNote.setLineSpacing(Ui.dp(this, 2), 1f);
        strictNote.setTextColor(Ui.DIM);
        strictNote.setPadding(0, Ui.dp(this, 6), 0, 0);
        strictNote.setText("ما بتقدر تستسلم قبل نص الوقت، وكل محاولة تنحسب.");
        content.addView(strictNote);

        strictChip.setOnClickListener(v -> {
            strict[0] = !strict[0];
            strictChip.setSelected(strict[0]);
            strictNote.setTextColor(strict[0] ? Ui.ACCENT : Ui.DIM);
            upd.run();
            Anim.bump(strictChip);
        });

        content.addView(summary);
        upd.run();

        TextView go = new TextView(this);
        go.setText("صوّر وابدأ");
        go.setGravity(Gravity.CENTER);
        go.setTextSize(15);
        go.setTypeface(Ui.bodyMed());
        go.setTextColor(Ui.BG);
        go.setBackgroundResource(R.drawable.bg_btn_primary);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 54));
        glp.topMargin = Ui.dp(this, 18);
        go.setLayoutParams(glp);
        content.addView(go);

        TextView cancel = new TextView(this);
        cancel.setText("إلغاء");
        cancel.setTextColor(Ui.DIM);
        cancel.setTextSize(12);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(0, Ui.dp(this, 12), 0, 0);
        content.addView(cancel);

        ScrollView sc = new ScrollView(this);
        sc.addView(content);
        final AlertDialog dialog = new AlertDialog.Builder(this).setView(sc).create();

        cancel.setOnClickListener(v -> dialog.dismiss());
        go.setOnClickListener(v -> {
            dialog.dismiss();
            pendingSubject = chosen[0];
            pendingLesson = lesson.getText() == null ? "" : lesson.getText().toString().trim();
            pendingStrict = strict[0];
            shoot(chosenMin[0]);
        });

        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            int wpx = getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 40);
            int hpx = (int) (getResources().getDisplayMetrics().heightPixels * 0.86f);
            dialog.getWindow().setLayout(wpx, hpx);
        }
        Anim.stagger(content, 30L, 30L);
        Anim.press(go);
        Anim.press(cancel);
    }

    private void customDuration(final int[] chosenMin, final java.util.List<TextView> chips,
                                final TextView custom, final Runnable upd) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, pad, pad, Ui.dp(this, 8));

        TextView title = new TextView(this);
        title.setText("وقت مخصص");
        title.setTextSize(17);
        title.setTypeface(Ui.bodyMed());
        title.setTextColor(Ui.TEXT);
        box.addView(title);

        TextView hint = new TextView(this);
        hint.setText("من 1 لـ 360 دقيقة. اكتب المدة اللي بتناسبك.");
        hint.setTextSize(11.5f);
        hint.setTextColor(Ui.DIM);
        hint.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 12));
        box.addView(hint);

        final EditText in = new EditText(this);
        in.setInputType(InputType.TYPE_CLASS_NUMBER);
        in.setText(String.valueOf(chosenMin[0]));
        in.setTextSize(17f);
        in.setTypeface(Ui.mono());
        in.setGravity(Gravity.CENTER);
        in.setTextColor(Ui.TEXT);
        in.setBackgroundResource(R.drawable.bg_btn_ghost);
        in.setPadding(Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        box.addView(in);

        TextView ok = new TextView(this);
        ok.setText("اعتمد المدة");
        ok.setGravity(Gravity.CENTER);
        ok.setTextSize(14);
        ok.setTypeface(Ui.bodyMed());
        ok.setTextColor(Ui.BG);
        ok.setBackgroundResource(R.drawable.bg_btn_primary);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 50));
        olp.topMargin = Ui.dp(this, 16);
        ok.setLayoutParams(olp);
        box.addView(ok);

        TextView cancel = new TextView(this);
        cancel.setText("إلغاء");
        cancel.setTextColor(Ui.DIM);
        cancel.setTextSize(12);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(0, Ui.dp(this, 12), 0, 0);
        box.addView(cancel);

        final AlertDialog d = new AlertDialog.Builder(this).setView(box).create();

        ok.setOnClickListener(v -> {
            String raw = in.getText() == null ? "" : in.getText().toString().trim();
            int val;
            try {
                val = Integer.parseInt(raw);
            } catch (Exception e) {
                val = -1;
            }
            if (val < 1 || val > 360) {
                in.setError("أدخل رقم من 1 لـ 360");
                return;
            }
            chosenMin[0] = val;
            for (TextView t : chips) t.setSelected(false);
            custom.setText("مخصص · " + val + " د");
            custom.setSelected(true);
            upd.run();
            d.dismiss();
        });
        cancel.setOnClickListener(v -> d.dismiss());
        d.show();
    }

    /** «مالي خلق»: رسالة على الحلم + مقولة، وبعدها ١٠ دقايق لكسر الجمود. */
    private void lostDialog() {
        Motivation.Msg m = store.coach(Motivation.LOST);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, pad, pad, Ui.dp(this, 8));

        TextView tag = new TextView(this);
        tag.setText("NO MOTIVATION");
        tag.setTypeface(Ui.mono());
        tag.setLetterSpacing(0.34f);
        tag.setTextSize(9.5f);
        tag.setTextColor(Ui.ACCENT);
        box.addView(tag);

        TextView title = new TextView(this);
        title.setText("مالي خلق. تعال نحكي.");
        title.setTextSize(18);
        title.setTypeface(Ui.bodyMed());
        title.setTextColor(Ui.TEXT);
        title.setPadding(0, Ui.dp(this, 6), 0, 0);
        box.addView(title);

        TextView msg = new TextView(this);
        msg.setText(m.text);
        msg.setTextSize(14.5f);
        msg.setLineSpacing(Ui.dp(this, 5), 1f);
        msg.setTextColor(Ui.TEXT);
        msg.setPadding(0, Ui.dp(this, 14), 0, 0);
        box.addView(msg);

        TextView dreamLine = new TextView(this);
        dreamLine.setText("حلمك: " + store.dream());
        dreamLine.setTextSize(11.5f);
        dreamLine.setTextColor(Ui.DIM);
        dreamLine.setPadding(0, Ui.dp(this, 10), 0, 0);
        box.addView(dreamLine);

        TextView go = new TextView(this);
        go.setText("١٠ دقائق — ابدأ الآن");
        go.setGravity(Gravity.CENTER);
        go.setTextSize(14);
        go.setTypeface(Ui.bodyMed());
        go.setTextColor(Ui.BG);
        go.setBackgroundResource(R.drawable.bg_btn_primary);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 50));
        glp.topMargin = Ui.dp(this, 16);
        go.setLayoutParams(glp);
        box.addView(go);

        TextView cancel = new TextView(this);
        cancel.setText("بعدين");
        cancel.setTextColor(Ui.DIM);
        cancel.setTextSize(12);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(0, Ui.dp(this, 12), 0, 0);
        box.addView(cancel);

        final AlertDialog d = new AlertDialog.Builder(this).setView(box).create();
        go.setOnClickListener(v -> {
            d.dismiss();
            quickStart(10);
        });
        cancel.setOnClickListener(v -> d.dismiss());
        d.show();
    }

    private void quickStart(int minutes) {
        List<String> subs = store.subjects();
        pendingSubject = subs.isEmpty() ? "دراسة" : subs.get(0);
        pendingLesson = "";
        pendingStrict = false;
        shoot(minutes);
    }

    private void shoot(int minutes) {
        pendingMin = minutes;
        pendingShot = Photos.newName();
        try {
            startActivityForResult(Capture.intent(this, pendingShot), REQ_SHOT);
        } catch (Exception e) {
            pendingShot = null;
            toast("ما لقيت تطبيق كاميرا على الجهاز");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_SHOT) return;

        String name = pendingShot;
        pendingShot = null;
        if (name == null) return;

        boolean ok = res == RESULT_OK && Capture.saved(this, name);
        if (!ok && data != null && data.getExtras() != null) {
            Object o = data.getExtras().get("data");
            if (o instanceof Bitmap) {
                try (java.io.FileOutputStream out =
                             new java.io.FileOutputStream(Photos.file(this, name))) {
                    ((Bitmap) o).compress(Bitmap.CompressFormat.JPEG, 90, out);
                    ok = true;
                } catch (Exception ignored) {
                }
            }
        }

        if (!ok) {
            toast("ما في صورة — الجلسة ما بتبدأ بدونها");
            return;
        }

        Intent s = new Intent(this, SessionActivity.class);
        s.putExtra(SessionActivity.EXTRA_MIN, pendingMin);
        s.putExtra(SessionActivity.EXTRA_PHOTO, name);
        s.putExtra(SessionActivity.EXTRA_SUBJECT, pendingSubject);
        s.putExtra(SessionActivity.EXTRA_LESSON, pendingLesson);
        s.putExtra(SessionActivity.EXTRA_STRICT, pendingStrict);
        startActivity(s);
    }

    // ---------------------------------------------------------------- صورة

    private void showPhoto(String name, String caption) {
        Bitmap bmp = Photos.load(this, name, 1400);
        if (bmp == null) {
            toast("الصورة مو موجودة");
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_card);
        int p = Ui.dp(this, 10);
        box.setPadding(p, p, p, p);

        ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setImageBitmap(bmp);
        box.addView(iv);

        TextView t = new TextView(this);
        t.setText(caption);
        t.setTextColor(Ui.DIM);
        t.setTextSize(11);
        t.setTypeface(Ui.mono());
        t.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        box.addView(t);

        AlertDialog d = new AlertDialog.Builder(this).setView(box).create();
        d.show();
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
    }

    private void toast(String m) {
        Toast.makeText(this, m, Toast.LENGTH_SHORT).show();
    }
}
