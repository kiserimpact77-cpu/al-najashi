package com.kaiser.cody;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Builds the whole site as one downloadable file: every page, every data file, every photo and the
 * static menu page, with the data regenerated from what the app has right now, so the bundle and
 * the live site say the same thing. Unzip it anywhere and the site works.
 */
public class SiteBundle {

    /** Written by the app from the current data, never copied from the host. */
    static final String[] REGENERATED = {
            "data/site.json", "data/menu.json", "data/offers.json", "data/feasts.json", "data/index.json", "menu.html"
    };

    public static class Item {
        public final String path;
        public final long size;
        public Item(String path, long size) { this.path = path; this.size = size; }
    }

    public static class Result {
        public File file;
        public int files;
        public long bytes;
        public List<String> paths = new ArrayList<>();
    }

    static boolean isRegenerated(String path) {
        for (String r : REGENERATED) if (r.equals(path)) return true;
        return false;
    }

    /** What the bundle will hold and how big it is, before anything is downloaded. */
    public static List<Item> plan(String key, JSONObject site, JSONObject menu, JSONObject offers, JSONObject feasts, String stamp) throws Api.Fail {
        List<Item> out = new ArrayList<>();
        JSONArray files = Api.list(key);
        for (int i = 0; i < files.length(); i++) {
            JSONObject f = files.optJSONObject(i);
            if (f == null || f.optBoolean("is_directory", false)) continue;
            String path = f.optString("path", "");
            if (path.isEmpty() || isRegenerated(path)) continue;
            out.add(new Item(path, f.optLong("size", 0)));
        }
        out.add(new Item("data/site.json", bytes(site, stamp).length));
        out.add(new Item("data/menu.json", bytes(menu, stamp).length));
        out.add(new Item("data/offers.json", bytes(offers, stamp).length));
        out.add(new Item("data/feasts.json", bytes(feasts, stamp).length));
        out.add(new Item("data/index.json", index(stamp).length));
        out.add(new Item("menu.html", html(site, menu, offers, feasts).length));
        out.add(new Item("اقرأني.txt", readme().getBytes(StandardCharsets.UTF_8).length));
        return out;
    }

    /** Downloads the site's own files and adds the data the app has now. */
    public static Result build(String key, JSONObject site, JSONObject menu, JSONObject offers, JSONObject feasts,
                               File outDir, String stamp) throws Api.Fail, IOException {
        List<Item> plan = plan(key, site, menu, offers, feasts, stamp);
        outDir.mkdirs();
        File file = new File(outDir, "najashi-site-" + stamp + ".zip");
        ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file));
        Result r = new Result();
        r.file = file;
        try {
            for (Item item : plan) {
                byte[] data;
                if (item.path.equals("data/site.json")) data = bytes(site, stamp);
                else if (item.path.equals("data/menu.json")) data = bytes(menu, stamp);
                else if (item.path.equals("data/offers.json")) data = bytes(offers, stamp);
                else if (item.path.equals("data/feasts.json")) data = bytes(feasts, stamp);
                else if (item.path.equals("data/index.json")) data = index(stamp);
                else if (item.path.equals("menu.html")) data = html(site, menu, offers, feasts);
                else if (item.path.equals("اقرأني.txt")) data = readme().getBytes(StandardCharsets.UTF_8);
                else data = Api.downloadBytes(item.path, key);
                zip.putNextEntry(new ZipEntry(item.path));
                zip.write(data);
                zip.closeEntry();
                r.paths.add(item.path);
                r.bytes += data.length;
                r.files++;
            }
        } finally {
            zip.close();
        }
        return r;
    }

    static byte[] bytes(JSONObject o, String stamp) {
        JSONObject copy = Model.parse(o.toString());
        if (copy == null) copy = o;
        try {
            copy.put("version", stamp);
            copy.put("updated_at", Model.isoNow());
        } catch (Exception ignored) { }
        String text;
        try { text = copy.toString(2); } catch (Exception e) { text = copy.toString(); }
        return (text + "\n").getBytes(StandardCharsets.UTF_8);
    }

    static byte[] index(String stamp) {
        JSONObject o = new JSONObject();
        try {
            o.put("version", stamp);
            o.put("updated_at", Model.isoNow());
            o.put("site", stamp);
            o.put("menu", stamp);
            o.put("offers", stamp);
        } catch (Exception ignored) { }
        String text;
        try { text = o.toString(2); } catch (Exception e) { text = o.toString(); }
        return (text + "\n").getBytes(StandardCharsets.UTF_8);
    }

    static byte[] html(JSONObject site, JSONObject menu, JSONObject offers, JSONObject feasts) {
        return SiteHtml.build(site, menu, offers, feasts).getBytes(StandardCharsets.UTF_8);
    }

    static String readme() {
        return "موقع مطعم النجاشي — نسخة كاملة\n\n"
                + "الملفات دي هي الموقع نفسه: index.html الصفحة الرئيسية، css و js و assets ملفات التصميم والصور، "
                + "data ملفات البيانات، وmenu.html صفحة المنيو الثابتة اللي بتشتغل من غير جافاسكريبت.\n\n"
                + "إزاي تستخدمها:\n"
                + "1. فك الضغط في مجلد على الكمبيوتر.\n"
                + "2. ارفع محتويات المجلد زي ما هي على أي استضافة (Neocities، Netlify، GitHub Pages، أو أي سيرفر عندك)، "
                + "index.html لازم يبقى في الجذر.\n"
                + "3. الموقع بيشتغل على طول، من غير قواعد بيانات ومن غير أي إعداد.\n\n"
                + "لو حد تاني هيمسك الموقع، ابعتهوله الملف ده زي ما هو: فيه كل حاجة محتاجها.\n"
                + "التعديل بعد كده من تطبيق تحكم النجاشي على الموبايل.\n";
    }
}
