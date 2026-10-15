package com.tyl.xiangqi.ndxq;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.tyl.xiangqi.ndxq.engine.PikafishEngine;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 手动分析和重打分共用的 UCI 选项界面及本地选项持久化。 */
final class EngineSettingsController {
    private final MainActivity host;

    EngineSettingsController(MainActivity host) {
        this.host = host;
    }

    void showOptionsDialog() {
        if (host.manualEngine == null) return;
        final AlertDialog loading = new AlertDialog.Builder(host)
                .setTitle(I18n.t(R.string.cai_dat_engine))
                .setMessage(I18n.t(R.string.dang_doc_tuy_chon_uci))
                .create();
        loading.show();
        host.manualEngine.loadOptions(new PikafishEngine.OptionsCallback() {
            @Override public void onOptions(final List<PikafishEngine.EngineOption> options,
                                            String rawUciOptions) {
                host.handler.post(() -> {
                    loading.dismiss();
                    buildOptionsDialog(options);
                });
            }

            @Override public void onError(final String message) {
                host.handler.post(() -> {
                    loading.dismiss();
                    String publicMessage = message == null ? I18n.t(R.string.doc_tuy_chon_engine_that_bai) : message;
                    int detailAt = publicMessage.indexOf('\n');
                    if (detailAt >= 0) publicMessage = publicMessage.substring(0, detailAt);
                    new AlertDialog.Builder(host)
                            .setTitle(I18n.t(R.string.cai_dat_engine))
                            .setMessage(publicMessage)
                            .setPositiveButton(I18n.t(R.string.ok), null)
                            .show();
                });
            }
        });
    }

    private void buildOptionsDialog(List<PikafishEngine.EngineOption> options) {
        ScrollView scroll = new ScrollView(host);
        scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(true);
        scroll.setScrollbarFadingEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout panel = new LinearLayout(host);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(host.dp(8), host.dp(2), host.dp(8), host.dp(2));
        scroll.addView(panel);

        TextView scopeNote = new TextView(host);
        scopeNote.setText(I18n.t(R.string.cai_dat_nay_ap_dung_cho));
        scopeNote.setTextSize(12);
        scopeNote.setTextColor(Color.rgb(104, 110, 106));
        scopeNote.setGravity(Gravity.CENTER_VERTICAL);
        scopeNote.setPadding(host.dp(4), host.dp(5), host.dp(4), host.dp(6));
        panel.addView(scopeNote, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final ArrayList<Runnable> commits = new ArrayList<Runnable>();
        addAppDisplayOptions(panel, commits);

        int visibleOptionCount = 0;
        if (options != null) {
            for (PikafishEngine.EngineOption option : options) {
                if (shouldHideOption(option)) continue;
                panel.addView(makeOptionRow(option, commits));
                visibleOptionCount++;
            }
        }
        if (visibleOptionCount == 0) {
            TextView empty = new TextView(host);
            empty.setText(I18n.t(R.string.engine_khong_tra_ve_tuy_chon));
            empty.setPadding(host.dp(8), host.dp(12), host.dp(8), host.dp(12));
            panel.addView(empty);
        }

        AlertDialog dialog = new AlertDialog.Builder(host)
                .setTitle(I18n.t(R.string.cai_dat_engine))
                .setView(scroll)
                .setPositiveButton(I18n.t(R.string.luu), (d, w) -> {
                    boolean resume = host.analysisMode;
                    if (host.manualEngine != null) host.manualEngine.stopAnalysis();
                    for (Runnable commit : commits) commit.run();
                    host.appendLog(I18n.t(R.string.da_luu_tuy_chon_uci_cua));
                    if (resume && host.analysisMode) {
                        host.handler.postDelayed(host::startManualAnalysis, 160L);
                    }
                })
                .setNeutralButton(I18n.t(R.string.khoi_phuc_mac_dinh), null)
                .setNegativeButton(I18n.t(R.string.huy), null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(DialogInterface.BUTTON_NEUTRAL)
                .setOnClickListener(v -> new AlertDialog.Builder(host)
                        .setMessage(I18n.t(R.string.khoi_phuc_cai_dat_mac_dinh))
                        .setPositiveButton(I18n.t(R.string.ok), (d, w) -> {
                            dialog.dismiss();
                            restoreDefaults(options);
                        })
                        .setNegativeButton(I18n.t(R.string.huy), null)
                        .show()));
        dialog.show();
        if (dialog.getWindow() != null) {
            int maxHeight = Math.round(host.getResources().getDisplayMetrics().heightPixels * 0.82f);
            dialog.getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT, maxHeight);
        }
    }

