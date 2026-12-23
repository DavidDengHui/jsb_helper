package com.ddh.jsbHelper;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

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
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import javax.crypto.Cipher;

/** 网络层：与 iOS 版一致的接口、请求头、token 规则和更新源容错竞速。 */
public final class Api {
    public static final String HOST = "https://mznb.app3w.cn";
    public static final String API_BASE = HOST + "/jsb-api/";
    public static final String PROJECT = "jsb-wap";
    public static final String CDN_KEY = "efGFKSRdVp2M38YpRxTP";
    public static final String PUB_B64 = "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQDRnErdKVEV6Z2GdIostCRIFyS3eOpmDTp3jBuy/tY9A4eM6+3zC8n6Z99uEUhsck0Psutpq/9zTOIxkKUXWMYUqe6vC0y6SOoDPCZmZsE3iRtYt3j64+2kOQG6Uiw7oKivxAwZkrxm93lcimF/Iah2huvwPZbNjbpCEZ+eCcvJ3wIDAQAB";
    public static final String DEFAULT_SOURCE = "https://raw.githubusercontent.com/DavidDengHui/jsb_update/main/source.json";
    public static final String PORT_IPA = "https://cdn.gh-proxy.org/https://github.com/DavidDengHui/jsb_update/releases/download/ios/jsb_ios_v1.1.1.111.ipa";
    public static final String HAP_URL = "https://cdn.gh-proxy.org/https://github.com/DavidDengHui/jsb_update/releases/download/hmos/jsb_hmos_v1.0.1.1000101.hap";
    public static final String DOWNLOAD_PAGE = "https://ndst.tmsweb.cn/download/DownloadApp";
    public static final String HARMONY_PAGE = "https://daviddenghui.github.io/jsb_update/";
    public static final String VERSION = "2.9.73";

    public interface Cb { void done(JSONObject json, Exception err); }
    public interface VerifyCb { void done(boolean ok, String owner); }
    public interface UploadCb { void done(String path, String msg); }
    public interface TasksCb { void done(JSONArray all, boolean err); }
    public interface ShareCb { void done(); }
    public interface ShareSetCb { void done(Set<Integer> have); }
    public interface ShareStateCb { void done(String url, Set<Integer> have); }
    public interface ShareMapCb { void done(Map<String, Set<Integer>> map); }
    public interface ShareBoolCb { void done(boolean full); }
    public interface TodayCb { void done(JSONObject stats, boolean ok); }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    public static final ExecutorService POOL = Executors.newFixedThreadPool(8);

    private Api() {}

    public static void main(Runnable r) { MAIN.post(r); }

    public static String rsaEncrypt(String text) {
        if (text == null || text.isEmpty()) return "";
        try {
            byte[] der = android.util.Base64.decode(PUB_B64, android.util.Base64.DEFAULT);
            PublicKey key = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
            Cipher ci = Cipher.getInstance("RSA/ECB/PKCS1Padding");
            ci.init(Cipher.ENCRYPT_MODE, key);
            return android.util.Base64.encodeToString(ci.doFinal(text.getBytes(StandardCharsets.UTF_8)), android.util.Base64.NO_WRAP);
        } catch (Exception e) { return ""; }
    }

    public static void get(Context c, String path, Cb cb) {
        req(c, path, "GET", null, null, false, cb);
    }

    public static void getFresh(String path, Cb cb) {
        req(App.get(), path, "GET", null, "__none__", false, cb);
    }

    public static void post(Context c, String path, JSONObject body, Cb cb) {
        req(c, path, "POST", body == null ? new JSONObject() : body, null, false, cb);
    }

    public static void silentPost(Context c, String path, JSONObject body, Cb cb) {
        req(c, path, "POST", body == null ? new JSONObject() : body, null, true, cb);
    }

    public static void postLogin(Context c, String path, JSONObject body, String captchaToken, Cb cb) {
        req(c, path, "POST", body, captchaToken == null || captchaToken.isEmpty() ? "__none__" : captchaToken, false, cb);
    }

