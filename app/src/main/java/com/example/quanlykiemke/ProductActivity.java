package com.example.quanlykiemke;

import android.database.sqlite.SQLiteConstraintException;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ProductActivity extends BaseActivity {

    private static final String[] SORT_LABELS = {
            "Sắp xếp: Mới nhất", "Sắp xếp: Tên A → Z",
            "Sắp xếp: Tồn ít → nhiều", "Sắp xếp: Tồn nhiều → ít"};
    private static final String[] SORT_KEYS = {"new", "name", "qty_asc", "qty_desc"};

    private EditText edtSearch;
    private Spinner spnFilterCategory, spnFilterWarehouse, spnSort;
    private TextView tvProductCount;
    private ListView lvProducts;

    private ProductAdapter adapter;
    private final List<Product> products = new ArrayList<>();

    // Trạng thái hộp thoại thêm/sửa
    private ImageView dlgImage;
    private String dlgImagePath;
    private EditText dlgCode;

    private boolean scanForDialog;

    private ActivityResultLauncher<String> pickImage;
    private ActivityResultLauncher<ScanOptions> scanLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_product);
        hideActionBar();

        registerLaunchers();

        if (!ensureLogin()) return;

        edtSearch = findViewById(R.id.edtSearch);
        spnFilterCategory = findViewById(R.id.spnFilterCategory);
        spnFilterWarehouse = findViewById(R.id.spnFilterWarehouse);
        spnSort = findViewById(R.id.spnSort);
        tvProductCount = findViewById(R.id.tvProductCount);
        lvProducts = findViewById(R.id.lvProducts);

        adapter = new ProductAdapter();
        lvProducts.setAdapter(adapter);
        lvProducts.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < products.size()) {
                showProductDialog(products.get(position));
            }
        });

        bindSpinner(spnFilterCategory,
                withFirst(db.getCategories(), 0, "Tất cả danh mục"));
        bindSpinner(spnFilterWarehouse,
                withFirst(db.getWarehouses(), 0, "Tất cả kho"));
        bindSpinnerStrings(spnSort, Arrays.asList(SORT_LABELS));

        AdapterView.OnItemSelectedListener reload =
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(AdapterView<?> parent, View view,
                                               int position, long id) {
                        loadProducts();
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {
                    }
                };
        spnFilterCategory.setOnItemSelectedListener(reload);
        spnFilterWarehouse.setOnItemSelectedListener(reload);
        spnSort.setOnItemSelectedListener(reload);

        findViewById(R.id.btnBack).setOnClickListener(v -> goToDashboard());
        findViewById(R.id.btnAdd).setOnClickListener(v -> showProductDialog(null));
        findViewById(R.id.btnSearch).setOnClickListener(v -> loadProducts());
        findViewById(R.id.btnScan).setOnClickListener(v -> {
            scanForDialog = false;
            startScan();
        });

        loadProducts();
    }

    private void registerLaunchers() {
        pickImage = registerForActivityResult(
                new ActivityResultContracts.GetContent(), uri -> {
                    if (uri == null || dlgImage == null) return;
                    String path = ImageUtil.saveFromUri(this, uri);
                    if (path == null) {
                        toast("Không đọc được ảnh đã chọn");
                        return;
                    }
                    dlgImagePath = path;
                    showThumb(dlgImage, path, 300);
                });

        scanLauncher = registerForActivityResult(new ScanContract(), result -> {
            String contents = result.getContents();
            if (contents == null) return;
            contents = contents.trim();

            if (scanForDialog && dlgCode != null) {
                dlgCode.setText(contents);
            } else {
                edtSearch.setText(contents);
                loadProducts();
            }
        });
    }

    private void startScan() {
        ScanOptions options = new ScanOptions();
        options.setPrompt("Đưa mã vạch / QR vào khung quét");
        options.setBeepEnabled(true);
        options.setOrientationLocked(false);
        scanLauncher.launch(options);
    }

    private void loadProducts() {
        if (db == null || adapter == null) return;

        int catId = selectedOptionId(spnFilterCategory);
        int whId = selectedOptionId(spnFilterWarehouse);
        int sortPos = Math.max(0, spnSort.getSelectedItemPosition());

        products.clear();
        products.addAll(db.queryProducts(
                edtSearch.getText().toString(), catId, whId, SORT_KEYS[sortPos]));
        adapter.notifyDataSetChanged();

        tvProductCount.setText("DANH SÁCH HÀNG HÓA (" + products.size() + ")");
    }

    private void showThumb(ImageView view, String path, int sizePx) {
        Bitmap bitmap = ImageUtil.loadThumb(path, sizePx);
        if (bitmap != null) {
            view.clearColorFilter();
            view.setScaleType(ImageView.ScaleType.CENTER_CROP);
            view.setImageBitmap(bitmap);
        } else {
            view.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            view.setImageResource(R.drawable.ic_products);
            view.setColorFilter(getColor(R.color.text_secondary));
        }
    }

    // =====================================================================
    // HỘP THOẠI THÊM / SỬA
    // =====================================================================

    private void showProductDialog(final Product existing) {
        final boolean editing = existing != null;

        View view = LayoutInflater.from(this).inflate(R.layout.dialog_product, null);
        dlgImage = view.findViewById(R.id.ivImage);
        dlgCode = view.findViewById(R.id.edtCode);
        final EditText edtName = view.findViewById(R.id.edtName);
        final EditText edtQuantity = view.findViewById(R.id.edtQuantity);
        final EditText edtUnit = view.findViewById(R.id.edtUnit);
        final EditText edtPrice = view.findViewById(R.id.edtPrice);
        final EditText edtMin = view.findViewById(R.id.edtMinStock);
        final EditText edtMax = view.findViewById(R.id.edtMaxStock);
        final Spinner spnCategory = view.findViewById(R.id.spnCategory);
        final Spinner spnWarehouse = view.findViewById(R.id.spnWarehouse);
        TextView tvQtyNote = view.findViewById(R.id.tvQtyNote);

        bindSpinner(spnCategory, withFirst(db.getCategories(), 0, "(Chưa phân loại)"));
        bindSpinner(spnWarehouse, withFirst(db.getWarehouses(), 0, "(Chưa chọn kho)"));

        dlgImagePath = null;

        if (editing) {
            dlgCode.setText(existing.code);
            edtName.setText(existing.name);
            edtQuantity.setText(String.valueOf(existing.quantity));
            edtQuantity.setEnabled(false);
            tvQtyNote.setVisibility(View.VISIBLE);
            edtUnit.setText(existing.unit);
            edtPrice.setText(plainNumber(existing.price));
            edtMin.setText(String.valueOf(existing.minStock));
            edtMax.setText(String.valueOf(existing.maxStock));
            selectOption(spnCategory, existing.categoryId);
            selectOption(spnWarehouse, existing.warehouseId);
            showThumb(dlgImage, existing.image, 300);
        } else {
            edtUnit.setText("Cái");
            edtMin.setText("5");
            edtMax.setText("0");
            showThumb(dlgImage, null, 300);
        }

        View.OnClickListener pick = v -> pickImage.launch("image/*");
        dlgImage.setOnClickListener(pick);
        view.findViewById(R.id.tvPickImage).setOnClickListener(pick);

        view.findViewById(R.id.btnScanCode).setOnClickListener(v -> {
            scanForDialog = true;
            startScan();
        });

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(editing ? "Sửa hàng hóa" : "Thêm hàng hóa")
                .setView(view)
                .setPositiveButton("Lưu", null)
                .setNegativeButton("Hủy", null);

        if (editing && Session.isAdmin(this)) {
            builder.setNeutralButton("Xóa", null);
        }

        final AlertDialog dialog = builder.create();
        dialog.setOnDismissListener(d -> {
            dlgImage = null;
            dlgCode = null;
        });
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Product p = readForm(existing, dlgCode, edtName, edtQuantity, edtUnit,
                    edtPrice, edtMin, edtMax, spnCategory, spnWarehouse);
            if (p == null) return;

            try {
                if (editing) {
                    if (db.updateProduct(p) > 0) {
                        toast("Cập nhật sản phẩm thành công");
                    } else {
                        toast("Không tìm thấy sản phẩm cần sửa");
                    }
                } else {
                    if (db.addProduct(p) == -1) {
                        dlgCode.setError("Mã hàng đã tồn tại");
                        dlgCode.requestFocus();
                        return;
                    }
                    toast("Thêm sản phẩm thành công");
                }
                dialog.dismiss();
                loadProducts();
            } catch (SQLiteConstraintException e) {
                dlgCode.setError("Mã hàng đã tồn tại hoặc dữ liệu không hợp lệ");
                dlgCode.requestFocus();
            } catch (Exception e) {
                toastLong("Lỗi lưu sản phẩm: " + e.getMessage());
            }
        });

        if (editing && Session.isAdmin(this)) {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v ->
                    new AlertDialog.Builder(this)
                            .setTitle("Xóa hàng hóa")
                            .setMessage("Ẩn \"" + existing.name + "\" khỏi danh sách? "
                                    + "Lịch sử nhập, xuất và kiểm kê vẫn được giữ lại.")
                            .setPositiveButton("Xóa", (d, w) -> {
                                if (db.deleteProduct(existing.id) > 0) {
                                    toast("Đã xóa sản phẩm");
                                    dialog.dismiss();
                                    loadProducts();
                                } else {
                                    toast("Không tìm thấy sản phẩm");
                                }
                            })
                            .setNegativeButton("Hủy", null)
                            .show());
        }
    }

    /** Đọc và kiểm tra dữ liệu form. Trả về null nếu có lỗi. */
    private Product readForm(Product existing, EditText edtCode, EditText edtName,
                             EditText edtQuantity, EditText edtUnit,
                             EditText edtPrice, EditText edtMin, EditText edtMax,
                             Spinner spnCategory, Spinner spnWarehouse) {

        String code = edtCode.getText().toString().trim();
        String name = edtName.getText().toString().trim();
        String qtyText = edtQuantity.getText().toString().trim();
        String priceText = edtPrice.getText().toString().trim();
        String minText = edtMin.getText().toString().trim();
        String maxText = edtMax.getText().toString().trim();

        if (code.isEmpty()) {
            edtCode.setError("Vui lòng nhập mã hàng");
            edtCode.requestFocus();
            return null;
        }
        if (name.isEmpty()) {
            edtName.setError("Vui lòng nhập tên hàng");
            edtName.requestFocus();
            return null;
        }
        if (priceText.isEmpty()) {
            edtPrice.setError("Vui lòng nhập đơn giá");
            edtPrice.requestFocus();
            return null;
        }

        int quantity;
        double price;
        int minStock;
        int maxStock;
        try {
            quantity = qtyText.isEmpty() ? 0 : Integer.parseInt(qtyText);
            price = Double.parseDouble(priceText);
            minStock = minText.isEmpty() ? 5 : Integer.parseInt(minText);
            maxStock = maxText.isEmpty() ? 0 : Integer.parseInt(maxText);
        } catch (NumberFormatException e) {
            toast("Số lượng, đơn giá hoặc mức tồn không hợp lệ");
            return null;
        }

        if (quantity < 0) {
            edtQuantity.setError("Số lượng không được âm");
            return null;
        }
        if (price < 0) {
            edtPrice.setError("Đơn giá không được âm");
            return null;
        }
        if (minStock < 0) {
            edtMin.setError("Không được âm");
            return null;
        }
        if (maxStock < 0 || (maxStock > 0 && maxStock < minStock)) {
            edtMax.setError("Tồn tối đa phải lớn hơn tồn tối thiểu (hoặc để 0)");
            return null;
        }

        Product p = new Product();
        if (existing != null) {
            p.id = existing.id;
            p.image = existing.image;
        }
        p.code = code;
        p.name = name;
        p.quantity = quantity;
        p.price = price;
        p.unit = edtUnit.getText().toString().trim().isEmpty()
                ? "Cái" : edtUnit.getText().toString().trim();
        p.minStock = minStock;
        p.maxStock = maxStock;
        p.categoryId = selectedOptionId(spnCategory);
        p.warehouseId = selectedOptionId(spnWarehouse);
        if (dlgImagePath != null) p.image = dlgImagePath;
        return p;
    }

    // =====================================================================
    // ADAPTER
    // =====================================================================

    private class ProductAdapter extends ArrayAdapter<Product> {

        ProductAdapter() {
            super(ProductActivity.this, 0, products);
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView != null ? convertView
                    : LayoutInflater.from(getContext())
                    .inflate(R.layout.item_product, parent, false);

            Product p = getItem(position);
            if (p == null) return v;

            showThumb(v.findViewById(R.id.ivThumb), p.image, 120);

            ((TextView) v.findViewById(R.id.tvName)).setText(p.name);

            StringBuilder sub = new StringBuilder("Mã: " + p.code);
            if (!p.categoryName.isEmpty()) sub.append(" • ").append(p.categoryName);
            if (!p.warehouseName.isEmpty()) sub.append(" • ").append(p.warehouseName);
            ((TextView) v.findViewById(R.id.tvSub)).setText(sub.toString());

            TextView tvStock = v.findViewById(R.id.tvStock);
            String status = "";
            int color = R.color.text_primary;
            if (p.isLow()) {
                status = "  (sắp hết)";
                color = R.color.red;
            } else if (p.isOver()) {
                status = "  (tồn nhiều)";
                color = R.color.yellow;
            }
            tvStock.setText("Tồn: " + p.quantity + " " + p.unit
                    + " • Giá: " + money.format(p.price) + status);
            tvStock.setTextColor(getContext().getColor(color));
            return v;
        }
    }
}
