package com.kaiser.cody;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The data contract with the site, in one place.
 * site.json / menu.json / offers.json / index.json are exactly what the site reads.
 */
public class Model {

    public static JSONObject site = emptySite();
    public static JSONObject menu = emptyMenu();
    public static JSONObject offers = emptyOffers();
    public static JSONObject feasts = emptyFeasts();
    public static boolean loadedFromSite = false;

    /* ---------- shapes ---------- */

    public static JSONObject emptySite() {
        JSONObject brand = new JSONObject();
        try {
            brand.put("name", "مطعم النجاشي");
            brand.put("tagline", "مشويات وأكل شرقي");
            brand.put("slogan", "النجاشي … دايماً على ذوقك");
            brand.put("address", "مركز ديرمواس، قرية دلجا، بجوار البريد");
            brand.put("orderWhatsapp", "01024759375");
            brand.put("countryCode", "20");
            brand.put("currency", "ج.م");
            brand.put("orderGreeting", "أهلاً مطعم النجاشي، عايز أطلب");
            brand.put("bookingGreeting", "أهلاً، عايز أحجز مناسبة في مطعم النجاشي");
            JSONArray contacts = new JSONArray();
            contacts.put(contact("واتساب", "01025853140"));
            contacts.put(contact("اتصال", "01131051213"));
            brand.put("contacts", contacts);
            JSONObject o = new JSONObject();
            o.put("version", stamp());
            o.put("updated_at", isoNow());
            o.put("brand", brand);
            o.put("halls", defaultHalls());
            return o;
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    static JSONObject contact(String label, String number) {
        JSONObject c = new JSONObject();
        try { c.put("label", label); c.put("number", number); } catch (Exception ignored) { }
        return c;
    }

    static JSONArray defaultHalls() {
        JSONArray a = new JSONArray();
        try {
            a.put(hall("families", "دور خاص للعائلات", "قسم هادي بعيد عن الزحمة، جلسات مريحة للعيلة والأطفال.", "family"));
            a.put(hall("youth", "دور للشباب", "دور مفتوح للشباب، لمّة وسهرة على مشاوي النجاشي.", "youth"));
            a.put(hall("events", "حجز خاص للمناسبات", "أفراح وسبوع وعزومات شغل — نجهّز المكان والصواني على مقاس مناسبتك.", "events"));
        } catch (Exception ignored) { }
        return a;
    }

    static JSONObject hall(String id, String title, String desc, String icon) {
        JSONObject h = new JSONObject();
        try { h.put("id", id); h.put("title", title); h.put("desc", desc); h.put("icon", icon); } catch (Exception ignored) { }
        return h;
    }

    public static JSONObject emptyMenu() {
        JSONObject o = new JSONObject();
        try { o.put("version", stamp()); o.put("updated_at", isoNow()); o.put("categories", new JSONArray()); } catch (Exception ignored) { }
        return o;
    }

    public static JSONObject emptyFeasts() {
        JSONObject o = new JSONObject();
        try { o.put("version", stamp()); o.put("updated_at", isoNow()); o.put("platters", new JSONArray()); } catch (Exception ignored) { }
        return o;
    }

    public static JSONObject emptyOffers() {
        JSONObject o = new JSONObject();
        try { o.put("version", stamp()); o.put("updated_at", isoNow()); o.put("offers", new JSONArray()); } catch (Exception ignored) { }
        return o;
    }

    /* ---------- loading ---------- */

    public static void load(String siteJson, String menuJson, String offersJson) {
        load(siteJson, menuJson, offersJson, null);
    }

    public static void load(String siteJson, String menuJson, String offersJson, String feastsJson) {
        JSONObject s = parse(siteJson), m = parse(menuJson), o = parse(offersJson), f = parse(feastsJson);
        if (s != null && s.optJSONObject("brand") != null) site = s;
        if (m != null && m.optJSONArray("categories") != null) menu = m;
        if (o != null && o.optJSONArray("offers") != null) offers = o;
        if (f != null && f.optJSONArray("platters") != null) feasts = f;
    }

    public static JSONObject parse(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        try { return new JSONObject(text); } catch (Exception e) { return null; }
    }

    /* ---------- serialising ---------- */

    public static String stamp() {
        return new SimpleDateFormat("yyyyMMddHHmmss", Locale.US).format(new Date());
    }

    public static String isoNow() {
        return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(new Date());
    }

    public static String siteJson(String stamp) {
        try { site.put("version", stamp); site.put("updated_at", isoNow()); } catch (Exception ignored) { }
        return pretty(site);
    }

    public static String menuJson(String stamp) {
        try { menu.put("version", stamp); menu.put("updated_at", isoNow()); } catch (Exception ignored) { }
        return pretty(menu);
    }

    public static String offersJson(String stamp) {
        try { offers.put("version", stamp); offers.put("updated_at", isoNow()); } catch (Exception ignored) { }
        return pretty(offers);
    }

    public static String feastsJson(String stamp) {
        try { feasts.put("version", stamp); feasts.put("updated_at", isoNow()); } catch (Exception ignored) { }
        return pretty(feasts);
    }

    public static String indexJson(String stamp) {
        JSONObject o = new JSONObject();
        try {
            o.put("version", stamp);
            o.put("updated_at", isoNow());
            o.put("site", stamp);
            o.put("menu", stamp);
            o.put("offers", stamp);
            o.put("feasts", stamp);
        } catch (Exception ignored) { }
        return pretty(o);
    }

    static String pretty(JSONObject o) {
        try { return o.toString(2) + "\n"; } catch (Exception e) { return o.toString() + "\n"; }
    }

    /* ---------- menu helpers ---------- */

    public static JSONArray categories() {
        JSONArray a = menu.optJSONArray("categories");
        if (a == null) { a = new JSONArray(); try { menu.put("categories", a); } catch (Exception ignored) { } }
        return a;
    }

    public static JSONArray items(JSONObject category) {
        JSONArray a = category.optJSONArray("items");
        if (a == null) { a = new JSONArray(); try { category.put("items", a); } catch (Exception ignored) { } }
        return a;
    }

    public static int itemCount() {
        int n = 0;
        JSONArray cs = categories();
        for (int i = 0; i < cs.length(); i++) n += items(cs.optJSONObject(i)).length();
        return n;
    }

    public static JSONObject addCategory(String name) {
        JSONObject c = new JSONObject();
        try {
            c.put("id", nextId("cat", allIds()));
            c.put("name", name);
            c.put("note", "");
            c.put("order", categories().length() + 1);
            c.put("items", new JSONArray());
            categories().put(c);
        } catch (Exception ignored) { }
        return c;
    }

    public static JSONObject addItem(JSONObject category) {
        JSONObject it = new JSONObject();
        try {
            it.put("id", nextId("item", allIds()));
            it.put("name", "صنف جديد");
            it.put("desc", "");
            it.put("unit", "");
            it.put("price", JSONObject.NULL);
            it.put("image", "");
            it.put("available", true);
            it.put("order", items(category).length() + 1);
            items(category).put(it);
        } catch (Exception ignored) { }
        return it;
    }

    public static JSONObject addOffer() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", nextId("offer", allIds()));
            o.put("badge", "");
            o.put("title", "عرض جديد");
            o.put("desc", "");
            o.put("price", JSONObject.NULL);
            o.put("image", "");
            o.put("active", true);
            o.put("order", offersArray().length() + 1);
            offersArray().put(o);
        } catch (Exception ignored) { }
        return o;
    }

