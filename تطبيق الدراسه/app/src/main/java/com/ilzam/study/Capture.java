package com.ilzam.study;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.provider.MediaStore;

/** التقاط صورة الإثبات عبر تطبيق كاميرا النظام (بدون صلاحيات كاميرا دائمة). */
public final class Capture {

    private Capture() {
    }

    /**
     * يبني intent التصوير ويكتب ملف الهدف، ويسجّل اسم تطبيق الكاميرا
     * حتى ما ينحسب خروج من الجلسة أثناء التصوير.
     */
    public static Intent intent(Activity a, String fileName) {
        Uri target = ShotProvider.uriFor(a, fileName);
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        i.putExtra(MediaStore.EXTRA_OUTPUT, target);
        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri("shot", target));
        try {
            ResolveInfo ri = a.getPackageManager().resolveActivity(i, 0);
            if (ri != null && ri.activityInfo != null) {
                Store.get(a).setCamera(ri.activityInfo.packageName);
            }
        } catch (Exception ignored) {
        }
        return i;
    }

    public static boolean saved(Activity a, String name) {
        java.io.File f = Photos.file(a, name);
        return f.exists() && f.length() > 512L;
    }
}
