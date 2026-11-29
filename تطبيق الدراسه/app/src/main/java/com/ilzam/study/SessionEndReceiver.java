package com.ilzam.study;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * ينحط منبّه وقت نهاية الجلسة. إذا وصل هون، يعني الجلسة خلصت — نسجّلها مكتملة
 * حتى لو التطبيق كان مقفول أو النظام قتل العملية.
 *
 * ملاحظة مقصودة: ما منفتح ولا Activity من هون. أندرويد ١٠+ بيمنع إطلاق الواجهات من الخلفية،
 * فالحل الصح هو إشعار — والمستخدم لمّا يضغطه بتفتح الرئيسية وبتطلع أسئلة «لا تكذب على نفسك»
 * (عبر pendingReview).
 */
public class SessionEndReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent intent) {
        Notify.channels(c);

        Store s = Store.get(c);
        if (s.active() == null) return;

        Store.Rec r = s.recoverIfExpired();
        if (r == null) return;

        Dnd.disable(c);

        try {
            c.stopService(new Intent(c, SessionService.class));
        } catch (Exception ignored) {
        }
        Alarms.cancelSessionEnd(c);

        String title = "خلصت الجلسة";
        String body = Ui.span(r.doneMin) + " انحسبت لك"
                + (r.subject == null || r.subject.isEmpty() ? "" : " · " + r.subject)
                + " — إضغط للتقييم";
        Notify.show(c, 13, Notify.build(c, Notify.CH_REM, title, body, false));
    }
}
