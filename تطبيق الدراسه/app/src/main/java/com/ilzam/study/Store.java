package com.ilzam.study;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * حالة التطبيق كاملة: الجلسات، الجلسة الحيّة، نوافذ القفل المجدولة، التحدي، التقييم، الإعدادات.
 * كل شي JSON داخل SharedPreferences — بدون مكتبات وبدون قاعدة بيانات.
 */
public final class Store {

    /** جلسة مسجّلة. */
    public static final class Rec {
        public String id = "";
        public String date = "";
        public long start = 0L;
        public long end = 0L;
        public int plannedMin = 25;
        public int doneMin = 0;
        public String subject = "";
        public String lesson = "";
        public String photo = "";
        public String photoEnd = "";
        public int exits = 0;
        public boolean failed = false;
        public boolean finished = false;
        public boolean strict = false;
        public boolean phoneAway = false;
        /** 0 = ما انسأل، 1 = نعم، 2 = لا */
        public int qDone = 0;
        public int qUnder = 0;
        public int qMore = 0;
        public String reason = "";
        /** ملاحظة الطالب (يكتبها بعد الجلسة) */
        public String note = "";
        /** ملاحظة النظام التلقائية (تتولّد عند نهاية الجلسة) */
        public String sysNote = "";
        public boolean tampered = false;
        public int guardOff = 0;
    }

    /** الجلسة اللي عم تمشي هلق. محفوظة دايمًا حتى لو النظام قتل العملية. */
    public static final class Active {
        public String id = "";
        public String date = "";
        public long start = 0L;
        public long endAt = 0L;
        public int plannedMin = 25;
        public int exits = 0;
        public String subject = "";
        public String lesson = "";
        public String photo = "";
        public String photoEnd = "";
        public boolean strict = false;
        public boolean phoneAway = false;
        /** SystemClock.elapsedRealtime() وقت البداية — ما يتأثر بتغيير ساعة الجهاز */
        public long elapsedStart = 0L;
        /** System.currentTimeMillis() وقت البداية — لكشف قفزات الساعة */
        public long wallStart = 0L;
        public boolean tampered = false;
        public int guardOff = 0;
        /** إجمالي وقت الإيقاف (مللي، من ساعة التشغيل) */
        public long pausedTotal = 0L;
        /** وقت الإيقاف الحالي (elapsedRealtime) — 0 = شغّال */
        public long pausedAt = 0L;
    }

    /** نافذة قفل مجدولة (يومية أو أيام محددة). */
    public static final class Win {
        public String id = "";
        public String label = "";
        public int sh = 19;
        public int sm = 0;
        public int eh = 21;
        public int em = 0;
        /** بت 0 = الأحد … بت 6 = السبت */
        public int days = 127;
        public boolean strict = false;
        public boolean on = true;
    }

    public static final String[] DAY_AR = {"أحد", "اثن", "ثلا", "أرب", "خمي", "جمع", "سبت"};

    private static Store sInst;
    private final SharedPreferences sp;
    private final Context app;

    public static Store get(Context c) {
        if (sInst == null) sInst = new Store(c.getApplicationContext());
        return sInst;
    }

    private Store(Context c) {
        app = c;
        sp = c.getSharedPreferences("ilzam_state", Context.MODE_PRIVATE);
    }

    public Context context() {
        return app;
    }

    // =========================================================== التواريخ

    public static String dayKey() {
        return dayKey(System.currentTimeMillis());
    }