    public static void getWithToken(Context c, String path, String token, boolean quiet, Cb cb) {
        if (token == null || token.isEmpty()) { if (cb != null) cb.done(null, new IOException("token 为空")); return; }
        req(c, path, "GET", null, token, quiet, cb);
    }

    public static void postWithToken(Context c, String path, JSONObject body, String token, boolean quiet, Cb cb) {
        if (token == null || token.isEmpty()) { if (cb != null) cb.done(null, new IOException("token 为空")); return; }
        req(c, path, "POST", body, token, quiet, cb);
    }

    /** 通用 JSON 请求；tokenOverride 为 "__none__" 时不带 token 头。 */
    public static void req(Context c, String path, String method, JSONObject body, String tokenOverride, boolean quiet, Cb cb) {
        final Context ctx = c.getApplicationContext();
        final String usedTk;
        if ("__none__".equals(tokenOverride)) usedTk = "";
        else if (tokenOverride != null && !tokenOverride.isEmpty()) usedTk = tokenOverride;
        else usedTk = Prefs.token(ctx);
        POOL.execute(() -> {
            JSONObject j = null;
            Exception err = null;
            HttpURLConnection conn = null;
            try {
                String full = path.startsWith("http") ? path : API_BASE + path;
                conn = (HttpURLConnection) new URL(full).openConnection();
                conn.setRequestMethod(method == null ? "GET" : method);
                conn.setConnectTimeout(25000);
                conn.setReadTimeout(25000);
                conn.setUseCaches(false);
                conn.setRequestProperty("project", PROJECT);
                conn.setRequestProperty("ReqId", UUID.randomUUID().toString());
                if (!usedTk.isEmpty()) conn.setRequestProperty("token", usedTk);
                if (body != null) {
                    conn.setDoOutput(true);
                    conn.setRequestProperty("Content-Type", "application/json;charset=UTF-8");
                    byte[] out = body.toString().getBytes(StandardCharsets.UTF_8);
                    try (OutputStream os = conn.getOutputStream()) { os.write(out); }
                }
                int code = conn.getResponseCode();
                InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
                String text = in == null ? "" : readAll(in);
                if (text.isEmpty()) err = new IOException("返回异常");
                else {
                    try { j = new JSONObject(text); }
                    catch (Exception pe) { err = new IOException("返回异常"); }
                }
            } catch (Exception e) {
                err = e;
            } finally {
                if (conn != null) conn.disconnect();
            }
            final JSONObject rj = j;
            final Exception re = err;
            MAIN.post(() -> {
                if (rj != null && Util.i(rj, "code") == -2) {
                    boolean cur = usedTk.equals(Prefs.token(ctx));
                    if (cur && !quiet) App.logout(ctx);
                }
                if (cb != null) cb.done(rj, re);
            });
        });
    }

    public static void postForm(Context c, String path, JSONObject body, Cb cb) {
        final Context ctx = c.getApplicationContext();
        final String usedTk = Prefs.token(ctx);
        POOL.execute(() -> {
            JSONObject j = null;
            Exception err = null;
            HttpURLConnection conn = null;
            try {
                StringBuilder sb = new StringBuilder();
                if (body != null) {
                    Iterator<String> it = body.keys();
                    while (it.hasNext()) {
                        String k = it.next();
                        String v = Util.s(body, k);
                        if (sb.length() > 0) sb.append('&');
                        sb.append(URLEncoder.encode(k, "UTF-8")).append('=').append(URLEncoder.encode(v, "UTF-8"));
                    }
                }
                conn = (HttpURLConnection) new URL(API_BASE + path).openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(25000);
                conn.setReadTimeout(25000);
                conn.setUseCaches(false);
                conn.setDoOutput(true);
                conn.setRequestProperty("project", PROJECT);
                conn.setRequestProperty("ReqId", UUID.randomUUID().toString());
                if (!usedTk.isEmpty()) conn.setRequestProperty("token", usedTk);
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                try (OutputStream os = conn.getOutputStream()) { os.write(sb.toString().getBytes(StandardCharsets.UTF_8)); }
                int code = conn.getResponseCode();
                InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
                String text = in == null ? "" : readAll(in);
                if (text.isEmpty()) err = new IOException("返回异常");
                else {
                    try { j = new JSONObject(text); } catch (Exception pe) { err = new IOException("返回异常"); }
                }
            } catch (Exception e) { err = e; }
            finally { if (conn != null) conn.disconnect(); }
            final JSONObject rj = j;
            final Exception re = err;
            MAIN.post(() -> {
                if (rj != null && Util.i(rj, "code") == -2) App.logout(ctx);
                if (cb != null) cb.done(rj, re);
            });
        });
    }

