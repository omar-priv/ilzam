package com.ilzam.study;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;

/**
 * كل المنبهات من مكان واحد:
 * — تذكير يومي
 * — نهاية الجلسة (عشان الجلسة ما تضيع لو النظام قتل التطبيق)
 * + فحص صلاحية المنبهات الدقيقة (أندرويد ١٢+).
 */
public final class Alarms {

    private static final int REQ_REMINDER = 7;
    private static final int REQ_END = 8;

    private Alarms() {
    }

    public static boolean exactAllowed(Context c) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return false;
            if (Build.VERSION.SDK_INT >= 31) return am.canScheduleExactAlarms();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static void openExactSettings(Context c) {
        if (Build.VERSION.SDK_INT < 31) return;
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
            i.setData(android.net.Uri.parse("package:" + c.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Exception ignored) {
        }
    }

    private static PendingIntent reminderPi(Context c) {
        Intent i = new Intent(c, AlarmReceiver.class);
        i.setAction("com.ilzam.study.REMIND");
        return PendingIntent.getBroadcast(c, REQ_REMINDER, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent endPi(Context c) {
        Intent i = new Intent(c, SessionEndReceiver.class);
        i.setAction("com.ilzam.study.SESSION_END");
        return PendingIntent.getBroadcast(c, REQ_END, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void set(AlarmManager am, long at, PendingIntent pi) {
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (Exception e) {
            try {
                am.set(AlarmManager.RTC_WAKEUP, at, pi);
            } catch (Exception ignored) {
            }
        }
    }

    // ---------------------------------------------------------------- reminder

    public static void scheduleReminder(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        Store s = Store.get(c);
        PendingIntent pi = reminderPi(c);
        if (!s.reminder()) {
            am.cancel(pi);
            return;
        }

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, s.remHour());
        cal.set(Calendar.MINUTE, s.remMin());
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1);
        set(am, cal.getTimeInMillis(), pi);
    }

    // ------------------------------------------------------------- session end

    /** منبّه نهاية الجلسة — يشتغل حتى لو التطبيق مقتول. */
    public static void scheduleSessionEnd(Context c, long endAt) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        if (endAt <= System.currentTimeMillis() + 1000L) return;
        set(am, endAt, endPi(c));
    }

    public static void cancelSessionEnd(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        try {
            am.cancel(endPi(c));
        } catch (Exception ignored) {
        }
    }

    /** بعد إعادة التشغيل: التذكير + إعادة جدولة نهاية الجلسة الحيّة إن وجدت. */
    public static void rescheduleAll(Context c) {
        scheduleReminder(c);
        Store.Active a = Store.get(c).active();
        if (a != null && a.endAt > System.currentTimeMillis()) scheduleSessionEnd(c, a.endAt);
    }
}
