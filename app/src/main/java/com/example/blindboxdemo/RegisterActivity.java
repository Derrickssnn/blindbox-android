package com.example.blindboxdemo;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;
import android.widget.EditText;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;

import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;


import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class RegisterActivity extends AppCompatActivity {

    private EditText etName, etPassword, etConfirmPassword, etPhone, etEmail;
    private OkHttpClient client;
    private static final String TAG = "RegisterActivity";
    private static final String URLHeader="http://192.168.50.14:8080";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);
        initViews();
        initClient();
        setupListeners();
    }

    private void initViews() {
        etName = findViewById(R.id.editTextName);
        etPassword = findViewById(R.id.editTextPassword);
        etConfirmPassword = findViewById(R.id.editTextConfirmPassword);
        etPhone = findViewById(R.id.editTextPhone);
        etEmail = findViewById(R.id.editTextEmail);

        // 注册按钮
        findViewById(R.id.buttonRegister).setOnClickListener(v -> attemptRegister());

        // 登录跳转
        findViewById(R.id.textViewLogin).setOnClickListener(v -> finish());
    }

    private void initClient() {
        client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build();
    }

    private void setupListeners() {
        // 可根据需要添加其他监听器
    }

    private void attemptRegister() {
        String name = etName.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        String confirmPassword = etConfirmPassword.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        String email = etEmail.getText().toString().trim();

        // 基础验证
        if (name.isEmpty() || password.isEmpty()) {
            showToast("用户名和密码不能为空");
            return;
        }

        if (!password.equals(confirmPassword)) {
            showToast("两次输入的密码不一致");
            return;
        }

        // 构建JSON - 需要匹配UserEntity结构
        JSONObject json = new JSONObject();
        try {
            // 注意字段名与后端实体匹配
            json.put("uName", name); // 使用uName而不是username
            json.put("pwd", password); // 使用pwd而不是password

            // 可选字段
            if (!phone.isEmpty()) json.put("phonenumber", phone);
            if (!email.isEmpty()) json.put("email", email);
        } catch (JSONException e) {
            Log.e(TAG, "JSON构建失败", e);
            showToast("数据格式错误");
            return;
        }

        // 发送注册请求 - 修改为正确的URL
        RequestBody body = RequestBody.create(
                json.toString().getBytes(StandardCharsets.UTF_8),
                MediaType.parse("application/json; charset=utf-8")
        );

        // 修改为正确的注册接口URL
        Request request = new Request.Builder()
                .url(URLHeader + "/software/software/user/save")
                .post(body)
                .addHeader("Content-Type", "application/json")
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                showToast("网络连接失败");
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                try (ResponseBody responseBody = response.body()) {
                    if (responseBody == null) {
                        showToast("服务器返回空响应");
                        return;
                    }
                    handleRegisterResponse(responseBody.string(), response.code());
                }
            }
        });
    }

    private void handleRegisterResponse(String response, int statusCode) {
        Log.d(TAG, "注册响应: " + response);
        try {
            JSONObject json = new JSONObject(response);
            int code = json.getInt("code");
            String msg = json.getString("msg");

            runOnUiThread(() -> {
                if (code == 0) {
                    showToast("注册成功");
                    finish(); // 返回登录界面
                } else {
                    showToast("注册失败: " + msg);
                }
            });
        } catch (JSONException e) {
            runOnUiThread(() -> showToast("响应解析失败"));
        }
    }

    private void showToast(String message) {
        runOnUiThread(() ->
                Toast.makeText(RegisterActivity.this, message, Toast.LENGTH_SHORT).show()
        );
    }
}