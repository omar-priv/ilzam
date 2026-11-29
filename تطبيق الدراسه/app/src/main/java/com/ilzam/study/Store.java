package com.ilzam.study;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * كل حالة التطبيق في مكان واحد: الجلسات، السلسلة، القفل، التطبيقات المحجوبة، التذكير.
 * لا قاعدة بيانات ولا مكتبات: JSON داخل SharedPreferences.
 */
public final class Store {

    /** جلسة واحدة = صورة إثبات + وقت. */
    public static final class Rec {
        public String id = "";
        public String date = "";
        public long start = 0L;
        public int plannedMin = 25;
        public int doneMin = 0;
        public String photo = "";
        public String photo2 = "";
        public int exits = 0;
        public boolean failed = false;
    }

    private static Store sInst;
    private final SharedPreferences sp;

    public static Store get(Context c) {
        if (sInst == null) sInst = new Store(c.getApplicationContext());
        return sInst;
    }

    private Store(Context c) {
        sp = c.getSharedPreferences("ilzam_state", Context.MODE_PRIVATE);
    }

    public static String dayKey() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private static String dayKey(Calendar c) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
    }

    public static String hourLabel(long millis) {
        return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(millis));
    }

    public static String dayLabel(String key) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(key);
            if (d == null) return key;
            SimpleDateFormat out = new SimpleDateFormat("d MMMM • EEEE", new Locale("ar"));
            return out.format(d);
        } catch (Exception e) {
            return key;
        }
    }

    // ---------------------------------------------------------------- sessions

    public List<Rec> recs() {
        List<Rec> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString("recs", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Rec r = new Rec();
                r.id = o.optString("id", "");
                r.date = o.optString("date", "");
                r.start = o.optLong("start", 0L);
                r.plannedMin = o.optInt("min", 25);
                r.doneMin = o.optInt("done", 0);
                r.photo = o.optString("photo", "");
                r.photo2 = o.optString("photo2", "");
                r.exits = o.optInt("exits", 0);
                r.failed = o.optBoolean("failed", false);
                out.add(r);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public void save(Rec r) {
        if (r.id == null || r.id.isEmpty()) r.id = "r" + System.currentTimeMillis();
        List<Rec> list = recs();
        boolean found = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(r.id)) {
                list.set(i, r);
                found = true;
                break;
            }
        }
        if (!found) list.add(r);

        JSONArray a = new JSONArray();
        try {
            for (Rec x : list) {
                JSONObject o = new JSONObject();
                o.put("id", x.id);
                o.put("date", x.date);
                o.put("start", x.start);
                o.put("min", x.plannedMin);
                o.put("done", x.doneMin);
                o.put("photo", x.photo == null ? "" : x.photo);
                o.put("photo2", x.photo2 == null ? "" : x.photo2);
                o.put("exits", x.exits);
                o.put("failed", x.failed);
                a.put(o);
            }
        } catch (Exception ignored) {
        }
        sp.edit().putString("recs", a.toString()).apply();
    }

    public int minutesOn(String date) {
        int t = 0;
        for (Rec r : recs()) {
            if (r.date != null && r.date.equals(date) && !r.failed) t += r.doneMin;
        }
        return t;
    }

    public int minutesToday() {
        return minutesOn(dayKey());
    }

    public List<Rec> todayRecs() {
        List<Rec> out = new ArrayList<>();
        String k = dayKey();
        for (Rec r : recs()) {
            if (k.equals(r.date)) out.add(r);
        }
        return out;
    }

    /**
     * السلسلة: أيام متتابعة فيها دقيقة دراسة واحدة على الأقل.
     * اليوم الحالي مسموح يكون فاضي بدون كسر السلسلة (لحد ما ينتهي اليوم).
     */
    public int streak() {
        Set<String> days = new HashSet<>();
        for (Rec r : recs()) {
            if (!r.failed && r.doneMin > 0) days.add(r.date);
        }
        Calendar c = Calendar.getInstance();
        String k = dayKey(c);
        if (!days.contains(k)) {
            c.add(Calendar.DAY_OF_YEAR, -1);
            if (!days.contains(dayKey(c))) return 0;
        }
        int n = 0;
        while (days.contains(dayKey(c))) {
            n++;
            c.add(Calendar.DAY_OF_YEAR, -1);
        }
        return n;
    }

    public int bestStreak() {
        Set<String> days = new HashSet<>();
        for (Rec r : recs()) {
            if (!r.failed && r.doneMin > 0) days.add(r.date);
        }
        int best = 0;
        for (String k : days) {
            try {
                Calendar c = Calendar.getInstance();
                c.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(k));
                Calendar p = (Calendar) c.clone();
                p.add(Calendar.DAY_OF_YEAR, -1);
                if (days.contains(dayKey(p))) continue;
                int run = 0;
                while (days.contains(dayKey(c))) {
                    run++;
                    c.add(Calendar.DAY_OF_YEAR, 1);
                }
                if (run > best) best = run;
            } catch (Exception ignored) {
            }
        }
        return best;
    }

    // ------------------------------------------------------------------- goal

    public int goal() {
        return sp.getInt("goal", 60);
    }

    public void setGoal(int m) {
        sp.edit().putInt("goal", m).apply();
    }

    // ---------------------------------------------------------------- blocking

    public Set<String> blocked() {
        Set<String> s = new HashSet<>();
        try {
            JSONArray a = new JSONArray(sp.getString("blocked", "[]"));
            for (int i = 0; i < a.length(); i++) s.add(a.getString(i));
        } catch (Exception ignored) {
        }
        return s;
    }

    public void setBlocked(Set<String> s) {
        JSONArray a = new JSONArray();
        for (String p : s) a.put(p);
        sp.edit().putString("blocked", a.toString()).apply();
    }

    public boolean isBlocked(String pkg) {
        return blocked().contains(pkg);
    }

    public void toggleBlocked(String pkg) {
        Set<String> s = blocked();
        if (!s.remove(pkg)) s.add(pkg);
        setBlocked(s);
    }

    public int blockedCount() {
        return blocked().size();
    }

    // ------------------------------------------------------------------- lock

    public long lockUntil() {
        return sp.getLong("lockUntil", 0L);
    }

    public boolean isLocked() {
        return System.currentTimeMillis() < lockUntil();
    }

    public long lockLeft() {
        return Math.max(0L, lockUntil() - System.currentTimeMillis());
    }

    public void lock(int minutes) {
        sp.edit().putLong("lockUntil", System.currentTimeMillis() + minutes * 60000L).apply();
    }

    public void unlock() {
        sp.edit().putLong("lockUntil", 0L).apply();
    }

    /** كم مرة كسرت القفل بالضغط المطوّل. */
    public int breaks() {
        return sp.getInt("breaks", 0);
    }

    public void addBreak(int minutesLost) {
        sp.edit().putInt("breaks", breaks() + 1)
                .putInt("breakMin", sp.getInt("breakMin", 0) + minutesLost)
                .apply();
    }

    public int breakMinutes() {
        return sp.getInt("breakMin", 0);
    }

    // --------------------------------------------------------------- reminder

    public boolean reminder() {
        return sp.getBoolean("reminder", true);
    }

    public void setReminder(boolean b) {
        sp.edit().putBoolean("reminder", b).apply();
    }

    public int remHour() {
        return sp.getInt("remHour", 19);
    }

    public int remMin() {
        return sp.getInt("remMin", 0);
    }

    public void setRemTime(int h, int m) {
        sp.edit().putInt("remHour", h).putInt("remMin", m).apply();
    }

    public String remLabel() {
        int h = remHour();
        int m = remMin();
        return (h < 10 ? "0" : "") + h + ":" + (m < 10 ? "0" : "") + m;
    }

    // ------------------------------------------------------------------ reset

    public void resetAll() {
        sp.edit().clear().apply();
    }
}
