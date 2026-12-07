package vn.ttd.portal;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Máy khách HTTP gọi thẳng m/api.php (JSON) của TTD Portal. Cookie phiên lưu trong SharedPreferences "ttd". */
final class Api {
    static class AuthException extends IOException {
        AuthException(String m) { super(m); }
    }

    static String base = "";
    static String csrf = null;
    static final LinkedHashMap<String, String> cookies = new LinkedHashMap<>();
    private static SharedPreferences sp;

    private static final String UA = "TTDMobileApp/2.0 (Android)";

    static void init(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("ttd", Context.MODE_PRIVATE);
        base = sp.getString("base", "");
        cookies.clear();
        String saved = sp.getString("cookie", "");
        for (String p : saved.split(";\\s*")) {
            int i = p.indexOf('=');
            if (i > 0) cookies.put(p.substring(0, i), p.substring(i + 1));
        }
    }

    static boolean hasSession() { return !base.isEmpty() && !cookies.isEmpty(); }

    static void setBase(String b) {
        if (!b.equals(base)) {
            cookies.clear();
            csrf = null;
            sp.edit().remove("cookie").putInt("b_mail", -1).putInt("b_chat", -1).putInt("b_notice", -1).apply();
        }
        base = b;
        sp.edit().putString("base", b).apply();
    }

    static String normalize(String s) {
        s = s.trim();
        if (s.isEmpty()) return "";
        if (!s.matches("(?i)^https?://.*")) s = "https://" + s;
        s = s.replaceAll("[?#].*$", "");
        s = s.replaceAll("/+$", "");
        s = s.replaceAll("(?i)/m(/index\\.php)?$", "");
        s = s.replaceAll("/+$", "");
        return s;
    }

