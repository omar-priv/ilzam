package com.ilzam.study;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * سجل زمني بسيط: كل جلسة بسطر — الوقت، المادة، والمدة.
 * بلا جداول ولا مقارنات — بس شو عملت وإيمتى.
 */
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

        list = findViewById(R.id.list);
        headline = findViewById(R.id.headline);
        View back = findViewById(R.id.back);
        back.setOnClickListener(v -> finish());
        Anim.press(back);
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
    }

    @Override
    protected void onPause() {
        super.onPause();
        Anim.stopAll();
    }

    private void build() {
        list.removeAllViews();

        headline.setText("اليوم " + Ui.span(store.minutesToday())
                + " · الأسبوع " + Ui.span(weekTotal())
                + " · " + store.rankName());

        List<Store.Rec> all = new ArrayList<>(store.recs());
        Collections.sort(all, new Comparator<Store.Rec>() {
            @Override
            public int compare(Store.Rec a, Store.Rec b) {
                return Long.compare(b.start, a.start);
            }
        });

        if (all.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("ما في جلسات بعد.\nأول جلسة بتبدأ بصورة لمكتبك، وبتنحفظ هون.");
            empty.setTextColor(Ui.DIM);
            empty.setTextSize(12.5f);
            empty.setLineSpacing(Ui.dp(this, 4), 1f);
            list.addView(empty);
            return;
        }

        Map<String, List<Store.Rec>> byDay = new LinkedHashMap<>();
        for (Store.Rec r : all) {
            String k = r.date == null ? "" : r.date;
            if (!byDay.containsKey(k)) byDay.put(k, new ArrayList<Store.Rec>());
            byDay.get(k).add(r);
        }

        int shown = 0;
        for (Map.Entry<String, List<Store.Rec>> e : byDay.entrySet()) {
            if (shown >= 80) break;

            int dayMin = 0;
            for (Store.Rec r : e.getValue()) if (r.finished && !r.failed) dayMin += r.doneMin;

            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 6));

            TextView label = new TextView(this);
            label.setText(Store.dayLabel(e.getKey()));
            label.setTextColor(Ui.TEXT);
            label.setTextSize(12.5f);
            label.setTypeface(Ui.bodyMed());
            label.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            head.addView(label);

            TextView sum = new TextView(this);
            sum.setText(dayMin > 0 ? Ui.span(dayMin) : "—");
            sum.setTextColor(Ui.ACCENT);
            sum.setTextSize(10.5f);
            sum.setTypeface(Ui.mono());
            head.addView(sum);

            list.addView(head);

            for (Store.Rec r : e.getValue()) {
                list.addView(row(r));
                shown++;
            }
        }

        for (int i = 0; i < Math.min(16, list.getChildCount()); i++) {
            Anim.fadeUp(list.getChildAt(i), 20L + i * 24L);
        }
    }

    private View row(Store.Rec r) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));

        TextView time = new TextView(this);
        time.setText(Store.hourLabel(r.start));
        time.setTextColor(Ui.DIM);
        time.setTextSize(10.5f);
        time.setTypeface(Ui.mono());
        time.setPadding(0, 0, Ui.dp(this, 10), 0);
        row.addView(time);

        View dot = new View(this);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Ui.dp(this, 6), Ui.dp(this, 6));
        dlp.setMarginEnd(Ui.dp(this, 10));
        dot.setLayoutParams(dlp);
        dot.setBackgroundResource(r.failed ? R.drawable.sq_off : R.drawable.sq_accent);
        row.addView(dot);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(this);
        String subj = r.subject == null || r.subject.isEmpty() ? "دراسة" : r.subject;
        String les = r.lesson == null ? "" : r.lesson;
        title.setText(les.isEmpty() ? subj : subj + " — " + les);
        title.setTextColor(r.failed ? Ui.DANGER : Ui.TEXT);
        title.setTextSize(13f);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(title);

        StringBuilder meta = new StringBuilder();
        if (r.failed) meta.append("فاشلة · ").append(Ui.span(r.doneMin));
        else meta.append(Ui.span(r.doneMin));
        if (r.exits > 0) meta.append(" · خروج ").append(r.exits);
        if (r.tampered) meta.append(" · تلاعب");
        TextView metaView = new TextView(this);
        metaView.setText(meta.toString());
        metaView.setTextColor(Ui.DIM);
        metaView.setTextSize(10f);
        metaView.setPadding(0, Ui.dp(this, 1), 0, 0);
        col.addView(metaView);

        row.addView(col);

        TextView mark = new TextView(this);
        mark.setText(r.failed ? "✕" : "✓");
        mark.setTextColor(r.failed ? Ui.DANGER : Ui.OK);
        mark.setTextSize(12);
        mark.setTypeface(Ui.mono());
        row.addView(mark);

        return row;
    }

    private int weekTotal() {
        int t = 0;
        for (int v : store.last7()) t += v;
        return t;
    }
}
