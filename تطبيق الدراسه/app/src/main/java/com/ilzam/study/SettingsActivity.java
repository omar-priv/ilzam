package com.ilzam.study;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

public class SettingsActivity extends Activity {

    private TextView a11yState;
    private TextView blocksState;
    private TextView remTime;
    private TextView remToggle;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_settings);
        Ui.chrome(this);

        findViewById(R.id.back).setOnClickListener(v -> finish());

        a11yState = findViewById(R.id.a11yState);
        blocksState = findViewById(R.id.blocksState);
        remTime = findViewById(R.id.remTime);
        remToggle = findViewById(R.id.remToggle);

        findViewById(R.id.rowA11y).setOnClickListener(v -> FocusAccessibilityService.openSettings(this));
        findViewById(R.id.rowBlocks).setOnClickListener(v ->
                startActivity(new android.content.Intent(this, BlockPickerActivity.class)));

        int[] ids = {R.id.g30, R.id.g60, R.id.g90, R.id.g120};
        int[] vals = {30, 60, 90, 120};
        for (int i = 0; i < ids.length; i++) {
            final int v = vals[i];
            findViewById(ids[i]).setOnClickListener(x -> {
                Store.get(this).setGoal(v);
                refresh();
            });
        }

        remTime.setOnClickListener(v -> {
            Store s = Store.get(this);
            new TimePickerDialog(this, (view, hour, minute) -> {
                s.setRemTime(hour, minute);
                Alarms.schedule(this);
                refresh();
            }, s.remHour(), s.remMin(), true).show();
        });

        remToggle.setOnClickListener(v -> {
            Store s = Store.get(this);
            s.setReminder(!s.reminder());
            Alarms.schedule(this);
            refresh();
        });

        findViewById(R.id.rowReset).setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("مسح كل البيانات؟")
                    .setMessage("بينمسح كل شي: الجلسات، السلسلة، والصور. ما بينرجع.")
                    .setNegativeButton("إلغاء", null)
                    .setPositiveButton("إمسح", (d, w) -> {
                        File[] files = Photos.dir(this).listFiles();
                        if (files != null) for (File f : files) f.delete();
                        Store.get(this).resetAll();
                        Alarms.schedule(this);
                        refresh();
                        Toast.makeText(this, "انمسح كل شي", Toast.LENGTH_SHORT).show();
                    })
                    .show();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        Store s = Store.get(this);
        boolean on = FocusAccessibilityService.enabled(this);

        a11yState.setText(on
                ? "مفعّلة — القفل بيحجب التطبيقات فعليًا."
                : "مو مفعّلة — بدونها القفل ما بيحجب ولا تطبيق. إضغط هون وفعّلها.");
        a11yState.setTextColor(on ? Ui.OK : Ui.WARN);

        blocksState.setText(s.blockedCount() == 0
                ? "ما في تطبيقات محددة بعد."
                : s.blockedCount() + " تطبيق محجوب أثناء القفل.");

        int[] ids = {R.id.g30, R.id.g60, R.id.g90, R.id.g120};
        int[] vals = {30, 60, 90, 120};
        for (int i = 0; i < ids.length; i++) {
            TextView chip = findViewById(ids[i]);
            boolean sel = s.goal() == vals[i];
            chip.setBackgroundResource(sel ? R.drawable.bg_btn_primary : R.drawable.bg_btn_ghost);
            chip.setTextColor(sel ? Ui.BG : Ui.TEXT);
        }

        remTime.setText(s.remLabel());
        remToggle.setText(s.reminder() ? "مفعّل" : "موقّف");
        remToggle.setTextColor(s.reminder() ? Ui.OK : Ui.DIM);
        remTime.setAlpha(s.reminder() ? 1f : 0.5f);
    }
}
