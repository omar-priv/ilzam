package com.ilzam.study;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** إشعارات + قنوات. */
public final class Notify {

    public static final String CH_REM = "reminder";
    public static final String CH_RUN = "session";

    private Notify() {
    }

    public static void channels(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel a = new NotificationChannel(CH_REM,
                    "تذكير الدراسة", NotificationManager.IMPORTANCE_HIGH);
            NotificationChannel b = new NotificationChannel(CH_RUN,
                    "الجلسة", NotificationManager.IMPORTANCE_LOW);
            b.setShowBadge(false);
            nm.createNotificationChannel(a);
            nm.createNotificationChannel(b);
        }
    }

    public static Notification build(Context c, String ch, String title, String text, boolean ongoing) {
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            b = new Notification.Builder(c, ch);
        } else {
            b = new Notification.Builder(c);
        }
        b.setSmallIcon(R.drawable.ic_stat);
        b.setContentTitle(title);
        b.setContentText(text);
        b.setOngoing(ongoing);
        b.setAutoCancel(!ongoing);
        b.setShowWhen(false);
        b.setOnlyAlertOnce(ongoing);

        Intent i = new Intent(c, HomeActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 3, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        b.setContentIntent(pi);
        return b.build();
    }

    public static void show(Context c, int id, Notification n) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        try {
            nm.notify(id, n);
        } catch (Exception ignored) {
        }
    }
}
