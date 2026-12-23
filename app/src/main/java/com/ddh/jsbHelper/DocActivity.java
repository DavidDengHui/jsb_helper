package com.ddh.jsbHelper;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.method.LinkMovementMethod;
import android.text.util.Linkify;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 原生文档页：渲染 HTML 文字、链接与正文图片（支持缓存占位、失败重试、点击全屏缩放）。 */
public class DocActivity extends AppCompatActivity {
    private LinearLayout content;
    private ProgressBar topProgress;
    private static final Pattern IMG = Pattern.compile("(?is)<img[^>]+src\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>");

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
        topProgress = new ProgressBar(this);
        root.addView(topProgress, new LinearLayout.LayoutParams(-2, -2));
        ScrollView sv = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 32));
        sv.addView(content);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        String html = getIntent().getStringExtra("html");
        String url = getIntent().getStringExtra("url");
        if (html != null && !html.isEmpty()) {
            topProgress.setVisibility(View.GONE);
            renderHtml(html);
        } else if (url != null && !url.isEmpty()) fetch(url);
        else { topProgress.setVisibility(View.GONE); addText("暂无内容"); }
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
                topProgress.setVisibility(View.GONE);
                if (h.isEmpty()) addText("加载失败，请检查网络后重试");
                else renderHtml(h);
            });
        }).start();
    }

    private void renderHtml(String html) {
        content.removeAllViews();
        String cleaned = html.replaceAll("(?is)<script.*?</script>", "").replaceAll("(?is)<style.*?</style>", "");
        Matcher m = IMG.matcher(cleaned);
        int last = 0;
        while (m.find()) {
            String before = cleaned.substring(last, m.start());
            addHtmlText(before);
            String src = m.group(1) == null ? "" : m.group(1).trim();
            if (!src.isEmpty()) addImageBlock(src);
            last = m.end();
        }
        addHtmlText(cleaned.substring(last));
        if (content.getChildCount() == 0) addText("暂无内容");
    }

    private void addHtmlText(String segment) {
        if (segment == null) return;
        String plain = Util.stripHtml(segment);
        if (plain.isEmpty()) return;
        TextView t = Ui.text(this, "", 16, R.color.label, false);
        t.setLineSpacing(0, 1.35f);
        t.setText(Util.fromHtml(segment));
        Linkify.addLinks(t, Linkify.WEB_URLS);
        t.setMovementMethod(LinkMovementMethod.getInstance());
        t.setLinkTextColor(Ui.color(this, R.color.accent));
        t.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        content.addView(t, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addText(String s) {
        TextView t = Ui.text(this, s, 16, R.color.label, false);
        t.setLineSpacing(0, 1.35f);
        t.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        content.addView(t, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addImageBlock(String src) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        content.addView(box, new LinearLayout.LayoutParams(-1, -2));
        loadInto(box, src);
    }

    private void loadInto(LinearLayout box, String src) {
        box.removeAllViews();
        LinearLayout loading = new LinearLayout(this);
        loading.setOrientation(LinearLayout.HORIZONTAL);
        loading.setGravity(Gravity.CENTER);
        loading.setPadding(0, Ui.dp(this, 28), 0, Ui.dp(this, 28));
        ProgressBar pb = new ProgressBar(this);
        loading.addView(pb, new LinearLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26)));
        TextView lt = Ui.text(this, "图片加载中…", 13, R.color.label3, false);
        lt.setPadding(Ui.dp(this, 10), 0, 0, 0);
        loading.addView(lt);
        box.addView(loading, new LinearLayout.LayoutParams(-1, -2));

        int w = getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 36);
        Api.POOL.execute(() -> {
            Bitmap bm = ImageLoader.fetchBitmap(src, w, 0);
            runOnUiThread(() -> {
                if (isFinishing()) return;
                box.removeAllViews();
                if (bm != null) {
                    ImageView iv = new ImageView(this);
                    iv.setAdjustViewBounds(true);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    iv.setImageBitmap(bm);
                    iv.setContentDescription("正文图片");
                    iv.setOnClickListener(v -> {
                        ImageViewerActivity.localBitmap = bm;
                        Intent i = new Intent(this, ImageViewerActivity.class);
                        i.putExtra("local", true);
                        startActivity(i);
                    });
                    int maxH = Ui.dp(this, 640);
                    int h = bm.getHeight() > 0 ? (int) ((long) w * bm.getHeight() / bm.getWidth()) : maxH;
                    if (h > maxH) h = maxH;
                    box.addView(iv, new LinearLayout.LayoutParams(w, h));
                } else {
                    TextView fail = Ui.text(this, "图片没能加载出来，点一下重试", 13, R.color.label3, false);
                    fail.setGravity(Gravity.CENTER);
                    fail.setPadding(0, Ui.dp(this, 28), 0, Ui.dp(this, 28));
                    fail.setOnClickListener(v -> loadInto(box, src));
                    box.addView(fail, new LinearLayout.LayoutParams(-1, -2));
                }
            });
        });
    }
}
