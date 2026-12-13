package com.kaiser.cody;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The second copy: the same files, committed to a GitHub repository on every save.
 * One commit per save, so every publish is also an undo point, and the whole site can be pulled back.
 */
public class Mirror {

    /** Overridable so the client can be tested against a local server that speaks the same contract. */
    public static String API = "https://api.github.com";

    public static class Fail extends Exception {
        public Fail(String message) { super(message); }
    }

    public static class Target {
        public String token = "", owner = "", repo = "";
        public boolean ready() { return !token.isEmpty() && !owner.isEmpty() && !repo.isEmpty(); }
    }

    /* ---------- transport ---------- */

    static JSONObject call(String method, String path, String token, JSONObject body) throws Fail {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(API + path).openConnection();
            c.setRequestMethod(method);
            c.setConnectTimeout(20000);
            c.setReadTimeout(60000);
            c.setRequestProperty("Authorization", "Bearer " + token);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
            c.setRequestProperty("User-Agent", "NajashiControl/1.0");
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                c.setFixedLengthStreamingMode(bytes.length);
                OutputStream out = c.getOutputStream();
                out.write(bytes);
                out.flush();
                out.close();
            }
            int code = c.getResponseCode();
            String text = read(code >= 400 ? c.getErrorStream() : c.getInputStream());
            if (code == 404) throw new Fail("مش لاقيين الريبو على GitHub.");
            if (code == 401) throw new Fail("توكن GitHub مش مقبول أو انتهت صلاحيته.");
            if (code >= 400) {
                String msg = "";
                try { msg = new JSONObject(text).optString("message", ""); } catch (Exception ignored) { }
                throw new Fail("GitHub رفض الطلب: " + (msg.isEmpty() ? ("كود " + code) : msg));
            }
            if (text == null || text.trim().isEmpty()) return new JSONObject();
            return new JSONObject(text);
        } catch (Fail f) {
            throw f;
        } catch (Exception e) {
            throw new Fail("مش قادرين نوصل لـ GitHub. اتأكد من الإنترنت.");
        } finally {
            if (c != null) c.disconnect();
        }
    }

    static String read(InputStream in) {
        if (in == null) return "";
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    /* ---------- account ---------- */

    /** Checks the token and returns the login it belongs to. */
    public static String whoAmI(String token) throws Fail {
        return call("GET", "/user", token, null).optString("login", "");
    }

    /** Creates the repository when it is not there yet; harmless when it exists. */
    public static void ensureRepo(Target t) throws Fail {
        try {
            call("GET", "/repos/" + t.owner + "/" + t.repo, t.token, null);
            return;
        } catch (Fail f) {
            /* not there: create it below */
        }
        JSONObject body = new JSONObject();
        try {
            body.put("name", t.repo);
            body.put("private", false);
            body.put("description", "نسخة احتياطية كاملة لموقع مطعم النجاشي");
            body.put("auto_init", false);
        } catch (Exception ignored) { }
        call("POST", "/user/repos", t.token, body);
    }

    /* ---------- push ---------- */

    public static String push(Target t, List<Api.Part> files, String message) throws Fail {
        if (!t.ready()) throw new Fail("النسخة التانية مش متظبطة.");
        String base = "/repos/" + t.owner + "/" + t.repo;
        String branch = "main";

        String parentSha = null;
        try {
            JSONObject ref = call("GET", base + "/git/ref/heads/" + branch, t.token, null);
            JSONObject obj = ref.optJSONObject("object");
            if (obj != null) {
                String sha = obj.optString("sha", "");
                if (!sha.isEmpty()) parentSha = sha;
            }
        } catch (Fail f) {
            parentSha = null;   // empty repository: first commit has no parent
        }

        JSONArray tree = new JSONArray();
        for (Api.Part p : files) {
            JSONObject blob = new JSONObject();
            try {
                blob.put("content", base64(p.data));
                blob.put("encoding", "base64");
            } catch (Exception ignored) { }
            JSONObject res = call("POST", base + "/git/blobs", t.token, blob);
            JSONObject entry = new JSONObject();
            try {
                entry.put("path", p.path);
                entry.put("mode", "100644");
                entry.put("type", "blob");
                entry.put("sha", res.optString("sha", ""));
                tree.put(entry);
            } catch (Exception ignored) { }
        }

        JSONObject treeBody = new JSONObject();
        try {
            treeBody.put("tree", tree);
            if (parentSha != null) treeBody.put("base_tree", parentSha);
        } catch (Exception ignored) { }
        String treeSha = call("POST", base + "/git/trees", t.token, treeBody).optString("sha", "");

        JSONObject commit = new JSONObject();
        try {
            commit.put("message", message);
            commit.put("tree", treeSha);
            if (parentSha != null) {
                JSONArray parents = new JSONArray();
                parents.put(parentSha);
                commit.put("parents", parents);
            }
        } catch (Exception ignored) { }
        String commitSha = call("POST", base + "/git/commits", t.token, commit).optString("sha", "");

        /* the branch is recreated rather than patched: every HTTP stack supports POST and DELETE */
        if (parentSha != null) {
            try { call("DELETE", base + "/git/refs/heads/" + branch, t.token, null); } catch (Fail ignored) { }
        }
        JSONObject ref = new JSONObject();
        try {
            ref.put("ref", "refs/heads/" + branch);
            ref.put("sha", commitSha);
        } catch (Exception ignored) { }
        call("POST", base + "/git/refs", t.token, ref);
        return commitSha;
    }

    /* ---------- pull ---------- */

    /** Reads the whole repository back as files, ready to upload to a host. */
    public static List<Api.Part> pull(Target t) throws Fail {
        if (!t.ready()) throw new Fail("النسخة التانية مش متظبطة.");
        String base = "/repos/" + t.owner + "/" + t.repo;
        String commitSha = call("GET", base + "/git/ref/heads/main", t.token, null)
                .optJSONObject("object").optString("sha", "");
        JSONObject commitObj = call("GET", base + "/git/commits/" + commitSha, t.token, null);
        String treeSha = commitObj.optJSONObject("tree") == null ? commitSha : commitObj.optJSONObject("tree").optString("sha", commitSha);
        JSONObject tree = call("GET", base + "/git/trees/" + treeSha + "?recursive=1", t.token, null);
        JSONArray entries = tree.optJSONArray("tree");
        List<Api.Part> out = new ArrayList<>();
        if (entries == null) return out;
        for (int i = 0; i < entries.length(); i++) {
            JSONObject e = entries.optJSONObject(i);
            if (e == null || !"blob".equals(e.optString("type"))) continue;
            String path = e.optString("path", "");
            JSONObject blob = call("GET", base + "/git/blobs/" + e.optString("sha", ""), t.token, null);
            byte[] data = fromBase64(blob.optString("content", ""));
            out.add(new Api.Part(path, data, mime(path)));
        }
        return out;
    }

    static String mime(String path) {
        if (path.endsWith(".json")) return "application/json";
        if (path.endsWith(".html")) return "text/html; charset=utf-8";
        if (path.endsWith(".jpg") || path.endsWith(".jpeg")) return "image/jpeg";
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".webp")) return "image/webp";
        return "application/octet-stream";
    }

    /* ---------- base64 without android.util ---------- */

    static final char[] B64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray();

    public static String base64(byte[] in) {
        StringBuilder out = new StringBuilder((in.length + 2) / 3 * 4);
        int i = 0;
        while (i + 2 < in.length) {
            int n = ((in[i] & 0xff) << 16) | ((in[i + 1] & 0xff) << 8) | (in[i + 2] & 0xff);
            out.append(B64[(n >> 18) & 63]).append(B64[(n >> 12) & 63]).append(B64[(n >> 6) & 63]).append(B64[n & 63]);
            i += 3;
        }
        int left = in.length - i;
        if (left == 1) {
            int n = (in[i] & 0xff) << 16;
            out.append(B64[(n >> 18) & 63]).append(B64[(n >> 12) & 63]).append("==");
        } else if (left == 2) {
            int n = ((in[i] & 0xff) << 16) | ((in[i + 1] & 0xff) << 8);
            out.append(B64[(n >> 18) & 63]).append(B64[(n >> 12) & 63]).append(B64[(n >> 6) & 63]).append('=');
        }
        return out.toString();
    }

    public static byte[] fromBase64(String s) {
        StringBuilder clean = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\n' || c == '\r' || c == ' ') continue;
            clean.append(c);
        }
        String in = clean.toString();
        int pad = 0;
        if (in.endsWith("==")) pad = 2; else if (in.endsWith("=")) pad = 1;
        int len = in.length() / 4 * 3 - pad;
        byte[] out = new byte[Math.max(0, len)];
        int o = 0;
        for (int i = 0; i + 3 < in.length(); i += 4) {
            int n = (idx(in.charAt(i)) << 18) | (idx(in.charAt(i + 1)) << 12) | (idx(in.charAt(i + 2)) << 6) | idx(in.charAt(i + 3));
            if (o < out.length) out[o++] = (byte) ((n >> 16) & 0xff);
            if (o < out.length) out[o++] = (byte) ((n >> 8) & 0xff);
            if (o < out.length) out[o++] = (byte) (n & 0xff);
        }
        return out;
    }

    static int idx(char c) {
        if (c >= 'A' && c <= 'Z') return c - 'A';
        if (c >= 'a' && c <= 'z') return c - 'a' + 26;
        if (c >= '0' && c <= '9') return c - '0' + 52;
        if (c == '+') return 62;
        if (c == '/') return 63;
        return 0;
    }
}
