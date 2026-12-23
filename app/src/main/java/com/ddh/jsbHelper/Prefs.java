package com.ddh.jsbHelper;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** 本地存储：会话、多账号、密码（Android Keystore 加密）、缓存与偏好。 */
public final class Prefs {
    private static final String SP = "nb";
    private static final String KEY_ALIAS = "jsb_helper_pwd_key";

    private Prefs() {}

    public static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(SP, Context.MODE_PRIVATE);
    }

    public static String str(Context c, String k, String def) {
        String v = sp(c).getString(k, null);
        return v == null ? def : v;
    }

    public static void put(Context c, String k, String v) {
        SharedPreferences.Editor e = sp(c).edit();
        if (v == null) e.remove(k); else e.putString(k, v);
        e.apply();
    }

    public static boolean bool(Context c, String k, boolean def) {
        return sp(c).getBoolean(k, def);
    }

    public static void putBool(Context c, String k, boolean v) {
        sp(c).edit().putBoolean(k, v).apply();
    }

    public static int integer(Context c, String k, int def) {
        return sp(c).getInt(k, def);
    }

    public static void putInt(Context c, String k, int v) {
        sp(c).edit().putInt(k, v).apply();
    }

    public static JSONObject copy(JSONObject o) {
        if (o == null) return new JSONObject();
        try { return new JSONObject(o.toString()); } catch (Exception e) { return new JSONObject(); }
    }

    // ---------- 会话 ----------
    public static JSONObject user(Context c) {
        String s = str(c, "nb.user", null);
        if (s != null) {
            try { return new JSONObject(s); } catch (Exception ignored) {}
        }
        return new JSONObject();
    }

    public static String token(Context c) {
        String t = Util.s(user(c), "token");
        if (!t.isEmpty()) return t;
        return str(c, "nb.token", "");
    }

    public static void setSession(Context c, JSONObject u, String token) {
        JSONObject m = copy(u);
        try {
            if (token != null && !token.isEmpty()) m.put("token", token);
            else m.remove("token");
        } catch (Exception ignored) {}
        SharedPreferences.Editor e = sp(c).edit();
        e.putString("nb.user", m.toString());
        if (token != null && !token.isEmpty()) e.putString("nb.token", token);
        else e.remove("nb.token");
        e.apply();
    }

    public static void setToken(Context c, String t) {
        setSession(c, user(c), t);
    }

    public static void clearSession(Context c) {
        sp(c).edit().remove("nb.user").remove("nb.token").apply();
    }

    public static String sessKey(Context c) {
        return token(c) + "|" + Util.s(user(c), "userId");
    }

    // ---------- 多账号 ----------
    public static String acctUserName(JSONObject d) {
        if (d == null) return "";
        for (String k : new String[]{"username", "userName", "account", "telephone", "phone", "phoneNum"}) {
            String v = Util.s(d, k);
            if (!v.isEmpty()) return v;
        }
        return "";
    }

    public static String acctKeyOf(JSONObject r) {
        String uid = Util.s(r, "userId");
        if (!uid.isEmpty()) return uid;
        String un = acctUserName(r);
        if (!un.isEmpty()) return "u:" + un;
        String tk = Util.s(r, "token");
        if (!tk.isEmpty()) return "t:" + tk;
        return "";
    }

    public static JSONArray acctOrder(Context c) {
        try { return new JSONArray(str(c, "nb.acctorder", "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    private static void setAcctOrder(Context c, JSONArray a) {
        put(c, "nb.acctorder", a.toString());
    }

    public static JSONObject acctGet(Context c, String key) {
        if (key == null || key.isEmpty()) return null;
        String s = str(c, "nb.acc." + key, null);
        if (s == null) return null;
        try { return new JSONObject(s); } catch (Exception e) { return null; }
    }

    public static void acctSync(Context c, JSONObject u) {
        String tk = Util.s(u, "token");
        String uid = Util.s(u, "userId");
        String un = acctUserName(u);
        if (tk.isEmpty() || (uid.isEmpty() && un.isEmpty())) return;
        JSONObject rec = new JSONObject();
        try {
            if (!uid.isEmpty()) rec.put("userId", uid);
            rec.put("token", tk);
            rec.put("username", un);
            rec.put("name", Util.s(u, "name"));
            rec.put("telephone", Util.s(u, "telephone"));
        } catch (Exception ignored) {}
        String key = acctKeyOf(rec);
        if (key.isEmpty()) return;
        SharedPreferences.Editor e = sp(c).edit();
        e.putString("nb.acc." + key, rec.toString());
        if (!uid.isEmpty() && !un.isEmpty()) {
            String legacy = "u:" + un;
            if (!legacy.equals(key) && sp(c).contains("nb.acc." + legacy)) e.remove("nb.acc." + legacy);
        }
        e.apply();
        JSONArray o = acctOrder(c);
        JSONArray n = new JSONArray();
        n.put(key);
        for (int i = 0; i < o.length(); i++) {
            String x = o.optString(i);
            if (!x.equals(key) && !( !uid.isEmpty() && !un.isEmpty() && x.equals("u:" + un))) n.put(x);
        }
        setAcctOrder(c, n);
    }

    public static List<JSONObject> acctList(Context c) {
        List<JSONObject> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        JSONArray ord = acctOrder(c);
        for (int i = 0; i < ord.length(); i++) {
            String k = ord.optString(i);
            JSONObject d = acctGet(c, k);
            if (d != null) { out.add(d); seen.add(k); }
        }
        for (String key : sp(c).getAll().keySet()) {
            if (!key.startsWith("nb.acc.")) continue;
            String k = key.substring(7);
            if (seen.contains(k)) continue;
            JSONObject d = acctGet(c, k);
            if (d != null) { out.add(d); seen.add(k); }
        }
        return out;
    }

    public static void acctDrop(Context c, String key) {
        if (key == null || key.isEmpty()) return;
        SharedPreferences.Editor e = sp(c).edit();
        JSONArray o = acctOrder(c), n = new JSONArray();
        for (int i = 0; i < o.length(); i++) {
            String k = o.optString(i);
            JSONObject r = acctGet(c, k);
            boolean hit = k.equals(key);
            if (!hit && r != null) hit = key.equals(Util.s(r, "userId")) || key.equals(acctUserName(r));
            if (hit) e.remove("nb.acc." + k); else n.put(k);
        }
        e.apply();
        setAcctOrder(c, n);
    }

    public static JSONObject idMap(Context c) {
        try { return new JSONObject(str(c, "nb.idmap", "{}")); }
        catch (Exception e) { return new JSONObject(); }
    }

    public static void mapId(Context c, String uid, String username, String name) {
        if (uid == null || uid.isEmpty()) return;
        try {
            JSONObject m = idMap(c);
            JSONObject e = m.optJSONObject(uid);
            if (e == null) e = new JSONObject();
            if (username != null && !username.isEmpty()) e.put("u", username);
            if (name != null && !name.isEmpty()) e.put("n", name);
            m.put(uid, e);
            put(c, "nb.idmap", m.toString());
        } catch (Exception ignored) {}
    }

    /** 自愈：补写当前登录账号，不删除任何账号记录。 */
    public static void repairAccounts(Context c) {
        JSONObject cu = user(c);
        String tk = token(c);
        if (tk.isEmpty()) return;
        JSONObject u = copy(cu);
        try { u.put("token", tk); } catch (Exception ignored) {}
        if (Util.s(u, "userId").isEmpty() && acctUserName(u).isEmpty()) return;
        mapId(c, Util.s(u, "userId"), acctUserName(u), Util.s(u, "name"));
        acctSync(c, u);
    }

    // ---------- 密码（Keystore AES-GCM） ----------
    private static SecretKey pwdKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(KEY_ALIAS)) return (SecretKey) ks.getKey(KEY_ALIAS, null);
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build());
        return kg.generateKey();
    }

    public static void savePassword(Context c, String acct, String pwd) {
        if (acct == null || acct.isEmpty() || pwd == null || pwd.isEmpty()) return;
        try {
            Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
            ci.init(Cipher.ENCRYPT_MODE, pwdKey());
            byte[] iv = ci.getIV(), enc = ci.doFinal(pwd.getBytes(StandardCharsets.UTF_8));
            String val = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(enc, Base64.NO_WRAP);
            put(c, "nb.pwd." + acct, val);
        } catch (Exception ignored) {}
    }

    public static String getPassword(Context c, String acct) {
        if (acct == null || acct.isEmpty()) return null;
        String val = str(c, "nb.pwd." + acct, null);
        if (val == null) return null;
        try {
            String[] p = val.split(":");
            Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
            ci.init(Cipher.DECRYPT_MODE, pwdKey(), new GCMParameterSpec(128, Base64.decode(p[0], Base64.NO_WRAP)));
            return new String(ci.doFinal(Base64.decode(p[1], Base64.NO_WRAP)), StandardCharsets.UTF_8);
        } catch (Exception e) { return null; }
    }

    public static void delPassword(Context c, String acct) {
        if (acct != null && !acct.isEmpty()) sp(c).edit().remove("nb.pwd." + acct).apply();
    }

    public static List<String> passwordAccounts(Context c) {
        List<String> out = new ArrayList<>();
        for (String k : sp(c).getAll().keySet()) if (k.startsWith("nb.pwd.")) out.add(k.substring(7));
        return out;
    }

    // ---------- 手机号 ----------
    private static String phoneKey(Context c) {
        JSONObject u = user(c);
        String k = Util.s(u, "userId");
        if (k.isEmpty()) k = Util.s(u, "userName");
        if (k.isEmpty()) k = Util.s(u, "username");
        return k.isEmpty() ? "" : "nb.phone." + k;
    }

    public static void savePhone(Context c, String p) {
        String k = phoneKey(c);
        if (k.isEmpty() || p == null || p.length() != 11 || p.contains("*")) return;
        put(c, k, p);
    }

    public static String phoneShow(Context c) {
        String p = Util.s(user(c), "telephone");
        if (p.length() == 11 && !p.contains("*")) { savePhone(c, p); return p; }
        String k = phoneKey(c);
        String full = k.isEmpty() ? "" : str(c, k, "");
        if (full.length() == 11) return full;
        return p.isEmpty() ? "—" : p;
    }

    // ---------- 缓存（按账号隔离，24 小时有效） ----------
    private static File cacheFile(Context c, String name) {
        String uid = Util.s(user(c), "userId");
        return new File(c.getCacheDir(), "nb_" + name + "_" + (uid.isEmpty() ? "guest" : uid) + ".json");
    }

    public static void saveCache(Context c, String name, Object v) {
        try {
            JSONObject o = new JSONObject();
            o.put("t", System.currentTimeMillis() / 1000);
            o.put("v", v);
            Util.writeFile(cacheFile(c, name), o.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {}
    }

    public static Object loadCache(Context c, String name) {
        try {
            String s = Util.readFile(cacheFile(c, name));
            if (s == null) return null;
            JSONObject o = new JSONObject(s);
            long t = o.optLong("t", 0);
            if (System.currentTimeMillis() / 1000 - t > 86400) return null;
            return o.opt("v");
        } catch (Exception e) { return null; }
    }

    public static void clearAllCaches(Context c) {
        File[] fs = c.getCacheDir().listFiles();
        if (fs != null) for (File f : fs) if (f.getName().startsWith("nb_") && f.isFile()) //noinspection ResultOfMethodCallIgnored
            f.delete();
        ImageLoader.clear();
    }

    // ---------- 账号簿 ----------
    private static String bookKey(Context c) {
        JSONObject u = user(c);
        String k = Util.s(u, "userId");
        if (k.isEmpty()) k = Util.s(u, "userName");
        return "nb.book." + (k.isEmpty() ? "" : k);
    }

    public static JSONArray bookLoad(Context c) {
        try { return new JSONArray(str(c, bookKey(c), "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    public static void bookStore(Context c, JSONArray a) {
        put(c, bookKey(c), a.toString());
    }

    public static void bookLearn(Context c, String name, String acct) {
        name = name == null ? "" : name.trim();
        acct = acct == null ? "" : acct.trim();
        if (acct.isEmpty() || acct.length() > 24 || acct.contains("*")) return;
        if (name.length() > 24) name = name.substring(0, 24);
        JSONArray a = bookLoad(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject d = a.optJSONObject(i);
            if (d == null || !acct.equals(Util.s(d, "u"))) continue;
            if (name.isEmpty() || name.equals(Util.s(d, "n"))) return;
            try {
                d.put("n", name).put("t", System.currentTimeMillis() / 1000);
                a.put(i, d);
            } catch (Exception ignored) {}
            bookStore(c, a);
            return;
        }
        try {
            JSONObject d = new JSONObject();
            d.put("n", name.isEmpty() ? acct : name).put("u", acct).put("t", System.currentTimeMillis() / 1000);
            JSONArray n = new JSONArray();
            n.put(d);
            for (int i = 0; i < a.length() && i < 499; i++) n.put(a.opt(i));
            bookStore(c, n);
        } catch (Exception ignored) {}
    }

    // ---------- 任务归档（过期后继续可查） ----------
    public static JSONObject archiveMap(Context c) {
        try { return new JSONObject(str(c, "nb_task_archive_v2", "{}")); }
        catch (Exception e) { return new JSONObject(); }
    }

    public static void archiveMerge(Context c, JSONArray list) {
        if (list == null || list.length() == 0) return;
        JSONObject m = archiveMap(c);
        int added = 0;
        for (int i = 0; i < list.length(); i++) {
            JSONObject it = list.optJSONObject(i);
            if (it == null) continue;
            String id = Util.s(it, "id");
            if (id.isEmpty()) continue;
            try { m.put(id, it); added++; } catch (Exception ignored) {}
        }
        if (added == 0) return;
        if (m.length() > 3000) {
            java.util.List<String[]> rows = new java.util.ArrayList<>();
            java.util.Iterator<String> keys = m.keys();
            while (keys.hasNext()) {
                String k = keys.next(); JSONObject o = m.optJSONObject(k);
                rows.add(new String[]{k, Util.s(o, "createTime")});
            }
            rows.sort((a, b) -> b[1].compareTo(a[1]));
            for (int i = 3000; i < rows.size(); i++) m.remove(rows.get(i)[0]);
        }
        put(c, "nb_task_archive_v2", m.toString());
    }

    public static JSONArray archiveAll(Context c) {
        JSONObject m = archiveMap(c);
        java.util.List<JSONObject> list = new java.util.ArrayList<>();
        java.util.Iterator<String> keys = m.keys();
        while (keys.hasNext()) { JSONObject o = m.optJSONObject(keys.next()); if (o != null) list.add(o); }
        list.sort((a, b) -> {
            String ta = Util.s(a, "createTime"), tb = Util.s(b, "createTime");
            return tb.compareTo(ta);
        });
        JSONArray out = new JSONArray();
        for (JSONObject o : list) out.put(o);
        return out;
    }

    // ---------- 今日积分缓存 / 新头条提醒 ----------
    public static void saveTodayPoints(Context c, JSONObject stats) {
        if (stats != null) put(c, "nb.todaypts", stats.toString());
    }

    public static JSONObject todayPoints(Context c) {
        String s = str(c, "nb.todaypts", null);
        if (s == null) return null;
        try {
            JSONObject o = new JSONObject(s);
            if (!Util.fmtDate(new java.util.Date()).equals(Util.s(o, "date"))) return null;
            if (!Util.s(Prefs.user(c), "userId").equals(Util.s(o, "userId"))) return null;
            return o;
        } catch (Exception e) { return null; }
    }

    public static boolean remindNewOn(Context c) { return bool(c, "nb.remind.new", false); }

    public static JSONArray lastTaskIds(Context c) {
        try { return new JSONArray(str(c, "nb.task.ids", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    public static void saveLastTaskIds(Context c, JSONArray ids) {
        put(c, "nb.task.ids", ids == null ? "[]" : ids.toString());
    }

    // ---------- 偏好 ----------
    public static int appearance(Context c) {
        int m = integer(c, "nb.appearance", 0);
        return (m < 0 || m > 2) ? 0 : m;
    }

    public static boolean remindOn(Context c) { return bool(c, "nb.remind", true); }
    public static boolean lockOn(Context c) { return bool(c, "nb.lock", false); }

    public static String sourceUrl(Context c) {
        String s = str(c, "nb.source.url", "");
        if ("https://cdn.gh-proxy.org/https://raw.githubusercontent.com/DavidDengHui/jsb_update/main/source.json".equals(s)) s = "";
        return s.isEmpty() ? Api.DEFAULT_SOURCE : s;
    }

    public static String appVer(Context c) {
        String v = str(c, "nb.appver", "");
        return v.isEmpty() ? "1.1.1" : v;
    }
}
