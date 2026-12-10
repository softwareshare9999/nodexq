package com.tyl.xiangqi.ndxq;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import com.tyl.xiangqi.ndxq.book.BookMove;
import com.tyl.xiangqi.ndxq.book.BookProbabilities;
import com.tyl.xiangqi.ndxq.book.BookProbabilities.Strategy;
import com.tyl.xiangqi.ndxq.book.OpeningBookRepository;
import com.tyl.xiangqi.ndxq.book.OpeningBookRepository.Result;
import com.tyl.xiangqi.ndxq.book.OpeningBookRepository.Source;
import com.tyl.xiangqi.ndxq.core.ChineseNotation;
import com.tyl.xiangqi.ndxq.core.Move;
import com.tyl.xiangqi.ndxq.core.XiangqiRules;
import com.tyl.xiangqi.ndxq.ui.ChessBoardView;
import com.tyl.xiangqi.ndxq.ui.UiTheme;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class OpeningBookPanel {
    private final MainActivity host;
    private final OpeningBookController controller;
    private Source selectedSource = Source.LOCAL;
    private LinearLayout table;
    private TextView localTab;
    private TextView cloudTab;
    private Button editButton;
    private int bookTextColor;
    private String fen;
    private char[][] board;
    private Result local;
    private Result cloud;
    private int generation;
    private final Runnable load = this::loadPosition;

    OpeningBookPanel(MainActivity host, OpeningBookController controller) {
        this.host = host;
        this.controller = controller;
    }

    View build() {
        LinearLayout root = column();
        // 库招文字以已有全局底色为准，皮肤背图不会透到文字下方。
        int background = host.globalRootBackgroundColor();
        bookTextColor = UiTheme.textForColor(background);
        root.setBackgroundColor(background);
        LinearLayout sources = new LinearLayout(host);
        localTab = host.tabText(I18n.t(R.string.thu_vien_khai_cuoc_cuc_bo));
        cloudTab = host.tabText(I18n.t(R.string.thu_vien_dam_may));
        sources.addView(localTab, new LinearLayout.LayoutParams(0, host.dp(32), 1f));
        sources.addView(cloudTab, new LinearLayout.LayoutParams(0, host.dp(32), 1f));
        localTab.setOnClickListener(view -> select(Source.LOCAL));
        cloudTab.setOnClickListener(view -> select(Source.CLOUD));
        root.addView(sources);
        editButton = new Button(host);
        editButton.setText(I18n.t(R.string.sua_xac_suat_chon_tung_nuoc));
        editButton.setTextSize(12);
        editButton.setTextColor(bookTextColor);
        editButton.setBackgroundTintList(null);
        styleOutlinedAction(editButton);
        editButton.setOnClickListener(view -> showProbabilityEditor());
        root.addView(editButton, new LinearLayout.LayoutParams(-1, -2));
        ScrollView scroll = new ScrollView(host);
        host.keepNestedScrollGestures(scroll);
        table = column();
        scroll.addView(table);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        refreshPosition();
        return root;
    }

    void detach() {
        table = null;
        localTab = null;
        cloudTab = null;
        editButton = null;
    }

    void clear() {
        detach();
        generation++;
        host.handler.removeCallbacks(load);
        fen = null;
        board = null;
        local = null;
        cloud = null;
    }

    void refreshPosition() {
        if (table == null || host.boardView == null) return;
        String current = OpeningBookController.position(host.boardView.getFen());
        if (!current.equals(fen)) {
            fen = current;
            board = XiangqiRules.fromFen(fen);
            requestResults(true, true);
        } else {
            render();
        }
    }

    void settingsChanged(boolean localChanged, boolean cloudChanged) {
        if (fen != null && (localChanged || cloudChanged)) requestResults(localChanged, cloudChanged);
        else render();
    }

    private void requestResults(boolean refreshLocal, boolean refreshCloud) {
        generation++;
        host.handler.removeCallbacks(load);
        if (refreshLocal || local == null) local = controller.cached(Source.LOCAL, fen);
        if (refreshCloud || cloud == null) cloud = controller.cached(Source.CLOUD, fen);
        render();
        if (local == null || cloud == null) host.handler.postDelayed(load, 140L);
    }

    private void loadPosition() {
        final int ticket = generation;
        final String requestedFen = fen;
        if (local == null) controller.query(Source.LOCAL, requestedFen, result -> {
            if (ticket != generation) return;
            local = result;
            render();
        });
        if (cloud == null) controller.query(Source.CLOUD, requestedFen, result -> {
            if (ticket != generation) return;
            cloud = result;
            render();
        });
    }

    private void select(Source source) {
        selectedSource = source;
        render();
    }

    private List<BookMove> pool(Strategy strategy) {
        return OpeningBookController.candidates(local, cloud, controller.preference(),
                Collections.emptyList(), strategy);
    }

    private void render() {
        if (table == null) return;
        host.styleTab(localTab, selectedSource == Source.LOCAL);
        host.styleTab(cloudTab, selectedSource == Source.CLOUD);
        localTab.setTextColor(bookTextColor);
        cloudTab.setTextColor(bookTextColor);
        Strategy strategy = controller.strategy();
        List<BookMove> pool = pool(strategy);
        boolean loaded = local != null && cloud != null;
        boolean canEdit = loaded && pool(Strategy.CUSTOM).size() > 1;
        editButton.setEnabled(canEdit);
        editButton.setAlpha(canEdit ? 1f : 0.75f);
        table.removeAllViews();
        if (!controller.enabled(selectedSource)) {
            TextView disabled = bookLabel(I18n.t(R.string.thu_vien_chua_bat_mo_cai_dat));
            disabled.setOnClickListener(view -> showSettings());
            table.addView(disabled);
            return;
        }
        Result selected = selectedSource == Source.LOCAL ? local : cloud;
        if (selected == null) {
            table.addView(bookLabel(I18n.t(R.string.dang_tra_cuu_thu_vien_khai_cuoc)));
            return;
        }
        if (selected.failed) {
            TextView retry = bookLabel(I18n.t(R.string.tra_cuu_that_bai_cham_thu_lai));
            retry.setOnClickListener(view -> {
                controller.retry(selectedSource, fen);
                requestResults(selectedSource == Source.LOCAL, selectedSource == Source.CLOUD);
            });
            table.addView(retry);
            return;
        }
        if (selected.moves.isEmpty()) {
            table.addView(bookLabel(I18n.t(R.string.the_co_khong_co_nuoc_trong_thu_vien)));
            return;
        }
        if (!host.selfAnalysisMode && !controller.isWithinDuelBookLimit()) {
            table.addView(bookLabel(I18n.t(R.string.vuot_so_hiep_dung_thu_vien)));
        }
        if (selectedSource == Source.LOCAL && controller.localSelection().isEmpty()) {
            table.addView(bookLabel(I18n.t(R.string.nuoc_trung_uu_tien_thu_vien_da_nhap)));
        }
        if (loaded && (local.failed || cloud.failed)) {
            table.addView(bookLabel(I18n.t(R.string.nguon_kia_tra_cuu_that_bai)));
        }
        table.addView(row(I18n.t(R.string.nuoc_di), I18n.t(R.string.diem_so),
                I18n.t(R.string.ghi_chu), I18n.t(R.string.xac_suat), true));
        int[] values = controller.distribution(fen, pool, strategy);
        Map<String, Integer> byStep = new HashMap<>();
        for (int i = 0; i < pool.size(); i++) byStep.put(pool.get(i).step, values[i]);
        Set<String> seen = new HashSet<>();
        String displayedFen = fen;
        for (BookMove entry : selected.moves) {
            if (!seen.add(entry.bookName + "/" + entry.step)) continue;
            String note = entry.note.isEmpty() ? "—" : entry.note;
            if (selectedSource == Source.LOCAL) note = displayName(entry.bookName) + "\n" + note;
            Integer probability = byStep.get(entry.step);
            String notation = ChineseNotation.translate(board, entry.step, false);
            String score = entry.score == null ? (selectedSource == Source.CLOUD ? "??" : "—")
                    : entry.score.toString();
            String chance = loaded ? percent(probability == null ? 0 : probability) : "…";
            View moveRow = row(notation, score, note, chance, false);
            styleOutlinedAction(moveRow);
            moveRow.setFocusable(true);
            moveRow.setOnClickListener(view -> playBookMove(view, displayedFen, entry.step));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = host.dp(4);
            table.addView(moveRow, params);
        }
    }

    private void styleOutlinedAction(View view) {
        int ink = bookTextColor;
        int border = Color.argb(95, Color.red(ink), Color.green(ink), Color.blue(ink));
        int ripple = Color.argb(36, Color.red(ink), Color.green(ink), Color.blue(ink));
        GradientDrawable outline = new GradientDrawable();
        outline.setColor(Color.TRANSPARENT);
        outline.setCornerRadius(host.dp(5));
        outline.setStroke(host.dp(1), border);

        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(host.dp(5));
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), outline, mask));
        view.setMinimumHeight(host.dp(44));
    }

    private void playBookMove(View row, String displayedFen, String step) {
        ChessBoardView current = host.boardView;
        if (table == null || row.getParent() != table || current == null
                || current.isEditMode() || !current.isInputEnabled()
                || !displayedFen.equals(OpeningBookController.position(current.getFen()))) return;
        Move move = Move.fromEngineStep(step);
        char piece = current.copyBoard()[move.fromRow][move.fromCol];
        if (XiangqiRules.isPiece(piece) && XiangqiRules.isRed(piece) == current.isRedToMove()) {
            current.playMove(move);
        }
    }

    private View row(String move, String score, String note, String probability, boolean header) {
        LinearLayout row = new LinearLayout(host);
        row.setGravity(Gravity.CENTER_VERTICAL);
        addCell(row, move, 1.15f, header);
        addCell(row, score, 0.75f, header);
        addCell(row, note, 1.8f, header);
        addCell(row, probability, 1.0f, header);
        return row;
    }

    private void addCell(LinearLayout row, String text, float weight, boolean header) {
        TextView cell = bookLabel(text);
        cell.setTextSize(12);
        if (header) cell.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        row.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight));
    }

    void showSettings() {
        LinearLayout form = column();
        form.setPadding(host.dp(16), host.dp(8), host.dp(16), host.dp(8));
        form.addView(label(I18n.t(R.string.thiet_lap_anh_huong_thu_vien_khai_cuoc)));
        CheckBox local = new CheckBox(host);
        local.setText(I18n.t(R.string.dung_thu_vien_khai_cuoc_cuc_bo));
        local.setChecked(controller.enabled(Source.LOCAL));
        form.addView(local);
        form.addView(label(I18n.t(R.string.thu_vien_cuc_bo_tra_cuu)));
        Spinner book = new Spinner(host);
        ArrayAdapter<String> bookAdapter = new ArrayAdapter<>(host, android.R.layout.simple_spinner_item);
        bookAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        book.setAdapter(bookAdapter);
        form.addView(book);
        Button manage = new Button(host);
        manage.setText(I18n.t(R.string.quan_ly_thu_vien_khai_cuoc_da_nhap));
        form.addView(manage);
        List<String> bookNames = new ArrayList<>();
        Runnable refreshBooks = () -> controller.names(names -> {
            int current = book.getSelectedItemPosition();
            String selection = current >= 0 && current < bookNames.size()
                    ? bookNames.get(current) : controller.localSelection();
            bookNames.clear();
            bookNames.add("");
            bookNames.addAll(names);
            bookAdapter.clear();
            bookAdapter.add(I18n.t(R.string.tat_ca_thu_vien_cuc_bo));
            for (String name : names) bookAdapter.add(displayName(name));
            book.setSelection(Math.max(0, bookNames.indexOf(selection)));
            manage.setEnabled(names.size() > 1);
        });
        manage.setEnabled(false);
        manage.setOnClickListener(view -> showImportedBooks(refreshBooks));
        refreshBooks.run();
        CheckBox cloud = new CheckBox(host);
        cloud.setText(I18n.t(R.string.dung_thu_vien_dam_may));
        cloud.setChecked(controller.enabled(Source.CLOUD));
        form.addView(cloud);
        form.addView(label(I18n.t(R.string.nguon_nuoc_di)));
        Spinner priority = spinner(I18n.t(R.string.uu_tien_thu_vien_cuc_bo),
                I18n.t(R.string.uu_tien_thu_vien_dam_may), I18n.t(R.string.ngau_nhien));
        priority.setSelection(controller.preference().ordinal());
        form.addView(priority);
        form.addView(label(I18n.t(R.string.chien_luoc_chon)));
        Spinner strategy = spinner(I18n.t(R.string.ngau_nhien_diem_cao_nhat),
                I18n.t(R.string.ngau_nhien_ty_le_thang_cao_nhat), I18n.t(R.string.hoan_toan_ngau_nhien),
                I18n.t(R.string.xac_suat_tuy_chinh));
        strategy.setSelection(controller.strategy().ordinal());
        form.addView(strategy);
        form.addView(label(I18n.t(R.string.nguon_ngau_nhien_gop_ung_vien)));
        ScrollView scroll = new ScrollView(host);
        scroll.addView(form);
        Runnable save = () -> {
            int selected = book.getSelectedItemPosition();
            String selection = selected >= 0 && selected < bookNames.size()
                    ? bookNames.get(selected) : controller.localSelection();
            controller.saveSettings(local.isChecked(), cloud.isChecked(),
                    priority.getSelectedItemPosition(), strategy.getSelectedItemPosition(), selection);
        };
        new AlertDialog.Builder(host).setTitle(I18n.t(R.string.cai_dat_thu_vien_khai_cuoc)).setView(scroll)
                .setNeutralButton(I18n.t(R.string.nhap_obk_xqb), (dialog, which) -> {
                    save.run();
                    controller.openImportPicker();
                })
                .setNegativeButton(I18n.t(R.string.huy), null)
                .setPositiveButton(I18n.t(R.string.luu), (dialog, which) -> save.run()).show();
    }

    private void showImportedBooks(Runnable refreshSettings) {
        controller.names(names -> {
            List<String> imported = new ArrayList<>(names);
            imported.remove(OpeningBookRepository.BUILT_IN);
            if (imported.isEmpty()) return;
            String[] items = imported.toArray(new String[0]);
            new AlertDialog.Builder(host).setTitle(I18n.t(R.string.chon_thu_vien_khai_cuoc_can_xoa))
                    .setItems(items, (list, index) -> {
                        String name = items[index];
                        new AlertDialog.Builder(host)
                                .setMessage(I18n.t(R.string.xoa_thu_vien_da_nhap_ten, name))
                                .setNegativeButton(I18n.t(R.string.huy), null)
                                .setPositiveButton(I18n.t(R.string.xoa), (dialog, which) ->
                                        controller.deleteImported(name, deleted -> {
                                            if (deleted) refreshSettings.run();
                                        }))
                                .show();
                    }).setNegativeButton(I18n.t(R.string.dong), null).show();
        });
    }

    private Spinner spinner(String... values) {
        Spinner spinner = new Spinner(host);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(host, android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        return spinner;
    }

    private void showProbabilityEditor() {
        List<BookMove> pool = pool(Strategy.CUSTOM);
        if (local == null || cloud == null || pool.size() < 2) return;
        String editingFen = fen;
        ProbabilityEditor editor = new ProbabilityEditor(editingFen, pool, board);
        String saveLabel = controller.strategy() == Strategy.CUSTOM
                ? I18n.t(R.string.luu) : I18n.t(R.string.luu_va_bat_tuy_chinh);
        new AlertDialog.Builder(host).setTitle(I18n.t(R.string.sua_xac_suat_chon_the_co_nay)).setView(editor.view)
                .setNegativeButton(I18n.t(R.string.huy), null)
                .setPositiveButton(saveLabel,
                        (dialog, which) -> controller.saveProbabilities(editingFen, pool, editor.values))
                .show();
    }

    private final class ProbabilityEditor {
        final ScrollView view = new ScrollView(host);
        final SeekBar[] bars;
        final TextView[] labels;
        final boolean[] locked;
        final CheckBox[] locks;
        int[] values;
        int[] baseline;

        ProbabilityEditor(String fen, List<BookMove> moves, char[][] board) {
            values = controller.distribution(fen, moves, Strategy.CUSTOM);
            bars = new SeekBar[moves.size()];
            labels = new TextView[moves.size()];
            locked = new boolean[moves.size()];
            locks = new CheckBox[moves.size()];
            LinearLayout rows = column();
            rows.setPadding(host.dp(10), host.dp(6), host.dp(10), host.dp(6));
            view.addView(rows);
            rows.addView(label(I18n.t(R.string.keo_giu_muc_da_khoa)));
            Button equal = new Button(host);
            equal.setText(I18n.t(R.string.chia_deu_xac_suat));
            equal.setOnClickListener(view -> {
                values = BookProbabilities.distribution(moves, Strategy.UNIFORM, null);
                for (CheckBox lock : locks) lock.setChecked(false);
                baseline = null;
                updateBars();
            });
            rows.addView(equal);
            for (int i = 0; i < moves.size(); i++) {
                addProbabilityRow(rows, i, ChineseNotation.translate(board, moves.get(i).step, false));
            }
            updateBars();
        }

        private void addProbabilityRow(LinearLayout rows, int index, String move) {
            LinearLayout row = new LinearLayout(host);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = label(move);
            row.addView(name, new LinearLayout.LayoutParams(host.dp(72), -2));
            SeekBar bar = new SeekBar(host);
            bars[index] = bar;
            bar.setContentDescription(I18n.t(R.string.nuoc_xac_suat_chon, move));
            bar.setMax(BookProbabilities.TOTAL);
            row.addView(bar, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView value = label("");
            labels[index] = value;
            value.setGravity(Gravity.CENTER);
            value.setMinHeight(host.dp(40));
            value.setOnClickListener(view -> enterExactValue(index, move));
            row.addView(value, new LinearLayout.LayoutParams(host.dp(66), -2));
            CheckBox lock = new CheckBox(host);
            locks[index] = lock;
            lock.setContentDescription(I18n.t(R.string.khoa_xac_suat_cua, move));
            lock.setOnCheckedChangeListener((button, checked) -> {
                locked[index] = checked;
                baseline = null;
                updateBars();
            });
            row.addView(lock);
            rows.addView(row, new LinearLayout.LayoutParams(-1, -2));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onStartTrackingTouch(SeekBar seekBar) { baseline = values; }
                @Override public void onStopTrackingTouch(SeekBar seekBar) { baseline = null; }
                @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (!fromUser) return;
                    values = BookProbabilities.adjust(baseline == null ? values : baseline,
                            locked, index, progress);
                    updateBars();
                }
            });
        }

        private void enterExactValue(int index, String move) {
            if (!bars[index].isEnabled()) return;
            EditText input = new EditText(host);
            input.setSingleLine(true);
            input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            input.setText(percent(values[index]).replace("%", ""));
            input.setSelectAllOnFocus(true);
            int maximum = BookProbabilities.maxFor(values, locked, index);
            AlertDialog dialog = new AlertDialog.Builder(host).setTitle(I18n.t(R.string.xac_suat_cua, move))
                    .setMessage(I18n.t(R.string.nhap_tu_0_den, percent(maximum)))
                    .setView(input).setNegativeButton(I18n.t(R.string.huy), null)
                    .setPositiveButton(I18n.t(R.string.ap_dung), null).create();
            dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(view -> {
                        try {
                            int requested = new BigDecimal(input.getText().toString().trim())
                                    .movePointRight(2).intValueExact();
                            if (requested < 0 || requested > maximum) throw new NumberFormatException();
                            values = BookProbabilities.adjust(values, locked, index, requested);
                            updateBars();
                            dialog.dismiss();
                        } catch (ArithmeticException | NumberFormatException error) {
                            input.setError(I18n.t(R.string.nhap_so_trong_pham_vi));
                        }
                    }));
            dialog.show();
        }

        private void updateBars() {
            int free = 0;
            for (boolean value : locked) if (!value) free++;
            for (int i = 0; i < bars.length; i++) {
                bars[i].setEnabled(free > 1 && !locked[i]);
                if (bars[i].getProgress() != values[i]) bars[i].setProgress(values[i]);
                String value = percent(values[i]);
                if (!value.contentEquals(labels[i].getText())) labels[i].setText(value);
            }
        }
    }

    private static String displayName(String name) {
        return OpeningBookController.displayName(name);
    }

    private static String percent(int weight) {
        if (weight % 100 == 0) return (weight / 100) + "%";
        int fraction = weight % 100;
        return (weight / 100) + (fraction < 10 ? ".0" : ".") + fraction + "%";
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(host);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private TextView bookLabel(String text) {
        TextView view = label(text);
        view.setTextColor(bookTextColor);
        return view;
    }

    private TextView label(String text) {
        TextView view = new TextView(host);
        view.setText(text);
        view.setTextSize(13);
        view.setPadding(host.dp(4), host.dp(3), host.dp(4), host.dp(3));
        return view;
    }
}
