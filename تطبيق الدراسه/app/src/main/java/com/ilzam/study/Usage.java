package com.ilzam.study;

import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Process;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * إحصاءات استخدام التطبيقات (وين بروح وقتك) — بصلاحية Usage Access اللي بيمنحها المستخدم بنفسه.
 * ما في أي مراقبة خفية: التطبيق ما بيقدر يقرأ هالبيانات بدون إذن صريح من الإعدادات.
 */
public final class Usage {

    public static final class Entry {
        public String pkg = "";
        public String label = "";
        public long minutes = 0;
    }

    private Usage() {
    }

    public static boolean hasAccess(Context c) {
        try {
            AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            if (ops == null) return false;
            int mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), c.getPackageName());
            if (mode == AppOpsManager.MODE_DEFAULT) {
                return c.checkSelfPermission("android.permission.PACKAGE_USAGE_STATS")
                        == PackageManager.PERMISSION_GRANTED;
            }
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) {
            return false;
        }
    }

    public static void openSettings(Context c) {
        try {
            Intent i = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Exception ignored) {
        }
    }

    public static long startOfToday() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    public static List<Entry> today(Context c, int limit) {
        List<Entry> out = new ArrayList<>();
        try {
            android.app.usage.UsageStatsManager usm =
                    (android.app.usage.UsageStatsManager) c.getSystemService("usagestats");
            if (usm == null) return out;

            long from = startOfToday();
            long now = System.currentTimeMillis();
            List<android.app.usage.UsageStats> stats =
                    usm.queryUsageStats(android.app.usage.UsageStatsManager.INTERVAL_DAILY, from, now);
            if (stats == null) return out;

            Map<String, Long> agg = new HashMap<>();
            for (android.app.usage.UsageStats u : stats) {
                if (u == null) continue;
                String pkg = u.getPackageName();
                if (pkg == null) continue;
                long t = u.getTotalTimeInForeground();
                if (t <= 0) continue;
                Long prev = agg.get(pkg);
                agg.put(pkg, prev == null ? t : prev + t);
            }

            PackageManager pm = c.getPackageManager();
            for (Map.Entry<String, Long> e : agg.entrySet()) {
                long min = e.getValue() / 60000L;
                if (min < 1) continue;
                Entry en = new Entry();
                en.pkg = e.getKey();
                en.minutes = min;
                en.label = label(pm, e.getKey());
                out.add(en);
            }

            Collections.sort(out, new Comparator<Entry>() {
                @Override
                public int compare(Entry a, Entry b) {
                    return Long.compare(b.minutes, a.minutes);
                }
            });
            if (out.size() > limit) out = new ArrayList<>(out.subList(0, limit));
        } catch (Exception ignored) {
        }
        return out;
    }

    public static long minutesToday(Context c) {
        long t = 0;
        for (Entry e : today(c, 60)) t += e.minutes;
        return t;
    }

    private static String label(PackageManager pm, String pkg) {
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence l = pm.getApplicationLabel(ai);
            return l == null ? pkg : l.toString();
        } catch (Exception e) {
            return pkg;
        }
    }
}