    public static String dayKey(long millis) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(millis));
    }

    public static String dayKey(Calendar c) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
    }

    public static String hourLabel(long millis) {
        return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(millis));
    }

    public static String dayLabel(String key) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(key);
            if (d == null) return key;
            return new SimpleDateFormat("d MMMM • EEEE", new Locale("ar")).format(d);
        } catch (Exception e) {
            return key;
        }
    }

    public static String shortDay(String key) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(key);
            if (d == null) return key;
            return new SimpleDateFormat("EEE", new Locale("ar")).format(d);
        } catch (Exception e) {
            return key;
        }
    }

    private static Calendar cal(String key) {
        try {
            Calendar c = Calendar.getInstance();
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(key);
            if (d != null) c.setTime(d);
            return c;
        } catch (Exception e) {
            return Calendar.getInstance();
        }
    }

    public static String addDays(String key, int n) {
        Calendar c = cal(key);
        c.add(Calendar.DAY_OF_YEAR, n);
        return dayKey(c);
    }

    // ========================================================= الجلسات

    public List<Rec> recs() {
        List<Rec> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString("recs", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(rec(a.getJSONObject(i)));
        } catch (Exception ignored) {
        }
        return out;
    }

    public void writeAll(List<Rec> list) {
        JSONArray a = new JSONArray();
        try {
            for (Rec r : list) a.put(json(r));
        } catch (Exception ignored) {
        }
        sp.edit().putString("recs", a.toString()).apply();
    }

    private static JSONObject json(Rec r) throws Exception {
        JSONObject o = new JSONObject();
        o.put("id", r.id);
        o.put("date", r.date);
        o.put("start", r.start);
        o.put("end", r.end);
        o.put("min", r.plannedMin);
        o.put("done", r.doneMin);
        o.put("subject", r.subject == null ? "" : r.subject);
        o.put("lesson", r.lesson == null ? "" : r.lesson);
        o.put("photo", r.photo == null ? "" : r.photo);
        o.put("photoEnd", r.photoEnd == null ? "" : r.photoEnd);
        o.put("exits", r.exits);
        o.put("failed", r.failed);
        o.put("finished", r.finished);
        o.put("strict", r.strict);
        o.put("phoneAway", r.phoneAway);
        o.put("qDone", r.qDone);
        o.put("qUnder", r.qUnder);
        o.put("qMore", r.qMore);
        o.put("reason", r.reason == null ? "" : r.reason);
        o.put("note", r.note == null ? "" : r.note);
        o.put("sysNote", r.sysNote == null ? "" : r.sysNote);
        o.put("tampered", r.tampered);
        o.put("guardOff", r.guardOff);
        return o;
    }

    private static Rec rec(JSONObject o) {
        Rec r = new Rec();
        r.id = o.optString("id", "");
        r.date = o.optString("date", "");
        r.start = o.optLong("start", 0L);
        r.end = o.optLong("end", 0L);
        r.plannedMin = o.optInt("min", 25);
        r.doneMin = o.optInt("done", 0);
        r.subject = o.optString("subject", "");
        r.lesson = o.optString("lesson", "");
        r.photo = o.optString("photo", "");
        r.photoEnd = o.optString("photoEnd", "");
        r.exits = o.optInt("exits", 0);
        r.failed = o.optBoolean("failed", false);
        r.finished = o.optBoolean("finished", false);
        r.strict = o.optBoolean("strict", false);
        r.phoneAway = o.optBoolean("phoneAway", false);
        r.qDone = o.optInt("qDone", 0);
        r.qUnder = o.optInt("qUnder", 0);
        r.qMore = o.optInt("qMore", 0);
        r.reason = o.optString("reason", "");
        r.note = o.optString("note", "");
        // نسخ احتياطية قديمة ما فيها sysNote — بتفشل بهدوء لـ ""
        r.sysNote = o.optString("sysNote", "");
        r.tampered = o.optBoolean("tampered", false);
        r.guardOff = o.optInt("guardOff", 0);
        return r;
    }

    public void save(Rec r) {
        if (r.id == null || r.id.isEmpty()) r.id = "r" + System.currentTimeMillis();
        if (r.date == null || r.date.isEmpty()) r.date = dayKey(r.start);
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
        writeAll(list);
    }

    public Rec byId(String id) {
        if (id == null) return null;
        for (Rec r : recs()) if (r.id.equals(id)) return r;
        return null;
    }

    public int minutesOn(String date) {
        int t = 0;
        for (Rec r : recs()) {
            if (date.equals(r.date) && r.finished && !r.failed) t += r.doneMin;
        }
        return t;
    }

    public int minutesToday() {
        return minutesOn(dayKey());
    }

    public List<Rec> todayRecs() {
        List<Rec> out = new ArrayList<>();
        String k = dayKey();
        for (Rec r : recs()) if (k.equals(r.date)) out.add(r);
        return out;
    }

    // ========================================================= الجلسة الحيّة

    public Active active() {
        String s = sp.getString("active", "");
        if (s == null || s.isEmpty()) return null;
        try {
            JSONObject o = new JSONObject(s);
            Active a = new Active();
            a.id = o.optString("id", "");
            a.date = o.optString("date", "");
            a.start = o.optLong("start", 0L);
            a.endAt = o.optLong("endAt", 0L);
            a.plannedMin = o.optInt("min", 25);
            a.exits = o.optInt("exits", 0);
            a.subject = o.optString("subject", "");
            a.lesson = o.optString("lesson", "");
            a.photo = o.optString("photo", "");
            a.photoEnd = o.optString("photoEnd", "");
            a.strict = o.optBoolean("strict", false);
            a.phoneAway = o.optBoolean("phoneAway", false);
            a.elapsedStart = o.optLong("elapsedStart", 0L);
            a.wallStart = o.optLong("wallStart", 0L);
            a.tampered = o.optBoolean("tampered", false);
            a.guardOff = o.optInt("guardOff", 0);
            a.pausedTotal = o.optLong("pausedTotal", 0L);
            a.pausedAt = o.optLong("pausedAt", 0L);
            if (a.id.isEmpty()) return null;
            return a;
        } catch (Exception e) {
            return null;
        }
    }

    public void setActive(Active a) {
        if (a == null) {
            sp.edit().remove("active").apply();
            return;
        }
        try {
            JSONObject o = new JSONObject();
            o.put("id", a.id);
            o.put("date", a.date);
            o.put("start", a.start);
            o.put("endAt", a.endAt);
            o.put("min", a.plannedMin);
            o.put("exits", a.exits);
            o.put("subject", a.subject);
            o.put("lesson", a.lesson);
            o.put("photo", a.photo);
            o.put("photoEnd", a.photoEnd);
            o.put("strict", a.strict);
            o.put("phoneAway", a.phoneAway);
            o.put("elapsedStart", a.elapsedStart);
            o.put("wallStart", a.wallStart);
            o.put("tampered", a.tampered);
            o.put("guardOff", a.guardOff);
            o.put("pausedTotal", a.pausedTotal);
            o.put("pausedAt", a.pausedAt);
            sp.edit().putString("active", o.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public void clearActive() {
        sp.edit().remove("active").apply();
    }

    /**
     * يقفل الجلسة الحيّة ويحوّلها لسجل مكتمل.
     * تُستدعى من المؤقّت، من تنبيه نهاية الجلسة، أو عند إعادة فتح التطبيق.
     */
    public Rec finishActive() {
        Active a = active();
        if (a == null) return null;

        Rec r = byId(a.id);
        if (r == null) {
            r = new Rec();
            r.id = a.id;
            r.date = a.date;
            r.start = a.start;
            r.plannedMin = a.plannedMin;
        }
        r.subject = a.subject;
        r.lesson = a.lesson;
        r.photo = a.photo;
        r.photoEnd = a.photoEnd;
        r.exits = a.exits;
        r.strict = a.strict;
        r.phoneAway = a.phoneAway;
        r.tampered = a.tampered;
        r.guardOff = a.guardOff;
        r.doneMin = a.plannedMin;
        r.end = a.endAt;
        r.failed = false;
        r.finished = true;
        save(r);

        clearActive();
        sp.edit().putLong("lockUntil", 0L)
                .putString("pendingReview", r.id)
                .remove("aliveAt")
                .apply();
        Alarms.cancelSessionEnd(app);
        return r;
    }

    /** جلسة انتهى وقتها والنظام كان مقتول: بترجع السجل المقفول أو null. */
    public Rec recoverIfExpired() {
        Active a = active();
        if (a == null) return null;
        if (a.pausedAt > 0L) return null; // موقوف = الوقت ما بيمشي
        if (sessionLeft(a) <= 0L) return finishActive();
        return null;
    }

    /** جلسة قديمة أكثر من 12 ساعة بعد نهايتها = متروكة. */
    public void dropStale() {
        Active a = active();
        if (a == null) return;
        if (System.currentTimeMillis() > a.endAt + 12L * 3600_000L) clearActive();
    }

    /**
     * الوقت الباقي محسوب على ساعة تشغيل الجهاز (elapsedRealtime)، بدون وقت الإيقاف.
     * يعني تقديم/تأخير ساعة الجهاز ما بينقص ولا بيزيد الجلسة.
     */
    public long sessionLeft() {
        Active a = active();
        return a == null ? 0L : sessionLeft(a);
    }

    private long sessionLeft(Active a) {
        if (a == null) return 0L;
        long el = SystemClock.elapsedRealtime();
        if (a.elapsedStart <= 0L || el < a.elapsedStart) {
            return Math.max(0L, a.endAt - System.currentTimeMillis());
        }
        long used = el - a.elapsedStart - Math.max(0L, a.pausedTotal);
        if (a.pausedAt > 0L) {
            used -= Math.max(0L, el - a.pausedAt);
        }
        return Math.max(0L, a.plannedMin * 60000L - used);
    }

    public boolean isPaused() {
        Active a = active();
        return a != null && a.pausedAt > 0L;
    }

    /**
     * إيقاف مؤقت: يشتغل لما تفتح تطبيق محجوب — وقتك ما بيناكل وأنت برا الدراسة.
     * بيرجع true إذا فعلاً ووقف.
     */
    public boolean pauseSession() {
        Active a = active();
        if (a == null || a.pausedAt > 0L) return false;
        a.pausedAt = SystemClock.elapsedRealtime();
        setActive(a);
        return true;
    }

    /**
     * رجوع للدراسة: نجمع وقت الإيقاف، نعيد حساب نهاية الجلسة على الساعة الحقيقية،
     * ونعيد جدولة منبّه النهاية حتى ما تنقفل بالغلط.
     */
    public void resumeSession() {
        Active a = active();
        if (a == null || a.pausedAt <= 0L) return;
        long el = SystemClock.elapsedRealtime();
        a.pausedTotal += Math.max(0L, el - a.pausedAt);
        a.pausedAt = 0L;
        long left = sessionLeft(a);
        a.endAt = System.currentTimeMillis() + left;
        setActive(a);
        if (left > 0L) {
            Alarms.scheduleSessionEnd(context(), a.endAt);
        }
    }

    public boolean sessionExpired() {
        Active a = active();
        return a != null && sessionLeft() <= 0L;
    }

    /** كم مضى من الجلسة بالمللي (للتقدم). */
    public long sessionElapsed() {
        Active a = active();
        if (a == null) return 0L;
        long total = a.plannedMin * 60000L;
        return Math.max(0L, total - sessionLeft());
    }

    /**
     * هل تغيّرت ساعة الجهاز بشكل مفاجئ أثناء الجلسة؟
     * مقارنة الوقت المتوقع (وقت البداية + المنقضي الحقيقي) بالوقت الحالي.
     */
    public boolean clockJumped(long toleranceMs) {
        Active a = active();
        if (a == null || a.elapsedStart <= 0L) return false;
        long el = SystemClock.elapsedRealtime();
        if (el < a.elapsedStart) return false;
        long expected = a.wallStart + (el - a.elapsedStart);
        return Math.abs(System.currentTimeMillis() - expected) > toleranceMs;
    }

    // ========================================================= المخالفات والدين

    /** آخر مخالفة: نصها ووقتها (للتشخيص). */
    public String lastViolation() {
        return sp.getString("lastViol", "");
    }

    public long lastViolationAt() {
        return sp.getLong("lastViolAt", 0L);
    }

    /** يسجّل مخالفة: +عدّاد محاولات، +دين دراسي، +نص المخالفة. */
    public void violation(String why, int debtMin) {
        sp.edit()
                .putInt("attempts", attempts() + 1)
                .putString("lastViol", why == null ? "" : why)
                .putLong("lastViolAt", System.currentTimeMillis())
                .apply();
        if (debtMin > 0) addDebt(debtMin);
    }

    /** دين دراسي: دقايق جزائية بتنضاف على الجلسة الجاية. */
    public int debt() {
        return sp.getInt("debt", 0);
    }

    public void addDebt(int min) {
        if (min <= 0) return;
        sp.edit().putInt("debt", Math.min(60, debt() + min)).apply();
    }

    /** يستهلك جزء من الدين ويضيفه على الجلسة الجاية (بحد أقصى ٢٠ دقيقة). */
    public int consumeDebt() {
        int d = Math.min(20, debt());
        if (d > 0) sp.edit().putInt("debt", debt() - d).apply();
        return d;
    }

    // ========================================================= حياة العملية

    /** بصمة بتتحدّث أثناء الجلسة: بتفضح الإغلاق القسري عند إعادة الفتح. */
    public void aliveMark() {
        sp.edit().putLong("aliveAt", System.currentTimeMillis()).apply();
    }

    public void aliveClear() {
        sp.edit().remove("aliveAt").apply();
    }

    /**
     * إذا في جلسة حيّة وعلامة الحياة قديمة، معنى ذلك إن التطبيق انقتل/انغلق قسريًا.
     * نسجّل مخالفة بس ما نضيّع الجلسة — الوقت بضل محسوب.
     */
    public boolean detectSilentKill(long maxGapMs) {
        Active a = active();
        if (a == null) return false;
        long alive = sp.getLong("aliveAt", 0L);
        if (alive <= 0L) return false;
        long gap = System.currentTimeMillis() - alive;
        if (gap <= maxGapMs) return false;
        a.exits++;
        setActive(a);
        violation("انقطاع قسري للتطبيق", 5);
        aliveMark();
        return true;
    }

    /** تسجيل خروج/هروب فوري — مع منطقة أمان لمنع العد المزدوج. */
    public boolean recordEscape(String why, long throttleMs) {
        Active a = active();
        if (a == null) return false;
        long now = System.currentTimeMillis();
        if (now - sp.getLong("lastEscapeAt", 0L) < throttleMs) return false;
        a.exits++;
        setActive(a);
        sp.edit().putLong("lastEscapeAt", now).apply();
        violation(why, 5);
        return true;
    }

    /**
     * تصفير منطقة الأمان عند رجوع المستخدم لشاشة الدراسة،
     * حتى محاولة الهروب الجديدة تنحسب فورًا بدل ما تبلعها الـ throttle.
     */
    public void resetEscapeThrottle() {
        sp.edit().putLong("lastEscapeAt", 0L).apply();
    }

    // ========================================================= تطبيق الكاميرا

    /** نتذكر تطبيق الكاميرا حتى ما ينحسب خروج أثناء التصوير. */
    public void setCamera(String pkg) {
        sp.edit().putString("cameraPkg", pkg == null ? "" : pkg)
                .putLong("cameraAt", System.currentTimeMillis()).apply();
    }

    public boolean isCamera(String pkg) {
        if (pkg == null) return false;
        if (!pkg.equals(sp.getString("cameraPkg", ""))) return false;
        return System.currentTimeMillis() - sp.getLong("cameraAt", 0L) < 10L * 60000L;
    }

    // ========================================================= تشخيص

    public void setLastForeground(String pkg) {
        long now = System.currentTimeMillis();
        if (pkg != null && pkg.equals(lastFgMemo) && now - lastFgAt < 1500L) return;
        lastFgMemo = pkg;
        lastFgAt = now;
        sp.edit().putString("lastFg", pkg == null ? "" : pkg)
                .putLong("lastFgAt", now).apply();
    }

    private String lastFgMemo = "";
    private long lastFgAt = 0L;

    public String lastForeground() {
        return sp.getString("lastFg", "");
    }

    public long lastForegroundAt() {
        return sp.getLong("lastFgAt", 0L);
    }

    public void countBlock() {
        sp.edit().putInt("blockCount", sp.getInt("blockCount", 0) + 1).apply();
    }

    public int blockCount() {
        return sp.getInt("blockCount", 0);
    }

    public String pendingReview() {
        return sp.getString("pendingReview", "");
    }

    public void clearPendingReview() {
        sp.edit().remove("pendingReview").apply();
    }

    // ========================================================= الالتزام

    /**
     * السلسلة: أيام متتابعة فيها دقيقة دراسة واحدة على الأقل.
     * اليوم الحالي مسموح يكون فاضي بدون كسر.
     */
    public int streak() {
        Set<String> days = doneDays();
        Calendar c = Calendar.getInstance();
        if (!days.contains(dayKey(c))) {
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

    private Set<String> doneDays() {
        Set<String> days = new HashSet<>();
        for (Rec r : recs()) {
            // جلسة فيها ٣ خروجات أو أكثر ما بتحسب للسلسلة — الوقت بضل محسوب
            if (r.finished && !r.failed && r.doneMin > 0 && r.exits < 3) days.add(r.date);
        }
        return days;
    }

    /** جلسات مكتملة بس ما بتحسب للسلسلة (خروجات كثيرة). */
    public int brokenStreakSessions() {
        int n = 0;
        for (Rec r : recs()) if (r.finished && !r.failed && r.exits >= 3) n++;
        return n;
    }

    /** جلسات فيها تلاعب بساعة الجهاز. */
    public int tamperedCount() {
        int n = 0;
        for (Rec r : recs()) if (r.tampered) n++;
        return n;
    }

    public int bestStreak() {
        Set<String> days = doneDays();
        int best = 0;
        for (String k : days) {
            if (days.contains(addDays(k, -1))) continue;
            int run = 0;
            String cur = k;
            while (days.contains(cur)) {
                run++;
                cur = addDays(cur, 1);
            }
            if (run > best) best = run;
        }
        return best;
    }

    public int goal() {
        return sp.getInt("goal", 60);
    }

    public void setGoal(int m) {
        sp.edit().putInt("goal", m).apply();
    }

    // ========================================================= النقاط والإحصاء

    public int successCount() {
        int n = 0;
        for (Rec r : recs()) if (r.finished && !r.failed) n++;
        return n;
    }

    public int failCount() {
        int n = 0;
        for (Rec r : recs()) if (r.failed) n++;
        return n;
    }

    public int totalMinutes() {
        int t = 0;
        for (Rec r : recs()) if (r.finished && !r.failed) t += r.doneMin;
        return t;
    }

    public int totalExits() {
        int t = 0;
        for (Rec r : recs()) t += r.exits;
        return t;
    }

    /** متوسط الخروج لكل جلسة (٪ من الجلسات اللي فيها خروج واحد أو أكثر). */
    public int exitRatePct() {
        List<Rec> all = recs();
        if (all.isEmpty()) return 0;
        int withExit = 0;
        for (Rec r : all) if (r.exits > 0) withExit++;
        return Math.round(withExit * 100f / all.size());
    }

    /** نقاط الالتزام: دقايق − عقوبات الكسر/الفشل/الجلسات القذرة + مكافأة السلسلة. */
    public int points() {
        return Score.points(totalMinutes(), breaks(), failCount(), streak(),
                brokenStreakSessions());
    }

    // ========================================================= الرتب والشارات

    public int rankIndex() {
        return Score.rankIndex(points());
    }

    public String rankName() {
        return Score.rankName(points());
    }

    public int rankFloor() {
        return Score.rankFloor(points());
    }

    public int rankNext() {
        return Score.rankNext(points());
    }

    public float rankProgress() {
        return Score.rankProgress(points());
    }

    /** جلسة نظيفة ١٠٠٪: مكتملة، بلا خروج، بلا تعطيل قفل، وبلا تلاعب. */
    public static boolean clean(Rec r) {
        return r != null && Score.clean(r.finished, r.failed, r.exits, r.guardOff, r.tampered);
    }

    public int cleanCount() {
        int n = 0;
        for (Rec r : recs()) if (clean(r)) n++;
        return n;
    }

    /** آخر جلسة مسكّرة (للبطاقة والملخص). */
    public Rec lastFinished() {
        Rec best = null;
        for (Rec r : recs()) {
            if (!r.finished) continue;
            if (best == null || r.start > best.start) best = r;
        }
        return best;
    }

    // ========================================================= عدم الإزعاج

    public boolean dnd() {
        return sp.getBoolean("dndOn", false);
    }

    public void setDnd(boolean b) {
        sp.edit().putBoolean("dndOn", b).apply();
    }

    /** فلتر الإزعاج السابق (-1 = التطبيق ما غيّر شي). */
    public int dndPrev() {
        return sp.getInt("dndPrev", -1);
    }

    public void setDndPrev(int v) {
        sp.edit().putInt("dndPrev", v).apply();
    }

    /** دقايق آخر ٧ أيام، من الأقدم للأحدث. */
    public int[] last7() {
        int[] out = new int[7];
        String today = dayKey();
        for (int i = 0; i < 7; i++) out[i] = minutesOn(addDays(today, -(6 - i)));
        return out;
    }

    public String[] last7Keys() {
        String[] out = new String[7];
        String today = dayKey();
        for (int i = 0; i < 7; i++) out[i] = addDays(today, -(6 - i));
        return out;
    }

    public String bestWeekday() {
        int[] byDow = new int[7];
        for (Rec r : recs()) {
            if (!r.finished || r.failed) continue;
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(r.start);
            byDow[c.get(Calendar.DAY_OF_WEEK) - 1] += r.doneMin;
        }
        int best = -1, bestV = 0;
        for (int i = 0; i < 7; i++) {
            if (byDow[i] > bestV) {
                bestV = byDow[i];
                best = i;
            }
        }
        return best < 0 ? "—" : "ال" + DAY_AR[best] + " · " + Ui.span(bestV);
    }

    /** أكثر وقت بالتزامًا: صباح، عصر، مساء، ليل. */
    public String bestBucket() {
        int[] b = new int[4];
        for (Rec r : recs()) {
            if (!r.finished || r.failed) continue;
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(r.start);
            int h = c.get(Calendar.HOUR_OF_DAY);
            int idx;
            if (h >= 5 && h < 12) idx = 0;
            else if (h >= 12 && h < 17) idx = 1;
            else if (h >= 17 && h < 22) idx = 2;
            else idx = 3;
            b[idx] += r.doneMin;
        }
        String[] names = {"صباح (٥–١٢)", "عصر (١٢–٥)", "مساء (٥–١٠)", "ليل (١٠–٥)"};
        int best = -1, bestV = 0;
        for (int i = 0; i < 4; i++) {
            if (b[i] > bestV) {
                bestV = b[i];
                best = i;
            }
        }
        return best < 0 ? "—" : names[best];
    }

    // التقييم الصادق
    public int answers(int kind, int value) {
        int n = 0;
        for (Rec r : recs()) {
            int v = kind == 0 ? r.qDone : kind == 1 ? r.qUnder : r.qMore;
            if (v == value) n++;
        }
        return n;
    }

    public int answeredCount() {
        int n = 0;
        for (Rec r : recs()) if (r.qDone > 0) n++;
        return n;
    }

    public List<String> reasons() {
        List<String> out = new ArrayList<>();
        int[] counts = new int[6];
        String[] names = {"تشتت", "تعب", "التلفون", "ما كان عندي خلق", "ظرف طارئ", "المادة صعبة"};
        for (Rec r : recs()) {
            if (r.reason == null || r.reason.isEmpty()) continue;
            for (int i = 0; i < names.length; i++) if (names[i].equals(r.reason)) counts[i]++;
        }
        for (int i = 0; i < names.length; i++) if (counts[i] > 0) out.add(names[i] + " · " + counts[i]);
        return out;
    }

    // ========================================================= القفل

    public long lockUntil() {
        return sp.getLong("lockUntil", 0L);
    }

    public void unlock() {
        sp.edit().putLong("lockUntil", 0L).apply();
    }

    public void lock(int minutes) {
        sp.edit().putLong("lockUntil", System.currentTimeMillis() + minutes * 60000L).apply();
    }

    public boolean manualLocked() {
        return System.currentTimeMillis() < lockUntil();
    }

    /** نافذة مجدولة فعّالة هلق. */
    public Win currentWindow() {
        long now = System.currentTimeMillis();
        for (Win w : winList()) {
            if (inWindow(w, now)) return w;
        }
        return null;
    }

    public boolean windowActive() {
        return currentWindow() != null;
    }
    public boolean isLocked() {
        return manualLocked() || windowActive();
    }

    public long lockLeft() {
        long manual = Math.max(0L, lockUntil() - System.currentTimeMillis());
        long win = windowLeft();
        return Math.max(manual, win);
    }

    private long windowLeft() {
        Win w = currentWindow();
        if (w == null) return 0L;
        return Math.max(0L, windowEndAt(w) - System.currentTimeMillis());
    }

    public boolean strictNow() {
        Active a = active();
        if (a != null && a.strict) return true;
        Win w = currentWindow();
        return w != null && w.strict;
    }

    public boolean shouldBlock(String pkg) {
        return isLocked() && isBlocked(pkg);
    }

    public static boolean inWindow(Win w, long now) {
        if (!w.on) return false;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        int dow = c.get(Calendar.DAY_OF_WEEK) - 1;
        int bit = 1 << dow;
        int minutes = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        int start = w.sh * 60 + w.sm;
        int end = w.eh * 60 + w.em;

        if (start == end) return false;
        if (start < end) {
            return (w.days & bit) != 0 && minutes >= start && minutes < end;
        }
        // نافذة تعبر منتصف الليل
        if (minutes >= start) return (w.days & bit) != 0;
        if (minutes < end) {
            int prev = (dow + 6) % 7;
            return (w.days & (1 << prev)) != 0;
        }
        return false;
    }

    public static long windowEndAt(Win w) {
        Calendar c = Calendar.getInstance();
        int nowMin = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        int end = w.eh * 60 + w.em;
        if (end > nowMin) {
            c.set(Calendar.HOUR_OF_DAY, w.eh);
            c.set(Calendar.MINUTE, w.em);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
        } else {
            c.set(Calendar.HOUR_OF_DAY, w.eh);
            c.set(Calendar.MINUTE, w.em);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            c.add(Calendar.DAY_OF_YEAR, 1);
        }
        return c.getTimeInMillis();
    }

    public static String winLabel(Win w) {
        return two(w.sh) + ":" + two(w.sm) + " → " + two(w.eh) + ":" + two(w.em);
    }

    public static String two(int v) {
        return (v < 10 ? "0" : "") + v;
    }

    public static String daysLabel(int mask) {
        if (mask == 127) return "كل يوم";
        if (mask == 0) return "ما في أيام";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 7; i++) if ((mask & (1 << i)) != 0) sb.append(DAY_AR[i]).append(" ");
        return sb.toString().trim();
    }

    public List<Win> windows() {
        return new ArrayList<>(winList());
    }

    /** قائمة النوافذ من الكاش (بدون نسخ) — للمسار الساخن في خدمة الحجب */
    private List<Win> winList() {
        long now = System.currentTimeMillis();
        if (winCache == null || now - winCacheAt > 1000L) {
            winCache = readWindows();
            winCacheAt = now;
        }
        return winCache;
    }

    private List<Win> readWindows() {
        List<Win> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString("windows", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Win w = new Win();
                w.id = o.optString("id", "");
                w.label = o.optString("label", "");
                w.sh = o.optInt("sh", 19);
                w.sm = o.optInt("sm", 0);
                w.eh = o.optInt("eh", 21);
                w.em = o.optInt("em", 0);
                w.days = o.optInt("days", 127);
                w.strict = o.optBoolean("strict", false);
                w.on = o.optBoolean("on", true);
                out.add(w);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public void saveWindows(List<Win> list) {
        winCache = new ArrayList<>(list);
        winCacheAt = System.currentTimeMillis();
        JSONArray a = new JSONArray();
        try {
            for (Win w : list) {
                JSONObject o = new JSONObject();
                o.put("id", w.id);
                o.put("label", w.label);
                o.put("sh", w.sh);
                o.put("sm", w.sm);
                o.put("eh", w.eh);
                o.put("em", w.em);
                o.put("days", w.days);
                o.put("strict", w.strict);
                o.put("on", w.on);
                a.put(o);
            }
        } catch (Exception ignored) {
        }
        sp.edit().putString("windows", a.toString()).apply();
    }

    public void removeWindow(String id) {
        List<Win> list = windows();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(id)) {
                list.remove(i);
                break;
            }
        }
        saveWindows(list);
    }

    // ========================================================= التطبيقات المحجوبة

    /** كاش في الذاكرة — القراءة من الـ prefs على كل حدث كانت تضيف تأخير للحجب */
    private Set<String> blockedCache;
    private List<Win> winCache;
    private long winCacheAt = 0L;

    private Set<String> readBlocked() {
        Set<String> s = new HashSet<>();
        try {
            JSONArray a = new JSONArray(sp.getString("blocked", "[]"));
            for (int i = 0; i < a.length(); i++) s.add(a.getString(i));
        } catch (Exception ignored) {
        }
        return s;
    }

    public Set<String> blocked() {
        if (blockedCache == null) blockedCache = readBlocked();
        return new HashSet<>(blockedCache);
    }

    public void setBlocked(Set<String> s) {
        blockedCache = new HashSet<>(s);
        JSONArray a = new JSONArray();
        for (String p : s) a.put(p);
        sp.edit().putString("blocked", a.toString()).apply();
    }

    public boolean isBlocked(String pkg) {
        if (pkg == null) return false;
        if (blockedCache == null) blockedCache = readBlocked();
        return blockedCache.contains(pkg);
    }

    public void toggleBlocked(String pkg) {
        Set<String> s = blocked();
        if (!s.remove(pkg)) s.add(pkg);
        setBlocked(s);
    }

    public int blockedCount() {
        return blocked().size();
    }

    public String blockedLabel() {
        int n = blockedCount();
        return n == 0 ? "ما في تطبيقات محددة" : n + " تطبيق محجوب";
    }

    // ========================================================= الكسر

    public int breaks() {
        return sp.getInt("breaks", 0);
    }

    public int breakMinutes() {
        return sp.getInt("breakMin", 0);
    }

    public void addBreak(int minutesLost) {
        sp.edit().putInt("breaks", breaks() + 1)
                .putInt("breakMin", breakMinutes() + minutesLost)
                .apply();
    }

    /** كل محاولة كسر التزام بالوضع الصارم تنسجل. */
    public int attempts() {
        return sp.getInt("attempts", 0);
    }

    public void addAttempt() {
        sp.edit().putInt("attempts", attempts() + 1).apply();
    }

    // ========================================================= التذكير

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
        return two(remHour()) + ":" + two(remMin());
    }

    // ========================================================= الموادي

    public List<String> subjects() {
        List<String> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString("subjects", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        } catch (Exception ignored) {
        }
        if (out.isEmpty()) {
            out.add("رياضيات");
            out.add("عربي");
            out.add("إنجليزي");
            out.add("تاريخ الأردن");
        }
        return out;
    }

    public void saveSubjects(List<String> list) {
        JSONArray a = new JSONArray();
        for (String s : list) if (!s.trim().isEmpty()) a.put(s.trim());
        sp.edit().putString("subjects", a.toString()).apply();
    }

    public void addSubject(String name) {
        if (name == null || name.trim().isEmpty()) return;
        List<String> list = subjects();
        for (String s : list) if (s.equalsIgnoreCase(name.trim())) return;
        list.add(name.trim());
        saveSubjects(list);
    }

    // ========================================================= تحدي ٧ أيام

    public String challengeStart() {
        return sp.getString("chalStart", "");
    }

    public boolean challengeOn() {
        String s = challengeStart();
        if (s.isEmpty()) return false;
        return !dayKey().equals(addDays(s, 7)) && addDays(s, 7).compareTo(dayKey()) > 0;
    }

    public void startChallenge() {
        sp.edit().putString("chalStart", dayKey()).apply();
    }

    public void clearChallenge() {
        sp.edit().remove("chalStart").apply();
    }

    public int challengeNeed() {
        return Math.max(15, goal() / 2);
    }

    /** حالة ٧ أيام: 0 = فايت، 1 = تم، 2 = جاي، 3 = اليوم */
    public int[] challengeCells() {
        int[] cells = new int[7];
        String s = challengeStart();
        if (s.isEmpty()) return cells;
        String today = dayKey();
        for (int i = 0; i < 7; i++) {
            String day = addDays(s, i);
            boolean met = minutesOn(day) >= challengeNeed();
            if (day.compareTo(today) > 0) cells[i] = 2;
            else if (day.equals(today)) cells[i] = met ? 1 : 3;
            else cells[i] = met ? 1 : 0;
        }
        return cells;
    }

    public int challengeDoneDays() {
        int n = 0;
        for (int v : challengeCells()) if (v == 1) n++;
        return n;
    }

    // ============================================== الحلم والنبرة والرسائل

    /** الحلم كما كتبه المستخدم (ممكن فاضي). */
    public String dreamRaw() {
        return sp.getString("dream_goal", "");
    }

    /** الحلم جاهز للعرض — مع بديل طبيعي إذا فاضي. */
    public String dream() {
        return Motivation.dream(dreamRaw());
    }

    public boolean hasDream() {
        return !dreamRaw().trim().isEmpty();
    }

    public void setDream(String d) {
        sp.edit().putString("dream_goal", d == null ? "" : d.trim()).apply();
    }

    public int tone() {
        int t = sp.getInt("motivation_tone", Motivation.TONE_BALANCED);
        return (t < 0 || t > 2) ? Motivation.TONE_BALANCED : t;
    }

    public void setTone(int t) {
        sp.edit().putInt("motivation_tone", t).apply();
    }

    public String toneLabel() {
        switch (tone()) {
            case Motivation.TONE_ROAST:
                return "بهدلة قوية";
            case Motivation.TONE_CALM:
                return "تحفيز هادئ";
            default:
                return "متوازن";
        }
    }

    public boolean allowRoast() {
        return sp.getBoolean("allow_roast", true);
    }

    public void setAllowRoast(boolean b) {
        sp.edit().putBoolean("allow_roast", b).apply();
    }

    /** آخر ٨ رسائل معروضة (قوالب خام) — لمنع التكرار. */
    public List<String> recentMsgs() {
        List<String> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(sp.getString("msg_recent", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, "");
                if (!s.isEmpty()) out.add(s);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public void pushRecentMsg(String raw) {
        if (raw == null || raw.isEmpty()) return;
        List<String> list = recentMsgs();
        list.remove(raw);
        list.add(raw);
        while (list.size() > 8) list.remove(0);
        JSONArray arr = new JSONArray();
        for (String s : list) arr.put(s);
        sp.edit().putString("msg_recent", arr.toString()).apply();
    }

    /** رسالة جاهزة لفئة معيّنة — بتسجّل نفسها بمنع التكرار. */
    public Motivation.Msg coach(int cat) {
        Motivation.Msg m = Motivation.pick(cat, tone(), allowRoast(), dreamRaw(),
                recentMsgs(), System.currentTimeMillis() + cat * 7919L);
        pushRecentMsg(m.raw);
        return m;
    }

    /** رسالة جاهزة بدون تسجيل (للمقارنة أو العرض السريع). */
    public String coachPeek(int cat) {
        return Motivation.pick(cat, tone(), allowRoast(), dreamRaw(),
                recentMsgs(), System.currentTimeMillis()).text;
    }

    // ========================================================= صحة البيانات

    /** يحذف الإشارات لصور مفقودة أو تالفة + ينظف الملفات اليتيمة. */
    public void sanitize(Context c) {
        List<Rec> list = recs();
        boolean changed = false;
        Set<String> used = new HashSet<>();
        for (Rec r : list) {
            if (!r.photo.isEmpty()) {
                File f = Photos.file(c, r.photo);
                if (f.exists() && f.length() > 512L) used.add(r.photo);
                else {
                    r.photo = "";
                    changed = true;
                }
            }
            if (!r.photoEnd.isEmpty()) {
                File f = Photos.file(c, r.photoEnd);
                if (f.exists() && f.length() > 512L) used.add(r.photoEnd);
                else {
                    r.photoEnd = "";
                    changed = true;
                }
            }
        }

        Active a = active();
        if (a != null) {
            if (!a.photo.isEmpty()) used.add(a.photo);
            if (!a.photoEnd.isEmpty()) used.add(a.photoEnd);
        }

        if (changed) writeAll(list);

        // ما منمسح أي صورة أقدم من ٣ أيام إلا إذا مش مستعملة
        // (بما فيها صور الجلسة الحيّة والجلسة اللي بتنتظر التقييم — محميّة فوق).
        long cutoff = System.currentTimeMillis() - 3L * 24 * 3600_000L;
        File[] files = Photos.dir(c).listFiles();
        if (files != null) {
            for (File f : files) {
                if (used.contains(f.getName())) continue;
                if (f.lastModified() < cutoff) f.delete();
            }
        }
    }

    // ========================================================= مسح

    public void resetAll() {
        String chal = sp.getString("chalStart", "");
        sp.edit().clear().apply();
        if (!chal.isEmpty()) sp.edit().putString("chalStart", chal).apply();
    }

    /** تصدير كل الحالة كـ JSON (للنسخة الاحتياطية). */
    public String dumpJson() {
        JSONObject root = new JSONObject();
        try {
            JSONArray arr = new JSONArray();
            for (Rec r : recs()) arr.put(json(r));
            root.put("recs", arr);
            root.put("version", 2);
            root.put("goal", goal());
            root.put("reminder", reminder());
            root.put("remHour", remHour());
            root.put("remMin", remMin());
            root.put("breaks", breaks());
            root.put("breakMin", breakMinutes());
            root.put("attempts", attempts());
            root.put("debt", debt());

            JSONArray b = new JSONArray();
            for (String s : blocked()) b.put(s);
            root.put("blocked", b);

            JSONArray w = new JSONArray();
            for (Win win : windows()) {
                JSONObject o = new JSONObject();
                o.put("id", win.id);
                o.put("label", win.label);
                o.put("sh", win.sh);
                o.put("sm", win.sm);
                o.put("eh", win.eh);
                o.put("em", win.em);
                o.put("days", win.days);
                o.put("strict", win.strict);
                o.put("on", win.on);
                w.put(o);
            }
            root.put("windows", w);

            JSONArray sub = new JSONArray();
            for (String s : subjects()) sub.put(s);
            root.put("subjects", sub);
            root.put("chalStart", challengeStart());
            root.put("exportedAt", System.currentTimeMillis());
        } catch (Exception ignored) {
        }
        return root.toString();
    }

    /** استرجاع من JSON نسخة احتياطية. */
    public boolean restoreJson(String json) {
        try {
            JSONObject root = new JSONObject(json);
            if (!root.has("recs")) return false;
            JSONArray arr = root.optJSONArray("recs");
            if (arr != null) sp.edit().putString("recs", arr.toString()).apply();
            if (root.has("goal")) sp.edit().putInt("goal", root.optInt("goal", 60)).apply();
            sp.edit()
                    .putBoolean("reminder", root.optBoolean("reminder", true))
                    .putInt("remHour", root.optInt("remHour", 19))
                    .putInt("remMin", root.optInt("remMin", 0))
                    .putInt("breaks", root.optInt("breaks", 0))
                    .putInt("breakMin", root.optInt("breakMin", 0))
                    .putInt("attempts", root.optInt("attempts", 0))
                    .putInt("debt", root.optInt("debt", 0))
                    .putString("blocked", root.optJSONArray("blocked") == null
                            ? "[]" : root.optJSONArray("blocked").toString())
                    .putString("windows", root.optJSONArray("windows") == null
                            ? "[]" : root.optJSONArray("windows").toString())
                    .putString("subjects", root.optJSONArray("subjects") == null
                            ? "[]" : root.optJSONArray("subjects").toString())
                    .putString("chalStart", root.optString("chalStart", ""))
                    .remove("active")
                    .remove("pendingReview")
                    .remove("lastEscapeAt")
                    .apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
