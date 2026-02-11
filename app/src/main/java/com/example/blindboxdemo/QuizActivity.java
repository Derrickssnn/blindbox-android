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
    private ScrollView scrollView;
    public static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
    private static final String DASHSCOPE_API_KEY = "sk-cb37bb85e1b94fc9aea16b463a38cf42";
//    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
//    private static final String APP_ID = "a8be4649-4027-4f6a-b371-342e78f2674f";
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quiz);

        drawerLayout = findViewById(R.id.drawer_layout);
        knowledgeDrawer = findViewById(R.id.knowledge_drawer);
        scrollView = findViewById(R.id.scroll_view); // 需要给ScrollView添加id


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

        String url = URLHeader + "/software/software/question/questionList";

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

//    private void openKnowledgeDrawer() {
//        // 设置抽屉内容
//        tvKnowledgeContent = findViewById(R.id.tv_knowledge_content);
//        tvKnowledgeContent.setText("思考中...");
//
//        // 打开抽屉
//        drawerLayout.openDrawer(GravityCompat.END);
//
//        // 取消之前的AI请求（如果有）
//        cancelCurrentAIRequest();
//
//        // 获取当前题目内容作为提示
//        if (!questionList.isEmpty() && currentQuestionIndex >= 0 && currentQuestionIndex < questionList.size()) {
//            Question currentQuestion = questionList.get(currentQuestionIndex);
//            String content = currentQuestion.getContent();
//
//            // 截取部分内容避免过长
//            String query = content.length() > 200 ? content.substring(0, 200) + "..." : content;
//            query = "请为这道题目提供知识提示：" + query;
//
//            createConversationForAI(query);
//        } else {
//            createConversationForAI("请为答题者提供一些通用的知识提示");
//        }
//    }

    private void openKnowledgeDrawer() {
        // 1. UI 初始化
        tvKnowledgeContent = findViewById(R.id.tv_knowledge_content);
        tvKnowledgeContent.setText("AI 老师正在读题...");
        drawerLayout.openDrawer(GravityCompat.END);

        // 2. 取消旧请求
        if (currentAiCall != null && !currentAiCall.isCanceled()) {
            currentAiCall.cancel();
        }

        // 3. 检查是否有题目
        if (questionList == null || questionList.isEmpty() || currentQuestionIndex < 0 || currentQuestionIndex >= questionList.size()) {
            requestQwenAI("你好，请为我介绍一下你自己。");
            return;
        }

        // 4. 获取题目数据
        Question q = questionList.get(currentQuestionIndex);
        String[] options = q.getOptionsArray(); // 确保 Question 类里有这个方法

        // 5. 拼接选项字符串 (用 StringBuilder 避免内存浪费)
        StringBuilder sbOptions = new StringBuilder();
        if (options != null && options.length > 0) {
            char label = 'A';
            for (String opt : options) {
                sbOptions.append(label).append(". ").append(opt).append("\n");
                label++;
            }
        }

        // 6. 构造 Prompt (提示词)
        // 这里使用了简单的字符串拼接，你可以随意修改中文部分
        String prompt = "你是一位循循善诱的老师，请你为给在答题的学生一点提示。\n\n" +
                "【题目】：" + q.getContent() + "\n" +
                "【选项】：\n" + sbOptions.toString() + "\n\n" +
                "要求：\\n1. 回答不超过200字；\\n2. 解析知识点和选项；\\n3. 不要给出正确答案。";

        // 7. 发送请求
        requestQwenAI(prompt);
    }


    private void requestQwenAI(String prompt) {
        // 1. 初始化 UI
        runOnUiThread(() -> {
            tvKnowledgeContent.setText("AI 老师正在思考中...\n");
        });

        String url = "https://dashscope.aliyuncs.com/api/v1/services/aigc/text-generation/generation";

        JSONObject requestBody = new JSONObject();
        try {
            JSONObject message = new JSONObject();
            message.put("role", "user");
            message.put("content", prompt);

            JSONArray messages = new JSONArray();
            messages.put(message);

            JSONObject input = new JSONObject();
            input.put("messages", messages);

            JSONObject parameters = new JSONObject();
            parameters.put("incremental_output", true); // 增量输出
            parameters.put("result_format", "message");

            requestBody.put("model", "qwen-turbo");
            requestBody.put("input", input);
            requestBody.put("parameters", parameters);
            // 注意：这里保留，虽然主要靠 Header 控制，但加上也不冲突
            // requestBody.put("stream", true);

        } catch (JSONException e) {
            e.printStackTrace();
            return;
        }

        Request request = new Request.Builder()
                .url(url)
                .post(RequestBody.create(JSON, requestBody.toString()))
                .addHeader("Authorization", "Bearer " + DASHSCOPE_API_KEY)
                .addHeader("Content-Type", "application/json")
                .addHeader("X-DashScope-SSE", "enable") // 【关键修改】必须加这个 Header 才能开启流式！
                .build();

        currentAiCall = aiClient.newCall(request);

        // 用于拼接内容
        final StringBuilder contentBuilder = new StringBuilder();
        // 标记是否已经清理过初始提示
        final boolean[] isFirstToken = {true};

        currentAiCall.enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.e("AI_DEBUG", "请求失败: " + e.getMessage());
                runOnUiThread(() -> {
                    if (!call.isCanceled()) {
                        tvKnowledgeContent.setText("网络请求失败: " + e.getMessage());
                    }
                });
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (!response.isSuccessful()) {
                    String errorBody = response.body() != null ? response.body().string() : "";
                    Log.e("AI_DEBUG", "API 报错: " + response.code() + " - " + errorBody);
                    runOnUiThread(() -> tvKnowledgeContent.setText("API 请求失败 (" + response.code() + ")"));
                    return;
                }

                try (InputStream inputStream = response.body().byteStream();
                     BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream))) {

                    String line;
                    while ((line = reader.readLine()) != null) {
                        // 跳过空行
                        if (line.trim().isEmpty()) continue;

                        // 1. 处理流式数据 (data: ...)
                        if (line.startsWith("data:")) {
                            handleStreamLine(line, contentBuilder, isFirstToken, scrollView);
                        }
                        // 2. 【兜底逻辑】处理非流式数据 (直接是 JSON 对象)
                        // 你的日志显示之前进入了这里，现在加上处理逻辑，万一不是流式也能显示
                        else if (line.trim().startsWith("{")) {
                            handleJsonLine(line, contentBuilder, isFirstToken, scrollView);
                        } else {
                            Log.w("AI_DEBUG", "忽略未知行: " + line);
                        }
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                    Log.e("AI_DEBUG", "解析异常: " + e.getMessage());
                }
            }
        });
    }

    // 抽取出来的处理流式行的方法
    private void handleStreamLine(String line, StringBuilder contentBuilder, boolean[] isFirstToken, ScrollView scrollView) {
        String jsonStr = line.substring(5).trim(); // 去掉 "data:"
        if ("[DONE]".equals(jsonStr)) return;

        try {
            parseAndAppend(jsonStr, contentBuilder, isFirstToken, scrollView);
        } catch (JSONException e) {
            Log.e("AI_DEBUG", "流式JSON解析错误: " + jsonStr);
        }
    }

    // 抽取出来的处理普通JSON行的方法（针对你日志里出现的情况）
    private void handleJsonLine(String line, StringBuilder contentBuilder, boolean[] isFirstToken, ScrollView scrollView) {
        try {
            // 直接解析整行 JSON
            parseAndAppend(line, contentBuilder, isFirstToken, scrollView);
        } catch (JSONException e) {
            Log.e("AI_DEBUG", "普通JSON解析错误: " + line);
        }
    }

    // 通用的解析逻辑
    private void parseAndAppend(String jsonStr, StringBuilder contentBuilder, boolean[] isFirstToken, ScrollView scrollView) throws JSONException {
        JSONObject jsonResponse = new JSONObject(jsonStr);

        if (jsonResponse.has("output")) {
            JSONObject output = jsonResponse.getJSONObject("output");
            JSONArray choices = output.getJSONArray("choices");
            if (choices.length() > 0) {
                JSONObject firstChoice = choices.getJSONObject(0);
                JSONObject msg = firstChoice.getJSONObject("message");

                // 获取内容
                String content = msg.optString("content", "");

                if (!content.isEmpty()) {
                    contentBuilder.append(content);

                    final String currentText = contentBuilder.toString();
                    runOnUiThread(() -> {
                        // 如果是第一次收到字，先清空之前的"思考中..."
                        if (isFirstToken[0]) {
                            tvKnowledgeContent.setText("");
                            isFirstToken[0] = false;
                        }
                        tvKnowledgeContent.setText(currentText);

                        if (scrollView != null) {
                            scrollView.fullScroll(View.FOCUS_DOWN);
                        }
                    });
                }
            }
        }
    }

    private void cancelCurrentAIRequest() {
        if (currentAiCall != null && !currentAiCall.isCanceled()) {
            currentAiCall.cancel();
        }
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