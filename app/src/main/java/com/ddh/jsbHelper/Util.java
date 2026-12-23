package com.ddh.jsbHelper;

import android.content.Context;
import android.graphics.Color;
import android.text.Html;
import android.text.Spanned;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** 与 iOS 端保持一致的纯数据规则：任务类型、标题、出处、来源、时间与 HTML 处理。 */
public final class Util {
    private Util() {}

    public static String s(JSONObject o, String k) {
        if (o == null) return "";
        Object v = o.opt(k);
        if (v == null || v == JSONObject.NULL) return "";
        if (v instanceof String) return (String) v;
        if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            if (d == Math.rint(d) && !Double.isInfinite(d)) return String.valueOf((long) d);
            return String.valueOf(d);
        }
        return String.valueOf(v);
    }

    public static int i(JSONObject o, String k) {
        if (o == null) return 0;
        Object v = o.opt(k);
        if (v instanceof Number) return ((Number) v).intValue();
        if (v instanceof String) {
            try { return (int) Double.parseDouble(((String) v).trim()); } catch (Exception ignored) {}
        }
        return 0;
    }

    public static double d(JSONObject o, String k) {
        if (o == null) return 0;
        Object v = o.opt(k);
        if (v instanceof Number) return ((Number) v).doubleValue();
        if (v instanceof String) {
            try { return Double.parseDouble(((String) v).trim()); } catch (Exception ignored) {}
        }
        return 0;
    }

    public static JSONObject obj(JSONObject o, String k) {
        if (o == null) return new JSONObject();
        JSONObject x = o.optJSONObject(k);
        return x == null ? new JSONObject() : x;
    }

    public static JSONArray arr(JSONObject o, String k) {
        if (o == null) return new JSONArray();
        JSONArray x = o.optJSONArray(k);
        return x == null ? new JSONArray() : x;
    }

    public static JSONArray arrOrEmpty(Object v) {
        return v instanceof JSONArray ? (JSONArray) v : new JSONArray();
    }

    public static JSONObject objOrEmpty(Object v) {
        return v instanceof JSONObject ? (JSONObject) v : new JSONObject();
    }

    public static String typeName(int t) {
        switch (t) {
            case 1: return "评论";
            case 2: return "点赞";
            case 4: return "分享";
            case 8: return "评中评";
            case 16: return "评中赞";
            default: return "头条";
        }
    }

    public static List<Integer> typeBits(int isType) {
        int[] all = {1, 2, 4, 8, 16};
        List<Integer> out = new ArrayList<>();
        for (int b : all) if ((isType & b) != 0) out.add(b);
        return out;
    }

    public static boolean doneForType(JSONObject it, int t) {
        switch (t) {
            case 1: return i(it, "commentStatus") > 0;
            case 2: return i(it, "likeStatus") > 0;
            case 4: return i(it, "shareStatus") > 0;
            case 8: return i(it, "cincStatus") > 0;
            case 16: return i(it, "lincStatus") > 0;
            default: return false;
        }
    }

    public static boolean allDone(JSONObject it) {
        List<Integer> bits = typeBits(i(it, "isType"));
        if (bits.isEmpty()) return i(it, "finishFlag") == 1;
        for (int b : bits) if (!doneForType(it, b)) return false;
        return true;
    }

    public static List<Integer> pendingTypes(JSONObject it) {
        List<Integer> out = new ArrayList<>();
        for (int b : typeBits(i(it, "isType"))) if (!doneForType(it, b)) out.add(b);
        return out;
    }

    public static String taskTitle(JSONObject it) {
        String s = s(it, "shortTitle");
        if (!s.isEmpty() && i(it, "releaseType") == 1) return s;
        s = s(it, "title");
        return s.isEmpty() ? "未命名头条" : s;
    }

    public static String day10(String s) {
        return s != null && s.length() >= 10 ? s.substring(0, 10) : "";
    }

    public static String taskPlaceName(JSONObject it) {
        if (i(it, "subjectFlag") == 1) {
            String s = s(it, "subjectName");
            if (s.isEmpty()) s = s(it, "columnName");
            return s.isEmpty() ? "专栏" : "专栏 · " + s;
        }
        String col = s(it, "columnName");
        if (col.isEmpty()) col = s(it, "twoName");
        if (!col.isEmpty()) return col;
        String sid = s(it, "serviceId");
        if (sid.contains("2")) return "主场";
        if (sid.contains("3")) return "时事";
        if (sid.contains("4")) return "视频";
        return "推荐";
    }

    public static String sourceName(int t) {
        switch (t) {
            case 1: return "微信"; case 2: return "微博"; case 3: return "今日头条"; case 4: return "学习强国";
            case 7: return "知乎"; case 8: return "搜狐新闻"; case 9: return "网易新闻"; case 10: return "凤凰新闻";
            case 11: return "腾讯新闻"; case 12: return "新浪新闻"; case 13: return "一点资讯"; case 14: return "百度";
            case 15: return "人民网"; case 16: return "新华社"; case 17: return "央视新闻"; case 18: return "中国网信";
            case 19: return "新华网"; case 20: return "人民日报"; case 21: return "央视网"; case 22: return "快手";
            case 23: return "抖音"; case 24: return "B站"; case 25: return "中新网"; case 26: return "湖北日报";
            case 27: return "长江云"; case 28: return "草原全媒"; case 29: return "奔腾全媒"; case 99: return "其他";
            default: return "";
        }
    }

    public static Date parseDate(String s) {
        if (s == null || s.isEmpty()) return null;
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA);
        f.setTimeZone(TimeZone.getTimeZone("Asia/Shanghai"));
        try { return f.parse(s); } catch (ParseException e) { return null; }
    }

    public static String fmtDate(Date d) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);
        return f.format(d);
    }

    public static boolean expired(JSONObject it) {
        Date d = parseDate(s(it, "expireAt"));
        return d != null && d.getTime() < System.currentTimeMillis();
    }

    public static int dueSoonCount(JSONArray tasks) {
        if (tasks == null) return 0;
        int n = 0;
        long now = System.currentTimeMillis();
        for (int i = 0; i < tasks.length(); i++) {
            JSONObject it = tasks.optJSONObject(i);
            if (it == null || allDone(it)) continue;
            Date d = parseDate(s(it, "expireAt"));
            if (d == null) continue;
            long iv = d.getTime() - now;
            if (iv > 0 && iv <= 3600000L) n++;
        }
        return n;
    }

    public static String stripHtml(String h) {
        if (h == null || h.isEmpty()) return "";
        String s = h.replace("<br/>", "\n").replace("<br>", "\n").replace("<br />", "\n")
                .replace("</p>", "\n").replace("</div>", "\n")
                .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<")
                .replace("&gt;", ">").replace("&quot;", "\"");
        s = s.replaceAll("<[^>]*>", " ");
        s = s.replaceAll("\\n\\s*\\n+", "\n").replaceAll("[ \\t]{2,}", " ");
        return s.trim();
    }

    @SuppressWarnings("deprecation")
    public static Spanned fromHtml(String html) {
        if (html == null) return Html.fromHtml("");
        return Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY);
    }

    public static String md5(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format(Locale.US, "%02x", b & 0xff));
            return sb.toString();
        } catch (Exception e) { return ""; }
    }

    public static String randStr(int n) {
        String a = "abcdefghijklmnopqrstuvwxyz0123456789";
        StringBuilder sb = new StringBuilder();
        java.util.Random r = new java.util.Random();
        for (int i = 0; i < n; i++) sb.append(a.charAt(r.nextInt(a.length())));
        return sb.toString();
    }

    public static String signedUrl(String path) {
        if (path == null || !path.startsWith("/")) return path == null ? "" : path;
        long ts = System.currentTimeMillis() / 1000;
        String rnd = randStr(8);
        String sig = md5(path + "-" + ts + "-" + rnd + "-0-" + Api.CDN_KEY);
        return Api.HOST + path + "?auth_key=" + ts + "-" + rnd + "-0-" + sig;
    }

    public static String imageUrl(String p) {
        if (p == null || p.isEmpty()) return "";
        if (p.startsWith("http")) return p;
        if (p.startsWith("/")) return Api.HOST + p;
        return Api.HOST + "/" + p;
    }

    /** GitHub 下载链接走加速反代（应用内打开更新包时使用）。 */
    public static String acceleratedGithub(String u) {
        if (u == null) return "";
        String t = u.trim();
        if (t.isEmpty()) return "";
        if (t.startsWith("https://github.com/") || t.startsWith("https://raw.githubusercontent.com/"))
            return "https://gh-proxy.org/" + t;
        return t;
    }

    /** 公告/正文图片的多线路候选：jsDelivr → gitmirror → 直连 → 反代，按可用性逐个尝试。 */
    public static List<String> imageCandidates(String src) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        if (src == null || src.trim().isEmpty()) return new ArrayList<>(out);
        String s = src.trim();
        String real = s;
        int i1 = s.indexOf("https://");
        if (i1 >= 0) {
            int i2 = s.indexOf("https://", i1 + 8);
            if (i2 > 0) real = s.substring(i2);
        }
        String owner = null, repo = null, branch = null, rest = null;
        try {
            android.net.Uri u = android.net.Uri.parse(real);
            String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.US);
            if ("raw.githubusercontent.com".equals(host)) {
                List<String> seg = u.getPathSegments();
                if (seg.size() >= 4) { owner = seg.get(0); repo = seg.get(1); branch = seg.get(2); rest = android.text.TextUtils.join("/", seg.subList(3, seg.size())); }
            } else if ("github.com".equals(host)) {
                List<String> seg = u.getPathSegments();
                if (seg.size() >= 5 && "raw".equals(seg.get(2))) {
                    owner = seg.get(0); repo = seg.get(1); branch = seg.get(3); rest = android.text.TextUtils.join("/", seg.subList(4, seg.size()));
                    real = "https://raw.githubusercontent.com/" + owner + "/" + repo + "/" + branch + "/" + rest;
                }
            }
        } catch (Exception ignored) {}
        if (owner != null && repo != null && branch != null && rest != null) {
            out.add("https://gcore.jsdelivr.net/gh/" + owner + "/" + repo + "@" + branch + "/" + rest);
            out.add("https://fastly.jsdelivr.net/gh/" + owner + "/" + repo + "@" + branch + "/" + rest);
            out.add("https://raw.gitmirror.com/" + owner + "/" + repo + "/" + branch + "/" + rest);
            out.add(real);
            String[] prefixes = {"https://gh-proxy.org/", "https://v4.gh-proxy.org/", "https://gh-proxy.com/", "https://ghfast.top/", "https://cdn.gh-proxy.org/"};
            for (String pre : prefixes) out.add(pre + real);
        } else {
            out.add(s);
            if (!real.equals(s)) out.add(real);
        }
        return new ArrayList<>(out);
    }

    public static int color(String hex) {
        return Color.parseColor(hex);
    }

    public static String readFile(File f) {
        if (f == null || !f.exists()) return null;
        try (FileInputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toString("UTF-8");
        } catch (Exception e) { return null; }
    }

    public static void writeFile(File f, byte[] data) {
        try (FileOutputStream out = new FileOutputStream(f)) { out.write(data); }
        catch (Exception ignored) {}
    }

    public static int verCmp(String a, String b) {
        String[] x = a == null || a.isEmpty() ? new String[0] : a.split("\\.");
        String[] y = b == null || b.isEmpty() ? new String[0] : b.split("\\.");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int p = i < x.length ? parseIntSafe(x[i]) : 0;
            int q = i < y.length ? parseIntSafe(y[i]) : 0;
            if (p != q) return p > q ? 1 : -1;
        }
        return 0;
    }

    private static int parseIntSafe(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; }
    }

    /** 把路径转成可展示的相对路径/来源名。 */
    public static String sourceHost(Context c) {
        String raw = Prefs.sourceUrl(c);
        String real = raw;
        int i = raw.indexOf("https://");
        if (i >= 0) {
            int j = raw.indexOf("https://", i + 8);
            if (j >= 0) real = raw.substring(j);
        }
        try {
            android.net.Uri u = android.net.Uri.parse(real);
            String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.US);
            List<String> seg = u.getPathSegments();
            if ((host.equals("github.com") || host.endsWith("githubusercontent.com")) && seg.size() >= 2)
                return seg.get(0) + "/" + seg.get(1);
            if (!host.isEmpty()) return host + (u.getPath() == null ? "" : u.getPath());
        } catch (Exception ignored) {}
        return real.length() > 8 ? real.substring(8) : raw;
    }
}
