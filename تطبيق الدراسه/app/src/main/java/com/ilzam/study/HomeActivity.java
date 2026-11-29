package com.ilzam.study;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;

/** الشاشة الرئيسية: حالة اليوم، السلسلة، القفل، وصور الإثبات. */
public class HomeActivity extends Activity {

    private static final int REQ_SHOT = 41;

    private final Handler h = new Handler(Looper.getMainLooper());

    private TextView date;
    private TextView minutes;
    private TextView goalLine;
    private TextView streak;
    private TextView streakSub;
    private TextView breaks;
    private TextView breaksSub;
    private TextView lockLine;
    private TextView proofEmpty;
    private LinearLayout proofStrip;
    private View a11yCard;
    private Bar bar;

    private String pendingShot;
    private int pendingMin = 25;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            updateLockLine();
            h.postDelayed(this, 1000L);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_home);
        Ui.chrome(this);
        Notify.channels(this);
        Alarms.schedule(this);

        date = findViewById(R.id.date);
        minutes = findViewById(R.id.minutes);
        goalLine = findViewById(R.id.goalLine);
        streak = findViewById(R.id.streak);
        streakSub = findViewById(R.id.streakSub);
        breaks = findViewById(R.id.breaks);
        breaksSub = findViewById(R.id.breaksSub);
        lockLine = findViewById(R.id.lockLine);
        proofEmpty = findViewById(R.id.proofEmpty);
        proofStrip = findViewById(R.id.proofStrip);
        a11yCard = findViewById(R.id.a11yCard);
        bar = findViewById(R.id.bar);

        findViewById(R.id.start).setOnClickListener(v -> chooseMinutes());
        findViewById(R.id.lock30).setOnClickListener(v -> startLock(30));
        findViewById(R.id.lock60).setOnClickListener(v -> startLock(60));
        findViewById(R.id.lock120).setOnClickListener(v -> startLock(120));
        findViewById(R.id.openLog).setOnClickListener(v ->
                startActivity(new Intent(this, ProofActivity.class)));
        findViewById(R.id.openSettings).setOnClickListener(v ->
                startActivity(new Intent(this, SettingsActivity.class)));
        a11yCard.setOnClickListener(v -> FocusAccessibilityService.openSettings(this));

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
        refresh();
        h.post(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(ticker);
    }

    // ------------------------------------------------------------------ state

    private void refresh() {
        Store s = Store.get(this);
        date.setText(Store.dayLabel(Store.dayKey()));

        int done = s.minutesToday();
        int goal = s.goal();
        minutes.setText(String.valueOf(done));
        bar.setProgress(goal > 0 ? done / (float) goal : 0f);

        if (goal > done) {
            goalLine.setText("باقي " + (goal - done) + " دقيقة على هدف اليوم · " + Ui.span(goal));
        } else {
            goalLine.setText("الهدف مكتمل · " + Ui.span(done) + " اليوم");
        }

        int st = s.streak();
        streak.setText(String.valueOf(st));
        streakSub.setText(st == 1 ? "يوم واحد متواصل" : "أيام متواصلة");

        breaks.setText(String.valueOf(s.breaks()));
        breaksSub.setText(s.breakMinutes() > 0
                ? "كسر · " + Ui.span(s.breakMinutes()) + " ضايعة"
                : "كسر للقفل");

        a11yCard.setVisibility(FocusAccessibilityService.enabled(this) ? View.GONE : View.VISIBLE);

        buildProof();
        updateLockLine();
    }

    private void updateLockLine() {
        Store s = Store.get(this);
        if (lockLine == null) return;
        if (s.isLocked()) {
            lockLine.setText("مقفل — باقي " + Ui.clock(s.lockLeft()) + "  ·  "
                    + s.blockedCount() + " تطبيق محجوب");
            lockLine.setTextColor(Ui.ACCENT);
        } else if (s.blockedCount() == 0) {
            lockLine.setText("ما في تطبيقات محددة. إفتح «الإعدادات ← التطبيقات المحجوبة».");
            lockLine.setTextColor(Ui.WARN);
        } else {
            lockLine.setText("جاهز · " + s.blockedCount() + " تطبيق محجوب");
            lockLine.setTextColor(Ui.DIM);
        }
    }

    private void buildProof() {
        proofStrip.removeAllViews();
        Store s = Store.get(this);
        List<Store.Rec> today = s.todayRecs();
        int shown = 0;
        for (Store.Rec r : today) {
            if (r.photo == null || r.photo.isEmpty()) continue;
            Bitmap bmp = Photos.load(this, r.photo, 220);
            if (bmp == null) continue;

            FrameLayout cell = new FrameLayout(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 74), Ui.dp(this, 74));
            lp.setMarginEnd(Ui.dp(this, 8));
            cell.setLayoutParams(lp);
            cell.setBackgroundResource(R.drawable.bg_card);
            cell.setPadding(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2));

            ImageView iv = new ImageView(this);
            iv.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(bmp);
            cell.addView(iv);

            if (r.failed) {
                TextView tag = new TextView(this);
                tag.setText("X");
                tag.setTextColor(Color.WHITE);
                tag.setBackgroundColor(0xCCE5573F);
                tag.setTextSize(10);
                tag.setGravity(Gravity.CENTER);
                tag.setTypeface(Ui.mono());
                FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(
                        Ui.dp(this, 16), Ui.dp(this, 16), Gravity.END | Gravity.TOP);
                tag.setLayoutParams(tp);
                cell.addView(tag);
            }

            final String name = r.photo;
            cell.setOnClickListener(v -> showPhoto(name, "صورة الجلسة · " + Store.hourLabel(r.start)));
            proofStrip.addView(cell);
            shown++;
        }

        proofEmpty.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
    }

    private void startLock(int minutes) {
        Store s = Store.get(this);
        s.lock(minutes);
        updateLockLine();
        toast("السوشال مقفل " + Ui.span(minutes));

        if (s.blockedCount() == 0) {
            new AlertDialog.Builder(this)
                    .setTitle("ما في تطبيقات محددة")
                    .setMessage("القفل شغّال، بس ما رح يحجب شي لحد ما تختار تطبيقات السوشال.")
                    .setNegativeButton("لاحقًا", null)
                    .setPositiveButton("اختار تطبيقات", (d, w) ->
                            startActivity(new Intent(this, BlockPickerActivity.class)))
                    .show();
        }
    }

    // --------------------------------------------------------------- session

    private void chooseMinutes() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 22), Ui.dp(this, 22), Ui.dp(this, 22), Ui.dp(this, 14));
        box.setBackgroundResource(R.drawable.bg_card);

        TextView mono = new TextView(this);
        mono.setText("SESSION LENGTH");
        mono.setTextSize(10);
        mono.setLetterSpacing(0.3f);
        mono.setTypeface(Ui.mono());
        mono.setTextColor(Ui.ACCENT);
        box.addView(mono);

        TextView title = new TextView(this);
        title.setText("قدّيش رح تدرس؟");
        title.setTextSize(21);
        title.setTypeface(Ui.bodyMed());
        title.setTextColor(Ui.TEXT);
        title.setPadding(0, Ui.dp(this, 10), 0, 0);
        box.addView(title);

        TextView note = new TextView(this);
        note.setText("قبل ما يبدأ العدّ، التطبيق بيطلب صورة لمكتبك. هاي الصورة إثباتك اليوم.");
        note.setTextSize(12.5f);
        note.setLineSpacing(Ui.dp(this, 2), 1f);
        note.setTextColor(Ui.DIM);
        note.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 18));
        box.addView(note);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        box.addView(row);

        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();
        int[] mins = {25, 45, 60, 90};
        for (int i = 0; i < mins.length; i++) {
            TextView chip = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 54), 1f);
            if (i < mins.length - 1) lp.setMarginEnd(Ui.dp(this, 8));
            chip.setLayoutParams(lp);
            chip.setBackgroundResource(R.drawable.bg_btn_ghost);
            chip.setGravity(Gravity.CENTER);
            chip.setText(mins[i] + " د");
            chip.setTextColor(Ui.TEXT);
            chip.setTypeface(Ui.bodyMed());
            chip.setTextSize(14);
            final int m = mins[i];
            chip.setOnClickListener(v -> {
                dialog.dismiss();
                shoot(m);
            });
            row.addView(chip);
        }

        TextView cancel = new TextView(this);
        cancel.setText("إلغاء");
        cancel.setTextColor(Ui.DIM);
        cancel.setTextSize(12);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(0, Ui.dp(this, 16), 0, 0);
        cancel.setOnClickListener(v -> dialog.dismiss());
        box.addView(cancel);

        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0x00000000));
            dialog.getWindow().setLayout(
                    getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 44),
                    LinearLayout.LayoutParams.WRAP_CONTENT);
        }
    }

    private void shoot(int minutes) {
        pendingMin = minutes;
        pendingShot = Photos.newName();
        Uri target = ShotProvider.uriFor(this, pendingShot);

        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        i.putExtra(MediaStore.EXTRA_OUTPUT, target);
        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri("shot", target));
        try {
            startActivityForResult(i, REQ_SHOT);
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

        File f = Photos.file(this, name);
        boolean ok = f.exists() && f.length() > 0L;

        if (!ok && data != null && data.getExtras() != null) {
            Object o = data.getExtras().get("data");
            if (o instanceof Bitmap) {
                try (FileOutputStream out = new FileOutputStream(f)) {
                    ((Bitmap) o).compress(Bitmap.CompressFormat.JPEG, 90, out);
                    ok = true;
                } catch (Exception ignored) {
                }
            }
        }

        if (!ok) {
            toast(res == RESULT_OK ? "الصورة ما انحفظت، جرّب مرة ثانية" : "ما في صورة — الجلسة ما بتبدأ بدونها");
            return;
        }

        Intent s = new Intent(this, SessionActivity.class);
        s.putExtra(SessionActivity.EXTRA_MIN, pendingMin);
        s.putExtra(SessionActivity.EXTRA_PHOTO, name);
        startActivity(s);
    }

    // ------------------------------------------------------------------ photo

    private void showPhoto(String name, String caption) {
        Bitmap bmp = Photos.load(this, name, 1400);
        if (bmp == null) {
            toast("الصورة مو موجودة");
            return;
        }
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
        t.setTextColor(Ui.DIM);
        t.setTextSize(11);
        t.setTypeface(Ui.mono());
        t.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        box.addView(t);

        AlertDialog d = new AlertDialog.Builder(this).setView(box).create();
        d.show();
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0x00000000));
        }
    }

    private void toast(String m) {
        Toast.makeText(this, m, Toast.LENGTH_SHORT).show();
    }
}
