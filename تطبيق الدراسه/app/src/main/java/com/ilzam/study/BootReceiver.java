package com.ilzam.study;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * إعادة جدولة بعد إعادة التشغيل، أو بعد تحديث التطبيق، أو بعد ما يمنح المستخدم
 * صلاحية المنبهات الدقيقة (أندرويد ١٢+) — لأنه الصلاحية وقتها بتلغي المنبهات القديمة.
 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent intent) {
        if (intent == null) return;
        String a = intent.getAction();
        if (a == null) return;

        if (Intent.ACTION_BOOT_COMPLETED.equals(a)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)
                || "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED".equals(a)) {
            Notify.channels(c);
            Alarms.rescheduleAll(c);
            Dnd.restoreIfStale(c);
        }
    }
}
