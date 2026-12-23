package com.ddh.jsbHelper;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;

import org.json.JSONArray;
import org.json.JSONObject;

/** 设置二级页面：与 iOS 2.9.73 的 SettingsVC 分组与交互对齐。 */
public class SettingsActivity extends AppCompatActivity {
    private LinearLayout content;
    private ActivityResultLauncher<String> notifLauncher;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        notifLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            Prefs.putBool(this, "nb.perm.notif.asked", true);
            if (granted) rescheduleDue();
            Ui.toast(this, granted ? "通知权限已开启" : "未获得通知权限");
            render();
        });
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.color(this, R.color.group_bg));
        MaterialToolbar tb = new MaterialToolbar(this);
        tb.setTitle("设置");
        tb.setTitleTextColor(Ui.color(this, R.color.label));
        tb.setNavigationIcon(R.drawable.ic_back);
        tb.setNavigationOnClickListener(v -> finish());
        tb.setBackgroundColor(Ui.color(this, R.color.group_bg));
        root.addView(tb, new LinearLayout.LayoutParams(-1, Ui.dp(this, 56)));
        ScrollView sv = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(this, 14), Ui.dp(this, 2), Ui.dp(this, 14), Ui.dp(this, 96));
        sv.addView(content);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        render();
    }

    @Override protected void onResume() { super.onResume(); if (content != null) render(); }

    private boolean notifGranted() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false;
        return NotificationManagerCompat.from(this).areNotificationsEnabled();
    }

    private boolean notifAsked() {
        return Build.VERSION.SDK_INT < 33 || Prefs.bool(this, "nb.perm.notif.asked", false)
                || androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.POST_NOTIFICATIONS);
    }

    private void requestNotifyOrGuide() {
        if (notifGranted()) { rescheduleDue(); render(); return; }
        if (Build.VERSION.SDK_INT >= 33 && !notifAsked()) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        new MaterialAlertDialogBuilder(this).setTitle("系统通知未开启")
                .setMessage("到期提醒与新头条提醒需要系统通知权限。\n\n系统只会询问一次，再次开启需要到系统设置里手动打开。")
                .setNegativeButton("暂不开启", null)
                .setPositiveButton("去设置", (d, w) -> {
                    try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
                    catch (Exception e) { Ui.toast(this, "无法打开系统设置"); }
                }).show();
    }

    private void rescheduleDue() {
        if (!notifGranted() || !Prefs.remindOn(this)) return;
        Object cached = Prefs.loadCache(this, "tasks");
        if (cached instanceof JSONArray) App.scheduleReminders(this, (JSONArray) cached);
    }

    private void render() {
        if (content == null) return;
        content.removeAllViews();
        JSONObject u = Demo.enabled ? Demo.user() : Prefs.user(this);
        String name = Util.s(u, "name");
        String account = Util.s(u, "userName");
        if (account.isEmpty()) account = Util.s(u, "account");
        if (account.isEmpty()) account = Util.s(u, "username");

        // 账号
        content.addView(Ui.section(this, "账号"));
        MaterialCardView c1 = Ui.card(this);
        LinearLayout b1 = new LinearLayout(this);
        b1.setOrientation(LinearLayout.VERTICAL);
        b1.addView(Ui.rowIcon(this, R.drawable.ic_person, R.color.accent, "昵称", null, name.isEmpty() ? "未设置" : name, false, v -> nicknameDialog()));
        b1.addView(Ui.divider(this, 64));
        b1.addView(Ui.rowIcon(this, R.drawable.ic_phone, R.color.green, "手机号", null, Prefs.phoneShow(this), false, v -> phoneDialog()));
        b1.addView(Ui.divider(this, 64));
        b1.addView(Ui.rowIcon(this, R.drawable.ic_lock, R.color.orange, "登录密码", null, "••••••", false, v -> passwordDialog()));
        c1.addView(b1);
        addCard(c1);

        // 通知
        content.addView(Ui.section(this, "通知"));
        MaterialCardView c2 = Ui.card(this);
        LinearLayout b2 = new LinearLayout(this);
        b2.setOrientation(LinearLayout.VERTICAL);
        boolean ok = notifGranted();
        String sub = ok ? "头条截止前 1 小时通知我" : "系统通知未授权 · 点此开启";
        b2.addView(switchRow(R.drawable.ic_bell, R.color.accent, "到期提醒", sub, Prefs.remindOn(this), !ok, checked -> {
            Prefs.putBool(this, "nb.remind", checked);
            if (checked) Ui.toast(this, "已开启：截止前 1 小时提醒"); else { App.cancelReminders(this); Ui.toast(this, "已关闭到期提醒"); }
            if (checked && !notifGranted()) requestNotifyOrGuide(); else if (checked) rescheduleDue();
            render();
        }, v -> { if (!notifGranted()) requestNotifyOrGuide(); }));
        b2.addView(Ui.divider(this, 64));
        b2.addView(switchRow(R.drawable.ic_add, R.color.purple, "新头条提醒", ok ? "打开 App 或后台刷新时发现新头条就提醒" : "系统通知未授权 · 点此开启",
                Prefs.remindNewOn(this), !ok, checked -> {
                    Prefs.putBool(this, "nb.remind.new", checked);
                    Ui.toast(this, checked ? "已开启：新头条发布提醒" : "已关闭新头条提醒");
                    if (checked && !notifGranted()) requestNotifyOrGuide();
                    render();
                }, v -> { if (!notifGranted()) requestNotifyOrGuide(); }));
        c2.addView(b2);
        addCard(c2);

        // 外观与安全
        content.addView(Ui.section(this, "外观与安全"));
        MaterialCardView c3 = Ui.card(this);
        LinearLayout b3 = new LinearLayout(this);
        b3.setOrientation(LinearLayout.VERTICAL);
        b3.addView(Ui.rowIcon(this, R.drawable.ic_palette, R.color.purple, "色彩模式", null, new String[]{"跟随系统", "浅色", "深色"}[Prefs.appearance(this)], false, v -> appearanceDialog()));
        b3.addView(Ui.divider(this, 64));
        b3.addView(Ui.rowIcon(this, R.drawable.ic_security, R.color.red, "解锁设置", null, Prefs.lockOn(this) ? "指纹 / 面容 / 锁屏" : "未启用", false, v -> toggleLock()));
        c3.addView(b3);
        addCard(c3);

        // 协议与清单
        content.addView(Ui.section(this, "协议与清单"));
        MaterialCardView c4 = Ui.card(this);
        LinearLayout b4 = new LinearLayout(this);
        b4.setOrientation(LinearLayout.VERTICAL);
        b4.addView(Ui.rowIcon(this, R.drawable.ic_doc, R.color.accent, "用户协议", null, "", false, v -> openDoc("用户协议", Api.HOST + "/jsb-files/app/wxb-user-protocol.html")));
        b4.addView(Ui.divider(this, 64));
        b4.addView(Ui.rowIcon(this, R.drawable.ic_privacy, R.color.green, "隐私政策", null, "", false, v -> openDoc("隐私政策", Api.HOST + "/jsb-files/app/wxb-secret.html")));
        b4.addView(Ui.divider(this, 64));
        String qs = "?username=" + enc(account) + "&telephone=" + enc(Util.s(u, "telephone")) + "&name=" + enc(Util.s(u, "name")) + "&unitName=&regionName=";
        b4.addView(Ui.rowIcon(this, R.drawable.ic_list, R.color.orange, "已收集个人信息清单", null, "", false, v -> openDoc("已收集个人信息清单", Api.HOST + "/jsb-files/app/wxb-grxx.html" + qs)));
        b4.addView(Ui.divider(this, 64));
        b4.addView(Ui.rowIcon(this, R.drawable.ic_share, R.color.purple, "与第三方共享个人信息清单", null, "", false, v -> openDoc("与第三方共享个人信息清单", Api.HOST + "/jsb-files/app/wxb-sdk.html")));
        c4.addView(b4);
        addCard(c4);

        // 更新与维护
        content.addView(Ui.section(this, "更新与维护"));
        MaterialCardView c5 = Ui.card(this);
        LinearLayout b5 = new LinearLayout(this);
        b5.setOrientation(LinearLayout.VERTICAL);
        b5.addView(Ui.rowIcon(this, R.drawable.ic_sync, R.color.accent, "更新源", null, Util.sourceHost(this), false, v -> UpdateSheet.editSource(this, this::render)));
        b5.addView(Ui.divider(this, 64));
        b5.addView(Ui.rowIcon(this, R.drawable.ic_info, R.color.accent, "助手版本", "检查本软件更新（专有渠道）", "v" + Api.VERSION, false, v -> UpdateSheet.checkHelperUpdate(this)));
        b5.addView(Ui.divider(this, 64));
        b5.addView(Ui.rowIcon(this, R.drawable.ic_apps, R.color.teal, "记事本版本", "安装包渠道与各平台版本", Prefs.appVer(this), false, v -> UpdateSheet.showInstallPanel(this)));
        b5.addView(Ui.divider(this, 64));
        b5.addView(Ui.rowIcon(this, R.drawable.ic_key, R.color.orange, "APP权限管理", "核对本应用实际权限", "", false, v -> startActivity(new Intent(this, PermissionsActivity.class))));
        b5.addView(Ui.divider(this, 64));
        b5.addView(Ui.rowIcon(this, R.drawable.ic_delete, R.color.pink, "清除缓存", "包括：图片、数据等", "", false, v -> Ui.confirm(this, "清除缓存", "将清除本地缓存图片与临时数据，不影响账号与登录状态。", "清除", false, () -> {
            Prefs.clearAllCaches(this); Ui.toast(this, "已清理");
        })));
        c5.addView(b5);
        addCard(c5);

        // 账号操作
        content.addView(Ui.section(this, "账号与安全"));
        MaterialCardView c6 = Ui.card(this);
        LinearLayout b6 = new LinearLayout(this);
        b6.setOrientation(LinearLayout.VERTICAL);
        b6.addView(Ui.rowIcon(this, R.drawable.ic_swap, R.color.teal, "切换账号", null, "", false, v -> startActivity(new Intent(this, AccountsActivity.class))));
        b6.addView(Ui.divider(this, 64));
        b6.addView(Ui.rowIcon(this, R.drawable.ic_logout, R.color.red, "退出登录", null, "", true, v -> Ui.confirm(this, "退出登录", "退出后需要重新输入账号", "退出登录", true, () -> {
            App.logout(this);
            finish();
        })));
        c6.addView(b6);
        addCard(c6);

        TextView foot = Ui.text(this, "记事本助手 · 原生 Android 版 v" + Api.VERSION, 12, R.color.label3, false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 12), 0, 0);
        content.addView(foot);
    }

    private void addCard(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(this, 10);
        content.addView(v, lp);
    }

    private LinearLayout switchRow(int iconRes, int colorRes, String title, String sub, boolean checked, boolean warn, java.util.function.Consumer<Boolean> onChange, android.view.View.OnClickListener onRow) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(this, 66));
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 11), Ui.dp(this, 12), Ui.dp(this, 11));
        row.setBackgroundResource(Ui.selectable(this));
        row.setOnClickListener(onRow);
        row.addView(Ui.iconTile(this, iconRes, colorRes), new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 13), 0, 0, 0);
        texts.addView(Ui.text(this, title, 16, R.color.label, false));
        TextView s = Ui.text(this, sub, 12, warn ? R.color.orange : R.color.label3, warn);
        s.setPadding(0, Ui.dp(this, 3), Ui.dp(this, 10), 0);
        texts.addView(s);
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        MaterialSwitch sw = new MaterialSwitch(this);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener((btn, on) -> onChange.accept(on));
        row.addView(sw);
        return row;
    }

    private LinearLayout.LayoutParams lpTop(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Ui.dp(this, top);
        return lp;
    }

    private static String enc(String s) { try { return java.net.URLEncoder.encode(s == null ? "" : s, "UTF-8"); } catch (Exception e) { return ""; } }

    private void openDoc(String title, String url) {
        Intent i = new Intent(this, DocActivity.class);
        i.putExtra("title", title); i.putExtra("url", url);
        startActivity(i);
    }

    private EditText editText(String hint, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(inputType);
        e.setTextSize(16);
        e.setTextColor(Ui.color(this, R.color.label));
        e.setHintTextColor(Ui.color(this, R.color.label3));
        e.setBackgroundResource(R.drawable.bg_input);
        e.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        return e;
    }

    private void nicknameDialog() {
        EditText et = editText("昵称", InputType.TYPE_CLASS_TEXT);
        et.setText(Util.s(Prefs.user(this), "name"));
        LinearLayout box = new LinearLayout(this);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        box.addView(et, new LinearLayout.LayoutParams(-1, -2));
        new MaterialAlertDialogBuilder(this).setTitle("修改昵称").setMessage("昵称将显示在积分排行与账号列表里")
                .setView(box).setNegativeButton("取消", null).setPositiveButton("保存", (d, w) -> {
                    String nm = et.getText().toString().trim();
                    if (nm.isEmpty()) { Ui.toast(this, "请输入昵称"); return; }
                    JSONObject u = Prefs.user(this);
                    try { u.put("name", nm).put("nickname", nm); } catch (Exception ignored) {}
                    Prefs.setSession(this, u, Prefs.token(this));
                    Prefs.acctSync(this, u);
                    render();
                    JSONObject b = new JSONObject(); try { b.put("name", nm); } catch (Exception ignored) {}
                    Api.post(this, "user/wapreq/updateNickName", b, (j, e) -> Ui.toast(this, j != null && Util.i(j, "code") == 1 ? "已保存" : "保存失败"));
                }).show();
    }

    private void phoneDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        EditText phone = editText("新手机号", InputType.TYPE_CLASS_PHONE);
        EditText code = editText("短信验证码", InputType.TYPE_CLASS_NUMBER);
        MaterialButton send = Ui.button(this, "发送验证码", 2, null);
        box.addView(phone, new LinearLayout.LayoutParams(-1, -2));
        box.addView(code, lpTop(10));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 44)); slp.topMargin = Ui.dp(this, 10);
        box.addView(send, slp);
        final androidx.appcompat.app.AlertDialog[] dlg = new androidx.appcompat.app.AlertDialog[1];
        send.setOnClickListener(v -> {
            String p = phone.getText().toString().trim();
            if (p.length() != 11 || !p.startsWith("1")) { Ui.toast(this, "请输入正确的手机号"); return; }
            JSONObject b = new JSONObject(); try { b.put("phoneNum", Api.rsaEncrypt(p)); } catch (Exception ignored) {}
            Api.postLogin(this, "login/sendSmsCode", b, null, (j, e) -> Ui.toast(this, j != null && Util.i(j, "code") == 1 ? "验证码已发送" : "发送失败"));
        });
        dlg[0] = new MaterialAlertDialogBuilder(this).setTitle("修改手机号").setMessage("验证码会发送到新号码，用于确认是本人操作")
                .setView(box).setNegativeButton("取消", null).setPositiveButton("保存", null).create();
        dlg[0].show();
        dlg[0].getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String p = phone.getText().toString().trim(), cd = code.getText().toString().trim();
            if (p.length() != 11 || !p.startsWith("1")) { Ui.toast(this, "请输入正确的手机号"); return; }
            if (cd.length() < 4) { Ui.toast(this, "请输入短信验证码"); return; }
            if (p.equals(Prefs.phoneShow(this))) { Ui.toast(this, "新手机号与当前相同"); return; }
            JSONObject b = new JSONObject();
            try { b.put("telephone", p).put("smsCode", cd); } catch (Exception ignored) {}
            Api.postForm(this, "user/updatePhone", b, (j, e) -> {
                if (j != null && Util.i(j, "code") == 1) {
                    JSONObject u = Prefs.user(this);
                    try { u.put("telephone", p); } catch (Exception ignored) {}
                    Prefs.setSession(this, u, Prefs.token(this));
                    Prefs.savePhone(this, p);
                    Prefs.acctSync(this, u);
                    dlg[0].dismiss(); render(); Ui.toast(this, "手机号已修改");
                } else Ui.toast(this, j != null && !Util.s(j, "message").isEmpty() ? Util.s(j, "message") : "修改失败");
            });
        });
    }

    private void appearanceDialog() {
        Ui.singleChoice(this, "色彩模式", new String[]{"跟随系统", "浅色", "深色"}, which -> {
            Prefs.putInt(this, "nb.appearance", which);
            App.applyAppearance(this);
            render();
        });
    }

    private void toggleLock() {
        if (Prefs.lockOn(this)) {
            Prefs.putBool(this, "nb.lock", false);
            Ui.toast(this, "已关闭");
            render();
            return;
        }
        int can = BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
        if (can != BiometricManager.BIOMETRIC_SUCCESS) { Ui.toast(this, "设备未设置指纹、面容或锁屏密码"); return; }
        BiometricPrompt bp = new BiometricPrompt(this, ContextCompat.getMainExecutor(this), new BiometricPrompt.AuthenticationCallback() {
            @Override public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                Prefs.putBool(SettingsActivity.this, "nb.lock", true);
                Ui.toast(SettingsActivity.this, "已开启");
                render();
            }
            @Override public void onAuthenticationError(int code, @NonNull CharSequence msg) {
                if (code != BiometricPrompt.ERROR_NEGATIVE_BUTTON && code != BiometricPrompt.ERROR_USER_CANCELED && code != BiometricPrompt.ERROR_CANCELED)
                    Ui.toast(SettingsActivity.this, "验证未通过");
            }
        });
        bp.authenticate(new BiometricPrompt.PromptInfo.Builder().setTitle("开启解锁保护")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL).build());
    }

    private static boolean pwdOk(String p) {
        if (p == null || p.length() < 8) return false;
        boolean up = false, lo = false, dg = false;
        for (char ch : p.toCharArray()) { if (Character.isUpperCase(ch)) up = true; else if (Character.isLowerCase(ch)) lo = true; else if (Character.isDigit(ch)) dg = true; }
        return up && lo && dg;
    }

    private void passwordDialog() {
        final int[] mode = {0};
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        TextView sub = Ui.text(this, "", 13, R.color.label2, false);
        box.addView(sub);
        EditText oldP = editText("原密码", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText sms = editText("短信验证码", InputType.TYPE_CLASS_NUMBER);
        MaterialButton send = Ui.button(this, "发送验证码", 2, null);
        EditText np = editText("新密码（8 位以上，含大小写字母和数字）", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText np2 = editText("确认新密码", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        TextView links = Ui.text(this, "", 13, R.color.accent, true);
        box.addView(oldP, lpTop(8));
        box.addView(sms, lpTop(8));
        box.addView(send, lpTop(8));
        box.addView(np, lpTop(8));
        box.addView(np2, lpTop(8));
        box.addView(links, lpTop(12));
        final androidx.appcompat.app.AlertDialog[] dlg = new androidx.appcompat.app.AlertDialog[1];
        Runnable renderModes = () -> {
            oldP.setVisibility(mode[0] == 0 ? android.view.View.VISIBLE : android.view.View.GONE);
            sms.setVisibility(mode[0] == 1 ? android.view.View.VISIBLE : android.view.View.GONE);
            send.setVisibility(mode[0] == 1 ? android.view.View.VISIBLE : android.view.View.GONE);
            int m = mode[0];
            sub.setText(m == 0 ? "修改成功后需要用新密码重新登录" : m == 1 ? "验证码将发送到 " + Prefs.phoneShow(this) : "不用原密码和验证码，直接设置新密码");
            links.setText(m == 0 ? "忘记原密码？  无法验证？" : m == 1 ? "使用原密码修改  无法验证？" : "使用原密码修改  使用短信验证码修改");
            if (dlg[0] != null) dlg[0].setTitle(m == 0 ? "修改密码" : m == 1 ? "短信验证码改密" : "强制改密");
        };
        links.setOnClickListener(v -> {
            if (mode[0] == 0) mode[0] = 1; else if (mode[0] == 1) mode[0] = 2; else mode[0] = 0;
            renderModes.run();
        });
        send.setOnClickListener(v -> Api.post(this, "user/sendVerifyCodeBeforeModifyPwd", new JSONObject(), (j, e) -> Ui.toast(this, j != null && Util.i(j, "code") == 1 ? "验证码已发送" : "发送失败")));
        dlg[0] = new MaterialAlertDialogBuilder(this).setTitle("修改密码").setView(box)
                .setNegativeButton("取消", null).setPositiveButton("确认修改", null).create();
        renderModes.run();
        dlg[0].show();
        dlg[0].getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String o = oldP.getText().toString(), nw = np.getText().toString(), nw2 = np2.getText().toString(), cd = sms.getText().toString().trim();
            if (!pwdOk(nw)) { Ui.toast(this, "新密码需 8 位以上，且含大写、小写字母和数字"); return; }
            if (!nw.equals(nw2)) { Ui.toast(this, "两次输入的新密码不一致"); return; }
            if (mode[0] == 0 && o.isEmpty()) { Ui.toast(this, "请输入原密码"); return; }
            if (mode[0] == 0 && o.equals(nw)) { Ui.toast(this, "新密码不能与原密码相同"); return; }
            if (mode[0] == 1 && cd.length() < 4) { Ui.toast(this, "请输入短信验证码"); return; }
            JSONObject b = new JSONObject();
            String path;
            try {
                b.put("encType", 2).put("newPassword", Api.rsaEncrypt(nw));
                if (mode[0] == 0) { path = "user/modifyPwdTwo"; b.put("oldPassword", Api.rsaEncrypt(o)); }
                else if (mode[0] == 1) { path = "user/modifyPwdWithVerifyCode"; b.put("smsCode", cd); }
                else { path = "user/modifyPwdOne"; }
            } catch (Exception e) { return; }
            Ui.Loading ld = new Ui.Loading(this, "正在提交…", null); ld.show();
            Api.post(this, path, b, (j, e) -> {
                ld.dismiss();
                if (j != null && Util.i(j, "code") == 1) {
                    JSONObject u = Prefs.user(this);
                    String acc = Util.s(u, "username"); if (acc.isEmpty()) acc = Util.s(u, "userName");
                    Prefs.savePassword(this, acc, nw);
                    dlg[0].dismiss();
                    Ui.confirm(this, "密码已修改", "请使用新密码重新登录", "重新登录", false, () -> App.logout(this));
                } else Ui.toast(this, j != null && !Util.s(j, "message").isEmpty() ? Util.s(j, "message") : "修改失败");
            });
        });
    }
}
