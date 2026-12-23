package com.example.quanlykiemke;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class ReportActivity extends BaseActivity {

    private TextView tvTotalProducts, tvTotalQuantity, tvTotalValue,
            tvDifferenceProducts, tvFlow, tvByWarehouse, tvByCategory;
    private LinearLayout llHistory;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report);
        hideActionBar();

        if (!ensureLogin()) return;

        tvTotalProducts = findViewById(R.id.tvTotalProducts);
        tvTotalQuantity = findViewById(R.id.tvTotalQuantity);
        tvTotalValue = findViewById(R.id.tvTotalValue);
        tvDifferenceProducts = findViewById(R.id.tvDifferenceProducts);
        tvFlow = findViewById(R.id.tvFlow);
        tvByWarehouse = findViewById(R.id.tvByWarehouse);
        tvByCategory = findViewById(R.id.tvByCategory);
        llHistory = findViewById(R.id.llHistory);

        findViewById(R.id.btnRefresh).setOnClickListener(v -> loadReports());
        findViewById(R.id.btnBack).setOnClickListener(v -> goToDashboard());
        findViewById(R.id.btnExportStock).setOnClickListener(v -> exportStock());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (db != null) {
            loadReports();
        }
    }

    private void loadReports() {
        try {
            loadStatistics();
            loadFlow();
            tvByWarehouse.setText(buildSummary(db.getStockSummary(true)));
            tvByCategory.setText(buildSummary(db.getStockSummary(false)));
            loadHistory();
        } catch (Exception e) {
            toastLong("Lỗi tải báo cáo: " + e.getMessage());
        }
    }

    private void loadStatistics() {
        List<Product> products = db.queryProducts("", 0, 0, "name");
        long totalQty = 0;
        double totalValue = 0;
        for (Product p : products) {
            totalQty += p.quantity;
            totalValue += p.quantity * p.price;
        }

        tvTotalProducts.setText(money.format(products.size()));
        tvTotalQuantity.setText(money.format(totalQty));
        tvTotalValue.setText(money.format(totalValue) + " VNĐ");

        long latest = db.getLatestCheckId();
        tvDifferenceProducts.setText(money.format(
                latest > 0 ? db.countCheckDifferences(latest) : 0));
    }

    private void loadFlow() {
        double[] in = db.getFlowSummary(true, 30);
        double[] out = db.getFlowSummary(false, 30);
        tvFlow.setText(
                "Nhập kho: " + (int) in[0] + " phiếu - " + money.format(in[1]) + " VNĐ"
                        + "\nXuất kho: " + (int) out[0] + " phiếu - "
                        + money.format(out[1]) + " VNĐ");
    }

    private String buildSummary(List<String[]> rows) {
        if (rows.isEmpty()) return "Chưa có dữ liệu.";

        double grand = 0;
        for (String[] r : rows) grand += Double.parseDouble(r[3]);

        StringBuilder sb = new StringBuilder();
        for (String[] r : rows) {
            double value = Double.parseDouble(r[3]);
            int percent = grand > 0 ? (int) Math.round(value * 100 / grand) : 0;
            if (sb.length() > 0) sb.append("\n\n");
            sb.append(r[0]).append("\n")
                    .append(r[1]).append(" mặt hàng • ")
                    .append(money.format(Long.parseLong(r[2]))).append(" tồn • ")
                    .append(money.format(value)).append(" VNĐ (")
                    .append(percent).append("%)");
        }
        return sb.toString();
    }

    private void loadHistory() {
        llHistory.removeAllViews();
        List<String[]> history = db.getCheckHistory(20);

        if (history.isEmpty()) {
            TextView empty = makeCard("Chưa có phiếu kiểm kê nào.");
            llHistory.addView(empty);
            return;
        }

        for (String[] h : history) {
            final long checkId = Long.parseLong(h[0]);
            String text = "Phiếu kiểm kê #" + h[0]
                    + "\nNgày: " + h[1]
                    + "\nNgười kiểm: " + h[2]
                    + "\nSố sản phẩm: " + h[3]
                    + " | Chênh lệch: " + h[4]
                    + ("1".equals(h[5]) ? "\nĐã điều chỉnh tồn kho" : "");

            TextView card = makeCard(text);
            card.setClickable(true);
            card.setOnClickListener((View v) -> {
                Intent intent = new Intent(this, CheckDetailActivity.class);
                intent.putExtra(CheckDetailActivity.EXTRA_CHECK_ID, checkId);
                startActivity(intent);
            });
            llHistory.addView(card);
        }
    }

    private TextView makeCard(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(getColor(R.color.text_primary));
        tv.setTextSize(14);
        tv.setLineSpacing(dp(3), 1f);
        tv.setPadding(dp(14), dp(14), dp(14), dp(14));
        tv.setBackgroundResource(R.drawable.bg_card);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        tv.setLayoutParams(lp);
        return tv;
    }

    private void exportStock() {
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"Mã hàng", "Tên hàng", "Danh mục", "Kho", "Đơn vị",
                "Số lượng", "Đơn giá", "Giá trị tồn", "Tồn tối thiểu", "Tồn tối đa"});

        for (Product p : db.queryProducts("", 0, 0, "name")) {
            rows.add(new String[]{
                    p.code, p.name, p.categoryName, p.warehouseName, p.unit,
                    String.valueOf(p.quantity), plainNumber(p.price),
                    plainNumber(p.quantity * p.price),
                    String.valueOf(p.minStock), String.valueOf(p.maxStock)});
        }

        try {
            File file = CsvUtil.write(this, "ton_kho.csv", rows);
            CsvUtil.share(this, file, "Báo cáo tồn kho");
        } catch (Exception e) {
            toastLong("Không xuất được file: " + e.getMessage());
        }
    }
}
