package com.ilzam.study;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** نوافذ القفل المجدولة: قفل تلقائي + وضع الامتحان. */
public class ScheduleActivity extends Activity {

    private Store store;
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_schedule);
        Ui.chrome(this);
        store = Store.get(this);

        findViewById(R.id.back).setOnClickListener(v -> finish());
        list = findViewById(R.id.list);
        findViewById(R.id.add).setOnClickListener(v -> editWindow(null));
        build();
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
    }

    private void build() {
        list.removeAllViews();
        List<Store.Win> windows = store.windows();

        if (windows.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("ما في نوافذ بعد.\n\nمثال: «مساء» 19:00 → 21:30 كل يوم، صارم.\n"
                    + "بهالوقت بينحجب السوشال تلقائيًا، ولو فتحت تطبيق محجوب بتطلع شاشة القفل.");
            empty.setTextColor(Ui.DIM);
            empty.setTextSize(12.5f);
            empty.setLineSpacing(Ui.dp(this, 4), 1f);
            list.addView(empty);
            return;
        }

        for (final Store.Win w : windows) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.bg_card);
            card.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(this, 8);
            card.setLayoutParams(lp);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            TextView name = new TextView(this);
            name.setText(w.label == null || w.label.isEmpty() ? "نافذة" : w.label);
            name.setTextSize(14);
            name.setTypeface(Ui.bodyMed());
            name.setTextColor(Ui.TEXT);
            name.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(name);

            if (w.strict) {
                TextView tag = new TextView(this);
                tag.setText("صارم");
                tag.setTextSize(9);
                tag.setTypeface(Ui.mono());
                tag.setTextColor(Ui.ACCENT);
                tag.setLetterSpacing(0.2f);
                top.addView(tag);
            }
            card.addView(top);

            TextView time = new TextView(this);
            time.setText(Store.winLabel(w));
            time.setTextSize(20);
            time.setTypeface(Ui.display());
            time.setTextColor(Ui.TEXT);
            time.setPadding(0, Ui.dp(this, 4), 0, 0);
            card.addView(time);

            TextView days = new TextView(this);
            days.setText(Store.daysLabel(w.days));
            days.setTextSize(11);
            days.setTextColor(Ui.DIM);
            days.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 10));
            card.addView(days);

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);

            TextView toggle = new TextView(this);
            toggle.setText(w.on ? "مفعّل" : "موقّف");
            toggle.setTextSize(12);
            toggle.setTypeface(Ui.bodyMed());
            toggle.setTextColor(w.on ? Ui.BG : Ui.DIM);
            toggle.setBackgroundResource(w.on ? R.drawable.bg_btn_primary : R.drawable.bg_btn_ghost);
            toggle.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f);
            tlp.setMarginEnd(Ui.dp(this, 6));
            toggle.setLayoutParams(tlp);
            toggle.setOnClickListener(v -> {
                List<Store.Win> all = store.windows();
                for (Store.Win x : all) if (x.id.equals(w.id)) x.on = !x.on;
                store.saveWindows(all);
                build();
            });
            actions.addView(toggle);

            TextView del = new TextView(this);
            del.setText("حذف");
            del.setTextSize(12);
            del.setTypeface(Ui.bodyMed());
            del.setTextColor(Ui.DANGER);
            del.setBackgroundResource(R.drawable.bg_btn_ghost);
            del.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f);
            dlp.setMarginEnd(Ui.dp(this, 6));
            del.setLayoutParams(dlp);
            del.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("تحذف النافذة؟")
                    .setNegativeButton("رجوع", null)
                    .setPositiveButton("حذف", (d, x) -> {
                        store.removeWindow(w.id);
                        build();
                    })
                    .show());
            actions.addView(del);

            TextView edit = new TextView(this);
            edit.setText("تعديل");
            edit.setTextSize(12);
            edit.setTypeface(Ui.bodyMed());
            edit.setTextColor(Ui.TEXT);
            edit.setBackgroundResource(R.drawable.bg_btn_ghost);
            edit.setGravity(Gravity.CENTER);
            edit.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f));
            edit.setOnClickListener(v -> editWindow(w));
            actions.addView(edit);

            card.addView(actions);
            list.addView(card);
        }
    }

    private void editWindow(final Store.Win existing) {
        final Store.Win w = new Store.Win();
        if (existing != null) {
            w.id = existing.id;
            w.label = existing.label;
            w.sh = existing.sh;
            w.sm = existing.sm;
            w.eh = existing.eh;
            w.em = existing.em;
            w.days = existing.days;
            w.strict = existing.strict;
            w.on = existing.on;
        } else {
            w.id = "w" + System.currentTimeMillis();
            w.label = "مساء";
            w.sh = 19;
            w.sm = 0;
            w.eh = 21;
            w.em = 30;
            w.days = 127;
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_card);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 16));

        TextView mono = new TextView(this);
        mono.setText("AUTO LOCK WINDOW");
        mono.setTextSize(9.5f);
        mono.setLetterSpacing(0.28f);
        mono.setTypeface(Ui.mono());
        mono.setTextColor(Ui.ACCENT);
        box.addView(mono);

        EditText label = new EditText(this);
        label.setHint("اسم النافذة (مساء، امتحان…)");
        label.setText(w.label);
        label.setSingleLine(true);
        label.setTextSize(13f);
        label.setTextColor(Ui.TEXT);
        label.setHintTextColor(Ui.DIM);
        label.setBackgroundResource(R.drawable.bg_btn_ghost);
        int pad = Ui.dp(this, 12);
        label.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        llp.topMargin = Ui.dp(this, 10);
        label.setLayoutParams(llp);
        box.addView(label);

        LinearLayout times = new LinearLayout(this);
        times.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tmlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 46));
        tmlp.topMargin = Ui.dp(this, 10);
        times.setLayoutParams(tmlp);

        final TextView from = Ui.chip(this, "من " + Store.two(w.sh) + ":" + Store.two(w.sm), 12.5f);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f);
        flp.setMarginEnd(Ui.dp(this, 8));
        from.setLayoutParams(flp);

        final TextView to = Ui.chip(this, "لـ " + Store.two(w.eh) + ":" + Store.two(w.em), 12.5f);
        to.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));

        from.setOnClickListener(v -> new TimePickerDialog(this,
                (view, hour, minute) -> {
                    w.sh = hour;
                    w.sm = minute;
                    from.setText("من " + Store.two(hour) + ":" + Store.two(minute));
                }, w.sh, w.sm, true).show());

        to.setOnClickListener(v -> new TimePickerDialog(this,
                (view, hour, minute) -> {
                    w.eh = hour;
                    w.em = minute;
                    to.setText("لـ " + Store.two(hour) + ":" + Store.two(minute));
                }, w.eh, w.em, true).show());

        times.addView(from);
        times.addView(to);
        box.addView(times);

        TextView daysLabel = new TextView(this);
        daysLabel.setText("الأيام");
        daysLabel.setTextSize(9.5f);
        daysLabel.setLetterSpacing(0.24f);
        daysLabel.setTypeface(Ui.mono());
        daysLabel.setTextColor(Ui.DIM);
        daysLabel.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 8));
        box.addView(daysLabel);

        LinearLayout daysRow = new LinearLayout(this);
        daysRow.setOrientation(LinearLayout.HORIZONTAL);
        final TextView[] dayChips = new TextView[7];
        for (int i = 0; i < 7; i++) {
            final int bit = 1 << i;
            TextView c = Ui.chip(this, Store.DAY_AR[i], 10.5f);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1f);
            if (i < 6) dlp.setMarginEnd(Ui.dp(this, 4));
            c.setLayoutParams(dlp);
            c.setSelected((w.days & bit) != 0);
            dayChips[i] = c;
            c.setOnClickListener(v -> {
                if ((w.days & bit) != 0) w.days &= ~bit;
                else w.days |= bit;
                c.setSelected((w.days & bit) != 0);
            });
            daysRow.addView(c);
        }
        box.addView(daysRow);

        final TextView strictChip = Ui.chip(this, "صارم (ما بينفتح القفل)", 11.5f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        slp.topMargin = Ui.dp(this, 14);
        strictChip.setLayoutParams(slp);
        strictChip.setSelected(w.strict);
        strictChip.setOnClickListener(v -> {
            w.strict = !w.strict;
            strictChip.setSelected(w.strict);
        });
        box.addView(strictChip);

        TextView save = new TextView(this);
        save.setText("حفظ");
        save.setGravity(Gravity.CENTER);
        save.setTextSize(15);
        save.setTypeface(Ui.bodyMed());
        save.setTextColor(Ui.BG);
        save.setBackgroundResource(R.drawable.bg_btn_primary);
        LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        svlp.topMargin = Ui.dp(this, 16);
        save.setLayoutParams(svlp);
        box.addView(save);

        ScrollView sc = new ScrollView(this);
        sc.addView(box);
        final AlertDialog dialog = new AlertDialog.Builder(this).setView(sc).create();

        save.setOnClickListener(v -> {
            String name = label.getText() == null ? "" : label.getText().toString().trim();
            w.label = name.isEmpty() ? "نافذة" : name;
            List<Store.Win> all = store.windows();
            boolean found = false;
            for (int i = 0; i < all.size(); i++) {
                if (all.get(i).id.equals(w.id)) {
                    all.set(i, w);
                    found = true;
                    break;
                }
            }
            if (!found) all.add(w);
            store.saveWindows(all);
            dialog.dismiss();
            build();
        });

        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            dialog.getWindow().setLayout(
                    getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 40),
                    (int) (getResources().getDisplayMetrics().heightPixels * 0.84f));
        }
    }
}
