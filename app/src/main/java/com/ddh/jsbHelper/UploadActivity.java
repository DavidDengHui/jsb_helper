package com.ddh.jsbHelper;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** 上传截图：读取已提交图片、Photo Picker 多选（最多 9 张）、压缩上传、长按改类型/删除、提交。 */
public class UploadActivity extends AppCompatActivity {
    static class Item {
        String path, id; int type = 1, op = 1; Bitmap local;
        Item(String path, String id, int type, int op) { this.path = path; this.id = id; this.type = type; this.op = op; }
    }
    private JSONObject task;
    private final List<Item> items = new ArrayList<>();
    private UpAdapter adapter;
    private RecyclerView recycler;
    private TextView tvEmpty;
    private boolean busy = false, submitting = false;
    private ActivityResultLauncher<PickVisualMediaRequest> picker;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_upload);
        try { task = new JSONObject(getIntent().getStringExtra("task") == null ? "{}" : getIntent().getStringExtra("task")); }
        catch (Exception e) { task = new JSONObject(); }
        MaterialToolbar tb = findViewById(R.id.toolbar);
        tb.setNavigationOnClickListener(v -> finish());
        tb.inflateMenu(R.menu.upload_menu);
        tb.setOnMenuItemClickListener(item -> { if (item.getItemId() == R.id.action_submit) { submit(); return true; } return false; });
        ((TextView) findViewById(R.id.tvTaskTitle)).setText(Util.taskTitle(task));
        StringBuilder pn = new StringBuilder();
        for (int bit : Util.pendingTypes(task)) { if (pn.length() > 0) pn.append('/'); pn.append(Util.typeName(bit)); }
        String src = Util.sourceName(Util.i(task, "urlType"));
        ((TextView) findViewById(R.id.tvTaskMeta)).setText(Util.day10(Util.s(task, "createTime")) + " · " + (src.isEmpty() ? "未知来源" : src) + " · 待补 " + (pn.length() == 0 ? "无" : pn));
        recycler = findViewById(R.id.recycler);
        tvEmpty = findViewById(R.id.tvEmpty);
        recycler.setLayoutManager(new GridLayoutManager(this, 3));
        adapter = new UpAdapter();
        recycler.setAdapter(adapter);
        findViewById(R.id.btnAdd).setOnClickListener(v -> pick());
        picker = registerForActivityResult(new ActivityResultContracts.PickMultipleVisualMedia(9), uris -> {
            if (uris != null && !uris.isEmpty()) addImages(uris);
        });
        loadDetail();
    }

    private void pick() {
        if (busy) { Ui.toast(this, "上一张还在上传"); return; }
        int left = 9 - items.size();
        if (left <= 0) { Ui.toast(this, "最多 9 张"); return; }
        picker.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());
    }

    private void loadDetail() {
        if (Demo.enabled) { adapter.notifyDataSetChanged(); refreshEmpty(); return; }
        Api.post(this, "wechatShareTaskSupply/detail", body("id", Util.s(task, "id")), (j, e) -> {
            if (j == null || Util.i(j, "code") != 1) return;
            items.clear();
            JSONArray arr = j.optJSONArray("data");
            if (arr != null) for (int i = 0; i < arr.length(); i++) {
                JSONObject x = arr.optJSONObject(i);
                if (x == null) continue;
                int t = Util.i(x, "type"); if (t == 0) t = 1;
                items.add(new Item(Util.s(x, "path"), Util.s(x, "id"), t, 2));
                int idx = items.size() - 1;
                String p = Util.s(x, "reducePath");
                if (p.isEmpty()) p = Util.s(x, "path");
                if (!p.isEmpty()) {
                    final Item it = items.get(idx);
                    ImageLoader.loadFull(p, (bj, er) -> {
                        if (bj != null) { try { it.local = (Bitmap) bj.get("_bitmap"); adapter.notifyDataSetChanged(); } catch (Exception ignored) {} }
                    });
                }
            }
            adapter.notifyDataSetChanged();
            refreshEmpty();
        });
    }

    private void addImages(List<Uri> uris) {
        final List<Uri> queue = new ArrayList<>(uris);
        final int total = queue.size();
        final int[] done = {0};
        final Runnable[] next = new Runnable[1];
        next[0] = () -> {
            if (queue.isEmpty()) { adapter.notifyDataSetChanged(); refreshEmpty(); Ui.toast(this, "已添加"); return; }
            Uri u = queue.remove(0);
            done[0]++;
            busy = true;
            Ui.toast(this, "上传中… " + done[0] + "/" + total);
            byte[] data = compress(u);
            if (data == null) { busy = false; next[0].run(); return; }
            if (Demo.enabled) {
                Item it = new Item("/jsb-files/demo.jpg", "", 1, 1);
                it.local = BitmapFactory.decodeByteArray(data, 0, data.length);
                items.add(it); adapter.notifyDataSetChanged(); refreshEmpty(); busy = false; next[0].run(); return;
            }
            Api.uploadImage(this, data, (path, msg) -> {
                busy = false;
                if (path != null && !path.isEmpty()) {
                    Item it = new Item(path, "", 1, 1);
                    it.local = BitmapFactory.decodeByteArray(data, 0, data.length);
                    items.add(it);
                    adapter.notifyDataSetChanged();
                    refreshEmpty();
                } else Ui.toast(this, msg == null ? "上传失败" : msg);
                next[0].run();
            });
        };
        next[0].run();
    }

    private byte[] compress(Uri u) {
        try (InputStream in = getContentResolver().openInputStream(u)) {
            Bitmap bm = BitmapFactory.decodeStream(in);
            if (bm == null) return null;
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            bm.compress(Bitmap.CompressFormat.JPEG, 82, bo);
            return bo.toByteArray();
        } catch (Exception e) { return null; }
    }

    private void refreshEmpty() { tvEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE); }

    private void longPress(Item it, int pos) {
        if (it.op == 3) { it.op = it.id.isEmpty() ? 0 : 2; if (it.op == 0) items.remove(pos); adapter.notifyDataSetChanged(); refreshEmpty(); return; }
        String[] opts = {(it.type == 1 ? "✓ 评论" : "标为评论"), (it.type == 2 ? "✓ 点赞" : "标为点赞"), "删除", "取消"};
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setItems(opts, (d, w) -> {
                    if (w == 0) { it.type = 1; adapter.notifyDataSetChanged(); }
                    else if (w == 1) { it.type = 2; adapter.notifyDataSetChanged(); }
                    else if (w == 2) {
                        if (!it.id.isEmpty()) { it.op = 3; adapter.notifyDataSetChanged(); }
                        else { items.remove(pos); adapter.notifyDataSetChanged(); refreshEmpty(); }
                    }
                }).show();
    }

    private void submit() {
        if (submitting) return;
        JSONArray list = new JSONArray();
        for (Item it : items) {
            if (it.op == 0) continue;
            JSONObject o = new JSONObject();
            try {
                o.put("path", it.path).put("wechatShareId", Util.s(task, "id")).put("operateType", it.op).put("type", it.type);
                if (it.id != null && !it.id.isEmpty()) o.put("id", it.id);
            } catch (Exception ignored) {}
            list.put(o);
        }
        if (list.length() == 0) { Ui.toast(this, "没有可提交的图片"); return; }
        if (Demo.enabled) { Ui.toast(this, "已提交（演示）"); finish(); return; }
        submitting = true;
        JSONObject b = new JSONObject();
        try { b.put("list", list); } catch (Exception ignored) {}
        Api.post(this, "wechatShareTaskSupply/multiSubmit", b, (j, e) -> {
            submitting = false;
            if (j != null && Util.i(j, "code") == 1) {
                Ui.toast(this, "已提交");
                App.refresh();
                setResult(RESULT_OK);
                finish();
            } else Ui.toast(this, j != null && !Util.s(j, "message").isEmpty() ? Util.s(j, "message") : "提交失败");
        });
    }

    private static JSONObject body(String k, Object v) {
        JSONObject o = new JSONObject(); try { o.put(k, v); } catch (Exception ignored) {} return o;
    }

    class UpAdapter extends RecyclerView.Adapter<UpAdapter.VH> {
        @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
            return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_upload, p, false));
        }
        @Override public void onBindViewHolder(@NonNull VH h, int pos) {
            Item it = items.get(pos);
            h.tv.setText(it.op == 3 ? "已删" : Util.typeName(it.type));
            h.itemView.setAlpha(it.op == 3 ? 0.35f : 1f);
            if (it.local != null) h.iv.setImageBitmap(it.local);
        }
        @Override public int getItemCount() { return items.size(); }
        class VH extends RecyclerView.ViewHolder {
            final ImageView iv; final TextView tv;
            VH(@NonNull View v) {
                super(v); iv = v.findViewById(R.id.ivImg); tv = v.findViewById(R.id.tvType);
                v.setOnClickListener(x -> {
                    int p = getBindingAdapterPosition();
                    if (p < 0 || p >= items.size()) return;
                    Item it = items.get(p);
                    Intent i = new Intent(UploadActivity.this, ImageViewerActivity.class);
                    i.putExtra(ImageViewerActivity.EXTRA_PATH, it.path);
                    if (it.local != null) {
                        i.putExtra(ImageViewerActivity.EXTRA_URL, "content://local");
                    }
                    if (it.local != null) Ui.alert(UploadActivity.this, "预览", "本地图片已上传，提交后可在列表查看。");
                    else startActivity(i);
                });
                v.setOnLongClickListener(x -> {
                    int p = getBindingAdapterPosition();
                    if (p >= 0 && p < items.size()) longPress(items.get(p), p);
                    return true;
                });
            }
        }
    }
}
