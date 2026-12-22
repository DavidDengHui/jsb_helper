package com.ddh.jsbHelper;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;

import org.json.JSONObject;

/** 头条详情浮窗：状态、上传截图、完成分享、阅读原文、单条头条数据。 */
public class TaskDetailSheet extends BottomSheetDialogFragment {
    private JSONObject task;
    private boolean canceled = false;

    public static TaskDetailSheet newInstance(JSONObject task) {
        Bundle b = new Bundle();
        b.putString("task", task == null ? "{}" : task.toString());
        TaskDetailSheet s = new TaskDetailSheet();
        s.setArguments(b);
        return s;
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup parent, @Nullable Bundle b) {
        return inf.inflate(R.layout.sheet_task_detail, parent, false);
    }

    @Override public void onViewCreated(@NonNull View v, @Nullable Bundle b) {
        try { task = new JSONObject(getArguments() == null ? "{}" : getArguments().getString("task", "{}")); }
        catch (Exception e) { task = new JSONObject(); }
        TextView tvTitle = v.findViewById(R.id.tvTitle), tvMeta = v.findViewById(R.id.tvMeta);
        LinearLayout typeRows = v.findViewById(R.id.typeRows), btnBox = v.findViewById(R.id.btnBox);
        tvTitle.setText(Util.taskTitle(task));
        boolean all = Util.allDone(task);
        String src = Util.sourceName(Util.i(task, "urlType"));
        tvMeta.setText((all ? "已完成" : "待完成") + " · " + Util.day10(Util.s(task, "createTime")) + " · " + (src.isEmpty() ? "未知来源" : src));
        tvMeta.setTextColor(Ui.color(requireContext(), all ? R.color.green : R.color.orange));
        java.util.List<Integer> bits = Util.typeBits(Util.i(task, "isType"));
        if (bits.isEmpty()) {
            TextView t = Ui.text(requireContext(), "该头条没有截图要求", 13, R.color.label2, false);
            typeRows.addView(t);
        } else {
            for (int bit : bits) {
                boolean ok = Util.doneForType(task, bit);
                TextView t = Ui.text(requireContext(), Util.typeName(bit) + "  " + (ok ? "已完成" : "待完成"), 14, ok ? R.color.green : R.color.label, false);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.bottomMargin = Ui.dp(requireContext(), 6);
                typeRows.addView(t, lp);
            }
        }
        boolean canUp = (Util.i(task, "isType") & (1 | 2 | 8 | 16)) != 0;
        if (canUp) addBtn(btnBox, "上传截图", 0, this::doUpload);
        addBtn(btnBox, "完成分享", canUp ? 1 : 0, this::doShare);
        addBtn(btnBox, "阅读原文", 1, this::openRead);
        addBtn(btnBox, "头条数据", 1, this::openStats);
        if (!Demo.enabled) Api.post(requireContext().getApplicationContext(), "wechatShareTaskReadLog/doRecord", body("readFrom", 4, "wechatShareTaskId", Util.s(task, "id")), null);
    }

    private void addBtn(LinearLayout box, String title, int kind, Runnable r) {
        MaterialButton b = Ui.button(requireContext(), title, kind, x -> r.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(requireContext(), 50));
        lp.topMargin = Ui.dp(requireContext(), 10);
        box.addView(b, lp);
    }

    private static JSONObject body(String k1, Object v1, String k2, Object v2) {
        JSONObject b = new JSONObject();
        try { b.put(k1, v1).put(k2, v2); } catch (Exception ignored) {}
        return b;
    }

    @Override public void onStart() {
        super.onStart();
        if (getDialog() instanceof BottomSheetDialog) {
            View sheet = getDialog().findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) {
                BottomSheetBehavior<View> bh = BottomSheetBehavior.from(sheet);
                bh.setState(BottomSheetBehavior.STATE_EXPANDED);
                bh.setSkipCollapsed(true);
            }
        }
    }

    private androidx.fragment.app.FragmentManager resultFm;
    private void notifyChange() {
        if (resultFm != null) resultFm.setFragmentResult("tasks_refresh", new Bundle());
    }

    private void doUpload() {
        Intent i = new Intent(requireContext(), UploadActivity.class);
        i.putExtra("task", task.toString());
        dismiss();
        startActivity(i);
    }

    private void openRead() {
        String u = Util.s(task, "wechatArticleUrl");
        if (u.isEmpty()) { Ui.toast(requireContext(), "没有原文链接"); return; }
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); }
        catch (Exception e) { Ui.toast(requireContext(), "无法打开链接"); }
    }

    private void openStats() {
        Intent i = new Intent(requireContext(), FormActivity.class);
        i.putExtra("kind", "task_stats");
        i.putExtra("taskId", Util.s(task, "id"));
        i.putExtra("title", "头条数据");
        i.putExtra("taskTitle", Util.taskTitle(task));
        dismiss();
        startActivity(i);
    }

    private void doShare() {
        final android.app.Activity act = getActivity();
        if (act == null) return;
        String sid = Util.s(task, "id");
        resultFm = getParentFragmentManager();
        dismiss();
        if (Demo.enabled) { Ui.toast(act, "已完成分享"); notifyChange(); return; }
        canceled = false;
        final Ui.Loading[] ld = new Ui.Loading[1];
        ld[0] = new Ui.Loading(act, "正在分享…", () -> {
            if (canceled) return;
            canceled = true;
            if (ld[0] != null) ld[0].dismiss();
            if (act.isFinishing()) return;
            Ui.toast(act, "已取消分享");
            notifyChange();
        });
        ld[0].show();
        Handler h = new Handler(Looper.getMainLooper());
        h.postDelayed(() -> { if (ld[0] != null) ld[0].dismiss(); }, 20000);
        Api.scoreShare(act.getApplicationContext(), sid, () -> {
            if (canceled) return;
            if (ld[0] != null) ld[0].dismiss();
            canceled = true;
            if (act.isFinishing()) return;
            Ui.toast(act, "已完成分享");
            notifyChange();
        });
    }
}
