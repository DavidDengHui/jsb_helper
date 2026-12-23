package com.ddh.jsbHelper;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 忘记密码：短信验证码重置 / 本机已登录账号强制重置（iOS 2.9.69 登录页忘记密码流程）。 */
public class ForgotPasswordActivity extends AppCompatActivity {
    private int mode = 0; // 0 短信验证码重置，1 本机账号强制重置
    private int count = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private EditText etPhone, etCode, etNew, etConfirm;
    private MaterialButton btnSend, btnSubmit;
    private TextView tvTip;
    private LinearLayout smsBox, forceBox;
    private ChipGroup accountGroup;
    private final List<JSONObject> forceAccounts = new ArrayList<>();
    private JSONObject selectedForce;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.color(this, R.color.group_bg));
        MaterialToolbar tb = new MaterialToolbar(this);
        tb.setTitle("重置密码");
        tb.setTitleTextColor(Ui.color(this, R.color.label));
        tb.setNavigationIcon(R.drawable.ic_back);
        tb.setNavigationOnClickListener(v -> finish());
        tb.setBackgroundColor(Ui.color(this, R.color.group_bg));
        root.addView(tb, new LinearLayout.LayoutParams(-1, Ui.dp(this, 56)));

        ScrollView sv = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        content.setPadding(pad, Ui.dp(this, 8), pad, Ui.dp(this, 32));

        TextView sub = Ui.text(this, "新密码需 8 位以上，且含大写、小写字母和数字。\n短信验证码重置会验证手机号；本机强制重置仅支持本机仍保留登录态的账号。", 13, R.color.label2, false);
        sub.setLineSpacing(0, 1.3f);
        content.addView(sub);

        ChipGroup modeGroup = new ChipGroup(this);
        modeGroup.setSingleLine(true);
        modeGroup.setSingleSelection(true);
        modeGroup.setSelectionRequired(true);
        Chip c0 = Ui.chip(this, "短信验证码重置", true, null);
        c0.setId(View.generateViewId());
        Chip c1 = Ui.chip(this, "本机账号强制重置", false, null);
        c1.setId(View.generateViewId());
        modeGroup.addView(c0); modeGroup.addView(c1);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-1, -2);
        mlp.topMargin = Ui.dp(this, 12); mlp.bottomMargin = Ui.dp(this, 8);
        content.addView(modeGroup, mlp);
        modeGroup.setOnCheckedStateChangeListener((g, ids) -> {
            mode = ids.isEmpty() || ids.get(0) == c0.getId() ? 0 : 1;
            smsBox.setVisibility(mode == 0 ? View.VISIBLE : View.GONE);
            forceBox.setVisibility(mode == 1 ? View.VISIBLE : View.GONE);
            tvTip.setText("");
        });

        smsBox = new LinearLayout(this);
        smsBox.setOrientation(LinearLayout.VERTICAL);
        etPhone = editText("手机号", InputType.TYPE_CLASS_PHONE);
        etCode = editText("短信验证码", InputType.TYPE_CLASS_NUMBER);
        btnSend = Ui.button(this, "获取验证码", 2, v -> sendCode());
        smsBox.addView(etPhone, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1);
        clp.topMargin = Ui.dp(this, 10);
        row.addView(etCode, clp);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, Ui.dp(this, 46));
        slp.topMargin = Ui.dp(this, 10); slp.leftMargin = Ui.dp(this, 8);
        row.addView(btnSend, slp);
        smsBox.addView(row);
        content.addView(smsBox);

        etNew = editText("新密码", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        etConfirm = editText("确认新密码", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        content.addView(etNew, lpTop(10));
        content.addView(etConfirm, lpTop(10));

        forceBox = new LinearLayout(this);
        forceBox.setOrientation(LinearLayout.VERTICAL);
        forceBox.setVisibility(View.GONE);
        TextView fh = Ui.text(this, "选择本机仍保留登录态的账号", 13, R.color.label2, true);
        fh.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
        forceBox.addView(fh);
        accountGroup = new ChipGroup(this);
        accountGroup.setSingleSelection(true);
        accountGroup.setSelectionRequired(true);
        List<JSONObject> list = Prefs.acctList(this);
        for (JSONObject it : list) {
            if (Util.s(it, "token").isEmpty()) continue;
            String acc = Prefs.acctUserName(it);
            if (acc.isEmpty()) acc = Util.s(it, "userId");
            if (acc.isEmpty()) continue;
            String nm = Util.s(it, "name"); if (nm.isEmpty()) nm = "未命名";
            Chip chip = Ui.chip(this, nm + "（" + acc + "）", forceAccounts.isEmpty(), null);
            chip.setId(View.generateViewId());
            final JSONObject fAcc = it;
            chip.setTag(forceAccounts.size());
            forceAccounts.add(it);
            accountGroup.addView(chip);
        }
        forceBox.addView(accountGroup);
        if (forceAccounts.isEmpty()) {
            TextView none = Ui.text(this, "本机没有仍保留登录态的账号，请使用短信验证码重置。", 13, R.color.orange, false);
            none.setPadding(0, Ui.dp(this, 6), 0, 0);
            forceBox.addView(none);
        } else selectedForce = forceAccounts.get(0);
        accountGroup.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            View v = g.findViewById(ids.get(0));
            if (v != null && v.getTag() instanceof Integer) {
                int idx = (Integer) v.getTag();
                if (idx >= 0 && idx < forceAccounts.size()) selectedForce = forceAccounts.get(idx);
            }
        });
        content.addView(forceBox);

        tvTip = Ui.text(this, "", 13, R.color.red, false);
        tvTip.setGravity(Gravity.CENTER);
        tvTip.setMinHeight(Ui.dp(this, 40));
        tvTip.setPadding(0, Ui.dp(this, 8), 0, 0);
        content.addView(tvTip);

        btnSubmit = Ui.button(this, "确认重置密码", 0, v -> submit());
        content.addView(btnSubmit, new LinearLayout.LayoutParams(-1, Ui.dp(this, 50)));
        sv.addView(content);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    private LinearLayout.LayoutParams lpTop(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Ui.dp(this, top);
        return lp;
    }

    private EditText editText(String hint, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(inputType);
        e.setSingleLine(true);
        e.setTextSize(16);
        e.setTextColor(Ui.color(this, R.color.label));
        e.setHintTextColor(Ui.color(this, R.color.label3));
        e.setBackgroundResource(R.drawable.bg_input);
        e.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        return e;
    }

    private static String val(EditText e) { return e.getText() == null ? "" : e.getText().toString().trim(); }

    private static boolean pwdOk(String p) {
        if (p == null || p.length() < 8) return false;
        boolean up = false, lo = false, dg = false;
        for (char ch : p.toCharArray()) { if (Character.isUpperCase(ch)) up = true; else if (Character.isLowerCase(ch)) lo = true; else if (Character.isDigit(ch)) dg = true; }
        return up && lo && dg;
    }

    private void sendCode() {
        String p = val(etPhone);
        if (p.length() != 11) { tvTip.setText("请输入 11 位手机号"); return; }
        btnSend.setEnabled(false);
        tvTip.setText("");
        JSONObject b = new JSONObject();
        try { b.put("phoneNum", Api.rsaEncrypt(p)); } catch (Exception ignored) {}
        Api.postLogin(this, "login/sendSmsCode", b, null, (j, e) -> {
            if (j != null && Util.i(j, "code") == 1) {
                Ui.toast(this, "验证码已发送");
                count = 60;
                btnSend.setText("60S");
                handler.postDelayed(new Runnable() {
                    @Override public void run() {
                        count--;
                        if (count <= 0) { btnSend.setText("获取验证码"); btnSend.setEnabled(true); }
                        else { btnSend.setText(count + "S"); handler.postDelayed(this, 1000); }
                    }
                }, 1000);
            } else {
                btnSend.setEnabled(true);
                tvTip.setText(j != null && !Util.s(j, "message").isEmpty() ? Util.s(j, "message") : "发送失败");
            }
        });
    }

    private void submit() {
        String nw = val(etNew), cf = val(etConfirm);
        if (!pwdOk(nw)) { tvTip.setText("新密码需 8 位以上，且含大写、小写字母和数字"); return; }
        if (!nw.equals(cf)) { tvTip.setText("两次输入的新密码不一致"); return; }
        if (mode == 0) {
            String p = val(etPhone), cd = val(etCode);
            if (p.length() != 11) { tvTip.setText("请输入 11 位手机号"); return; }
            if (cd.length() < 4) { tvTip.setText("请输入短信验证码"); return; }
            tvTip.setText("");
            JSONObject body = new JSONObject();
            try { body.put("encType", 2).put("phoneNum", Api.rsaEncrypt(p)).put("smsCode", cd); } catch (Exception ignored) {}
            Ui.Loading ld = new Ui.Loading(this, "正在验证验证码…", null);
            ld.show();
            Api.postLogin(this, "login/wapLogin", body, null, (j, e) -> {
                if (e != null) { ld.dismiss(); tvTip.setText("网络异常"); return; }
                if (j == null || Util.i(j, "code") != 1) {
                    ld.dismiss();
                    tvTip.setText(j != null && !Util.s(j, "message").isEmpty() ? Util.s(j, "message") : "验证码验证失败");
                    return;
                }
                JSONObject d = Util.obj(j, "data");
                String tk = Util.s(d, "token");
                if (tk.isEmpty()) { ld.dismiss(); tvTip.setText("验证返回异常，请重试"); return; }
                ld.setText("正在重置密码…");
                JSONObject b2 = new JSONObject();
                try { b2.put("encType", 2).put("newPassword", Api.rsaEncrypt(nw)); } catch (Exception ignored) {}
                Api.postWithToken(this, "user/modifyPwdOne", b2, tk, true, (j2, e2) -> {
                    ld.dismiss();
                    if (e2 != null) { tvTip.setText("网络异常"); return; }
                    if (j2 == null || Util.i(j2, "code") != 1) {
                        tvTip.setText(j2 != null && !Util.s(j2, "message").isEmpty() ? Util.s(j2, "message") : "重置失败");
                        return;
                    }
                    String acc = Prefs.acctUserName(d);
                    if (acc.isEmpty()) acc = p;
                    Prefs.savePassword(this, acc, nw);
                    returnResult(acc);
                });
            });
        } else {
            if (selectedForce == null) { tvTip.setText("请选择一个本机登录过的账号，或改用短信验证码重置"); return; }
            final JSONObject acc = selectedForce;
            final String tk = Util.s(acc, "token");
            if (tk.isEmpty()) { tvTip.setText("本机登录状态已失效，请改用短信验证码重置"); return; }
            tvTip.setText("");
            JSONObject b2 = new JSONObject();
            try { b2.put("encType", 2).put("newPassword", Api.rsaEncrypt(nw)); } catch (Exception ignored) {}
            Ui.Loading ld = new Ui.Loading(this, "正在重置密码…", null);
            ld.show();
            Api.postWithToken(this, "user/modifyPwdOne", b2, tk, true, (j, e) -> {
                ld.dismiss();
                if (e != null) { tvTip.setText("网络异常"); return; }
                int code = j == null ? -1 : Util.i(j, "code");
                if (code == -2) { tvTip.setText("本机登录状态已失效，请改用短信验证码重置"); return; }
                if (code != 1) { tvTip.setText(j != null && !Util.s(j, "message").isEmpty() ? Util.s(j, "message") : "重置失败"); return; }
                String acct = Prefs.acctUserName(acc);
                Prefs.savePassword(this, acct, nw);
                returnResult(acct);
            });
        }
    }

    private void returnResult(String account) {
        Ui.toast(this, "密码已重置，请用新密码登录");
        Intent data = new Intent();
        data.putExtra("account", account);
        setResult(RESULT_OK, data);
        finish();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
