package com.example.blindboxdemo;

import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.EditText;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;

import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;


import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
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

import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

public class RankFragment extends Fragment {
    private static final String TAG = "RankFragment";
    private static final String URL_HEADER = "http://192.168.50.14:8080";
    private static final String RANK_URL = URL_HEADER + "/software/software/user/leaderboard";

    private RecyclerView rvRankList;
    private RankAdapter adapter;
    private List<RankItem> rankList = new ArrayList<>();
    private OkHttpClient client;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_rank, container, false);
        rvRankList = view.findViewById(R.id.rv_rank_list);
        setupRecyclerView();
        initHttpClient();
        loadRankData();
        return view;
    }

    private void setupRecyclerView() {
        rvRankList.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new RankAdapter(rankList);
        rvRankList.setAdapter(adapter);

        // 添加分割线
        DividerItemDecoration divider = new DividerItemDecoration(getContext(), DividerItemDecoration.VERTICAL);
        rvRankList.addItemDecoration(divider);
    }

    private void initHttpClient() {
        client = new OkHttpClient.Builder()
                .addInterceptor(chain -> {
                    String token = getToken();
                    Log.d(TAG, "使用的Token: " + token); // 添加日志

                    Request original = chain.request();
                    Request request = original.newBuilder()
                            .addHeader("token", token)
                            .build();
                    return chain.proceed(request);
                })
                .build();
    }

    private String getToken() {
        return requireActivity().getSharedPreferences("auth", Context.MODE_PRIVATE)
                .getString("token", "");
    }

    private void loadRankData() {
        String token = getToken();
        Request request = new Request.Builder()
                .url(RANK_URL)
                .addHeader("token", token)
                .get()
                .build();



        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "排行榜请求失败: " + e.getMessage());
                showToast("加载排行榜失败");
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful() && response.body() != null) {
                    String json = response.body().string();
                    parseRankData(json);
                } else {
                    Log.e(TAG, "排行榜请求失败: " + response.code());
                    showToast("服务器返回错误: " + response.code());
                }
            }
        });
    }

    private void parseRankData(String json) {
        try {
            JSONObject jsonObject = new JSONObject(json);
            int code = jsonObject.getInt("code");

            if (code == 0) {
                // 获取page对象，然后从page中获取list数组
                JSONObject page = jsonObject.getJSONObject("page");
                JSONArray dataArray = page.getJSONArray("list");
                rankList.clear();

                for (int i = 0; i < dataArray.length(); i++) {
                    JSONObject item = dataArray.getJSONObject(i);
                    String nickname = item.getString("uName");
                    int points = item.getInt("uPoints");
                    rankList.add(new RankItem(i + 1, nickname, points));
                }

                requireActivity().runOnUiThread(() -> adapter.notifyDataSetChanged());
            } else {
                String msg = jsonObject.getString("msg");
                String token = getToken();
                Log.d(TAG, "使用的Token1: " + token);
                Log.e(TAG, "排行榜数据错误: " + msg);
                showToast(msg);
            }
        } catch (JSONException e) {
            Log.e(TAG, "JSON解析失败: " + e.getMessage());
            showToast("数据解析失败");
        }
    }
    private void showToast(String message) {
        requireActivity().runOnUiThread(() ->
                Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show());
    }

    private static class RankAdapter extends RecyclerView.Adapter<RankAdapter.ViewHolder> {
        private final List<RankItem> rankList;

        RankAdapter(List<RankItem> rankList) {
            this.rankList = rankList;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_rank, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            RankItem item = rankList.get(position);
            holder.tvName.setText(item.name);
            holder.tvPoints.setText(String.valueOf(item.points));
            holder.tvRank.setText(String.valueOf(item.rank));

            // 重置样式
            holder.tvRank.setVisibility(View.VISIBLE);
            holder.ivMedal.setVisibility(View.GONE);
            holder.rankBackground.setVisibility(View.INVISIBLE);

            // 设置默认样式
            int defaultTextColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.primary_text);
            int secondaryTextColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.secondary_text);
            holder.tvName.setTextColor(defaultTextColor);
            holder.tvPoints.setTextColor(secondaryTextColor);
            holder.tvRank.setTextColor(secondaryTextColor);

            // 前三名特殊样式
            switch (item.rank) {
                case 1:
                    setupTopRank(holder, R.color.gold, R.drawable.ic_gold_medal);
                    break;
                case 2:
                    setupTopRank(holder, R.color.silver, R.drawable.ic_silver_medal);
                    break;
                case 3:
                    setupTopRank(holder, R.color.bronze, R.drawable.ic_bronze_medal);
                    break;
                case 4:
                case 5:
                    // 4-5名特殊样式
                    holder.rankBackground.setVisibility(View.VISIBLE);
                    holder.rankBackground.setBackgroundTintList(ColorStateList.valueOf(
                            ContextCompat.getColor(holder.itemView.getContext(), R.color.highlight_background)
                    ));
                    holder.tvRank.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.highlight_text));
                    break;
            }
        }

        private void setupTopRank(ViewHolder holder, int colorRes, int medalRes) {
            int color = ContextCompat.getColor(holder.itemView.getContext(), colorRes);

            // 隐藏数字排名，显示奖牌
            holder.tvRank.setVisibility(View.GONE);
            holder.ivMedal.setVisibility(View.VISIBLE);
            holder.ivMedal.setImageResource(medalRes);
            holder.ivMedal.setColorFilter(color);

            // 设置文字颜色
            holder.tvName.setTextColor(color);
            holder.tvPoints.setTextColor(color);

            // 设置动画效果
            if (holder.itemView.getAnimation() == null) {
                Animation pulse = AnimationUtils.loadAnimation(holder.itemView.getContext(), R.anim.pulse);
                holder.itemView.startAnimation(pulse);
            }
        }

        // ViewHolder更新
        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvRank, tvName, tvPoints;
            ImageView ivMedal;
            View rankBackground;

            ViewHolder(View itemView) {
                super(itemView);
                tvRank = itemView.findViewById(R.id.tv_rank);
                tvName = itemView.findViewById(R.id.tv_name);
                tvPoints = itemView.findViewById(R.id.tv_points);
                ivMedal = itemView.findViewById(R.id.iv_medal);
                rankBackground = itemView.findViewById(R.id.rank_background);
            }
        }

