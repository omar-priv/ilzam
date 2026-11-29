package com.ilzam.study;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.List;

public class SettingsActivity extends Activity {

    private static final int REQ_RESTORE = 71;

    private Store store;

    private TextView a11yState;
    private TextView diagState;
    private TextView exactState;
    private TextView notifState;
    private TextView dndState;
    private TextView blocksState;
    private TextView schedState;
    private TextView subjectsState;
    private TextView goalState;
    private TextView remTime;
    private TextView remToggle;
    private TextView backupState;
    private View strictNote;
    private EditText dreamInput;
    private TextView dreamState;
    private TextView roastToggle;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_settings);
        Ui.chrome(this);
        store = Store.get(this);

        findViewById(R.id.back).setOnClickListener(v -> finish());
        a11yState = findViewById(R.id.a11yState);
        diagState = findViewById(R.id.diagState);
        exactState = findViewById(R.id.exactState);
        notifState = findViewById(R.id.notifState);
        dndState = findViewById(R.id.dndState);
        blocksState = findViewById(R.id.blocksState);
        schedState = findViewById(R.id.schedState);
        subjectsState = findViewById(R.id.subjectsState);
        goalState = findViewById(R.id.goalState);
        remTime = findViewById(R.id.remTime);
        remToggle = findViewById(R.id.remToggle);
        backupState = findViewById(R.id.backupState);
        strictNote = findViewById(R.id.strictNote);

        // الحلم ونبرة التشجيع
        dreamInput = findViewById(R.id.dreamInput);
        dreamState = findViewById(R.id.dreamState);
        roastToggle = findViewById(R.id.roastToggle);
        dreamInput.setText(store.dreamRaw());

        findViewById(R.id.dreamSave).setOnClickListener(v -> {
            store.setDream(dreamInput.getText().toString());
            try {
                android.view.inputmethod.InputMethodManager imm =
                        (android.view.inputmethod.InputMethodManager)
                                getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) imm.hideSoftInputFromWindow(dreamInput.getWindowToken(), 0);
            } catch (Exception ignored) {
            }
            dreamInput.clearFocus();
            refresh();
            toast(store.hasDream() ? "انحفظ حلمك — رح يظهر بالرسائل" : "انحفظ — رح نستعمل البديل");
        });

        findViewById(R.id.toneBalanced).setOnClickListener(v -> setTone(Motivation.TONE_BALANCED));
        findViewById(R.id.toneRoast).setOnClickListener(v -> setTone(Motivation.TONE_ROAST));
        findViewById(R.id.toneCalm).setOnClickListener(v -> setTone(Motivation.TONE_CALM));

        roastToggle.setOnClickListener(v -> {
            store.setAllowRoast(!store.allowRoast());
            refresh();
            toast(store.allowRoast() ? "البهدلة رجعت" : "بهدلة مطفيّة — تحفيز بس");
        });

        findViewById(R.id.rowA11y).setOnClickListener(v -> FocusAccessibilityService.openSettings(this));

        findViewById(R.id.rowDiag).setOnClickListener(v -> showDiagnostics());

        findViewById(R.id.rowExact).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 31) Alarms.openExactSettings(this);
            else toast("أندرويد ٩ ما بيحتاج هالصلاحية");
        });

        findViewById(R.id.rowNotif).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 9);
            } else {
                openNotificationSettings();
            }
        });

        findViewById(R.id.rowDnd).setOnClickListener(v -> {
            if (!Dnd.hasAccess(this)) {
                toast("إمنح صلاحية «الوصول إلى عدم الإزعاج» أولاً");
                Dnd.openSettings(this);
                return;
            }
            store.setDnd(!store.dnd());
            toast(store.dnd() ? "بينشغل مع كل جلسة ويرجع لحاله" : "موقّف");
            refresh();
        });

        findViewById(R.id.rowBlocks).setOnClickListener(v -> {
            if (lockedByStrict()) return;
            startActivity(new Intent(this, BlockPickerActivity.class));
        });

        findViewById(R.id.rowSched).setOnClickListener(v -> {
            if (lockedByStrict()) return;
            startActivity(new Intent(this, ScheduleActivity.class));
        });

        findViewById(R.id.rowSubjects).setOnClickListener(v -> subjectsDialog());

        int[] ids = {R.id.g30, R.id.g60, R.id.g90, R.id.g120};
        int[] vals = {30, 60, 90, 120};
        for (int i = 0; i < ids.length; i++) {
            final int v = vals[i];
            findViewById(ids[i]).setOnClickListener(x -> {
                store.setGoal(v);
                refresh();
            });
        }

        remTime.setOnClickListener(v -> new TimePickerDialog(this, (view, hour, minute) -> {
            store.setRemTime(hour, minute);
            Alarms.scheduleReminder(this);
            refresh();
        }, store.remHour(), store.remMin(), true).show());

        remToggle.setOnClickListener(v -> {
            store.setReminder(!store.reminder());
            Alarms.scheduleReminder(this);
            refresh();
        });

        findViewById(R.id.rowBackup).setOnClickListener(v -> {
            File f = Backup.export(this);
            if (f == null) {
                toast("فشل التصدير");
                return;
            }
            refresh();
            Backup.share(this, f);
        });

        findViewById(R.id.rowRestore).setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            try {
                startActivityForResult(i, REQ_RESTORE);
            } catch (Exception e) {
                toast("ما في تطبيق ملفات");
            }
        });

        findViewById(R.id.rowReset).setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("مسح كل البيانات؟")
                .setMessage("بينمسح كل شي: الجلسات، السلسلة، والصور. ما بينرجع.")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("إمسح", (d, w) -> {
                    File[] files = Photos.dir(this).listFiles();
                    if (files != null) for (File f : files) f.delete();
                    store.resetAll();
                    Alarms.rescheduleAll(this);
                    refresh();
                    toast("انمسح كل شي");
                })
                .show());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private boolean lockedByStrict() {
        Store.Active a = store.active();
        if (a != null && a.strict) {
            toast("جلسة صارمة شغّالة — ما بتقدر تغيّر هلق");
            return true;
        }
        return false;
    }

    private void refresh() {
        boolean on = FocusAccessibilityService.enabled(this);
        a11yState.setText(on
                ? "مفعّلة — بتحجب التطبيقات وبتكشف الخروج فورًا."
                : "مو مفعّلة — بدونها ما في حجب. إضغط هون وفعّلها.");
        a11yState.setTextColor(on ? Ui.OK : Ui.WARN);

        Store.Active a = store.active();
        strictNote.setVisibility(a != null && a.strict ? View.VISIBLE : View.GONE);

        String lastFg = store.lastForeground();
        long at = store.lastForegroundAt();
        String fgLine = lastFg.isEmpty() ? "—" : lastFg
                + (at == 0 ? "" : " · " + Store.hourLabel(at));
        String viol = store.lastViolation();
        String violLine = viol.isEmpty() ? "ما في"
                : viol + (store.lastViolationAt() == 0 ? ""
                : " · " + Store.hourLabel(store.lastViolationAt()));
        diagState.setText("آخر تطبيق مرصود: " + fgLine
                + "\nمرات الحجب: " + store.blockCount()
                + "\nمحاولات مسجّلة: " + store.attempts()
                + "\nآخر مخالفة: " + violLine
                + "\nساعة التشغيل: متزامنة ✅");
        diagState.setTextColor(on ? Ui.DIM : Ui.WARN);

        if (Build.VERSION.SDK_INT >= 31) {
            boolean exact = Alarms.exactAllowed(this);
            exactState.setText(exact
                    ? "مفعّلة — التذكير ونهاية الجلسة بينضبطوا بدقة."
                    : "مو مفعّلة — ممكن يتأخر التذكير. إضغط هون وفعّل «المنبهات والتذكيرات».");
            exactState.setTextColor(exact ? Ui.OK : Ui.WARN);
        } else {
            exactState.setText("ما بتنطبق على أندرويد " + Build.VERSION.RELEASE
                    + " — المنبهات مضبوطة بدون هاي الصلاحية.");
            exactState.setTextColor(Ui.OK);
        }

        boolean notif = Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
        notifState.setText(notif ? "مفعّلة." : "مو مفعّلة — إضغط هون لتسمح بالإشعارات.");
        notifState.setTextColor(notif ? Ui.OK : Ui.WARN);

        if (!Dnd.hasAccess(this)) {
            dndState.setText("محتاجة صلاحية «الوصول إلى عدم الإزعاج» — إضغط هون لتمنحها.");
            dndState.setTextColor(Ui.WARN);
        } else if (store.dnd()) {
            dndState.setText("مفعّل — بينشغل مع الجلسة وبيرجع إعدادك الأصلي بعدها.");
            dndState.setTextColor(Ui.OK);
        } else {
            dndState.setText("موقّف — بينفع تفعّله حتى ما تصلك إشعارات أثناء الدراسة.");
            dndState.setTextColor(Ui.DIM);
        }

        blocksState.setText(store.blockedCount() == 0
                ? "ما في تطبيقات محددة بعد."
                : store.blockedCount() + " تطبيق محجوب · " + store.blockCount() + " حجب من أول ما ركّبت");

        List<Store.Win> windows = store.windows();
        schedState.setText(windows.isEmpty()
                ? "ما في نوافذ. ضيف قفل تلقائي (مثلًا ٧–١٠ مساءً)."
                : windows.size() + " نافذة · " + Store.winLabel(windows.get(0))
                + " · " + Store.daysLabel(windows.get(0).days));

        subjectsState.setText(join(store.subjects()));

        int[] ids = {R.id.g30, R.id.g60, R.id.g90, R.id.g120};
        int[] vals = {30, 60, 90, 120};
        for (int i = 0; i < ids.length; i++) {
            TextView chip = findViewById(ids[i]);
            boolean sel = store.goal() == vals[i];
            chip.setBackgroundResource(sel ? R.drawable.bg_btn_primary : R.drawable.bg_btn_ghost);
            chip.setTextColor(sel ? Ui.BG : Ui.TEXT);
            chip.setSelected(sel);
        }
        goalState.setText("هدفك " + Ui.span(store.goal()) + " باليوم. التحدي بيحتاج "
                + store.challengeNeed() + " دقيقة كحد أدنى.");

        remTime.setText(store.remLabel());
        remToggle.setText(store.reminder() ? "مفعّل" : "موقّف");
        remToggle.setTextColor(store.reminder() ? Ui.OK : Ui.DIM);
        remTime.setAlpha(store.reminder() ? 1f : 0.5f);

        String last = Backup.latest(this);
        backupState.setText((last.isEmpty() ? "ما في نسخة بعد." : "آخر نسخة: " + last)
                + "\nبيتصدّر ملف zip فيه كل شي. شاركه على درايف أو احتفظ فيه.");

        dreamState.setText(store.hasDream()
                ? "حلمك: " + store.dream()
                : "ما كتبت حلم بعد — رح نستعمل «" + Motivation.FALLBACK_DREAM + "»");
        dreamState.setTextColor(store.hasDream() ? Ui.OK : Ui.DIM);

        toneChip(R.id.toneBalanced, store.tone() == Motivation.TONE_BALANCED);
        toneChip(R.id.toneRoast, store.tone() == Motivation.TONE_ROAST);
        toneChip(R.id.toneCalm, store.tone() == Motivation.TONE_CALM);

        roastToggle.setText(store.allowRoast()
                ? "البهدلة مفعّلة — بهدلة دغرية عند الهروب"
                : "البهدلة مطفيّة — تحفيز ومقولات بس");
        roastToggle.setTextColor(store.allowRoast() ? Ui.TEXT : Ui.DIM);
    }

    private void setTone(int t) {
        store.setTone(t);
        refresh();
    }

    private void toneChip(int id, boolean sel) {
        TextView chip = findViewById(id);
        chip.setBackgroundResource(sel ? R.drawable.bg_btn_primary : R.drawable.bg_btn_ghost);
        chip.setTextColor(sel ? Ui.BG : Ui.TEXT);
        chip.setSelected(sel);
    }

    private String join(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(" · ");
            sb.append(list.get(i));
        }
        return sb.toString();
    }

    private void showDiagnostics() {
        boolean on = FocusAccessibilityService.enabled(this);
        String text = "خدمة القفل: " + (on ? "مفعّلة" : "مطفية")
                + "\n\nآخر تطبيق رصدته الخدمة:\n" + (store.lastForeground().isEmpty()
                ? "ولا تطبيق — الخدمة ما استلمت ولا حدث بعد." : store.lastForeground())
                + "\n\nعدد مرات الحجب: " + store.blockCount()
                + "\nمحاولات كسر مسجّلة: " + store.attempts()
                + "\nجلسات فيها تلاعب بالساعة: " + store.tamperedCount()
                + "\n\nكيف تختبر: فعّل خدمة القفل، اختار انستغرام، اشغل جلسة، وبعدين افتح انستغرام. "
                + "لازم تطلع شاشة القفل وتنحسب خروج.";

        new AlertDialog.Builder(this)
                .setTitle("اختبار القفل")
                .setMessage(text)
                .setNegativeButton("تمام", null)
                .setPositiveButton("الإعدادات", (d, w) ->
                        FocusAccessibilityService.openSettings(this))
                .show();
    }

    private void openNotificationSettings() {
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(i);
        } catch (Exception e) {
            toast("ما قدرت أفتح إعدادات الإشعارات");
        }
    }

    private void subjectsDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_card);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 16));

        TextView title = new TextView(this);
        title.setText("موادي");
        title.setTextSize(19);
        title.setTypeface(Ui.bodyMed());
        title.setTextColor(Ui.TEXT);
        box.addView(title);

        TextView sub = new TextView(this);
        sub.setText("كل مادة بتصير زر ببداية الجلسة. اضغط ✕ لحذفها.");
        sub.setTextSize(11.5f);
        sub.setTextColor(Ui.DIM);
        sub.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 12));
        box.addView(sub);

        final List<String> subs = store.subjects();
        for (final String s : subs) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));

            TextView name = new TextView(this);
            name.setText(s);
            name.setTextSize(13.5f);
            name.setTextColor(Ui.TEXT);
            name.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(name);

            TextView del = new TextView(this);
            del.setText("✕");
            del.setTextSize(13);
            del.setTextColor(Ui.DANGER);
            del.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
            del.setOnClickListener(v -> {
                List<String> next = store.subjects();
                next.remove(s);
                store.saveSubjects(next);
                refresh();
                toast("انحذفت " + s);
            });
            row.addView(del);

            box.addView(row);
        }

        final EditText input = new EditText(this);
        input.setHint("مادة جديدة");
        input.setSingleLine(true);
        input.setTextSize(13f);
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.DIM);
        input.setBackgroundResource(R.drawable.bg_btn_ghost);
        int pad = Ui.dp(this, 12);
        input.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        ilp.topMargin = Ui.dp(this, 14);
        input.setLayoutParams(ilp);
        box.addView(input);

        TextView add = new TextView(this);
        add.setText("ضيف");
        add.setGravity(Gravity.CENTER);
        add.setTextSize(14);
        add.setTypeface(Ui.bodyMed());
        add.setTextColor(Ui.BG);
        add.setBackgroundResource(R.drawable.bg_btn_primary);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 48));
        alp.topMargin = Ui.dp(this, 10);
        add.setLayoutParams(alp);
        box.addView(add);

        ScrollView sc = new ScrollView(this);
        sc.addView(box);
        final AlertDialog dialog = new AlertDialog.Builder(this).setView(sc).create();

        add.setOnClickListener(v -> {
            String name = input.getText() == null ? "" : input.getText().toString().trim();
            if (name.isEmpty()) return;
            store.addSubject(name);
            dialog.dismiss();
            refresh();
            subjectsDialog();
        });

        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            dialog.getWindow().setLayout(
                    getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 40),
                    LinearLayout.LayoutParams.WRAP_CONTENT);
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_RESTORE || res != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        boolean ok = Backup.restore(this, uri);
        store.sanitize(this);
        Alarms.rescheduleAll(this);
        refresh();
        toast(ok ? "انسترجعت البيانات" : "الملف مو نسخة إلزام صحيحة");
    }

    private void toast(String m) {
        Toast.makeText(this, m, Toast.LENGTH_SHORT).show();
    }
}