    static synchronized String cookieHeader() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : cookies.entrySet()) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    static synchronized void saveCookies() {
        SharedPreferences.Editor e = sp.edit();
        if (cookies.isEmpty()) e.remove("cookie"); else e.putString("cookie", cookieHeader());
        e.apply();
    }

    static class Res { int code; String body = ""; String url; }

    private static Res request(String method, String url, byte[] body, String contentType, String csrfHeader) throws IOException {
        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(15000);
            c.setReadTimeout(25000);
            c.setRequestMethod(method);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept", "application/json, text/html;q=0.9, */*;q=0.5");
            String ck = cookieHeader();
            if (!ck.isEmpty()) c.setRequestProperty("Cookie", ck);
            if (csrfHeader != null) c.setRequestProperty("X-CSRF-Token", csrfHeader);
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", contentType);
                try (OutputStream os = c.getOutputStream()) { os.write(body); }
            }
            int code = c.getResponseCode();
            for (Map.Entry<String, List<String>> h : c.getHeaderFields().entrySet()) {
                if (h.getKey() != null && h.getKey().equalsIgnoreCase("Set-Cookie")) {
                    for (String sc : h.getValue()) storeCookie(sc);
                }
            }
            if (code >= 300 && code < 400) {
                String loc = c.getHeaderField("Location");
                c.disconnect();
                if (loc == null) throw new IOException("Máy chủ chuyển hướng không hợp lệ.");
                url = new URL(new URL(url), loc).toString();
                method = "GET";
                body = null;
                csrfHeader = null;
                continue;
            }
            InputStream is = code >= 400 ? c.getErrorStream() : c.getInputStream();
            Res r = new Res();
            r.code = code;
            r.url = url;
            if (is != null) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
                is.close();
                r.body = bo.toString("UTF-8");
            }
            c.disconnect();
            saveCookies();
            return r;
        }
        throw new IOException("Chuyển hướng quá nhiều lần.");
    }

    private static synchronized void storeCookie(String sc) {
        String[] parts = sc.split(";");
        String nv = parts[0].trim();
        int i = nv.indexOf('=');
        if (i <= 0) return;
        String name = nv.substring(0, i), val = nv.substring(i + 1);
        String low = sc.toLowerCase();
        if (val.isEmpty() || val.equals("deleted") || low.contains("max-age=0") || low.contains("1970")) cookies.remove(name);
        else cookies.put(name, val);
    }

    private static JSONObject parse(Res r) throws IOException {
        if (r.code == 401) throw new AuthException("Phiên đăng nhập đã hết hạn.");
        JSONObject j;
        try {
            j = new JSONObject(r.body.trim());
        } catch (Exception e) {
            if (r.body.contains("login") || r.url.contains("login.php")) throw new AuthException("Phiên đăng nhập đã hết hạn.");
            throw new IOException("Máy chủ trả về dữ liệu không hợp lệ (HTTP " + r.code + ").");
        }
        if (!j.optBoolean("ok", false)) {
            String err = j.optString("error", "Có lỗi xảy ra.");
            if (r.code == 401) throw new AuthException(err);
            throw new IOException(err);
        }
        return j;
    }

    /** GET đường dẫn tương đối, vd. "m/api.php?a=sync". */
    static JSONObject get(String path) throws IOException {
        return parse(request("GET", base + "/" + path, null, null, null));
    }

    static JSONObject postJson(String path, JSONObject body) throws IOException {
        ensureCsrf();
        return parse(request("POST", base + "/" + path, body.toString().getBytes("UTF-8"), "application/json; charset=utf-8", csrf));
    }

    /** Chat dùng form POST tới teams.php?chat_api=1 (kèm csrf_token). */
    static JSONObject postForm(String path, Map<String, String> f) throws IOException {
        ensureCsrf();
        Map<String, String> all = new LinkedHashMap<>(f);
        all.put("csrf_token", csrf);
        return parse(request("POST", base + "/" + path, encode(all), "application/x-www-form-urlencoded; charset=utf-8", null));
    }

    private static byte[] encode(Map<String, String> f) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : f.entrySet()) {
            if (sb.length() > 0) sb.append('&');
            sb.append(URLEncoder.encode(e.getKey(), "UTF-8")).append('=').append(URLEncoder.encode(e.getValue(), "UTF-8"));
        }
        return sb.toString().getBytes("UTF-8");
    }

    static synchronized void ensureCsrf() throws IOException {
        if (csrf != null) return;
        Res r = request("GET", base + "/m/", null, null, null);
        Matcher m = Pattern.compile("const CSRF = \"([^\"]+)\"").matcher(r.body);
        if (!m.find()) throw new AuthException("Phiên đăng nhập đã hết hạn.");
        csrf = m.group(1).replace("\\/", "/");
    }

    /** Đăng nhập bằng form của website (auth/login.php) rồi kiểm tra bằng m/api.php?a=sync. */
    static void login(String user, String pass) throws IOException {
        cookies.clear();
        csrf = null;
        Res page = request("GET", base + "/auth/login.php", null, null, null);
        Matcher m = Pattern.compile("name=\"csrf_token\"\\s+value=\"([^\"]*)\"").matcher(page.body);
        if (m.find()) {
            Map<String, String> f = new LinkedHashMap<>();
            f.put("csrf_token", m.group(1));
            f.put("email", user);
            f.put("password", pass);
            request("POST", base + "/auth/login.php", encode(f), "application/x-www-form-urlencoded; charset=utf-8", null);
        }
        try {
            get("m/api.php?a=sync");
        } catch (AuthException e) {
            cookies.clear();
            saveCookies();
            throw new IOException("Sai tên đăng nhập hoặc mật khẩu (hoặc tài khoản bị khóa / hệ thống đang bảo trì).");
        }
        sp.edit().putInt("b_mail", -1).putInt("b_chat", -1).putInt("b_notice", -1).putBoolean("expiredNotified", false).apply();
        saveCookies();
    }

    static void logout() {
        try {
            ensureCsrf();
            Map<String, String> f = new LinkedHashMap<>();
            f.put("csrf_token", csrf);
            request("POST", base + "/auth/logout.php", encode(f), "application/x-www-form-urlencoded; charset=utf-8", null);
        } catch (Exception ignored) { }
        cookies.clear();
        csrf = null;
        saveCookies();
    }

    static String str(JSONObject j, String k) {
        if (j == null || j.isNull(k)) return "";
        return j.optString(k, "");
    }
}
