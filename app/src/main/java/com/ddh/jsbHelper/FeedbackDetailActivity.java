package com.ddh.jsbHelper;

import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONObject;

/** 反馈详情：展示反馈内容、官方回复/个人补充，处理中可取消反馈。 */
public class FeedbackDetailActivity extends AppCompatActivity {
    private String id = "";
    private LinearLayout content;
    private MaterialButton cancel;
    private int status = -1;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        id = getIntent().getStringExtra("id");
        if (id == null) id = "";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.color(this, R.color.group_bg));
        MaterialToolbar tb = new MaterialToolbar(this);
        tb.setTitle("反馈详情"); tb.setTitleTextColor(Ui.color(this, R.color.label));
        tb.setNavigationIcon(R.drawable.ic_back); tb.setNavigationOnClickListener(v -> finish());
        tb.setBackgroundColor(Ui.color(this, R.color.group_bg));
        root.addView(tb, new LinearLayout.LayoutParams(-1, Ui.dp(this, 56)));
        ScrollView sv = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 24));
        sv.addView(content);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        cancel = Ui.button(this, "取消反馈", 1, v -> doCancel());
        cancel.setTextColor(Ui.color(this, R.color.red));
        cancel.setVisibility(android.view.View.GONE);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 48));
        clp.setMargins(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 16));
        root.addView(cancel, clp);
        setContentView(root);
        load();
    }

    private JSONObject body() { JSONObject b = new JSONObject(); try { b.put("id", id); } catch (Exception ignored) {} return b; }

    private void load() {
        content.removeAllViews();
        Api.post(this, "wxbFeedback/wapreq/feedbackDetail", body(), (j, e) -> {
            if (j == null || Util.i(j, "code") != 1) return;
            JSONObject d = Util.obj(j, "data");
            status = Util.i(d, "status");
            addTitle(Util.s(d, "questionTypeText").isEmpty() ? "反馈" : Util.s(d, "questionTypeText"));
            addCaption(statusText(status) + " · " + Util.s(d, "createTime"));
            addHtml(Util.s(d, "feedback"));
        });
        Api.post(this, "wxbFeedback/wapreq/feedbackReplyList", body(), (j, e) -> {
            if (j == null || Util.i(j, "code") != 1) return;
            JSONArray arr = j.optJSONArray("data");
            if (arr == null || arr.length() == 0) return;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject r = arr.optJSONObject(i); if (r == null) continue;
                boolean official = Util.i(r, "userType") == 1;
                addTitle(official ? "官方回复" : "我的补充");
                addCaption(Util.s(r, "createTime") + " · " + (official ? "官方" : "我"));
                addHtml(Util.s(r, "replyContent"));
            }
        });
    }

    private String statusText(int s) {
        if (s == 0) return "处理中"; if (s == 1) return "已完成"; if (s == 3) return "已取消"; return "状态 " + s;
    }

    private void addTitle(String s) {
        TextView t = Ui.text(this, s, 17, R.color.label, true);
        t.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 2));
        content.addView(t);
    }

    private void addCaption(String s) {
        TextView t = Ui.text(this, s, 12, R.color.label3, false);
        t.setPadding(0, 0, 0, Ui.dp(this, 8));
        content.addView(t);
    }

    private void addHtml(String html) {
        TextView t = Ui.text(this, "", 15, R.color.label, false);
        t.setLineSpacing(0, 1.3f);
        t.setText(Util.fromHtml(html == null ? "" : html));
        t.setPadding(0, 0, 0, Ui.dp(this, 12));
        content.addView(t);
    }

    private void doCancel() {
        Ui.confirm(this, "取消反馈", "取消后将不再处理这条反馈，确定取消吗？", "取消反馈", true, () -> {
            Api.post(this, "wxbFeedback/wapreq/cancelFeedback", body(), (j, e) -> {
                if (j != null && Util.i(j, "code") == 1) { Ui.toast(this, "已取消"); setResult(RESULT_OK); finish(); }
                else Ui.toast(this, j != null && !Util.s(j, "message").isEmpty() ? Util.s(j, "message") : "取消失败");
            });
        });
    }
}