    public static void verify(Context c, String tk, VerifyCb cb) {
        verifyTry(c, tk, 0, cb);
    }

    private static void verifyTry(Context c, String tk, int attempt, VerifyCb cb) {
        if (tk == null || tk.isEmpty()) { cb.done(false, ""); return; }
        JSONObject b = new JSONObject();
        try { b.put("pageNo", 1).put("pageSize", 1); } catch (Exception ignored) {}
        req(c, "integralController/wapreq/myIntegralRecords", "POST", b, tk, true, (j, e) -> {
            if (j != null && Util.i(j, "code") == 1) {
                JSONArray l = Util.arr(Util.obj(j, "data"), "list");
                String owner = l.length() > 0 && l.optJSONObject(0) != null ? Util.s(l.optJSONObject(0), "userId") : "";
                cb.done(true, owner);
                return;
            }
            if (attempt < 1) MAIN.postDelayed(() -> verifyTry(c, tk, attempt + 1, cb), 800);
            else cb.done(false, "");
        });
    }

    /** 图片上传：multipart，字段 file/type=img/formSource=1。 */
    public static void uploadImage(Context c, byte[] data, UploadCb cb) {
        final Context ctx = c.getApplicationContext();
        POOL.execute(() -> {
            String path = null, msg = null;
            HttpURLConnection conn = null;
            try {
                String boundary = "----nb" + Util.randStr(16);
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                write(bo, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"image.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n");
                bo.write(data);
                write(bo, "\r\n");
                write(bo, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"type\"\r\n\r\nimg\r\n");
                write(bo, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"formSource\"\r\n\r\n1\r\n");
                write(bo, "--" + boundary + "--\r\n");
                conn = (HttpURLConnection) new URL(HOST + "/jsb-api/upload/file").openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(120000);
                conn.setReadTimeout(120000);
                conn.setDoOutput(true);
                conn.setRequestProperty("project", PROJECT);
                conn.setRequestProperty("ReqId", UUID.randomUUID().toString());
                String tk = Prefs.token(ctx);
                if (!tk.isEmpty()) conn.setRequestProperty("token", tk);
                conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
                try (OutputStream os = conn.getOutputStream()) { os.write(bo.toByteArray()); }
                int code = conn.getResponseCode();
                InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
                String text = in == null ? "" : readAll(in);
                JSONObject j = null;
                try { j = new JSONObject(text); } catch (Exception ignored) {}
                JSONObject d = Util.obj(j, "data");
                path = Util.s(d, "filePath");
                if (path.isEmpty()) path = Util.s(d, "url");
                if (j == null || Util.i(j, "code") != 1 || path.isEmpty()) {
                    msg = Util.s(j, "message");
                    if (msg.isEmpty()) msg = "上传失败";
                    path = null;
                }
            } catch (Exception e) {
                msg = e.getMessage() == null ? "上传失败" : e.getMessage();
            } finally { if (conn != null) conn.disconnect(); }
            final String fp = path, fm = msg;
            MAIN.post(() -> cb.done(fp, fm));
        });
    }

    private static void write(ByteArrayOutputStream bo, String s) {
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        bo.write(b, 0, b.length);
    }