    /** 应用自己的显示选项，不会向引擎发送 UCI setoption。 */
    private void addAppDisplayOptions(LinearLayout panel, ArrayList<Runnable> commits) {
        LinearLayout outputStepsRow = new LinearLayout(host);
        outputStepsRow.setOrientation(LinearLayout.HORIZONTAL);
        outputStepsRow.setGravity(Gravity.CENTER_VERTICAL);
        outputStepsRow.setPadding(0, host.dp(1), 0, host.dp(1));
        TextView outputStepsName = new TextView(host);
        outputStepsName.setText(I18n.t(R.string.so_nuoc_engine_xuat_ra_0));
        outputStepsName.setTextSize(14);
        outputStepsName.setMaxLines(2);
        outputStepsName.setTextColor(host.globalBackgroundTextColor());
        outputStepsRow.addView(outputStepsName, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f));
        final EditText outputStepsEdit = new EditText(host);
        outputStepsEdit.setSingleLine(true);
        outputStepsEdit.setText(String.valueOf(host.engineOutputMoveLimit));
        outputStepsEdit.setTextSize(14);
        outputStepsEdit.setSelectAllOnFocus(true);
        outputStepsEdit.setInputType(InputType.TYPE_CLASS_NUMBER);
        outputStepsRow.addView(outputStepsEdit, new LinearLayout.LayoutParams(
                0, host.dp(38), 0.55f));
        panel.addView(outputStepsRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        commits.add(() -> {
            int value = 0;
            try { value = Integer.parseInt(outputStepsEdit.getText().toString().trim()); }
            catch (Exception ignored) {}
            host.engineOutputMoveLimit = host.clamp(value, 0, 999);
            host.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE).edit()
                    .putInt(MainActivity.PREF_ENGINE_OUTPUT_STEPS, host.engineOutputMoveLimit)
                    .apply();
        });

