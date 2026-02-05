package com.example.blindboxdemo;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.cardview.widget.CardView;
import androidx.fragment.app.Fragment;

import com.android.volley.AuthFailureError;
import com.android.volley.VolleyError;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;
import com.google.gson.Gson;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

import okhttp3.Call;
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

public class SettingsFragment extends Fragment {

    private TextView tvUsername, tvUserId, tvPoints,tvUp;
    private ImageView ivAchievement;
    private CardView cardEditProfile;
    private String token;
    private Long userId;
    private UserEntity currentUser;
    private static final String URLHeader = "http://192.168.50.14:8080";
    private OkHttpClient client;
    private static final String TAG = "SettingsFragment";
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_setting, container, false);

        // 初始化视图
        tvUsername = view.findViewById(R.id.tv_username);
        tvUserId = view.findViewById(R.id.tv_userid);
        tvPoints = view.findViewById(R.id.tv_points);
        tvUp =  view.findViewById(R.id.tv_up);
        ivAchievement = view.findViewById(R.id.iv_achievement);
        cardEditProfile = view.findViewById(R.id.card_edit_profile);
        Button btnLogout = view.findViewById(R.id.btn_logout);

        // 初始化OkHttpClient
        client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build();

        // 获取用户凭证
        SharedPreferences sharedPreferences = requireActivity().getSharedPreferences("auth", Context.MODE_PRIVATE);
        token = sharedPreferences.getString("token", "");
        userId = sharedPreferences.getLong("userId", -1);

        // 加载用户数据
        loadUserData();

        // 设置点击事件
        cardEditProfile.setOnClickListener(v -> showEditDialog());
        btnLogout.setOnClickListener(v -> logout());

        return view;
    }

    // 加载用户数据
    private void loadUserData() {
        if (userId == -1) {
            showToast("用户未登录");
            return;
        }

        String url = URLHeader + "/software/software/user/info/" + userId;

        Request request = new Request.Builder()
                .url(url)
                .addHeader("token",  token)
                .get()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                showToast("加载用户信息失败: " + e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (!response.isSuccessful()) {
                    showToast("服务器错误: " + response.code());
                    return;
                }

                try (ResponseBody body = response.body()) {
                    if (body == null) {
                        showToast("服务器返回空响应");
                        return;
                    }

                    String jsonData = body.string();
                    Log.d("SettingsFragment", "用户信息响应: " + jsonData);

                    JSONObject json = new JSONObject(jsonData);

                    // 检查响应码
                    int code = json.getInt("code");
                    if (code == 0) {
                        // 获取用户对象
                        JSONObject userJson = json.getJSONObject("user");

                        // 使用Gson解析JSON
                        Gson gson = new Gson();
                        currentUser = gson.fromJson(userJson.toString(), UserEntity.class);

                        // 更新UI
                        requireActivity().runOnUiThread(() -> updateUserUI());
                    } else {
                        String msg = json.getString("msg");
                        showToast("加载失败: " + msg);
                    }
                } catch (JSONException e) {
                    showToast("JSON解析错误: " + e.getMessage());
                }
            }
        });
    }

    // 更新用户界面
    private void updateUserUI() {
        if (currentUser != null) {
            tvUsername.setText(currentUser.getUName());
            tvUserId.setText("ID: " + currentUser.getUserId());
            tvPoints.setText(String.valueOf(currentUser.getUPoints()));

            // 根据积分设置成就图标
            if (currentUser.getUPoints() > 5000) {
                tvUp.setText("已获得最高成就");
                ivAchievement.setImageResource(R.drawable.legend);
            } else if (currentUser.getUPoints() > 2000) {
                ivAchievement.setImageResource(R.drawable.xingyao);
                tvUp.setText("再获得" + (5000-currentUser.getUPoints()) + "分升级");
            } else if (currentUser.getUPoints() > 1000) {
                ivAchievement.setImageResource(R.drawable.diamond);
                tvUp.setText("再获得" + (2000-currentUser.getUPoints()) + "分升级");
            } else if (currentUser.getUPoints() > 500) {
                ivAchievement.setImageResource(R.drawable.gold);
                tvUp.setText("再获得" + (1000-currentUser.getUPoints()) + "分升级");
            } else if (currentUser.getUPoints() > 200) {
                ivAchievement.setImageResource(R.drawable.silver);
                tvUp.setText("再获得" + (500-currentUser.getUPoints()) + "分升级");
            } else if(currentUser.getUPoints() > -1){
                ivAchievement.setImageResource(R.drawable.qintong);
                tvUp.setText("再获得" + (200-currentUser.getUPoints()) + "分升级");
            }
        }
    }

    // 显示编辑对话框
    private void showEditDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle("修改个人信息");

        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_edit_profile, null);
        EditText etUsername = dialogView.findViewById(R.id.et_username);
        EditText etPassword = dialogView.findViewById(R.id.et_password);
        EditText etConfirmPassword = dialogView.findViewById(R.id.et_confirm_password);

        if (currentUser != null) {
            etUsername.setText(currentUser.getUName());
        }

        builder.setView(dialogView);

        builder.setPositiveButton("保存", (dialog, which) -> {
            String newUsername = etUsername.getText().toString().trim();
            String newPassword = etPassword.getText().toString().trim();
            String confirmPassword = etConfirmPassword.getText().toString().trim();

            if (!newPassword.isEmpty() && !newPassword.equals(confirmPassword)) {
                Toast.makeText(getContext(), "两次输入的密码不一致", Toast.LENGTH_SHORT).show();
                return;
            }

            updateUserInfo(newUsername, newPassword);
        });

        builder.setNegativeButton("取消", null);
        builder.show();
    }

    // 更新用户信息
    private void updateUserInfo(String newUsername, String newPassword) {
        if (currentUser == null) return;

        // 创建更新对象
        UserEntity updateUser = new UserEntity();
        updateUser.setUserId(currentUser.getUserId());

        boolean hasUpdate = false;

        // 检查用户名更新
        if (!newUsername.isEmpty() && !newUsername.equals(currentUser.getUName())) {
            updateUser.setUName(newUsername);
            hasUpdate = true;
        }

        // 检查密码更新
        if (!newPassword.isEmpty()) {
            updateUser.setPwd(newPassword);
            hasUpdate = true;
        }

        if (!hasUpdate) {
            Toast.makeText(getContext(), "未修改任何信息", Toast.LENGTH_SHORT).show();
            return;
        }

        String url = URLHeader + "/software/software/user/updatePwd";

        // 创建JSON请求体
        JSONObject jsonBody = new JSONObject();
        try {
            jsonBody.put("userId", updateUser.getUserId());
            if (updateUser.getUName() != null) {
                jsonBody.put("uName", updateUser.getUName());
            }
            if (updateUser.getPwd() != null) {
                jsonBody.put("pwd", updateUser.getPwd());
            }
        } catch (JSONException e) {
            Toast.makeText(getContext(), "创建请求数据失败", Toast.LENGTH_SHORT).show();
            return;
        }

        RequestBody body = RequestBody.create(
                jsonBody.toString().getBytes(StandardCharsets.UTF_8),
                MediaType.parse("application/json; charset=utf-8")
        );

        Request request = new Request.Builder()
                .url(url)
                .addHeader("token", token)
                .addHeader("Content-Type", "application/json")
                .post(body)
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                showToast("更新失败: " + e.getMessage());
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                try (ResponseBody body = response.body()) {
                    if (body == null) {
                        showToast("服务器返回空响应");
                        return;
                    }

                    String jsonData = body.string();
                    JSONObject json = new JSONObject(jsonData);


                    int code = json.getInt("code");
                    String msg = json.getString("msg");
//                    Log.d(TAG, "####传回的密码: " + pwd);

                    if (code == 0) {
                        showToast("更新成功，请重新登录");
                        // 重新登录
                        logout();
                    } else {
                        showToast("更新失败: " + msg);
                    }
                } catch (JSONException e) {
                    showToast("更新响应解析错误: " + e.getMessage());
                }
            }
        });
    }

    // 退出登录
    private void logout() {
        // 清除登录凭证
        SharedPreferences sharedPreferences = requireActivity().getSharedPreferences("auth", Context.MODE_PRIVATE);
        sharedPreferences.edit()
                .remove("token")
                .remove("userId")
                .apply();

        // 跳转到登录页
        Intent intent = new Intent(requireContext(), LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        requireActivity().finish();
    }

    // 显示Toast的辅助方法
    private void showToast(String message) {
        requireActivity().runOnUiThread(() ->
                Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show());
    }

    // 用户实体类 - 根据您的JSON结构修正
    private static class UserEntity {
        private Long userId;
        private String uName;
        private String pwd;
        private Long uPoints;
        private Integer status;
        private String lastLoginTime;
        private String creatTime;

        // Getters and Setters
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }

        public String getUName() { return uName; }
        public void setUName(String uName) { this.uName = uName; }

        public String getPwd() { return pwd; }
        public void setPwd(String pwd) { this.pwd = pwd; }


        public Long getUPoints() { return uPoints; }
        public void setUPoints(Long uPoints) { this.uPoints = uPoints; }

        public Integer getStatus() { return status; }
        public void setStatus(Integer status) { this.status = status; }

        public String getLastLoginTime() { return lastLoginTime; }
        public void setLastLoginTime(String lastLoginTime) { this.lastLoginTime = lastLoginTime; }

        public String getCreatTime() { return creatTime; }
        public void setCreatTime(String creatTime) { this.creatTime = creatTime; }
    }
}