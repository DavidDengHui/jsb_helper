package com.ddh.jsbHelper;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.ViewGroup;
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

/** APP 权限管理：按本应用实际声明与使用的 Android 权限逐项自检，可申请、可跳系统设置。 */
public class PermissionsActivity extends AppCompatActivity {
    private LinearLayout listBox;
    private ActivityResultLauncher<String> notifLauncher;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        notifLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            Prefs.putBool(this, "nb.perm.notif.asked", true);
            render();
            Ui.toast(this, granted ? "通知已开启" : "未获得通知权限");
        });
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.color(this, R.color.group_bg));

        MaterialToolbar tb = new MaterialToolbar(this);
        tb.setTitle("APP 权限管理");
        tb.setTitleTextColor(Ui.color(this, R.color.label));
        tb.setNavigationIcon(R.drawable.ic_back);
        tb.setNavigationOnClickListener(v -> finish());
        tb.setBackgroundColor(Ui.color(this, R.color.group_bg));
        root.addView(tb, new LinearLayout.LayoutParams(-1, Ui.dp(this, 56)));

        ScrollView sv = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        content.setPadding(pad, Ui.dp(this, 4), pad, Ui.dp(this, 20));
        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(listBox);
        TextView note = Ui.text(this, "点一下未授权的项即可申请；已拒绝或已关闭的项需要到系统设置里手动开启。\n\n本应用不申请短信、通讯录、定位、相机、麦克风、存储、设备动作、应用列表等权限；若系统权限页显示可选特殊权限，保持关闭即可。", 12, R.color.label3, false);
        note.setLineSpacing(0, 1.35f);
        note.setPadding(Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6), 0);
        content.addView(note);
        sv.addView(content);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        MaterialButton open = Ui.button(this, "打开系统权限设置", 0, v -> openAppSettings());
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 50));
        olp.setMargins(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 14));
        root.addView(open, olp);
        setContentView(root);
        render();
    }

    @Override protected void onResume() { super.onResume(); if (listBox != null) render(); }

    private boolean notifGranted() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false;
        return NotificationManagerCompat.from(this).areNotificationsEnabled();
    }

    private void render() {
        listBox.removeAllViews();
        listBox.addView(row(R.drawable.ic_bell, R.color.accent, "通知", "到期提醒、新头条与更新通知",
                notifGranted() ? "已允许" : "未授权", notifGranted(), v -> onNotifyClick()));

        boolean bioOk = BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS;
        listBox.addView(row(R.drawable.ic_security, R.color.green, "指纹 / 面容 / 锁屏", "解锁保护与敏感操作验证",
                bioOk ? "可验证" : "未设置", bioOk, v -> onBioClick(bioOk)));

        listBox.addView(row(R.drawable.ic_image, R.color.purple, "照片和视频", "系统照片选择器（无需额外权限）", "可用", true, v -> Ui.toast(this, "系统照片选择器无需额外授权")));
        listBox.addView(row(R.drawable.ic_globe, R.color.teal, "网络访问", "登录、列表、统计、上传与更新检查", "已允许", true, v -> Ui.toast(this, "网络访问为安装时权限，始终允许")));
        listBox.addView(row(R.drawable.ic_clipboard, R.color.orange, "剪贴板", "仅前台复制账号、工号与链接", "可用", true, v -> Ui.toast(this, "本应用只在前台写入剪贴板")));
    }

    private android.view.View row(int iconRes, int colorRes, String title, String desc, String status, boolean ok, android.view.View.OnClickListener click) {
        MaterialCardView card = Ui.card(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12));
        box.setBackgroundResource(Ui.selectable(this));
        box.setOnClickListener(click);

        box.addView(Ui.iconTile(this, iconRes, colorRes), new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 6), 0);
        texts.addView(Ui.text(this, title, 16, R.color.label, false));
        TextView d = Ui.text(this, desc, 12, R.color.label3, false);
        d.setPadding(0, Ui.dp(this, 3), 0, 0);
        texts.addView(d);
        box.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));

        TextView st = Ui.text(this, status, 14, ok ? R.color.label2 : R.color.orange, true);
        st.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 2), 0);
        box.addView(st);
        box.addView(Ui.text(this, "›", 22, R.color.label3, false));
        card.addView(box);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(this, 8);
        card.setLayoutParams(lp);
        return card;
    }

    private void onNotifyClick() {
        if (notifGranted()) { Ui.toast(this, "该项已授权"); return; }
        if (Build.VERSION.SDK_INT >= 33 && !Prefs.bool(this, "nb.perm.notif.asked", false)
                && !androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.POST_NOTIFICATIONS)) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        new MaterialAlertDialogBuilder(this).setTitle("需要到设置里打开")
                .setMessage("系统只会询问一次，再次开启需要手动进入系统设置。")
                .setNegativeButton("取消", null).setPositiveButton("去设置", (d, w) -> openAppSettings()).show();
    }

    private void onBioClick(boolean ok) {
        if (!ok) {
            Ui.toast(this, "设备未设置指纹、面容或锁屏密码，请先到系统设置录入");
            return;
        }
        BiometricPrompt bp = new BiometricPrompt(this, ContextCompat.getMainExecutor(this), new BiometricPrompt.AuthenticationCallback() {
            @Override public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) { Ui.toast(PermissionsActivity.this, "验证通过"); }
            @Override public void onAuthenticationError(int code, @NonNull CharSequence msg) {
                if (code != BiometricPrompt.ERROR_NEGATIVE_BUTTON && code != BiometricPrompt.ERROR_USER_CANCELED && code != BiometricPrompt.ERROR_CANCELED)
                    Ui.toast(PermissionsActivity.this, "验证未通过");
            }
        });
        bp.authenticate(new BiometricPrompt.PromptInfo.Builder().setTitle("验证指纹 / 面容 / 锁屏密码")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL).build());
    }

    private void openAppSettings() {
        try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
        catch (Exception e) { Ui.toast(this, "无法打开系统设置"); }
    }
}
