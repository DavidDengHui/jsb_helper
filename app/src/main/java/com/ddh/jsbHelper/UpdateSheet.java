package com.ddh.jsbHelper;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;
import org.json.JSONObject;

/** 更新检查与安装包面板：与 iOS 2.9.73 对齐，并增加本软件（Android 助手）专有更新渠道。 */
public class UpdateSheet extends BottomSheetDialogFragment {
    private JSONObject src = new JSONObject();
    private String detail = "";

    public static UpdateSheet newInstance(String sourceJson, String detail) {
        Bundle b = new Bundle();
        b.putString("src", sourceJson == null || sourceJson.isEmpty() ? "{}" : sourceJson);
        b.putString("detail", detail == null ? "" : detail);
        UpdateSheet s = new UpdateSheet();
        s.setArguments(b);
        return s;
    }

    public static void showInstallPanel(Activity a) {
        if (a == null || a.isFinishing()) return;
        Ui.Loading ld = new Ui.Loading(a, "正在获取最新版本…", null);
        ld.show();
        Api.loadSource(a.getApplicationContext(), (j, e) -> {
            ld.dismiss();
            if (a.isFinishing()) return;
            String text = j == null ? "{}" : j.toString();
            String d = e == null ? "" : (e.getMessage() == null ? "请检查网络后重试" : e.getMessage());
            if (a instanceof AppCompatActivity) {
                newInstance(text, d).show(((AppCompatActivity) a).getSupportFragmentManager(), "update_sheet");
            } else Ui.alert(a, "获取失败", d);
        });
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup parent, @Nullable Bundle b) {
        Context c = requireContext();
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.color(c, R.color.cell));
        int pad = Ui.dp(c, 20);
        root.setPadding(pad, Ui.dp(c, 6), pad, Ui.dp(c, 26));
        try { src = new JSONObject(getArguments() == null ? "{}" : getArguments().getString("src", "{}")); }
        catch (Exception e) { src = new JSONObject(); }
        detail = getArguments() == null ? "" : getArguments().getString("detail", "");

