package com.ilzam.study;

import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

/** خدمة أمامية تُبقي الجلسة حيّة وإشعارها يعرض الوقت الباقي. */
public class SessionService extends Service {

    public static final String EXTRA_END = "end_at";

    private final Handler h = new Handler(Looper.getMainLooper());
    private long endAt = 0L;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            long left = Math.max(0L, endAt - System.currentTimeMillis());
            Notify.show(SessionService.this, 12, Notify.build(SessionService.this,
                    Notify.CH_RUN, "جلسة دراسة جارية", "باقي " + Ui.clock(left), true));
            if (left <= 0L) {
                stopSelf();
                return;
            }
            h.postDelayed(this, 5000L);
        }
    };

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notify.channels(this);
        if (intent != null && intent.hasExtra(EXTRA_END)) {
            endAt = intent.getLongExtra(EXTRA_END, System.currentTimeMillis());
        }
        if (endAt <= 0L) endAt = System.currentTimeMillis() + 60000L;

        try {
            startForeground(12, Notify.build(this, Notify.CH_RUN,
                    "جلسة دراسة جارية", "باقي " + Ui.clock(endAt - System.currentTimeMillis()), true));
        } catch (Exception ignored) {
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
