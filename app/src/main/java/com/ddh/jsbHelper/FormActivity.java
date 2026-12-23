package com.ddh.jsbHelper;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 通用原生列表页：队内积分排行、积分流水、单条头条数据、消息通知、我的反馈。 */
public class FormActivity extends AppCompatActivity {
    static class Row {
        String title = "", sub = "", right = "", tag = ""; int tagColor = R.color.accent, tagBg = R.drawable.bg_tag_blue; int progress = -1;
        JSONObject raw; Runnable click;
    }
    private String kind, taskId = "";
    private SwipeRefreshLayout swipe;
    private RecyclerView rv;
    private TextView empty;
    private final List<Row> rows = new ArrayList<>();
    private Adapter adapter;
    private boolean loading = false;
    private int fbStatus = 0;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        kind = getIntent().getStringExtra("kind");
        if (kind == null) kind = "rank";
        taskId = getIntent().getStringExtra("taskId");
        if (taskId == null) taskId = "";
        String title = getIntent().getStringExtra("title");
        if (title == null) title = "列表";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.color(this, R.color.group_bg));
        MaterialToolbar tb = new MaterialToolbar(this);
        tb.setTitle(title);
        tb.setTitleTextColor(Ui.color(this, R.color.label));
        tb.setNavigationIcon(R.drawable.ic_back);
        tb.setNavigationOnClickListener(v -> finish());
        tb.setBackgroundColor(Ui.color(this, R.color.group_bg));
        root.addView(tb, new LinearLayout.LayoutParams(-1, Ui.dp(this, 56)));
        if ("feedback_list".equals(kind)) {
            com.google.android.material.chip.ChipGroup cg = new com.google.android.material.chip.ChipGroup(this);
            cg.setSingleLine(true);
            cg.setSingleSelection(true);
            cg.setSelectionRequired(true);
            String[] names = {"处理中", "已完成", "已取消"};
            final int[] vals = {0, 1, 3};
            for (int i = 0; i < names.length; i++) {
                com.google.android.material.chip.Chip chip = Ui.chip(this, names[i], i == 0, null);
                chip.setId(android.view.View.generateViewId());
                chip.setTag(vals[i]);
                cg.addView(chip);
            }
            cg.setOnCheckedStateChangeListener((g, ids) -> {
                if (ids.isEmpty()) return;
                android.view.View v = g.findViewById(ids.get(0));
                if (v != null && v.getTag() instanceof Integer) { fbStatus = (Integer) v.getTag(); load(); }
            });
            LinearLayout.LayoutParams cglp = new LinearLayout.LayoutParams(-1, -2);
            cglp.setMargins(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 4));
            root.addView(cg, cglp);
            android.view.Menu m = tb.getMenu();
            android.view.MenuItem add = m.add(0, 1, 0, "新建");
            add.setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS);
            add.setIcon(android.R.drawable.ic_input_add);
            tb.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == 1) { startActivity(new Intent(this, FeedbackEditActivity.class)); return true; }
                return false;
            });
        }
        swipe = new SwipeRefreshLayout(this);
        swipe.setColorSchemeResources(R.color.accent);
        FrameLayout frame = new FrameLayout(this);
        rv = new RecyclerView(this);
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setClipToPadding(false);
        rv.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 24));
        adapter = new Adapter();
        rv.setAdapter(adapter);
        frame.addView(rv, new FrameLayout.LayoutParams(-1, -1));
        empty = Ui.text(this, "加载中…", 14, R.color.label3, false);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        frame.addView(empty, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        swipe.addView(frame);
        root.addView(swipe, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        swipe.setOnRefreshListener(this::load);
        load();
    }

    @Override protected void onResume() { super.onResume(); if (rv != null) load(); }

    private void demoLoad() {
        if ("rank".equals(kind)) {
            String[] n = {"张伟", "李娜", "王强", "演示用户", "赵敏"}; String[] v = {"1680", "1520", "1400", "1280", "1190"};
            for (int i = 0; i < n.length; i++) { Row r = new Row(); r.title = (i + 1) + ".  " + n[i] + (i == 3 ? "（我）" : ""); r.right = v[i]; rows.add(r); }
        } else if ("records".equals(kind)) {
            String[][] it = {{"头条分享奖励", "2026-12-23 09:20:00", "+5"}, {"评论审核通过", "2026-12-22 18:10:00", "+10"}, {"点赞任务奖励", "2026-12-22 11:05:00", "+3"}};
            for (String[] x : it) { Row r = new Row(); r.title = x[0]; r.sub = x[1]; r.right = x[2]; rows.add(r); }
        } else if ("task_stats".equals(kind)) {
            Row a = new Row(); a.title = "互动数据"; a.sub = "今日评论 12 · 今日点赞 18\n累计评论 326 · 累计点赞 450\n评论完成率 86.5% · 点赞完成率 91.2%"; rows.add(a);
            Row b = new Row(); b.title = "时段分布 · 12~18"; b.right = "28"; b.progress = 82; rows.add(b);
            Row c = new Row(); c.title = "时段分布 · 18~24"; c.right = "16"; c.progress = 47; rows.add(c);
        } else if ("notices".equals(kind)) {
            Row r1 = new Row(); r1.title = "安卓版助手正式上线"; r1.sub = "2026-12-23 · 原生 Android 版记事本助手上线，完整移植 iOS 版功能。"; r1.click = () -> { Intent i = new Intent(this, DocActivity.class); i.putExtra("title", "安卓版助手正式上线"); i.putExtra("html", "<p>原生 Android 版记事本助手正式上线。</p><p>头条、统计、我的三页全部使用 Material 3 原生控件，支持筛选、录入、分享、排行、反馈与到期提醒。</p>"); startActivity(i); }; rows.add(r1);
            Row r2 = new Row(); r2.title = "版本更新说明"; r2.sub = "2026-12-22 · 修复头条列表刷新与缓存问题。"; r2.click = () -> { Intent i = new Intent(this, DocActivity.class); i.putExtra("title", "版本更新说明"); i.putExtra("html", "<p>优化列表缓存与账号切换流程。</p>"); startActivity(i); }; rows.add(r2);
        } else if ("feedback_list".equals(kind)) {
            Row r = new Row(); r.title = "上传截图后列表没有及时刷新"; r.sub = "2026-12-22 14:30:00 · 功能建议"; r.tag = "有回复！"; rows.add(r);
        }
    }

    private void load() {
        if (loading) return;
        loading = true;
        rows.clear();
        if (Demo.enabled) { demoLoad(); finishLoad("暂无数据"); return; }
        if ("rank".equals(kind)) loadRank();
        else if ("records".equals(kind)) loadRecords();
        else if ("task_stats".equals(kind)) loadTaskStats();
        else if ("notices".equals(kind)) loadNotices();
        else if ("feedback_list".equals(kind)) loadFeedbackList();
        else finishLoad("暂无数据");
    }

    private void finishLoad(String emptyText) {
        loading = false;
        if (swipe != null) swipe.setRefreshing(false);
        adapter.notifyDataSetChanged();
        empty.setText(emptyText);
        empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private JSONObject page(int no, int size) {
        JSONObject b = new JSONObject();
        try { b.put("pageNo", no).put("pageSize", size); } catch (Exception ignored) {}
        return b;
    }

    private void loadRank() {
        Api.post(this, "integralController/wapreq/userIntegralRankListV2", page(1, 50), (j, e) -> {
            if (j == null) { finishLoad("加载失败，下拉重试"); return; }
            JSONArray list = Util.arr(Util.obj(j, "data"), "list");
            String me = Util.s(Prefs.user(this), "userId");
            for (int i = 0; i < list.length(); i++) {
                JSONObject it = list.optJSONObject(i);
                if (it == null) continue;
                String name = Util.s(it, "name"); if (name.isEmpty()) name = Util.s(it, "userName");
                Prefs.bookLearn(this, name, Util.s(it, "userName"));
                Row r = new Row();
                r.title = (i + 1) + ".  " + (name.isEmpty() ? "未命名" : name);
                if (me.equals(Util.s(it, "userId"))) r.title += "（我）";
                r.right = Util.s(it, "integralSum");
                r.tag = i < 3 ? new String[]{"金", "银", "铜"}[i] : "";
                rows.add(r);
            }
            finishLoad("暂无排行数据");
        });
    }

    private void loadRecords() {
        Api.post(this, "integralController/wapreq/myIntegralRecords", page(1, 50), (j, e) -> {
            if (j == null) { finishLoad("加载失败，下拉重试"); return; }
            JSONArray list = Util.arr(Util.obj(j, "data"), "list");
            for (int i = 0; i < list.length(); i++) {
                JSONObject it = list.optJSONObject(i);
                if (it == null) continue;
                Row r = new Row();
                r.title = Util.s(it, "title");
                r.sub = Util.s(it, "createTime") + " · " + recType(Util.i(it, "integralType"));
                int n = Util.i(it, "integral");
                r.right = n >= 0 ? "+" + n : String.valueOf(n);
                rows.add(r);
            }
            finishLoad("暂无积分流水");
        });
    }

    private static String recType(int t) {
        switch (t) {
            case 1: case 16: case 17: return "分享"; case 2: return "一审"; case 3: return "阅读";
            case 4: case 9: return "评论"; case 5: return "点赞"; case 6: return "抽奖"; case 7: return "抽奖奖励";
            case 8: return "二审"; case 13: return "审核扣除"; case 14: return "审核撤销"; case 18: return "稿件通过";
            case 19: return "积分商城"; case 20: return "积分过期"; case 21: return "在看"; case 22: return "平台派发";
            case 23: return "稿件"; default: return "积分";
        }
    }

    private void loadNotices() {
        JSONObject b = page(1, 20);
        Api.postForm(this, "notice/myList", b, (j, e) -> {
            if (j == null) { finishLoad("加载失败，下拉重试"); return; }
            JSONArray list = Util.arr(Util.obj(j, "data"), "list");
            for (int i = 0; i < list.length(); i++) {
                JSONObject it = list.optJSONObject(i);
                if (it == null) continue;
                Row r = new Row();
                r.title = Util.s(it, "title");
                r.sub = Util.s(it, "createTime") + " · " + Util.stripHtml(Util.s(it, "content"));
                if (r.sub.length() > 90) r.sub = r.sub.substring(0, 90) + "…";
                r.raw = it;
                r.click = () -> openNotice(it);
                rows.add(r);
            }
            finishLoad("暂无消息");
            loadSourceNews();
        });
    }

    private JSONArray seenNews() {
        try { return new JSONArray(Prefs.str(this, "nb.src.news.seen", "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    private void markNewsSeen(String id) {
        JSONArray a = seenNews();
        for (int i = 0; i < a.length(); i++) if (id.equals(a.optString(i))) return;
        a.put(id);
        Prefs.put(this, "nb.src.news.seen", a.toString());
    }

    /** 更新源 news 作为本地公告置顶：无需服务端发布接口，改 source.json 即可送达所有客户端。 */
    private void loadSourceNews() {
        Api.loadSource(getApplicationContext(), (src, err) -> {
            if (src == null || isFinishing()) return;
            JSONArray news = src.optJSONArray("news");
            if (news == null || news.length() == 0) return;
            JSONArray seen = seenNews();
            List<Row> local = new ArrayList<>();
            for (int i = 0; i < news.length(); i++) {
                JSONObject n = news.optJSONObject(i);
                if (n == null) continue;
                String title = Util.s(n, "title");
                if (title.isEmpty()) continue;
                String id = Util.s(n, "identifier");
                if (id.isEmpty()) id = title;
                String body = Util.s(n, "body");
                if (body.isEmpty()) body = Util.s(n, "caption");
                String ndate = Util.s(n, "date");
                if (ndate.length() > 10) ndate = ndate.substring(0, 10);
                if (!ndate.isEmpty()) body = "<div style=\"color:#8E8E93;font-size:12px;margin-bottom:10px\">" + ndate + "</div>" + body;
                final String fid = "local-news-" + id, ft = title, fh = body;
                boolean read = false;
                for (int k = 0; k < seen.length(); k++) if (fid.equals(seen.optString(k))) { read = true; break; }
                Row r = new Row();
                r.title = title;
                String cap = Util.s(n, "caption");
                String date = Util.s(n, "date");
                if (date.length() > 10) date = date.substring(0, 10);
                r.sub = (date.isEmpty() ? "" : date + " · ") + (cap.isEmpty() ? Util.stripHtml(body) : cap);
                if (!read) r.tag = "新公告";
                r.click = () -> {
                    markNewsSeen(fid);
                    Intent it = new Intent(this, DocActivity.class);
                    it.putExtra("title", ft); it.putExtra("html", fh);
                    startActivity(it);
                };
                local.add(r);
            }
            if (local.isEmpty()) return;
            rows.addAll(0, local);
            adapter.notifyDataSetChanged();
            empty.setVisibility(View.GONE);
        });
    }

    private void openNotice(JSONObject it) {
        final String id = Util.s(it, "id"), title = Util.s(it, "title");
        final Intent i = new Intent(this, DocActivity.class);
        i.putExtra("title", title);
        i.putExtra("html", Util.s(it, "content"));
        if (!id.isEmpty()) {
            Api.post(this, "notice/detail", body("id", id), (j, e) -> {
                if (j != null && Util.i(j, "code") == 1) {
                    JSONObject d = Util.obj(j, "data");
                    if (!Util.s(d, "content").isEmpty()) i.putExtra("html", Util.s(d, "content"));
                    if (!Util.s(d, "title").isEmpty()) i.putExtra("title", Util.s(d, "title"));
                }
                startActivity(i);
            });
        } else startActivity(i);
    }

    private void loadFeedbackList() {
        JSONObject b = page(0, 20);
        try { b.put("status", fbStatus); } catch (Exception ignored) {}
        Api.post(this, "wxbFeedback/wapreq/myFeedbackList", b, (j, e) -> {
            if (j == null) { finishLoad("加载失败，下拉重试"); return; }
            JSONArray list = Util.arr(Util.obj(j, "data"), "list");
            for (int i = 0; i < list.length(); i++) {
                JSONObject it = list.optJSONObject(i);
                if (it == null) continue;
                Row r = new Row();
                r.title = Util.s(it, "feedback"); if (r.title.length() > 40) r.title = r.title.substring(0, 40) + "…";
                r.sub = Util.s(it, "createTime") + " · " + Util.s(it, "questionTypeText");
                r.tag = Util.i(it, "unreadFlag") == 1 ? "有回复！" : "";
                r.raw = it;
                r.click = () -> { Intent i2 = new Intent(this, FeedbackDetailActivity.class); i2.putExtra("id", Util.s(it, "id")); startActivity(i2); };
                rows.add(r);
            }
            finishLoad("暂无反馈");
        });
    }

    private void loadTaskStats() {
        final String id = taskId;
        final int[] done = {0};
        final Row[] base = {null};
        Runnable check = () -> { done[0]++; if (done[0] >= 4) finishLoad("暂无头条数据"); };
        Api.post(this, "wechatShareTask/wapreq/taskStatisticsBaseInfo", body("id", id), (j, e) -> {
            if (j != null) {
                JSONObject d = Util.obj(j, "data");
                Row r = new Row();
                r.title = "互动数据";
                r.sub = "今日评论 " + Util.i(d, "todayCommentTimes") + " · 今日点赞 " + Util.i(d, "todayLikeTimes")
                        + "\n累计评论 " + Util.i(d, "totalCommentTimes") + " · 累计点赞 " + Util.i(d, "totalLikeTimes")
                        + "\n评论完成率 " + Util.d(d, "commentProcess") + "% · 点赞完成率 " + Util.d(d, "likeProcess") + "%";
                rows.add(r); base[0] = r;
            }
            check.run();
        });
        Api.post(this, "wechatShareTask/wapreq/taskHistogramV2", body2("taskId", id, "taskType", 1), (j, e) -> {
            if (j != null) {
                JSONArray arr = j.optJSONArray("data");
                int max = 0;
                if (arr != null) for (int i = 0; i < arr.length(); i++) max = Math.max(max, Util.i(arr.optJSONObject(i), "value"));
                if (arr != null) for (int i = 0; i < arr.length(); i++) {
                    JSONObject x = arr.optJSONObject(i); if (x == null) continue;
                    Row r = new Row(); r.title = "时段分布 · " + Util.s(x, "label"); r.right = Util.s(x, "value");
                    int val = Util.i(x, "value"); r.progress = max <= 0 ? 0 : Math.round(val * 100f / max);
                    rows.add(r);
                }
            }
            check.run();
        });
        Api.post(this, "wechatShareTask/wapreq/queryShareAndReadDaysStats", body("id", id), (j, e) -> {
            if (j != null) {
                JSONArray arr = j.optJSONArray("data");
                if (arr != null) for (int i = 0; i < arr.length(); i++) {
                    JSONObject x = arr.optJSONObject(i); if (x == null) continue;
                    Row r = new Row(); r.title = "分享/阅读 · " + Util.s(x, "dayStr");
                    r.sub = "分享 " + Util.s(x, "shareTimes") + " · 被读 " + Util.s(x, "shareBeRead");
                    rows.add(r);
                }
            }
            check.run();
        });
        final int[] logsDone = {0};
        for (int desc = 1; desc <= 2; desc++) {
            final int dt = desc;
            JSONObject b = body2("taskId", id, "descType", dt);
            try { b.put("pageNo", 1).put("pageSize", 20); } catch (Exception ignored) {}
            Api.post(this, "wechatShareTask/wapreq/taskExecLogList", b, (j, e) -> {
                if (j != null) {
                    JSONArray list = Util.arr(Util.obj(j, "data"), "list");
                    if (list.length() > 0) {
                        Row head = new Row(); head.title = dt == 1 ? "评论明细" : "点赞明细"; rows.add(head);
                        for (int i = 0; i < list.length(); i++) {
                            JSONObject x = list.optJSONObject(i); if (x == null) continue;
                            Row r = new Row(); r.title = Util.s(x, "name");
                            r.sub = Util.s(x, "createTime") + " · 工号 " + Util.s(x, "username");
                            r.right = String.valueOf(Util.i(x, dt == 1 ? "commentTimes" : "likeTimes"));
                            Prefs.bookLearn(this, Util.s(x, "name"), Util.s(x, "username"));
                            rows.add(r);
                        }
                    }
                }
                logsDone[0]++;
                if (logsDone[0] == 2) check.run();
            });
        }
    }

    private static JSONObject body(String k, Object v) {
        JSONObject b = new JSONObject(); try { b.put(k, v); } catch (Exception ignored) {} return b;
    }
    private static JSONObject body2(String k1, Object v1, String k2, Object v2) {
        JSONObject b = body(k1, v1); try { b.put(k2, v2); } catch (Exception ignored) {} return b;
    }

    class Adapter extends RecyclerView.Adapter<Adapter.VH> {
        @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
            com.google.android.material.card.MaterialCardView card = Ui.card(FormActivity.this);
            LinearLayout box = new LinearLayout(FormActivity.this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(Ui.dp(FormActivity.this, 14), Ui.dp(FormActivity.this, 12), Ui.dp(FormActivity.this, 14), Ui.dp(FormActivity.this, 12));
            LinearLayout top = new LinearLayout(FormActivity.this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView tv = Ui.text(FormActivity.this, "", 15, R.color.label, false);
            top.addView(tv, new LinearLayout.LayoutParams(0, -2, 1));
            TextView tr = Ui.text(FormActivity.this, "", 16, R.color.green, true);
            top.addView(tr);
            box.addView(top);
            TextView sub = Ui.text(FormActivity.this, "", 12, R.color.label2, false);
            sub.setPadding(0, Ui.dp(FormActivity.this, 4), 0, 0);
            box.addView(sub);
            TextView tag = Ui.tag(FormActivity.this, "", R.drawable.bg_tag_blue, R.color.accent);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2); tlp.topMargin = Ui.dp(FormActivity.this, 6);
            box.addView(tag, tlp);
            LinearProgressIndicator pi = new LinearProgressIndicator(FormActivity.this);
            pi.setMax(100);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, Ui.dp(FormActivity.this, 6)); plp.topMargin = Ui.dp(FormActivity.this, 8);
            box.addView(pi, plp);
            card.addView(box);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(Ui.dp(FormActivity.this, 12), Ui.dp(FormActivity.this, 4), Ui.dp(FormActivity.this, 12), Ui.dp(FormActivity.this, 4));
            card.setLayoutParams(lp);
            return new VH(card, tv, tr, sub, tag, pi);
        }
        @Override public void onBindViewHolder(@NonNull VH h, int pos) {
            Row r = rows.get(pos);
            h.title.setText(r.title);
            h.right.setText(r.right); h.right.setVisibility(r.right.isEmpty() ? View.GONE : View.VISIBLE);
            h.sub.setText(r.sub); h.sub.setVisibility(r.sub.isEmpty() ? View.GONE : View.VISIBLE);
            h.tag.setVisibility(r.tag.isEmpty() ? View.GONE : View.VISIBLE);
            h.tag.setText(r.tag);
            h.progress.setVisibility(r.progress >= 0 ? View.VISIBLE : View.GONE);
            if (r.progress >= 0) h.progress.setProgressCompat(r.progress, false);
            h.itemView.setOnClickListener(v -> { if (r.click != null) r.click.run(); });
            h.itemView.setClickable(r.click != null);
        }
        @Override public int getItemCount() { return rows.size(); }
        class VH extends RecyclerView.ViewHolder {
            final TextView title, right, sub, tag; final LinearProgressIndicator progress;
            VH(View v, TextView a, TextView b, TextView c, TextView d, LinearProgressIndicator e) { super(v); title = a; right = b; sub = c; tag = d; progress = e; }
        }
    }
}
