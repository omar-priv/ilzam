package com.ilzam.study;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent intent) {
        Notify.channels(c);
        Store s = Store.get(c);

        // تنظيف: إذا التطبيق انقتل وهو ماسك عدم الإزعاج، رجّعه
        Dnd.restoreIfStale(c);

        // لو في جلسة حيّة، التذكير بيذكرك فيها بدل ما يزعجك
        Store.Active a = s.active();
        if (a != null && a.endAt > System.currentTimeMillis()) {
            Notify.show(c, 11, Notify.build(c, Notify.CH_REM, "جلسة جارية",
                    "باقي " + Ui.clock(a.endAt - System.currentTimeMillis()), false));
            Alarms.scheduleReminder(c);
            return;
        }

        int done = s.minutesToday();
        int left = Math.max(0, s.goal() - done);
        String body = left == 0
                ? "هدف اليوم مكتمل. جلسة قصيرة زيادة بتكبّر السلسلة."
                : "باقي " + left + " دقيقة على هدف اليوم. صوّر مكتبك وابدأ.";

        Notify.show(c, 11, Notify.build(c, Notify.CH_REM, "وقت الدراسة", body, false));
        Alarms.scheduleReminder(c);
    }
}
