package com.ddh.jsbHelper;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.method.LinkMovementMethod;
import android.text.util.Linkify;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** 原生文档页：协议、公告、反馈详情等 HTML 统一用系统 TextView 渲染，不引入 WebView。 */
public class DocActivity extends AppCompatActivity {
    private TextView body;
    private ProgressBar progress;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.color(this, R.color.group_bg));
        MaterialToolbar tb = new MaterialToolbar(this);
        tb.setTitle(getIntent().getStringExtra("title") == null ? "文档" : getIntent().getStringExtra("title"));
        tb.setTitleTextColor(Ui.color(this, R.color.label));
        tb.setNavigationIcon(R.drawable.ic_back);
        tb.setNavigationOnClickListener(v -> finish());
        tb.setBackgroundColor(Ui.color(this, R.color.group_bg));
        root.addView(tb, new LinearLayout.LayoutParams(-1, Ui.dp(this, 56)));
        progress = new ProgressBar(this);
        root.addView(progress, new LinearLayout.LayoutParams(-2, -2));
        ScrollView sv = new ScrollView(this);
        body = Ui.text(this, "", 16, R.color.label, false);
        body.setLineSpacing(0, 1.35f);
        body.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 32));
        body.setMovementMethod(LinkMovementMethod.getInstance());
        body.setLinkTextColor(Ui.color(this, R.color.accent));
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        String html = getIntent().getStringExtra("html");
        String url = getIntent().getStringExtra("url");
        if (html != null && !html.isEmpty()) {
            progress.setVisibility(android.view.View.GONE);
            showHtml(html);
        } else if (url != null && !url.isEmpty()) fetch(url);
        else { progress.setVisibility(android.view.View.GONE); body.setText("暂无内容"); }
    }

    private void fetch(String url) {
        new Thread(() -> {
            String html = "";
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(20000); c.setReadTimeout(25000);
                try (InputStream in = c.getInputStream()) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192]; int n;
                    while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                    html = bo.toString("UTF-8");
                }
            } catch (Exception ignored) {}
            finally { if (c != null) c.disconnect(); }
            final String h = html;
            runOnUiThread(() -> {
                if (isFinishing()) return;
                progress.setVisibility(android.view.View.GONE);
                if (h.isEmpty()) body.setText("加载失败，请检查网络后重试");
                else showHtml(h);
            });
        }).start();
    }

    private void showHtml(String html) {
        String cleaned = html.replaceAll("(?is)<script.*?</script>", "").replaceAll("(?is)<style.*?</style>", "");
        body.setText(Util.fromHtml(cleaned));
        Linkify.addLinks(body, Linkify.WEB_URLS);
        body.setOnClickListener(v -> {});
    }
}
