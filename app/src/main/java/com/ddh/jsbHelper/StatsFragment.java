package com.ddh.jsbHelper;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.progressindicator.LinearProgressIndicator;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** 统计页：累计积分、头条完成率、今日战报、队内排行入口。图表全部使用系统/ Material 进度条与原生文本。 */
public class StatsFragment extends Fragment implements MainActivity.Refreshable {
    private SwipeRefreshLayout swipe;
    private LinearLayout content;
    private boolean loading = false;
    private int allUsers = 0;
    private JSONObject lastRank = new JSONObject(), lastMp = new JSONObject(), lastUn = new JSONObject();
    private JSONArray lastTasks = new JSONArray();

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup parent, @Nullable Bundle b) {
        swipe = new SwipeRefreshLayout(requireContext());
        content = new LinearLayout(requireContext());
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(requireContext(), 14), Ui.dp(requireContext(), 4), Ui.dp(requireContext(), 14), Ui.dp(requireContext(), 104));
        androidx.core.widget.NestedScrollView sv = new androidx.core.widget.NestedScrollView(requireContext());
        sv.addView(content);
        swipe.addView(sv);
        swipe.setColorSchemeResources(R.color.accent);
        swipe.setOnRefreshListener(this::load);
        return swipe;
    }

    @Override public void onViewCreated(@NonNull View v, @Nullable Bundle b) {
        allUsers = Prefs.integer(requireContext(), "nb.allusers.n", 0);
        long t = Prefs.sp(requireContext()).getLong("nb.allusers.t", 0);
        if (!Demo.enabled && System.currentTimeMillis() / 1000 - t > 7 * 86400L) fetchAllUsers();
        Object cached = Prefs.loadCache(requireContext(), "stats");
        if (cached instanceof JSONObject) {
            JSONObject o = (JSONObject) cached;
            render(Util.obj(o, "rank"), Util.obj(o, "mp"), new JSONObject(), new JSONArray());
        }
        load();
    }

    @Override public void onShown() { load(); }

    private void load() {
        if (Demo.enabled) { render(Demo.rank(), Demo.mp(), Demo.un(), Demo.tasks()); return; }
        if (loading) return;
        loading = true;
        final JSONObject rank = new JSONObject(), mp = new JSONObject(), un = new JSONObject();
        final JSONArray tasks = new JSONArray();
        final JSONObject[] cacheObj = {null};
        Api.post(requireContext().getApplicationContext(), "integralController/wapreq/myIntegralRankInfo", new JSONObject(), (j, e) -> {
            if (j != null) merge(rank, Util.obj(j, "data"));
            checkDone(rank, mp, un, tasks);
        });
        Api.post(requireContext().getApplicationContext(), "wechatShareTask/wapreq/myPageStatsData", new JSONObject(), (j, e) -> {
            if (j != null) merge(mp, Util.obj(j, "data"));
            if (mp.length() > 0 && rank.length() > 0) {
                JSONObject c = new JSONObject();
                try { c.put("rank", rank).put("mp", mp); } catch (Exception ignored) {}
                Prefs.saveCache(requireContext(), "stats", c);
            }
            checkDone(rank, mp, un, tasks);
        });
        Api.post(requireContext().getApplicationContext(), "wechatShareTask/wapreq/unfinishedStats", new JSONObject(), (j, e) -> {
            if (j != null) merge(un, Util.obj(j, "data"));
            checkDone(rank, mp, un, tasks);
        });
        Api.fetchAllTasks(requireContext().getApplicationContext(), null, "live", null, null, (arr, err) -> {
            for (int i = 0; i < arr.length(); i++) tasks.put(arr.opt(i));
            checkDone(rank, mp, un, tasks);
        });
    }

    private int doneCount = 0;
    private void checkDone(JSONObject rank, JSONObject mp, JSONObject un, JSONArray tasks) {
        doneCount++;
        if (doneCount < 4) return;
        doneCount = 0;
        loading = false;
        if (swipe != null) swipe.setRefreshing(false);
        if (getView() != null) render(rank, mp, un, tasks);
    }

    private static void merge(JSONObject a, JSONObject b) {
        if (b == null) return;
        java.util.Iterator<String> it = b.keys();
        while (it.hasNext()) { String k = it.next(); try { a.put(k, b.opt(k)); } catch (Exception ignored) {} }
    }

    private void fetchAllUsers() {
        JSONObject b = new JSONObject();
        try { b.put("pageNo", 1).put("pageSize", 1); } catch (Exception ignored) {}
        Api.post(requireContext().getApplicationContext(), "wechatShareTask/wapreq/taskSpreadTopRank", b, (j, e) -> {
            if (j == null) return;
            JSONArray list = Util.arr(Util.obj(j, "data"), "list");
            JSONObject first = list.length() > 0 ? list.optJSONObject(0) : null;
            String id = Util.s(first, "id");
            if (id.isEmpty()) return;
            JSONObject b2 = new JSONObject();
            try { b2.put("taskId", id).put("descType", 1).put("pageNo", 1).put("pageSize", 1); } catch (Exception ignored) {}
            Api.post(requireContext().getApplicationContext(), "wechatShareTask/wapreq/taskTimesUserRankList", b2, (j2, e2) -> {
                if (j2 == null) return;
                int total = Util.i(Util.obj(j2, "data"), "total");
                if (total <= 0) return;
                allUsers = total;
                Prefs.putInt(requireContext(), "nb.allusers.n", total);
                Prefs.sp(requireContext()).edit().putLong("nb.allusers.t", System.currentTimeMillis() / 1000).apply();
                if (getView() != null && lastRank.length() > 0) render(lastRank, lastMp, lastUn, lastTasks);
            });
        });
    }

    private void render(JSONObject rank, JSONObject mp, JSONObject un, JSONArray tasks) {
        lastRank = rank; lastMp = mp; lastUn = un; lastTasks = tasks;
        content.removeAllViews();
        android.content.Context c = requireContext();

        // ① 累计积分
        com.google.android.material.card.MaterialCardView integral = Ui.card(c, 26, R.color.accent);
        integral.setCardBackgroundColor(Ui.color(c, R.color.accent));
        LinearLayout ib = new LinearLayout(c);
        ib.setOrientation(LinearLayout.VERTICAL);
        ib.setPadding(Ui.dp(c, 20), Ui.dp(c, 18), Ui.dp(c, 20), Ui.dp(c, 18));
        LinearLayout top = new LinearLayout(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView cap = Ui.text(c, "累计积分", 13, R.color.white, false);
        top.addView(cap, new LinearLayout.LayoutParams(0, -2, 1));
        TextView rec = Ui.text(c, "积分流水 ›", 13, R.color.white, true);
        rec.setOnClickListener(v -> openList("records", "积分流水"));
        top.addView(rec);
        ib.addView(top);
        TextView sum = Ui.text(c, "" + Util.i(rank, "integralSum"), 42, R.color.white, true);
        sum.setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 8));
        ib.addView(sum);
        Map<String, String> dims = new LinkedHashMap<>();
        dims.put("integralSumGlobalRank", "全站排名"); dims.put("integralSumZhongduiRank", "中队排名");
        dims.put("integralToutiaoRank", "头条"); dims.put("integralZhuchang1Rank", "主场一");
        dims.put("integralZhuchang2Rank", "主场二"); dims.put("integralCommentRank", "评论");
        dims.put("integralLikeRank", "点赞"); dims.put("integralShareRank", "分享"); dims.put("integralBereadRank", "被读");
        java.util.List<String[]> cells = new ArrayList<>();
        if (allUsers > 0) cells.add(new String[]{"全站人数", String.valueOf(allUsers)});
        for (Map.Entry<String, String> e : dims.entrySet()) {
            int v = Util.i(rank, e.getKey());
            if (v > 0) cells.add(new String[]{e.getValue(), "No." + v});
        }
        LinearLayout grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.HORIZONTAL);
        int n = 0;
        for (String[] cellData : cells) {
            if (n > 0 && n % 3 == 0) {
                ib.addView(grid);
                grid = new LinearLayout(c);
                grid.setOrientation(LinearLayout.HORIZONTAL);
                grid.setPadding(0, Ui.dp(c, 6), 0, 0);
            }
            LinearLayout cell = new LinearLayout(c);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setBackgroundResource(R.drawable.bg_metric_cell);
            cell.setPadding(Ui.dp(c, 10), Ui.dp(c, 8), Ui.dp(c, 10), Ui.dp(c, 8));
            TextView name = Ui.text(c, cellData[0], 11, R.color.white, false);
            name.setAlpha(0.86f);
            TextView val = Ui.text(c, cellData[1], 15, R.color.white, true);
            cell.addView(name); cell.addView(val);
            LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(0, -2, 1);
            cellLp.setMargins(Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3));
            grid.addView(cell, cellLp);
            n++;
        }
        if (n > 0) ib.addView(grid);
        integral.addView(ib);
        addCard(integral);

        // ② 头条完成率
        com.google.android.material.card.MaterialCardView cc = Ui.card(c);
        LinearLayout cb = new LinearLayout(c);
        cb.setOrientation(LinearLayout.VERTICAL);
        cb.setPadding(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16), Ui.dp(c, 14));
        cb.addView(Ui.text(c, "头条完成率", 16, R.color.label, true));
        int[] types = {4, 1, 2};
        String[] names = {"分享", "评论", "点赞"};
        int totalNeed = 0, totalFin = 0;
        LinearLayout rowsBox = new LinearLayout(c);
        rowsBox.setOrientation(LinearLayout.VERTICAL);
        rowsBox.setPadding(0, Ui.dp(c, 8), 0, 0);
        for (int k = 0; k < 3; k++) {
            int need = 0, fin = 0;
            for (int i = 0; i < tasks.length(); i++) {
                JSONObject it = tasks.optJSONObject(i);
                if (it == null || (Util.i(it, "isType") & types[k]) == 0) continue;
                need++;
                if (Util.doneForType(it, types[k])) fin++;
            }
            totalNeed += need; totalFin += fin;
            rowsBox.addView(progressRow(c, names[k], fin, need));
        }
        cb.addView(rowsBox);
        TextView un2 = Ui.text(c, "未完成头条 " + Util.i(un, "toutiaoUnfinish") + " · 未完成主场 " + Util.i(un, "zhuchangUnfinish"), 12, R.color.label2, false);
        un2.setPadding(0, Ui.dp(c, 8), 0, 0);
        cb.addView(un2);
        cc.addView(cb);
        addCard(cc);

        // ③ 今日战报
        com.google.android.material.card.MaterialCardView tc = Ui.card(c);
        LinearLayout tb = new LinearLayout(c);
        tb.setOrientation(LinearLayout.VERTICAL);
        tb.setPadding(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16), Ui.dp(c, 14));
        tb.addView(Ui.text(c, "今日战报", 16, R.color.label, true));
        String[][] metrics = {{"评论", "personalCommentToday", "personalCommentSum"}, {"点赞", "personalLikeToday", "personalLikeSum"},
                {"分享", "personalShareToday", "personalShareSum"}, {"被读", "personalBereadToday", "personalBereadSum"}};
        int todayAll = 0, sumAll = 0;
        for (String[] m : metrics) {
            int td = Util.i(mp, m[1]), sm = Util.i(mp, m[2]);
            todayAll += td; sumAll += sm;
            LinearLayout r = new LinearLayout(c);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(0, Ui.dp(c, 7), 0, 0);
            r.addView(Ui.text(c, m[0], 14, R.color.label, false), new LinearLayout.LayoutParams(0, -2, 1));
            r.addView(Ui.text(c, "今日 " + td + "  累计 " + sm, 13, R.color.label2, false));
            tb.addView(r);
        }
        TextView footnote = Ui.text(c, "今日共 " + todayAll + " 次互动 · 累计 " + sumAll + " 次", 12, R.color.label3, false);
        footnote.setPadding(0, Ui.dp(c, 8), 0, 0);
        tb.addView(footnote);
        tc.addView(tb);
        addCard(tc);

        // ④ 队内积分排行
        com.google.android.material.card.MaterialCardView rc = Ui.card(c);
        rc.addView(Ui.rowIcon(c, R.drawable.ic_stats_white, R.color.orange, "队内积分排行", "查看中队成员积分", "", false, v -> openList("rank", "队内积分排行")));
        addCard(rc);
        if (getActivity() != null) getActivity().invalidateOptionsMenu();
    }

    private LinearLayout progressRow(android.content.Context c, String label, int fin, int need) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, Ui.dp(c, 6), 0, 0);
        LinearLayout top = new LinearLayout(c);
        top.addView(Ui.text(c, label, 14, R.color.label, false), new LinearLayout.LayoutParams(0, -2, 1));
        int pct = need == 0 ? 0 : Math.round(fin * 100f / need);
        top.addView(Ui.text(c, fin + "/" + need + " · " + pct + "%", 12, R.color.label2, false));
        box.addView(top);
        LinearProgressIndicator p = new LinearProgressIndicator(c);
        p.setMax(100); p.setProgressCompat(pct, false);
        p.setIndicatorColor(Ui.color(c, R.color.accent));
        p.setTrackColor(Ui.color(c, R.color.field));
        p.setTrackStopIndicatorSize(0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(c, 6));
        lp.topMargin = Ui.dp(c, 6); lp.bottomMargin = Ui.dp(c, 4);
        box.addView(p, lp);
        return box;
    }

    private void addCard(View card) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(requireContext(), 12);
        content.addView(card, lp);
    }

    private void openList(String kind, String title) {
        Intent i = new Intent(requireContext(), FormActivity.class);
        i.putExtra("kind", kind); i.putExtra("title", title);
        startActivity(i);
    }
}
