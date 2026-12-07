package com.puhovyk.telegramhelper;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private EditText tokenInput;
    private EditText chatIdInput;
    private EditText messageInput;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(22), dp(20), dp(24));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("PuhoVyk Telegram");
        title.setTextSize(25);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(title);

        TextView intro = new TextView(this);
        intro.setText("Невелика програма для надсилання повідомлень у вашу Telegram-групу через бота.");
        intro.setTextSize(15);
        intro.setPadding(0, dp(8), 0, dp(18));
        root.addView(intro);

        addLabel(root, "Токен бота");
        tokenInput = new EditText(this);
        tokenInput.setSingleLine(true);
        tokenInput.setHint("Вставте токен від BotFather");
        tokenInput.setInputType(129);
        root.addView(tokenInput, matchWrap());

        Button checkButton = new Button(this);
        checkButton.setText("Перевірити токен");
        root.addView(checkButton, matchWrap());

        addLabel(root, "ID групи");
        chatIdInput = new EditText(this);
        chatIdInput.setSingleLine(true);
        chatIdInput.setHint("Наприклад, -1001234567890");
        chatIdInput.setInputType(2 | 8192);
        root.addView(chatIdInput, matchWrap());

        Button findButton = new Button(this);
        findButton.setText("Знайти ID групи");
        root.addView(findButton, matchWrap());

        TextView help = new TextView(this);
        help.setText("Щоб знайти ID: спочатку надішліть у групу команду /id@PuhoVykAIBot, потім натисніть «Знайти ID групи».");
        help.setTextSize(13);
        help.setPadding(0, dp(4), 0, dp(10));
        root.addView(help);

        addLabel(root, "Повідомлення");
        messageInput = new EditText(this);
        messageInput.setHint("Напишіть текст для менеджера…");
        messageInput.setMinLines(4);
        messageInput.setGravity(48);
        root.addView(messageInput, matchWrap());

        Button sendButton = new Button(this);
        sendButton.setText("Надіслати в групу");
        root.addView(sendButton, matchWrap());

        status = new TextView(this);
        status.setText("Готово до роботи. Токен не зберігається у програмі.");
        status.setTextSize(14);
        status.setPadding(0, dp(16), 0, 0);
        root.addView(status);

        setContentView(scroll);

        checkButton.setOnClickListener(v -> checkToken());
        findButton.setOnClickListener(v -> findGroupId());
        sendButton.setOnClickListener(v -> sendMessage());
    }

    private void checkToken() {
        String token = token();
        if (token.isEmpty()) {
            show("Спочатку вставте токен бота.");
            return;
        }
        runRequest("Перевіряю токен…", () -> {
            JSONObject response = request("GET", "getMe", null);
            if (response.optBoolean("ok")) {
                JSONObject result = response.optJSONObject("result");
                String username = result == null ? "" : result.optString("username");
                return "Токен працює. Бот: @" + username;
            }
            throw new Exception(response.optString("description", "Telegram відхилив токен."));
        });
    }

    private void findGroupId() {
        String token = token();
        if (token.isEmpty()) {
            show("Спочатку вставте токен бота.");
            return;
        }
        runRequest("Шукаю групу в оновленнях бота…", () -> {
            JSONObject response = request("GET", "getUpdates", null);
            if (!response.optBoolean("ok")) {
                throw new Exception(response.optString("description", "Не вдалося отримати оновлення."));
            }
            JSONArray updates = response.optJSONArray("result");
            if (updates != null) {
                for (int i = updates.length() - 1; i >= 0; i--) {
                    JSONObject update = updates.optJSONObject(i);
                    if (update == null) continue;
                    JSONObject message = update.optJSONObject("message");
                    if (message == null) message = update.optJSONObject("channel_post");
                    if (message == null) continue;
                    JSONObject chat = message.optJSONObject("chat");
                    if (chat == null) continue;
                    String type = chat.optString("type");
                    if ("group".equals(type) || "supergroup".equals(type)) {
                        String id = chat.optString("id");
                        runOnUiThread(() -> chatIdInput.setText(id));
                        return "Знайшов групу. ID: " + id;
                    }
                }
            }
            throw new Exception("Оновлень із групи поки немає. Надішліть у групу /id@PuhoVykAIBot і натисніть кнопку ще раз.");
        });
    }

    private void sendMessage() {
        String token = token();
        String chatId = chatIdInput.getText().toString().trim();
        String text = messageInput.getText().toString().trim();
        if (token.isEmpty()) { show("Вставте токен бота."); return; }
        if (chatId.isEmpty()) { show("Спочатку знайдіть або введіть ID групи."); return; }
        if (text.isEmpty()) { show("Введіть текст повідомлення."); return; }

        runRequest("Надсилаю повідомлення…", () -> {
            JSONObject body = new JSONObject();
            body.put("chat_id", chatId);
            body.put("text", text);
            body.put("parse_mode", "HTML");
            JSONObject response = request("POST", "sendMessage", body);
            if (response.optBoolean("ok")) return "Повідомлення успішно надіслано в Telegram-групу.";
            throw new Exception(response.optString("description", "Не вдалося надіслати повідомлення."));
        });
    }

    private JSONObject request(String method, String endpoint, JSONObject body) throws Exception {
        String urlText = "https://api.telegram.org/bot" + token() + "/" + endpoint;
        HttpURLConnection connection = (HttpURLConnection) new URL(urlText).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(15000);
        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream output = connection.getOutputStream()) { output.write(data); }
        }
        int code = connection.getResponseCode();
        InputStream stream = code >= 200 && code < 400 ? connection.getInputStream() : connection.getErrorStream();
        StringBuilder result = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) result.append(line);
        } finally {
            connection.disconnect();
        }
        return new JSONObject(result.toString());
    }

    private interface RequestTask { String run() throws Exception; }

    private void runRequest(String loading, RequestTask task) {
        show(loading);
        executor.execute(() -> {
            try {
                String result = task.run();
                runOnUiThread(() -> show(result));
            } catch (Exception e) {
                runOnUiThread(() -> show("Помилка: " + e.getMessage()));
            }
        });
    }

    private String token() {
        return tokenInput == null ? "" : tokenInput.getText().toString().trim();
    }

    private void show(String text) {
        if (status != null) status.setText(text);
    }

    private void addLabel(LinearLayout root, String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(16);
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        label.setPadding(0, dp(10), 0, dp(4));
        root.addView(label);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
