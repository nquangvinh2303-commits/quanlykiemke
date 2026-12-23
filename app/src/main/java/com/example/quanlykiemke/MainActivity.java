package com.example.quanlykiemke;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Window;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.List;

public class MainActivity extends BaseActivity {

    private TextView tvGreeting, tvTotalProducts, tvLowStock, tvChecked,
            tvDifference, tvProgress, tvSessionName, tvWarning1, tvWarning2;
    private ProgressBar pbInventory;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        hideActionBar();

        Window window = getWindow();
        window.setStatusBarColor(Color.rgb(15, 118, 110));
        window.setNavigationBarColor(Color.WHITE);

        if (!ensureLogin()) return;

        initViews();
        setupNavigation();
    }

    private void initViews() {
        tvGreeting = findViewById(R.id.tvGreeting);
        tvTotalProducts = findViewById(R.id.tvTotalProducts);
        tvLowStock = findViewById(R.id.tvLowStock);
        tvChecked = findViewById(R.id.tvChecked);
        tvDifference = findViewById(R.id.tvDifference);
        tvProgress = findViewById(R.id.tvProgress);
        tvSessionName = findViewById(R.id.tvSessionName);
        tvWarning1 = findViewById(R.id.tvWarning1);
        tvWarning2 = findViewById(R.id.tvWarning2);
        pbInventory = findViewById(R.id.pbInventory);
    }

    private void loadDashboard() {
        tvGreeting.setText("Xin chào, " + Session.displayName(this));

        int total = db.countProducts();
        tvTotalProducts.setText(String.valueOf(total));
        tvLowStock.setText(String.valueOf(db.countLowStock()));

        // Số liệu của phiếu kiểm kê gần nhất
        long checkId = db.getLatestCheckId();
        int checked = 0;
        int difference = 0;

        if (checkId > 0) {
            checked = db.countCheckItems(checkId);
            difference = db.countCheckDifferences(checkId);
            tvSessionName.setText("Phiếu #" + checkId + " - " + db.getCheckDate(checkId));
        } else {
            tvSessionName.setText("Chưa có phiếu kiểm kê");
        }

        tvChecked.setText(String.valueOf(checked));
        tvDifference.setText(String.valueOf(difference));

        int progress = total > 0 ? Math.min(100, checked * 100 / total) : 0;
        pbInventory.setProgress(progress);
        tvProgress.setText(checked + " / " + total
                + " mặt hàng - " + progress + "%");

        List<String> warnings = db.getStockWarnings(2);
        tvWarning1.setText(warnings.isEmpty()
                ? "Không có cảnh báo tồn kho" : warnings.get(0));
        tvWarning2.setText(warnings.size() > 1 ? warnings.get(1) : "");
    }

    private void setupNavigation() {
        findViewById(R.id.navDashboard).setOnClickListener(v -> loadDashboard());
        findViewById(R.id.navProducts).setOnClickListener(
                v -> openActivity(ProductActivity.class));
        findViewById(R.id.navInventory).setOnClickListener(
                v -> openActivity(InventoryActivity.class));
        findViewById(R.id.navReport).setOnClickListener(
                v -> openActivity(ReportActivity.class));

        Button btnContinue = findViewById(R.id.btnContinueInventory);
        btnContinue.setOnClickListener(v -> openActivity(InventoryActivity.class));

        Button btnProducts = findViewById(R.id.btnOpenProducts);
        btnProducts.setOnClickListener(v -> openActivity(ProductActivity.class));

        findViewById(R.id.btnStockIn).setOnClickListener(v -> openStock(true));
        findViewById(R.id.btnStockOut).setOnClickListener(v -> openStock(false));
        findViewById(R.id.btnMore).setOnClickListener(
                v -> openActivity(MoreActivity.class));
    }

    private void openStock(boolean isImport) {
        Intent intent = new Intent(this, StockActivity.class);
        intent.putExtra(StockActivity.EXTRA_IMPORT, isImport);
        startActivity(intent);
    }

    private void openActivity(Class<?> cls) {
        startActivity(new Intent(this, cls));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (db != null) {
            loadDashboard();
        }
    }
}
