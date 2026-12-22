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
import java.util.List;
import java.util.Set;

/** 头条页：缓存首屏、搜索、类型/筛选/标签、下拉刷新、一键分享。 */
public class TasksFragment extends Fragment implements MainActivity.Refreshable {
    private final JSONArray all = new JSONArray();
    private final JSONArray rows = new JSONArray();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private RecyclerView recycler;
    private TaskAdapter adapter;
    private SwipeRefreshLayout swipe;
    private TextView tvEmpty;
    private TextInputEditText etSearch;
    private MaterialButton btnFilter;
    private ChipGroup kindGroup;
    private String filter = "live", cs = "", ce = "", q = "";
    private final Set<String> selIds = new HashSet<>(), selNames = new HashSet<>();
    private JSONArray tags = new JSONArray();
    private boolean busy = false, lastErr = false, tagsLoading = false;
    private int kind = 0;
    private boolean sharing = false, stopShare = false, askedNotif = false;
    private androidx.activity.result.ActivityResultLauncher<String> notifLauncher;
    private int shareOk = 0, shareTotal = 0;

    @Override public void onCreate(@Nullable Bundle b) {
        super.onCreate(b);
        notifLauncher = registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(), granted -> {});
    }

    private void askNotifyPermission() {
        if (Demo.enabled || askedNotif || android.os.Build.VERSION.SDK_INT < 33) return;
        if (!Prefs.remindOn(requireContext())) return;
        if (androidx.core.content.ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        askedNotif = true;
        notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS);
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
        btnFilter = v.findViewById(R.id.btnFilter);
        kindGroup = v.findViewById(R.id.kindGroup);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new TaskAdapter(task -> openDetail(task));
        recycler.setAdapter(adapter);
        swipe.setColorSchemeResources(R.color.accent);
        swipe.setOnRefreshListener(this::load);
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
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void afterTextChanged(Editable s) {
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

    private void demoLoad() {
        all.length();
        while (all.length() > 0) all.remove(0);
        JSONArray d = Demo.tasks();
        for (int i = 0; i < d.length(); i++) all.put(d.opt(i));
        rebuild();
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
        FilterSheet s = FilterSheet.newInstance(filter, cs, ce, new JSONArray(selIds), new JSONArray(selNames), tags);
        s.show(getParentFragmentManager(), "filter");
    }

    private void openDetail(JSONObject task) {
        TaskDetailSheet.newInstance(task).show(getParentFragmentManager(), "task");
    }

    private void load() {
        if (Demo.enabled) { demoLoad(); swipe.setRefreshing(false); return; }
        if (busy) return;
        busy = true;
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
            rebuild();
            if (all.length() > 0) {
                Prefs.saveCache(requireContext(), "tasks", all);
                App.scheduleReminders(requireContext(), all);
                askNotifyPermission();
            }
        });
    }

    private void rebuild() {
        rows.length();
        while (rows.length() > 0) rows.remove(0);
        for (int i = 0; i < all.length(); i++) {
            JSONObject it = all.optJSONObject(i);
            if (it == null || !matchKind(it) || !tagMatch(it)) continue;
            rows.put(it);
        }
        List<JSONObject> list = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) { JSONObject o = rows.optJSONObject(i); if (o != null) list.add(o); }
        adapter.submit(list);
        if (rows.length() > 0) tvEmpty.setVisibility(View.GONE);
        else {
            tvEmpty.setVisibility(View.VISIBLE);
            tvEmpty.setText(lastErr ? "加载失败\n下拉重试" : (all.length() > 0 ? "没有记录\n换个筛选条件试试" : "没有记录"));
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

    private void oneKey() {
        if (sharing) return;
        List<JSONObject> need = new ArrayList<>();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject it = rows.optJSONObject(i);
            if (it == null) continue;
            if ((Util.i(it, "isType") & 4) == 0) continue;
            if (Util.doneForType(it, 4)) continue;
            if (Util.i(it, "shareStatus") == -1) continue;
            need.add(it);
        }
        if (need.isEmpty()) { Ui.toast(requireContext(), "没有需要分享的头条"); return; }
        sharing = true; stopShare = false; shareOk = 0; shareTotal = need.size();
        final Ui.Loading load = new Ui.Loading(requireActivity(), "分享中 0/" + shareTotal, () -> {
            if (stopShare) return;
            stopShare = true;
            finishShare(true);
        });
        load.show();
        final int[] idx = {0};
        final Runnable[] step = new Runnable[1];
        final Ui.Loading[] holder = {load};
        step[0] = () -> {
            if (stopShare || holder[0] == null) return;
            if (idx[0] >= need.size()) { finishShare(false); return; }
            holder[0].setText("分享中 " + (idx[0] + 1) + "/" + shareTotal);
            JSONObject it = need.get(idx[0]);
            idx[0]++;
            Api.scoreShare(requireContext().getApplicationContext(), Util.s(it, "id"), () -> {
                shareOk++;
                handler.postDelayed(() -> { if (!stopShare) step[0].run(); }, 600);
            });
        };
        currentShareLoading = load;
        step[0].run();
    }

    private Ui.Loading currentShareLoading;

    private void finishShare(boolean cancelled) {
        sharing = false;
        if (currentShareLoading != null) { currentShareLoading.dismiss(); currentShareLoading = null; }
        if (getContext() == null) return;
        Ui.toast(requireContext(), (cancelled ? "已取消，完成 " : "完成 ") + shareOk + " 条");
        load();
    }
}
