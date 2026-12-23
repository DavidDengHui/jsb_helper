package com.ddh.jsbHelper;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/** 登录页：短信登录 / 密码登录（RSA 加密 + 图形验证码）与已登录账号快捷进入。 */
public class LoginActivity extends AppCompatActivity {
    private int mode = 0;
    private int count = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String captchaToken = "", captchaUrl = "";
    private boolean capRetry = false, busy = false;
    private View smsBox, pwdBox;
    private boolean addMode = false;
    private TextInputEditText etPhone, etCode, etAcct, etPwd, etCaptcha;
    private MaterialButton btnSend, btnLogin, btnPick;
    private TextView tvTip;
    private ImageView ivCaptcha;
    private TextView btnForgot;
    private MaterialButtonToggleGroup modeGroupRef;
    private androidx.activity.result.ActivityResultLauncher<Intent> forgotLauncher;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        addMode = getIntent().getBooleanExtra("add_mode", false);
        if (BuildConfig.DEBUG && getIntent().getBooleanExtra("demo", false)) {
            startActivity(new Intent(this, MainActivity.class).putExtra("demo", true));
            finish();
            return;
        }
        if (!addMode && !Prefs.token(this).isEmpty()) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_login);
        forgotLauncher = registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                String acc = result.getData().getStringExtra("account");
                if (acc != null && !acc.isEmpty()) etAcct.setText(acc);
                modeGroupRef.check(R.id.btnModePwd);
                mode = 1; smsBox.setVisibility(View.GONE); pwdBox.setVisibility(View.VISIBLE);
                etPwd.setText(""); etCaptcha.setText("");
                loadCaptcha();
                setTip("密码已重置，请输入新密码登录");
            }
        });
        smsBox = findViewById(R.id.smsBox);
        pwdBox = findViewById(R.id.pwdBox);
        etPhone = findViewById(R.id.etPhone);
        etCode = findViewById(R.id.etCode);
        etAcct = findViewById(R.id.etAcct);
        etPwd = findViewById(R.id.etPwd);
        etCaptcha = findViewById(R.id.etCaptcha);
        btnSend = findViewById(R.id.btnSend);
        btnLogin = findViewById(R.id.btnLogin);
        btnPick = findViewById(R.id.btnPickSaved);
        tvTip = findViewById(R.id.tvTip);
        ivCaptcha = findViewById(R.id.ivCaptcha);
        MaterialButtonToggleGroup group = findViewById(R.id.modeGroup);
        modeGroupRef = group;
        btnForgot = findViewById(R.id.btnForgot);
        btnForgot.setOnClickListener(v -> forgotLauncher.launch(new Intent(this, ForgotPasswordActivity.class)));

        group.addOnButtonCheckedListener((g, checkedId, isChecked) -> {
            if (!isChecked) return;
            mode = checkedId == R.id.btnModePwd ? 1 : 0;
            smsBox.setVisibility(mode == 0 ? View.VISIBLE : View.GONE);
            pwdBox.setVisibility(mode == 1 ? View.VISIBLE : View.GONE);
            tvTip.setText("");
            if (mode == 1 && captchaToken.isEmpty()) loadCaptcha();
        });

        btnSend.setOnClickListener(v -> sendCode());
        btnLogin.setOnClickListener(v -> doLogin());
        btnPick.setOnClickListener(v -> pickSaved());
        ivCaptcha.setOnClickListener(v -> loadCaptcha());
        etCode.setOnEditorActionListener((v, id, e) -> { doLogin(); return true; });
        etCaptcha.setOnEditorActionListener((v, id, e) -> { doLogin(); return true; });

        String prefill = Prefs.str(this, "nb.prefill", "");
        boolean pfPwd = !prefill.isEmpty();
        if (pfPwd) {
            etAcct.setText(prefill);
            Prefs.put(this, "nb.prefill", null);
            group.check(R.id.btnModePwd);
            mode = 1; smsBox.setVisibility(View.GONE); pwdBox.setVisibility(View.VISIBLE);
        } else {
            String want = null;
            for (JSONObject it : Prefs.acctList(this)) {
                String u = Prefs.acctUserName(it);
                if (!u.isEmpty() && Prefs.getPassword(this, u) != null) { want = u; break; }
            }
            if (want == null) for (String a : Prefs.passwordAccounts(this)) if (Prefs.getPassword(this, a) != null) { want = a; break; }
            if (want != null) {
                etAcct.setText(want);
                String pw = Prefs.getPassword(this, want);
                if (pw != null) etPwd.setText(pw);
                group.check(R.id.btnModePwd);
                mode = 1; smsBox.setVisibility(View.GONE); pwdBox.setVisibility(View.VISIBLE);
            }
        }
        loadCaptcha();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void setTip(String s) { tvTip.setText(s == null ? "" : s); }

    private void loadCaptcha() {
        Api.getFresh("login/getImageCode", (j, e) -> {
            if (j == null || Util.i(j, "code") != 1) return;
            JSONObject d = Util.obj(j, "data");
            String u = Util.s(d, "url");
            String tk = Util.s(d, "token");
            if (u.isEmpty()) return;
            captchaUrl = u;
            captchaToken = tk;
            if (!captchaToken.isEmpty() && captchaToken.equals(Prefs.token(this)) && !capRetry) {
                capRetry = true; captchaToken = "";
                loadCaptcha();
                return;
            }
            String full = u.startsWith("http") ? u : Util.signedUrl(u);
            ImageLoader.loadFull(full, (bmJson, err) -> {
                if (bmJson != null) {
                    try {
                        Bitmap bm = (Bitmap) bmJson.get("_bitmap");
                        ivCaptcha.setImageBitmap(bm);
                    } catch (Exception ignored) {}
                }
            });
        });
    }

    private void sendCode() {
        String p = txt(etPhone);
        if (p.length() != 11) { setTip("请输入 11 位手机号"); return; }
        btnSend.setEnabled(false);
        setTip("");
        JSONObject body = new JSONObject();
        try { body.put("phoneNum", Api.rsaEncrypt(p)); } catch (Exception ignored) {}
        Api.postLogin(this, "login/sendSmsCode", body, null, (j, e) -> {
            if (j != null && Util.i(j, "code") == 1) {
                Ui.toast(this, "验证码已发送");
                count = 60;
                btnSend.setText("60S");
                handler.postDelayed(new Runnable() {
                    @Override public void run() {
                        count--;
                        if (count <= 0) {
                            btnSend.setText("获取验证码");
                            btnSend.setEnabled(true);
                        } else {
                            btnSend.setText(count + "S");
                            handler.postDelayed(this, 1000);
                        }
                    }
                }, 1000);
            } else {
                btnSend.setEnabled(true);
                setTip(j != null && !Util.s(j, "message").isEmpty() ? Util.s(j, "message") : (e != null && e.getMessage() != null ? e.getMessage() : "发送失败"));
            }
        });
    }

    private void doLogin() {
        if (busy) return;
        setTip("");
        if (mode == 0) {
            String p = txt(etPhone), c = txt(etCode);
            if (p.length() != 11) { setTip("请输入 11 位手机号"); return; }
            if (c.length() < 4) { setTip("请输入短信验证码"); return; }
            JSONObject body = new JSONObject();
            try { body.put("encType", 2).put("phoneNum", Api.rsaEncrypt(p)).put("smsCode", c); } catch (Exception ignored) {}
            busy = true; btnLogin.setEnabled(false);
            Api.postLogin(this, "login/wapLogin", body, null, (j, e) -> finishLogin(j, e));
        } else {
            String a = txt(etAcct), pw = text(etPwd), ic = txt(etCaptcha);
            if (a.isEmpty()) { setTip("请输入账号"); return; }
            if (pw.isEmpty()) { setTip("请输入密码"); return; }
            if (ic.isEmpty()) { setTip("请输入图形验证码"); return; }
            if (captchaToken.isEmpty()) {
                etCaptcha.setText("");
                loadCaptcha();
                setTip("验证码已刷新，请重新输入");
                return;
            }
            JSONObject body = new JSONObject();
            try {
                body.put("encType", 2).put("username", Api.rsaEncrypt(a)).put("password", Api.rsaEncrypt(pw)).put("imageCode", ic);
            } catch (Exception ignored) {}
            busy = true; btnLogin.setEnabled(false);
            Api.postLogin(this, "login/wapLogin", body, captchaToken, (j, e) -> finishLogin(j, e));
        }
    }

    private void finishLogin(JSONObject j, Exception e) {
        busy = false;
        btnLogin.setEnabled(true);
        if (e != null) { setTip(e.getMessage() == null ? "登录失败" : e.getMessage()); return; }
        if (j == null || Util.i(j, "code") != 1) {
            setTip(j != null && !Util.s(j, "message").isEmpty() ? Util.s(j, "message") : "登录失败");
            if (mode == 1) { etCaptcha.setText(""); loadCaptcha(); }
            return;
        }
        JSONObject d = j.optJSONObject("data");
        if (d == null) { setTip("返回异常"); return; }
        String tk = Util.s(d, "token");
        if (tk.isEmpty()) { setTip("登录返回异常"); return; }
        JSONObject su;
        try { su = new JSONObject(d.toString()); } catch (Exception ex) { setTip("返回异常"); return; }
        final JSONObject fsu = su;
        String respUid = Util.s(su, "userId");
        Api.verify(this, tk, (ok, owner) -> {
            if (!owner.isEmpty() && !respUid.isEmpty() && !owner.equals(respUid)) {
                etCaptcha.setText("");
                loadCaptcha();
                setTip("登录状态异常，请重新输入验证码");
                return;
            }
            commitLogin(fsu, tk);
        });
    }

    private void commitLogin(JSONObject su, String tk) {
        try { su.put("token", tk); } catch (Exception ignored) {}
        String un = Prefs.acctUserName(su);
        if (mode == 1) {
            String acc = un.isEmpty() ? txt(etAcct) : un;
            Prefs.savePassword(this, acc, text(etPwd));
        }
        Prefs.setSession(this, su, tk);
        if (mode == 0) {
            String typed = txt(etPhone);
            if (typed.length() == 11) Prefs.savePhone(this, typed);
        }
        Prefs.mapId(this, Util.s(su, "userId"), un, Util.s(su, "name"));
        Prefs.acctSync(this, su);
        if (addMode) { setResult(RESULT_OK); finish(); return; }
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    private void pickSaved() {
        List<JSONObject> list = Prefs.acctList(this);
        if (list.isEmpty()) { Ui.toast(this, "还没有保存过的账号"); return; }
        String[] items = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            JSONObject it = list.get(i);
            String nm = Util.s(it, "name");
            if (nm.isEmpty()) nm = "未命名";
            String acc = Util.s(it, "username");
            if (acc.isEmpty()) acc = Util.s(it, "telephone");
            items[i] = acc.isEmpty() ? nm : nm + "（" + acc + "）";
        }
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("选择已登录账号")
                .setMessage("点一下可直接进入，过期则需重输密码")
                .setItems(items, (d, which) -> useAccount(list.get(which)))
                .setNegativeButton("取消", null).show();
    }

    private void useAccount(JSONObject it) {
        String acc = Util.s(it, "username");
        if (acc.isEmpty()) acc = Util.s(it, "telephone");
        final String facc = acc;
        final String ftk = Util.s(it, "token");
        String tk = ftk;
        if (tk.isEmpty()) { Ui.toast(this, "请输入密码登录"); return; }
        final String sk = Prefs.sessKey(this);
        String want = Util.s(it, "userId");
        String un = Util.s(it, "username");
        Ui.Loading ld = new Ui.Loading(this, "正在登录…", null);
        ld.show();
        Api.verify(this, tk, (ok, owner) -> {
            ld.dismiss();
            if (!sk.equals(Prefs.sessKey(this))) return;
            if (!ok) { Ui.toast(this, "该账号已过期，请输入密码"); return; }
            if (!want.isEmpty() && !owner.isEmpty() && !want.equals(owner)) { Ui.toast(this, "该账号登录已失效，请重新登录"); return; }
            JSONObject u;
            try {
                u = new JSONObject(it.toString());
                if (!owner.isEmpty()) u.put("userId", owner);
                u.put("username", un.isEmpty() ? facc : un);
                u.put("token", ftk);
            } catch (Exception ex) { Ui.toast(this, "该账号数据异常，请重新登录"); return; }
            Prefs.setSession(this, u, ftk);
            Prefs.mapId(this, owner, Util.s(u, "username"), Util.s(u, "name"));
            Prefs.acctSync(this, u);
            startActivity(new Intent(this, MainActivity.class));
            finish();
        });
    }

    private static String text(EditText e) {
        return e.getText() == null ? "" : e.getText().toString();
    }

    private static String txt(EditText e) {
        String s = text(e).trim();
        return TextUtils.isEmpty(s) ? "" : s;
    }
}
