package com.ilzam.study;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

/** إحصائيات صادقة: وقت، التزام، إنجاز حقيقي، ووين بيروح الوقت. */
public class StatsActivity extends Activity {

    private Store store;
    private LinearLayout list;
    private TextView headline;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_stats);
        Ui.chrome(this);
        store = Store.get(this);

        findViewById(R.id.back).setOnClickListener(v -> finish());
        list = findViewById(R.id.list);
        headline = findViewById(R.id.headline);
        build();
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
    }

    private void build() {
        list.removeAllViews();

        int[] week = store.last7();
        int total = 0;
        for (int v : week) total += v;
        int active = 0;
        for (int v : week) if (v > 0) active++;

        headline.setText(total + " دقيقة بآخر ٧ أيام · "
                + store.successCount() + " جلسة ناجحة · "
                + store.points() + " نقطة");

        // ---------------------------------------------------------- الأسبوع
        section("آخر ٧ أيام");
        LinearLayout chart = new LinearLayout(this);
        chart.setOrientation(LinearLayout.HORIZONTAL);
        chart.setGravity(Gravity.BOTTOM);
        chart.setBackgroundResource(R.drawable.bg_card);
        chart.setPadding(Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 10));
        int max = 1;
        for (int v : week) if (v > max) max = v;
        String[] keys = store.last7Keys();
        String today = Store.dayKey();

        for (int i = 0; i < 7; i++) {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            clp.setMarginEnd(i < 6 ? Ui.dp(this, 4) : 0);
            col.setLayoutParams(clp);

            TextView val = new TextView(this);
            val.setText(week[i] == 0 ? "" : String.valueOf(week[i]));
            val.setTextSize(8.5f);
            val.setTypeface(Ui.mono());
            val.setTextColor(Ui.DIM);
            val.setGravity(Gravity.CENTER);
            col.addView(val);

            View bar = new View(this);
            int h = Ui.dp(this, 3) + (int) (Ui.dp(this, 92) * (week[i] / (float) max));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    Ui.dp(this, 14), h);
            blp.bottomMargin = Ui.dp(this, 6);
            bar.setLayoutParams(blp);
            bar.setBackgroundColor(keys[i].equals(today) ? Ui.ACCENT
                    : week[i] == 0 ? Ui.LINE : 0xFFBFB5A2);
            col.addView(bar);
            Anim.growUp(bar, 40L * i);

            TextView day = new TextView(this);
            day.setText(Store.shortDay(keys[i]));
            day.setTextSize(8.5f);
            day.setTypeface(Ui.mono());
            day.setTextColor(Ui.DIM);
            day.setGravity(Gravity.CENTER);
            day.setSingleLine(true);
            col.addView(day);

            chart.addView(col);
        }
        list.addView(chart);

        row("المجموع", Ui.span(total) + "  ≈ " + fmtHours(total), Ui.TEXT);
        row("المعدل اليومي", Ui.span(Math.round(total / 7f)), Ui.TEXT);
        row("أيام فيها دراسة", active + " من ٧", Ui.TEXT);

        // ---------------------------------------------------------- الجلسات
        section("الجلسات والالتزام");
        int okCount = store.successCount();
        int failCount = store.failCount();
        row("جلسات ناجحة", String.valueOf(okCount), Ui.OK);
        row("جلسات فاشلة", String.valueOf(failCount), failCount > 0 ? Ui.DANGER : Ui.DIM);
        row("معدل الخروج", store.exitRatePct() + "٪ من الجلسات فيها خروج", Ui.TEXT);
        row("إجمالي الخروجات", String.valueOf(store.totalExits()), Ui.TEXT);
        row("محاولات كسر مسجلة", String.valueOf(store.attempts()), store.attempts() > 0 ? Ui.WARN : Ui.DIM);
        row("كسر القفل بالضغط", store.breaks() + " مرة · " + Ui.span(store.breakMinutes()) + " ضايعة", Ui.TEXT);
        row("دين دراسي", store.debt() > 0 ? Ui.span(store.debt()) + " على الجلسة الجاية" : "ولا شي",
                store.debt() > 0 ? Ui.WARN : Ui.OK);
        row("تلاعب بالساعة", store.tamperedCount() > 0
                ? store.tamperedCount() + " جلسة" : "ما انرصد", store.tamperedCount() > 0 ? Ui.DANGER : Ui.OK);
        row("جلسات ما بتحسب للسلسلة", String.valueOf(store.brokenStreakSessions()), Ui.DIM);
        row("أفضل سلسلة", store.bestStreak() + " يوم", Ui.TEXT);
        row("الرتبة", store.rankName() + " · " + store.points() + " نقطة", Ui.ACCENT);
        row("جلسات نظيفة ١٠٠٪", String.valueOf(store.cleanCount()), Ui.OK);
        row("أكثر يوم إنتاجية", store.bestWeekday(), Ui.TEXT);
        row("أكثر وقت التزامًا", store.bestBucket(), Ui.TEXT);

        // ---------------------------------------------------- لا تكذب على نفسك
        section("لا تكذب على نفسك");
        int answered = store.answeredCount();
        int doneYes = store.answers(0, 1);
        int underYes = store.answers(1, 1);
        row("جلسات قيّمتها", answered + " من " + (okCount + failCount), Ui.TEXT);
        row("أنهيت المطلوب", answered == 0 ? "—"
                : doneYes + " من " + answered + " (" + Math.round(doneYes * 100f / Math.max(1, answered)) + "٪)",
                doneYes * 2 >= answered && answered > 0 ? Ui.OK : Ui.WARN);
        row("فهمت الدرس", answered == 0 ? "—"
                : underYes + " من " + answered, Ui.TEXT);

        List<String> reasons = store.reasons();
        if (!reasons.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < reasons.size(); i++) {
                if (i > 0) sb.append(" · ");
                sb.append(reasons.get(i));
            }
            row("أسباب الفشل", sb.toString(), Ui.DIM);
        }
        if (answered > 0 && doneYes < answered) {
            note("الوقت اللي سجّلته أكبر من الإنجاز اللي اعترفت فيه. "
                    + "جرّب تقصّر الجلسة وتزيد عددها — جلسة ٢٥ دقيقة بإنجاز أحسن من ساعة بلا شي.");
        }

        // ---------------------------------------------------- وين بيروح وقتك
        section("وين بيروح وقتك");
        if (!Usage.hasAccess(this)) {
            card("محتاج صلاحية استخدام التطبيقات",
                    "بتحسب الوقت اللي بتقضيه على تيك توك وإنستغرام في اليوم، وتقارنه بوقت الدراسة. "
                            + "ما في شي مخفي — بتمنحها وبترجعها من إعدادات النظام.",
                    "افتح الإعدادات", v -> Usage.openSettings(this), Ui.WARN);
        } else {
            List<Usage.Entry> top = Usage.today(this, 6);
            if (top.isEmpty()) {
                note("ما في استخدام مسجّل اليوم — أو النظام ما بيرجّع بيانات.");
            } else {
                long distract = 0;
                int studyToday = store.minutesToday();
                for (Usage.Entry e : top) {
                    if (!store.isBlocked(e.pkg)) continue;
                    distract += e.minutes;
                }
                for (Usage.Entry e : top) {
                    row(e.label, e.pkg, Ui.TEXT);
                }
                row("تشتت (تطبيقات محجوبة)", Ui.span((int) distract)
                        + " مقابل " + Ui.span(studyToday) + " دراسة",
                        distract > studyToday ? Ui.DANGER : Ui.OK);
                if (distract > studyToday) {
                    note("التشتت أكبر من الدراسة اليوم. القفل المجدول بيمنع هالشي من السؤال أصلًا.");
                }
            }
        }

        // ---------------------------------------------------- التقرير
        section("تقرير الأسبوع");
        String report = report();
        TextView rv = new TextView(this);
        rv.setText(report);
        rv.setTextSize(12);
        rv.setLineSpacing(Ui.dp(this, 3), 1f);
        rv.setTextColor(Ui.TEXT);
        rv.setBackgroundResource(R.drawable.bg_card);
        rv.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 10);
        rv.setLayoutParams(rlp);
        rv.setTypeface(Ui.mono());
        list.addView(rv);

        TextView copy = new TextView(this);
        copy.setText("انسخ التقرير");
        copy.setTextSize(12);
        copy.setTextColor(Ui.TEXT);
        copy.setGravity(Gravity.CENTER);
        copy.setBackgroundResource(R.drawable.bg_btn_ghost);
        LinearLayout.LayoutParams clp2 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        clp2.topMargin = Ui.dp(this, 8);
        copy.setLayoutParams(clp2);
        final String toCopy = report;
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("تقرير إلزام", toCopy));
                Toast.makeText(this, "اننسخ", Toast.LENGTH_SHORT).show();
            }
        });
        list.addView(copy);

        // ---------------------------------------------------- التحدي
        section("تحدي ٧ أيام");
        if (store.challengeStart().isEmpty() || !store.challengeOn()) {
            card("ابدأ تحدي ٧ أيام",
                    "كل يوم لازم تحقّق حد أدنى " + store.challengeNeed() + " دقيقة. "
                            + "التقدم محسوب من جلساتك الحقيقية، مو من وعد.",
                    "ابدأ التحدي", v -> {
                        store.startChallenge();
                        build();
                    }, Ui.TEXT);
        } else {
            row("تقدمك", store.challengeDoneDays() + " من ٧ أيام", Ui.TEXT);
            card("إعادة التحدي",
                    "بيمسح تقدم التحدي الحالي ويبدأ من اليوم. جلساتك القديمة ما بتنمسح.",
                    "ابدأ من جديد", v -> {
                        store.startChallenge();
                        build();
                    }, Ui.DIM);
        }

        for (int i = 0; i < Math.min(14, list.getChildCount()); i++) {
            Anim.fadeUp(list.getChildAt(i), 20L + i * 26L);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        Anim.stopAll();
    }

    private String report() {
        int[] week = store.last7();
        int total = 0;
        for (int v : week) total += v;
        int answered = store.answeredCount();
        int doneYes = store.answers(0, 1);

        StringBuilder sb = new StringBuilder();
        sb.append("إلزام — تقرير ٧ أيام\n");
        sb.append("——————————————\n");
        sb.append("وقت الدراسة: ").append(fmtHours(total)).append("\n");
        sb.append("الهدف اليومي: ").append(Ui.span(store.goal())).append("\n");
        sb.append("جلسات ناجحة: ").append(store.successCount())
                .append(" · فاشلة: ").append(store.failCount()).append("\n");
        sb.append("معدل الخروج: ").append(store.exitRatePct()).append("٪\n");
        sb.append("محاولات كسر: ").append(store.attempts())
                .append(" · دين: ").append(Ui.span(store.debt())).append("\n");
        sb.append("أكثر يوم: ").append(store.bestWeekday()).append("\n");
        sb.append("أكثر وقت: ").append(store.bestBucket()).append("\n");
        sb.append("السلسلة: ").append(store.streak()).append(" يوم (أفضل: ")
                .append(store.bestStreak()).append(")\n");
        if (answered > 0) {
            sb.append("أنهيت المطلوب في ").append(doneYes).append(" من ")
                    .append(answered).append(" جلسة قيّمتها\n");
        }
        sb.append("النقاط: ").append(store.points()).append("\n");
        sb.append("——————————————\n");
        sb.append("الوقت المحسوب ≠ الإنجاز. الجدول الصادق بيقول لك وين الفرق.");
        return sb.toString();
    }

    private String fmtHours(int minutes) {
        int h = minutes / 60;
        int m = minutes % 60;
        return String.format(Locale.US, "%d:%02d ساعة", h, m);
    }

    // ---------------------------------------------------------------- عناصر

    private void section(String title) {
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(9.5f);
        t.setLetterSpacing(0.26f);
        t.setTypeface(Ui.mono());
        t.setTextColor(Ui.ACCENT);
        t.setPadding(0, Ui.dp(this, 22), 0, Ui.dp(this, 8));
        list.addView(t);
    }

    private void row(String label, String value, int valueColor) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setBackgroundResource(R.drawable.bg_card);
        r.setPadding(Ui.dp(this, 13), Ui.dp(this, 11), Ui.dp(this, 13), Ui.dp(this, 11));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 5);
        r.setLayoutParams(lp);

        TextView l = new TextView(this);
        l.setText(label);
        l.setTextSize(12.5f);
        l.setTextColor(Ui.DIM);
        l.setTypeface(Ui.body());
        LinearLayout.LayoutParams lpl = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        l.setLayoutParams(lpl);
        r.addView(l);

        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(12.5f);
        v.setTextColor(valueColor);
        v.setTypeface(Ui.bodyMed());
        v.setGravity(Gravity.END);
        r.addView(v);

        list.addView(r);
    }

    private void note(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(11.5f);
        t.setLineSpacing(Ui.dp(this, 3), 1f);
        t.setTextColor(Ui.DIM);
        t.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 4));
        list.addView(t);
    }

    private void card(String title, String body, String action, View.OnClickListener click, int titleColor) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_card);
        box.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        box.setLayoutParams(lp);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(13.5f);
        t.setTypeface(Ui.bodyMed());
        t.setTextColor(titleColor);
        box.addView(t);

        TextView b = new TextView(this);
        b.setText(body);
        b.setTextSize(11.5f);
        b.setLineSpacing(Ui.dp(this, 3), 1f);
        b.setTextColor(Ui.DIM);
        b.setPadding(0, Ui.dp(this, 5), 0, 0);
        box.addView(b);

        TextView a = new TextView(this);
        a.setText(action);
        a.setTextSize(11.5f);
        a.setTypeface(Ui.bodyMed());
        a.setTextColor(Ui.ACCENT);
        a.setPadding(0, Ui.dp(this, 10), 0, 0);
        a.setOnClickListener(click);
        box.addView(a);

        list.addView(box);
    }
}
