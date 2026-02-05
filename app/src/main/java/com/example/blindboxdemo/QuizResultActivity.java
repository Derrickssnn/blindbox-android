package com.example.blindboxdemo;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;

import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.widget.Toolbar;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;


import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Serializable;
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

public class QuizResultActivity extends AppCompatActivity {
    private RecyclerView recyclerView;
    private TextView tvScoreSummary, tvScoreDetails;
    private ProgressBar progressScore;
    private Button btnContinue;
    private List<QuizActivity.Question> questionList;
    private int totalScore;
    private static final String URLHeader = "http://192.168.50.14:8080";
    private static final String TAG = "QuizResultActivity";
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quiz_result);

        // 接收数据
        questionList = (List<QuizActivity.Question>) getIntent().getSerializableExtra("questions");
        totalScore = getIntent().getIntExtra("totalScore", 0);

        // 初始化视图
        recyclerView = findViewById(R.id.recyclerView);
        tvScoreSummary = findViewById(R.id.tv_score_summary);
        tvScoreDetails = findViewById(R.id.tv_score_details);
        progressScore = findViewById(R.id.progress_score);
        btnContinue = findViewById(R.id.btn_continue);
        Toolbar toolbar = findViewById(R.id.toolbar);

        // 设置Toolbar
        setSupportActionBar(toolbar);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        getSupportActionBar().setDisplayShowHomeEnabled(true);

        // 显示总分
        int totalPossible = questionList.stream().mapToInt(QuizActivity.Question::getPoints).sum();
        int correctCount = (int) questionList.stream().filter(QuizActivity.Question::isCorrect).count();
        int percentage = totalPossible > 0 ? (correctCount * 10) : 0;

        tvScoreSummary.setText(String.format("得分: %d/%d", totalScore, totalPossible));
        tvScoreDetails.setText(String.format("答对 %d/%d 题 | 正确率 %d%%",
                correctCount, questionList.size(), percentage));
        // 设置进度条
        progressScore.setMax(totalPossible);
        progressScore.setProgress(totalScore);

        // 设置RecyclerView
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(new ResultAdapter(questionList));

        // 提交答题记录到后端
        submitAnswerRecord();

        // 继续答题按钮点击事件
        btnContinue.setOnClickListener(v -> {
            // 返回到答题界面
            Intent intent = new Intent(QuizResultActivity.this, QuizActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
            finish();
        });
    }

    @Override
    public boolean onSupportNavigateUp() {
        // 处理返回按钮点击
        finish();
        return true;
    }

    private void submitAnswerRecord() {
        SharedPreferences authPrefs = getSharedPreferences("auth", MODE_PRIVATE);
        String token = authPrefs.getString("token", "");
        long userId = authPrefs.getLong("userId", -1);
        String userName = authPrefs.getString("userName", "");

        Log.d(TAG, "用户名: " + userName);

        if (token.isEmpty() || userId == -1) {
            return;
        }

        JSONArray answerArray = new JSONArray();
        for (QuizActivity.Question question : questionList) {
            JSONObject answerObj = new JSONObject();
            try {
                answerObj.put("quesId", question.getQuesId());
                answerObj.put("answer", question.getUserAnswer() != null ? question.getUserAnswer() : "");
            } catch (JSONException e) {
                e.printStackTrace();
            }
            answerArray.put(answerObj);
        }

        JSONObject requestBody = new JSONObject();
        try {
            requestBody.put("userId", userId);
            requestBody.put("score", totalScore);
            requestBody.put("userName", userName);
            requestBody.put("answers", answerArray);
            Log.d(TAG, "提交的分数: " + totalScore);
        } catch (JSONException e) {
            e.printStackTrace();
        }

        OkHttpClient client = new OkHttpClient();
        Request request = new Request.Builder()
                .url(URLHeader + "/software/software/records/saveBatchRecords")
                .addHeader("token", token)
                .post(RequestBody.create(MediaType.parse("application/json"), requestBody.toString()))
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e(TAG, "提交答题记录失败", e);
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (!response.isSuccessful()) {
                    Log.e(TAG, "提交答题记录失败: " + response.code());
                }
            }
        });
    }

    // RecyclerView适配器
    private static class ResultAdapter extends RecyclerView.Adapter<ResultAdapter.ViewHolder> {
        private final List<QuizActivity.Question> questions;

        public ResultAdapter(List<QuizActivity.Question> questions) {
            this.questions = questions;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_question_result, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            QuizActivity.Question question = questions.get(position);
            holder.tvQuestion.setText(String.format("Q%d: %s", position + 1, question.getContent()));

            // 显示用户答案
            String userAnswer = question.getUserAnswer();
            if (userAnswer == null || userAnswer.isEmpty()) {
                holder.tvUserAnswer.setText("未作答");
                holder.tvUserAnswer.setTextColor(Color.RED);
            } else {
                holder.tvUserAnswer.setText("你的答案: " + userAnswer);
                holder.tvUserAnswer.setTextColor(
                        question.isCorrect() ? Color.GREEN : Color.RED);
            }

            // 显示正确答案和解析
            holder.tvCorrectAnswer.setText("正确答案: " + question.getCorrectAnswer());
            holder.tvExplanation.setText("解析: " + question.getExplanation());

            // 设置解析文本样式
            if (question.isCorrect()) {
                holder.tvExplanation.setTextColor(Color.parseColor("#4CAF50")); // 绿色
            } else {
                holder.tvExplanation.setTextColor(Color.parseColor("#F44336")); // 红色
            }
        }

        @Override
        public int getItemCount() {
            return questions.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvQuestion, tvUserAnswer, tvCorrectAnswer, tvExplanation;

            ViewHolder(View view) {
                super(view);
                tvQuestion = view.findViewById(R.id.tv_question);
                tvUserAnswer = view.findViewById(R.id.tv_user_answer);
                tvCorrectAnswer = view.findViewById(R.id.tv_correct_answer);
                tvExplanation = view.findViewById(R.id.tv_explanation);
            }
        }
    }
}