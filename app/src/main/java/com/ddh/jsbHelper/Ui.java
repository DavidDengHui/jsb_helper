package com.ddh.jsbHelper;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.CircularProgressIndicator;

/** 原生 Material 3 控件组合工具，不引入任何自绘控件。 */
public final class Ui {
    private Ui() {}

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    public static int color(Context c, int res) { return ContextCompat.getColor(c, res); }

    public static LinearLayout linear(Context c, int orientation) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(orientation);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }

    public static LinearLayout.LayoutParams lpMatch() { return new LinearLayout.LayoutParams(-1, -2); }

    public static LinearLayout.LayoutParams lpMatchWrap() { return new LinearLayout.LayoutParams(-1, -2); }

    public static LinearLayout.LayoutParams margins(LinearLayout.LayoutParams p, int l, int t, int r, int b) {
        p.setMargins(l, t, r, b);
        return p;
    }

    public static void margins(View v, int l, int t, int r, int b) {
        ViewGroup.LayoutParams p = v.getLayoutParams();
        if (p instanceof ViewGroup.MarginLayoutParams) ((ViewGroup.MarginLayoutParams) p).setMargins(l, t, r, b);
    }

    public static TextView text(Context c, String s, float sp, int colorRes, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s == null ? "" : s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color(c, colorRes));
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    public static TextView section(Context c, String s) {
        TextView t = text(c, s, 13, R.color.label2, true);
        t.setPadding(dp(c, 10), dp(c, 18), dp(c, 8), dp(c, 8));
        return t;
    }

    public static MaterialCardView card(Context c) {
        MaterialCardView card = new MaterialCardView(c);
        card.setCardBackgroundColor(color(c, R.color.cell));
        card.setRadius(dp(c, 22));
        card.setCardElevation(0);
        card.setStrokeWidth(0);
        card.setUseCompatPadding(false);
        return card;
    }

    public static MaterialCardView card(Context c, int radiusDp, int bgColorRes) {
        MaterialCardView card = new MaterialCardView(c);
        card.setCardBackgroundColor(color(c, bgColorRes));
        card.setRadius(dp(c, radiusDp));
        card.setCardElevation(0);
        card.setStrokeWidth(0);
        return card;
    }

    public static MaterialButton button(Context c, String title, int kind, View.OnClickListener l) {
        int layout = kind == 0 ? R.layout.view_button_primary : kind == 1 ? R.layout.view_button_outlined : R.layout.view_button_tonal;
        MaterialButton b = (MaterialButton) LayoutInflater.from(c).inflate(layout, null, false);
        b.setText(title);
        b.setOnClickListener(l);
        return b;
    }

    public static Chip chip(Context c, String text, boolean checked, View.OnClickListener l) {
        Chip chip = (Chip) LayoutInflater.from(c).inflate(R.layout.view_chip, null, false);
        chip.setText(text);
        chip.setChecked(checked);
        if (l != null) chip.setOnClickListener(l);
        return chip;
    }

    public static TextView tag(Context c, String text, int bgRes, int fgRes) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setTextColor(color(c, fgRes));
        t.setBackgroundResource(bgRes);
        t.setPadding(dp(c, 8), dp(c, 2), dp(c, 8), dp(c, 2));
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    public static View divider(Context c) { return divider(c, 16); }

    public static View divider(Context c, int leftDp) {
        View v = new View(c);
        v.setBackgroundColor(color(c, R.color.sep));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Math.max(1, dp(c, 0.7f)));
        p.setMargins(dp(c, leftDp), 0, 0, 0);
        v.setLayoutParams(p);
        return v;
    }

    /** 小米风格彩色圆角图标块：真实矢量图标 + 彩色圆角底。 */
    public static FrameLayout iconTile(Context c, int iconRes, int bgColorRes) {
        FrameLayout box = new FrameLayout(c);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(dp(c, 12));
        gd.setColor(color(c, bgColorRes));
        box.setBackground(gd);
        ImageView iv = new ImageView(c);
        iv.setImageResource(iconRes);
        iv.setColorFilter(color(c, R.color.white));
        iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(c, 20), dp(c, 20), Gravity.CENTER);
        box.addView(iv, lp);
        return box;
    }

    public static LinearLayout rowIcon(Context c, int iconRes, int bgColorRes, String title, String subtitle, String value, boolean redValue, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(c, 64));
        row.setPadding(dp(c, 14), dp(c, 11), dp(c, 12), dp(c, 11));
        row.setBackgroundResource(selectable(c));
        row.setClickable(true);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        row.setLayoutParams(rlp);
        row.addView(iconTile(c, iconRes, bgColorRes), new LinearLayout.LayoutParams(dp(c, 38), dp(c, 38)));

        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(c, 13), 0, 0, 0);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        texts.addView(text(c, title, 16, R.color.label, false));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView s = text(c, subtitle, 12, R.color.label3, false);
            s.setPadding(0, dp(c, 2), 0, 0);
            texts.addView(s);
        }
        row.addView(texts);

        if (value != null && !value.isEmpty()) {
            TextView v = text(c, value, 14, redValue ? R.color.red : R.color.label2, false);
            v.setPadding(dp(c, 8), 0, dp(c, 4), 0);
            v.setMaxLines(2);
            v.setEllipsize(TextUtils.TruncateAt.END);
            v.setGravity(Gravity.END);
            row.addView(v);
        }
        if (click != null) {
            TextView arrow = text(c, "›", 22, R.color.label3, false);
            arrow.setPadding(dp(c, 2), 0, 0, dp(c, 2));
            row.addView(arrow);
            row.setOnClickListener(click);
        }
        return row;
    }

    public static View spacer(Context c, int h) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, h)));
        return v;
    }

    public static int selectable(Context c) {
        TypedValue tv = new TypedValue();
        c.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        return tv.resourceId;
    }

    public static LinearLayout row(Context c, String title, String subtitle, String value, boolean redValue, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(c, 58));
        row.setPadding(dp(c, 16), dp(c, 12), dp(c, 12), dp(c, 12));
        row.setBackgroundResource(selectable(c));
        row.setClickable(true);
        row.setLayoutParams(lpMatch());

        LinearLayout texts = new LinearLayout(c);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        TextView t = text(c, title, 16, R.color.label, false);
        texts.addView(t);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView s = text(c, subtitle, 12, R.color.label3, false);
            s.setPadding(0, dp(c, 2), 0, 0);
            texts.addView(s);
        }
        row.addView(texts);

        if (value != null && !value.isEmpty()) {
            TextView v = text(c, value, 14, redValue ? R.color.red : R.color.label2, false);
            v.setPadding(dp(c, 8), 0, dp(c, 4), 0);
            v.setMaxLines(2);
            v.setEllipsize(TextUtils.TruncateAt.END);
            v.setGravity(Gravity.END);
            row.addView(v);
        }
        if (click != null) {
            TextView arrow = text(c, "›", 22, R.color.label3, false);
            arrow.setPadding(dp(c, 2), 0, 0, dp(c, 2));
            row.addView(arrow);
            row.setOnClickListener(click);
        }
        return row;
    }

    public static void toast(Context c, String msg) {
        if (c == null || msg == null || msg.isEmpty()) return;
        Toast.makeText(c.getApplicationContext(), msg, Toast.LENGTH_SHORT).show();
    }

    public static void confirm(Activity a, String title, String msg, String okTitle, boolean destructive, Runnable onOk) {
        if (a == null || a.isFinishing()) return;
        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(a)
                .setTitle(title).setMessage(msg)
                .setNegativeButton("取消", null)
                .setPositiveButton(okTitle == null ? "确定" : okTitle, (d, w) -> { if (onOk != null) onOk.run(); });
        b.show();
    }

    public static void alert(Activity a, String title, String msg) {
        if (a == null || a.isFinishing()) return;
        new MaterialAlertDialogBuilder(a).setTitle(title).setMessage(msg).setPositiveButton("好", null).show();
    }

    public static void singleChoice(Activity a, String title, String[] items, java.util.function.IntConsumer onPick) {
        if (a == null || a.isFinishing()) return;
        new MaterialAlertDialogBuilder(a).setTitle(title)
                .setItems(items, (d, which) -> { if (onPick != null) onPick.accept(which); })
                .setNegativeButton("取消", null).show();
    }

    /** 原生进度弹窗：不可取消或带取消按钮。 */
    public static class Loading {
        private final androidx.appcompat.app.AlertDialog dialog;
        private final TextView label;
        private final CircularProgressIndicator spinner;

        public Loading(Activity a, String text, Runnable onCancel) {
            LinearLayout box = new LinearLayout(a);
            box.setOrientation(LinearLayout.HORIZONTAL);
            box.setGravity(Gravity.CENTER_VERTICAL);
            box.setPadding(dp(a, 24), dp(a, 22), dp(a, 24), dp(a, 22));
            spinner = new CircularProgressIndicator(a);
            spinner.setIndeterminate(true);
            spinner.setIndicatorColor(color(a, R.color.accent));
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(dp(a, 28), dp(a, 28));
            sp.rightMargin = dp(a, 16);
            box.addView(spinner, sp);
            label = text(a, text == null ? "请稍候…" : text, 15, R.color.label, false);
            box.addView(label);
            MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(a).setView(box);
            if (onCancel != null) b.setNegativeButton("取消", (d, w) -> onCancel.run());
            b.setCancelable(onCancel != null);
            dialog = b.create();
        }

        public void show() { if (!dialog.isShowing()) dialog.show(); }
        public void setText(String s) { label.setText(s == null ? "" : s); }
        public void dismiss() { try { if (dialog.isShowing()) dialog.dismiss(); } catch (Exception ignored) {} }
    }
}
