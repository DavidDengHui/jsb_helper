package com.ddh.jsbHelper;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 头条页（iOS 2.9.73）：缓存首屏、今日信息卡、已过期归档、分享只补缺失渠道、新头条提醒。 */
public class TasksFragment extends Fragment implements MainActivity.Refreshable {
    private final JSONArray all = new JSONArray();
    private final JSONArray rows = new JSONArray();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private RecyclerView recycler;
    private TaskAdapter adapter;
    private SwipeRefreshLayout swipe;
    private TextView tvEmpty, tvTodayPts, tvTodayNew, tvExpFoot;
    private View todayCard, btnClearSearch;
    private EditText etSearch;
    private MaterialButton btnFilter;
    private ChipGroup kindGroup;
    private String filter = "live", cs = "", ce = "", q = "";
    private final Set<String> selIds = new HashSet<>(), selNames = new HashSet<>();
    private JSONArray tags = new JSONArray();
    private boolean busy = false, lastErr = false, tagsLoading = false, expLoading = false, expEnd = false;
    private int expPage = 0;
    private JSONArray expArchived = new JSONArray();
    private Set<String> expArchiveIds = new HashSet<>(), expActive = new HashSet<>();
    private Map<String, JSONObject> expSynth = new LinkedHashMap<>();
    private int kind = 0;
    private boolean sharing = false, stopShare = false;
    private int shareOk = 0, sharePartial = 0;
    private boolean askedNotif = false;
    private androidx.activity.result.ActivityResultLauncher<String> notifLauncher;
    private Ui.Loading currentShareLoading;
    private JSONObject todayStats;
    private int newShare = 0, newComment = 0, newLike = 0;

