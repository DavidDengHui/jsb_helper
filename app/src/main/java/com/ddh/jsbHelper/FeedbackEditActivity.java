package com.ddh.jsbHelper;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** 新建反馈：文字 + 最多 3 张图片，逐张压缩上传后拼接 HTML 提交。 */
public class FeedbackEditActivity extends AppCompatActivity {
    private EditText content;
    private LinearLayout imgRow;
    private final List<String> paths = new ArrayList<>();
    private final List<Bitmap> bitmaps = new ArrayList<>();
    private boolean busy = false, submitting = false;
    private ActivityResultLauncher<PickVisualMediaRequest> picker;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.color(this, R.color.group_bg));
        MaterialToolbar tb = new MaterialToolbar(this);
        tb.setTitle("新建反馈"); tb.setTitleTextColor(Ui.color(this, R.color.label));
        tb.setNavigationIcon(R.drawable.ic_back); tb.setNavigationOnClickListener(v -> finish());
        tb.setBackgroundColor(Ui.color(this, R.color.group_bg));
        android.view.MenuItem send = tb.getMenu().add(0, 1, 0, "提交");
        send.setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS);
        tb.setOnMenuItemClickListener(item -> { if (item.getItemId() == 1) { submit(); return true; } return false; });
        root.addView(tb, new LinearLayout.LayoutParams(-1, Ui.dp(this, 56)));
        content = new EditText(this);
        content.setHint("请描述你遇到的问题或建议");
        content.setMinLines(6);
        content.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        content.setTextSize(16);
        content.setTextColor(Ui.color(this, R.color.label));
        content.setHintTextColor(Ui.color(this, R.color.label3));
        content.setBackgroundResource(R.drawable.bg_input);
        content.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 180));
        clp.setMargins(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        root.addView(content, clp);
        imgRow = new LinearLayout(this);
        imgRow.setOrientation(LinearLayout.HORIZONTAL);
        imgRow.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 8));
        root.addView(imgRow, new LinearLayout.LayoutParams(-1, -2));
        com.google.android.material.button.MaterialButton add = Ui.button(this, "添加图片（最多 3 张）", 2, v -> pick());
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 48));
        alp.setMargins(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 12));
        root.addView(add, alp);
        TextViewHelper tip = new TextViewHelper(this, "提交后可在「我的反馈」查看回复与处理进度。");
        tip.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        root.addView(tip);
        setContentView(root);
        picker = registerForActivityResult(new ActivityResultContracts.PickMultipleVisualMedia(3), uris -> {
            if (uris == null || uris.isEmpty()) return;
            List<Uri> q = new ArrayList<>(uris);
            uploadNext(q);
        });
    }

    private void pick() {
        if (busy) { Ui.toast(this, "图片还在上传"); return; }
        int left = 3 - paths.size();
        if (left <= 0) { Ui.toast(this, "最多 3 张图片"); return; }
        picker.launch(new PickVisualMediaRequest.Builder().setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());
    }

    private void uploadNext(List<Uri> q) {
        if (q.isEmpty()) { busy = false; Ui.toast(this, "图片已添加"); return; }
        if (paths.size() >= 3) { busy = false; Ui.toast(this, "最多 3 张图片"); return; }
        Uri u = q.remove(0);
        busy = true;
        byte[] data;
        Bitmap bm;
        try (InputStream in = getContentResolver().openInputStream(u)) {
            bm = BitmapFactory.decodeStream(in);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            if (bm == null) { uploadNext(q); return; }
            bm.compress(Bitmap.CompressFormat.JPEG, 80, bo);
            data = bo.toByteArray();
        } catch (Exception e) { uploadNext(q); return; }
        Ui.toast(this, "上传中…");
        Api.uploadImage(this, data, (path, msg) -> {
            if (path != null && !path.isEmpty()) {
                paths.add(path); bitmaps.add(bm);
                ImageView iv = new ImageView(this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setImageBitmap(bm);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 76));
                lp.rightMargin = Ui.dp(this, 8);
                imgRow.addView(iv, lp);
                busy = !q.isEmpty();
                uploadNext(q);
            } else { busy = false; Ui.toast(this, msg == null ? "上传失败" : msg); }
        });
    }

    private void submit() {
        if (submitting) return;
        if (busy) { Ui.toast(this, "图片还在上传"); return; }
        String text = content.getText().toString().trim();
        if (text.isEmpty()) { Ui.toast(this, "请填写反馈内容"); return; }
        String feedback;
        if (paths.isEmpty()) feedback = text;
        else {
            String esc = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br/>");
            StringBuilder sb = new StringBuilder(esc);
            for (String p : paths) sb.append("<p><img src=\"").append(p).append("\"/></p>");
            feedback = sb.toString();
        }
        JSONObject b = new JSONObject();
        try { b.put("feedback", feedback).put("questionType", 2); } catch (Exception ignored) {}
        submitting = true;
        Api.post(this, "wxbFeedback/insert", b, (j, e) -> {
            submitting = false;
            if (j != null && Util.i(j, "code") == 1) { Ui.toast(this, "已提交"); setResult(RESULT_OK); finish(); }
            else Ui.toast(this, j != null && !Util.s(j, "message").isEmpty() ? Util.s(j, "message") : "提交失败");
        });
    }

    static class TextViewHelper extends androidx.appcompat.widget.AppCompatTextView {
        TextViewHelper(android.content.Context c, String s) {
            super(c);
            setText(s); setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
            setTextColor(Ui.color(c, R.color.label3));
        }
    }
}
