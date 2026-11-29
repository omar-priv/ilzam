package com.ilzam.study;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * «لا تكذب على نفسك» — بعد كل جلسة ثلاث أسئلة قصيرة.
 * الوقت المحسوب شي، والإنجاز الحقيقي شي تاني.
 */
public final class Review {

    private static final String[] REASONS = {
            "تشتت", "تعب", "التلفون", "ما كان عندي خلق", "ظرف طارئ", "المادة صعبة"
    };

    private Review() {
    }

    public static void show(final Activity a, final Store.Rec rec) {
        show(a, rec, null);
    }

    public static void show(final Activity a, final Store.Rec rec, final Runnable after) {
        if (rec == null) {
            if (after != null) after.run();
            return;
        }

        final int[] q = {rec.qDone, rec.qUnder, rec.qMore};
        final String[] reason = {rec.reason == null ? "" : rec.reason};

        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_card);
        box.setPadding(Ui.dp(a, 22), Ui.dp(a, 20), Ui.dp(a, 22), Ui.dp(a, 18));

        TextView mono = new TextView(a);
        mono.setText("SELF CHECK");
        mono.setTextSize(10);
        mono.setLetterSpacing(0.3f);
        mono.setTypeface(Ui.mono());
        mono.setTextColor(Ui.ACCENT);
        box.addView(mono);

        TextView title = new TextView(a);
        title.setText("لا تكذب على نفسك");
        title.setTextSize(21);
        title.setTypeface(Ui.bodyMed());
        title.setTextColor(Ui.TEXT);
        title.setPadding(0, Ui.dp(a, 10), 0, 0);
        box.addView(title);

