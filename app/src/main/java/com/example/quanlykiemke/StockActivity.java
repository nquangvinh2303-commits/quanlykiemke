package com.example.quanlykiemke;

import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AlertDialog;

import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.util.ArrayList;
import java.util.List;

/** Lập phiếu nhập kho hoặc xuất kho (dùng chung một màn hình). */
public class StockActivity extends BaseActivity {

    public static final String EXTRA_IMPORT = "is_import";

    private boolean isImport;

    private Spinner spnProduct;
    private EditText edtQty, edtPrice, edtNote;
    private TextView tvTotal;

    private final List<Product> products = new ArrayList<>();
    private final List<DatabaseHelper.Line> lines = new ArrayList<>();
    private final List<String> lineTexts = new ArrayList<>();
    private ArrayAdapter<String> lineAdapter;

    private ActivityResultLauncher<ScanOptions> scanLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stock);
        hideActionBar();

        scanLauncher = registerForActivityResult(new ScanContract(), result -> {
            if (result.getContents() != null) {
                selectByCode(result.getContents().trim());
            }
        });

        if (!ensureLogin()) return;

        isImport = getIntent().getBooleanExtra(EXTRA_IMPORT, true);

        spnProduct = findViewById(R.id.spnProduct);
        edtQty = findViewById(R.id.edtQty);
        edtPrice = findViewById(R.id.edtPrice);
        edtNote = findViewById(R.id.edtNote);
        tvTotal = findViewById(R.id.tvTotal);

        ((TextView) findViewById(R.id.tvTitle))
                .setText(isImport ? "NHẬP KHO" : "XUẤT KHO");
        ((Button) findViewById(R.id.btnSave))
                .setText(isImport ? "LƯU PHIẾU NHẬP" : "LƯU PHIẾU XUẤT");

        lineAdapter = new ArrayAdapter<>(this, R.layout.item_text, lineTexts);
        ListView lvLines = findViewById(R.id.lvLines);
        lvLines.setAdapter(lineAdapter);
        lvLines.setOnItemClickListener((parent, view, position, id) ->
                new AlertDialog.Builder(this)
                        .setTitle("Xóa dòng")
                        .setMessage("Bỏ dòng này khỏi phiếu?")
                        .setPositiveButton("Xóa", (d, w) -> {
                            lines.remove(position);
                            refreshLines();
                        })
                        .setNegativeButton("Hủy", null)
                        .show());

        spnProduct.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view,
                                       int position, long id) {
                if (position >= 0 && position < products.size()) {
                    edtPrice.setText(plainNumber(products.get(position).price));
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnAddLine).setOnClickListener(v -> addLine());
        findViewById(R.id.btnSave).setOnClickListener(v -> saveReceipt());
        findViewById(R.id.btnHistory).setOnClickListener(v -> showHistory());
        findViewById(R.id.btnScan).setOnClickListener(v -> {
            ScanOptions options = new ScanOptions();
            options.setPrompt("Quét mã vạch sản phẩm");
            options.setBeepEnabled(true);
            options.setOrientationLocked(false);
            scanLauncher.launch(options);
        });

        loadProducts();
        refreshLines();
    }

    private void loadProducts() {
        products.clear();
        products.addAll(db.queryProducts("", 0, 0, "name"));

        List<String> labels = new ArrayList<>();
        for (Product p : products) {
            labels.add(p.code + " - " + p.name + " (tồn: " + p.quantity + ")");
        }
        bindSpinnerStrings(spnProduct, labels);

        if (products.isEmpty()) {
            toast("Chưa có hàng hóa. Hãy thêm hàng hóa trước.");
        }
    }

    private void selectByCode(String code) {
        for (int i = 0; i < products.size(); i++) {
            if (products.get(i).code.equalsIgnoreCase(code)) {
                spnProduct.setSelection(i);
                edtQty.requestFocus();
                return;
            }
        }
        toast("Không tìm thấy sản phẩm có mã: " + code);
    }

    private int qtyInCart(int productId) {
        int sum = 0;
        for (DatabaseHelper.Line l : lines) {
            if (l.productId == productId) sum += l.qty;
        }
        return sum;
    }

    private void addLine() {
        int pos = spnProduct.getSelectedItemPosition();
        if (pos < 0 || pos >= products.size()) {
            toast("Vui lòng chọn hàng hóa");
            return;
        }
        Product p = products.get(pos);

        int qty;
        double price;
        try {
            qty = Integer.parseInt(edtQty.getText().toString().trim());
            price = Double.parseDouble(edtPrice.getText().toString().trim());
        } catch (NumberFormatException e) {
            toast("Số lượng hoặc đơn giá không hợp lệ");
            return;
        }

        if (qty <= 0) {
            edtQty.setError("Số lượng phải lớn hơn 0");
            return;
        }
        if (price < 0) {
            edtPrice.setError("Đơn giá không được âm");
            return;
        }
        if (!isImport && qtyInCart(p.id) + qty > p.quantity) {
            toast("Không đủ tồn kho: " + p.name + " chỉ còn " + p.quantity);
            return;
        }

        DatabaseHelper.Line line = new DatabaseHelper.Line();
        line.productId = p.id;
        line.label = p.code + " - " + p.name;
        line.qty = qty;
        line.price = price;
        lines.add(line);

        edtQty.setText("");
        refreshLines();
    }

    private void refreshLines() {
        lineTexts.clear();
        double total = 0;
        for (DatabaseHelper.Line l : lines) {
            double amount = l.qty * l.price;
            total += amount;
            lineTexts.add(l.label + "\nSL: " + l.qty + " × " + money.format(l.price)
                    + " = " + money.format(amount));
        }
        lineAdapter.notifyDataSetChanged();
        tvTotal.setText("Tổng tiền: " + money.format(total) + " VNĐ");
    }

    private void saveReceipt() {
        if (lines.isEmpty()) {
            toast("Phiếu chưa có mặt hàng nào");
            return;
        }

        try {
            long id = db.createReceipt(isImport, lines,
                    edtNote.getText().toString().trim(), Session.userId(this));

            toast((isImport ? "Đã lưu phiếu nhập #" : "Đã lưu phiếu xuất #") + id);
            lines.clear();
            edtNote.setText("");
            loadProducts();
            refreshLines();
        } catch (Exception e) {
            toastLong("Lỗi lưu phiếu: " + e.getMessage());
        }
    }

    private void showHistory() {
        List<String> history = db.getRecentReceipts(isImport, 20);
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(isImport ? "Phiếu nhập gần đây" : "Phiếu xuất gần đây")
                .setPositiveButton("Đóng", null);

        if (history.isEmpty()) {
            builder.setMessage("Chưa có phiếu nào.");
        } else {
            builder.setItems(history.toArray(new String[0]), null);
        }
        builder.show();
    }
}
