package com.example.blindboxdemo;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import com.example.blindboxdemo.BuildConfig;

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

public class LoginActivity extends AppCompatActivity {

    private EditText etUsername, etPassword, etVerifyCode;
    private ImageView ivVerifyCode;
    private OkHttpClient client;
    private String uuid;
    private static final String TAG = "LoginActivity";
    private static final String URLHeader = BuildConfig.BASE_URL;

    // 防抖动变量
    private long lastClickTime = 0;
    private static final long FAST_CLICK_DELAY_TIME = 1000; // 1秒内算重复点击
    private Button btnLogin; // 引用登录按钮的

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        initViews();
        initClient();
        setupListeners();
        loadVerifyCode();
    }

    private void initViews() {
        etUsername = findViewById(R.id.et_username);
        etPassword = findViewById(R.id.et_password);
        etVerifyCode = findViewById(R.id.et_verify_code);
        ivVerifyCode = findViewById(R.id.iv_verify_code);
        btnLogin = findViewById(R.id.btn_login);
        findViewById(R.id.btn_login).setOnClickListener(v -> attemptLogin());

        // 点击事件调用防抖逻辑
        btnLogin.setOnClickListener(v -> {
            if (isFastClick()) {
                showToast("点击太快了，请稍候");
                return;
            }
            attemptLogin();
        });

        //注册按钮的点击事件
        findViewById(R.id.btn_register).setOnClickListener(v -> {
            startActivity(new Intent(LoginActivity.this, RegisterActivity.class));
        });

    }

    private void initClient() {
        client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build();
    }

    private void setupListeners() {
        ivVerifyCode.setOnClickListener(v -> loadVerifyCode());

        // --- 监听验证码输入框的回车键 ---
        etVerifyCode.setOnEditorActionListener((v, actionId, event) -> {
            // 当用户点击键盘上的“完成” (Done) 键时
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                if (!isFastClick()) { // 键盘操作也要防抖
                    hideKeyboard(); // 隐藏键盘
                    attemptLogin();
                }
                return true;
            }
            return false;
        });
    }

    // 辅助方法：隐藏软键盘
    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && getCurrentFocus() != null) {
            imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
        }
    }

    // 辅助方法：防止快速点击
    private boolean isFastClick() {
        long currentTime = System.currentTimeMillis();
        if (currentTime - lastClickTime < FAST_CLICK_DELAY_TIME) {
            return true;
        }
        lastClickTime = currentTime;
        return false;
    }

    private void loadVerifyCode() {
        uuid = UUID.randomUUID().toString();
        String url = URLHeader + "/software/captcha.jpg?uuid=" + uuid;

        Log.d(TAG, "开始加载验证码，UUID: " + uuid);
        Log.d(TAG, "请求URL: " + url); // 确保URL正确性

        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "验证码请求失败: " + e.getMessage(), e);
                showToast("验证码加载失败");
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                Log.d(TAG, "收到验证码响应，状态码: " + response.code());
                Log.d(TAG, "响应头: " + response.headers());

                if (!response.isSuccessful()) {
                    Log.e(TAG, "验证码请求失败，HTTP状态码: " + response.code());
                    showToast("验证码请求失败：" + response.code());
                    return;
                }

                try (ResponseBody body = response.body()) {
                    if (body == null) {
                        Log.e(TAG, "验证码响应体为空");
                        showToast("验证码数据为空");
                        return;
                    }

                    // 记录响应体大小
                    long contentLength = body.contentLength();
                    Log.d(TAG, "验证码响应体大小: " + (contentLength == -1 ? "未知" : contentLength + "字节"));

                    byte[] bytes = body.bytes();
                    Log.d(TAG, "实际读取字节数: " + bytes.length);

                    // 添加图片解码异常捕获
                    try {
                        Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                        if (bitmap == null) {
                            Log.e(TAG, "图片解码失败，可能不是有效的图片格式");
                            showToast("验证码格式错误");
                            return;
                        }

                        Log.d(TAG, "图片解码成功，尺寸: " + bitmap.getWidth() + "x" + bitmap.getHeight());
                        runOnUiThread(() -> {
                            ivVerifyCode.setImageBitmap(bitmap);
                            Log.d(TAG, "验证码图片已更新到ImageView");
                        });
                    } catch (Exception e) {
                        Log.e(TAG, "图片处理异常: " + e.getMessage(), e);
                        showToast("验证码处理失败");
                    }
                } catch (IOException e) {
                    Log.e(TAG, "响应体读取异常: " + e.getMessage(), e);
                    showToast("数据读取失败");
                }
            }
        });
    }
    private void attemptLogin() {
        String username = etUsername.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        String captcha = etVerifyCode.getText().toString().trim();

        Log.d(TAG, "开始登录尝试...");
        Log.d(TAG, "登录使用的UUID: " + uuid);

        if (username.isEmpty() || password.isEmpty() || captcha.isEmpty()) {
            showToast("请填写完整信息");
            return;
        }

        // 1. 锁定按钮：防止网络请求期间再次点击
        setLoginButtonEnabled(false);

        // 构建JSON请求体
        JSONObject json = new JSONObject();
        try {
            json.put("username", username);
            json.put("password", password);
            json.put("captcha", captcha);
            json.put("uuid", uuid);
            Log.d(TAG, "登录请求参数: " + json.toString(2)); // 格式化输出JSON
        } catch (JSONException e) {
            Log.e(TAG, "JSON构建失败: " + e.getMessage());
            showToast("数据格式错误");
            return;
        }

        RequestBody body = RequestBody.create(
                json.toString().getBytes(StandardCharsets.UTF_8),
                MediaType.parse("application/json; charset=utf-8")
        );

        Request request = new Request.Builder()
                .url(URLHeader + "/software/app/loginUser")
                .post(body)
                .addHeader("Content-Type", "application/json")
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                // 2. 失败时：恢复按钮
                runOnUiThread(() -> {
                    setLoginButtonEnabled(true);
                    showToast("网络连接失败");
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                // 成功/失败响应时：都要恢复按钮
                // 注意：这里需要根据你的 handleLoginResponse 逻辑来决定
                // 如果是登录成功跳转页面，可以不恢复；如果是密码错误，必须恢复。

                try (ResponseBody responseBody = response.body()) {
                    if (responseBody == null) {
                        runOnUiThread(() -> {
                            setLoginButtonEnabled(true);
                            showToast("服务器返回空响应");
                        });
                        return;
                    }
                    String responseData = responseBody.string();
                    handleLoginResponse(responseData, response.code());
                }
            }
        });
    }

    private void handleLoginResponse(String response, int statusCode) {
        String UserName=etUsername.getText().toString().trim();
        Log.d(TAG, "登录响应状态码: " + statusCode);
        Log.d(TAG, "原始响应数据: " + response);

        try {
            JSONObject json = new JSONObject(response);
            Log.d(TAG, "解析后的JSON: " + json.toString(2));

            int code = json.getInt("code");
            String msg = json.getString("msg");
            Log.d(TAG, "#########msg值: " + msg);

            if (code == 0) {
                // 直接从顶层JSON获取字段
                String token = json.getString("token");
                long userId = json.getLong("userId");

                Log.d(TAG, "#########token值: " + token);
                Log.d(TAG, "#########userId值: " + userId);

                saveToken(token);
                saveUserId(userId);
                saveUsrName(UserName);

                runOnUiThread(() -> {
                    startActivity(new Intent(LoginActivity.this, MainActivity.class));
                    finish();
                });
            } else {
                runOnUiThread(() -> {
                    setLoginButtonEnabled(true);
                    showToast(msg);
                    loadVerifyCode(); // 刷新验证码
                });
            }
        } catch (JSONException e) {
            runOnUiThread(() -> {
                setLoginButtonEnabled(true); // 解析异常也要恢复
                showToast(statusCode == 200 ? "响应解析失败" : "请求失败：" + statusCode);
            });

        }
    }

    private void saveUsrName(String Username) {
        Log.d(TAG, "保存用户名: " + Username);
        getSharedPreferences("auth", MODE_PRIVATE)
                .edit()
                .putString("userName", Username)
                .apply();
    }

    private void saveToken(String token) {
        Log.d(TAG, "保存Token: " + token);
        getSharedPreferences("auth", MODE_PRIVATE)
                .edit()
                .putString("token", token)
                .apply();
    }

    private void showToast(String message) {
        Log.d(TAG, "显示Toast: " + message);
        runOnUiThread(() -> {
            try {
                Toast.makeText(LoginActivity.this, message, Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Log.e(TAG, "Toast显示异常: " + e.getMessage(), e);
            }
        });
    }

    private void saveUserId(long userId) {
        Log.d(TAG, "保存UserId: " + userId);
        getSharedPreferences("auth", MODE_PRIVATE)
                .edit()
                .putLong("userId", userId)
                .apply();
    }

    // 控制按钮状态的方法（为了美观，可以加个透明度变化）
    private void setLoginButtonEnabled(boolean enabled) {
        runOnUiThread(() -> {
            btnLogin.setEnabled(enabled);
            btnLogin.setAlpha(enabled ? 1.0f : 0.5f); // 变灰表示不可点
            btnLogin.setText(enabled ? "登录" : "登录中...");
        });
    }
}