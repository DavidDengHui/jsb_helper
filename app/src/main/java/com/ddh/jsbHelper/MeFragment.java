package com.ddh.jsbHelper;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 我的页（iOS 2.9.73 结构）：头像、账号信息、账号簿、消息通知、我的反馈、底部设置入口。 */
public class MeFragment extends Fragment implements MainActivity.Refreshable {
    private LinearLayout content;
    private int noticeUnread = 0, serverUnread = 0, feedbackUnread = 0;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup parent, @Nullable Bundle b) {
        ScrollView sv = new ScrollView(requireContext());
        sv.setBackgroundColor(Ui.color(requireContext(), R.color.group_bg));
        content = new LinearLayout(requireContext());
        content.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(requireContext(), 12);
        content.setPadding(p, Ui.dp(requireContext(), 4), p, Ui.dp(requireContext(), 96));
        sv.addView(content);
        return sv;
    }

    @Override public void onViewCreated(@NonNull View v, @Nullable Bundle b) { build(); loadCounts(); refreshAppVersion(); }
    @Override public void onShown() { build(); loadCounts(); refreshAppVersion(); }
    @Override public void onResume() { super.onResume(); if (getView() != null) { build(); loadCounts(); } }

    private void build() {
        if (getContext() == null) return;
        content.removeAllViews();
        Context c = requireContext();
        JSONObject u = Demo.enabled ? Demo.user() : Prefs.user(c);
        String name = Util.s(u, "nickname");
        if (name.isEmpty()) name = Util.s(u, "name");
        if (name.isEmpty()) name = "未命名";

        MaterialCardView pc = Ui.card(c, 20, R.color.cell);
        LinearLayout ph = new LinearLayout(c);
        ph.setGravity(Gravity.CENTER_VERTICAL);
        ph.setPadding(Ui.dp(c, 16), Ui.dp(c, 16), Ui.dp(c, 16), Ui.dp(c, 16));
        TextView av = Ui.text(c, name.substring(0, 1), 22, R.color.white, true);
        av.setGravity(Gravity.CENTER);
        av.setBackgroundResource(R.drawable.circle_accent);
        ph.addView(av, new LinearLayout.LayoutParams(Ui.dp(c, 52), Ui.dp(c, 52)));
        LinearLayout pt = new LinearLayout(c);
        pt.setOrientation(LinearLayout.VERTICAL);
        pt.setPadding(Ui.dp(c, 14), 0, 0, 0);
        pt.addView(Ui.text(c, name, 20, R.color.label, true));
        pt.addView(Ui.text(c, "普通用户", 13, R.color.label2, false));
        ph.addView(pt, new LinearLayout.LayoutParams(0, -2, 1));
        pc.addView(ph);
        add(pc);

        content.addView(Ui.section(c, "账号"));
        MaterialCardView ac = Ui.card(c);
        LinearLayout ab = new LinearLayout(c);
        ab.setOrientation(LinearLayout.VERTICAL);
        String phone = Demo.enabled ? Util.s(u, "telephone") : Prefs.phoneShow(c);
        ab.addView(Ui.rowIcon(c, R.drawable.ic_phone, R.color.green, "手机号码", null, phone, false, v -> copy("手机号码", phone)));
        ab.addView(Ui.divider(c, 64));
        String account = Util.s(u, "userName"); if (account.isEmpty()) account = Util.s(u, "account");
        if (account.isEmpty()) account = Util.s(u, "username");
        final String facc = account;
        ab.addView(Ui.rowIcon(c, R.drawable.ic_badge, R.color.accent, "账号", null, account.isEmpty() ? "—" : account, false, v -> copy("账号", facc)));
        ab.addView(Ui.divider(c, 64));
        String uid = Util.s(u, "userId");
        final String fuid = uid;
        ab.addView(Ui.rowIcon(c, R.drawable.ic_info, R.color.teal, "用户编号", null, uid.isEmpty() ? "—" : uid, false, v -> copy("用户编号", fuid)));
        ab.addView(Ui.divider(c, 64));
        ab.addView(Ui.rowIcon(c, R.drawable.ic_book, R.color.purple, "账号簿", null, Prefs.bookLoad(c).length() + " 人", false, v -> startActivity(new Intent(c, AccountBookActivity.class))));
        ac.addView(ab);
        add(ac);

        content.addView(Ui.section(c, "消息"));
        MaterialCardView mc = Ui.card(c);
        LinearLayout mb = new LinearLayout(c);
        mb.setOrientation(LinearLayout.VERTICAL);
        mb.addView(Ui.rowIcon(c, R.drawable.ic_chat, R.color.accent, "消息通知", null, noticeUnread > 0 ? noticeUnread + " 条未读" : "", noticeUnread > 0, v -> openList("notices", "消息通知")));
        mb.addView(Ui.divider(c, 64));
        mb.addView(Ui.rowIcon(c, R.drawable.ic_feedback, R.color.orange, "我的反馈", null, feedbackUnread > 0 ? feedbackUnread + " 条未读" : "", feedbackUnread > 0, v -> openList("feedback_list", "我的反馈")));
        mc.addView(mb);
        add(mc);

        content.addView(Ui.section(c, "设置"));
        MaterialCardView setCard = Ui.card(c);
        setCard.addView(Ui.rowIcon(c, R.drawable.ic_settings, R.color.accent, "设置", "通知、隐私、更新与账号管理", "", false, v -> startActivity(new Intent(c, SettingsActivity.class))));
        add(setCard);
        TextView ver = Ui.text(c, "记事本助手 · 原生 Android 版 v" + Api.VERSION, 12, R.color.label3, false);
        ver.setGravity(Gravity.CENTER);
        ver.setPadding(0, Ui.dp(c, 14), 0, 0);
        content.addView(ver);
    }

    private void add(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(requireContext(), 10);
        content.addView(v, lp);
    }

    private void copy(String label, String text) {
        if (text == null || text.isEmpty() || "—".equals(text)) return;
        ClipboardManager cm = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(label, text));
        Ui.toast(requireContext(), "已复制" + text);
    }

    private void openList(String kind, String title) {
        Intent i = new Intent(requireContext(), FormActivity.class);
        i.putExtra("kind", kind); i.putExtra("title", title);
        startActivity(i);
    }

    private static int countOf(JSONObject j) {
        if (j == null) return 0;
        Object d = j.opt("data");
        if (d instanceof Number) return ((Number) d).intValue();
        if (d instanceof String) { try { return (int) Double.parseDouble((String) d); } catch (Exception ignored) {} }
        if (d instanceof JSONObject) {
            JSONObject o = (JSONObject) d;
            int v = Util.i(o, "count");
            if (v == 0) v = Util.i(o, "unreadCount");
            if (v == 0) v = Util.i(o, "isNotReadCount");
            return v;
        }
        return 0;
    }

    private void loadCounts() {
        if (Demo.enabled) { noticeUnread = 2; feedbackUnread = 1; return; }
        Api.post(requireContext().getApplicationContext(), "notice/isNotReadCount", new JSONObject(), (j, e) -> {
            serverUnread = countOf(j);
            noticeUnread = serverUnread;
            if (getView() != null) build();
            Api.loadSource(requireContext().getApplicationContext(), (src, er) -> {
                int sn = 0;
                if (src != null) {
                    JSONArray news = src.optJSONArray("news");
                    JSONArray seen;
                    try { seen = new JSONArray(Prefs.str(requireContext(), "nb.src.news.seen", "[]")); }
                    catch (Exception ex) { seen = new JSONArray(); }
                    if (news != null) for (int i = 0; i < news.length(); i++) {
                        JSONObject n = news.optJSONObject(i); if (n == null) continue;
                        String id = Util.s(n, "identifier"); if (id.isEmpty()) id = Util.s(n, "title");
                        boolean read = false;
                        for (int k = 0; k < seen.length(); k++) if (("local-news-" + id).equals(seen.optString(k))) { read = true; break; }
                        if (!read) sn++;
                    }
                }
                noticeUnread = serverUnread + sn;
                if (getView() != null) build();
            });
        });
        Api.post(requireContext().getApplicationContext(), "wxbFeedback/wapreq/unreadFeedbackCount", new JSONObject(), (j, e) -> {
            feedbackUnread = countOf(j);
            if (getView() != null) build();
        });
    }

    private void refreshAppVersion() {
        if (Demo.enabled) return;
        JSONObject b = new JSONObject();
        try { b.put("pageNo", 1).put("pageSize", 20); } catch (Exception ignored) {}
        Api.postForm(requireContext().getApplicationContext(), "notice/myList", b, (j, e) -> {
            if (j == null) return;
            JSONArray list = Util.arr(Util.obj(j, "data"), "list");
            String best = Prefs.appVer(requireContext());
            Pattern p = Pattern.compile("(\\d{1,2}\\.\\d{1,2}\\.\\d{1,3}(?:\\.\\d{1,4})?)");
            for (int i = 0; i < list.length(); i++) {
                JSONObject it = list.optJSONObject(i); if (it == null) continue;
                String txt = Util.s(it, "title") + " " + Util.stripHtml(Util.s(it, "content"));
                Matcher m = p.matcher(txt);
                while (m.find()) {
                    String v = m.group(1);
                    if (Util.verCmp(v, best) > 0) best = v;
                }
            }
            if (best.split("\\.").length == 3) Prefs.put(requireContext(), "nb.appver", best);
        });
    }
}
