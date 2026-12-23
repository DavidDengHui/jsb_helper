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

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 头条详情浮窗：状态、上传截图、完成分享、阅读原文、单条头条数据。 */
public class TaskDetailSheet extends BottomSheetDialogFragment {
    private JSONObject task;
    private boolean shareBusy = false;
    private String shareUrl = "";
    private Set<Integer> shareHave = new HashSet<>();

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
        resultFm = getParentFragmentManager();
        TextView tvTitle = v.findViewById(R.id.tvTitle), tvMeta = v.findViewById(R.id.tvMeta);
        LinearLayout typeRows = v.findViewById(R.id.typeRows), btnBox = v.findViewById(R.id.btnBox);
        tvTitle.setText(Util.taskTitle(task));
        boolean all = Util.allDone(task);
        String src = Util.sourceName(Util.i(task, "urlType"));
        boolean exp = Util.expired(task) || Util.i(task, "isExpire") == 1;
        tvMeta.setText((all ? "已完成" : "待完成") + " · " + Util.day10(Util.s(task, "createTime")) + " · " + (src.isEmpty() ? "未知来源" : src) + (exp ? " · 已过期" : ""));
        tvMeta.setTextColor(Ui.color(requireContext(), exp ? R.color.orange : (all ? R.color.green : R.color.orange)));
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
        if (shareBusy) return;
        final android.app.Activity act = getActivity();
        if (act == null) return;
        final String sid = Util.s(task, "id");
        if (sid.isEmpty()) { Ui.toast(act, "没有可分享的头条"); return; }
        resultFm = getParentFragmentManager();
        if (Demo.enabled) {
            shareUrl = "https://mznb.app3w.cn/";
            shareHave = new HashSet<>();
            shareHave.add(560);
            showShareDialog(act);
            return;
        }
        shareBusy = true;
        final Ui.Loading ld = new Ui.Loading(act, "正在检查已获得的分享分…", null);
        ld.show();
        Api.shareFetchState(act.getApplicationContext(), sid, (url, have) -> {
            ld.dismiss();
            shareBusy = false;
            if (act.isFinishing() || getView() == null) return;
            if (url == null || url.isEmpty() || have == null) { Ui.toast(act, "查询分享分失败，稍后再试"); return; }
            shareUrl = url;
            shareHave = new HashSet<>(have);
            showShareDialog(act);
        });
    }

    /** 中央面板：三个渠道（已得分的禁用不亮）+ 全部完成；只在缺失渠道补分。 */
    private void showShareDialog(android.app.Activity act) {
        if (act == null || act.isFinishing()) return;
        Set<Integer> have = shareHave == null ? new HashSet<>() : shareHave;
        List<Integer> miss = Api.shareMissing(have);
        int got = 3 - miss.size();
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(act, 20);
        box.setPadding(p, Ui.dp(act, 4), p, Ui.dp(act, 8));
        TextView msg = Ui.text(act, miss.isEmpty() ? "分享分已满 3/3，不用再补" : "已得 " + got + "/3，还差：" + Api.shareMissingText(have), 14, R.color.label2, false);
        msg.setPadding(0, 0, 0, Ui.dp(act, 8));
        box.addView(msg);
        int[] types = {560, 561, 565};
        final androidx.appcompat.app.AlertDialog[] dlg = new androidx.appcompat.app.AlertDialog[1];
        for (int t : types) {
            boolean ok = have.contains(t);
            String title = Api.shareChannelName(t) + (ok ? " · 已得 1 分" : " · +1 分");
            MaterialButton b = Ui.button(act, title, ok ? 1 : 2, v -> {
                if (dlg[0] != null) dlg[0].dismiss();
                shareSingle(act, t);
            });
            b.setEnabled(!ok);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(act, 46));
            lp.topMargin = Ui.dp(act, 8);
            box.addView(b, lp);
        }
        MaterialButton all = Ui.button(act, miss.isEmpty() ? "全部完成（已满）" : "全部完成（补 " + miss.size() + " 个）", miss.isEmpty() ? 1 : 0, v -> {
            if (dlg[0] != null) dlg[0].dismiss();
            shareAllMissing(act);
        });
        all.setEnabled(!miss.isEmpty());
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, Ui.dp(act, 48));
        alp.topMargin = Ui.dp(act, 14);
        box.addView(all, alp);
        MaterialButton close = Ui.button(act, "关闭", 1, v -> { if (dlg[0] != null) dlg[0].dismiss(); });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, Ui.dp(act, 44));
        clp.topMargin = Ui.dp(act, 8);
        box.addView(close, clp);
        dlg[0] = new com.google.android.material.dialog.MaterialAlertDialogBuilder(act)
                .setTitle("完成分享").setView(box).create();
        dlg[0].show();
    }

    private void shareSingle(android.app.Activity act, int type) {
        if (shareBusy) return;
        final String sid = Util.s(task, "id");
        if (sid.isEmpty() || shareUrl == null || shareUrl.isEmpty()) { Ui.toast(act, "分享链接还没取到，重新点一次完成分享"); return; }
        shareBusy = true;
        final Ui.Loading ld = new Ui.Loading(act, "正在发送" + Api.shareChannelName(type) + "分享加分…", null);
        ld.show();
        Api.shareHitChannel(act.getApplicationContext(), sid, shareUrl, type, () -> new Handler(Looper.getMainLooper()).postDelayed(() ->
                Api.shareTypesFor(act.getApplicationContext(), sid, after -> {
                    ld.dismiss();
                    shareBusy = false;
                    if (act.isFinishing() || getView() == null) return;
                    shareHave = new HashSet<>(after);
                    List<Integer> miss = Api.shareMissing(shareHave);
                    if (shareHave.contains(type)) {
                        if (miss.isEmpty()) Ui.toast(act, "分享分已补满 3/3");
                        else Ui.toast(act, Api.shareChannelName(type) + "分享分 +1（已得 " + (3 - miss.size()) + "/3）");
                        notifyChange();
                    } else Ui.toast(act, Api.shareChannelName(type) + "没记上，可能还在冷却期，稍后再点一次");
                    showShareDialog(act);
                }), 1500));
    }

    private void shareAllMissing(android.app.Activity act) {
        if (shareBusy) return;
        final String sid = Util.s(task, "id");
        if (sid.isEmpty() || shareUrl == null || shareUrl.isEmpty()) { Ui.toast(act, "分享链接还没取到，重新点一次完成分享"); return; }
        Set<Integer> have = shareHave == null ? new HashSet<>() : shareHave;
        final int before = 3 - Api.shareMissing(have).size();
        if (before >= 3) { showShareDialog(act); return; }
        shareBusy = true;
        final Ui.Loading ld = new Ui.Loading(act, "正在补齐" + Api.shareMissingText(have) + "…", null);
        ld.show();
        Api.sharePushMissing(act.getApplicationContext(), sid, shareUrl, have, after -> {
            ld.dismiss();
            shareBusy = false;
            if (act.isFinishing() || getView() == null) return;
            shareHave = new HashSet<>(after);
            List<Integer> miss = Api.shareMissing(shareHave);
            int got = 3 - miss.size();
            if (miss.isEmpty()) Ui.toast(act, "分享分已补满 3/3");
            else if (got > before) Ui.toast(act, "已补到 " + got + "/3，还差" + Api.shareMissingText(shareHave));
            else Ui.toast(act, "这次没补上，还差" + Api.shareMissingText(shareHave) + "，可能还在冷却期，稍后再试");
            notifyChange();
            showShareDialog(act);
        });
    }
}
