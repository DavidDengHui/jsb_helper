package com.ddh.jsbHelper;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 通用原生列表页：队内排行 / 积分流水 / 单条头条数据 / 消息通知 / 我的反馈；支持触底分页与重试。 */
public class FormActivity extends AppCompatActivity {
    static class Row {
        String title = "", sub = "", right = "", tag = ""; int tagColor = R.color.accent, tagBg = R.drawable.bg_tag_blue; int progress = -1;
        int footer = 0; // 0 普通行；1 加载中；2 没有更多；3 上拉加载更多；4 加载失败
        JSONObject raw; Runnable click;
    }

    private String kind, taskId = "";
    private SwipeRefreshLayout swipe;
    private RecyclerView rv;
    private TextView empty;
    private final List<Row> rows = new ArrayList<>();
    private final List<Row> pinnedNews = new ArrayList<>();
    private final List<Row> serverRows = new ArrayList<>();
    private final Set<String> seenKeys = new HashSet<>();
    private Adapter adapter;
    private boolean loading = false, loadingMore = false, end = false, failedMore = false, isPaginated = false;
    private int pageNo = 1, pageSize = 20, fbStatus = 0;
    private String defaultEmpty = "暂无数据";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        kind = getIntent().getStringExtra("kind");
        if (kind == null) kind = "rank";
        taskId = getIntent().getStringExtra("taskId");
        if (taskId == null) taskId = "";
        String title = getIntent().getStringExtra("title");
        if (title == null) title = "列表";

