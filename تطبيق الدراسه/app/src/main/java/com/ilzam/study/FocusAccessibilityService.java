package com.ilzam.study;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;

/**
 * قلب الحماية:
 * ١) لمّا تفتح تطبيق محجوب → الوقت يوقف فورًا + شاشة قفل.
 * ٢) ولمّا تطلع من شاشة الدراسة لتطبيق تاني أثناء الجلسة → الخروج ينحسب فورًا.
 *
 * المسار الساخن مخفّف: كاش للتطبيقات المحجوبة والنوافذ (Store)، وتشخيص mكتوم ١.٥ ثانية،
 * وبدون قراءة prefs ولا JSON على كل حدث — لأن هالشي كان يبطّئ ظهور شاشة القفل.
 */
public class FocusAccessibilityService extends AccessibilityService {

    private static final String[] IGNORE = {
            "com.android.systemui",
            "android",
            "com.android.settings",
            "com.google.android.packageinstaller",
            "com.android.packageinstaller"
    };

    private static final long ESCAPE_THROTTLE_MS = 15000L;

    private String lastPkg = "";
    private long lastLaunch = 0L;
    private long lastBlockAt = 0L;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        int type = event.getEventType();
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && type != AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            return;
        }

        CharSequence cs = event.getPackageName();
        if (cs == null) return;
        String pkg = cs.toString();
        if (pkg.isEmpty() || pkg.equals(getPackageName())) return;

        Store s = Store.get(this);
        s.setLastForeground(pkg);

        for (String ig : IGNORE) {
            if (ig.equals(pkg)) return;
        }
        if (s.isCamera(pkg)) return;

        Store.Active a = s.active();
        boolean running = a != null && s.sessionLeft() > 0L;

        // ١) أي فتح لتطبيق محجوب أثناء الجلسة = خروج مسجّل (المحاسبة ما بتوقف)
        if (running) {
            s.recordEscape("فتح " + appName(pkg) + " أثناء الجلسة", ESCAPE_THROTTLE_MS);
        }

        // ٢) تطبيق محجوب + قفل شغّال → أوقف الوقت فورًا + شاشة قفل
        boolean locked = s.isLocked();
        boolean blocked = s.isBlocked(pkg);

        if (locked && blocked && s.lockLeft() >= 3000L) {
            // الإيقاف أولًا: حتى لو فتح الشاشة تأخّر، الوقت ما بيناكل
            s.pauseSession();

            long now = System.currentTimeMillis();
            boolean sameQuick = pkg.equals(lastPkg) && now - lastLaunch < 1800L;
            if (!sameQuick && now - lastBlockAt > 800L) {
                lastPkg = pkg;
                lastLaunch = now;
                lastBlockAt = now;
                s.countBlock();

                Intent i = new Intent(this, LockActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                        | Intent.FLAG_ACTIVITY_NO_ANIMATION);
                i.putExtra(LockActivity.EXTRA_BLOCKED, pkg);
                try {
                    startActivity(i);
                } catch (Exception ignored) {
                }
            }
        }
    }

    private String appName(String pkg) {
        try {
            android.content.pm.ApplicationInfo ai =
                    getPackageManager().getApplicationInfo(pkg, 0);
            CharSequence l = getPackageManager().getApplicationLabel(ai);
            return l == null ? pkg : l.toString();
        } catch (Exception e) {
            return pkg;
        }
    }

    @Override
    public void onInterrupt() {
    }

    /** هل الخدمة مفعّلة من إعدادات إمكانية الوصول؟ */
    public static boolean enabled(Context c) {
        try {
            String list = Settings.Secure.getString(c.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (list == null) return false;
            String me = c.getPackageName() + "/" + FocusAccessibilityService.class.getName();
            String shortMe = c.getPackageName() + "/.FocusAccessibilityService";
            String lower = list.toLowerCase();
            return lower.contains(me.toLowerCase()) || lower.contains(shortMe.toLowerCase());
        } catch (Exception e) {
            return false;
        }
    }

    public static void openSettings(Context c) {
        try {
            Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Exception ignored) {
        }
    }
}