        TextView sub = new TextView(a);
        String head = rec.failed
                ? "الجلسة انحسبت فاشلة. شو صار؟"
                : "سجّلت " + Ui.span(rec.doneMin) + (rec.subject.isEmpty() ? "" : " في " + rec.subject)
                + ". هلق الصدق:";
        sub.setText(head);
        sub.setTextSize(12.5f);
        sub.setLineSpacing(Ui.dp(a, 2), 1f);
        sub.setTextColor(Ui.DIM);
        sub.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 14));
        box.addView(sub);

        question(a, box, "أنهيت اللي خططت له؟", 0, q);
        question(a, box, "فهمت الدرس؟", 1, q);
        question(a, box, "احتجت وقت زيادة؟", 2, q);

        if (rec.failed) {
            TextView rl = new TextView(a);
            rl.setText("سبب الفشل");
            rl.setTextSize(10);
            rl.setLetterSpacing(0.24f);
            rl.setTypeface(Ui.mono());
            rl.setTextColor(Ui.DIM);
            rl.setPadding(0, Ui.dp(a, 16), 0, Ui.dp(a, 8));
            box.addView(rl);

            for (int row = 0; row < 2; row++) {
                LinearLayout line = new LinearLayout(a);
                line.setOrientation(LinearLayout.HORIZONTAL);
                for (int i = row * 3; i < row * 3 + 3 && i < REASONS.length; i++) {
                    final String name = REASONS[i];
                    final TextView chip = chip(a, name, 11);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                            Ui.dp(a, 40), 1f);
                    lp.setMarginEnd(Ui.dp(a, 6));
                    chip.setLayoutParams(lp);
                    chip.setSelected(name.equals(reason[0]));
                    chip.setOnClickListener(v -> {
                        reason[0] = name;
                        View parent = (View) v.getParent();
                        if (parent instanceof LinearLayout) {
                            LinearLayout ll = (LinearLayout) parent;
                            for (int k = 0; k < ll.getChildCount(); k++) {
                                ll.getChildAt(k).setSelected(false);
                            }
                        }
                        v.setSelected(true);
                    });
                    line.addView(chip);
                }
                line.setPadding(0, 0, 0, Ui.dp(a, 6));
                box.addView(line);
            }
        }

        TextView nl = new TextView(a);
        nl.setText("ملاحظة سريعة (اختياري)");
        nl.setTextSize(10);
        nl.setLetterSpacing(0.22f);
        nl.setTypeface(Ui.mono());
        nl.setTextColor(Ui.DIM);
        nl.setPadding(0, Ui.dp(a, 14), 0, Ui.dp(a, 6));
        box.addView(nl);

        final EditText note = new EditText(a);
        note.setHint("شو صار فعلاً؟ (سطر واحد)");
        note.setSingleLine(true);
        note.setTextSize(12.5f);
        note.setTextColor(Ui.TEXT);
        note.setHintTextColor(Ui.DIM);
        note.setBackgroundResource(R.drawable.bg_btn_ghost);
        int np = Ui.dp(a, 11);
        note.setPadding(np, np, np, np);
        note.setText(rec.note == null ? "" : rec.note);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 44));
        note.setLayoutParams(nlp);
        box.addView(note);

        TextView save = new TextView(a);
        save.setText("سجّل");
        save.setGravity(Gravity.CENTER);
        save.setTextSize(15);
        save.setTypeface(Ui.bodyMed());
        save.setTextColor(Ui.BG);
        save.setBackgroundResource(R.drawable.bg_btn_primary);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 54));
        slp.topMargin = Ui.dp(a, 18);
        save.setLayoutParams(slp);
        box.addView(save);

        ScrollView sc = new ScrollView(a);
        sc.setFillViewport(true);
        sc.addView(box);
        final AlertDialog dialog = new AlertDialog.Builder(a).setView(sc).create();

        TextView skip = new TextView(a);
        skip.setText("تخطّى");
        skip.setGravity(Gravity.CENTER);
        skip.setTextSize(12);
        skip.setTextColor(Ui.DIM);
        skip.setPadding(0, Ui.dp(a, 12), 0, 0);
        skip.setOnClickListener(v -> {
            dialog.dismiss();
            if (after != null) after.run();
        });
        box.addView(skip);

        save.setOnClickListener(v -> {
            rec.qDone = q[0];
            rec.qUnder = q[1];
            rec.qMore = q[2];
            rec.reason = reason[0];
            rec.note = note.getText() == null ? "" : note.getText().toString().trim();
            Store.get(a).save(rec);
            dialog.dismiss();
            if (after != null) after.run();
        });

        dialog.setCancelable(false);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            int wpx = a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 40);
            int hpx = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.9f);
            dialog.getWindow().setLayout(wpx, hpx);
        }
    }

    private static void question(Activity a, LinearLayout box, String text, final int idx, final int[] q) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, 0, 0, Ui.dp(a, 12));

        TextView qv = new TextView(a);
        qv.setText(text);
        qv.setTextSize(13.5f);
        qv.setTextColor(Ui.TEXT);
        qv.setTypeface(Ui.bodyMed());
        row.addView(qv);

        LinearLayout opts = new LinearLayout(a);
        opts.setOrientation(LinearLayout.HORIZONTAL);
        opts.setPadding(0, Ui.dp(a, 8), 0, 0);

        final TextView yes = chip(a, "نعم", 12);
        final TextView no = chip(a, "لا", 12);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(a, 42), 1f);
        lp.setMarginEnd(Ui.dp(a, 8));
        yes.setLayoutParams(lp);
        no.setLayoutParams(new LinearLayout.LayoutParams(0, Ui.dp(a, 42), 1f));

        yes.setSelected(q[idx] == 1);
        no.setSelected(q[idx] == 2);

        yes.setOnClickListener(v -> {
            q[idx] = q[idx] == 1 ? 0 : 1;
            yes.setSelected(q[idx] == 1);
            no.setSelected(q[idx] == 2);
        });
        no.setOnClickListener(v -> {
            q[idx] = q[idx] == 2 ? 0 : 2;
            yes.setSelected(q[idx] == 1);
            no.setSelected(q[idx] == 2);
        });

        opts.addView(yes);
        opts.addView(no);
        row.addView(opts);
        box.addView(row);
    }

    private static TextView chip(Activity a, String text, int sizeSp) {
        return Ui.chip(a, text, sizeSp);
    }
}
