package com.ilzam.study;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** أرشيف الإثبات: كل جلسة بصورة، مرتبة بالأيام. */
public class ProofActivity extends Activity {

    private LinearLayout list;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_proof);
        Ui.chrome(this);

        findViewById(R.id.back).setOnClickListener(v -> finish());
        list = findViewById(R.id.list);
        build();
    }

    private void build() {
        Store s = Store.get(this);
        List<Store.Rec> all = new ArrayList<>(s.recs());
        Collections.sort(all, new Comparator<Store.Rec>() {
            @Override
            public int compare(Store.Rec a, Store.Rec b) {
                return Long.compare(b.start, a.start);
            }
        });

        int totalMin = 0;
        for (Store.Rec r : all) if (!r.failed) totalMin += r.doneMin;

        TextView stats = findViewById(R.id.stats);
        stats.setText(all.size() + " جلسة · " + Ui.span(totalMin) + " إجمالًا · أفضل سلسلة "
                + s.bestStreak() + " يوم · " + s.breaks() + " كسر للقفل");

        if (all.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("ما في جلسات بعد. أول صورة لمكتبك بتبدأ السجل.");
            empty.setTextColor(Ui.DIM);
            empty.setTextSize(13);
            empty.setTypeface(Ui.body());
            empty.setLineSpacing(Ui.dp(this, 3), 1f);
            list.addView(empty);
            return;
        }

        Map<String, List<Store.Rec>> byDay = new LinkedHashMap<>();
        for (Store.Rec r : all) {
            String k = r.date == null ? "" : r.date;
            if (!byDay.containsKey(k)) byDay.put(k, new ArrayList<>());
            byDay.get(k).add(r);
        }

        int shown = 0;
        for (Map.Entry<String, List<Store.Rec>> e : byDay.entrySet()) {
            if (shown > 120) break;

            int dayMin = 0;
            for (Store.Rec r : e.getValue()) if (!r.failed) dayMin += r.doneMin;

            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 8));

            TextView label = new TextView(this);
            label.setText(Store.dayLabel(e.getKey()));
            label.setTextColor(Ui.TEXT);
            label.setTextSize(13);
            label.setTypeface(Ui.bodyMed());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            label.setLayoutParams(lp);
            head.addView(label);

            TextView sum = new TextView(this);
            sum.setText(Ui.span(dayMin));
            sum.setTextColor(Ui.ACCENT);
            sum.setTextSize(11);
            sum.setTypeface(Ui.mono());
            head.addView(sum);

            list.addView(head);

            for (Store.Rec r : e.getValue()) {
                list.addView(row(r));
                shown++;
            }
        }
    }

    private View row(final Store.Rec r) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_card);
        row.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = Ui.dp(this, 6);
        row.setLayoutParams(rlp);

        String photoName = r.photo2 != null && !r.photo2.isEmpty() ? r.photo2 : r.photo;
        Bitmap bmp = Photos.load(this, photoName, 180);

        ImageView iv = new ImageView(this);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56));
        ilp.setMarginEnd(Ui.dp(this, 12));
        iv.setLayoutParams(ilp);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (bmp != null) {
            iv.setImageBitmap(bmp);
        } else {
            iv.setBackgroundColor(0xFF221E19);
        }
        row.addView(iv);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView t1 = new TextView(this);
        t1.setText(Store.hourLabel(r.start) + "  ·  "
                + (r.failed ? "فاشلة" : Ui.span(r.doneMin)));
        t1.setTextColor(r.failed ? Ui.DANGER : Ui.TEXT);
        t1.setTextSize(13);
        t1.setTypeface(Ui.bodyMed());
        col.addView(t1);

        TextView t2 = new TextView(this);
        String meta = "خطط " + Ui.span(r.plannedMin);
        if (r.exits > 0) meta += " · خرجت " + r.exits;
        if (r.photo2 != null && !r.photo2.isEmpty()) meta += " · صورة تأكيد";
        t2.setText(meta);
        t2.setTextColor(Ui.DIM);
        t2.setTextSize(11);
        t2.setTypeface(Ui.body());
        t2.setPadding(0, Ui.dp(this, 3), 0, 0);
        col.addView(t2);

        row.addView(col);

        TextView mark = new TextView(this);
        mark.setText(r.failed ? "✕" : "✓");
        mark.setTextColor(r.failed ? Ui.DANGER : Ui.OK);
        mark.setTextSize(14);
        mark.setTypeface(Ui.mono());
        row.addView(mark);

        if (bmp != null) {
            final String name = photoName;
            final String caption = Store.dayLabel(r.date) + " · " + Store.hourLabel(r.start);
            iv.setOnClickListener(v -> showPhoto(name, caption));
        }

        return row;
    }

    private void showPhoto(String name, String caption) {
        Bitmap bmp = Photos.load(this, name, 1400);
        if (bmp == null) return;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_card);
        box.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));

        ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setImageBitmap(bmp);
        box.addView(iv);

        TextView t = new TextView(this);
        t.setText(caption);
        t.setTextColor(Color.parseColor("#9B9182"));
        t.setTextSize(11);
        t.setTypeface(Ui.mono());
        t.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        box.addView(t);

        AlertDialog d = new AlertDialog.Builder(this).setView(box).create();
        d.show();
        if (d.getWindow() != null) d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
    }
}
