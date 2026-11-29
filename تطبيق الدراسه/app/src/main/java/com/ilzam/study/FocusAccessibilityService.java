package com.ilzam.study;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;

/**
 * يقرأ اسم التطبيق اللي فتحته؛ إذا القفل شغّال والتطبيق ضمن المحجوب،
 * يفتح شاشة القفل فوقه فورًا.
 */
public class FocusAccessibilityService extends AccessibilityService {

    private String lastPkg = "";
    private long lastLaunch = 0L;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return;
        }
        CharSequence cs = event.getPackageName();
        if (cs == null) return;
        String pkg = cs.toString();
        if (pkg.isEmpty() || pkg.equals(getPackageName())) return;

        Store s = Store.get(this);
        if (!s.isLocked()) return;
        if (s.lockLeft() < 4000L) return;
        if (!s.isBlocked(pkg)) return;

        long now = System.currentTimeMillis();
        if (pkg.equals(lastPkg) && now - lastLaunch < 2500L) return;
        lastPkg = pkg;
        lastLaunch = now;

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
