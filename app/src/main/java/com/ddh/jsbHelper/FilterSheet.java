package com.ddh.jsbHelper;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.datepicker.MaterialDatePicker;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

/** 筛选浮窗：时间范围（含自定义日期）、标签多选、历史补录入口。 */
public class FilterSheet extends BottomSheetDialogFragment {
    private static final String[] NAMES = {"进行中", "已过期", "今天", "近3天", "近7天", "近30天", "自定义"};
    private static final String[] VALS = {"live", "expired", "today", "3", "7", "30", "custom"};
    private String filter = "live", cs = "", ce = "";
    private final Set<String> selIds = new HashSet<>();
    private JSONArray tags = new JSONArray();
    private final List<Chip> timeChips = new ArrayList<>();
    private final List<Chip> tagChips = new ArrayList<>();
    private final List<JSONObject> tagObjs = new ArrayList<>();
    private LinearLayout dateRow;
    private MaterialButton btnStart, btnEnd;

    public static FilterSheet newInstance(String filter, String cs, String ce, JSONArray ids, JSONArray names, JSONArray tags) {
        Bundle b = new Bundle();
        b.putString("filter", filter); b.putString("cs", cs); b.putString("ce", ce);
        b.putString("ids", ids == null ? "[]" : ids.toString());
        b.putString("tags", tags == null ? "[]" : tags.toString());
        FilterSheet s = new FilterSheet();
        s.setArguments(b);
        return s;
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inf, @Nullable ViewGroup parent, @Nullable Bundle b) {
        return inf.inflate(R.layout.sheet_filter, parent, false);
    }

    @Override public void onViewCreated(@NonNull View v, @Nullable Bundle b) {
        Bundle a = getArguments() == null ? new Bundle() : getArguments();
        filter = a.getString("filter", "live");
        if (filter == null || filter.isEmpty()) filter = "live";
        cs = a.getString("cs", ""); ce = a.getString("ce", "");
        try {
            JSONArray ids = new JSONArray(a.getString("ids", "[]"));
            for (int i = 0; i < ids.length(); i++) selIds.add(ids.optString(i));
        } catch (Exception ignored) {}
        try { tags = new JSONArray(a.getString("tags", "[]")); } catch (Exception ignored) {}
        fillDates();
        ChipGroup timeGroup = v.findViewById(R.id.timeGroup);
        dateRow = v.findViewById(R.id.dateRow);
        btnStart = v.findViewById(R.id.btnStart);
        btnEnd = v.findViewById(R.id.btnEnd);
        for (int i = 0; i < NAMES.length; i++) {
            final String val = VALS[i];
            Chip c = Ui.chip(requireContext(), NAMES[i], val.equals(filter), x -> {
                filter = val;
                if ("custom".equals(val)) fillDates();
                dateRow.setVisibility("custom".equals(filter) ? View.VISIBLE : View.GONE);
                syncDates();
            });
            timeChips.add(c);
            timeGroup.addView(c);
        }
        dateRow.setVisibility("custom".equals(filter) ? View.VISIBLE : View.GONE);
        btnStart.setOnClickListener(x -> pickDate(true));
        btnEnd.setOnClickListener(x -> pickDate(false));
        syncDates();
        ChipGroup tagGroup = v.findViewById(R.id.tagGroup);
        for (int i = 0; i < tags.length(); i++) {
            JSONObject tg = tags.optJSONObject(i);
            if (tg == null) continue;
            String id = Util.s(tg, "id"), nm = Util.s(tg, "tagName");
            if (nm.isEmpty()) nm = "—";
            final String tid = id, tnm = Util.s(tg, "tagName");
            Chip c = Ui.chip(requireContext(), nm, selIds.contains(id), x -> {
                boolean on = ((Chip) x).isChecked();
                if (on) selIds.add(tid); else selIds.remove(tid);
            });
            c.setTag(tnm);
            tagChips.add(c); tagObjs.add(tg);
            tagGroup.addView(c);
        }
        v.findViewById(R.id.btnFix).setOnClickListener(x -> {
            dismiss();
            if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).openFixHistory();
        });
        v.findViewById(R.id.btnConfirm).setOnClickListener(x -> confirm());
    }

    private void fillDates() {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);
        if (cs == null || cs.isEmpty()) {
            Calendar c = Calendar.getInstance();
            c.add(Calendar.DAY_OF_YEAR, -6);
            cs = f.format(c.getTime());
        }
        if (ce == null || ce.isEmpty()) ce = f.format(new Date());
        if (ce.compareTo(cs) < 0) ce = cs;
    }

    private void syncDates() {
        if (btnStart != null) btnStart.setText(cs);
        if (btnEnd != null) btnEnd.setText(ce);
    }

    private void pickDate(boolean start) {
        String cur = start ? cs : ce;
        long sel = dateToUtc(cur);
        MaterialDatePicker<Long> p = MaterialDatePicker.Builder.datePicker()
                .setTitleText(start ? "开始日期" : "结束日期")
                .setSelection(sel).build();
        p.addOnPositiveButtonClickListener(v -> {
            String d = utcToDate(v);
            String today = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(new Date());
            if (d.compareTo(today) > 0) d = today;
            if (start) { cs = d; if (ce.compareTo(cs) < 0) ce = cs; }
            else { ce = d; if (cs.compareTo(ce) > 0) cs = ce; }
            syncDates();
        });
        p.show(getParentFragmentManager(), start ? "startDate" : "endDate");
    }

    private static long dateToUtc(String d) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date dt = f.parse(d);
            return dt == null ? MaterialDatePicker.todayInUtcMilliseconds() : dt.getTime();
        } catch (Exception e) { return MaterialDatePicker.todayInUtcMilliseconds(); }
    }

    private static String utcToDate(long ms) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(ms));
    }

    private void confirm() {
        JSONArray ids = new JSONArray(), names = new JSONArray();
        for (int i = 0; i < tagChips.size(); i++) {
            Chip c = tagChips.get(i);
            if (!c.isChecked()) continue;
            JSONObject tg = tagObjs.get(i);
            ids.put(Util.s(tg, "id"));
            names.put(Util.s(tg, "tagName"));
        }
        Bundle r = new Bundle();
        r.putString("filter", filter == null ? "live" : filter);
        r.putString("cs", cs); r.putString("ce", ce);
        r.putString("ids", ids.toString()); r.putString("names", names.toString());
        getParentFragmentManager().setFragmentResult("filter", r);
        dismiss();
    }
}
