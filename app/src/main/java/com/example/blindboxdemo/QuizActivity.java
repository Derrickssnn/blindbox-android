package com.example.blindboxdemo;
//先给接口调出来，把十道题目全部显示在页面，再去修改textview，每次显示一个题目，然后用一个list保存答案，提交后跳转到结果页面，并且把答案发送给后端。


import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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


public class QuizActivity extends AppCompatActivity {
    private static final String TAG = "QuizActivity";
    private ViewPager2 viewPager;
    private TextView tvQuestionCounter;
    private Button btnPrev, btnNext, btnSubmit;
    private QuizPagerAdapter adapter;
    private List<Question> questionList = new ArrayList<>();
    private int currentQuestionIndex = 0;
    private SharedPreferences sharedPreferences;
    private static final String URLHeader = "http://192.168.50.14:8080";
    private OkHttpClient client;
    private DrawerLayout drawerLayout;
    private LinearLayout knowledgeDrawer;
    private TextView tvKnowledgeContent;
    private OkHttpClient aiClient;
    private Call currentAiCall;
    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
    private static final String AUTHORIZATION_TOKEN = "bce-v3/ALTAK-wI9ogUDTaY191WfnfBWyW/82cae79be82275e4e4d9b8e77282cf914a7664d2";
    private static final String APP_ID = "a8be4649-4027-4f6a-b371-342e78f2674f";
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quiz);

        drawerLayout = findViewById(R.id.drawer_layout);
        knowledgeDrawer = findViewById(R.id.knowledge_drawer);
        ScrollView scrollView = findViewById(R.id.scroll_view); // 需要给ScrollView添加id

        initViews();
        initClient();
        setupToolbar();
        fetchQuestions();
        initAIClient();
    }

    private void initAIClient() {
        aiClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();
    }
    private void initViews() {
        viewPager = findViewById(R.id.viewPager);
        tvQuestionCounter = findViewById(R.id.tv_question_counter);
        btnPrev = findViewById(R.id.btn_prev);
        btnNext = findViewById(R.id.btn_next);
        btnSubmit = findViewById(R.id.btn_submit);
        sharedPreferences = getSharedPreferences("auth", MODE_PRIVATE);

        // 设置ViewPager禁止滑动（避免误操作）
        viewPager.setUserInputEnabled(false);
    }

    private void initClient() {
        client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build();
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        getSupportActionBar().setTitle("答题挑战");
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.quiz_menu, menu);
        return true;
    }


    private void fetchQuestions() {
        String token = sharedPreferences.getString("token", "");
        long userId = sharedPreferences.getLong("userId", -1);

        if (token.isEmpty() || userId == -1) {
            showToast("请先登录");
            finish();
            return;
        }

        String url = URLHeader + "/software//software/question/questionList";

        Request request = new Request.Builder()
                .url(url)
                .addHeader("token", token)
                .get()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> showToast("题目加载失败: " + e.getMessage()));
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (!response.isSuccessful()) {
                    runOnUiThread(() -> showToast("请求失败: " + response.code()));
                    return;
                }

                try {
                    String jsonData = response.body().string();
                    JSONObject json = new JSONObject(jsonData);

                    if (json.getInt("code") == 0) {
                        JSONArray questions = json.getJSONArray("questionList");
                        for (int i = 0; i < questions.length(); i++) {
                            JSONObject q = questions.getJSONObject(i);
                            Question question = new Question(
                                    q.getLong("quesId"),
                                    q.getString("content"),
                                    q.getString("subject"),
                                    q.getInt("difficulty"),
                                    q.getString("answer"),
                                    q.getString("explanation"),
                                    q.getString("options"),
                                    q.getInt("points")
                            );
                            questionList.add(question);
                        }

                        runOnUiThread(() -> setupQuizView());
                    } else {
                        runOnUiThread(() -> {
                            try {
                                showToast("获取题目失败: " + json.getString("msg"));
                            } catch (JSONException e) {
                                e.printStackTrace();
                            }
                        });
                    }
                } catch (Exception e) {
                    runOnUiThread(() -> showToast("解析错误: " + e.getMessage()));
                }
            }
        });
    }

    private void setupQuizView() {
        if (questionList.isEmpty()) {
            showToast("没有获取到题目");
            finish();
            return;
        }

        adapter = new QuizPagerAdapter(this, questionList);
        viewPager.setAdapter(adapter);

        // 设置题目计数器
        updateQuestionCounter();

        // 按钮事件
        btnPrev.setOnClickListener(v -> navigateToQuestion(currentQuestionIndex - 1));
        btnNext.setOnClickListener(v -> navigateToQuestion(currentQuestionIndex + 1));
        btnSubmit.setOnClickListener(v -> submitAnswers());

        // 初始按钮状态
        updateNavigationButtons();
    }

    private void navigateToQuestion(int position) {
        if (position < 0 || position >= questionList.size()) return;

        // 保存当前题目答案
        saveCurrentAnswer();

        viewPager.setCurrentItem(position, true);
        currentQuestionIndex = position;
        updateQuestionCounter();
        updateNavigationButtons();
    }

    private void saveCurrentAnswer() {
        Fragment fragment = getSupportFragmentManager()
                .findFragmentByTag("f" + viewPager.getCurrentItem());

        if (fragment instanceof QuizItemFragment) {
            ((QuizItemFragment) fragment).saveSelection();
        }
    }

    private void updateQuestionCounter() {
        tvQuestionCounter.setText(String.format("题目: %d/%d",
                currentQuestionIndex + 1, questionList.size()));
    }

    private void updateNavigationButtons() {
        btnPrev.setVisibility(currentQuestionIndex > 0 ? View.VISIBLE : View.INVISIBLE);
        btnNext.setVisibility(currentQuestionIndex < questionList.size() - 1 ?
                View.VISIBLE : View.INVISIBLE);
        btnSubmit.setVisibility(currentQuestionIndex == questionList.size() - 1 ?
                View.VISIBLE : View.INVISIBLE);
    }

    private void submitAnswers() {
        saveCurrentAnswer();

        // 计算得分
        int totalScore = 0;
        for (Question question : questionList) {
            if (question.getUserAnswer() != null &&
                    question.getUserAnswer().equals(question.getCorrectAnswer())) {
                totalScore += question.getPoints();
            }
        }

        // 跳转到结果解析界面
        Intent intent = new Intent(QuizActivity.this, QuizResultActivity.class);
        intent.putExtra("questions", (Serializable) questionList);
        intent.putExtra("totalScore", totalScore);
        startActivity(intent);
        finish();
    }

    private void showToast(String message) {
        runOnUiThread(() -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show());
    }

    // 题目模型类
    public static class Question implements Serializable {
        private final long quesId;
        private final String content;
        private final String subject;
        private final int difficulty;
        private final String correctAnswer;
        private final String explanation;
        private final String options;
        private final int points;
        private String userAnswer;  // 用户选择的答案

        public Question(long quesId, String content, String subject, int difficulty,
                        String correctAnswer, String explanation, String options, int points) {
            this.quesId = quesId;
            this.content = content;
            this.subject = subject;
            this.difficulty = difficulty;
            this.correctAnswer = correctAnswer;
            this.explanation = explanation;
            this.options = options;
            this.points = points;
        }

        // Getters
        public long getQuesId() {
            return quesId;
        }

        public String getContent() {
            return content;
        }

        public String getSubject() {
            return subject;
        }

        public int getDifficulty() {
            return difficulty;
        }

        public String getCorrectAnswer() {
            return correctAnswer;
        }

        public String getExplanation() {
            return explanation;
        }

        public String getOptions() {
            return options;
        }

        public int getPoints() {
            return points;
        }

        public String getUserAnswer() {
            return userAnswer;
        }

        // Setter for user answer
        public void setUserAnswer(String userAnswer) {
            this.userAnswer = userAnswer;
        }

        // 获取选项数组
        public String[] getOptionsArray() {
            // 使用正则表达式分割选项（两个以上空格作为分隔符）
            return options.split("\\s{2,}");
        }

        // 检查用户是否回答了该问题
        public boolean isAnswered() {
            return userAnswer != null && !userAnswer.isEmpty();
        }

        // 检查用户答案是否正确
        public boolean isCorrect() {
            return isAnswered() && userAnswer.equals(correctAnswer);
        }




    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        } else if (item.getItemId() == R.id.menu_knowledge_card) {
            // 打开知识卡片抽屉
            openKnowledgeDrawer();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void openKnowledgeDrawer() {
        // 设置抽屉内容
        tvKnowledgeContent = findViewById(R.id.tv_knowledge_content);
        tvKnowledgeContent.setText("思考中...");

        // 打开抽屉
        drawerLayout.openDrawer(GravityCompat.END);

        // 取消之前的AI请求（如果有）
        cancelCurrentAIRequest();

        // 获取当前题目内容作为提示
        if (!questionList.isEmpty() && currentQuestionIndex >= 0 && currentQuestionIndex < questionList.size()) {
            Question currentQuestion = questionList.get(currentQuestionIndex);
            String content = currentQuestion.getContent();

            // 截取部分内容避免过长
            String query = content.length() > 200 ? content.substring(0, 200) + "..." : content;
            query = "请为这道题目提供知识提示：" + query;

            createConversationForAI(query);
        } else {
            createConversationForAI("请为答题者提供一些通用的知识提示");
        }
    }

    private void cancelCurrentAIRequest() {
        if (currentAiCall != null && !currentAiCall.isCanceled()) {
            currentAiCall.cancel();
        }
    }

    private void createConversationForAI(String query) {
        String url = "https://qianfan.baidubce.com/v2/app/conversation";

        JSONObject jsonBody = new JSONObject();
        try {
            jsonBody.put("app_id", APP_ID);
        } catch (JSONException e) {
            e.printStackTrace();
        }

        RequestBody body = RequestBody.create(JSON, jsonBody.toString());

        Request request = new Request.Builder()
                .url(url)
                .post(body)
                .header("Authorization", "Bearer " + AUTHORIZATION_TOKEN)
                .header("Content-Type", "application/json")
                .build();

        currentAiCall = aiClient.newCall(request);
        currentAiCall.enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    if (!call.isCanceled()) {
                        tvKnowledgeContent.setText("请求失败: " + e.getMessage());
                    }
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    String responseBody = response.body().string();
                    try {
                        JSONObject jsonResponse = new JSONObject(responseBody);
                        String conversationId = jsonResponse.getString("conversation_id");
                        executeConversationForAI(conversationId, query);
                    } catch (JSONException e) {
                        runOnUiThread(() -> tvKnowledgeContent.setText("解析会话ID失败"));
                    }
                } else {
                    runOnUiThread(() -> tvKnowledgeContent.setText("请求失败: " + response.code()));
                }
            }
        });
    }

    private void executeConversationForAI(String conversationId, String query) {
        String url = "https://qianfan.baidubce.com/v2/app/conversation/runs";
        JSONObject jsonBody = new JSONObject();
        try {
            jsonBody.put("app_id", APP_ID);
            jsonBody.put("query", query);
            jsonBody.put("stream", true);
            jsonBody.put("conversation_id", conversationId);
        } catch (JSONException e) {
            e.printStackTrace();
        }

        RequestBody body = RequestBody.create(JSON, jsonBody.toString());

        Request request = new Request.Builder()
                .url(url)
                .post(body)
                .header("Authorization", "Bearer " + AUTHORIZATION_TOKEN)
                .header("Content-Type", "application/json")
                .build();

        currentAiCall = aiClient.newCall(request);
        currentAiCall.enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                runOnUiThread(() -> {
                    if (!call.isCanceled()) {
                        tvKnowledgeContent.setText("请求失败: " + e.getMessage());
                    }
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (!response.isSuccessful()) {
                    runOnUiThread(() -> tvKnowledgeContent.setText("请求失败: " + response.code()));
                    return;
                }

                InputStream inputStream = response.body().byteStream();
                BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream));
                String line;
                final StringBuilder fullResponse = new StringBuilder();

                try {
                    while ((line = reader.readLine()) != null) {
                        if (line.startsWith("data: ")) {
                            String jsonData = line.substring(6).trim();
                            if (jsonData.isEmpty()) continue;

                            try {
                                JSONObject jsonObject = new JSONObject(jsonData);
                                if (jsonObject.has("answer")) {
                                    final String answerChunk = jsonObject.getString("answer");
                                    fullResponse.append(answerChunk);

                                    runOnUiThread(() -> {
                                        tvKnowledgeContent.setText(fullResponse.toString());

                                        // 自动滚动到底部
                                        ScrollView scrollView = findViewById(R.id.scroll_view);
                                        if (scrollView != null) {
                                            scrollView.post(() -> scrollView.fullScroll(View.FOCUS_DOWN));
                                        }
                                    });
                                }
                            } catch (JSONException e) {
                                Log.e("AI", "解析JSON失败", e);
                            }
                        }
                    }
                } catch (Exception e) {
                    Log.e("AI", "读取流失败", e);
                } finally {
                    try {
                        reader.close();
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cancelCurrentAIRequest();
    }



    // ViewPager适配器
    private static class QuizPagerAdapter extends FragmentStateAdapter {
        private final List<Question> questions;

        public QuizPagerAdapter(FragmentActivity fa, List<Question> questions) {
            super(fa);
            this.questions = questions;
        }

        @Override
        public Fragment createFragment(int position) {
            return QuizItemFragment.newInstance(questions.get(position));
        }

        @Override
        public int getItemCount() {
            return questions.size();
        }
    }

    // 单个题目Fragment
    public static class QuizItemFragment extends Fragment {
        private Question question;
        private RadioGroup optionsGroup;

        public static QuizItemFragment newInstance(Question question) {
            QuizItemFragment fragment = new QuizItemFragment();
            Bundle args = new Bundle();
            args.putSerializable("question", question);
            fragment.setArguments(args);
            return fragment;
        }

        @Override
        public void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            if (getArguments() != null) {
                question = (Question) getArguments().getSerializable("question");
            }
        }

        @Override
        public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
            View view = inflater.inflate(R.layout.fragment_quiz_item, container, false);

            TextView tvContent = view.findViewById(R.id.tv_question_content);
            TextView tvSubject = view.findViewById(R.id.tv_subject);
            TextView tvDifficulty = view.findViewById(R.id.tv_difficulty);
            optionsGroup = view.findViewById(R.id.options_group);

            tvContent.setText(question.getContent());
            tvSubject.setText("科目: " + question.getSubject());
            tvDifficulty.setText("难度: " + question.getDifficulty());

            // 动态添加选项
            String[] options = question.getOptionsArray();
            for (int i = 0; i < options.length; i++) {
                RadioButton rb = new RadioButton(getContext());
                rb.setText(options[i]);
                rb.setId(View.generateViewId());
                rb.setTag(Character.toString((char) ('A' + i)));
                optionsGroup.addView(rb);

                // 恢复已选答案
                if (question.getUserAnswer() != null &&
                        question.getUserAnswer().equals(rb.getTag())) {
                    rb.setChecked(true);
                }
            }

            return view;
        }

        public void saveSelection() {
            int selectedId = optionsGroup.getCheckedRadioButtonId();
            if (selectedId != -1) {
                RadioButton selected = optionsGroup.findViewById(selectedId);
                question.setUserAnswer((String) selected.getTag());
            }
        }
    }
}