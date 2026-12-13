package com.kaiser.cody;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * The phone's own copy of everything: the data files, the static page and every photo ever saved.
 * Written after each successful publish, so the catalogue is never only on the host.
 */
public class Store {

    static final String PREFS = "najashi";
    private final Context ctx;

    public Store(Context c) { ctx = c; }

    SharedPreferences prefs() { return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    public String key() { return prefs().getString("key", ""); }
    public void setKey(String k) { prefs().edit().putString("key", k == null ? "" : k.trim()).apply(); }

    File stateDir() { File d = new File(ctx.getFilesDir(), "state"); d.mkdirs(); return d; }
    File photosDir() { File d = new File(stateDir(), "photos"); d.mkdirs(); return d; }
    File exportsDir() { File d = new File(ctx.getFilesDir(), "exports"); d.mkdirs(); return d; }

    /** Writes the four data files plus the static page. Called only after a successful publish. */
    public void saveState(String site, String menu, String offers, String feasts, String index, String html) {
        write("site.json", site);
        write("menu.json", menu);
        write("offers.json", offers);
        write("feasts.json", feasts);
        write("index.json", index);
        write("menu.html", html);
    }

    void write(String name, String text) {
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(new File(stateDir(), name));
            out.write(text.getBytes("UTF-8"));
        } catch (Exception ignored) {
        } finally { close(out); }
    }

    public String read(String name) {
        File f = new File(stateDir(), name);
        if (!f.exists()) return null;
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return new String(b.toByteArray(), "UTF-8");
        } catch (Exception e) {
            return null;
        } finally { close(in); }
    }

    public File savePhoto(String name, byte[] data) {
        File f = new File(photosDir(), name);
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(f);
            out.write(data);
        } catch (Exception e) {
            return null;
        } finally { close(out); }
        return f;
    }

    public File photo(String name) {
        File f = new File(photosDir(), name);
        return f.exists() ? f : null;
    }

    /** One file holding the whole catalogue, the data files, the static page and every photo. */
    public File export() throws IOException {
        String name = "najashi-backup-" + Model.stamp() + ".zip";
        File out = new File(exportsDir(), name);
        ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(out));
        try {
            String[] files = {"site.json", "menu.json", "offers.json", "index.json", "menu.html"};
            for (String f : files) addFile(zip, new File(stateDir(), f), f);
            File[] photos = photosDir().listFiles();
            if (photos != null) for (File p : photos) addFile(zip, p, "photos/" + p.getName());
            zip.putNextEntry(new ZipEntry("اقرأني.txt"));
            zip.write(readme().getBytes("UTF-8"));
            zip.closeEntry();
        } finally {
            zip.close();
        }
        return out;
    }

    void addFile(ZipOutputStream zip, File f, String entry) throws IOException {
        if (f == null || !f.exists()) return;
        zip.putNextEntry(new ZipEntry(entry));
        FileInputStream in = new FileInputStream(f);
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) zip.write(buf, 0, n);
        } finally { in.close(); }
        zip.closeEntry();
    }

    String readme() {
        return "نسخة كاملة من بيانات موقع مطعم النجاشي\n\n"
                + "site.json    : بيانات المطعم (الاسم، العنوان، الأرقام، القاعات)\n"
                + "menu.json    : المنيو كامل (الأقسام والأصناف والأسعار)\n"
                + "offers.json  : العروض\n"
                + "index.json   : نسخة الملفات اللي الموقع بيقراها الأول\n"
                + "menu.html    : صفحة المنيو الثابتة (بتشتغل من غير جافاسكريبت)\n"
                + "photos/      : كل الصور اللي اترفعت\n\n"
                + "كل حاجة هنا ملفات عادية. أي استضافة تانية بتاخد نفس المجلدات زي ما هي، "
                + "والتطبيق يقدر يرفعها من جديد.\n";
    }

    static void close(Object c) {
        try { if (c instanceof OutputStream) ((OutputStream) c).close(); } catch (Exception ignored) { }
        try { if (c instanceof InputStream) ((InputStream) c).close(); } catch (Exception ignored) { }
    }
}
