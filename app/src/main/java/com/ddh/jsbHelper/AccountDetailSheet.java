package com.ddh.jsbHelper;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.Gravity;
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
import com.google.android.material.card.MaterialCardView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 账号详情（iOS 2.9.64）：头像、姓名、工号复制、收录时间、队内排名与积分、删除。 */
public class AccountDetailSheet extends BottomSheetDialogFragment {
    private JSONObject row = new JSONObject();
    private TextView rankVal, scoreVal;

    public static AccountDetailSheet newInstance(JSONObject row) {
        Bundle b = new Bundle();
        b.putString("row", row == null ? "{}" : row.toString());
        AccountDetailSheet s = new AccountDetailSheet();
        s.setArguments(b);
        return s;
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup parent, @Nullable Bundle b) {
        Context c = requireContext();
        try { row = new JSONObject(getArguments() == null ? "{}" : getArguments().getString("row", "{}")); }
        catch (Exception e) { row = new JSONObject(); }
        String name = Util.s(row, "n"), acct = Util.s(row, "u");
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.color(c, R.color.cell));
        int p = Ui.dp(c, 20);
        root.setPadding(p, Ui.dp(c, 2), p, Ui.dp(c, 26));

        TextView av = Ui.text(c, name.isEmpty() ? "?" : name.substring(0, 1), 26, R.color.white, true);
        av.setGravity(Gravity.CENTER);
        av.setBackgroundResource(R.drawable.circle_accent);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(Ui.dp(c, 64), Ui.dp(c, 64));
        alp.gravity = Gravity.CENTER_HORIZONTAL;
        alp.topMargin = Ui.dp(c, 8);
        root.addView(av, alp);
        TextView nm = Ui.text(c, name.isEmpty() ? "未命名" : name, 19, R.color.label, true);
        nm.setGravity(Gravity.CENTER);
        nm.setPadding(0, Ui.dp(c, 10), 0, 0);
        root.addView(nm);
        TextView ac = Ui.text(c, acct, 13, R.color.label3, false);
        ac.setGravity(Gravity.CENTER);
        ac.setPadding(0, Ui.dp(c, 3), 0, Ui.dp(c, 12));
        root.addView(ac);

