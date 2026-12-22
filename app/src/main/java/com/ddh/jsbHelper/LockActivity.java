package com.ddh.jsbHelper;

import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;

import org.json.JSONObject;

import java.util.concurrent.Executor;

/** 解锁保护：指纹/面容或系统锁屏密码验证，也可退出登录。 */
public class LockActivity extends AppCompatActivity {
    private boolean prompting = false;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(Ui.color(this, R.color.lock_bg));
        root.setPadding(Ui.dp(this, 40), 0, Ui.dp(this, 40), Ui.dp(this, 40));
        TextView lock = Ui.text(this, "已开启解锁保护", 15, R.color.white, false);
        lock.setAlpha(0.7f);
        root.addView(new android.view.View(this), new LinearLayout.LayoutParams(1, 0, 1));
        TextView name = Ui.text(this, Util.s(Prefs.user(this), "name").isEmpty() ? "记事本助手" : Util.s(Prefs.user(this), "name"), 22, R.color.white, true);
        name.setGravity(Gravity.CENTER);
        root.addView(name);
        TextView tip = Ui.text(this, "已开启解锁保护", 13, R.color.white, false);
        tip.setAlpha(0.6f); tip.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2); tlp.topMargin = Ui.dp(this, 8); tlp.bottomMargin = Ui.dp(this, 28);
        root.addView(tip, tlp);
        MaterialButton unlock = Ui.button(this, "指纹 / 面容解锁", 0, v -> unlock());
        root.addView(unlock, new LinearLayout.LayoutParams(-1, Ui.dp(this, 50)));
        MaterialButton out = Ui.button(this, "退出登录", 1, v -> {
            App.logout(this);
            setResult(999);
            finish();
        });
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 46)); olp.topMargin = Ui.dp(this, 12);
        root.addView(out, olp);
        root.addView(new android.view.View(this), new LinearLayout.LayoutParams(1, 0, 1));
        setContentView(root);
        unlock();
    }

    private void unlock() {
        if (prompting) return;
        int can = BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
        if (can != BiometricManager.BIOMETRIC_SUCCESS) {
            Ui.toast(this, "请先在系统设置里录入指纹、面容或锁屏密码");
            return;
        }
        prompting = true;
        Executor ex = ContextCompat.getMainExecutor(this);
        BiometricPrompt bp = new BiometricPrompt(this, ex, new BiometricPrompt.AuthenticationCallback() {
            @Override public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                prompting = false;
                setResult(RESULT_OK);
                finish();
            }
            @Override public void onAuthenticationError(int code, @NonNull CharSequence msg) {
                prompting = false;
                if (code != BiometricPrompt.ERROR_NEGATIVE_BUTTON && code != BiometricPrompt.ERROR_USER_CANCELED && code != BiometricPrompt.ERROR_CANCELED)
                    Ui.toast(LockActivity.this, msg.toString());
            }
        });
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("解锁记事本助手")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build();
        bp.authenticate(info);
    }

    @Override public void onBackPressed() { /* 解锁页不可绕过 */ }
}