        if ("rank".equals(kind)) { pageNo = 1; pageSize = 50; isPaginated = true; defaultEmpty = "暂无排行数据"; }
        else if ("records".equals(kind)) { pageNo = 1; pageSize = 50; isPaginated = true; defaultEmpty = "暂无积分流水"; }
        else if ("notices".equals(kind)) { pageNo = 1; pageSize = 20; isPaginated = true; defaultEmpty = "暂无消息"; }
        else if ("feedback_list".equals(kind)) { pageNo = 0; pageSize = 20; isPaginated = true; defaultEmpty = "暂无反馈"; }
        else { isPaginated = false; defaultEmpty = "暂无头条数据"; }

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
                chip.setId(View.generateViewId());
                chip.setTag(vals[i]);
                cg.addView(chip);
            }
            cg.setOnCheckedStateChangeListener((g, ids) -> {
                if (ids.isEmpty()) return;
                View v = g.findViewById(ids.get(0));
                if (v != null && v.getTag() instanceof Integer) { fbStatus = (Integer) v.getTag(); loadFirst(); }
            });
            LinearLayout.LayoutParams cglp = new LinearLayout.LayoutParams(-1, -2);
            cglp.setMargins(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 4));
            root.addView(cg, cglp);
            android.view.MenuItem add = tb.getMenu().add(0, 1, 0, "新建");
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
        rv.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 104));
        adapter = new Adapter();
        rv.setAdapter(adapter);
        rv.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy <= 0 || !isPaginated || loading || loadingMore || end || Demo.enabled) return;
                RecyclerView.LayoutManager lm = recyclerView.getLayoutManager();
                if (!(lm instanceof LinearLayoutManager)) return;
                int last = ((LinearLayoutManager) lm).findLastVisibleItemPosition();
                if (last >= adapter.getItemCount() - 5) loadNext();
            }
        });
        frame.addView(rv, new FrameLayout.LayoutParams(-1, -1));
        empty = Ui.text(this, "加载中…", 14, R.color.label3, false);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        frame.addView(empty, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        swipe.addView(frame);
        root.addView(swipe, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        swipe.setOnRefreshListener(this::loadFirst);
        loadFirst();
    }

    @Override protected void onResume() {
        super.onResume();
        if (rv != null && !loading) loadFirst();
    }

    private void loadFirst() {
        if (loading || loadingMore) return;
        if (Demo.enabled) { demoLoad(); swipe.setRefreshing(false); return; }
        loading = true;
        failedMore = false;
        end = false;
        pageNo = "feedback_list".equals(kind) ? 0 : 1;
        serverRows.clear();
        pinnedNews.clear();
        seenKeys.clear();
        rows.clear();
        refreshContent(null);
        if ("task_stats".equals(kind)) { loadTaskStats(); return; }
        requestPage(pageNo, true);
    }

    private void loadNext() {
        if (!isPaginated || loading || loadingMore || end || Demo.enabled) return;
        loadingMore = true;
        failedMore = false;
        refreshContent(null);
        requestPage(pageNo, false);
    }

    private void requestPage(int page, boolean reset) {
        if ("rank".equals(kind)) {
            Api.post(this, "integralController/wapreq/userIntegralRankListV2", pageObj(page, pageSize), (j, e) -> handlePage(j, page, reset, pageSize, true, false));
        } else if ("records".equals(kind)) {
            Api.post(this, "integralController/wapreq/myIntegralRecords", pageObj(page, pageSize), (j, e) -> handlePage(j, page, reset, pageSize, true, false));
        } else if ("notices".equals(kind)) {
            Api.postForm(this, "notice/myList", pageObj(page, pageSize), (j, e) -> handlePage(j, page, reset, pageSize, true, true));
        } else if ("feedback_list".equals(kind)) {
            JSONObject b = pageObj(page, pageSize);
            try { b.put("status", fbStatus); } catch (Exception ignored) {}
            Api.post(this, "wxbFeedback/wapreq/myFeedbackList", b, (j, e) -> handlePage(j, page, reset, pageSize, false, false));
        } else finishStatsLoad();
    }

    private void handlePage(JSONObject j, int page, boolean reset, int size, boolean oneBased, boolean notices) {
        loading = false;
        loadingMore = false;
        if (swipe != null) swipe.setRefreshing(false);
        if (j == null || Util.i(j, "code") != 1) {
            if (reset) { end = true; refreshContent("加载失败，下拉重试"); }
            else { failedMore = true; refreshContent(null); }
            return;
        }
        JSONObject d = Util.obj(j, "data");
        JSONArray list = Util.arr(d, "list");
        int total = Util.i(d, "total");
        for (int i = 0; i < list.length(); i++) {
            JSONObject it = list.optJSONObject(i);
            if (it == null) continue;
            Row r = null; String key = null;
            if ("rank".equals(kind)) {
                String name = Util.s(it, "name"); if (name.isEmpty()) name = Util.s(it, "userName");
                Prefs.bookLearn(this, name, Util.s(it, "userName"));
                int rank = (page - 1) * size + i + 1;
                r = new Row();
                r.title = rank + ".  " + (name.isEmpty() ? "未命名" : name);
                if (Util.s(Prefs.user(this), "userId").equals(Util.s(it, "userId"))) r.title += "（我）";
                r.right = Util.s(it, "integralSum");
                r.tag = rank <= 3 ? new String[]{"金", "银", "铜"}[rank - 1] : "";
                key = "u:" + Util.s(it, "userId") + "|" + Util.s(it, "userName") + "|" + rank;
            } else if ("records".equals(kind)) {
                r = new Row();
                r.title = Util.s(it, "title");
                r.sub = Util.s(it, "createTime") + " · " + recType(Util.i(it, "integralType"));
                int n = Util.i(it, "integral");
                r.right = n >= 0 ? "+" + n : String.valueOf(n);
                key = "r:" + Util.s(it, "id") + "|" + r.title + "|" + Util.s(it, "createTime") + "|" + n + "|" + Util.i(it, "integralType");
            } else if ("notices".equals(kind)) {
                r = new Row();
                r.title = Util.s(it, "title");
                r.sub = Util.s(it, "createTime") + " · " + Util.stripHtml(Util.s(it, "content"));
                if (r.sub.length() > 90) r.sub = r.sub.substring(0, 90) + "…";
                r.raw = it;
                r.click = () -> openNotice(it);
                key = "n:" + Util.s(it, "id") + "|" + r.title + "|" + Util.s(it, "createTime");
            } else if ("feedback_list".equals(kind)) {
                r = new Row();
                r.title = Util.s(it, "feedback"); if (r.title.length() > 40) r.title = r.title.substring(0, 40) + "…";
                r.sub = Util.s(it, "createTime") + " · " + Util.s(it, "questionTypeText");
                r.tag = Util.i(it, "unreadFlag") == 1 ? "有回复！" : "";
                r.raw = it;
                r.click = () -> { Intent i2 = new Intent(this, FeedbackDetailActivity.class); i2.putExtra("id", Util.s(it, "id")); startActivity(i2); };
                key = "f:" + Util.s(it, "id") + "|" + r.title + "|" + Util.s(it, "createTime");
            }
            if (r == null || key == null || !seenKeys.add(key)) continue;
            serverRows.add(r);
        }
        pageNo = page + 1;
        boolean covered = total > 0 && (oneBased ? page * size >= total : (page + 1) * size >= total);
        end = list.length() < size || list.length() == 0 || covered;
        if (reset && notices) loadSourceNews();
        refreshContent(null);
    }

    private void finishStatsLoad() {
        loading = false;
        loadingMore = false;
        if (swipe != null) swipe.setRefreshing(false);
        rows.clear();
        rows.addAll(serverRows);
        adapter.submit(rows);
        empty.setText(defaultEmpty);
        empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void refreshContent(String emptyMsg) {
        rows.clear();
        rows.addAll(pinnedNews);
        rows.addAll(serverRows);
        boolean has = !rows.isEmpty();
        if (isPaginated && has) {
            Row f = new Row();
            f.footer = loadingMore ? 1 : failedMore ? 4 : end ? 2 : 3;
            f.click = this::loadNext;
            rows.add(f);
        }
        adapter.submit(rows);
        if (has) { empty.setVisibility(View.GONE); return; }
        empty.setVisibility(View.VISIBLE);
        empty.setText(emptyMsg != null ? emptyMsg : (loading ? "加载中…" : defaultEmpty));
    }

    private JSONObject pageObj(int no, int size) {
        JSONObject b = new JSONObject();
        try { b.put("pageNo", no).put("pageSize", size); } catch (Exception ignored) {}
        return b;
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

    /** 更新源 news 作为本地公告置顶，不参与服务端分页计数。 */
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
                r.sub = (ndate.isEmpty() ? "" : ndate + " · ") + (cap.isEmpty() ? Util.stripHtml(body) : cap);
                if (!read) r.tag = "新公告";
                r.click = () -> {
                    markNewsSeen(fid);
                    Intent it = new Intent(this, DocActivity.class);
                    it.putExtra("title", ft); it.putExtra("html", fh);
                    startActivity(it);
                };
                local.add(r);
            }
            pinnedNews.clear();
            pinnedNews.addAll(local);
            if (!pinnedNews.isEmpty()) refreshContent("暂无消息");
        });
    }

    private void loadTaskStats() {
        final String id = taskId;
        final int[] done = {0};
        final Runnable check = () -> { done[0]++; if (done[0] >= 4) finishStatsLoad(); };
        serverRows.clear();
        Api.post(this, "wechatShareTask/wapreq/taskStatisticsBaseInfo", body("id", id), (j, e) -> {
            if (j != null) {
                JSONObject d = Util.obj(j, "data");
                Row r = new Row();
                r.title = "互动数据";
                r.sub = "今日评论 " + Util.i(d, "todayCommentTimes") + " · 今日点赞 " + Util.i(d, "todayLikeTimes")
                        + "\n累计评论 " + Util.i(d, "totalCommentTimes") + " · 累计点赞 " + Util.i(d, "totalLikeTimes")
                        + "\n评论完成率 " + Util.d(d, "commentProcess") + "% · 点赞完成率 " + Util.d(d, "likeProcess") + "%";
                serverRows.add(r);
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
                    serverRows.add(r);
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
                    serverRows.add(r);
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
                        Row head = new Row(); head.title = dt == 1 ? "评论明细" : "点赞明细"; serverRows.add(head);
                        for (int i = 0; i < list.length(); i++) {
                            JSONObject x = list.optJSONObject(i); if (x == null) continue;
                            Row r = new Row(); r.title = Util.s(x, "name");
                            r.sub = Util.s(x, "createTime") + " · 工号 " + Util.s(x, "username");
                            r.right = String.valueOf(Util.i(x, dt == 1 ? "commentTimes" : "likeTimes"));
                            Prefs.bookLearn(this, Util.s(x, "name"), Util.s(x, "username"));
                            serverRows.add(r);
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

    private void demoLoad() {
        rows.clear();
        if ("rank".equals(kind)) {
            String[] n = {"张伟", "李娜", "王强", "演示用户", "赵敏"}; String[] v = {"1680", "1520", "1400", "1280", "1190"};
            for (int i = 0; i < n.length; i++) { Row r = new Row(); r.title = (i + 1) + ".  " + n[i] + (i == 3 ? "（我）" : ""); r.right = v[i]; rows.add(r); }
        } else if ("records".equals(kind)) {
            String[][] it = {{"头条分享奖励", "2026-12-23 09:20:00", "+5"}, {"评论审核通过", "2026-12-22 18:10:00", "+10"}, {"点赞任务奖励", "2026-12-22 11:05:00", "+3"}};
            for (String[] x : it) { Row r = new Row(); r.title = x[0]; r.sub = x[1]; r.right = x[2]; rows.add(r); }
        } else if ("task_stats".equals(kind)) {
            Row a = new Row(); a.title = "互动数据"; a.sub = "今日评论 12 · 今日点赞 18\n累计评论 326 · 累计点赞 450\n评论完成率 86.5% · 点赞完成率 91.2%"; rows.add(a);
            Row b = new Row(); b.title = "时段分布 · 12~18"; b.right = "28"; b.progress = 82; rows.add(b);
        } else if ("notices".equals(kind)) {
            Row r1 = new Row(); r1.title = "安卓版助手 2.9.73 上线"; r1.sub = "2026-12-23 · 对齐 iOS 2.9.73。"; rows.add(r1);
        } else if ("feedback_list".equals(kind)) {
            Row r = new Row(); r.title = "上传截图后列表没有及时刷新"; r.sub = "2026-12-22 14:30:00 · 功能建议"; r.tag = "有回复！"; rows.add(r);
        }
        adapter.submit(rows);
        empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        empty.setText(defaultEmpty);
    }

    class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final List<Row> data = new ArrayList<>();

        void submit(List<Row> list) {
            data.clear();
            data.addAll(list);
            notifyDataSetChanged();
        }

        @Override public int getItemCount() { return data.size(); }

        @Override public int getItemViewType(int pos) { return data.get(pos).footer != 0 ? 1 : 0; }

        @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int viewType) {
            if (viewType == 1) {
                LinearLayout box = new LinearLayout(FormActivity.this);
                box.setOrientation(LinearLayout.HORIZONTAL);
                box.setGravity(Gravity.CENTER);
                box.setPadding(0, Ui.dp(FormActivity.this, 14), 0, Ui.dp(FormActivity.this, 18));
                ProgressBar pb = new ProgressBar(FormActivity.this);
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(Ui.dp(FormActivity.this, 20), Ui.dp(FormActivity.this, 20));
                plp.rightMargin = Ui.dp(FormActivity.this, 8);
                box.addView(pb, plp);
                TextView tv = Ui.text(FormActivity.this, "", 13, R.color.label3, false);
                box.addView(tv);
                return new FootVH(box, pb, tv);
            }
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
            pi.setTrackStopIndicatorSize(0);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, Ui.dp(FormActivity.this, 6)); plp.topMargin = Ui.dp(FormActivity.this, 8);
            box.addView(pi, plp);
            card.addView(box);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(Ui.dp(FormActivity.this, 12), Ui.dp(FormActivity.this, 4), Ui.dp(FormActivity.this, 12), Ui.dp(FormActivity.this, 4));
            card.setLayoutParams(lp);
            return new VH(card, tv, tr, sub, tag, pi);
        }

        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int pos) {
            Row r = data.get(pos);
            if (holder instanceof FootVH) {
                FootVH f = (FootVH) holder;
                boolean spin = r.footer == 1;
                f.pb.setVisibility(spin ? View.VISIBLE : View.GONE);
                f.tv.setText(spin ? "正在加载…" : r.footer == 2 ? "没有更多了" : r.footer == 4 ? "加载失败，点按重试" : "上拉加载更多");
                f.tv.setTextColor(Ui.color(FormActivity.this, r.footer == 4 ? R.color.red : R.color.label3));
                boolean clickable = (r.footer == 3 || r.footer == 4) && r.click != null;
                f.itemView.setOnClickListener(clickable ? v -> r.click.run() : null);
                f.itemView.setClickable(clickable);
                return;
            }
            VH h = (VH) holder;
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

        class VH extends RecyclerView.ViewHolder {
            final TextView title, right, sub, tag; final LinearProgressIndicator progress;
            VH(View v, TextView a, TextView b, TextView c, TextView d, LinearProgressIndicator e) { super(v); title = a; right = b; sub = c; tag = d; progress = e; }
        }
        class FootVH extends RecyclerView.ViewHolder {
            final ProgressBar pb; final TextView tv;
            FootVH(View v, ProgressBar p, TextView t) { super(v); pb = p; tv = t; }
        }
    }
}