        LinearLayout latestRow = new LinearLayout(host);
        latestRow.setOrientation(LinearLayout.HORIZONTAL);
        latestRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView latestName = new TextView(host);
        latestName.setText(I18n.t(R.string.chi_hien_thi_thong_tin_o));
        latestName.setTextSize(14);
        latestName.setTextColor(Color.rgb(30, 40, 35));
        latestRow.addView(latestName, new LinearLayout.LayoutParams(0, host.dp(38), 1f));
        CheckBox latestCheck = new CheckBox(host);
        latestCheck.setChecked(host.latestDepthOnly);
        latestRow.addView(latestCheck, new LinearLayout.LayoutParams(host.dp(54), host.dp(38)));
        panel.addView(latestRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, host.dp(40)));
        commits.add(() -> {
            host.latestDepthOnly = latestCheck.isChecked();
            host.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE).edit()
                    .putBoolean(MainActivity.PREF_LATEST_DEPTH_ONLY, host.latestDepthOnly)
                    .apply();
            if (host.analysisMode) host.updateGameContent();
        });
    }

    private void restoreDefaults(List<PikafishEngine.EngineOption> options) {
        boolean resume = host.analysisMode;
        if (host.manualEngine != null) host.manualEngine.stopAnalysis();
        if (host.rescoreEngine != null) host.rescoreEngine.stopAnalysis();
        SharedPreferences prefs = host.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        for (String key : prefs.getAll().keySet()) {
            if (key != null && key.startsWith(MainActivity.MANUAL_UCI_PREFIX)) editor.remove(key);
        }
        editor.putInt(MainActivity.PREF_ENGINE_OUTPUT_STEPS, 0);
        editor.apply();
        host.engineOutputMoveLimit = 0;
        if (host.manualEngine != null) host.manualEngine.clearSessionOptions();
        if (host.rescoreEngine != null) host.rescoreEngine.clearSessionOptions();
        if (options != null) {
            for (PikafishEngine.EngineOption option : options) {
                if (option == null || option.name == null || option.isButton()) continue;
                String value = option.defaultValue == null ? "" : option.defaultValue;
                if (host.manualEngine != null) host.manualEngine.setLocalOption(option.name, value);
                if (host.rescoreEngine != null) host.rescoreEngine.setLocalOption(option.name, value);
            }
        }
        host.appendLog(I18n.t(R.string.cai_dat_engine_da_duoc_khoi));
        Toast.makeText(host, I18n.t(R.string.da_khoi_phuc_cai_dat_mac), Toast.LENGTH_SHORT).show();
        if (resume && host.analysisMode) host.handler.postDelayed(host::startManualAnalysis, 160L);
    }

    private boolean shouldHideOption(PikafishEngine.EngineOption option) {
        if (option == null || option.name == null) return false;
        String key = normalizeUciLabel(option.name);
        return "debuglogfile".equals(key)
                || "numapolicy".equals(key)
                || "ponder".equals(key)
                || "moveoverhead".equals(key)
                || "nodestime".equals(key)
                || "skilllevel".equals(key)
                || "ucilimitstrength".equals(key)
                || "ucielo".equals(key)
                || "luoutput".equals(key);
    }

    private String normalizeUciLabel(String value) {
        String lower = value == null ? "" : value.toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < lower.length(); i++) {
            char ch = lower.charAt(i);
            if ((ch >= 'a' && ch <= 'z') || (ch >= '0' && ch <= '9')) out.append(ch);
        }
        return out.toString();
    }

    private String localizedOptionName(String raw) {
        String key = normalizeUciLabel(raw);
        if ("threads".equals(key)) return I18n.t(R.string.so_luong);
        if ("hash".equals(key)) return I18n.t(R.string.bo_nho_hash);
        if ("clearhash".equals(key)) return I18n.t(R.string.xoa_hash);
        if ("multipv".equals(key)) return I18n.t(R.string.so_bien_chinh);
        if ("matethreatdepth".equals(key)) return I18n.t(R.string.so_luot_de_luat_trung_quoc);
        if ("repetitionrule".equals(key)) return I18n.t(R.string.luat_co);
        if ("asianrule".equals(key)) return I18n.t(R.string.luat_chau_a);
        if ("chineserule".equals(key)) return I18n.t(R.string.luat_trung_quoc_gian_luoc);
        if ("skyrule".equals(key)) return I18n.t(R.string.luat_thien);
        if ("computerrule".equals(key)) return I18n.t(R.string.luat_thi_dau_chuong_trinh_co);
        if ("yitianrule".equals(key)) return I18n.t(R.string.luat_dich_thien);
        if ("allowchase".equals(key)) return I18n.t(R.string.cho_phep_duoi_dai);
        if ("nojudgement".equals(key)) return I18n.t(R.string.khong_ap_luat);
        if ("drawrule".equals(key)) return I18n.t(R.string.luat_hoa_co);
        if ("drawasblackwin".equals(key)) return I18n.t(R.string.hoa_tinh_den_thang);
        if ("drawasredwin".equals(key)) return I18n.t(R.string.hoa_tinh_do_thang);
        if ("drawrepasblackwin".equals(key)) return I18n.t(R.string.hoa_lap_tinh_den_thang);
        if ("drawrepasredwin".equals(key)) return I18n.t(R.string.hoa_lap_tinh_do_thang);
        if ("sixtymoverule".equals(key)) return I18n.t(R.string.gioi_han_nuoc_tu_nhien);
        if ("rule60maxply".equals(key)) return I18n.t(R.string.so_nuoc_gioi_han_tu_nhien);
        if ("scoretype".equals(key)) return I18n.t(R.string.dinh_dang_hien_thi_diem);
        if ("evalfile".equals(key)) return I18n.t(R.string.duong_dan_trong_so);
        return raw == null ? "" : raw;
    }

    private String localizedOptionValue(String raw) {
        String localized = localizedOptionName(raw);
        return localized.length() == 0 ? (raw == null ? "" : raw) : localized;
    }

    private View makeOptionRow(final PikafishEngine.EngineOption option,
                               final ArrayList<Runnable> commits) {
        LinearLayout row = new LinearLayout(host);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, host.dp(1), 0, host.dp(1));
        TextView name = new TextView(host);
        name.setText(localizedOptionName(option.name));
        name.setTextSize(14);
        name.setMaxLines(2);
        name.setGravity(Gravity.CENTER_VERTICAL);
        name.setTextColor(Color.rgb(30, 40, 35));
        row.addView(name, new LinearLayout.LayoutParams(0, host.dp(38), 1.35f));

        String current = option.currentValue.length() > 0
                ? option.currentValue : option.defaultValue;
        if (option.isButton()) {
            Button run = host.compactButton(I18n.t(R.string.thuc_hien));
            run.setOnClickListener(v -> executeButtonOption(option));
            row.addView(run, new LinearLayout.LayoutParams(0, host.dp(34), 0.55f));
        } else if (option.isCheck()) {
            final CheckBox check = new CheckBox(host);
            check.setChecked("true".equalsIgnoreCase(current) || "1".equals(current));
            commits.add(() -> saveUciOption(option.name,
                    check.isChecked() ? "true" : "false"));
            row.addView(check, new LinearLayout.LayoutParams(0, host.dp(34), 0.55f));
        } else if (option.isCombo() && !option.vars.isEmpty()) {
            final Spinner spinner = new Spinner(host);
            ArrayList<String> displayVars = new ArrayList<String>();
            boolean drawRuleOption = "drawrule".equals(normalizeUciLabel(option.name));
            for (String value : option.vars) {
                displayVars.add(drawRuleOption && "none".equals(normalizeUciLabel(value))
                        ? I18n.t(R.string.khong_co) : localizedOptionValue(value));
            }
            spinner.setAdapter(new ArrayAdapter<String>(host,
                    android.R.layout.simple_spinner_dropdown_item, displayVars));
            int index = option.vars.indexOf(current);
            spinner.setSelection(Math.max(0, index));
            commits.add(() -> {
                int position = spinner.getSelectedItemPosition();
                if (position >= 0 && position < option.vars.size()) {
                    saveUciOption(option.name, option.vars.get(position));
                }
            });
            row.addView(spinner, new LinearLayout.LayoutParams(0, host.dp(34), 1f));
        } else {
            final EditText edit = new EditText(host);
            edit.setSingleLine(true);
            edit.setText(current);
            edit.setTextSize(14);
            edit.setSelectAllOnFocus(true);
            if (option.isSpin()) edit.setInputType(InputType.TYPE_CLASS_NUMBER
                    | InputType.TYPE_NUMBER_FLAG_SIGNED);
            commits.add(() -> saveUciOption(option.name, edit.getText().toString()));
            row.addView(edit, new LinearLayout.LayoutParams(0, host.dp(34), 1f));
        }
        return row;
    }

    private void executeButtonOption(final PikafishEngine.EngineOption option) {
        final boolean resume = host.analysisMode;
        host.manualEngine.executeLocalButton(option.name, new PikafishEngine.Callback() {
            @Override public void onBestMove(String bestMove, String rawInfo) {
                host.handler.post(() -> {
                    Toast.makeText(host, I18n.t(R.string.da_thuc_hien) + localizedOptionName(option.name),
                            Toast.LENGTH_SHORT).show();
                    if (resume && host.analysisMode) {
                        host.handler.postDelayed(host::startManualAnalysis, 120L);
                    }
                });
            }

            @Override public void onError(String message) {
                host.handler.post(() -> {
                    Toast.makeText(host, message, Toast.LENGTH_LONG).show();
                    if (resume && host.analysisMode) {
                        host.handler.postDelayed(host::startManualAnalysis, 120L);
                    }
                });
            }
        });
    }

    private void saveUciOption(String name, String value) {
        String safeName = name == null ? "" : name.trim();
        if (safeName.length() == 0) return;
        String safeValue = value == null ? "" : value.trim();
        if ("MultiPV".equalsIgnoreCase(safeName) && host.combinedManualEngineMode) {
            int pv = 1;
            try { pv = Integer.parseInt(safeValue); } catch (Exception ignored) {}
            if (pv > 4) {
                Toast.makeText(host, I18n.t(R.string.da_gop_hai_bang_ma_con), Toast.LENGTH_LONG).show();
            }
        }
        persistUciOption(safeName, safeValue);
    }

    private void persistUciOption(String safeName, String safeValue) {
        host.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE).edit()
                .putString(MainActivity.MANUAL_UCI_PREFIX + safeName, safeValue)
                .apply();
        host.manualEngine.setLocalOption(safeName, safeValue);
        host.rescoreEngine.setLocalOption(safeName, safeValue);
        if ("MultiPV".equalsIgnoreCase(safeName)) {
            try {
                host.analysisConfiguredMultiPv = Math.max(1, Integer.parseInt(safeValue));
            } catch (Exception ignored) {
                host.analysisConfiguredMultiPv = 1;
            }
            if (host.analysisMode) host.continueManualAnalysisForCurrentPosition(40L);
            host.updateGameContent();
        }
        // 提和使用独立固定配置，不受“引擎设置”影响。
    }
}
