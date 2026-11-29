package com.ilzam.study;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent intent) {
        Notify.channels(c);
        Store s = Store.get(c);
        int done = s.minutesToday();
        int left = Math.max(0, s.goal() - done);

        String body;
        if (left == 0) {
            body = "هدف اليوم مكتمل. خلّي السلسلة تكبر: جلسة قصيرة زيادة.";
        } else {
            body = "باقي " + left + " دقيقة على هدف اليوم. صوّر مكتبك وابدأ.";
        }

        Notify.show(c, 11, Notify.build(c, Notify.CH_REM, "وقت الدراسة", body, false));
        Alarms.schedule(c);
    }
}
