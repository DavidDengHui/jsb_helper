package com.ddh.jsbHelper;

import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 头条卡片适配器：封面、标题、类型状态标签、出处与日期。 */
public class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.VH> {
    public interface OnClick { void onClick(JSONObject task); }
    private final List<JSONObject> data = new ArrayList<>();
    private final OnClick click;

    public TaskAdapter(OnClick click) { this.click = click; }

    public void submit(List<JSONObject> list) {
        data.clear();
        if (list != null) data.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_task, parent, false));
    }

    @Override public void onBindViewHolder(@NonNull VH h, int pos) {
        JSONObject it = data.get(pos);
        boolean done = Util.allDone(it);
        h.title.setText(Util.taskTitle(it));
        h.title.setTextColor(Ui.color(h.itemView.getContext(), done ? R.color.label3 : R.color.label));
        h.chipRow.removeAllViews();
        boolean expired = Util.expired(it) || Util.i(it, "isExpire") == 1;
        if (expired) {
            TextView et = Ui.tag(h.itemView.getContext(), "已过期", R.drawable.bg_tag_red, R.color.red);
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-2, -2);
            elp.rightMargin = Ui.dp(h.itemView.getContext(), 5);
            h.chipRow.addView(et, elp);
        }
        for (int bit : Util.typeBits(Util.i(it, "isType"))) {
            boolean ok = Util.doneForType(it, bit);
            TextView t = Ui.tag(h.itemView.getContext(), Util.typeName(bit), ok ? R.drawable.bg_tag_green : R.drawable.bg_tag_blue, ok ? R.color.green : R.color.accent);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = Ui.dp(h.itemView.getContext(), 5);
            h.chipRow.addView(t, lp);
        }
        String place = Util.taskPlaceName(it);
        if (!place.isEmpty()) {
            TextView t = Ui.tag(h.itemView.getContext(), place, R.drawable.bg_tag_purple, R.color.purple);
            t.setMaxWidth(Ui.dp(h.itemView.getContext(), 96));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = Ui.dp(h.itemView.getContext(), 5);
            h.chipRow.addView(t, lp);
        }
        String day = Util.day10(Util.s(it, "createTime"));
        if (day.isEmpty()) day = Util.day10(Util.s(it, "nbLastTime"));
        h.date.setText(day + (Util.i(it, "nbPoints") != 0 ? " · 历史积分 " + Util.i(it, "nbPoints") : ""));
        String cover = Util.s(it, "coverImg");
        if (cover.isEmpty()) cover = Util.s(it, "coverImage");
        if (!cover.isEmpty()) ImageLoader.load(cover, h.thumb, Ui.dp(h.itemView.getContext(), 56), Ui.dp(h.itemView.getContext(), 56));
        else {
            h.thumb.setImageDrawable(null);
            if (Util.i(it, "nbSynth") == 1) {
                JSONObject b = new JSONObject();
                try { b.put("wechat_share_task_id", Util.s(it, "id")).put("user_id", Util.s(Prefs.user(h.itemView.getContext()), "userId")); } catch (Exception ignored) {}
                Api.post(h.itemView.getContext().getApplicationContext(), "wechatShareTask/getShareInfo", b, (j, e) -> {
                    String cov = Util.s(Util.obj(j, "data"), "coverImg");
                    if (cov.isEmpty()) cov = Util.s(Util.obj(j, "data"), "coverImage");
                    if (!cov.isEmpty()) {
                        try { it.put("coverImg", cov); } catch (Exception ignored) {}
                        ImageLoader.load(cov, h.thumb, Ui.dp(h.itemView.getContext(), 56), Ui.dp(h.itemView.getContext(), 56));
                    }
                });
            }
        }
        h.itemView.setOnClickListener(v -> { if (click != null) click.onClick(it); });
    }

    @Override public int getItemCount() { return data.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView thumb;
        final TextView title, date;
        final LinearLayout chipRow;
        VH(@NonNull View v) {
            super(v);
            thumb = v.findViewById(R.id.ivThumb);
            title = v.findViewById(R.id.tvTitle);
            date = v.findViewById(R.id.tvDate);
            chipRow = v.findViewById(R.id.chipRow);
        }
    }
}
