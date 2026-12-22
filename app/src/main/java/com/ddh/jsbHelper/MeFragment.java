package com.ddh.jsbHelper;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 我的页：账号信息、消息、设置、外观、解锁保护、更新源、检查更新与退出登录。 */
public class MeFragment extends Fragment implements MainActivity.Refreshable {
    private LinearLayout content;
    private boolean built = false;
    private androidx.activity.result.ActivityResultLauncher<String> notifLauncher;
    private int noticeUnread = 0, serverUnread = 0, feedbackUnread = 0;

    @Override public void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        notifLauncher = registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(), granted -> {
            if (!granted) Ui.toast(requireContext(), "未授予通知权限，到期提醒将无法弹出");
        });
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup parent, @Nullable Bundle b) {
        ScrollView sv = new ScrollView(requireContext());
        sv.setBackgroundColor(Ui.color(requireContext(), R.color.group_bg));
        content = new LinearLayout(requireContext());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(requireContext(), 12), Ui.dp(requireContext(), 4), Ui.dp(requireContext(), 12), Ui.dp(requireContext(), 32));
        sv.addView(content);
        return sv;
    }

    @Override public void onViewCreated(@NonNull View v, @Nullable Bundle b) {
        build();
        loadCounts();
        refreshAppVersion();
    }

    @Override public void onShown() {
        loadCounts();
        refreshAppVersion();
    }

    private void build() {
        if (getContext() == null) return;
        built = true;
        content.removeAllViews();
        Context c = requireContext();
        JSONObject u = Demo.enabled ? Demo.user() : Prefs.user(c);
        String name = Util.s(u, "nickname");
        if (name.isEmpty()) name = Util.s(u, "name");
        if (name.isEmpty()) name = "未命名";

        // 个人头部
        MaterialCardView pc = Ui.card(c, 20, R.color.white);
        LinearLayout ph = new LinearLayout(c);
        ph.setGravity(Gravity.CENTER_VERTICAL);
        ph.setPadding(Ui.dp(c, 16), Ui.dp(c, 16), Ui.dp(c, 16), Ui.dp(c, 16));
        TextView av = Ui.text(c, name.substring(0, 1), 22, R.color.white, true);
        av.setGravity(Gravity.CENTER);
        av.setBackgroundResource(R.drawable.circle_accent);
        ph.addView(av, new LinearLayout.LayoutParams(Ui.dp(c, 52), Ui.dp(c, 52)));
        LinearLayout pt = new LinearLayout(c);
        pt.setOrientation(LinearLayout.VERTICAL);
        pt.setPadding(Ui.dp(c, 14), 0, 0, 0);
        pt.addView(Ui.text(c, name, 20, R.color.label, true));
        pt.addView(Ui.text(c, "普通用户", 13, R.color.label2, false));
        ph.addView(pt, new LinearLayout.LayoutParams(0, -2, 1));
        pc.addView(ph);
        add(pc, 12);

        // 账号
        addSection("账号");
        MaterialCardView ac = Ui.card(c);
        LinearLayout ab = new LinearLayout(c);
        ab.setOrientation(LinearLayout.VERTICAL);
        ab.addView(row("手机号码", null, Prefs.phoneShow(c), false, v -> copy("手机号", Prefs.phoneShow(c))));
        ab.addView(Ui.divider(c));
        String account = Util.s(u, "userName"); if (account.isEmpty()) account = Util.s(u, "account");
        if (account.isEmpty()) account = Util.s(u, "username");
        String acc0 = account;
        ab.addView(row("账号", null, account.isEmpty() ? "—" : account, false, v -> copy("账号", acc0)));
        ab.addView(Ui.divider(c));
        String uid = Util.s(u, "userId");
        ab.addView(row("用户编号", null, uid.isEmpty() ? "—" : uid, false, v -> copy("用户编号", uid)));
        ab.addView(Ui.divider(c));
        ab.addView(row("账号簿", null, Prefs.bookLoad(c).length() + " 人", false, v -> startActivity(new Intent(c, AccountBookActivity.class))));
        ac.addView(ab);
        add(ac, 12);

        // 消息
        addSection("消息");
        MaterialCardView mc = Ui.card(c);
        LinearLayout mb = new LinearLayout(c);
        mb.setOrientation(LinearLayout.VERTICAL);
        mb.addView(row("消息通知", null, noticeUnread > 0 ? noticeUnread + " 条未读" : "暂无未读", noticeUnread > 0, v -> openList("notices", "消息通知")));
        mb.addView(Ui.divider(c));
        mb.addView(row("我的反馈", null, feedbackUnread > 0 ? feedbackUnread + " 条未读" : "查看反馈", feedbackUnread > 0, v -> openList("feedback_list", "我的反馈")));
        mb.addView(Ui.divider(c));
        LinearLayout remindRow = new LinearLayout(c);
        remindRow.setGravity(Gravity.CENTER_VERTICAL);
        remindRow.setPadding(Ui.dp(c, 16), Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10));
        LinearLayout rt = new LinearLayout(c);
        rt.setOrientation(LinearLayout.VERTICAL);
        rt.addView(Ui.text(c, "到期提醒", 16, R.color.label, false));
        rt.addView(Ui.text(c, "头条截止前 1 小时通知我", 12, R.color.label3, false));
        remindRow.addView(rt, new LinearLayout.LayoutParams(0, -2, 1));
        MaterialSwitch sw = new MaterialSwitch(c);
        sw.setChecked(Prefs.remindOn(c));
        sw.setOnCheckedChangeListener((btn, on) -> {
            Prefs.putBool(requireContext(), "nb.remind", on);
            if (on) {
                if (android.os.Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                    notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS);
                Object cached = Prefs.loadCache(requireContext(), "tasks");
                if (cached instanceof JSONArray) App.scheduleReminders(requireContext(), (JSONArray) cached);
            } else App.cancelReminders(requireContext());
        });
        remindRow.addView(sw);
        mb.addView(remindRow);
        mc.addView(mb);
        add(mc, 12);

        // 设置
        addSection("设置");
        MaterialCardView sc = Ui.card(c);
        LinearLayout sb = new LinearLayout(c);
        sb.setOrientation(LinearLayout.VERTICAL);
        sb.addView(row("修改昵称", null, name, false, v -> nicknameDialog()));
        sb.addView(Ui.divider(c));
        sb.addView(row("手机号", null, Prefs.phoneShow(c), false, v -> phoneDialog()));
        sb.addView(Ui.divider(c));
        sb.addView(row("登录密码", null, "••••••", false, v -> passwordDialog()));
        sb.addView(Ui.divider(c));
        sb.addView(row("色彩模式", null, new String[]{"跟随系统", "浅色", "深色"}[Prefs.appearance(c)], false, v -> appearanceDialog()));
        sb.addView(Ui.divider(c));
        sb.addView(row("解锁设置", null, Prefs.lockOn(c) ? "已启用" : "未启用", false, v -> toggleLock()));
        sb.addView(Ui.divider(c));
        sb.addView(row("用户协议", null, "", false, v -> openDoc("用户协议", Api.HOST + "/jsb-files/app/wxb-user-protocol.html")));
        sb.addView(Ui.divider(c));
        sb.addView(row("隐私政策", null, "", false, v -> openDoc("隐私政策", Api.HOST + "/jsb-files/app/wxb-secret.html")));
        sb.addView(Ui.divider(c));
        String qs = "?username=" + enc(account) + "&telephone=" + enc(Util.s(u, "telephone")) + "&name=" + enc(Util.s(u, "name"));
        sb.addView(row("已收集个人信息清单", null, "", false, v -> openDoc("已收集个人信息清单", Api.HOST + "/jsb-files/app/wxb-grxx.html" + qs)));
        sb.addView(Ui.divider(c));
        sb.addView(row("与第三方共享个人信息清单", null, "", false, v -> openDoc("与第三方共享个人信息清单", Api.HOST + "/jsb-files/app/wxb-sdk.html")));
        sb.addView(Ui.divider(c));
        sb.addView(row("更新源", null, Util.sourceHost(c), false, v -> sourceDialog()));
        sb.addView(Ui.divider(c));
        sb.addView(row("助手版本", null, "v" + Api.VERSION + "（Android）", false, v -> checkUpdate()));
        sb.addView(Ui.divider(c));
        sb.addView(row("记事本版本", null, Prefs.appVer(c), false, v -> checkUpdate()));
        sb.addView(Ui.divider(c));
        sb.addView(row("APP权限管理", null, "", false, v -> permissionsDialog()));
        sb.addView(Ui.divider(c));
        sb.addView(row("清除缓存", null, "", false, v -> Ui.confirm(requireActivity(), "清除缓存", "将清除本地缓存图片与临时数据，不影响账号与登录状态。", "清除", false, () -> {
            Prefs.clearAllCaches(requireContext()); Ui.toast(requireContext(), "已清理");
        })));
        sb.addView(Ui.divider(c));
        sb.addView(row("切换账号", null, "", false, v -> startActivity(new Intent(c, AccountsActivity.class))));
        sc.addView(sb);
        add(sc, 12);

        MaterialButton logout = Ui.button(c, "退出登录", 1, v -> Ui.confirm(requireActivity(), "退出登录", "退出后需要重新输入账号", "退出登录", true, () -> App.logout(requireContext())));
        logout.setTextColor(Ui.color(c, R.color.red));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(c, 48));
        lp.topMargin = Ui.dp(c, 6);
        content.addView(logout, lp);
        content.addView(Ui.text(c, "记事本助手 · 原生 Android 版 v" + Api.VERSION, 12, R.color.label3, false));
    }

    private static String enc(String s) { try { return java.net.URLEncoder.encode(s == null ? "" : s, "UTF-8"); } catch (Exception e) { return ""; } }

    private void addSection(String t) {
        TextView tv = Ui.section(requireContext(), t);
        content.addView(tv);
    }

    private void add(View v, int bottomMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(requireContext(), bottomMargin);
        content.addView(v, lp);
    }

    private LinearLayout row(String title, String sub, String value, boolean red, View.OnClickListener l) {
        return Ui.row(requireContext(), title, sub, value, red, l);
    }

    private void copy(String label, String text) {
        if (text == null || text.isEmpty() || "—".equals(text)) return;
        ClipboardManager cm = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(label, text));
        Ui.toast(requireContext(), "已复制" + label);
    }

    private void openList(String kind, String title) {
        Intent i = new Intent(requireContext(), FormActivity.class);
        i.putExtra("kind", kind); i.putExtra("title", title);
        startActivity(i);
    }

    private void openDoc(String title, String url) {
        Intent i = new Intent(requireContext(), DocActivity.class);
        i.putExtra("title", title); i.putExtra("url", url);
        startActivity(i);
    }

    private static int countOf(JSONObject j) {
        if (j == null) return 0;
        Object d = j.opt("data");
        if (d instanceof Number) return ((Number) d).intValue();
        if (d instanceof String) { try { return (int) Double.parseDouble((String) d); } catch (Exception ignored) {} }
        if (d instanceof JSONObject) {
            JSONObject o = (JSONObject) d;
            int v = Util.i(o, "count");
            if (v == 0) v = Util.i(o, "unreadCount");
            if (v == 0) v = Util.i(o, "isNotReadCount");
            return v;
        }
        return 0;
    }

    private void loadCounts() {
        if (Demo.enabled) { noticeUnread = 2; feedbackUnread = 1; return; }
        Api.post(requireContext().getApplicationContext(), "notice/isNotReadCount", new JSONObject(), (j, e) -> {
            serverUnread = countOf(j);
            noticeUnread = serverUnread;
            if (built && getView() != null) rebuildKeepScroll();
            Api.loadSource(requireContext().getApplicationContext(), (src, er) -> {
                int sn = 0;
                if (src != null) {
                    JSONArray news = src.optJSONArray("news");
                    JSONArray seen;
                    try { seen = new JSONArray(Prefs.str(requireContext(), "nb.src.news.seen", "[]")); }
                    catch (Exception ex) { seen = new JSONArray(); }
                    if (news != null) for (int i = 0; i < news.length(); i++) {
                        JSONObject n = news.optJSONObject(i); if (n == null) continue;
                        String id = Util.s(n, "identifier"); if (id.isEmpty()) id = Util.s(n, "title");
                        boolean read = false;
                        for (int k = 0; k < seen.length(); k++) if (("local-news-" + id).equals(seen.optString(k))) { read = true; break; }
                        if (!read) sn++;
                    }
                }
                noticeUnread = serverUnread + sn;
                if (built && getView() != null) rebuildKeepScroll();
            });
        });
        Api.post(requireContext().getApplicationContext(), "wxbFeedback/wapreq/unreadFeedbackCount", new JSONObject(), (j, e) -> {
            feedbackUnread = countOf(j);
            if (built && getView() != null) rebuildKeepScroll();
        });
    }

    private int lastScroll = 0;
    private void rebuildKeepScroll() {
        ScrollView sv = (ScrollView) getView();
        if (sv != null) lastScroll = sv.getScrollY();
        build();
        if (sv != null) sv.post(() -> sv.scrollTo(0, lastScroll));
    }

    private void refreshAppVersion() {
        if (Demo.enabled) return;
        JSONObject b = new JSONObject();
        try { b.put("pageNo", 1).put("pageSize", 20); } catch (Exception ignored) {}
        Api.postForm(requireContext().getApplicationContext(), "notice/myList", b, (j, e) -> {
            if (j == null) return;
            JSONArray list = Util.arr(Util.obj(j, "data"), "list");
            String best = Prefs.appVer(requireContext());
            Pattern p = Pattern.compile("(\\d{1,2}\\.\\d{1,2}\\.\\d{1,3}(?:\\.\\d{1,4})?)");
            for (int i = 0; i < list.length(); i++) {
                JSONObject it = list.optJSONObject(i); if (it == null) continue;
                String txt = Util.s(it, "title") + " " + Util.stripHtml(Util.s(it, "content"));
                Matcher m = p.matcher(txt);
                while (m.find()) {
                    String v = m.group(1);
                    if (Util.verCmp(v, best) > 0) best = v;
                }
            }
            if (best.split("\\.").length == 3) Prefs.put(requireContext(), "nb.appver", best);
        });
    }

    private EditText editText(String hint, int inputType) {
        EditText e = new EditText(requireContext());
        e.setHint(hint);
        e.setInputType(inputType);
        e.setTextSize(16);
        e.setTextColor(Ui.color(requireContext(), R.color.label));
        e.setHintTextColor(Ui.color(requireContext(), R.color.label3));
        e.setBackgroundResource(R.drawable.bg_input);
        e.setPadding(Ui.dp(requireContext(), 14), Ui.dp(requireContext(), 12), Ui.dp(requireContext(), 14), Ui.dp(requireContext(), 12));
        return e;
    }

    private void nicknameDialog() {
        EditText et = editText("昵称", InputType.TYPE_CLASS_TEXT);
        et.setText(Util.s(Prefs.user(requireContext()), "name"));
        LinearLayout box = new LinearLayout(requireContext());
        box.setPadding(Ui.dp(requireContext(), 20), Ui.dp(requireContext(), 8), Ui.dp(requireContext(), 20), 0);
        box.addView(et, new LinearLayout.LayoutParams(-1, -2));
        new MaterialAlertDialogBuilder(requireContext()).setTitle("修改昵称").setMessage("昵称将显示在积分排行与账号列表里")
                .setView(box).setNegativeButton("取消", null).setPositiveButton("保存", (d, w) -> {
                    String nm = et.getText().toString().trim();
                    if (nm.isEmpty()) { Ui.toast(requireContext(), "请输入昵称"); return; }
                    JSONObject u = Prefs.user(requireContext());
                    try { u.put("name", nm).put("nickname", nm); } catch (Exception ignored) {}
                    Prefs.setSession(requireContext(), u, Prefs.token(requireContext()));
                    Prefs.acctSync(requireContext(), u);
                    build();
                    JSONObject b = new JSONObject(); try { b.put("name", nm); } catch (Exception ignored) {}
                    Api.post(requireContext(), "user/wapreq/updateNickName", b, (j, e) -> Ui.toast(requireContext(), j != null && Util.i(j, "code") == 1 ? "已保存" : "保存失败"));
                }).show();
    }

    private void phoneDialog() {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(requireContext(), 20), Ui.dp(requireContext(), 8), Ui.dp(requireContext(), 20), 0);
        EditText phone = editText("新手机号", InputType.TYPE_CLASS_PHONE);
        EditText code = editText("短信验证码", InputType.TYPE_CLASS_NUMBER);
        MaterialButton send = Ui.button(requireContext(), "发送验证码", 2, null);
        box.addView(phone, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2); clp.topMargin = Ui.dp(requireContext(), 10);
        box.addView(code, clp);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, Ui.dp(requireContext(), 44)); slp.topMargin = Ui.dp(requireContext(), 10);
        box.addView(send, slp);
        final androidx.appcompat.app.AlertDialog[] dlg = new androidx.appcompat.app.AlertDialog[1];
        send.setOnClickListener(v -> {
            String p = phone.getText().toString().trim();
            if (p.length() != 11 || !p.startsWith("1")) { Ui.toast(requireContext(), "请输入正确的手机号"); return; }
            JSONObject b = new JSONObject(); try { b.put("phoneNum", Api.rsaEncrypt(p)); } catch (Exception ignored) {}
            Api.postLogin(requireContext(), "login/sendSmsCode", b, null, (j, e) -> Ui.toast(requireContext(), j != null && Util.i(j, "code") == 1 ? "验证码已发送" : "发送失败"));
        });
        dlg[0] = new MaterialAlertDialogBuilder(requireContext()).setTitle("修改手机号").setMessage("验证码会发送到新号码，用于确认是本人操作")
                .setView(box).setNegativeButton("取消", null).setPositiveButton("保存", null).create();
        dlg[0].show();
        dlg[0].getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String p = phone.getText().toString().trim(), cd = code.getText().toString().trim();
            if (p.length() != 11 || !p.startsWith("1")) { Ui.toast(requireContext(), "请输入正确的手机号"); return; }
            if (cd.length() < 4) { Ui.toast(requireContext(), "请输入短信验证码"); return; }
            if (p.equals(Prefs.phoneShow(requireContext()))) { Ui.toast(requireContext(), "新手机号与当前相同"); return; }
            JSONObject b = new JSONObject();
            try { b.put("telephone", p).put("smsCode", cd); } catch (Exception ignored) {}
            Api.postForm(requireContext(), "user/updatePhone", b, (j, e) -> {
                if (j != null && Util.i(j, "code") == 1) {
                    JSONObject u = Prefs.user(requireContext());
                    try { u.put("telephone", p); } catch (Exception ignored) {}
                    Prefs.setSession(requireContext(), u, Prefs.token(requireContext()));
                    Prefs.savePhone(requireContext(), p);
                    Prefs.acctSync(requireContext(), u);
                    dlg[0].dismiss(); build(); Ui.toast(requireContext(), "手机号已修改");
                } else Ui.toast(requireContext(), j != null && !Util.s(j, "message").isEmpty() ? Util.s(j, "message") : "修改失败");
            });
        });
    }

    private void appearanceDialog() {
        Ui.singleChoice(requireActivity(), "色彩模式", new String[]{"跟随系统", "浅色", "深色"}, which -> {
            Prefs.putInt(requireContext(), "nb.appearance", which);
            App.applyAppearance(requireContext());
        });
    }

    private void toggleLock() {
        if (Prefs.lockOn(requireContext())) {
            Prefs.putBool(requireContext(), "nb.lock", false);
            Ui.toast(requireContext(), "已关闭");
            build();
            return;
        }
        int can = BiometricManager.from(requireContext()).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
        if (can != BiometricManager.BIOMETRIC_SUCCESS) { Ui.toast(requireContext(), "设备未设置指纹、面容或锁屏密码"); return; }
        BiometricPrompt bp = new BiometricPrompt(this, ContextCompat.getMainExecutor(requireContext()), new BiometricPrompt.AuthenticationCallback() {
            @Override public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                Prefs.putBool(requireContext(), "nb.lock", true);
                Ui.toast(requireContext(), "已开启");
                build();
            }
            @Override public void onAuthenticationError(int code, @NonNull CharSequence msg) {
                if (code != BiometricPrompt.ERROR_NEGATIVE_BUTTON && code != BiometricPrompt.ERROR_USER_CANCELED && code != BiometricPrompt.ERROR_CANCELED)
                    Ui.toast(requireContext(), "验证未通过");
            }
        });
        bp.authenticate(new BiometricPrompt.PromptInfo.Builder().setTitle("开启解锁保护")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL).build());
    }

    private void sourceDialog() {
        EditText et = editText("更新源地址", InputType.TYPE_TEXT_VARIATION_URI);
        et.setText(Prefs.sourceUrl(requireContext()));
        LinearLayout box = new LinearLayout(requireContext());
        box.setPadding(Ui.dp(requireContext(), 20), Ui.dp(requireContext(), 8), Ui.dp(requireContext(), 20), 0);
        box.addView(et, new LinearLayout.LayoutParams(-1, -2));
        new MaterialAlertDialogBuilder(requireContext()).setTitle("更新源").setMessage("留空恢复默认地址")
                .setView(box).setNegativeButton("取消", null).setPositiveButton("保存", (d, w) -> {
                    String s = et.getText().toString().trim();
                    Prefs.put(requireContext(), "nb.source.url", s.isEmpty() ? null : s);
                    build(); Ui.toast(requireContext(), "已保存");
                }).show();
    }

    private static boolean pwdOk(String p) {
        if (p == null || p.length() < 8) return false;
        boolean up = false, lo = false, dg = false;
        for (char ch : p.toCharArray()) { if (Character.isUpperCase(ch)) up = true; else if (Character.isLowerCase(ch)) lo = true; else if (Character.isDigit(ch)) dg = true; }
        return up && lo && dg;
    }

    private void passwordDialog() {
        final int[] mode = {0};
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(requireContext(), 20), Ui.dp(requireContext(), 8), Ui.dp(requireContext(), 20), 0);
        TextView sub = Ui.text(requireContext(), "", 13, R.color.label2, false);
        box.addView(sub);
        EditText oldP = editText("原密码", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText sms = editText("短信验证码", InputType.TYPE_CLASS_NUMBER);
        MaterialButton send = Ui.button(requireContext(), "发送验证码", 2, null);
        EditText np = editText("新密码（8 位以上，含大小写字母和数字）", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText np2 = editText("确认新密码", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        TextView links = Ui.text(requireContext(), "", 13, R.color.accent, true);
        box.addView(oldP, lpTop(8));
        box.addView(sms, lpTop(8));
        box.addView(send, lpTop(8));
        box.addView(np, lpTop(8));
        box.addView(np2, lpTop(8));
        box.addView(links, lpTop(12));
        final androidx.appcompat.app.AlertDialog[] dlg = new androidx.appcompat.app.AlertDialog[1];
        Runnable render = () -> {
            oldP.setVisibility(mode[0] == 0 ? View.VISIBLE : View.GONE);
            sms.setVisibility(mode[0] == 1 ? View.VISIBLE : View.GONE);
            send.setVisibility(mode[0] == 1 ? View.VISIBLE : View.GONE);
            int m = mode[0];
            sub.setText(m == 0 ? "修改成功后需要用新密码重新登录" : m == 1 ? "验证码将发送到 " + Prefs.phoneShow(requireContext()) : "不用原密码和验证码，直接设置新密码");
            links.setText(m == 0 ? "忘记原密码？  无法验证？" : m == 1 ? "使用原密码修改  无法验证？" : "使用原密码修改  使用短信验证码修改");
            if (dlg[0] != null) dlg[0].setTitle(m == 0 ? "修改密码" : m == 1 ? "短信验证码改密" : "强制改密");
        };
        links.setOnClickListener(v -> {
            if (mode[0] == 0) mode[0] = 1; else if (mode[0] == 1) mode[0] = 0; else mode[0] = 0;
            render.run();
        });
        send.setOnClickListener(v -> {
            Api.post(requireContext(), "user/sendVerifyCodeBeforeModifyPwd", new JSONObject(), (j, e) -> Ui.toast(requireContext(), j != null && Util.i(j, "code") == 1 ? "验证码已发送" : "发送失败"));
        });
        dlg[0] = new MaterialAlertDialogBuilder(requireContext()).setTitle("修改密码").setView(box)
                .setNegativeButton("取消", null).setPositiveButton("确认修改", null).create();
        render.run();
        dlg[0].show();
        dlg[0].getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String o = oldP.getText().toString(), nw = np.getText().toString(), nw2 = np2.getText().toString(), cd = sms.getText().toString().trim();
            if (!pwdOk(nw)) { Ui.toast(requireContext(), "新密码需 8 位以上，且含大写、小写字母和数字"); return; }
            if (!nw.equals(nw2)) { Ui.toast(requireContext(), "两次输入的新密码不一致"); return; }
            if (mode[0] == 0 && o.isEmpty()) { Ui.toast(requireContext(), "请输入原密码"); return; }
            if (mode[0] == 0 && o.equals(nw)) { Ui.toast(requireContext(), "新密码不能与原密码相同"); return; }
            if (mode[0] == 1 && cd.length() < 4) { Ui.toast(requireContext(), "请输入短信验证码"); return; }
            JSONObject b = new JSONObject();
            String path;
            try {
                b.put("encType", 2).put("newPassword", Api.rsaEncrypt(nw));
                if (mode[0] == 0) { path = "user/modifyPwdTwo"; b.put("oldPassword", Api.rsaEncrypt(o)); }
                else if (mode[0] == 1) { path = "user/modifyPwdWithVerifyCode"; b.put("smsCode", cd); }
                else { path = "user/modifyPwdOne"; }
            } catch (Exception e) { return; }
            Ui.Loading ld = new Ui.Loading(requireActivity(), "正在提交…", null); ld.show();
            Api.post(requireContext(), path, b, (j, e) -> {
                ld.dismiss();
                if (j != null && Util.i(j, "code") == 1) {
                    JSONObject u = Prefs.user(requireContext());
                    String acc = Util.s(u, "username"); if (acc.isEmpty()) acc = Util.s(u, "userName");
                    Prefs.savePassword(requireContext(), acc, nw);
                    dlg[0].dismiss();
                    Ui.confirm(requireActivity(), "密码已修改", "请使用新密码重新登录", "重新登录", false, () -> App.logout(requireContext()));
                } else Ui.toast(requireContext(), j != null && !Util.s(j, "message").isEmpty() ? Util.s(j, "message") : "修改失败");
            });
        });
    }

    private LinearLayout.LayoutParams lpTop(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Ui.dp(requireContext(), top);
        return lp;
    }

    private void checkUpdate() {
        Ui.Loading ld = new Ui.Loading(requireActivity(), "正在检查更新…", null);
        ld.show();
        Api.loadSource(requireContext().getApplicationContext(), (j, e) -> {
            ld.dismiss();
            if (j == null) { Ui.alert(requireActivity(), "检查失败", "无法获取更新源，请检查网络或在设置中修改更新源。"); return; }
            String latest = "", url = "", note = "";
            JSONArray apps = j.optJSONArray("apps");
            if (apps != null) {
                for (int i = 0; i < apps.length(); i++) {
                    JSONObject app = apps.optJSONObject(i); if (app == null) continue;
                    String bid = Util.s(app, "bundleIdentifier");
                    if (bid.endsWith(".native") || Util.s(app, "name").contains("助手")) {
                        JSONArray vs = app.optJSONArray("versions");
                        if (vs != null && vs.length() > 0 && vs.optJSONObject(0) != null) {
                            JSONObject v = vs.optJSONObject(0);
                            latest = Util.s(v, "version"); url = Util.s(v, "downloadURL"); note = Util.s(v, "localizedDescription");
                        }
                        break;
                    }
                }
            }
            if (latest.isEmpty()) latest = Util.s(Util.obj(j, "userInfo"), "native");
            if (latest.isEmpty()) latest = Util.s(Util.obj(Util.obj(j, "platforms"), "native"), "version");
            JSONObject androidP = Util.obj(Util.obj(j, "platforms"), "android");
            String androidVer = Util.s(androidP, "version");
            String androidUrl = Util.s(androidP, "url");
            if (androidUrl.isEmpty()) androidUrl = Api.DOWNLOAD_PAGE;
            final String androidLink = androidUrl;
            String msg = "当前助手版本：v" + Api.VERSION + "（Android 原生版）\n当前记事本版本：" + Prefs.appVer(requireContext());
            if (!androidVer.isEmpty()) msg += "\n更新源登记的安卓版记事本：v" + androidVer;
            if (!latest.isEmpty()) msg += "\n更新源登记的 iOS 助手：v" + latest;
            if (!latest.isEmpty() && Util.verCmp(latest, Api.VERSION) > 0) {
                final String fu = url.isEmpty() ? Api.PORT_IPA : url;
                new MaterialAlertDialogBuilder(requireContext()).setTitle("发现新版本 v" + latest).setMessage((note.isEmpty() ? "检测到 iOS 助手新版本，Android 版请以本机安装包为准。" : note) + "\n" + msg)
                        .setNegativeButton("稍后", null).setPositiveButton("打开下载", (d, w) -> openUrl(fu)).show();
            } else {
                new MaterialAlertDialogBuilder(requireContext()).setTitle("已是最新版本").setMessage(msg)
                        .setNegativeButton("关闭", null).setPositiveButton("记事本安装包", (d, w) -> openUrl(androidLink)).show();
            }
        });
    }

    private void openUrl(String u) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (Exception e) { Ui.toast(requireContext(), "无法打开链接"); }
    }

    private void permissionsDialog() {
        boolean notif = android.os.Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED;
        boolean bio = BiometricManager.from(requireContext()).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS;
        String msg = "通知：" + (notif ? "已允许" : "未允许") + "（到期提醒与更新通知）\n"
                + "相册：系统照片选择器（无需额外权限）\n"
                + "指纹 / 面容 / 锁屏：" + (bio ? "可验证" : "未设置") + "（解锁保护）";
        new MaterialAlertDialogBuilder(requireContext()).setTitle("APP 权限管理").setMessage(msg)
                .setNegativeButton("关闭", null).setPositiveButton("系统设置", (d, w) -> {
                    try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + requireContext().getPackageName()))); } catch (Exception ignored) {}
                }).show();
    }
}
