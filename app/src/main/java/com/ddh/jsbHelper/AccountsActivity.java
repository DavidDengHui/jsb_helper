package com.ddh.jsbHelper;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 切换账号：点击已验证的账号直接切换，长按删除非当前账号，右上角 + 新增登录。 */
public class AccountsActivity extends AppCompatActivity {
    private final List<JSONObject> list = new ArrayList<>();
    private Adapter adapter;
    private ActivityResultLauncher<Intent> addLauncher;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        addLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> { if (r.getResultCode() == RESULT_OK) reload(); });
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.color(this, R.color.group_bg));
        MaterialToolbar tb = new MaterialToolbar(this);
        tb.setTitle("切换账号"); tb.setTitleTextColor(Ui.color(this, R.color.label));
        tb.setNavigationIcon(R.drawable.ic_back); tb.setNavigationOnClickListener(v -> finish());
        tb.setBackgroundColor(Ui.color(this, R.color.group_bg));
        android.view.MenuItem add = tb.getMenu().add(0, 1, 0, "新增");
        add.setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS);
        add.setIcon(android.R.drawable.ic_input_add);
        tb.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                Prefs.put(this, "nb.prefill", null);
                Intent i = new Intent(this, LoginActivity.class).putExtra("add_mode", true);
                addLauncher.launch(i);
                return true;
            }
            return false;
        });
        root.addView(tb, new LinearLayout.LayoutParams(-1, Ui.dp(this, 56)));
        RecyclerView rv = new RecyclerView(this);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 24));
        rv.setClipToPadding(false);
        adapter = new Adapter();
        rv.setAdapter(adapter);
        root.addView(rv, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView foot = Ui.text(this, "", 12, R.color.label3, false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 14));
        foot.setId(android.R.id.summary);
        root.addView(foot);
        setContentView(root);
        reload();
    }

    private void reload() {
        list.clear();
        list.addAll(Prefs.acctList(this));
        adapter.notifyDataSetChanged();
        TextView foot = findViewById(android.R.id.summary);
        if (foot != null) foot.setText("已保存 " + list.size() + " 个账号 · 长按可删除非当前账号");
    }

    private boolean isCurrent(JSONObject it) {
        JSONObject u = Prefs.user(this);
        String uid = Util.s(it, "userId");
        return !uid.isEmpty() && uid.equals(Util.s(u, "userId"));
    }

    private void use(JSONObject it) {
        if (isCurrent(it)) { Ui.toast(this, "已经是当前账号"); return; }
        String tk = Util.s(it, "token");
        if (tk.isEmpty()) { loginFor(it); return; }
        String un = Util.s(it, "username"), want = Util.s(it, "userId");
        Ui.Loading ld = new Ui.Loading(this, "正在切换…", null); ld.show();
        Api.verify(this, tk, (ok, owner) -> {
            ld.dismiss();
            if (!ok) { Ui.toast(this, "登录已过期，请重新登录"); loginFor(it); return; }
            if (!want.isEmpty() && !owner.isEmpty() && !want.equals(owner)) { Ui.toast(this, "该账号需重新登录"); loginFor(it); return; }
            JSONObject u = Prefs.copy(it);
            try { u.put("token", tk); if (!owner.isEmpty()) u.put("userId", owner); } catch (Exception ignored) {}
            Prefs.setSession(this, u, tk);
            Prefs.mapId(this, owner, un, Util.s(u, "name"));
            Prefs.acctSync(this, u);
            Ui.toast(this, "已切换到 " + (Util.s(u, "name").isEmpty() ? un : Util.s(u, "name")));
            App.broadcast(this, App.ACTION_LOGIN);
            finish();
        });
    }

    private void loginFor(JSONObject it) {
        Prefs.put(this, "nb.prefill", Prefs.acctUserName(it));
        Ui.toast(this, "该账号需要重新登录");
        addLauncher.launch(new Intent(this, LoginActivity.class).putExtra("add_mode", true));
    }

    private void remove(JSONObject it) {
        if (isCurrent(it)) { Ui.toast(this, "当前账号不能删除"); return; }
        String nm = Util.s(it, "name"); if (nm.isEmpty()) nm = "未命名";
        Ui.confirm(this, "删除账号", "将移除「" + nm + "」的登录记录和记住的密码，可用账号密码重新登录。", "删除", true, () -> {
            Prefs.delPassword(this, Prefs.acctUserName(it));
            Prefs.acctDrop(this, Util.s(it, "userId").isEmpty() ? Prefs.acctUserName(it) : Util.s(it, "userId"));
            reload();
        });
    }

    class Adapter extends RecyclerView.Adapter<Adapter.VH> {
        @Override public VH onCreateViewHolder(ViewGroup p, int t) {
            MaterialCardView card = Ui.card(AccountsActivity.this);
            LinearLayout box = new LinearLayout(AccountsActivity.this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(Ui.dp(AccountsActivity.this, 16), Ui.dp(AccountsActivity.this, 12), Ui.dp(AccountsActivity.this, 16), Ui.dp(AccountsActivity.this, 12));
            TextView title = Ui.text(AccountsActivity.this, "", 16, R.color.label, true);
            TextView sub = Ui.text(AccountsActivity.this, "", 12, R.color.label2, false);
            sub.setPadding(0, Ui.dp(AccountsActivity.this, 4), 0, 0);
            box.addView(title); box.addView(sub); card.addView(box);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(Ui.dp(AccountsActivity.this, 12), Ui.dp(AccountsActivity.this, 4), Ui.dp(AccountsActivity.this, 12), Ui.dp(AccountsActivity.this, 4));
            card.setLayoutParams(lp);
            return new VH(card, title, sub);
        }
        @Override public void onBindViewHolder(VH h, int pos) {
            JSONObject it = list.get(pos);
            String nm = Util.s(it, "name"); if (nm.isEmpty()) nm = "未命名";
            String acc = Util.s(it, "username"); if (acc.isEmpty()) acc = Util.s(it, "telephone");
            String uid = Util.s(it, "userId");
            boolean cur = isCurrent(it);
            h.title.setText(nm + (cur ? " · 当前" : ""));
            h.title.setTextColor(Ui.color(AccountsActivity.this, cur ? R.color.accent : R.color.label));
            h.sub.setText((acc.isEmpty() ? "ID …" + (uid.length() > 6 ? uid.substring(uid.length() - 6) : uid) : acc) + (cur ? "  ✓" : ""));
            h.itemView.setOnClickListener(v -> use(it));
            h.itemView.setOnLongClickListener(v -> { remove(it); return true; });
        }
        @Override public int getItemCount() { return list.size(); }
        class VH extends RecyclerView.ViewHolder {
            final TextView title, sub;
            VH(android.view.View v, TextView t, TextView s) { super(v); title = t; sub = s; }
        }
    }
}
