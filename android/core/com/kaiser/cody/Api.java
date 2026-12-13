package com.kaiser.cody;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Plain-Java Neocities client: no Android classes here, so it can be tested on a desktop JVM. */
public class Api {

    public static final String SITE = "https://najashi-dalga.neocities.org";
    public static final String API = "https://neocities.org/api";

    /** A failure the screens can show in Arabic. */
    public static class Fail extends Exception {
        public final int code;
        public Fail(int code, String message) { super(message); this.code = code; }
    }

    public static class Part {
        public final String path;      // destination path on the site, e.g. data/menu.json
        public final byte[] data;
        public final String mime;
        public Part(String path, byte[] data, String mime) { this.path = path; this.data = data; this.mime = mime; }
    }

    static HttpURLConnection open(String url, String key, String method) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(20000);
        c.setReadTimeout(90000);
        c.setRequestProperty("Authorization", "Bearer " + key);
        c.setRequestProperty("User-Agent", "NajashiControl/1.0 (Android)");
        return c;
    }

    static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    /** Turns an error response into the sentence the screen shows. */
    static Fail fail(int code, String body) {
        String message = "";
        try {
            JSONObject o = new JSONObject(body == null ? "" : body);
            message = o.optString("message", "");
            String type = o.optString("error_type", "");
            if ("invalid_file_type".equals(type)) return new Fail(code, "نوع الملف مش مسموح على الموقع المجاني: " + message);
            if (code == 401 || code == 403) return new Fail(code, "مفتاح الموقع مش مقبول. اتأكد منه في شاشة مفتاح الموقع.");
            if (code == 429) return new Fail(code, "الموقع رفض الطلب لكثرة المحاولات. استنى دقيقة وجرب تاني.");
        } catch (Exception ignored) { }
        if (code == 401 || code == 403) return new Fail(code, "مفتاح الموقع مش مقبول. اتأكد منه في شاشة مفتاح الموقع.");
        if (message.isEmpty()) message = "الموقع رد بكود " + code;
        return new Fail(code, "الموقع رفض الطلب: " + message);
    }

    /** GET /api/info — used to test a key the moment it is entered. */
    public static JSONObject info(String key) throws Fail {
        HttpURLConnection c = null;
        try {
            c = open(API + "/info", key, "GET");
            int code = c.getResponseCode();
            String body = read(code >= 400 ? c.getErrorStream() : c.getInputStream());
            if (code != 200) throw fail(code, body);
            return new JSONObject(body);
        } catch (Fail f) {
            throw f;
        } catch (Exception e) {
            throw new Fail(0, "مش قادرين نوصل للموقع. اتأكد من الإنترنت وجرب تاني.");
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** GET /api/download?path=… — reads one file from the site as text. */
    public static String download(String path, String key) throws Fail {
        HttpURLConnection c = null;
        try {
            c = open(API + "/download?path=" + URLEncoder.encode(path, "UTF-8"), key, "GET");
            int code = c.getResponseCode();
            String body = read(code >= 400 ? c.getErrorStream() : c.getInputStream());
            if (code != 200) throw fail(code, body);
            return body;
        } catch (Fail f) {
            throw f;
        } catch (Exception e) {
            throw new Fail(0, "مش قادرين نقرا من الموقع. اتأكد من الإنترنت وجرب تاني.");
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** GET /api/download?path=… as raw bytes, for images and fonts. */
    public static byte[] downloadBytes(String path, String key) throws Fail {
        HttpURLConnection c = null;
        try {
            c = open(API + "/download?path=" + URLEncoder.encode(path, "UTF-8"), key, "GET");
            int code = c.getResponseCode();
            if (code != 200) {
                read(code >= 400 ? c.getErrorStream() : c.getInputStream());
                throw fail(code, "");
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            InputStream in = c.getInputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        } catch (Fail f) {
            throw f;
        } catch (Exception e) {
            throw new Fail(0, "مش قادرين ننزّل ملف من الموقع.");
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** GET /api/list — every file on the site with its size. */
    public static JSONArray list(String key) throws Fail {
        HttpURLConnection c = null;
        try {
            c = open(API + "/list", key, "GET");
            int code = c.getResponseCode();
            String body = read(code >= 400 ? c.getErrorStream() : c.getInputStream());
            if (code != 200) throw fail(code, body);
            JSONArray files = new JSONObject(body).optJSONArray("files");
            return files == null ? new JSONArray() : files;
        } catch (Fail f) {
            throw f;
        } catch (Exception e) {
            throw new Fail(0, "مش قادرين نقرا قايمة ملفات الموقع.");
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** POST /api/upload — every part lands in one request, so a save is all or nothing. */
    public static JSONObject upload(String key, List<Part> parts) throws Fail {
        String boundary = "----najashi" + System.nanoTime();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        try {
            for (Part p : parts) {
                body.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
                body.write(("Content-Disposition: form-data; name=\"" + p.path + "\"; filename=\""
                        + fileName(p.path) + "\"\r\n").getBytes(StandardCharsets.UTF_8));
                body.write(("Content-Type: " + p.mime + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                body.write(p.data);
                body.write("\r\n".getBytes(StandardCharsets.UTF_8));
            }
            body.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new Fail(0, "مش قادرين نجهز الملفات للرفع.");
        }

        HttpURLConnection c = null;
        try {
            c = open(API + "/upload", key, "POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            c.setFixedLengthStreamingMode(body.size());
            OutputStream out = c.getOutputStream();
            out.write(body.toByteArray());
            out.flush();
            out.close();
            int code = c.getResponseCode();
            String text = read(code >= 400 ? c.getErrorStream() : c.getInputStream());
            if (code != 200) throw fail(code, text);
            return new JSONObject(text);
        } catch (Fail f) {
            throw f;
        } catch (Exception e) {
            throw new Fail(0, "الرفع اتقطع. اتأكد من الإنترنت وجرب تاني.");
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** POST /api/delete — removes old files (used when a photo is replaced). */
    public static void delete(String key, String path) throws Fail {
        HttpURLConnection c = null;
        try {
            String form = "filenames[]=" + URLEncoder.encode(path, "UTF-8");
            c = open(API + "/delete", key, "POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            byte[] bytes = form.getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(bytes.length);
            OutputStream out = c.getOutputStream();
            out.write(bytes);
            out.flush();
            out.close();
            int code = c.getResponseCode();
            String text = read(code >= 400 ? c.getErrorStream() : c.getInputStream());
            if (code != 200) throw fail(code, text);
        } catch (Fail f) {
            throw f;
        } catch (Exception e) {
            throw new Fail(0, "مش قادرين نمسح الملف القديم من الموقع.");
        } finally {
            if (c != null) c.disconnect();
        }
    }

    static String fileName(String path) {
        int i = path.lastIndexOf('/');
        return i < 0 ? path : path.substring(i + 1);
    }
}