        root.addView(Ui.section(c, "账号信息"));
        MaterialCardView c1 = Ui.card(c);
        LinearLayout b1 = new LinearLayout(c);
        b1.setOrientation(LinearLayout.VERTICAL);
        b1.addView(Ui.row(c, "姓名", null, name.isEmpty() ? "—" : name, false, null));
        b1.addView(Ui.divider(c));
        b1.addView(Ui.row(c, "工号", "点按复制", acct.isEmpty() ? "—" : acct, false, v -> {
            if (acct.isEmpty()) return;
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("工号", acct));
            Ui.toast(c, "已复制 工号 " + acct);
        }));
        b1.addView(Ui.divider(c));
        long ts = (long) Util.d(row, "t");
        String time = "—";
        if (ts > 0) {
            if (ts < 10000000000L) ts *= 1000;
            time = new SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA).format(new Date(ts));
        }
        b1.addView(Ui.row(c, "收录时间", null, time, false, null));
        c1.addView(b1);
        addCard(root, c1);

        root.addView(Ui.section(c, "队内排行"));
        MaterialCardView c2 = Ui.card(c);
        LinearLayout b2 = new LinearLayout(c);
        b2.setOrientation(LinearLayout.VERTICAL);
        rankVal = Ui.text(c, "读取中…", 15, R.color.label2, false);
        b2.addView(valueRow(c, "队内排名", rankVal));
        b2.addView(Ui.divider(c));
        scoreVal = Ui.text(c, "读取中…", 15, R.color.label2, false);
        b2.addView(valueRow(c, "积分合计", scoreVal));
        c2.addView(b2);
        addCard(root, c2);
        TextView note = Ui.text(c, "排名与积分取自队内积分排行前 50 名，不在榜内显示「未上榜」。", 12, R.color.label3, false);
        note.setPadding(Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 12));
        root.addView(note);

        MaterialButton del = Ui.button(c, "从账号簿删除", 1, v -> confirmDelete());
        del.setTextColor(Ui.color(c, R.color.red));
        root.addView(del, new LinearLayout.LayoutParams(-1, Ui.dp(c, 48)));
        loadRank();
        return root;
    }

    private void addCard(LinearLayout root, View card) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = Ui.dp(requireContext(), 6);
        root.addView(card, lp);
    }

    private LinearLayout valueRow(Context c, String title, TextView value) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(c, 54));
        row.setPadding(Ui.dp(c, 16), Ui.dp(c, 10), Ui.dp(c, 16), Ui.dp(c, 10));
        row.addView(Ui.text(c, title, 16, R.color.label, false), new LinearLayout.LayoutParams(0, -2, 1));
        value.setGravity(Gravity.END);
        row.addView(value);
        return row;
    }

    @Override public void onStart() {
        super.onStart();
        if (getDialog() instanceof BottomSheetDialog) {
            View sheet = getDialog().findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (sheet != null) {
                sheet.getLayoutParams().height = (int) (requireContext().getResources().getDisplayMetrics().heightPixels * 0.82);
                BottomSheetBehavior<View> bh = BottomSheetBehavior.from(sheet);
                bh.setState(BottomSheetBehavior.STATE_EXPANDED);
                bh.setSkipCollapsed(true);
            }
        }
    }

    private void loadRank() {
        if (Demo.enabled) {
            rankVal.setText("第 4 名"); scoreVal.setText("1280 分");
            return;
        }
        final String sk = Prefs.sessKey(requireContext());
        final String uid = Util.s(row, "id"), acct = Util.s(row, "u");
        JSONObject b = new JSONObject();
        try { b.put("pageNo", 1).put("pageSize", 50); } catch (Exception ignored) {}
        Api.post(requireContext().getApplicationContext(), "integralController/wapreq/userIntegralRankListV2", b, (j, e) -> {
            if (getView() == null || !sk.equals(Prefs.sessKey(requireContext()))) return;
            boolean hit = false;
            if (j != null && Util.i(j, "code") == 1) {
                JSONArray list = Util.arr(Util.obj(j, "data"), "list");
                for (int i = 0; i < list.length(); i++) {
                    JSONObject it = list.optJSONObject(i);
                    if (it == null) continue;
                    boolean match = !uid.isEmpty() ? uid.equals(Util.s(it, "userId")) : acct.equals(Util.s(it, "userName"));
                    if (!match) continue;
                    rankVal.setText("第 " + (i + 1) + " 名");
                    String sc = Util.s(it, "integralSum");
                    scoreVal.setText(sc.isEmpty() ? "—" : sc + " 分");
                    hit = true;
                    break;
                }
            }
            if (!hit) { rankVal.setText("未上榜"); scoreVal.setText("—"); }
        });
    }

    private void confirmDelete() {
        String nm = Util.s(row, "n");
        if (nm.isEmpty()) nm = Util.s(row, "u");
        Ui.confirm(requireActivity(), "删除这个账号？", nm + " 将从账号簿移除，之后可以重新收录。", "删除", true, () -> {
            String u = Util.s(row, "u");
            JSONArray all = Prefs.bookLoad(requireContext()), out = new JSONArray();
            for (int i = 0; i < all.length(); i++) {
                JSONObject o = all.optJSONObject(i);
                if (o != null && u.equals(Util.s(o, "u"))) continue;
                out.put(all.opt(i));
            }
            Prefs.bookStore(requireContext(), out);
            getParentFragmentManager().setFragmentResult("book_changed", new Bundle());
            Ui.toast(requireContext(), "已删除");
            dismiss();
        });
    }
}