        TextView title = Ui.text(c, "安装包与更新", 20, R.color.label, true);
        root.addView(title);
        TextView sub = Ui.text(c, src.length() > 0 && Util.s(src, "apps").isEmpty() && src.optJSONArray("apps") == null && src.length() <= 1
                        ? "更新源暂时连不上，下面显示内置兜底版本。\n" + detail
                        : "版本号取自更新源，点哪一项就打开对应的最新安装包",
                13, R.color.label2, false);
        sub.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 12));
        sub.setLineSpacing(0, 1.25f);
        root.addView(sub);

        // 本软件专有渠道：Android 助手 APK
        String hVer = helperVersion(src), hUrl = helperUrl(src);
        boolean hasHelper = !hVer.isEmpty();
        boolean newer = hasHelper && Util.verCmp(hVer, Api.VERSION) > 0;
        String hValue = hasHelper ? "v" + hVer + (newer ? " · 可更新" : "") : "v" + Api.VERSION;
        root.addView(row(c, "本软件专有渠道", "记事本助手 · Android 原生版 · 当前 v" + Api.VERSION + "（jsb_helper Release APK）", hValue, newer, v -> {
            if (newer && !hUrl.isEmpty()) {
                new MaterialAlertDialogBuilder(c).setTitle("发现新版本 v" + hVer)
                        .setMessage("记事本助手当前 v" + Api.VERSION + "\n\n本软件专有渠道提供 Android 原生安装包（APK），点击立即更新将打开下载页面。")
                        .setNegativeButton("稍后", null).setPositiveButton("立即更新", (d, w) -> openDownload(requireActivity(), hUrl)).show();
            } else {
                checkHelperUpdate(requireActivity());
            }
        }));
        root.addView(Ui.divider(c));

        // 记事本 · 安卓版
        JSONObject andP = platform(src, "android");
        String vd = Util.s(andP, "version"), uAnd = Util.s(andP, "url");
        if (uAnd.isEmpty()) uAnd = Api.DOWNLOAD_PAGE;
        final String fAnd = uAnd;
        root.addView(row(c, "记事本 · 安卓版", "官方安卓安装包", vd.isEmpty() ? "" : "v" + vd, false, v -> openUrl(requireActivity(), fAnd)));
        root.addView(Ui.divider(c));

        // 记事本 · 鸿蒙版
        JSONObject hmP = platform(src, "harmony");
        String vh = Util.s(hmP, "version"), uHm = Util.s(hmP, "url");
        if (uHm.toLowerCase().endsWith(".hap") || uHm.isEmpty()) uHm = Api.HARMONY_PAGE;
        final String fHm = uHm;
        root.addView(row(c, "记事本 · 鸿蒙版", "鸿蒙 5.0 及以上安装指引", vh.isEmpty() ? "" : "v" + vh, false, v -> guideHarmony(fHm)));
        root.addView(Ui.divider(c));

        // 记事本 · 苹果版
        String vn = versionIn(src, "com.fuzhou.news.notepad");
        if (vn.isEmpty()) vn = Prefs.appVer(c);
        String uIos = downloadURLIn(src, "com.fuzhou.news.notepad");
        if (uIos.isEmpty()) uIos = Api.PORT_IPA;
        final String fIos = uIos;
        root.addView(row(c, "记事本 · 苹果版", "iOS 安装包（浏览器下载）", vn.isEmpty() ? "" : "v" + vn, false, v -> openDownload(requireActivity(), fIos)));
        root.addView(Ui.divider(c));

        // 更新源
        root.addView(row(c, "更新源", "当前展示：" + Util.sourceHost(c), "", false, v -> {
            editSource(requireActivity(), () -> {
                dismiss();
                if (getActivity() != null) showInstallPanel(getActivity());
            });
        }));

        TextView note = Ui.text(c, "本软件更新走 jsb_helper Release；更新源内还登记了记事本安卓 / 鸿蒙 / 苹果版安装包。", 12, R.color.label3, false);
        note.setPadding(0, Ui.dp(c, 14), 0, 0);
        note.setLineSpacing(0, 1.25f);
        root.addView(note);
        return root;
    }

    private LinearLayout row(Context c, String title, String sub, String value, boolean highlight, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(c, 62));
        row.setPadding(Ui.dp(c, 2), Ui.dp(c, 10), Ui.dp(c, 2), Ui.dp(c, 10));
        row.setBackgroundResource(Ui.selectable(c));
        row.setOnClickListener(click);
        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(Ui.text(c, title, 16, R.color.label, true));
        TextView s = Ui.text(c, sub, 12, R.color.label3, false);
        s.setPadding(0, Ui.dp(c, 3), 0, 0);
        texts.addView(s);
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        TextView val = Ui.text(c, value, 14, highlight ? R.color.accent : R.color.label2, highlight);
        val.setPadding(Ui.dp(c, 8), 0, Ui.dp(c, 2), 0);
        val.setMaxWidth(Ui.dp(c, 104));
        val.setGravity(Gravity.END);
        row.addView(val);
        row.addView(Ui.text(c, "›", 22, R.color.label3, false));
        return row;
    }

    private void guideHarmony(String page) {
        new MaterialAlertDialogBuilder(requireContext()).setTitle("鸿蒙版安装")
                .setMessage("① 在鸿蒙手机上用华为浏览器打开这个页面\n② 点【一键安装】，系统弹【是否允许安装应用】时点【安装】\n③ 首次打开若提示无法运行，去【设置 → 企业应用管理】允许一次")
                .setNeutralButton("复制链接", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("鸿蒙版下载页", page));
                    Ui.toast(requireContext(), "已复制，发到鸿蒙手机浏览器打开");
                })
                .setNegativeButton("取消", null)
                .setPositiveButton("在这台设备打开", (d, w) -> openUrl(requireActivity(), page)).show();
    }

    static JSONObject platform(JSONObject src, String key) {
        if (src == null || key == null || key.isEmpty()) return new JSONObject();
        JSONObject pf = src.optJSONObject("platforms");
        if (pf != null && pf.optJSONObject(key) != null) return pf.optJSONObject(key);
        JSONObject ui = src.optJSONObject("userInfo");
        if (ui != null && ui.optJSONObject(key) != null) return ui.optJSONObject(key);
        return new JSONObject();
    }

    static String versionIn(JSONObject src, String bid) {
        if (src == null) return "";
        JSONArray apps = src.optJSONArray("apps");
        if (apps != null) for (int i = 0; i < apps.length(); i++) {
            JSONObject a = apps.optJSONObject(i);
            if (a == null || !bid.equals(Util.s(a, "bundleIdentifier"))) continue;
            JSONArray vs = a.optJSONArray("versions");
            if (vs != null && vs.length() > 0 && vs.optJSONObject(0) != null) return Util.s(vs.optJSONObject(0), "version");
        }
        return "";
    }

    static String downloadURLIn(JSONObject src, String bid) {
        if (src == null) return "";
        JSONArray apps = src.optJSONArray("apps");
        if (apps != null) for (int i = 0; i < apps.length(); i++) {
            JSONObject a = apps.optJSONObject(i);
            if (a == null || !bid.equals(Util.s(a, "bundleIdentifier"))) continue;
            JSONArray vs = a.optJSONArray("versions");
            if (vs != null && vs.length() > 0 && vs.optJSONObject(0) != null) return Util.s(vs.optJSONObject(0), "downloadURL");
        }
        return "";
    }

    /** 本软件（Android 助手）在更新源里的最新版本：优先 platforms.androidHelper，兼容旧结构。 */
    static String helperVersion(JSONObject src) {
        if (src == null) return "";
        JSONObject ah = platform(src, "androidHelper");
        String v = Util.s(ah, "version");
        if (!v.isEmpty()) return v;
        JSONArray apps = src.optJSONArray("apps");
        if (apps != null) for (int i = 0; i < apps.length(); i++) {
            JSONObject a = apps.optJSONObject(i);
            if (a == null) continue;
            String bid = Util.s(a, "bundleIdentifier");
            if (bid.endsWith(".native") || Util.s(a, "name").contains("助手")) {
                JSONArray vs = a.optJSONArray("versions");
                if (vs != null && vs.length() > 0 && vs.optJSONObject(0) != null) return Util.s(vs.optJSONObject(0), "version");
            }
        }
        String v2 = Util.s(Util.obj(src, "userInfo"), "native");
        if (!v2.isEmpty()) return v2;
        return Util.s(platform(src, "native"), "version");
    }

    static String helperUrl(JSONObject src) {
        if (src == null) return "";
        String u = Util.s(platform(src, "androidHelper"), "url");
        if (!u.isEmpty()) return u;
        JSONArray apps = src.optJSONArray("apps");
        if (apps != null) for (int i = 0; i < apps.length(); i++) {
            JSONObject a = apps.optJSONObject(i);
            if (a == null) continue;
            String bid = Util.s(a, "bundleIdentifier");
            if (bid.endsWith(".native") || Util.s(a, "name").contains("助手")) {
                JSONArray vs = a.optJSONArray("versions");
                if (vs != null && vs.length() > 0 && vs.optJSONObject(0) != null) {
                    String dl = Util.s(vs.optJSONObject(0), "downloadURL");
                    if (!dl.isEmpty()) return dl;
                }
            }
        }
        return "";
    }

    static void openDownload(Activity a, String u) { openUrl(a, Util.acceleratedGithub(u)); }

    static void openUrl(Activity a, String u) {
        if (a == null || u == null || u.isEmpty()) { Ui.toast(a, "地址无效"); return; }
        try { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); }
        catch (Exception e) { Ui.toast(a, "无法打开链接"); }
    }

    /** 检查本软件（Android 助手）更新，面板结构与 iOS 2.9.73 对齐，并展示本软件专有渠道。 */
    public static void checkHelperUpdate(Activity a) {
        if (a == null || a.isFinishing()) return;
        Ui.Loading ld = new Ui.Loading(a, "正在检查更新…", null);
        ld.show();
        Api.loadSource(a.getApplicationContext(), (j, e) -> {
            ld.dismiss();
            if (a.isFinishing()) return;
            if (j == null) {
                String d = e == null || e.getMessage() == null ? "请检查网络后重试。" : e.getMessage();
                new MaterialAlertDialogBuilder(a).setTitle("检查失败")
                        .setMessage("所有线路都没拿到更新源。\n\n" + d)
                        .setNeutralButton("修改更新源", (x, w) -> editSource(a, null))
                        .setNegativeButton("好", null)
                        .setPositiveButton("重试", (x, w) -> checkHelperUpdate(a)).show();
                return;
            }
            String lv = helperVersion(j);
            String lu = helperUrl(j);
            String note = Util.s(platform(j, "androidHelper"), "note");
            if (note.isEmpty()) note = Util.s(j, "note");
            if (lv.isEmpty()) {
                new MaterialAlertDialogBuilder(a).setTitle("检查失败")
                        .setMessage("已连上更新源，但里面没有本软件的版本信息。\n\n本机标识：com.ddh.jsbHelper")
                        .setNeutralButton("修改更新源", (x, w) -> editSource(a, null))
                        .setNegativeButton("好", null)
                        .setPositiveButton("重试", (x, w) -> checkHelperUpdate(a)).show();
                return;
            }
            if (Util.verCmp(lv, Api.VERSION) > 0) {
                final String url = lu.isEmpty() ? "" : lu;
                String msg = "发现新版本 v" + lv + "\n记事本助手当前 v" + Api.VERSION + (note.isEmpty() ? "" : "\n" + note)
                        + "\n\n更新渠道：本软件专有渠道（Android APK）";
                MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(a).setTitle("版本更新").setMessage(msg).setNegativeButton("稍后", null);
                if (!url.isEmpty()) b.setPositiveButton("立即更新", (x, w) -> openDownload(a, url));
                else b.setPositiveButton("好", null);
                b.show();
            } else {
                new MaterialAlertDialogBuilder(a).setTitle("版本更新")
                        .setMessage("记事本助手 v" + Api.VERSION + "\n\n已是最新版本\n更新渠道：本软件专有渠道（Android APK）")
                        .setNeutralButton("安装包渠道", (x, w) -> showInstallPanel(a))
                        .setPositiveButton("好", null).show();
            }
        });
    }

    /** 修改更新源：留空恢复默认源。 */
    public static void editSource(Activity a, Runnable after) {
        if (a == null || a.isFinishing()) return;
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(a, 20), Ui.dp(a, 8), Ui.dp(a, 20), 0);
        EditText et = new EditText(a);
        et.setText(Prefs.sourceUrl(a));
        et.setHint(Api.DEFAULT_SOURCE);
        et.setSingleLine(true);
        et.setTextSize(15);
        et.setTextColor(Ui.color(a, R.color.label));
        et.setHintTextColor(Ui.color(a, R.color.label3));
        et.setBackgroundResource(R.drawable.bg_input);
        et.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 12));
        box.addView(et, new LinearLayout.LayoutParams(-1, -2));
        new MaterialAlertDialogBuilder(a).setTitle("更新源").setMessage("留空即恢复默认源")
                .setView(box).setNegativeButton("取消", null).setPositiveButton("保存", (d, w) -> {
                    String v = et.getText().toString().trim();
                    Prefs.put(a, "nb.source.url", v.isEmpty() ? null : v);
                    Ui.toast(a, "已保存");
                    if (after != null) after.run();
                }).show();
    }
}
