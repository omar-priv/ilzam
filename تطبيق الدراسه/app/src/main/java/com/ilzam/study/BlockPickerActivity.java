package com.ilzam.study;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** اختيار التطبيقات اللي بتنحجب أثناء القفل. */
public class BlockPickerActivity extends Activity {

    private static final String[] SOCIAL = {
            "com.instagram.android",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.facebook.katana",
            "com.twitter.android",
            "com.snapchat.android",
            "com.google.android.youtube",
            "com.reddit.frontpage",
            "com.pinterest",
            "com.discord",
            "org.telegram.messenger",
            "com.whatsapp"
    };

    private static final class Item {
        String pkg;
        String label;
        Drawable icon;
    }

    private static final class Row {
        View view;
        String search;
    }

    private final List<Item> items = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();
    private LinearLayout list;
    private TextView count;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_blocks);
        Ui.chrome(this);

        findViewById(R.id.back).setOnClickListener(v -> finish());
        count = findViewById(R.id.count);
        list = findViewById(R.id.list);

        EditText search = findViewById(R.id.search);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b1, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b1, int c) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                filter(e == null ? "" : e.toString().trim().toLowerCase(Locale.ROOT));
            }
        });

        loadApps();
    }

    private void loadApps() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                PackageManager pm = getPackageManager();
                Intent main = new Intent(Intent.ACTION_MAIN, null);
                main.addCategory(Intent.CATEGORY_LAUNCHER);
                List<ResolveInfo> found = pm.queryIntentActivities(main, 0);

                Set<String> seen = new HashSet<>();
                List<Item> out = new ArrayList<>();
                for (ResolveInfo ri : found) {
                    if (ri == null || ri.activityInfo == null) continue;
                    String pkg = ri.activityInfo.packageName;
                    if (pkg == null || pkg.equals(getPackageName()) || !seen.add(pkg)) continue;
                    Item it = new Item();
                    it.pkg = pkg;
                    CharSequence label = ri.loadLabel(pm);
                    it.label = label == null ? pkg : label.toString();
                    try {
                        it.icon = pm.getApplicationIcon(pkg);
                    } catch (Exception ignored) {
                    }
                    out.add(it);
                }

                Collections.sort(out, new Comparator<Item>() {
                    @Override
                    public int compare(Item a, Item b) {
                        return a.label.compareToIgnoreCase(b.label);
                    }
                });

                final List<Item> ready = out;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        items.clear();
                        items.addAll(ready);
                        render();
                    }
                });
            }
        }).start();
    }

    private void render() {
        list.removeAllViews();
        rows.clear();

        List<Item> social = new ArrayList<>();
        List<Item> rest = new ArrayList<>();
        for (Item it : items) {
            boolean hit = false;
            for (String p : SOCIAL) {
                if (p.equals(it.pkg)) {
                    hit = true;
                    break;
                }
            }
            if (hit) social.add(it);
            else rest.add(it);
        }

        if (!social.isEmpty()) {
            header("الأكثر إدمانًا");
            for (Item it : social) {
                View v = rowView(it);
                list.addView(v);
                Row r = new Row();
                r.view = v;
                r.search = (it.label + " " + it.pkg).toLowerCase(Locale.ROOT);
                rows.add(r);
            }
        }

        header("كل التطبيقات");
        for (Item it : rest) {
            View v = rowView(it);
            list.addView(v);
            Row r = new Row();
            r.view = v;
            r.search = (it.label + " " + it.pkg).toLowerCase(Locale.ROOT);
            rows.add(r);
        }

        updateCount();
    }

    private void header(String text) {
        TextView h = new TextView(this);
        h.setText(text);
        h.setTextColor(Ui.ACCENT);
        h.setTextSize(9);
        h.setTypeface(Ui.mono());
        h.setLetterSpacing(0.28f);
        h.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 8));
        list.addView(h);
    }

    private View rowView(final Item it) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_card);
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 6);
        row.setLayoutParams(lp);

        ImageView icon = new ImageView(this);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30));
        ilp.setMarginEnd(Ui.dp(this, 12));
        icon.setLayoutParams(ilp);
        if (it.icon != null) icon.setImageDrawable(it.icon);
        row.addView(icon);

        TextView name = new TextView(this);
        name.setText(it.label);
        name.setTextColor(Ui.TEXT);
        name.setTextSize(13);
        name.setTypeface(Ui.body());
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        name.setLayoutParams(nlp);
        row.addView(name);

        final View mark = new View(this);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20));
        mlp.setMarginStart(Ui.dp(this, 10));
        mark.setLayoutParams(mlp);
        mark.setBackgroundResource(Store.get(this).isBlocked(it.pkg)
                ? R.drawable.sq_accent : R.drawable.sq_off);
        row.addView(mark);

        row.setOnClickListener(v -> {
            Store.get(this).toggleBlocked(it.pkg);
            mark.setBackgroundResource(Store.get(this).isBlocked(it.pkg)
                    ? R.drawable.sq_accent : R.drawable.sq_off);
            updateCount();
        });

        return row;
    }

    private void updateCount() {
        count.setText(Store.get(this).blockedCount() + " محجوب من " + items.size() + " تطبيق");
    }

    private void filter(String q) {
        for (Row r : rows) {
            r.view.setVisibility(q.isEmpty() || r.search.contains(q) ? View.VISIBLE : View.GONE);
        }
    }
}
