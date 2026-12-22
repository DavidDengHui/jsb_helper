package com.ddh.jsbHelper;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 账号簿：本地积累姓名与工号，支持搜索、复制、手动添加、长按删除，并从排行榜自动收录。 */
public class AccountBookActivity extends AppCompatActivity {
    private final List<JSONObject> all = new ArrayList<>();
    private final List<JSONObject> rows = new ArrayList<>();
    private Adapter adapter;
    private String query = "";
    private TextView empty;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.color(this, R.color.group_bg));
        MaterialToolbar tb = new MaterialToolbar(this);
        tb.setTitle("账号簿"); tb.setTitleTextColor(Ui.color(this, R.color.label));
        tb.setNavigationIcon(R.drawable.ic_back); tb.setNavigationOnClickListener(v -> finish());
        tb.setBackgroundColor(Ui.color(this, R.color.group_bg));
        android.view.MenuItem add = tb.getMenu().add(0, 1, 0, "添加");
        add.setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS);
        add.setIcon(android.R.drawable.ic_input_add);
        tb.setOnMenuItemClickListener(item -> { if (item.getItemId() == 1) { addDialog(); return true; } return false; });
        root.addView(tb, new LinearLayout.LayoutParams(-1, Ui.dp(this, 56)));
        EditText search = new EditText(this);
        search.setHint("搜索姓名或工号");
        search.setSingleLine(true);
        search.setTextSize(15);
        search.setTextColor(Ui.color(this, R.color.label));
        search.setHintTextColor(Ui.color(this, R.color.label3));
        search.setBackgroundResource(R.drawable.bg_input);
        search.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.setMargins(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 8));
        root.addView(search, slp);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void afterTextChanged(Editable s) { query = s.toString().trim().toLowerCase(); filter(); }
        });
        empty = Ui.text(this, "还没有记录\n在排行榜或头条明细里会自动收录，也可以点右上角手动添加", 14, R.color.label3, false);
        empty.setGravity(Gravity.CENTER);
        empty.setLineSpacing(0, 1.4f);
        root.addView(empty, new LinearLayout.LayoutParams(-1, Ui.dp(this, 100)));
        RecyclerView rv = new RecyclerView(this);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 24));
        rv.setClipToPadding(false);
        adapter = new Adapter(); rv.setAdapter(adapter);
        root.addView(rv, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        loadLocal();
        Api.post(this, "integralController/wapreq/userIntegralRankListV2", page(), (j, e) -> {
            if (j == null) return;
            JSONArray list = Util.arr(Util.obj(j, "data"), "list");
            for (int i = 0; i < list.length(); i++) {
                JSONObject it = list.optJSONObject(i); if (it == null) continue;
                Prefs.bookLearn(this, Util.s(it, "name"), Util.s(it, "userName"));
            }
            loadLocal();
        });
    }

    private static JSONObject page() { JSONObject b = new JSONObject(); try { b.put("pageNo", 1).put("pageSize", 50); } catch (Exception ignored) {} return b; }

    private void loadLocal() {
        all.clear();
        JSONArray a = Prefs.bookLoad(this);
        for (int i = 0; i < a.length(); i++) { JSONObject o = a.optJSONObject(i); if (o != null) all.add(o); }
        filter();
    }

    private void filter() {
        rows.clear();
        for (JSONObject o : all) {
            String n = Util.s(o, "n").toLowerCase(), u = Util.s(o, "u").toLowerCase();
            if (query.isEmpty() || n.contains(query) || u.contains(query)) rows.add(o);
        }
        adapter.notifyDataSetChanged();
        empty.setVisibility(rows.isEmpty() ? android.view.View.VISIBLE : android.view.View.GONE);
    }

    private void addDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        EditText name = new EditText(this); name.setHint("姓名"); name.setBackgroundResource(R.drawable.bg_input); name.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        EditText acct = new EditText(this); acct.setHint("工号"); acct.setInputType(InputType.TYPE_CLASS_TEXT); acct.setBackgroundResource(R.drawable.bg_input); acct.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        box.addView(name, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = Ui.dp(this, 10);
        box.addView(acct, lp);
        new MaterialAlertDialogBuilder(this).setTitle("添加账号簿记录").setView(box).setNegativeButton("取消", null).setPositiveButton("保存", (d, w) -> {
            String u = acct.getText().toString().trim();
            if (u.isEmpty()) { Ui.toast(this, "工号不能为空"); return; }
            Prefs.bookLearn(this, name.getText().toString(), u);
            loadLocal();
        }).show();
    }

    class Adapter extends RecyclerView.Adapter<Adapter.VH> {
        @Override public VH onCreateViewHolder(ViewGroup p, int t) {
            MaterialCardView card = Ui.card(AccountBookActivity.this);
            LinearLayout box = new LinearLayout(AccountBookActivity.this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(Ui.dp(AccountBookActivity.this, 16), Ui.dp(AccountBookActivity.this, 12), Ui.dp(AccountBookActivity.this, 16), Ui.dp(AccountBookActivity.this, 12));
            TextView title = Ui.text(AccountBookActivity.this, "", 16, R.color.label, false);
            TextView sub = Ui.text(AccountBookActivity.this, "", 13, R.color.label2, false);
            sub.setPadding(0, Ui.dp(AccountBookActivity.this, 4), 0, 0);
            box.addView(title); box.addView(sub); card.addView(box);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(Ui.dp(AccountBookActivity.this, 12), Ui.dp(AccountBookActivity.this, 4), Ui.dp(AccountBookActivity.this, 12), Ui.dp(AccountBookActivity.this, 4));
            card.setLayoutParams(lp);
            return new VH(card, title, sub);
        }
        @Override public void onBindViewHolder(VH h, int pos) {
            JSONObject o = rows.get(pos);
            String n = Util.s(o, "n"), u = Util.s(o, "u");
            h.title.setText(n.isEmpty() ? u : n);
            h.sub.setText("工号 " + u + " · 点按复制");
            h.itemView.setOnClickListener(v -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("工号", u));
                Ui.toast(AccountBookActivity.this, "已复制工号");
            });
            h.itemView.setOnLongClickListener(v -> {
                Ui.confirm(AccountBookActivity.this, "删除记录", "从本机账号簿中移除「" + (n.isEmpty() ? u : n) + "」？", "删除", true, () -> {
                    JSONArray a = Prefs.bookLoad(AccountBookActivity.this), n2 = new JSONArray();
                    for (int i = 0; i < a.length(); i++) {
                        JSONObject x = a.optJSONObject(i);
                        if (x == null || (!u.equals(Util.s(x, "u")) || !n.equals(Util.s(x, "n")))) n2.put(a.opt(i));
                    }
                    Prefs.bookStore(AccountBookActivity.this, n2);
                    loadLocal();
                });
                return true;
            });
        }
        @Override public int getItemCount() { return rows.size(); }
        class VH extends RecyclerView.ViewHolder {
            final TextView title, sub;
            VH(android.view.View v, TextView t, TextView s) { super(v); title = t; sub = s; }
        }
    }
}
