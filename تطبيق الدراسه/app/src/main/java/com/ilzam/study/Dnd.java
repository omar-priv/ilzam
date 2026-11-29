package com.ilzam.study;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;

/**
 * عدم الإزعاج أثناء الجلسة — اختياري، بصلاحية يمنحها المستخدم، ويرجع الإعداد الأصلي.
 *
 * توافق الإصدارات (موثّق من مطوّري أندرويد):
 * — targetSdk < 35: setInterruptionFilter بيغيّر الفلتر العام فعليًا، فمنحفظ الفلتر القديم وبرجّعه.
 * — targetSdk ≥ 35 (أندرويد ١٥+): setInterruptionFilter ما بيغيّر الحالة العامة، بيعمل/يفعّل
 *   AutomaticZenRule ضمني تابع للتطبيق، وإرجاع ALL بيعطّله. لهيك ما منحاول "نرجّع" فلتر المستخدم
 *   لأننا أصلًا ما لمسته — منكتفي بـ ALL.
 * — إذا الجهاز أصلًا بوضع عدم إزعاج، ما منلمسه ("ما غيّرنا شي" = -2).
 *
 * Crash / Force Stop: الفلتر المحفوظ بالـ prefs، و restoreIfStale() بتتنادى من الرئيسية والمنبهات
 * وبعد نهاية الجلسة، فما بيضل التطبيق ماسك عدم الإزعاج للأبد.
 */
public final class Dnd {

    /** -1 = ما في شي محفوظ، -2 = الجهاز كان أصلًا DND وما غيّرناه، >0 = فلتر للإرجاع. */
    public static final int NONE = -1;
    public static final int UNTOUCHED = -2;

    private Dnd() {
    }

    public static boolean hasAccess(Context c) {
        try {
            NotificationManager nm =
                    (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            return nm != null && nm.isNotificationPolicyAccessGranted();
        } catch (Exception e) {
            return false;
        }
    }

    public static void openSettings(Context c) {
        try {
            Intent i = new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Exception ignored) {
        }
    }

    /** هل نحن على مسار AutomaticZenRule الضمني (targetSdk 35+ على أندرويد 15+)؟ */
    private static boolean implicitRuleMode(Context c) {
        try {
            return Build.VERSION.SDK_INT >= 35
                    && c.getApplicationInfo().targetSdkVersion >= 35;
        } catch (Exception e) {
            return false;
        }
    }

    /** بيدخل وضع الأولويات (أو بيسجّل إنه الجهاز أصلًا بوضع DND). */
    public static void enable(Context c) {
        if (!hasAccess(c)) return;
        Store s = Store.get(c);
        if (s.dndPrev() != NONE) return; // شغّال أو مسجّل

        try {
            NotificationManager nm =
                    (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            if (implicitRuleMode(c)) {
                // بيعمل/يفعّل rule ضمني تابع لنا — ما منلمس فلتر المستخدم
                s.setDndPrev(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
                return;
            }

            int cur = nm.getCurrentInterruptionFilter();
            if (cur == NotificationManager.INTERRUPTION_FILTER_PRIORITY
                    || cur == NotificationManager.INTERRUPTION_FILTER_ALARMS
                    || cur == NotificationManager.INTERRUPTION_FILTER_NONE) {
                // الجهاز أصلًا مقفول: ما منلمس إعداد المستخدم
                s.setDndPrev(UNTOUCHED);
                return;
            }

            s.setDndPrev(cur == NotificationManager.INTERRUPTION_FILTER_UNKNOWN
                    ? NotificationManager.INTERRUPTION_FILTER_ALL : cur);
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
        } catch (Exception ignored) {
            s.setDndPrev(NONE);
        }
    }

    /** بيرجّع الحالة: الفلتر القديم (legacy) أو يعطّل الـ rule الضمني (35+). */
    public static void disable(Context c) {
        Store s = Store.get(c);
        int prev = s.dndPrev();
        if (prev == NONE) return;
        s.setDndPrev(NONE);

        if (prev == UNTOUCHED) return; // ما غيّرنا شي أصلًا
        if (!hasAccess(c)) return;

        try {
            NotificationManager nm =
                    (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            if (implicitRuleMode(c)) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
                return;
            }

            nm.setInterruptionFilter(prev <= 0
                    ? NotificationManager.INTERRUPTION_FILTER_ALL : prev);
        } catch (Exception ignored) {
        }
    }

    /**
     * تنظيف بعد Crash / Force Stop: إذا في فلتر محفوظ وما في جلسة حيّة، رجّعه.
     * تُستدعى من الرئيسية، منبّه التذكير، نهاية الجلسة، وإعادة التشغيل.
     */
    public static void restoreIfStale(Context c) {
        Store s = Store.get(c);
        if (s.dndPrev() == NONE) return;
        Store.Active a = s.active();
        boolean running = a != null && s.sessionLeft() > 0L;
        if (running) return;
        disable(c);
    }
}