    private static String readAll(InputStream in) throws IOException {
        try (InputStream i = in) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = i.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toString("UTF-8");
        }
    }

    // ---------- 头条列表 ----------
    public static String[] rangeTimes(String filter, String cs, String ce) {
        if ("custom".equals(filter) && cs != null && !cs.isEmpty() && ce != null && !ce.isEmpty())
            return new String[]{cs + " 00:00:00", ce + " 23:59:59"};
        int n = 1;
        if ("3".equals(filter)) n = 3; else if ("7".equals(filter)) n = 7; else if ("30".equals(filter)) n = 30;
        Calendar cal = Calendar.getInstance();
        Date now = new Date();
        cal.setTime(now);
        cal.add(Calendar.DAY_OF_YEAR, -(n - 1));
        return new String[]{Util.fmtDate(cal.getTime()) + " 00:00:00", Util.fmtDate(now) + " 23:59:59"};
    }

    public static void fetchAllTasks(Context c, String q, String filter, String cs, String ce, TasksCb cb) {
        final JSONArray all = new JSONArray();
        final boolean[] err = {false};
        final String fl = filter == null || filter.isEmpty() ? "live" : filter;
        stepFetchTasks(c, all, err, q == null ? "" : q, fl, cs, ce, 1, 0, cb);
    }

    private static void stepFetchTasks(Context c, JSONArray all, boolean[] err, String q, String fl, String cs, String ce,
                                       int page, int guard, TasksCb cb) {
        if (guard > 8) { cb.done(all, err[0]); return; }
        JSONObject b = new JSONObject();
        try {
            b.put("title", q);
            b.put("pageNo", page);
            b.put("pageSize", 50);
            if ("live".equals(fl)) b.put("serviceId", "1");
            else {
                b.put("serviceId", "");
                String[] r = rangeTimes(fl, cs, ce);
                b.put("start_time", r[0]);
                b.put("end_time", r[1]);
            }
        } catch (Exception ignored) {}
        post(c, "wechatShareTask/wapreq/list", b, (j, e) -> {
            if (e != null || j == null || Util.i(j, "code") != 1) err[0] = true;
            JSONArray list = Util.arr(Util.obj(j, "data"), "list");
            for (int i = 0; i < list.length(); i++) all.put(list.opt(i));
            if (list.length() < 50) cb.done(all, err[0]);
            else stepFetchTasks(c, all, err, q, fl, cs, ce, page + 1, guard + 1, cb);
        });
    }

    /** 分享：先取 shareUrl，再用微信/微博/Safari 三个 UA 依次访问（同 iOS 版）。 */
    public static void scoreShare(Context c, String sid, ShareCb done) {
        if (sid == null || sid.isEmpty()) { done.done(); return; }
        JSONObject b = new JSONObject();
        try {
            b.put("wechat_share_task_id", sid);
            b.put("user_id", Util.s(Prefs.user(c), "userId"));
        } catch (Exception ignored) {}
        post(c, "wechatShareTask/getShareInfo", b, (j, e) -> {
            String u = Util.s(Util.obj(j, "data"), "shareUrl");
            if (u.isEmpty()) { done.done(); return; }
            POOL.execute(() -> {
                String[] uas = {
                        "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148 MicroMessenger/8.0.50",
                        "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148 Weibo (iPhone; iPhone OS 18_0; zh_CN)",
                        "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1"
                };
                for (String ua : uas) {
                    HttpURLConnection conn = null;
                    try {
                        conn = (HttpURLConnection) new URL(u).openConnection();
                        conn.setConnectTimeout(20000);
                        conn.setReadTimeout(20000);
                        conn.setRequestProperty("User-Agent", ua);
                        conn.getResponseCode();
                        InputStream in = conn.getInputStream();
                        if (in != null) in.close();
                    } catch (Exception ignored) {
                    } finally { if (conn != null) conn.disconnect(); }
                    try { Thread.sleep(400); } catch (InterruptedException ignored) { break; }
                }
                MAIN.post(done::done);
            });
        });
    }


    // ---------- 分享渠道（560 微信 / 561 微博 / 565 其他渠道，各 1 分） ----------
    public static final String SHARE_WECHAT_UA = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148 MicroMessenger/8.0.50";
    public static final String SHARE_WEIBO_UA = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148 Weibo (iPhone13,2__weibo__14.1.0__iphone__os18.0)";

    public static String shareChannelName(int t) {
        if (t == 560) return "微信";
        if (t == 561) return "微博";
        if (t == 565) return "其他渠道";
        return "";
    }

    public static boolean shareFull(Set<Integer> have) {
        return have != null && have.contains(560) && have.contains(561) && have.contains(565);
    }

    public static List<Integer> shareMissing(Set<Integer> have) {
        List<Integer> a = new ArrayList<>();
        if (have == null || !have.contains(560)) a.add(560);
        if (have == null || !have.contains(561)) a.add(561);
        if (have == null || !have.contains(565)) a.add(565);
        return a;
    }

    public static String shareMissingText(Set<Integer> have) {
        StringBuilder sb = new StringBuilder();
        for (int t : shareMissing(have)) {
            if (sb.length() > 0) sb.append("、");
            sb.append(shareChannelName(t));
        }
        return sb.toString();
    }

    /** 查单篇头条已获得的分享渠道（560/561/565），按积分流水倒序翻页。 */
    public static void shareTypesFor(Context c, String sid, ShareSetCb cb) {
        shareTypesPage(c, sid, 1, 0, new HashSet<>(), false, cb);
    }

    private static void shareTypesPage(Context c, String sid, int page, int guard, Set<Integer> have, boolean found, ShareSetCb cb) {
        if (guard > 15) { cb.done(have); return; }
        JSONObject b = new JSONObject();
        try { b.put("pageNo", page).put("pageSize", 200); } catch (Exception ignored) {}
        post(c, "integralController/wapreq/myIntegralRecords", b, (j, e) -> {
            if (e != null || j == null || Util.i(j, "code") != 1) { cb.done(have); return; }
            JSONObject d = Util.obj(j, "data");
            JSONArray list = Util.arr(d, "list");
            if (list.length() == 0) { cb.done(have); return; }
            String lastSid = "";
            boolean f = found;
            for (int i = 0; i < list.length(); i++) {
                JSONObject r = list.optJSONObject(i);
                if (r == null) continue;
                String rs = Util.s(r, "wechatShareTaskId");
                lastSid = rs;
                if (!sid.equals(rs)) continue;
                int t = Util.i(r, "integralSourceType");
                if (t >= 560 && t <= 565) { have.add(t); f = true; }
            }
            int total = Util.i(d, "total");
            if ((f && !lastSid.equals(sid)) || list.length() < 200 || (total > 0 && page * 200 >= total)) {
                cb.done(have); return;
            }
            shareTypesPage(c, sid, page + 1, guard + 1, have, f, cb);
        });
    }

    /** 取单篇落地页地址 + 已获得渠道。 */
    public static void shareFetchState(Context c, String sid, ShareStateCb cb) {
        if (sid == null || sid.isEmpty()) { cb.done(null, null); return; }
        JSONObject b = new JSONObject();
        try {
            b.put("wechat_share_task_id", sid);
            b.put("user_id", Util.s(Prefs.user(c), "userId"));
        } catch (Exception ignored) {}
        post(c, "wechatShareTask/getShareInfo", b, (j, e) -> {
            String u = Util.s(Util.obj(j, "data"), "shareUrl");
            if (u.isEmpty()) { cb.done(null, null); return; }
            shareTypesFor(c, sid, have -> cb.done(u, have));
        });
    }

    /** 用指定 UA 打开落地页，延迟 1.2s 后回调。 */
    private static void shareOpenUrl(String u, String ua, Runnable next) {
        POOL.execute(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(u).openConnection();
                conn.setConnectTimeout(20000); conn.setReadTimeout(20000);
                conn.setRequestProperty("User-Agent", ua);
                conn.setRequestProperty("Referer", "https://ndst.tmsweb.cn/jsb-wap/");
                conn.getResponseCode();
                InputStream in = conn.getInputStream(); if (in != null) in.close();
            } catch (Exception ignored) {
            } finally { if (conn != null) conn.disconnect(); }
            try { Thread.sleep(1200); } catch (InterruptedException ignored) {}
            MAIN.post(next);
        });
    }

    /** 按单一渠道打一枪，绝不连带其它渠道。 */
    public static void shareHitChannel(Context c, String sid, String url, int type, Runnable next) {
        if (type == 560) { shareOpenUrl(url, SHARE_WECHAT_UA, next); return; }
        if (type == 561) { shareOpenUrl(url, SHARE_WEIBO_UA, next); return; }
        if (type == 565) {
            get(c, "wechatShareTask/share?wechatShareId=" + Uri_encode(sid) + "&isLoad=false", (j, e) -> MAIN.post(next));
            return;
        }
        MAIN.post(next);
    }

    private static String Uri_encode(String s) { try { return java.net.URLEncoder.encode(s == null ? "" : s, "UTF-8"); } catch (Exception e) { return ""; } }

    public static void shareSendTypes(Context c, String sid, String url, List<Integer> types, Runnable next) {
        if (types == null || types.isEmpty()) { MAIN.post(next); return; }
        final int t = types.get(0);
        final List<Integer> rest = new ArrayList<>(types.subList(1, types.size()));
        shareHitChannel(c, sid, url, t, () -> {
            if (rest.isEmpty()) { next.run(); return; }
            MAIN.postDelayed(() -> shareSendTypes(c, sid, url, rest, next), 800);
        });
    }

    /** 只补缺的渠道；全部发完后等待 1.5s 重新查流水。 */
    public static void sharePushMissing(Context c, String sid, String url, Set<Integer> have, ShareSetCb after) {
        List<Integer> miss = shareMissing(have);
        if (miss.isEmpty()) { after.done(new HashSet<>(have)); return; }
        shareSendTypes(c, sid, url, miss, () -> MAIN.postDelayed(() -> shareTypesFor(c, sid, after), 1500));
    }

    public static void scoreShareWithHave(Context c, String sid, Set<Integer> have, ShareBoolCb done) {
        if (sid == null || sid.isEmpty()) { done.done(false); return; }
        JSONObject b = new JSONObject();
        try {
            b.put("wechat_share_task_id", sid);
            b.put("user_id", Util.s(Prefs.user(c), "userId"));
        } catch (Exception ignored) {}
        post(c, "wechatShareTask/getShareInfo", b, (j, e) -> {
            String u = Util.s(Util.obj(j, "data"), "shareUrl");
            if (u.isEmpty()) { done.done(false); return; }
            sharePushMissing(c, sid, u, have, after -> done.done(shareFull(after)));
        });
    }

    /** 拉积分流水，一次性算出每篇文章已获得的分享渠道，用于一键分享前全量检测。 */
    public static void fetchShareStateMap(Context c, ShareMapCb cb) {
        Map<String, Set<Integer>> m = new HashMap<>();
        fetchShareStatePage(c, 1, 0, m, cb);
    }

    private static void fetchShareStatePage(Context c, int page, int guard, Map<String, Set<Integer>> m, ShareMapCb cb) {
        if (guard > 12) { cb.done(m); return; }
        JSONObject b = new JSONObject();
        try { b.put("pageNo", page).put("pageSize", 200); } catch (Exception ignored) {}
        post(c, "integralController/wapreq/myIntegralRecords", b, (j, e) -> {
            if (e != null || j == null || Util.i(j, "code") != 1) { cb.done(m); return; }
            JSONObject d = Util.obj(j, "data");
            JSONArray list = Util.arr(d, "list");
            for (int i = 0; i < list.length(); i++) {
                JSONObject r = list.optJSONObject(i);
                if (r == null) continue;
                String tid = Util.s(r, "wechatShareTaskId");
                int t = Util.i(r, "integralSourceType");
                if (tid.isEmpty() || t < 560 || t > 565) continue;
                Set<Integer> set = m.get(tid);
                if (set == null) { set = new HashSet<>(); m.put(tid, set); }
                set.add(t);
            }
            int total = Util.i(d, "total");
            if (list.length() < 200 || (total > 0 && page * 200 >= total)) { cb.done(m); return; }
            fetchShareStatePage(c, page + 1, guard + 1, m, cb);
        });
    }

    /** 今日积分汇总：只统计正积分；分享 1/16/17，评论 4/9，点赞 5/21。 */
    public static void fetchTodayPoints(Context c, TodayCb cb) {
        final String today = Util.fmtDate(new java.util.Date());
        final JSONObject stats = new JSONObject();
        try { stats.put("date", today).put("userId", Util.s(Prefs.user(c), "userId")).put("total", 0).put("share", 0).put("comment", 0).put("like", 0); } catch (Exception ignored) {}
        todayPage(c, 1, 0, stats, today, cb);
    }

    private static void todayPage(Context c, int page, int guard, JSONObject stats, String today, TodayCb cb) {
        if (guard > 10) { cb.done(stats, true); return; }
        JSONObject b = new JSONObject();
        try { b.put("pageNo", page).put("pageSize", 100); } catch (Exception ignored) {}
        post(c, "integralController/wapreq/myIntegralRecords", b, (j, e) -> {
            if (e != null || j == null || Util.i(j, "code") != 1) { cb.done(null, false); return; }
            JSONObject d = Util.obj(j, "data");
            JSONArray list = Util.arr(d, "list");
            if (list.length() == 0) { cb.done(stats, true); return; }
            boolean older = false;
            try {
                int total = Util.i(stats, "total"), share = Util.i(stats, "share"), comment = Util.i(stats, "comment"), like = Util.i(stats, "like");
                for (int i = 0; i < list.length(); i++) {
                    JSONObject r = list.optJSONObject(i);
                    if (r == null) continue;
                    String ct = Util.s(r, "createTime");
                    if (ct.length() >= 10) {
                        String day = ct.substring(0, 10);
                        if (day.compareTo(today) < 0) { older = true; break; }
                        if (!day.equals(today)) continue;
                    }
                    int pts = Util.i(r, "integral");
                    if (pts <= 0) continue;
                    int t = Util.i(r, "integralType");
                    total += pts;
                    if (t == 1 || t == 16 || t == 17) share += pts;
                    else if (t == 4 || t == 9) comment += pts;
                    else if (t == 5 || t == 21) like += pts;
                }
                stats.put("total", total).put("share", share).put("comment", comment).put("like", like);
            } catch (Exception ignored) {}
            int dataTotal = Util.i(d, "total");
            if (older || list.length() < 100 || (dataTotal > 0 && page * 100 >= dataTotal)) { cb.done(stats, true); return; }
            todayPage(c, page + 1, guard + 1, stats, today, cb);
        });
    }

    // ---------- 更新源 ----------
    public static void loadSource(Context c, Cb cb) {
        String base = Prefs.sourceUrl(c);
        List<String> first = expandProxies(base);
        List<String> errs = Collections.synchronizedList(new ArrayList<>());
        race(first, 6, errs, (j, e) -> {
            if (j != null) { cb.done(j, null); return; }
            List<String> mirrors = mirrors(base);
            if (mirrors.isEmpty()) { cb.done(null, e); return; }
            race(mirrors, 8, errs, cb);
        });
    }

    public static void loadSourceUrl(Context c, String url, Cb cb) {
        JSONObject j = httpJson(url, 15);
        if (sourceLike(j)) cb.done(j, null);
        else cb.done(null, new IOException("返回内容不是有效的源文件"));
    }

    private static void race(List<String> urls, int limitSec, List<String> errs, Cb cb) {
        if (urls.isEmpty()) { cb.done(null, new IOException("所有线路都没有响应")); return; }
        AtomicBoolean ended = new AtomicBoolean(false);
        AtomicInteger left = new AtomicInteger(urls.size());
        Runnable lose = () -> {
            if (!ended.compareAndSet(false, true)) return;
            String d;
            synchronized (errs) { d = errs.isEmpty() ? "所有线路都没有响应" : android.text.TextUtils.join("\n", errs); }
            MAIN.post(() -> cb.done(null, new IOException(d)));
        };
        for (String u : urls) {
            POOL.execute(() -> {
                JSONObject j = httpJson(u, limitSec);
                if (sourceLike(j)) {
                    if (ended.compareAndSet(false, true)) MAIN.post(() -> cb.done(j, null));
                } else {
                    try {
                        android.net.Uri x = android.net.Uri.parse(u);
                        synchronized (errs) { errs.add((x.getHost() == null ? u : x.getHost()) + " · 返回内容不是有效的源文件"); }
                    } catch (Exception ignored) {}
                    if (left.decrementAndGet() == 0) lose.run();
                }
            });
        }
        MAIN.postDelayed(lose, limitSec * 1000L + 500);
    }

    private static JSONObject httpJson(String u, int timeoutSec) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(u).openConnection();
            conn.setConnectTimeout(timeoutSec * 1000);
            conn.setReadTimeout(timeoutSec * 1000);
            conn.setUseCaches(false);
            conn.setRequestProperty("Cache-Control", "no-cache");
            int code = conn.getResponseCode();
            InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            if (in == null) return null;
            String text = readAll(in);
            return new JSONObject(text);
        } catch (Exception e) { return null; }
        finally { if (conn != null) conn.disconnect(); }
    }

    public static boolean sourceLike(JSONObject j) {
        if (j == null) return false;
        JSONArray a = j.optJSONArray("apps");
        if (a != null && a.length() > 0) return true;
        return !Util.s(j, "version").isEmpty();
    }

    public static List<String> expandProxies(String base) {
        List<String> a = new ArrayList<>();
        a.add(base);
        String host = "";
        try { host = String.valueOf(new URL(base).getHost()).toLowerCase(Locale.US); } catch (Exception ignored) {}
        boolean gh = host.equals("github.com") || host.equals("raw.githubusercontent.com")
                || host.endsWith(".githubusercontent.com") || host.equals("gist.githubusercontent.com");
        if (gh) {
            String[] prefixes = {"https://gh-proxy.org/", "https://v4.gh-proxy.org/", "https://v6.gh-proxy.org/",
                    "https://cdn.gh-proxy.org/", "https://gh-proxy.com/", "https://ghfast.top/", "https://ghproxy.net/"};
            for (String p : prefixes) a.add(p + base);
        }
        return a;
    }

    public static List<String> mirrors(String base) {
        List<String> a = new ArrayList<>();
        try {
            URL u = new URL(base);
            if (!"raw.githubusercontent.com".equalsIgnoreCase(u.getHost())) return a;
            String[] seg = u.getPath().split("/");
            List<String> s = new ArrayList<>();
            for (String x : seg) if (!x.isEmpty()) s.add(x);
            if (s.size() < 4) return a;
            String o = s.get(0), r = s.get(1), b = s.get(2);
            StringBuilder path = new StringBuilder();
            for (int i = 3; i < s.size(); i++) { if (i > 3) path.append('/'); path.append(s.get(i)); }
            a.add("https://raw.gitmirror.com/" + o + "/" + r + "/" + b + "/" + path);
            a.add("https://fastly.jsdelivr.net/gh/" + o + "/" + r + "@" + b + "/" + path);
            a.add("https://gcore.jsdelivr.net/gh/" + o + "/" + r + "@" + b + "/" + path);
        } catch (Exception ignored) {}
        return a;
    }
}
