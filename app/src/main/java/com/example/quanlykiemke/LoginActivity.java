package com.example.quanlykiemke;

import android.content.Intent;
import android.os.Bundle;
import android.view.Window;
import android.graphics.Color;
import android.widget.Button;
import android.widget.EditText;

public class LoginActivity extends BaseActivity {

    private EditText edtUsername;
    private EditText edtPassword;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Session.isLoggedIn(this)) {
            openMain();
            return;
        }

        setContentView(R.layout.activity_login);
        hideActionBar();

        Window window = getWindow();
        window.setStatusBarColor(Color.rgb(15, 118, 110));

        edtUsername = findViewById(R.id.edtUsername);
        edtPassword = findViewById(R.id.edtPassword);
        Button btnLogin = findViewById(R.id.btnLogin);

        btnLogin.setOnClickListener(v -> attemptLogin());
        edtPassword.setOnEditorActionListener((v, actionId, event) -> {
            attemptLogin();
            return true;
        });
    }

    private void attemptLogin() {
        String username = edtUsername.getText().toString().trim();
        String password = edtPassword.getText().toString();

        if (username.isEmpty()) {
            edtUsername.setError("Vui lòng nhập tên đăng nhập");
            edtUsername.requestFocus();
            return;
        }
        if (password.isEmpty()) {
            edtPassword.setError("Vui lòng nhập mật khẩu");
            edtPassword.requestFocus();
            return;
        }

        DatabaseHelper helper = DatabaseHelper.getInstance(this);
        if (helper.authenticate(this, username, password)) {
            openMain();
        } else {
            toast("Sai tên đăng nhập hoặc mật khẩu");
            edtPassword.setText("");
        }
    }

    private void openMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();
    }
}
