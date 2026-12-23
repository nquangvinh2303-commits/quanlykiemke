package com.example.quanlykiemke;

import android.content.Intent;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

/** Lớp cơ sở: kiểm tra đăng nhập và các hàm tiện ích dùng chung. */
public abstract class BaseActivity extends AppCompatActivity {

    /** Khác null sau khi ensureLogin() trả về true. */
    protected DatabaseHelper db;

    protected final DecimalFormat money = new DecimalFormat("#,###");

    protected void hideActionBar() {
        if (getSupportActionBar() != null) {
            getSupportActionBar().hide();
        }
    }

    /** Trả về false (và chuyển sang màn hình đăng nhập) nếu chưa đăng nhập. */
    protected boolean ensureLogin() {
        if (!Session.isLoggedIn(this)) {
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return false;
        }
        db = DatabaseHelper.getInstance(this);
        return true;
    }

    protected void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    protected void toastLong(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    protected void goToDashboard() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    protected int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    /** Thêm lựa chọn đầu danh sách (ví dụ "Tất cả"). */
    protected static List<Option> withFirst(List<Option> list, int id, String name) {
        List<Option> result = new ArrayList<>();
        result.add(new Option(id, name));
        result.addAll(list);
        return result;
    }

    protected void bindSpinner(Spinner spinner, List<Option> options) {
        ArrayAdapter<Option> adapter = new ArrayAdapter<>(
                this, R.layout.spinner_item, options);
        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    protected void bindSpinnerStrings(Spinner spinner, List<String> items) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, R.layout.spinner_item, items);
        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    protected static void selectOption(Spinner spinner, int id) {
        for (int i = 0; i < spinner.getCount(); i++) {
            Object item = spinner.getItemAtPosition(i);
            if (item instanceof Option && ((Option) item).id == id) {
                spinner.setSelection(i);
                return;
            }
        }
    }

    protected static int selectedOptionId(Spinner spinner) {
        Object item = spinner.getSelectedItem();
        return item instanceof Option ? ((Option) item).id : 0;
    }

    protected static String plainNumber(double value) {
        return value == Math.floor(value)
                ? String.valueOf((long) value)
                : String.valueOf(value);
    }
}
