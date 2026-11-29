package com.ilzam.study;

import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

/**
 * خدمة أمامية للجلسة: الإشعار المستمر يعرض الوقت الباقي حتى لو خرجت من واجهة التطبيق،
 * والعدّ محسوب على ساعة تشغيل الجهاز لا ساعة الساعة اليدوية.
 */
public class SessionService extends Service {

    public static final String EXTRA_END = "end_at";

    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean done = false;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            Store s = Store.get(SessionService.this);
            if (s.active() == null) {
                stopSelf();
                return;
            }
            long left = s.sessionLeft();
            Notify.show(SessionService.this, 12, Notify.build(SessionService.this,
                    Notify.CH_RUN, "جلسة دراسة جارية",
                    s.isPaused() ? "موقوف — ارجع للدراسة"
                            : left > 0 ? "باقي " + Ui.clock(left)
                            : "خلصت — افتح إلزام للتقييم", true));
            if (left <= 0L) {
                if (!done) {
                    done = true;
                    Store.Rec r = s.finishActive();
                    if (r != null) {
                        Notify.show(SessionService.this, 13, Notify.build(SessionService.this,
                                Notify.CH_REM, "خلصت الجلسة",
                                Ui.span(r.doneMin) + " انحسبت لك — افتح إلزام وقيّم", false));
                    }
                }
                stopSelf();
                return;
            }
            h.postDelayed(this, 5000L);
        }
    };

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notify.channels(this);
        done = false;
        try {
            startForeground(12, Notify.build(this, Notify.CH_RUN,
                    "جلسة دراسة جارية", "باقي " + Ui.clock(Store.get(this).sessionLeft()), true));
        } catch (Exception e) {
            // أندرويد ١٢+ بيمنع بدء خدمة أمامية من الخلفية: ما منكسر، منسكّر بهدوء
            // والجلسة بتضل محفوظة والوقت بينحسب من ساعة التشغيل.
            stopSelf();
            return START_NOT_STICKY;
        }
        h.removeCallbacks(tick);
        h.post(tick);
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        h.removeCallbacks(tick);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