    /** الصواني والعزومات: نفس شكل العرض، بقسمها الخاص. */
    public static JSONArray plattersArray() {
        JSONArray a = feasts.optJSONArray("platters");
        if (a == null) { a = new JSONArray(); try { feasts.put("platters", a); } catch (Exception ignored) { } }
        return a;
    }

    public static JSONObject addPlatter() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", nextId("platter", allIds()));
            o.put("title", "صينية جديدة");
            o.put("desc", "");
            o.put("price", JSONObject.NULL);
            o.put("image", "");
            o.put("active", true);
            o.put("order", plattersArray().length() + 1);
            plattersArray().put(o);
        } catch (Exception ignored) { }
        return o;
    }

    public static void removePlatter(JSONObject platter) {
        JSONArray a = plattersArray();
        for (int i = 0; i < a.length(); i++) {
            if (a.optJSONObject(i) == platter) { a.remove(i); return; }
        }
    }

    public static JSONArray offersArray() {
        JSONArray a = offers.optJSONArray("offers");
        if (a == null) { a = new JSONArray(); try { offers.put("offers", a); } catch (Exception ignored) { } }
        return a;
    }

    /** Every id in the catalogue, so a new one never collides. */
    public static List<String> allIds() {
        List<String> ids = new ArrayList<>();
        JSONArray cs = categories();
        for (int i = 0; i < cs.length(); i++) {
            JSONObject c = cs.optJSONObject(i);
            if (c == null) continue;
            ids.add(c.optString("id", ""));
            JSONArray its = items(c);
            for (int j = 0; j < its.length(); j++) ids.add(its.optJSONObject(j).optString("id", ""));
        }
        JSONArray os = offersArray();
        for (int i = 0; i < os.length(); i++) ids.add(os.optJSONObject(i).optString("id", ""));
        JSONArray ps = plattersArray();
        for (int i = 0; i < ps.length(); i++) ids.add(ps.optJSONObject(i).optString("id", ""));
        return ids;
    }

    static String nextId(String prefix, List<String> taken) {
        for (int n = 1; ; n++) {
            String id = prefix + "-" + n;
            if (!taken.contains(id)) return id;
        }
    }

    public static void removeCategory(JSONObject category) {
        JSONArray a = categories();
        for (int i = 0; i < a.length(); i++) {
            if (a.optJSONObject(i) == category) { a.remove(i); return; }
        }
    }

    public static void removeItem(JSONObject category, JSONObject item) {
        JSONArray a = items(category);
        for (int i = 0; i < a.length(); i++) {
            if (a.optJSONObject(i) == item) { a.remove(i); return; }
        }
    }

    public static void removeOffer(JSONObject offer) {
        JSONArray a = offersArray();
        for (int i = 0; i < a.length(); i++) {
            if (a.optJSONObject(i) == offer) { a.remove(i); return; }
        }
    }

    /** Finds the category an item lives in, for the item editor's title. */
    public static JSONObject categoryOf(JSONObject item) {
        JSONArray cs = categories();
        for (int i = 0; i < cs.length(); i++) {
            JSONObject c = cs.optJSONObject(i);
            JSONArray its = items(c);
            for (int j = 0; j < its.length(); j++) if (its.optJSONObject(j) == item) return c;
        }
        return null;
    }


    /* ---------- text: Arabic-tolerant search and the hidden phrase ---------- */

    public static String normalize(String s) {
        String t = s == null ? "" : s;
        try { t = java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFKC); } catch (Exception ignored) { }
        t = t.trim().replaceAll("\\s+", " ").toLowerCase(Locale.US);
        t = t.replaceAll("[\\u064B-\\u0652\\u0670\\u0640]", "");
        t = t.replaceAll("[\\u0622\\u0623\\u0625\\u0671]", "\\u0627");
        t = t.replace("ى", "ي").replace("ة", "ه");
        return t;
    }

    /** The hidden door on the menu search: the site files. */
    public static boolean isBundleCode(String typed) {
        return !typed.trim().isEmpty() && normalize(typed).equals(normalize("ملفات الموقع"));
    }

    /** The second hidden door on the same search box: the developer page. */
    public static boolean isDevCode(String typed) {
        return !typed.trim().isEmpty() && normalize(typed).equals(normalize("مطور التطبيق"));
    }

    /** Does this item match what he typed? Name first, then description and unit. */
    public static boolean matches(JSONObject item, String query) {
        String q = normalize(query);
        if (q.isEmpty()) return true;
        if (normalize(item.optString("name", "")).contains(q)) return true;
        if (normalize(item.optString("desc", "")).contains(q)) return true;
        return normalize(item.optString("unit", "")).contains(q);
    }

    /* ---------- what the site needs before a publish ---------- */

    public static List<String> problems() {
        List<String> out = new ArrayList<>();
        JSONArray cs = categories();
        for (int i = 0; i < cs.length(); i++) {
            JSONObject c = cs.optJSONObject(i);
            if (c == null) continue;
            if (c.optString("name", "").trim().isEmpty()) out.add("فيه قسم من غير اسم");
            JSONArray its = items(c);
            for (int j = 0; j < its.length(); j++) {
                JSONObject it = its.optJSONObject(j);
                if (it == null) continue;
                if (it.optString("name", "").trim().isEmpty()) out.add("فيه صنف في «" + c.optString("name") + "» من غير اسم");
            }
        }
        JSONArray os = offersArray();
        for (int i = 0; i < os.length(); i++) {
            JSONObject o = os.optJSONObject(i);
            if (o != null && o.optString("title", "").trim().isEmpty()) out.add("فيه عرض من غير عنوان");
        }
        JSONArray ps = plattersArray();
        for (int i = 0; i < ps.length(); i++) {
            JSONObject o = ps.optJSONObject(i);
            if (o != null && o.optString("title", "").trim().isEmpty()) out.add("فيه صينية من غير اسم");
        }
        return out;
    }
}
