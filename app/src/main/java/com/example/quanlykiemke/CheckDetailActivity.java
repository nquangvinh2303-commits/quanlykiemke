package com.example.quanlykiemke;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Xem chi tiết một phiếu kiểm kê và xuất CSV. */
public class CheckDetailActivity extends BaseActivity {

    public static final String EXTRA_CHECK_ID = "check_id";

    private long checkId;
    private String[] header;
    private List<String[]> details;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_check_detail);
        hideActionBar();

        if (!ensureLogin()) return;

        checkId = getIntent().getLongExtra(EXTRA_CHECK_ID, 0);
        header = db.getCheckHeader(checkId);
        if (checkId <= 0 || header == null) {
            toast("Không tìm thấy phiếu kiểm kê");
            finish();
            return;
        }
        details = db.getCheckDetails(checkId);

        ((TextView) findViewById(R.id.tvTitle)).setText("PHIẾU KIỂM KÊ #" + checkId);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnExport).setOnClickListener(v -> exportCsv());

        showSummary();
        showDetails();
    }

    private void showSummary() {
        int differs = 0;
        long surplusQty = 0;
        long shortageQty = 0;
        double surplusValue = 0;
        double shortageValue = 0;

        for (String[] d : details) {
            int diff = Integer.parseInt(d[4]);
            double price = Double.parseDouble(d[5]);
            if (diff > 0) {
                differs++;
                surplusQty += diff;
                surplusValue += diff * price;
            } else if (diff < 0) {
                differs++;
                shortageQty += -diff;
                shortageValue += -diff * price;
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Ngày kiểm: ").append(header[0]);
        sb.append("\nNgười kiểm: ").append(header[1]);
        sb.append("\nTồn kho: ").append("1".equals(header[3])
                ? "đã điều chỉnh theo số thực tế" : "không điều chỉnh");
        sb.append("\nSố sản phẩm: ").append(details.size())
                .append(" (chênh lệch: ").append(differs).append(")");
        sb.append("\nThừa: +").append(surplusQty)
                .append(" (").append(money.format(surplusValue)).append(" VNĐ)");
        sb.append("\nThiếu: -").append(shortageQty)
                .append(" (").append(money.format(shortageValue)).append(" VNĐ)");
        sb.append("\nChênh lệch ròng: ")
                .append(money.format(surplusValue - shortageValue)).append(" VNĐ");
        if (!header[2].isEmpty()) {
            sb.append("\nGhi chú: ").append(header[2]);
        }
        ((TextView) findViewById(R.id.tvSummary)).setText(sb.toString());
    }

    private void showDetails() {
        List<String> texts = new ArrayList<>();
        for (String[] d : details) {
            int diff = Integer.parseInt(d[4]);
            double value = diff * Double.parseDouble(d[5]);

            String mark = diff == 0 ? "✓ Khớp" : (diff > 0 ? "▲ Thừa " + diff : "▼ Thiếu " + (-diff));
            StringBuilder sb = new StringBuilder();
            sb.append(d[0]).append(" - ").append(d[1]);
            sb.append("\nHệ thống: ").append(d[2])
                    .append(" → Thực tế: ").append(d[3])
                    .append("   ").append(mark);
            if (diff != 0) {
                sb.append("\nGiá trị: ").append(diff > 0 ? "+" : "")
                        .append(money.format(value)).append(" VNĐ");
            }
            if (!d[6].isEmpty()) {
                sb.append("\nGhi chú: ").append(d[6]);
            }
            texts.add(sb.toString());
        }

        ListView lv = findViewById(R.id.lvDetails);
        lv.setAdapter(new ArrayAdapter<>(this, R.layout.item_text, texts));
    }

    private void exportCsv() {
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"Phiếu kiểm kê", "#" + checkId, "Ngày", header[0],
                "Người kiểm", header[1]});
        rows.add(new String[]{});
        rows.add(new String[]{"Mã hàng", "Tên hàng", "Hệ thống", "Thực tế",
                "Chênh lệch", "Đơn giá", "Giá trị chênh lệch", "Ghi chú"});

        for (String[] d : details) {
            int diff = Integer.parseInt(d[4]);
            double value = diff * Double.parseDouble(d[5]);
            rows.add(new String[]{d[0], d[1], d[2], d[3], d[4],
                    plainNumber(Double.parseDouble(d[5])),
                    plainNumber(value), d[6]});
        }

        try {
            File file = CsvUtil.write(this, "kiem_ke_" + checkId + ".csv", rows);
            CsvUtil.share(this, file, "Phiếu kiểm kê #" + checkId);
        } catch (Exception e) {
            toastLong("Không xuất được file: " + e.getMessage());
        }
    }
}
