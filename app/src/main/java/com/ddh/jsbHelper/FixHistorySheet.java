package com.ddh.jsbHelper;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 历史补录：仅列出有截图要求且仍有未完成类型的进行中头条。 */
public class FixHistorySheet extends BottomSheetDialogFragment {
    private final List<JSONObject> rows = new ArrayList<>();
    private RowAdapter adapter;
    private TextView empty;
    private ProgressBar progress;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup parent, @Nullable Bundle b) {
        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.color(requireContext(), R.color.cell));
        int p = Ui.dp(requireContext(), 20);
        root.setPadding(p, Ui.dp(requireContext(), 8), p, p);
        LinearLayout head = new LinearLayout(requireContext());
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(requireContext(), "历史补录", 18, R.color.label, true);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        MaterialButton close = Ui.button(requireContext(), "关闭", 1, v -> dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, Ui.dp(requireContext(), 40));
        head.addView(close, clp);
        root.addView(head);
        progress = new ProgressBar(requireContext());
        root.addView(progress, new LinearLayout.LayoutParams(-2, -2));
        RecyclerView rv = new RecyclerView(requireContext());
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new RowAdapter();
        rv.setAdapter(adapter);
        root.addView(rv, new LinearLayout.LayoutParams(-1, 0, 1));
        empty = Ui.text(requireContext(), "暂无待补录头条", 14, R.color.label3, false);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        root.addView(empty, new LinearLayout.LayoutParams(-1, Ui.dp(requireContext(), 80)));
        return root;
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle b) {
        getParentFragmentManager().setFragmentResultListener("tasks_refresh", this, (k, bundle) -> load());
        load();
    }

    @Override public void onStart() {
        super.onStart();
        if (getDialog() instanceof BottomSheetDialog) {
            View sheet = getDialog().findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) {
                BottomSheetBehavior<View> bh = BottomSheetBehavior.from(sheet);
                sheet.getLayoutParams().height = (int) (requireContext().getResources().getDisplayMetrics().heightPixels * 0.82);
                bh.setState(BottomSheetBehavior.STATE_EXPANDED);
                bh.setSkipCollapsed(true);
            }
        }
    }

    private void load() {
        progress.setVisibility(View.VISIBLE);
        if (Demo.enabled) {
            progress.setVisibility(View.GONE); rows.clear(); JSONArray arr = Demo.tasks();
            for (int i = 0; i < arr.length(); i++) { JSONObject it = arr.optJSONObject(i); if (it == null) continue; if (Util.typeBits(Util.i(it, "isType")).isEmpty() || Util.allDone(it)) continue; rows.add(it); }
            adapter.notifyDataSetChanged(); empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE); return;
        }
        Api.fetchAllTasks(requireContext().getApplicationContext(), null, "live", null, null, (arr, err) -> {
            if (getView() == null) return;
            progress.setVisibility(View.GONE);
            rows.clear();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject it = arr.optJSONObject(i);
                if (it == null) continue;
                if (Util.typeBits(Util.i(it, "isType")).isEmpty()) continue;
                if (Util.allDone(it)) continue;
                rows.add(it);
            }
            adapter.notifyDataSetChanged();
            empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }

    class RowAdapter extends RecyclerView.Adapter<RowAdapter.VH> {
        @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
            com.google.android.material.card.MaterialCardView card = Ui.card(requireContext());
            LinearLayout box = new LinearLayout(requireContext());
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(Ui.dp(requireContext(), 14), Ui.dp(requireContext(), 12), Ui.dp(requireContext(), 14), Ui.dp(requireContext(), 12));
            TextView title = Ui.text(requireContext(), "", 15, R.color.label, false);
            title.setSingleLine(true); title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            TextView sub = Ui.text(requireContext(), "", 12, R.color.label2, false);
            sub.setPadding(0, Ui.dp(requireContext(), 5), 0, 0);
            box.addView(title); box.addView(sub); card.addView(box);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = Ui.dp(requireContext(), 8);
            card.setLayoutParams(lp);
            return new VH(card, title, sub);
        }
        @Override public void onBindViewHolder(@NonNull VH h, int pos) {
            JSONObject it = rows.get(pos);
            h.title.setText(Util.taskTitle(it));
            StringBuilder names = new StringBuilder();
            for (int bit : Util.pendingTypes(it)) { if (names.length() > 0) names.append('/'); names.append(Util.typeName(bit)); }
            boolean exp = Util.expired(it);
            h.sub.setText((exp ? "已过期" : "进行中") + " · 待补 " + names);
            h.sub.setTextColor(Ui.color(requireContext(), exp ? R.color.orange : R.color.label2));
            h.itemView.setOnClickListener(v -> TaskDetailSheet.newInstance(it).show(getParentFragmentManager(), "task"));
        }
        @Override public int getItemCount() { return rows.size(); }
        class VH extends RecyclerView.ViewHolder {
            final TextView title, sub;
            VH(View v, TextView t, TextView s) { super(v); title = t; sub = s; }
        }
    }
}
