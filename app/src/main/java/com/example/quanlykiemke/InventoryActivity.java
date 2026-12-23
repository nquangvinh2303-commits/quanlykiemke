package com.example.quanlykiemke;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;

import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class InventoryActivity extends BaseActivity {

    /** Một dòng kiểm kê: sản phẩm + số thực tế + ghi chú. */
    private static class Row {
        Product product;
        int actual = -1;      // -1 = chưa nhập
        String note = "";
    }

    private static final String PREF = "inventory_draft";
    private static final String KEY_DRAFT = "draft";

    private final List<Row> allRows = new ArrayList<>();
    private final List<Row> visibleRows = new ArrayList<>();

    private RowAdapter adapter;
    private Spinner spnWarehouse, spnCategory;
    private EditText edtSearch;
    private TextView tvStatus;
    private CheckBox cbAdjust;

    private ActivityResultLauncher<ScanOptions> scanLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_inventory);
        hideActionBar();

        scanLauncher = registerForActivityResult(new ScanContract(), result -> {
            if (result.getContents() != null) {
                handleScanned(result.getContents().trim());
            }
        });

        if (!ensureLogin()) return;

        spnWarehouse = findViewById(R.id.spnWarehouse);
        spnCategory = findViewById(R.id.spnCategory);
        edtSearch = findViewById(R.id.edtSearch);
        tvStatus = findViewById(R.id.tvInventoryStatus);
        cbAdjust = findViewById(R.id.cbAdjust);
        ListView lvInventory = findViewById(R.id.lvInventory);

        adapter = new RowAdapter();
        lvInventory.setAdapter(adapter);
        lvInventory.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < visibleRows.size()) {
                enterActual(visibleRows.get(position));
            }
        });

        bindSpinner(spnWarehouse, withFirst(db.getWarehouses(), 0, "Tất cả kho"));
        bindSpinner(spnCategory, withFirst(db.getCategories(), 0, "Tất cả danh mục"));

        loadProducts();
        restoreDraft();
        applyFilter();

        AdapterView.OnItemSelectedListener onFilter =
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(AdapterView<?> parent, View view,
                                               int position, long id) {
                        applyFilter();
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {
                    }
                };
        spnWarehouse.setOnItemSelectedListener(onFilter);
        spnCategory.setOnItemSelectedListener(onFilter);

        edtSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                applyFilter();
            }
        });

        findViewById(R.id.btnBack).setOnClickListener(v -> goToDashboard());
        findViewById(R.id.btnSaveInventory).setOnClickListener(v -> onSaveClicked());
        findViewById(R.id.btnReset).setOnClickListener(v -> confirmReset());
        findViewById(R.id.btnScan).setOnClickListener(v -> {
            ScanOptions options = new ScanOptions();
            options.setPrompt("Quét mã vạch của sản phẩm cần kiểm");
            options.setBeepEnabled(true);
            options.setOrientationLocked(false);
            scanLauncher.launch(options);
        });
    }

    // =====================================================================
    // DỮ LIỆU
    // =====================================================================

    private void loadProducts() {
        allRows.clear();
        for (Product p : db.queryProducts("", 0, 0, "name")) {
            Row r = new Row();
            r.product = p;
            allRows.add(r);
        }
    }

    private void applyFilter() {
        if (db == null) return;

        int whId = selectedOptionId(spnWarehouse);
        int catId = selectedOptionId(spnCategory);
        String kw = edtSearch.getText().toString().trim().toLowerCase(Locale.getDefault());

        visibleRows.clear();
        for (Row r : allRows) {
            Product p = r.product;
            if (whId > 0 && p.warehouseId != whId) continue;
            if (catId > 0 && p.categoryId != catId) continue;
            if (!kw.isEmpty()
                    && !p.code.toLowerCase(Locale.getDefault()).contains(kw)
                    && !p.name.toLowerCase(Locale.getDefault()).contains(kw)) continue;
            visibleRows.add(r);
        }

        adapter.notifyDataSetChanged();
        updateStatus();
    }

    private int countEntered() {
        int n = 0;
        for (Row r : allRows) if (r.actual >= 0) n++;
        return n;
    }

    private void updateStatus() {
        String text = "Đã kiểm kê: " + countEntered() + "/" + allRows.size() + " sản phẩm";
        if (visibleRows.size() != allRows.size()) {
            text += " (đang hiển thị " + visibleRows.size() + ")";
        }
        tvStatus.setText(text);
    }

    // =====================================================================
    // BẢN NHÁP
    // =====================================================================

    private SharedPreferences draftPrefs() {
        return getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    private void saveDraft() {
        JSONObject obj = new JSONObject();
        try {
            for (Row r : allRows) {
                if (r.actual >= 0) {
                    JSONObject o = new JSONObject();
                    o.put("a", r.actual);
                    o.put("n", r.note);
                    obj.put(String.valueOf(r.product.id), o);
                }
            }
        } catch (JSONException ignored) {
        }

        SharedPreferences.Editor editor = draftPrefs().edit();
        if (obj.length() == 0) {
            editor.remove(KEY_DRAFT);
        } else {
            editor.putString(KEY_DRAFT, obj.toString());
        }
        editor.apply();
    }

    private void restoreDraft() {
        String json = draftPrefs().getString(KEY_DRAFT, null);
        if (json == null) return;

        try {
            JSONObject obj = new JSONObject(json);
            int restored = 0;
            for (Row r : allRows) {
                JSONObject o = obj.optJSONObject(String.valueOf(r.product.id));
                if (o != null) {
                    r.actual = o.optInt("a", -1);
                    r.note = o.optString("n", "");
                    if (r.actual >= 0) restored++;
                }
            }
            if (restored > 0) {
                toast("Đã khôi phục bản nháp: " + restored + " sản phẩm");
            }
        } catch (JSONException ignored) {
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (db != null) {
            saveDraft();
        }
    }

    // =====================================================================
    // NHẬP SỐ LƯỢNG THỰC TẾ
    // =====================================================================

    private void handleScanned(String code) {
        Row found = null;
        for (Row r : allRows) {
            if (r.product.code.equalsIgnoreCase(code)) {
                found = r;
                break;
            }
        }

        if (found == null) {
            toast("Không tìm thấy sản phẩm có mã: " + code);
            return;
        }

        if (!visibleRows.contains(found)) {
            spnWarehouse.setSelection(0);
            spnCategory.setSelection(0);
            edtSearch.setText("");
            applyFilter();
        }
        enterActual(found);
    }

    private void enterActual(final Row row) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(8), dp(20), 0);

        final EditText qty = new EditText(this);
        qty.setInputType(InputType.TYPE_CLASS_NUMBER);
        qty.setHint("Số lượng thực tế");
        if (row.actual >= 0) qty.setText(String.valueOf(row.actual));
        layout.addView(qty);

        final EditText note = new EditText(this);
        note.setHint("Ghi chú / lý do chênh lệch (không bắt buộc)");
        note.setText(row.note);
        layout.addView(note);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(row.product.code + " - " + row.product.name)
                .setMessage("Số lượng hệ thống: " + row.product.quantity
                        + " " + row.product.unit)
                .setView(layout)
                .setPositiveButton("Xác nhận", null)
                .setNeutralButton("Bỏ nhập", (d, w) -> {
                    row.actual = -1;
                    row.note = "";
                    applyFilter();
                })
                .setNegativeButton("Hủy", null)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        dialog.show();
        qty.requestFocus();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = qty.getText().toString().trim();
            if (value.isEmpty()) {
                qty.setError("Vui lòng nhập số lượng thực tế");
                return;
            }

            int actual;
            try {
                actual = Integer.parseInt(value);
            } catch (NumberFormatException e) {
                qty.setError("Số lượng không hợp lệ");
                return;
            }
            if (actual < 0) {
                qty.setError("Số lượng không được âm");
                return;
            }

            row.actual = actual;
            row.note = note.getText().toString().trim();
            dialog.dismiss();
            applyFilter();
        });
    }

    // =====================================================================
    // LƯU PHIẾU
    // =====================================================================

    private void onSaveClicked() {
        final List<Row> entered = new ArrayList<>();
        int differences = 0;
        for (Row r : allRows) {
            if (r.actual >= 0) {
                entered.add(r);
                if (r.actual != r.product.quantity) differences++;
            }
        }

        if (entered.isEmpty()) {
            toast("Chưa nhập số lượng thực tế cho sản phẩm nào");
            return;
        }

        final boolean adjust = cbAdjust.isChecked();
        int remaining = allRows.size() - entered.size();

        StringBuilder msg = new StringBuilder();
        msg.append("Lưu phiếu kiểm kê cho ").append(entered.size())
                .append(" sản phẩm (").append(differences).append(" có chênh lệch).");
        if (remaining > 0) {
            msg.append("\n").append(remaining)
                    .append(" sản phẩm chưa kiểm sẽ không nằm trong phiếu này.");
        }
        msg.append(adjust
                ? "\nTồn kho sẽ được cập nhật theo số lượng thực tế."
                : "\nTồn kho sẽ KHÔNG bị thay đổi.");

        new AlertDialog.Builder(this)
                .setTitle("Xác nhận lưu phiếu")
                .setMessage(msg.toString())
                .setPositiveButton("Lưu", (d, w) -> doSave(entered, adjust))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void doSave(List<Row> entered, boolean adjust) {
        List<DatabaseHelper.CheckLine> lines = new ArrayList<>();
        for (Row r : entered) {
            DatabaseHelper.CheckLine l = new DatabaseHelper.CheckLine();
            l.productId = r.product.id;
            l.system = r.product.quantity;
            l.actual = r.actual;
            l.note = r.note;
            lines.add(l);
        }

        try {
            long checkId = db.saveInventoryCheck(
                    lines,
                    "Kiểm kê " + entered.size() + "/" + allRows.size() + " sản phẩm",
                    adjust,
                    Session.userId(this));

            draftPrefs().edit().remove(KEY_DRAFT).apply();
            toast("Lưu phiếu kiểm kê thành công!");

            loadProducts();
            applyFilter();

            Intent intent = new Intent(this, CheckDetailActivity.class);
            intent.putExtra(CheckDetailActivity.EXTRA_CHECK_ID, checkId);
            startActivity(intent);

        } catch (Exception e) {
            toastLong("Lỗi lưu kiểm kê: " + e.getMessage());
        }
    }

    private void confirmReset() {
        if (countEntered() == 0) {
            toast("Chưa có số liệu nào để đặt lại");
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Đặt lại kiểm kê")
                .setMessage("Xóa toàn bộ số lượng thực tế đã nhập (kể cả bản nháp)?")
                .setPositiveButton("Đặt lại", (d, w) -> {
                    for (Row r : allRows) {
                        r.actual = -1;
                        r.note = "";
                    }
                    draftPrefs().edit().remove(KEY_DRAFT).apply();
                    applyFilter();
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    // =====================================================================
    // ADAPTER
    // =====================================================================

    private class RowAdapter extends ArrayAdapter<Row> {

        RowAdapter() {
            super(InventoryActivity.this, 0, visibleRows);
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(getContext())
                    .inflate(R.layout.item_inventory, parent, false);

            Row r = getItem(position);
            if (r == null) return v;

            TextView tvTitle = v.findViewById(R.id.tvTitle);
            TextView tvDetail = v.findViewById(R.id.tvDetail);
            TextView tvNote = v.findViewById(R.id.tvNote);
            TextView tvDiff = v.findViewById(R.id.tvDiff);

            tvTitle.setText(r.product.code + " - " + r.product.name);

            String detail = "Hệ thống: " + r.product.quantity;
            if (r.actual >= 0) {
                detail += "  |  Thực tế: " + r.actual;
                int diff = r.actual - r.product.quantity;
                tvDiff.setText((diff > 0 ? "+" : "") + diff);
                tvDiff.setTextColor(getContext().getColor(
                        diff == 0 ? R.color.green
                                : (diff > 0 ? R.color.yellow : R.color.red)));
            } else {
                detail += "  |  Chưa nhập";
                tvDiff.setText("—");
                tvDiff.setTextColor(getContext().getColor(R.color.text_secondary));
            }
            tvDetail.setText(detail);

            if (r.note.isEmpty()) {
                tvNote.setVisibility(View.GONE);
            } else {
                tvNote.setVisibility(View.VISIBLE);
                tvNote.setText("Ghi chú: " + r.note);
            }
            return v;
        }
    }
}
