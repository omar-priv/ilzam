package com.ilzam.study;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** نسخة احتياطية: كل البيانات + الصور داخل ملف zip واحد، بدون أي سيرفر. */
public final class Backup {

    private Backup() {
    }

    public static File dir(Context c) {
        File d = new File(c.getFilesDir(), "backup");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static File export(Context c) {
        String stamp = new SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(new Date());
        File target = new File(dir(c), "ilzam-" + stamp + ".zip");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(target))) {
            zos.putNextEntry(new ZipEntry("data.json"));
            byte[] data = Store.get(c).dumpJson().getBytes("UTF-8");
            zos.write(data);
            zos.closeEntry();

            File[] photos = Photos.dir(c).listFiles();
            if (photos != null) {
                for (File p : photos) {
                    if (!p.isFile() || p.length() == 0L) continue;
                    zos.putNextEntry(new ZipEntry("proofs/" + p.getName()));
                    try (FileInputStream in = new FileInputStream(p)) {
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = in.read(buf)) > 0) zos.write(buf, 0, n);
                    }
                    zos.closeEntry();
                }
            }
            return target;
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean restore(Context c, Uri uri) {
        boolean ok = false;
        try (InputStream raw = c.getContentResolver().openInputStream(uri)) {
            if (raw == null) return false;
            try (ZipInputStream zis = new ZipInputStream(raw)) {
                ZipEntry e;
                while ((e = zis.getNextEntry()) != null) {
                    String name = e.getName();
                    if (name == null || e.isDirectory()) continue;
                    if ("data.json".equals(name)) {
                        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = zis.read(buf)) > 0) bos.write(buf, 0, n);
                        ok = Store.get(c).restoreJson(new String(bos.toByteArray(), "UTF-8"));
                    } else if (name.startsWith("proofs/")) {
                        String base = name.substring("proofs/".length());
                        // نفس أسماء الملفات اللي بسجلات الجلسات (rec.photo / rec.photoEnd)
                        if (base.isEmpty() || base.contains("/") || base.contains("\\")
                                || base.contains("..")) continue;
                        File out = new File(Photos.dir(c), base);
                        try (FileOutputStream fos = new FileOutputStream(out)) {
                            byte[] buf = new byte[8192];
                            int n;
                            while ((n = zis.read(buf)) > 0) fos.write(buf, 0, n);
                        }
                    }
                    zis.closeEntry();
                }
            }
        } catch (Exception ignored) {
        }
        return ok;
    }

    /** مشاركة ملف النسخة الاحتياطية مع أي تطبيق (درايف، تيليجرام، ملفات…). */
    public static void share(Context c, File file) {
        if (file == null || !file.exists()) return;
        Uri u = ShotProvider.backupUri(c, file.getName());
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("application/zip");
        i.putExtra(Intent.EXTRA_STREAM, u);
        i.setClipData(ClipData.newRawUri("backup", u));
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            c.startActivity(Intent.createChooser(i, "احفظ النسخة الاحتياطية")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) {
        }
    }

    public static String latest(Context c) {
        File[] files = dir(c).listFiles();
        if (files == null || files.length == 0) return "";
        File best = null;
        for (File f : files) {
            if (best == null || f.lastModified() > best.lastModified()) best = f;
        }
        if (best == null) return "";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(best.lastModified()));
    }
}