    @Override public void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        notifLauncher = registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(), granted -> {
            Prefs.putBool(requireContext(), "nb.perm.notif.asked", true);
            if (granted) {
                Object cached = Prefs.loadCache(requireContext(), "tasks");
                if (cached instanceof JSONArray) App.scheduleReminders(requireContext(), (JSONArray) cached);
            }
        });
    }

    private void askNotifyPermission() {
        if (Demo.enabled || askedNotif || android.os.Build.VERSION.SDK_INT < 33) return;
        if (!Prefs.remindOn(requireContext()) && !Prefs.remindNewOn(requireContext())) return;
        if (androidx.core.content.ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        askedNotif = true;
        notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS);
    }

    private boolean notificationsEnabled() {
        if (android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return false;
        return androidx.core.app.NotificationManagerCompat.from(requireContext()).areNotificationsEnabled();
    }

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup parent, @Nullable Bundle b) {
        setHasOptionsMenu(true);
        return inf.inflate(R.layout.fragment_tasks, parent, false);
    }

    @Override public void onViewCreated(@NonNull View v, @Nullable Bundle b) {
        recycler = v.findViewById(R.id.recycler);
        swipe = v.findViewById(R.id.swipe);
        tvEmpty = v.findViewById(R.id.tvEmpty);
        etSearch = v.findViewById(R.id.etSearch);
        btnClearSearch = v.findViewById(R.id.btnClearSearch);
        btnFilter = v.findViewById(R.id.btnFilter);
        kindGroup = v.findViewById(R.id.kindGroup);
        todayCard = v.findViewById(R.id.todayCard);
        tvTodayPts = v.findViewById(R.id.tvTodayPts);
        tvTodayNew = v.findViewById(R.id.tvTodayNew);
        tvExpFoot = v.findViewById(R.id.tvExpFoot);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new TaskAdapter(this::openDetail);
        recycler.setAdapter(adapter);
        swipe.setColorSchemeResources(R.color.accent);
        swipe.setOnRefreshListener(this::load);
        recycler.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy <= 0 || !"expired".equals(filter) || expLoading || expEnd || Demo.enabled) return;
                RecyclerView.LayoutManager lm = recyclerView.getLayoutManager();
                if (!(lm instanceof LinearLayoutManager)) return;
                int last = ((LinearLayoutManager) lm).findLastVisibleItemPosition();
                if (last >= adapter.getItemCount() - 5) loadExpiredMore();
            }
        });
        btnFilter.setOnClickListener(x -> openFilter());
        kindGroup.setOnCheckedStateChangeListener((g, ids) -> {
            int id = ids.isEmpty() ? R.id.chipAll : ids.get(0);
            kind = id == R.id.chipComment ? 1 : id == R.id.chipLike ? 2 : id == R.id.chipShare ? 4 : 0;
            rebuild();
        });
        etSearch.setOnEditorActionListener((tv, actionId, e) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { hideKeyboard(); searchNow(); return true; }
            return false;
        });
        btnClearSearch.setOnClickListener(x -> {
            etSearch.setText("");
            if (etSearch.getText() != null) etSearch.setSelection(0);
            q = "";
            handler.removeCallbacks(searchRunnable);
            load();
        });
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void afterTextChanged(Editable s) {
                btnClearSearch.setVisibility(s.length() == 0 ? View.GONE : View.VISIBLE);
                handler.removeCallbacks(searchRunnable);
                if (s.length() == 0) { searchRunnable.run(); return; }
                handler.postDelayed(searchRunnable, 500);
            }
        });
        getParentFragmentManager().setFragmentResultListener("filter", this, (k, bundle) -> {
            filter = bundle.getString("filter", "live");
            cs = bundle.getString("cs", ""); ce = bundle.getString("ce", "");
            selIds.clear(); selNames.clear();
            try {
                JSONArray ids = new JSONArray(bundle.getString("ids", "[]"));
                JSONArray nms = new JSONArray(bundle.getString("names", "[]"));
                for (int i = 0; i < ids.length(); i++) selIds.add(ids.optString(i));
                for (int i = 0; i < nms.length(); i++) selNames.add(nms.optString(i));
            } catch (Exception ignored) {}
            updateFilterButton();
            load();
        });
        getParentFragmentManager().setFragmentResultListener("tasks_refresh", this, (k, bundle) -> load());
        if (Demo.enabled) { demoLoad(); return; }
        Object cached = Prefs.loadCache(requireContext(), "tasks");
        if (cached instanceof JSONArray) {
            JSONArray a = (JSONArray) cached;
            for (int i = 0; i < a.length(); i++) all.put(a.opt(i));
            todayStats = Prefs.todayPoints(requireContext());
            recomputeNewCounts();
            updateTodayUi();
            if (all.length() > 0) rebuild();
        }
        loadTags();
        load();
    }

    private final Runnable searchRunnable = () -> searchNow();

    private void hideKeyboard() {
        android.view.inputmethod.InputMethodManager im = (android.view.inputmethod.InputMethodManager) requireContext().getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(etSearch.getWindowToken(), 0);
        etSearch.clearFocus();
    }

    private void searchNow() {
        handler.removeCallbacks(searchRunnable);
        String t = etSearch.getText() == null ? "" : etSearch.getText().toString().trim();
        if ((t.isEmpty() && q.isEmpty()) || (!t.isEmpty() && t.equals(q))) return;
        q = t;
        load();
    }

    @Override public void onCreateOptionsMenu(@NonNull Menu menu, @NonNull MenuInflater inf) {
        MenuItem it = menu.add(Menu.NONE, R.id.action_share, Menu.NONE, "一键分享");
        it.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
    }

    @Override public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_share) { oneKey(); return true; }
        return false;
    }

    @Override public void onShown() {
        if (getActivity() != null) getActivity().invalidateOptionsMenu();
        updateFilterButton();
    }

    @Override public void onDestroyView() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroyView();
    }

    private void loadTags() {
        if (Demo.enabled) { tags = Demo.tags(); return; }
        if (tagsLoading) return;
        tagsLoading = true;
        Api.post(requireContext().getApplicationContext(), "wechatShareTaskTags/wapreq/allTags", new JSONObject(), (j, e) -> {
            tagsLoading = false;
            if (j == null || Util.i(j, "code") != 1) return;
            JSONArray d = j.optJSONArray("data");
            tags = d == null ? new JSONArray() : d;
        });
    }

    private void openFilter() {
        if (tags.length() == 0) loadTags();
        FilterSheet.newInstance(filter, cs, ce, new JSONArray(selIds), new JSONArray(selNames), tags).show(getParentFragmentManager(), "filter");
    }

    private void openDetail(JSONObject task) {
        TaskDetailSheet.newInstance(task).show(getParentFragmentManager(), "task");
    }

    private void demoLoad() {
        while (all.length() > 0) all.remove(0);
        JSONArray d = Demo.tasks();
        for (int i = 0; i < d.length(); i++) all.put(d.opt(i));
        todayStats = Demo.mp();
        try {
            todayStats = new JSONObject(todayStats.toString());
            todayStats.put("total", 126).put("share", 12).put("comment", 18).put("like", 24);
        } catch (Exception ignored) {}
        recomputeNewCounts();
        updateTodayUi();
        rebuild();
    }

    private void load() {
        if (Demo.enabled) { demoLoad(); swipe.setRefreshing(false); return; }
        if (busy) return;
        if ("expired".equals(filter)) { loadExpired(); return; }
        busy = true;
        if (tvExpFoot != null) tvExpFoot.setVisibility(View.GONE);
        final String sk = Prefs.sessKey(requireContext());
        final String fl = filter.isEmpty() ? "live" : filter;
        Api.fetchAllTasks(requireContext().getApplicationContext(), q, fl, cs, ce, (arr, err) -> {
            if (getView() == null) { busy = false; return; }
            if (!sk.equals(Prefs.sessKey(requireContext()))) { busy = false; return; }
            busy = false;
            lastErr = err && arr.length() == 0;
            swipe.setRefreshing(false);
            while (all.length() > 0) all.remove(0);
            for (int i = 0; i < arr.length(); i++) all.put(arr.opt(i));
            if (all.length() > 0) {
                if ("live".equals(fl)) Prefs.archiveMerge(requireContext(), all);
                Prefs.saveCache(requireContext(), "tasks", all);
                if ("live".equals(fl)) {
                    App.scheduleReminders(requireContext(), all);
                    askNotifyPermission();
                    maybeNotifyNew(arr);
                    recomputeNewCounts();
                }
                refreshToday();
            }
            rebuild();
        });
    }

    /** 发现新头条时发本地提醒（需开启新头条提醒与系统通知权限）。 */
    private void maybeNotifyNew(JSONArray arr) {
        if (!"live".equals(filter) || !q.isEmpty()) return;
        Set<String> old = new HashSet<>();
        JSONArray prev = Prefs.lastTaskIds(requireContext());
        for (int i = 0; i < prev.length(); i++) old.add(prev.optString(i));
        JSONArray now = new JSONArray();
        int added = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject it = arr.optJSONObject(i);
            if (it == null) continue;
            String id = Util.s(it, "id");
            if (id.isEmpty()) continue;
            now.put(id);
            if (!old.isEmpty() && !old.contains(id)) added++;
        }
        if (!old.isEmpty() && added > 0 && Prefs.remindNewOn(requireContext()) && notificationsEnabled())
            App.notifyNewTasks(requireContext(), added);
        Prefs.saveLastTaskIds(requireContext(), now);
    }

    private void refreshToday() {
        todayStats = Prefs.todayPoints(requireContext());
        updateTodayUi();
        final String sk = Prefs.sessKey(requireContext());
        Api.fetchTodayPoints(requireContext().getApplicationContext(), (stats, ok) -> {
            if (getView() == null || !sk.equals(Prefs.sessKey(requireContext()))) return;
            if (ok && stats != null) {
                Prefs.saveTodayPoints(requireContext(), stats);
                todayStats = stats;
            }
            updateTodayUi();
        });
    }

    private void recomputeNewCounts() {
        if (!"live".equals(filter) || !q.isEmpty()) return;
        String today = Util.fmtDate(new java.util.Date());
        int sh = 0, cm = 0, lk = 0;
        for (int i = 0; i < all.length(); i++) {
            JSONObject it = all.optJSONObject(i);
            if (it == null) continue;
            String rt = Util.s(it, "releaseTime");
            if (rt.length() < 10) rt = Util.s(it, "createTime");
            if (rt.length() < 10 || !today.equals(rt.substring(0, 10))) continue;
            int t = Util.i(it, "isType");
            if ((t & 4) != 0) sh++;
            if ((t & 1) != 0 || (t & 8) != 0) cm++;
            if ((t & 2) != 0 || (t & 16) != 0) lk++;
        }
        newShare = sh; newComment = cm; newLike = lk;
    }

    private void updateTodayUi() {
        if (todayCard == null) return;
        if ("expired".equals(filter)) { todayCard.setVisibility(View.GONE); return; }
        todayCard.setVisibility(View.VISIBLE);
        tvTodayPts.setTextColor(Ui.color(requireContext(), R.color.accent));
        if (todayStats == null) {
            tvTodayPts.setText("今日积分  暂无数据");
        } else {
            int total = Util.i(todayStats, "total"), sh = Util.i(todayStats, "share"), cm = Util.i(todayStats, "comment"), lk = Util.i(todayStats, "like");
            StringBuilder sb = new StringBuilder("今日积分  +").append(total).append(" 分");
            if (sh > 0) sb.append("  ·  分享 ").append(sh).append(" 分");
            if (cm > 0) sb.append("  ·  评论 ").append(cm).append(" 分");
            if (lk > 0) sb.append("  ·  点赞 ").append(lk).append(" 分");
            tvTodayPts.setText(sb.toString());
        }
        tvTodayNew.setText("今日发布头条  分享 " + newShare + " · 评论 " + newComment + " · 点赞 " + newLike);
    }

    /** 已过期：本地归档 + 积分流水反查；滚动触底继续翻积分流水。 */
    private void loadExpired() {
        if (expLoading) return;
        expLoading = true;
        expEnd = false;
        expPage = 0;
        lastErr = false;
        swipe.setRefreshing(true);
        while (all.length() > 0) all.remove(0);
        expArchived = Prefs.archiveAll(requireContext());
        expArchiveIds = new HashSet<>();
        for (int i = 0; i < expArchived.length(); i++) {
            JSONObject o = expArchived.optJSONObject(i);
            if (o != null) expArchiveIds.add(Util.s(o, "id"));
        }
        expSynth = new LinkedHashMap<>();
        expActive = new HashSet<>();
        if (all.length() == 0 && tvEmpty != null) { tvEmpty.setVisibility(View.VISIBLE); tvEmpty.setText("正在翻历史头条…"); }
        rebuild();
        updateExpFoot();
        final String sk = Prefs.sessKey(requireContext());
        Api.fetchAllTasks(requireContext().getApplicationContext(), null, "live", null, null, (arr, err) -> {
            if (getView() == null || !sk.equals(Prefs.sessKey(requireContext()))) {
                expLoading = false; swipe.setRefreshing(false); return;
            }
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) expActive.add(Util.s(o, "id"));
            }
            fetchExpiredPage(1);
        });
    }

    private void loadExpiredMore() {
        if (expLoading || expEnd) return;
        expLoading = true;
        updateExpFoot();
        fetchExpiredPage(expPage + 1);
    }

    private void fetchExpiredPage(int page) {
        final String sk = Prefs.sessKey(requireContext());
        JSONObject b = new JSONObject();
        try { b.put("pageNo", page).put("pageSize", 200); } catch (Exception ignored) {}
        Api.post(requireContext().getApplicationContext(), "integralController/wapreq/myIntegralRecords", b, (j, e) -> {
            if (getView() == null || !sk.equals(Prefs.sessKey(requireContext()))) {
                expLoading = false; swipe.setRefreshing(false); return;
            }
            boolean ok = j != null && Util.i(j, "code") == 1;
            if (ok) {
                JSONObject d = Util.obj(j, "data");
                JSONArray recs = Util.arr(d, "list");
                int total = Util.i(d, "total");
                for (int i = 0; i < recs.length(); i++) absorbRecord(recs.optJSONObject(i), expSynth, expArchiveIds, expActive);
                expPage = page;
                expEnd = recs.length() < 200 || recs.length() == 0 || (total > 0 && page * 200 >= total) || page >= 30;
            } else {
                if (page <= 1) expEnd = true;
            }
            expLoading = false;
            swipe.setRefreshing(false);
            finishExpired(ok || page <= 1);
        });
    }

    private void absorbRecord(JSONObject r, Map<String, JSONObject> synth, Set<String> archiveIds, Set<String> active) {
        if (r == null) return;
        String tid = Util.s(r, "wechatShareTaskId");
        if (tid.isEmpty() || archiveIds.contains(tid) || active.contains(tid)) return;
        try {
            JSONObject t = synth.get(tid);
            if (t == null) {
                t = new JSONObject();
                t.put("id", tid).put("nbSynth", 1).put("isExpire", 1).put("isType", 0);
                synth.put(tid, t);
            }
            if (Util.s(t, "title").isEmpty()) { String title = Util.s(r, "title"); if (!title.isEmpty()) t.put("title", title); }
            JSONArray ex = r.optJSONArray("extraInfo");
            if (ex != null && ex.length() > 0) {
                String media = ex.optString(0, "").replace("媒体平台：", "");
                if (!media.isEmpty()) { t.put("nbMedia", media); t.put("columnName", media); }
            }
            String ct = Util.s(r, "createTime");
            if (!ct.isEmpty()) {
                String lt = Util.s(t, "nbLastTime");
                if (lt.isEmpty() || ct.compareTo(lt) > 0) t.put("nbLastTime", ct);
                String c0 = Util.s(t, "createTime");
                if (c0.isEmpty() || ct.compareTo(c0) > 0) t.put("createTime", ct).put("releaseTime", ct);
            }
            t.put("nbPoints", Util.i(t, "nbPoints") + Util.i(r, "integral"));
            int it2 = Util.i(r, "integralType"), src = Util.i(r, "integralSourceType");
            int bits = Util.i(t, "isType");
            String typeKey = null;
            if (it2 == 1 || it2 == 16 || it2 == 17) { bits |= 4; typeKey = "shareStatus"; }
            else if (it2 == 4) { bits |= 1; typeKey = "commentStatus"; }
            else if (it2 == 9) { bits |= 8; typeKey = "cincStatus"; }
            else if (it2 == 5) { bits |= 2; typeKey = "likeStatus"; }
            else if (it2 == 21) { bits |= 16; typeKey = "lincStatus"; }
            if (it2 == 1 && !(src == 560 || src == 561 || src == 565)) typeKey = null;
            if (bits != 0) t.put("isType", bits);
            if (typeKey != null) t.put(typeKey, 1);
        } catch (Exception ignored) {}
    }

    private void finishExpired(boolean ok) {
        List<JSONObject> merged = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < expArchived.length(); i++) {
            JSONObject a = expArchived.optJSONObject(i);
            if (a == null) continue;
            String id = Util.s(a, "id");
            if (id.isEmpty() || seen.contains(id)) continue;
            seen.add(id); merged.add(a);
        }
        for (JSONObject s : expSynth.values()) {
            String id = Util.s(s, "id");
            if (id.isEmpty() || seen.contains(id)) continue;
            seen.add(id); merged.add(s);
        }
        merged.sort((a, b) -> {
            String ta = Util.s(a, "createTime"), tb = Util.s(b, "createTime");
            if (ta.isEmpty()) ta = Util.s(a, "nbLastTime");
            if (tb.isEmpty()) tb = Util.s(b, "nbLastTime");
            return tb.compareTo(ta);
        });
        while (all.length() > 0) all.remove(0);
        for (int i = 0; i < merged.size() && i < 3000; i++) all.put(merged.get(i));
        if (!ok) lastErr = true;
        rebuild();
        updateExpFoot();
    }

    private void updateExpFoot() {
        if (tvExpFoot == null) return;
        if (!"expired".equals(filter)) { tvExpFoot.setVisibility(View.GONE); return; }
        tvExpFoot.setVisibility(View.VISIBLE);
        if (expLoading) tvExpFoot.setText("正在加载…");
        else if (lastErr) tvExpFoot.setText("加载失败，继续上滑重试");
        else if (expEnd) tvExpFoot.setText("共 " + all.length() + " 条历史头条 · 没有更多了");
        else tvExpFoot.setText("继续上滑加载更多");
    }

    private void rebuild() {
        while (rows.length() > 0) rows.remove(0);
        for (int i = 0; i < all.length(); i++) {
            JSONObject it = all.optJSONObject(i);
            if (it == null || !matchKind(it) || !tagMatch(it)) continue;
            rows.put(it);
        }
        List<JSONObject> list = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) { JSONObject o = rows.optJSONObject(i); if (o != null) list.add(o); }
        adapter.submit(list);
        updateTodayUi();
        updateExpFoot();
        if (rows.length() > 0) tvEmpty.setVisibility(View.GONE);
        else {
            tvEmpty.setVisibility(View.VISIBLE);
            if ("expired".equals(filter)) tvEmpty.setText(expLoading ? "正在翻历史头条…" : (!expEnd ? "继续上滑加载更多" : (lastErr ? "加载失败\n下拉重试" : "还没有历史头条\n打开过的头条会自动归档到这里")));
            else tvEmpty.setText(lastErr ? "加载失败\n下拉重试" : (all.length() > 0 ? "没有记录\n换个筛选条件试试" : "没有记录"));
        }
        int due = Util.dueSoonCount(all);
        if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).updateDueBadge(due);
    }

    private boolean matchKind(JSONObject it) {
        int t = Util.i(it, "isType");
        if (kind == 0) return true;
        if (kind == 1) return (t & 1) != 0 || (t & 8) != 0;
        if (kind == 2) return (t & 2) != 0 || (t & 16) != 0;
        return (t & 4) != 0;
    }

    private boolean tagMatch(JSONObject it) {
        if (selIds.isEmpty() && selNames.isEmpty()) return true;
        String raw = rawField(it, "tagIds"), nm = rawField(it, "tagNames");
        for (String x : selIds) if (!x.isEmpty() && raw.contains(x)) return true;
        for (String x : selNames) if (!x.isEmpty() && nm.contains(x)) return true;
        return false;
    }

    private static String rawField(JSONObject it, String k) {
        Object v = it.opt(k);
        if (v instanceof JSONArray) {
            JSONArray a = (JSONArray) v;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < a.length(); i++) { if (i > 0) sb.append(','); sb.append(a.optString(i)); }
            return sb.toString();
        }
        return v == null || v == JSONObject.NULL ? "" : String.valueOf(v);
    }

    private void updateFilterButton() {
        if (btnFilter == null) return;
        String t;
        switch (filter) {
            case "expired": t = "已过期"; break;
            case "today": t = "今天"; break;
            case "3": t = "近3天"; break;
            case "7": t = "近7天"; break;
            case "30": t = "近30天"; break;
            case "custom":
                t = (cs.length() >= 5 && ce.length() >= 5) ? cs.substring(5) + " ~ " + ce.substring(5) : "自定义"; break;
            default: t = "进行中";
        }
        if (!selIds.isEmpty()) t += " · 标签" + selIds.size();
        btnFilter.setText(t);
    }

    /** 一键分享（2.9.73）：先全量检测每篇已得渠道，再只补缺失渠道。 */
    private void oneKey() {
        if (sharing) return;
        if (Demo.enabled) { Ui.toast(requireContext(), "演示模式：所有头条都已拿满分享分"); return; }
        final List<JSONObject> pool = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject it = rows.optJSONObject(i);
            if (it != null && !Util.s(it, "id").isEmpty()) pool.add(it);
        }
        if (pool.isEmpty()) { Ui.toast(requireContext(), "没有可分享的头条"); return; }
        sharing = true; stopShare = false; shareOk = 0; sharePartial = 0;
        if (getActivity() != null) getActivity().invalidateOptionsMenu();
        final Ui.Loading[] ld = new Ui.Loading[1];
        ld[0] = new Ui.Loading(requireActivity(), "正在静默检测每篇得分状态…", () -> {
            if (stopShare) return;
            stopShare = true;
            finishOneKeyShare(true);
        });
        currentShareLoading = ld[0];
        ld[0].show();
        Api.fetchShareStateMap(requireContext().getApplicationContext(), map -> {
            if (stopShare || getView() == null) return;
            List<JSONObject> need = new ArrayList<>();
            List<Set<Integer>> known = new ArrayList<>();
            for (JSONObject it : pool) {
                Set<Integer> have = map.get(Util.s(it, "id"));
                if (have == null) have = new HashSet<>();
                if (Api.shareFull(have)) continue;
                need.add(it); known.add(have);
            }
            if (need.isEmpty()) {
                stopShare = true;
                if (currentShareLoading != null) currentShareLoading.dismiss();
                sharing = false;
                if (getActivity() != null) getActivity().invalidateOptionsMenu();
                Ui.toast(requireContext(), "所有头条都已拿满 3 分");
                return;
            }
            final int total = need.size();
            final int[] idx = {0};
            final Runnable[] step = new Runnable[1];
            step[0] = () -> {
                if (stopShare || currentShareLoading == null) return;
                if (idx[0] >= total) { stopShare = true; finishOneKeyShare(false); return; }
                currentShareLoading.setText("正在补分 " + (idx[0] + 1) + "/" + total);
                JSONObject it = need.get(idx[0]);
                Set<Integer> have = known.get(idx[0]);
                idx[0]++;
                Api.scoreShareWithHave(requireContext().getApplicationContext(), Util.s(it, "id"), have, full -> {
                    if (full) shareOk++; else sharePartial++;
                    handler.postDelayed(() -> { if (!stopShare) step[0].run(); }, 600);
                });
            };
            step[0].run();
        });
    }

    private void finishOneKeyShare(boolean cancelled) {
        sharing = false;
        if (currentShareLoading != null) { currentShareLoading.dismiss(); currentShareLoading = null; }
        if (getActivity() != null) getActivity().invalidateOptionsMenu();
        if (getContext() == null) return;
        String tail = sharePartial > 0 ? "，" + sharePartial + " 篇没打满（可再点一次补）" : "";
        Ui.toast(requireContext(), (cancelled ? "已取消，补满 " : "已补满 ") + shareOk + " 篇" + tail);
        load();
    }
}
