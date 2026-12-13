package com.kaiser.cody;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Writes menu.html: the plain static page for anyone whose browser does not run the site's script.
 * Same words, same prices, same WhatsApp links, no JavaScript at all.
 */
public class SiteHtml {

    public static String build(JSONObject site, JSONObject menu, JSONObject offers) {
        return build(site, menu, offers, null);
    }

    public static String build(JSONObject site, JSONObject menu, JSONObject offers, JSONObject feasts) {
        JSONObject brand = site.optJSONObject("brand");
        if (brand == null) brand = new JSONObject();
        String name = s(brand, "name", "مطعم النجاشي");
        String tagline = s(brand, "tagline", "مشويات وأكل شرقي");
        String address = s(brand, "address", "");
        String currency = s(brand, "currency", "ج.م");
        String phone = s(brand, "orderWhatsapp", "");
        String wa = waNumber(brand);

        StringBuilder b = new StringBuilder();
        b.append("<!DOCTYPE html>\n<html lang=\"ar\" dir=\"rtl\">\n<head>\n");
        b.append("<meta charset=\"utf-8\">\n");
        b.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n");
        b.append("<title>").append(esc(name)).append(" — المنيو</title>\n");
        b.append("<style>\n");
        b.append("*{box-sizing:border-box}\n");
        b.append("body{margin:0;background:#14120f;color:#efe6d6;font-family:'Segoe UI',Tahoma,Arial,sans-serif;line-height:1.8}\n");
        b.append(".wrap{max-width:760px;margin:0 auto;padding:22px 16px 44px}\n");
        b.append("h1{font-size:1.7rem;margin:0 0 6px;color:#e9b64a}\n");
        b.append(".tag{color:#b9ad97;font-size:.92rem;margin:0 0 4px}\n");
        b.append(".addr{color:#8f8574;font-size:.85rem;margin:0 0 18px}\n");
        b.append("h2{font-size:1.15rem;color:#e9b64a;margin:26px 0 4px;padding-bottom:6px;border-bottom:1px solid rgba(233,182,74,.28)}\n");
        b.append(".note{color:#9b917f;font-size:.82rem;margin:0 0 8px}\n");
        b.append("ul{list-style:none;margin:0;padding:0}\n");
        b.append("li{display:flex;align-items:baseline;gap:10px;padding:10px 0;border-bottom:1px solid rgba(255,255,255,.06)}\n");
        b.append(".n{flex:1;font-weight:700}\n");
        b.append(".u{display:block;color:#9b917f;font-size:.78rem;font-weight:400}\n");
        b.append(".d{display:block;color:#8f8574;font-size:.78rem;font-weight:400}\n");
        b.append(".p{color:#e9b64a;font-weight:800;white-space:nowrap}\n");
        b.append(".a{background:#e9b64a;color:#1a1408;text-decoration:none;font-weight:800;font-size:.8rem;padding:6px 12px;border-radius:8px;white-space:nowrap}\n");
        b.append(".cta{display:block;text-align:center;background:#e9b64a;color:#1a1408;text-decoration:none;font-weight:800;padding:14px;border-radius:12px;margin:22px 0 10px}\n");
        b.append(".calls{text-align:center;font-size:.88rem;color:#b9ad97}\n");
        b.append(".calls a{color:#e9b64a;text-decoration:none;margin:0 6px;direction:ltr;display:inline-block}\n");
        b.append(".empty{padding:26px 0;color:#b9ad97;text-align:center}\n");
        b.append(".foot{margin-top:28px;border-top:1px solid rgba(255,255,255,.08);padding-top:14px;color:#7d7466;font-size:.78rem;text-align:center}\n");
        b.append(".off{border:1px solid rgba(233,182,74,.3);border-radius:12px;padding:12px 14px;margin:12px 0}\n");
        b.append(".off b{color:#e9b64a}\n");
        b.append("</style>\n</head>\n<body>\n<div class=\"wrap\">\n");

        b.append("<h1>").append(esc(name)).append("</h1>\n");
        b.append("<p class=\"tag\">").append(esc(tagline)).append("</p>\n");
        if (!address.isEmpty()) b.append("<p class=\"addr\">").append(esc(address)).append("</p>\n");

        JSONArray cats = menu.optJSONArray("categories");
        int items = 0;
        if (cats != null) for (int i = 0; i < cats.length(); i++) {
            JSONObject c = cats.optJSONObject(i);
            JSONArray its = c == null ? null : c.optJSONArray("items");
            if (its != null) items += its.length();
        }

        if (items == 0) {
            b.append("<p class=\"empty\">المنيو بيتجهز — الأصناف بالصور والأسعار هتنزل هنا أول ما تخلص.</p>\n");
        } else if (cats != null) {
            for (int i = 0; i < cats.length(); i++) {
                JSONObject c = cats.optJSONObject(i);
                if (c == null) continue;
                JSONArray its = c.optJSONArray("items");
                if (its == null || its.length() == 0) continue;
                b.append("<h2>").append(esc(c.optString("name", ""))).append("</h2>\n");
                String note = c.optString("note", "");
                if (!note.isEmpty()) b.append("<p class=\"note\">").append(esc(note)).append("</p>\n");
                b.append("<ul>\n");
                for (int j = 0; j < its.length(); j++) {
                    JSONObject it = its.optJSONObject(j);
                    if (it == null || it.optBoolean("available", true) == false) continue;
                    String iname = it.optString("name", "");
                    String unit = it.optString("unit", "");
                    String desc = it.optString("desc", "");
                    String price = priceText(it, currency);
                    String msg = "طلب من موقع " + name + "\n\n• " + iname + (unit.isEmpty() ? "" : " (" + unit + ")") + " × 1"
                            + (it.isNull("price") ? "" : "\n\nالسعر: " + price);
                    b.append("<li><span class=\"n\">").append(esc(iname));
                    if (!unit.isEmpty()) b.append("<span class=\"u\">").append(esc(unit)).append("</span>");
                    if (!desc.isEmpty()) b.append("<span class=\"d\">").append(esc(desc)).append("</span>");
                    b.append("</span><span class=\"p\">").append(esc(price)).append("</span>");
                    b.append("<a class=\"a\" href=\"").append(escAttr(waLink(wa, msg))).append("\">اطلب</a></li>\n");
                }
                b.append("</ul>\n");
            }
        }

        JSONArray offs = offers == null ? null : offers.optJSONArray("offers");
        if (offs != null && offs.length() > 0) {
            b.append("<h2>عروض النجاشي</h2>\n");
            for (int i = 0; i < offs.length(); i++) {
                JSONObject o = offs.optJSONObject(i);
                if (o == null || !o.optBoolean("active", true)) continue;
                b.append("<div class=\"off\"><b>").append(esc(o.optString("title", ""))).append("</b>");
                String badge = o.optString("badge", "");
                if (!badge.isEmpty()) b.append(" <span class=\"note\">— ").append(esc(badge)).append("</span>");
                String desc = o.optString("desc", "");
                if (!desc.isEmpty()) b.append("<br>").append(esc(desc));
                b.append("<br><span class=\"p\">").append(esc(priceText(o, currency))).append("</span></div>\n");
            }
        }

        JSONArray platters = feasts == null ? null : feasts.optJSONArray("platters");
        if (platters != null && platters.length() > 0) {
            boolean any = false;
            StringBuilder sec = new StringBuilder("<h2>صواني العزومات</h2>\n<ul>\n");
            for (int i = 0; i < platters.length(); i++) {
                JSONObject o = platters.optJSONObject(i);
                if (o == null || !o.optBoolean("active", true)) continue;
                any = true;
                sec.append("<li><span class=\"n\">").append(esc(o.optString("title", "")));
                String d = o.optString("desc", "");
                if (!d.isEmpty()) sec.append("<span class=\"d\">").append(esc(d)).append("</span>");
                sec.append("</span><span class=\"p\">").append(esc(priceText(o, currency))).append("</span></li>\n");
            }
            sec.append("</ul>\n");
            if (any) b.append(sec);
        }

        b.append("<a class=\"cta\" href=\"").append(escAttr(waLink(wa, "أهلاً " + name + "، عايز أطلب"))).append("\">اطلب على واتساب</a>\n");

        StringBuilder calls = new StringBuilder();
        JSONArray contacts = brand.optJSONArray("contacts");
        if (contacts != null) for (int i = 0; i < contacts.length(); i++) {
            JSONObject c = contacts.optJSONObject(i);
            if (c == null) continue;
            String num = c.optString("number", "");
            if (num.isEmpty()) continue;
            calls.append("<a href=\"tel:").append(escAttr(digits(num))).append("\">").append(esc(num)).append("</a>");
        }
        if (!phone.isEmpty()) calls.append("<a href=\"tel:").append(escAttr(digits(phone))).append("\">").append(esc(phone)).append("</a>");
        b.append("<p class=\"calls\">").append(calls).append("</p>\n");

        b.append("<div class=\"foot\">").append(esc(name)).append(" — المنيو والأسعار بيتحدثوا من لوحة التحكم.</div>\n");
        b.append("</div>\n</body>\n</html>\n");
        return b.toString();
    }

    static String priceText(JSONObject o, String currency) {
        if (o.isNull("price")) return "حسب الطلب";
        double p = o.optDouble("price", Double.NaN);
        if (Double.isNaN(p)) return "حسب الطلب";
        String num = p == Math.rint(p) ? String.valueOf((long) p) : String.valueOf(p);
        return num + " " + currency;
    }

    static String waNumber(JSONObject brand) {
        String cc = digits(brand.optString("countryCode", "20"));
        String num = digits(brand.optString("orderWhatsapp", ""));
        if (num.startsWith("0")) num = num.substring(1);
        return cc + num;
    }

    static String waLink(String number, String text) {
        return "https://wa.me/" + number + "?text=" + enc(text);
    }

    static String digits(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') b.append(c);
        }
        return b.toString();
    }

    static String s(JSONObject o, String key, String fallback) {
        String v = o.optString(key, "");
        return v == null || v.isEmpty() ? fallback : v;
    }

    static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    static String escAttr(String s) { return esc(s).replace("'", "&#39;"); }

    static String enc(String s) {
        try { return java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20"); }
        catch (Exception e) { return s; }
    }
}
