package com.example.quanlykiemke;

import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Tiện ích: danh mục, kho, sao lưu/khôi phục, tài khoản. */
public class MoreActivity extends BaseActivity {

    private ActivityResultLauncher<String> createBackup;
    private ActivityResultLauncher<String[]> openBackup;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_more);
        hideActionBar();

        createBackup = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/octet-stream"),
                uri -> {
                    if (uri != null) doBackup(uri);
                });

        openBackup = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null) confirmRestore(uri);
                });

        if (!ensureLogin()) return;

        boolean admin = Session.isAdmin(this);

        ((TextView) findViewById(R.id.tvUser)).setText(
                "Đang đăng nhập: " + Session.displayName(this)
                        + "\nQuyền: " + (admin ? "Quản trị viên" : "Nhân viên"));

        findViewById(R.id.btnBack).setOnClickListener(v -> goToDashboard());

        findViewById(R.id.btnCategories).setOnClickListener(v -> openCatalog(false));
        findViewById(R.id.btnWarehouses).setOnClickListener(v -> openCatalog(true));

        findViewById(R.id.btnBackup).setOnClickListener(v -> {
            String name = "QuanLyKiemKe_" + new SimpleDateFormat(
                    "yyyyMMdd_HHmm", Locale.US).format(new Date()) + ".db";
            createBackup.launch(name);
        });

        findViewById(R.id.btnRestore).setOnClickListener(v -> {
            if (!Session.isAdmin(this)) {
                toast("Chỉ quản trị viên mới được khôi phục dữ liệu");
                return;
            }
            openBackup.launch(new String[]{"*/*"});
        });

        findViewById(R.id.btnChangePassword).setOnClickListener(v -> showChangePassword());

        findViewById(R.id.btnAddUser).setOnClickListener(v -> {
            if (!Session.isAdmin(this)) {
                toast("Chỉ quản trị viên mới được thêm tài khoản");
                return;
            }
            showAddUser();
        });

        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            Session.logout(this);
            restartToLogin();
        });
    }

    private void openCatalog(boolean warehouse) {
        Intent intent = new Intent(this, CatalogActivity.class);
        intent.putExtra(CatalogActivity.EXTRA_WAREHOUSE, warehouse);
        startActivity(intent);
    }

    private void restartToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    // =====================================================================
    // SAO LƯU / KHÔI PHỤC
    // =====================================================================

    private void doBackup(Uri uri) {
        try {
            // Ghi các thay đổi còn nằm trong WAL (nếu có) vào file chính
            Cursor c = db.getWritableDatabase()
                    .rawQuery("PRAGMA wal_checkpoint(FULL)", null);
            c.moveToFirst();
            c.close();

            File dbFile = getDatabasePath(DatabaseHelper.DATABASE_NAME);
            try (InputStream in = new FileInputStream(dbFile);
                 OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) throw new Exception("Không mở được nơi lưu file");
                copy(in, out);
            }
            toastLong("Đã sao lưu dữ liệu thành công");
        } catch (Exception e) {
            toastLong("Sao lưu thất bại: " + e.getMessage());
        }
    }

    private void confirmRestore(Uri uri) {
        if (!Session.isAdmin(this)) {
            toast("Chỉ quản trị viên mới được khôi phục dữ liệu");
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Khôi phục dữ liệu")
                .setMessage("Toàn bộ dữ liệu hiện tại (hàng hóa, phiếu, tài khoản) "
                        + "sẽ bị thay bằng dữ liệu trong file sao lưu. "
                        + "Bạn sẽ phải đăng nhập lại. Tiếp tục?")
                .setPositiveButton("Khôi phục", (d, w) -> doRestore(uri))
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void doRestore(Uri uri) {
        File tmp = new File(getCacheDir(), "restore_tmp.db");
        try {
            try (InputStream in = getContentResolver().openInputStream(uri);
                 OutputStream out = new FileOutputStream(tmp)) {
                if (in == null) throw new Exception("Không đọc được file đã chọn");
                copy(in, out);
            }

            validateBackup(tmp);

            // Đóng kết nối hiện tại rồi ghi đè file CSDL
            DatabaseHelper.closeInstance();
            db = null;

            File dbFile = getDatabasePath(DatabaseHelper.DATABASE_NAME);
            new File(dbFile.getPath() + "-wal").delete();
            new File(dbFile.getPath() + "-shm").delete();
            new File(dbFile.getPath() + "-journal").delete();

            try (InputStream in = new FileInputStream(tmp);
                 OutputStream out = new FileOutputStream(dbFile)) {
                copy(in, out);
            }
            tmp.delete();

            Session.logout(this);
            toastLong("Khôi phục thành công. Vui lòng đăng nhập lại.");
            restartToLogin();

        } catch (Exception e) {
            tmp.delete();
            toastLong("Khôi phục thất bại: " + e.getMessage());
        }
    }

    /** Kiểm tra file có phải CSDL của ứng dụng này không. */
    private void validateBackup(File file) throws Exception {
        byte[] header = new byte[16];
        try (InputStream in = new FileInputStream(file)) {
            if (in.read(header) < 16
                    || !new String(header, 0, 15, "US-ASCII").equals("SQLite format 3")) {
                throw new Exception("File không phải cơ sở dữ liệu SQLite");
            }
        }

        SQLiteDatabase test = null;
        try {
            test = SQLiteDatabase.openDatabase(
                    file.getPath(), null, SQLiteDatabase.OPEN_READONLY);

            if (test.getVersion() > DatabaseHelper.DATABASE_VERSION) {
                throw new Exception("File sao lưu thuộc phiên bản mới hơn của ứng dụng");
            }

            Cursor c = test.rawQuery(
                    "SELECT COUNT(*) FROM sqlite_master WHERE type='table' " +
                            "AND name IN ('Products','Users','InventoryChecks')", null);
            try {
                if (!c.moveToFirst() || c.getInt(0) != 3) {
                    throw new Exception("File không phải bản sao lưu của Quản Lý Kiểm Kê");
                }
            } finally {
                c.close();
            }
        } finally {
            if (test != null) test.close();
        }
    }

    private static void copy(InputStream in, OutputStream out) throws Exception {
        byte[] buffer = new byte[8192];
        int n;
        while ((n = in.read(buffer)) > 0) {
            out.write(buffer, 0, n);
        }
        out.flush();
    }

    // =====================================================================
    // TÀI KHOẢN
    // =====================================================================

    private EditText passwordField(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        return e;
    }

    private void showChangePassword() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(8), dp(20), 0);

        final EditText oldPass = passwordField("Mật khẩu hiện tại");
        final EditText newPass = passwordField("Mật khẩu mới (tối thiểu 6 ký tự)");
        final EditText confirm = passwordField("Nhập lại mật khẩu mới");
        layout.addView(oldPass);
        layout.addView(newPass);
        layout.addView(confirm);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Đổi mật khẩu")
                .setView(layout)
                .setPositiveButton("Đổi", null)
                .setNegativeButton("Hủy", null)
                .create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String np = newPass.getText().toString();
            if (np.length() < 6) {
                newPass.setError("Mật khẩu phải có ít nhất 6 ký tự");
                return;
            }
            if (!np.equals(confirm.getText().toString())) {
                confirm.setError("Mật khẩu nhập lại không khớp");
                return;
            }
            if (db.changePassword(Session.userId(this),
                    oldPass.getText().toString(), np)) {
                toast("Đã đổi mật khẩu");
                dialog.dismiss();
            } else {
                oldPass.setError("Mật khẩu hiện tại không đúng");
            }
        });
    }

    private void showAddUser() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(8), dp(20), 0);

        final EditText username = new EditText(this);
        username.setHint("Tên đăng nhập");
        username.setSingleLine(true);
        final EditText fullName = new EditText(this);
        fullName.setHint("Họ tên");
        fullName.setSingleLine(true);
        final EditText password = passwordField("Mật khẩu (tối thiểu 6 ký tự)");
        final CheckBox isAdmin = new CheckBox(this);
        isAdmin.setText("Quản trị viên");

        layout.addView(username);
        layout.addView(fullName);
        layout.addView(password);
        layout.addView(isAdmin);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Thêm tài khoản")
                .setView(layout)
                .setPositiveButton("Thêm", null)
                .setNegativeButton("Hủy", null)
                .create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String u = username.getText().toString().trim();
            String p = password.getText().toString();

            if (u.length() < 3) {
                username.setError("Tên đăng nhập tối thiểu 3 ký tự");
                return;
            }
            if (p.length() < 6) {
                password.setError("Mật khẩu phải có ít nhất 6 ký tự");
                return;
            }

            long id = db.addUser(u, p, fullName.getText().toString().trim(),
                    isAdmin.isChecked() ? "admin" : "staff");
            if (id == -1) {
                username.setError("Tên đăng nhập đã tồn tại");
                return;
            }
            toast("Đã thêm tài khoản " + u);
            dialog.dismiss();
        });
    }
}