//        @Override
//        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
//            RankItem item = rankList.get(position);
//            holder.tvRank.setText(String.valueOf(item.rank));
//            holder.tvName.setText(item.name);
//            holder.tvPoints.setText(String.valueOf(item.points));
//
//            // 设置默认字体大小
//            float defaultTextSize = holder.tvName.getTextSize();
//            float largeTextSize = defaultTextSize * 1.2f; // 增加20%的大小
//
//            // 设置默认颜色
//            int defaultColor = ContextCompat.getColor(holder.itemView.getContext(), R.color.grey);
//            holder.tvRank.setTextColor(defaultColor);
//            holder.tvName.setTextColor(defaultColor);
//            holder.tvPoints.setTextColor(defaultColor);
//
//            // 前三名特殊样式
//            if (item.rank == 1) {
//                int color = ContextCompat.getColor(holder.itemView.getContext(), R.color.gold);
//                holder.tvRank.setTextColor(color);
//                holder.tvName.setTextColor(color);
//                holder.tvPoints.setTextColor(color);
//
//                // 设置大号字体
//                setTextSize(holder, largeTextSize);
//            } else if (item.rank == 2) {
//                int color = ContextCompat.getColor(holder.itemView.getContext(), R.color.silver);
//                holder.tvRank.setTextColor(color);
//                holder.tvName.setTextColor(color);
//                holder.tvPoints.setTextColor(color);
//
//                // 设置稍小一号的字体
//                setTextSize(holder, largeTextSize * 0.95f);
//            } else if (item.rank == 3) {
//                int color = ContextCompat.getColor(holder.itemView.getContext(), R.color.Copper);
//                holder.tvRank.setTextColor(color);
//                holder.tvName.setTextColor(color);
//                holder.tvPoints.setTextColor(color);
//
//                // 设置稍小一号的字体
//                setTextSize(holder, largeTextSize * 0.9f);
//            }
//        }
//
//        // 辅助方法：设置所有文本的字体大小
//        private void setTextSize(ViewHolder holder, float size) {
//            holder.tvRank.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
//            holder.tvName.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
//            holder.tvPoints.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
//        }

        @Override
        public int getItemCount() {
            return rankList.size();
        }

    }

    private static class RankItem {
        int rank;
        String name;
        int points;

        RankItem(int rank, String name, int points) {
            this.rank = rank;
            this.name = name;
            this.points = points;
        }
    }
}