package com.ddh.jsbHelper;

import android.graphics.Bitmap;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

/** 全屏大图预览：支持双指/双击缩放与拖动。 */
public class ImageViewerActivity extends AppCompatActivity {
    public static android.graphics.Bitmap localBitmap;
    public static final String EXTRA_PATH = "path";
    public static final String EXTRA_URL = "url";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_image_viewer);
        ZoomImageView iv = findViewById(R.id.zoomImage);
        findViewById(R.id.btnClose).setOnClickListener(v -> finish());
        if (getIntent().getBooleanExtra("local", false) && localBitmap != null) {
            iv.setImageBitmap(localBitmap);
            return;
        }
        String url = getIntent().getStringExtra(EXTRA_URL);
        String path = getIntent().getStringExtra(EXTRA_PATH);
        if (url != null && url.startsWith("content://")) {
            try { iv.setImageURI(android.net.Uri.parse(url)); } catch (Exception ignored) {}
        } else if (path != null && !path.isEmpty()) {
            ImageLoader.loadFull(path, (j, e) -> {
                if (j != null) {
                    try { iv.setImageBitmap((Bitmap) j.get("_bitmap")); } catch (Exception ignored) {}
                } else Ui.toast(this, "图片加载失败");
            });
        }
    }
}
