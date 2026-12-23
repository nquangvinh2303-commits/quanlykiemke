package com.example.quanlykiemke;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.List;

/** Quản lý danh mục hàng hoặc kho (dùng chung một màn hình). */
public class CatalogActivity extends BaseActivity {

    public static final String EXTRA_WAREHOUSE = "is_warehouse";

    private boolean warehouse;

    private final List<String[]> rows = new ArrayList<>();
    private final List<String> texts = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_catalog);
        hideActionBar();

        if (!ensureLogin()) return;

        warehouse = getIntent().getBooleanExtra(EXTRA_WAREHOUSE, false);

        ((TextView) findViewById(R.id.tvTitle))
                .setText(warehouse ? "QUẢN LÝ KHO" : "DANH MỤC HÀNG");

        adapter = new ArrayAdapter<>(this, R.layout.item_text, texts);
        ListView lv = findViewById(R.id.lvCatalog);
        lv.setAdapter(adapter);
        lv.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < rows.size()) {
                showDialog(rows.get(position));
            }
        });

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnAdd).setOnClickListener(v -> showDialog(null));

        load();
    }

    private void load() {
        rows.clear();
        rows.addAll(db.getCatalog(warehouse));

        texts.clear();
        for (String[] r : rows) {
            int used = db.countProductsUsing(warehouse, Integer.parseInt(r[0]));
            texts.add(r[1]
                    + (r[2].isEmpty() ? "" : "\n" + r[2])
                    + "\n" + used + " mặt hàng");
        }
        adapter.notifyDataSetChanged();
    }

    private void showDialog(final String[] existing) {
        final boolean editing = existing != null;

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(8), dp(20), 0);

        final EditText edtName = new EditText(this);
        edtName.setHint(warehouse ? "Tên kho" : "Tên danh mục");
        edtName.setSingleLine(true);
        layout.addView(edtName);

        final EditText edtExtra = new EditText(this);
        edtExtra.setHint(warehouse ? "Địa chỉ / vị trí" : "Mô tả");
        layout.addView(edtExtra);

        if (editing) {
            edtName.setText(existing[1]);
            edtExtra.setText(existing[2]);
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle((editing ? "Sửa " : "Thêm ") + (warehouse ? "kho" : "danh mục"))
                .setView(layout)
                .setPositiveButton("Lưu", null)
                .setNegativeButton("Hủy", null);

        if (editing && Session.isAdmin(this)) {
            builder.setNeutralButton("Xóa", null);
        }

        final AlertDialog dialog = builder.create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener((View v) -> {
            String name = edtName.getText().toString().trim();
            String extra = edtExtra.getText().toString().trim();

            if (name.isEmpty()) {
                edtName.setError("Vui lòng nhập tên");
                return;
            }

            if (editing) {
                db.updateCatalog(warehouse, Integer.parseInt(existing[0]), name, extra);
            } else if (db.addCatalog(warehouse, name, extra) == -1) {
                toast("Không thể thêm");
                return;
            }
            dialog.dismiss();
            load();
        });

        if (editing && Session.isAdmin(this)) {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener((View v) -> {
                int id = Integer.parseInt(existing[0]);
                int used = db.countProductsUsing(warehouse, id);
                if (used > 0) {
                    toastLong("Không thể xóa: còn " + used
                            + " mặt hàng đang dùng. Hãy chuyển các mặt hàng sang mục khác trước.");
                    return;
                }
                new AlertDialog.Builder(this)
                        .setTitle("Xác nhận xóa")
                        .setMessage("Xóa \"" + existing[1] + "\"?")
                        .setPositiveButton("Xóa", (d, w) -> {
                            db.deleteCatalog(warehouse, id);
                            dialog.dismiss();
                            load();
                        })
                        .setNegativeButton("Hủy", null)
                        .show();
            });
        }
    }
}
