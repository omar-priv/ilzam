package com.ilzam.study;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;

/** صور الإثبات: ملفات داخل مجلد التطبيق الخاص، بدون أي صلاحية تخزين. */
public final class Photos {

    private Photos() {
    }

    public static File dir(Context c) {
        File d = new File(c.getFilesDir(), "proofs");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static File file(Context c, String name) {
        return new File(dir(c), name);
    }

    public static String newName() {
        return "s_" + System.currentTimeMillis() + ".jpg";
    }

    /** تحميل مصغّر آمن للذاكرة. */
    public static Bitmap load(Context c, String name, int maxPx) {
        if (name == null || name.isEmpty()) return null;
        File f = file(c, name);
        if (!f.exists() || f.length() == 0L) return null;
        BitmapFactory.Options probe = new BitmapFactory.Options();
        probe.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), probe);
        int sample = 1;
        int w = Math.max(1, probe.outWidth);
        while (w / sample > maxPx * 2) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        try {
            return BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
        } catch (Exception e) {
            return null;
        }
    }
}
