package com.local.ledger;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int INCOME = 0;
    private static final int EXPENSE = 1;
    private static final int BALANCE = 2;
    private static final int BLUE = Color.rgb(47, 111, 237);
    private static final int RED = Color.rgb(210, 73, 73);
    private static final int GREEN = Color.rgb(32, 150, 110);
    private static final int TEXT = Color.rgb(35, 40, 50);
    private static final int MUTED = Color.rgb(105, 112, 125);
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
    private LedgerDb db;
    private int direction = INCOME;
    private TextView titleView;
    private TextView totalView;
    private LinearLayout recordsContainer;
    private LinearLayout filters;
    private Button incomeNav;
    private Button expenseNav;
    private Button balanceNav;
    private Spinner typeFilter;
    private EditText startDate;
    private EditText endDate;
    private List<TypeItem> types = new ArrayList<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(245, 247, 251));
        getWindow().setNavigationBarColor(Color.rgb(245, 247, 251));
        if (android.os.Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(true);
        db = new LedgerDb(this);
        buildUi();
        loadTypes();
        refresh();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(245, 247, 251));
        root.setFitsSystemWindows(true);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int top;
            int bottom;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars());
                top = bars.top;
                bottom = bars.bottom;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
            }
            view.setPadding(view.getPaddingLeft(), top + dp(8), view.getPaddingRight(), bottom);
            return insets;
        });

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), dp(17), dp(14), dp(11));
        titleView = label("收入", 25, TEXT, true);
        header.addView(titleView, new LinearLayout.LayoutParams(0, -2, 1));
        Button typesButton = actionButton("类型");
        typesButton.setTextSize(13);
        typesButton.setOnClickListener(v -> showTypeManager());
        header.addView(typesButton, new LinearLayout.LayoutParams(-2, dp(42)));
        Button addButton = actionButton("＋");
        addButton.setTextSize(24);
        addButton.setTextColor(Color.WHITE);
        addButton.setBackground(roundRect(BLUE, 0, 12));
        addButton.setOnClickListener(v -> showRecordDialog(null));
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(dp(52), dp(42));
        addParams.leftMargin = dp(8);
        header.addView(addButton, addParams);
        root.addView(header);

        filters = new LinearLayout(this);
        filters.setOrientation(LinearLayout.VERTICAL);
        filters.setPadding(dp(16), 0, dp(16), dp(8));
        LinearLayout filterTop = new LinearLayout(this);
        filterTop.setGravity(Gravity.CENTER_VERTICAL);
        typeFilter = new Spinner(this);
        typeFilter.setBackground(roundRect(Color.WHITE, Color.rgb(226, 230, 239), 10));
        filterTop.addView(typeFilter, new LinearLayout.LayoutParams(0, dp(46), 1));
        Button reset = actionButton("重置");
        reset.setOnClickListener(v -> { startDate.setText(""); endDate.setText(""); if (typeFilter.getAdapter() != null) typeFilter.setSelection(0); refresh(); });
        LinearLayout.LayoutParams resetParams = new LinearLayout.LayoutParams(dp(74), dp(42));
        resetParams.leftMargin = dp(8);
        filterTop.addView(reset, resetParams);
        filters.addView(filterTop);
        LinearLayout dates = new LinearLayout(this);
        dates.setGravity(Gravity.CENTER_VERTICAL);
        startDate = dateField("开始日期");
        endDate = dateField("结束日期");
        dates.addView(startDate, new LinearLayout.LayoutParams(0, dp(44), 1));
        TextView dash = label("至", 14, MUTED, false);
        dash.setGravity(Gravity.CENTER);
        dates.addView(dash, new LinearLayout.LayoutParams(dp(28), dp(44)));
        dates.addView(endDate, new LinearLayout.LayoutParams(0, dp(44), 1));
        filters.addView(dates);
        root.addView(filters);

        totalView = label("合计  ¥0.00", 18, TEXT, true);
        totalView.setPadding(dp(18), dp(14), dp(18), dp(14));
        totalView.setBackground(roundRect(Color.WHITE, 0, 14));
        LinearLayout.LayoutParams totalParams = new LinearLayout.LayoutParams(-1, -2);
        totalParams.setMargins(dp(16), dp(4), dp(16), dp(10));
        totalView.setLayoutParams(totalParams);
        root.addView(totalView);

        ScrollView scroll = new ScrollView(this);
        recordsContainer = new LinearLayout(this);
        recordsContainer.setOrientation(LinearLayout.VERTICAL);
        recordsContainer.setPadding(dp(16), 0, dp(16), dp(12));
        scroll.addView(recordsContainer);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout nav = new LinearLayout(this);
        nav.setPadding(dp(12), dp(9), dp(12), dp(9));
        nav.setBackgroundColor(Color.WHITE);
        incomeNav = navButton("收入");
        expenseNav = navButton("支出");
        balanceNav = navButton("余额");
        incomeNav.setOnClickListener(v -> switchDirection(INCOME));
        expenseNav.setOnClickListener(v -> switchDirection(EXPENSE));
        balanceNav.setOnClickListener(v -> switchDirection(BALANCE));
        nav.addView(incomeNav, new LinearLayout.LayoutParams(0, dp(50), 1));
        nav.addView(expenseNav, new LinearLayout.LayoutParams(0, dp(50), 1));
        nav.addView(balanceNav, new LinearLayout.LayoutParams(0, dp(50), 1));
        root.addView(nav);
        setContentView(root);
        updateNavSelection();

        View.OnClickListener dateListener = v -> chooseDate((EditText) v);
        startDate.setOnClickListener(dateListener);
        endDate.setOnClickListener(dateListener);
        typeFilter.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) { refresh(); }
            @Override public void onNothingSelected(android.widget.AdapterView<?> p) { }
        });
    }

    private void switchDirection(int next) {
        direction = next;
        titleView.setText(next == INCOME ? "收入" : next == EXPENSE ? "支出" : "余额");
        boolean balanceTab = next == BALANCE;
        filters.setVisibility(balanceTab ? View.GONE : View.VISIBLE);
        totalView.setVisibility(balanceTab ? View.GONE : View.VISIBLE);
        updateNavSelection();
        refresh();
    }

    private void updateNavSelection() {
        if (incomeNav == null) return;
        incomeNav.setTextColor(direction == INCOME ? BLUE : MUTED);
        expenseNav.setTextColor(direction == EXPENSE ? RED : MUTED);
        balanceNav.setTextColor(direction == BALANCE ? GREEN : MUTED);
        incomeNav.setBackground(roundRect(direction == INCOME ? Color.rgb(235, 241, 255) : Color.TRANSPARENT, 0, 12));
        expenseNav.setBackground(roundRect(direction == EXPENSE ? Color.rgb(255, 239, 239) : Color.TRANSPARENT, 0, 12));
        balanceNav.setBackground(roundRect(direction == BALANCE ? Color.rgb(230, 244, 238) : Color.TRANSPARENT, 0, 12));
    }

    private EditText dateField(String hint) {
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setTextSize(14);
        field.setSingleLine();
        field.setFocusable(false);
        field.setPadding(dp(12), 0, dp(12), 0);
        field.setBackground(roundRect(Color.WHITE, Color.rgb(226, 230, 239), 10));
        return field;
    }

    private Button actionButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(14);
        button.setTextColor(BLUE);
        button.setAllCaps(false);
        button.setMinHeight(0);
        button.setMinWidth(0);
        button.setPadding(dp(10), 0, dp(10), 0);
        button.setBackground(roundRect(Color.rgb(235, 241, 255), 0, 10));
        return button;
    }

    private Button navButton(String text) {
        Button button = actionButton(text);
        button.setTextSize(16);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        return button;
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private void loadTypes() {
        types = db.getTypes();
        List<String> names = new ArrayList<>();
        names.add("全部类型");
        for (TypeItem type : types) names.add(type.name);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names);
        typeFilter.setAdapter(adapter);
    }

    private void refresh() {
        if (recordsContainer == null) return;
        if (direction == BALANCE) { refreshBalance(); return; }
        String selectedTypeId = null;
        if (typeFilter != null && typeFilter.getSelectedItemPosition() > 0 && typeFilter.getSelectedItemPosition() - 1 < types.size()) {
            selectedTypeId = types.get(typeFilter.getSelectedItemPosition() - 1).id;
        }
        List<RecordItem> records = db.getRecords(direction, selectedTypeId, startDate == null ? "" : startDate.getText().toString(), endDate == null ? "" : endDate.getText().toString());
        BigDecimal total = BigDecimal.ZERO;
        recordsContainer.removeAllViews();
        for (RecordItem record : records) {
            total = total.add(record.amount);
            recordsContainer.addView(recordView(record));
        }
        totalView.setText("合计  ¥" + total.setScale(2, BigDecimal.ROUND_HALF_UP).toPlainString());
        if (records.isEmpty()) {
            TextView empty = label("还没有记录，点击右上角 ＋ 添加一笔", 15, MUTED, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, dp(60), 0, dp(60));
            recordsContainer.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private void refreshBalance() {
        recordsContainer.removeAllViews();
        BalanceConfig config = db.getBalanceConfig();
        long from = config == null ? 0 : dayStartOf(config.date);
        BigDecimal initial = config == null ? BigDecimal.ZERO : config.amount;
        BigDecimal income = db.sumByDirection(INCOME, from);
        BigDecimal expense = db.sumByDirection(EXPENSE, from);
        BigDecimal current = initial.add(income).subtract(expense);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(20), dp(20), dp(12));
        card.setBackground(roundRect(Color.WHITE, Color.rgb(232, 235, 242), 14));
        recordsContainer.addView(card, new LinearLayout.LayoutParams(-1, -2));

        card.addView(label("当前余额", 14, MUTED, false));
        TextView currentView = label("¥" + money(current), 32, current.signum() < 0 ? RED : GREEN, true);
        currentView.setPadding(0, dp(4), 0, dp(14));
        card.addView(currentView);

        card.addView(divider(), new LinearLayout.LayoutParams(-1, 1));
        card.addView(infoRow("初始余额", "¥" + money(initial), TEXT));
        card.addView(infoRow("起始日期", config == null ? "未设置" : config.date, TEXT));
        card.addView(divider(), new LinearLayout.LayoutParams(-1, 1));
        card.addView(infoRow("区间收入", "+ ¥" + money(income), BLUE));
        card.addView(infoRow("区间支出", "- ¥" + money(expense), RED));

        Button edit = actionButton(config == null ? "设置初始余额" : "修改初始余额");
        LinearLayout.LayoutParams editParams = new LinearLayout.LayoutParams(-1, dp(46));
        editParams.topMargin = dp(12);
        edit.setOnClickListener(v -> showBalanceDialog(config));
        recordsContainer.addView(edit, editParams);

        TextView note = label("当前余额 = 初始余额 + 起始日期后的收入 − 支出", 12, MUTED, false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, dp(12), 0, dp(8));
        recordsContainer.addView(note, new LinearLayout.LayoutParams(-1, -2));
    }

    private String money(BigDecimal value) {
        return value.setScale(2, BigDecimal.ROUND_HALF_UP).toPlainString();
    }

    private View divider() {
        View view = new View(this);
        view.setBackgroundColor(Color.rgb(238, 241, 247));
        return view;
    }

    private LinearLayout infoRow(String name, String value, int color) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(10), 0, dp(10));
        row.addView(label(name, 14, MUTED, false), new LinearLayout.LayoutParams(0, -2, 1));
        TextView valueView = label(value, 15, color, true);
        valueView.setGravity(Gravity.END);
        row.addView(valueView, new LinearLayout.LayoutParams(0, -2, 1));
        return row;
    }

    private long dayStartOf(String value) {
        try { return dateFormat.parse(value).getTime(); } catch (Exception e) { return 0; }
    }

    private void showBalanceDialog(BalanceConfig config) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(22), dp(4), dp(22), 0);

        EditText amount = new EditText(this);
        amount.setHint("初始余额（可为负数）");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        amount.setSingleLine();
        if (config != null) amount.setText(config.amount.toPlainString());
        form.addView(amount, new LinearLayout.LayoutParams(-1, dp(52)));

        EditText date = new EditText(this);
        date.setHint("起始日期");
        date.setFocusable(false);
        date.setText(config == null ? dateFormat.format(new Date()) : config.date);
        form.addView(date, new LinearLayout.LayoutParams(-1, dp(52)));
        date.setOnClickListener(v -> {
            Calendar initial = Calendar.getInstance();
            try { initial.setTime(dateFormat.parse(date.getText().toString())); } catch (Exception ignored) { }
            DatePickerDialog picker = new DatePickerDialog(this, (view, year, month, day) -> {
                Calendar chosen = Calendar.getInstance();
                chosen.set(year, month, day);
                date.setText(dateFormat.format(chosen.getTime()));
            }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH), initial.get(Calendar.DAY_OF_MONTH));
            picker.show();
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(config == null ? "设置初始余额" : "修改初始余额")
                .setView(form)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", null)
                .create();
        dialog.setOnShowListener(v -> {
            styleDialogButtons(dialog);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
                String text = amount.getText().toString().trim();
                if (text.isEmpty()) { amount.setError("请输入初始余额"); return; }
                BigDecimal value;
                try { value = new BigDecimal(text); } catch (NumberFormatException ex) { amount.setError("金额格式不正确"); return; }
                if (value.scale() > 2) { amount.setError("最多两位小数"); return; }
                String dateText = date.getText().toString().trim();
                if (dateText.isEmpty()) { Toast.makeText(this, "请选择起始日期", Toast.LENGTH_SHORT).show(); return; }
                db.saveBalanceConfig(value, dateText);
                dialog.dismiss();
                refresh();
            });
        });
        dialog.show();
    }

    private View recordView(RecordItem record) {
        HorizontalScrollView swipe = new HorizontalScrollView(this);
        swipe.setHorizontalScrollBarEnabled(false);
        swipe.setFillViewport(true);
        swipe.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout swipeTrack = new LinearLayout(this);
        swipeTrack.setOrientation(LinearLayout.HORIZONTAL);
        int viewportWidth = getResources().getDisplayMetrics().widthPixels - dp(32);
        int actionsWidth = dp(132);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(12), dp(10), dp(10));
        card.setBackground(roundRect(Color.WHITE, Color.rgb(232, 235, 242), 14));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(viewportWidth, -2);
        cardParams.bottomMargin = dp(8);
        card.setLayoutParams(cardParams);

        LinearLayout first = new LinearLayout(this);
        first.setGravity(Gravity.CENTER_VERTICAL);
        TextView amount = label((direction == INCOME ? "+ ¥" : "- ¥") + record.amount.setScale(2, BigDecimal.ROUND_HALF_UP).toPlainString(), 19, direction == INCOME ? BLUE : RED, true);
        first.addView(amount, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(first);

        TextView metadata = label(record.typeName + "   " + timeFormat.format(new Date(record.createdAt)), 13, MUTED, false);
        metadata.setPadding(0, dp(4), 0, 0);
        card.addView(metadata);
        if (!record.event.isEmpty()) {
            TextView event = label(record.event, 15, TEXT, false);
            event.setPadding(0, dp(7), 0, 0);
            card.addView(event);
        }
        swipeTrack.addView(card);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER);
        actions.setPadding(dp(8), dp(8), dp(8), dp(8));
        actions.setBackground(roundRect(Color.rgb(238, 242, 249), 0, 14));
        ImageButton edit = iconButton(R.drawable.ic_edit, "编辑记录", BLUE, Color.rgb(235, 241, 255));
        edit.setOnClickListener(v -> { swipe.smoothScrollTo(0, 0); showRecordDialog(record); });
        ImageButton delete = iconButton(R.drawable.ic_delete, "删除记录", RED, Color.rgb(255, 239, 239));
        delete.setOnClickListener(v -> confirmDelete(record));
        actions.addView(edit, new LinearLayout.LayoutParams(dp(54), dp(54)));
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(dp(54), dp(54));
        deleteParams.leftMargin = dp(8);
        actions.addView(delete, deleteParams);
        swipeTrack.addView(actions, new LinearLayout.LayoutParams(actionsWidth, -1));
        swipeTrack.setLayoutParams(new ViewGroup.LayoutParams(viewportWidth + actionsWidth, -2));
        swipe.addView(swipeTrack, new ViewGroup.LayoutParams(viewportWidth + actionsWidth, -2));
        LinearLayout.LayoutParams swipeParams = new LinearLayout.LayoutParams(-1, -2);
        swipeParams.bottomMargin = dp(8);
        swipe.setLayoutParams(swipeParams);
        return swipe;
    }

    private ImageButton iconButton(int icon, String description, int color, int background) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(icon);
        button.setColorFilter(color);
        button.setContentDescription(description);
        button.setScaleType(ImageButton.ScaleType.CENTER);
        button.setPadding(0, 0, 0, 0);
        button.setBackground(roundRect(background, 0, 14));
        return button;
    }

    private GradientDrawable roundRect(int fill, int stroke, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radius));
        if (stroke != 0) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private void showRecordDialog(RecordItem editing) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(22), dp(4), dp(22), 0);
        EditText amount = new EditText(this);
        amount.setHint("金额");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amount.setSingleLine();
        form.addView(amount, new LinearLayout.LayoutParams(-1, dp(52)));
        Spinner type = new Spinner(this);
        List<String> typeNames = new ArrayList<>();
        for (TypeItem item : types) typeNames.add(item.name);
        if (typeNames.isEmpty()) typeNames.add("其他");
        type.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, typeNames));
        form.addView(type, new LinearLayout.LayoutParams(-1, dp(52)));
        EditText event = new EditText(this);
        event.setHint("事件/备注（可选）");
        event.setSingleLine(false);
        event.setMinLines(2);
        form.addView(event, new LinearLayout.LayoutParams(-1, dp(76)));
        if (editing != null) {
            amount.setText(editing.amount.toPlainString());
            event.setText(editing.event);
            for (int i = 0; i < types.size(); i++) if (types.get(i).id.equals(editing.typeId)) { type.setSelection(i); break; }
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(editing == null ? (direction == INCOME ? "新增收入" : "新增支出") : "编辑记录")
                .setView(form)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", null)
                .create();
        dialog.setOnShowListener(v -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            String amountText = amount.getText().toString().trim();
            if (amountText.isEmpty()) { amount.setError("请输入金额"); return; }
            BigDecimal value;
            try { value = new BigDecimal(amountText); } catch (NumberFormatException ex) { amount.setError("金额格式不正确"); return; }
            if (value.signum() < 0 || value.scale() > 2) { amount.setError("请输入非负金额，最多两位小数"); return; }
            if (types.isEmpty()) { Toast.makeText(this, "请先新增一个类型", Toast.LENGTH_SHORT).show(); return; }
            TypeItem chosen = types.get(type.getSelectedItemPosition());
            if (editing == null) db.insertRecord(direction, chosen.id, chosen.name, value, event.getText().toString().trim(), System.currentTimeMillis());
            else db.updateRecord(editing.id, chosen.id, chosen.name, value, event.getText().toString().trim());
            dialog.dismiss(); refresh();
        }));
        dialog.show();
    }

    private void chooseDate(EditText target) {
        Calendar now = Calendar.getInstance();
        DatePickerDialog picker = new DatePickerDialog(this, (view, year, month, day) -> {
            Calendar chosen = Calendar.getInstance(); chosen.set(year, month, day);
            target.setText(dateFormat.format(chosen.getTime())); refresh();
        }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH));
        picker.show();
    }

    private void confirmDelete(RecordItem record) {
        new AlertDialog.Builder(this).setTitle("删除记录？").setMessage("删除后无法恢复。").setNegativeButton("取消", null).setPositiveButton("删除", (d, w) -> { db.deleteRecord(record.id); refresh(); }).show();
    }

    private void showTypeManager() {
        loadTypes();
        LinearLayout list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL); list.setPadding(dp(20), 0, dp(20), 0);
        Button add = actionButton("＋ 新增类型"); list.addView(add, new LinearLayout.LayoutParams(-1, dp(48)));
        final AlertDialog[] managerHolder = new AlertDialog[1];
        for (TypeItem item : types) {
            LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(label(item.name, 16, TEXT, false), new LinearLayout.LayoutParams(0, dp(48), 1));
            ImageButton edit = iconButton(R.drawable.ic_edit, "修改类型", BLUE, Color.rgb(235, 241, 255)); edit.setOnClickListener(v -> { managerHolder[0].dismiss(); showTypeEditor(item, managerHolder[0]); });
            ImageButton delete = iconButton(R.drawable.ic_delete, "删除类型", RED, Color.rgb(255, 239, 239));
            delete.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("删除类型？")
                    .setMessage("历史记录会保留原类型名称。")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("删除", (dialog, which) -> { managerHolder[0].dismiss(); db.deleteType(item.id); loadTypes(); refresh(); showTypeManager(); })
                    .show());
            row.addView(edit, new LinearLayout.LayoutParams(dp(52), dp(44))); row.addView(delete, new LinearLayout.LayoutParams(dp(52), dp(44))); list.addView(row);
        }
        add.setOnClickListener(v -> { managerHolder[0].dismiss(); showTypeEditor(null, managerHolder[0]); });
        AlertDialog manager = new AlertDialog.Builder(this).setTitle("类型管理").setView(list).setPositiveButton("完成", null).create();
        managerHolder[0] = manager;
        manager.setOnShowListener(v -> styleDialogButtons(manager));
        manager.show();
    }

    private void showTypeEditor(TypeItem editing, AlertDialog ignored) {
        EditText input = new EditText(this); input.setHint("类型名称"); input.setSingleLine(); if (editing != null) input.setText(editing.name);
        input.setPadding(dp(14), 0, dp(14), 0);
        input.setBackground(roundRect(Color.WHITE, Color.rgb(226, 230, 239), 10));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(editing == null ? "新增类型" : "修改类型").setView(input).setNegativeButton("取消", null).setPositiveButton("保存", null).create();
        dialog.setOnShowListener(v -> {
            styleDialogButtons(dialog);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
                String name = input.getText().toString().trim();
                if (name.isEmpty()) { input.setError("请输入类型名称"); return; }
                if (editing == null) db.insertType(name); else db.renameType(editing.id, name);
                dialog.dismiss();
                loadTypes();
                refresh();
                showTypeManager();
            });
        });
        dialog.show();
    }

    private void styleDialogButtons(AlertDialog dialog) {
        Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        Button negative = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
        if (positive != null) { positive.setTextColor(BLUE); positive.setAllCaps(false); }
        if (negative != null) { negative.setTextColor(MUTED); negative.setAllCaps(false); }
    }

    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }

    private static class TypeItem { String id, name; TypeItem(String id, String name) { this.id = id; this.name = name; } }
    private static class RecordItem { String id, typeId, typeName, event; BigDecimal amount; long createdAt; }
    private static class BalanceConfig { BigDecimal amount; String date; BalanceConfig(BigDecimal amount, String date) { this.amount = amount; this.date = date; } }

    private static class LedgerDb extends SQLiteOpenHelper {
        LedgerDb(Context context) { super(context, "ledger.db", null, 2); }
        @Override public void onCreate(SQLiteDatabase db) {
            db.execSQL("CREATE TABLE types (id TEXT PRIMARY KEY, name TEXT NOT NULL UNIQUE, created_at INTEGER NOT NULL)");
            db.execSQL("CREATE TABLE records (id TEXT PRIMARY KEY, direction INTEGER NOT NULL, type_id TEXT, type_name TEXT NOT NULL, amount TEXT NOT NULL, event TEXT NOT NULL, created_at INTEGER NOT NULL)");
            db.execSQL("CREATE TABLE balance_config (config_key TEXT PRIMARY KEY, amount TEXT NOT NULL, date TEXT NOT NULL)");
            ContentValues value = new ContentValues(); value.put("id", "default-other"); value.put("name", "其他"); value.put("created_at", System.currentTimeMillis()); db.insert("types", null, value);
        }
        @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
            db.execSQL("CREATE TABLE IF NOT EXISTS balance_config (config_key TEXT PRIMARY KEY, amount TEXT NOT NULL, date TEXT NOT NULL)");
        }
        BalanceConfig getBalanceConfig() {
            Cursor c = getReadableDatabase().query("balance_config", new String[]{"amount", "date"}, "config_key=?", new String[]{"initial"}, null, null, null);
            try { if (c.moveToFirst()) return new BalanceConfig(new BigDecimal(c.getString(0)), c.getString(1)); }
            finally { c.close(); }
            return null;
        }
        void saveBalanceConfig(BigDecimal amount, String date) {
            ContentValues v = new ContentValues();
            v.put("config_key", "initial");
            v.put("amount", amount.toPlainString());
            v.put("date", date);
            getWritableDatabase().insertWithOnConflict("balance_config", null, v, SQLiteDatabase.CONFLICT_REPLACE);
        }
        BigDecimal sumByDirection(int direction, long from) {
            Cursor c = getReadableDatabase().query("records", new String[]{"amount"}, "direction=? AND created_at>=?", new String[]{String.valueOf(direction), String.valueOf(from)}, null, null, null);
            BigDecimal total = BigDecimal.ZERO;
            try { while (c.moveToNext()) total = total.add(new BigDecimal(c.getString(0))); } finally { c.close(); }
            return total;
        }
        List<TypeItem> getTypes() { List<TypeItem> result = new ArrayList<>(); Cursor c = getReadableDatabase().query("types", new String[]{"id", "name"}, null, null, null, null, "created_at ASC"); try { while (c.moveToNext()) result.add(new TypeItem(c.getString(0), c.getString(1))); } finally { c.close(); } return result; }
        void insertType(String name) { ContentValues v = new ContentValues(); v.put("id", java.util.UUID.randomUUID().toString()); v.put("name", name); v.put("created_at", System.currentTimeMillis()); getWritableDatabase().insert("types", null, v); }
        void renameType(String id, String name) { ContentValues v = new ContentValues(); v.put("name", name); getWritableDatabase().update("types", v, "id=?", new String[]{id}); }
        void deleteType(String id) { getWritableDatabase().delete("types", "id=?", new String[]{id}); ContentValues v = new ContentValues(); v.putNull("type_id"); getWritableDatabase().update("records", v, "type_id=?", new String[]{id}); }
        void insertRecord(int direction, String typeId, String typeName, BigDecimal amount, String event, long createdAt) { ContentValues v = recordValues(java.util.UUID.randomUUID().toString(), direction, typeId, typeName, amount, event, createdAt); getWritableDatabase().insert("records", null, v); }
        void updateRecord(String id, String typeId, String typeName, BigDecimal amount, String event) { ContentValues v = new ContentValues(); v.put("type_id", typeId); v.put("type_name", typeName); v.put("amount", amount.toPlainString()); v.put("event", event); getWritableDatabase().update("records", v, "id=?", new String[]{id}); }
        void deleteRecord(String id) { getWritableDatabase().delete("records", "id=?", new String[]{id}); }
        private ContentValues recordValues(String id, int direction, String typeId, String typeName, BigDecimal amount, String event, long createdAt) { ContentValues v = new ContentValues(); v.put("id", id); v.put("direction", direction); v.put("type_id", typeId); v.put("type_name", typeName); v.put("amount", amount.toPlainString()); v.put("event", event); v.put("created_at", createdAt); return v; }
        List<RecordItem> getRecords(int direction, String typeId, String start, String end) {
            List<RecordItem> result = new ArrayList<>(); StringBuilder where = new StringBuilder("direction=?"); List<String> args = new ArrayList<>(); args.add(String.valueOf(direction));
            if (typeId != null) { where.append(" AND type_id=?"); args.add(typeId); }
            if (start != null && !start.isEmpty()) { where.append(" AND created_at>=?"); args.add(String.valueOf(dayStart(start))); }
            if (end != null && !end.isEmpty()) { where.append(" AND created_at<?"); args.add(String.valueOf(dayStart(addDays(end, 1)))); }
            Cursor c = getReadableDatabase().query("records", null, where.toString(), args.toArray(new String[0]), null, null, "created_at DESC");
            try { while (c.moveToNext()) { RecordItem item = new RecordItem(); item.id = c.getString(c.getColumnIndexOrThrow("id")); item.typeId = c.getString(c.getColumnIndexOrThrow("type_id")); item.typeName = c.getString(c.getColumnIndexOrThrow("type_name")); item.amount = new BigDecimal(c.getString(c.getColumnIndexOrThrow("amount"))); item.event = c.getString(c.getColumnIndexOrThrow("event")); item.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at")); result.add(item); } } finally { c.close(); } return result;
        }
        private long dayStart(String value) { try { return new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(value).getTime(); } catch (Exception e) { return 0; } }
        private String addDays(String value, int days) { try { Calendar c = Calendar.getInstance(); c.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(value)); c.add(Calendar.DAY_OF_MONTH, days); return new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(c.getTime()); } catch (Exception e) { return value; } }
    }
}
