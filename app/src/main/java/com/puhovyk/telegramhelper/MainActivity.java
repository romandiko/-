package com.puhovyk.telegramhelper;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.speech.RecognizerIntent;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

public class MainActivity extends Activity {
    private static final int REQUEST_VOICE = 4101;
    private static final int REQUEST_FILE = 4102;
    private static final String PREFS = "puhovyk_secure_settings";
    private static final String KEY_ALIAS = "PuhoVykAIAssistantKey";
    private static final String MODEL = "gpt-5.4-mini";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final ArrayList<JSONObject> conversation = new ArrayList<>();

    private EditText apiKeyInput, botTokenInput, groupIdInput, composer;
    private TextView status, tableTextPreview;
    private LinearLayout chatMessages, tablePanel, answerActions;
    private ScrollView chatScrollView;
    private ImageView tableImagePreview;
    private String lastAssistantText = "";
    private String pendingImageBase64 = null;
    private String pendingImageMime = null;
    private String pendingImageName = null;
    private String attachedText = "";
    private List<List<String>> lastTable = new ArrayList<>();
    private Bitmap lastTableBitmap;
    private File lastXlsxFile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildInterface();
        loadSettings();
        addBubble("assistant", "Привет! Я PuhoVyk AI Assistant. Напиши или надиктуй задачу, приложи фото или Excel. Я подготовлю текст, таблицу и файлы. Перед отправкой в Telegram ты увидишь результат и подтвердишь отправку.");
    }

    private void buildInterface() {
        ScrollView page = new ScrollView(this);
        page.setFillViewport(true);
        page.setBackgroundColor(Color.rgb(244, 246, 250));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(14), dp(16), dp(28));
        page.addView(root);

        TextView title = new TextView(this);
        title.setText("PuhoVyk AI Assistant");
        title.setTextColor(Color.rgb(24, 34, 52));
        title.setTextSize(25);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Голос • ChatGPT • таблицы • Telegram");
        subtitle.setTextColor(Color.rgb(100, 111, 128));
        subtitle.setTextSize(13);
        subtitle.setPadding(0, dp(3), 0, dp(12));
        root.addView(subtitle);

        LinearLayout settings = panel();
        root.addView(settings);
        TextView settingsTitle = label("Подключения");
        settings.addView(settingsTitle);

        apiKeyInput = field("OpenAI API key (ключ API платформы)", true);
        settings.addView(apiKeyInput, matchWrap());
        botTokenInput = field("Новый токен Telegram-бота", true);
        settings.addView(botTokenInput, matchWrap());
        groupIdInput = field("ID рабочей группы", false);
        groupIdInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        groupIdInput.setText("-5532657559");
        settings.addView(groupIdInput, matchWrap());

        Button saveButton = button("СОХРАНИТЬ ПОДКЛЮЧЕНИЯ");
        settings.addView(saveButton, matchWrap());
        saveButton.setOnClickListener(v -> saveSettings());

        TextView keyNote = new TextView(this);
        keyNote.setText("Нужен отдельный API-ключ OpenAI. Он не является паролем от ChatGPT и может оплачиваться отдельно по использованию API. Ключи сохраняются на телефоне в зашифрованном виде.");
        keyNote.setTextColor(Color.rgb(105, 115, 130));
        keyNote.setTextSize(12);
        keyNote.setPadding(0, dp(7), 0, 0);
        settings.addView(keyNote);

        TextView chatTitle = label("Рабочий чат");
        chatTitle.setPadding(0, dp(16), 0, dp(7));
        root.addView(chatTitle);

        ScrollView chatScroll = new ScrollView(this);
        chatScrollView = chatScroll;
        chatScroll.setFillViewport(true);
        chatScroll.setSmoothScrollingEnabled(true);
        chatScroll.setOnTouchListener((v, event) -> {
            v.getParent().requestDisallowInterceptTouchEvent(true);
            if (event.getAction() == android.view.MotionEvent.ACTION_UP || event.getAction() == android.view.MotionEvent.ACTION_CANCEL) v.getParent().requestDisallowInterceptTouchEvent(false);
            return false;
        });
        chatScrollView = chatScroll;
        chatScroll.setFillViewport(true);
        chatScroll.setSmoothScrollingEnabled(true);
        chatScroll.setOnTouchListener((v, event) -> {
            v.getParent().requestDisallowInterceptTouchEvent(true);
            if (event.getAction() == android.view.MotionEvent.ACTION_UP || event.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                v.getParent().requestDisallowInterceptTouchEvent(false);
            }
            return false;
        });
        chatScroll.setBackground(round(Color.WHITE, 16, Color.rgb(226, 230, 237)));
        LinearLayout.LayoutParams chatScrollParams = matchWrap();
        chatScrollParams.height = dp(300);
        root.addView(chatScroll, chatScrollParams);
        chatMessages = new LinearLayout(this);
        chatMessages.setOrientation(LinearLayout.VERTICAL);
        chatMessages.setPadding(dp(10), dp(10), dp(10), dp(10));
        chatScroll.addView(chatMessages);

        answerActions = panel();
        answerActions.setVisibility(View.GONE);
        LinearLayout.LayoutParams actionParams = matchWrap();
        actionParams.topMargin = dp(8);
        root.addView(answerActions, actionParams);
        answerActions.addView(label("Действие с последним ответом"));
        Button sendAnswerButton = button("ОТПРАВИТЬ ОТВЕТ В TELEGRAM");
        answerActions.addView(sendAnswerButton, matchWrap());
        sendAnswerButton.setOnClickListener(v -> confirmSendAnswer());

        composer = new EditText(this);
        composer.setHint("Напиши или надиктуй, что нужно сделать…");
        composer.setTextSize(15);
        composer.setMinLines(2);
        composer.setMaxLines(5);
        composer.setGravity(Gravity.TOP | Gravity.START);
        composer.setBackground(round(Color.WHITE, 14, Color.rgb(220, 225, 234)));
        composer.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams composerParams = matchWrap();
        composerParams.topMargin = dp(10);
        root.addView(composer, composerParams);

        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        Button voiceButton = smallButton("🎙 Голос");
        Button fileButton = smallButton("＋ Файл / фото");
        Button sendButton = smallButton("ОТПРАВИТЬ AI");
        tools.addView(voiceButton, new LinearLayout.LayoutParams(0, dp(48), 1));
        tools.addView(fileButton, new LinearLayout.LayoutParams(0, dp(48), 1));
        tools.addView(sendButton, new LinearLayout.LayoutParams(0, dp(48), 1));
        root.addView(tools);
        voiceButton.setOnClickListener(v -> startVoiceInput());
        fileButton.setOnClickListener(v -> chooseFile());
        sendButton.setOnClickListener(v -> sendToAI());

        tablePanel = panel();
        tablePanel.setVisibility(View.GONE);
        LinearLayout.LayoutParams tablePanelParams = matchWrap();
        tablePanelParams.topMargin = dp(14);
        root.addView(tablePanel, tablePanelParams);

        TextView resultTitle = label("Предпросмотр таблицы");
        tablePanel.addView(resultTitle);
        tableTextPreview = new TextView(this);
        tableTextPreview.setTextColor(Color.rgb(30, 40, 55));
        tableTextPreview.setTextSize(12);
        tableTextPreview.setTypeface(Typeface.MONOSPACE);
        tableTextPreview.setPadding(dp(8), dp(8), dp(8), dp(8));
        tableTextPreview.setBackground(round(Color.rgb(247, 248, 251), 8, Color.rgb(230, 233, 240)));
        tablePanel.addView(tableTextPreview, matchWrap());

        tableImagePreview = new ImageView(this);
        tableImagePreview.setAdjustViewBounds(true);
        tableImagePreview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams imageParams = matchWrap();
        imageParams.topMargin = dp(8);
        tablePanel.addView(tableImagePreview, imageParams);

        Button sendImage = button("ОТПРАВИТЬ КАРТИНКУ В TELEGRAM");
        tablePanel.addView(sendImage, matchWrap());
        sendImage.setOnClickListener(v -> sendTableImage());

        Button sendText = button("ОТПРАВИТЬ ТЕКСТОВУЮ ТАБЛИЦУ");
        tablePanel.addView(sendText, matchWrap());
        sendText.setOnClickListener(v -> sendTableText());

        Button sendXlsx = button("ОТПРАВИТЬ EXCEL В TELEGRAM");
        tablePanel.addView(sendXlsx, matchWrap());
        sendXlsx.setOnClickListener(v -> sendXlsx());

        Button saveXlsx = button("СОХРАНИТЬ EXCEL В ЗАГРУЗКИ");
        tablePanel.addView(saveXlsx, matchWrap());
        saveXlsx.setOnClickListener(v -> saveXlsxToDownloads());

        status = new TextView(this);
        status.setText("Готово. Сначала сохрани подключения.");
        status.setTextColor(Color.rgb(90, 101, 118));
        status.setTextSize(12);
        status.setPadding(0, dp(12), 0, 0);
        root.addView(status);

        setContentView(page);
    }

    private LinearLayout panel() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(12), dp(12), dp(12));
        box.setBackground(round(Color.WHITE, 16, Color.rgb(226, 230, 237)));
        return box;
    }

    private GradientDrawable round(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView label(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(16);
        t.setTextColor(Color.rgb(31, 42, 60));
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setPadding(0, 0, 0, dp(7));
        return t;
    }

    private EditText field(String hint, boolean password) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextSize(14);
        e.setHint(hint);
        e.setPadding(dp(10), dp(6), dp(10), dp(6));
        e.setBackground(round(Color.rgb(250, 251, 253), 10, Color.rgb(225, 229, 236)));
        if (password) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout.LayoutParams p = matchWrap();
        p.bottomMargin = dp(8);
        e.setLayoutParams(p);
        return e;
    }

    private Button button(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackground(round(Color.rgb(39, 89, 160), 10, Color.rgb(39, 89, 160)));
        LinearLayout.LayoutParams p = matchWrap();
        p.topMargin = dp(7);
        b.setLayoutParams(p);
        return b;
    }

    private Button smallButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(11);
        b.setAllCaps(false);
        b.setMinHeight(dp(44));
        return b;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }

    private void loadSettings() {
        try {
            apiKeyInput.setText(decrypt(getPreferences(MODE_PRIVATE).getString("api", "")));
            botTokenInput.setText(decrypt(getPreferences(MODE_PRIVATE).getString("bot", "")));
            String group = getPreferences(MODE_PRIVATE).getString("group", "-5532657559");
            groupIdInput.setText(group);
        } catch (Exception e) {
            setStatus("Не удалось прочитать зашифрованные настройки. Введи ключи заново.");
        }
    }

    private void saveSettings() {
        String api = apiKeyInput.getText().toString().trim();
        String bot = botTokenInput.getText().toString().trim();
        String group = groupIdInput.getText().toString().trim();
        if (api.isEmpty()) { toast("Вставь OpenAI API key."); return; }
        if (bot.isEmpty()) { toast("Вставь новый токен Telegram-бота."); return; }
        if (group.isEmpty()) { toast("Укажи ID группы."); return; }
        try {
            getPreferences(MODE_PRIVATE).edit()
                .putString("api", encrypt(api))
                .putString("bot", encrypt(bot))
                .putString("group", group)
                .apply();
            setStatus("Подключения сохранены на телефоне в зашифрованном виде.");
        } catch (Exception e) {
            setStatus("Не удалось зашифровать настройки: " + e.getMessage());
        }
    }

    private SecretKey getOrCreateKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(KEY_ALIAS)) return ((KeyStore.SecretKeyEntry)ks.getEntry(KEY_ALIAS, null)).getSecretKey();
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build());
        return kg.generateKey();
    }

    private String encrypt(String value) throws Exception {
        if (value == null || value.isEmpty()) return "";
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
        byte[] encrypted = c.doFinal(value.getBytes(StandardCharsets.UTF_8));
        byte[] packed = new byte[c.getIV().length + encrypted.length];
        System.arraycopy(c.getIV(), 0, packed, 0, c.getIV().length);
        System.arraycopy(encrypted, 0, packed, c.getIV().length, encrypted.length);
        return Base64.encodeToString(packed, Base64.NO_WRAP);
    }

    private String decrypt(String value) throws Exception {
        if (value == null || value.isEmpty()) return "";
        byte[] packed = Base64.decode(value, Base64.NO_WRAP);
        byte[] iv = new byte[12];
        byte[] encrypted = new byte[packed.length - iv.length];
        System.arraycopy(packed, 0, iv, 0, iv.length);
        System.arraycopy(packed, iv.length, encrypted, 0, encrypted.length);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(128, iv));
        return new String(c.doFinal(encrypted), StandardCharsets.UTF_8);
    }

    private String apiKey() {
        String entered = apiKeyInput.getText().toString().trim();
        if (!entered.isEmpty()) return entered;
        try { return decrypt(getPreferences(MODE_PRIVATE).getString("api", "")); } catch (Exception e) { return ""; }
    }

    private String botToken() {
        String entered = botTokenInput.getText().toString().trim();
        if (!entered.isEmpty()) return entered;
        try { return decrypt(getPreferences(MODE_PRIVATE).getString("bot", "")); } catch (Exception e) { return ""; }
    }

    private void startVoiceInput() {
        try {
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU");
            i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Скажи, что нужно сделать");
            startActivityForResult(i, REQUEST_VOICE);
        } catch (Exception e) {
            toast("На телефоне не найден сервис распознавания речи.");
        }
    }

    private void chooseFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
            "image/*", "text/plain", "text/csv",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-excel"
        });
        startActivityForResult(i, REQUEST_FILE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        if (requestCode == REQUEST_VOICE) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) {
                String old = composer.getText().toString();
                composer.setText(old.isEmpty() ? results.get(0) : old + " " + results.get(0));
                composer.setSelection(composer.getText().length());
            }
        } else if (requestCode == REQUEST_FILE) {
            handlePickedFile(data.getData());
        }
    }

    private void handlePickedFile(Uri uri) {
        if (uri == null) return;
        executor.execute(() -> {
            try {
                String name = getFileName(uri);
                String mime = getContentResolver().getType(uri);
                if (mime == null) mime = "";
                byte[] bytes;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new Exception("Не удалось открыть файл.");
                    bytes = readAll(in);
                }
                if (mime.startsWith("image/") || name.toLowerCase(Locale.ROOT).matches(".*\\.(jpg|jpeg|png|webp)$")) {
                    pendingImageMime = mime.isEmpty() ? "image/jpeg" : mime;
                    pendingImageBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP);
                    pendingImageName = name;
                    runOnUiThread(() -> setStatus("Фото прикреплено: " + name + ". Теперь напиши, что с ним сделать."));
                } else if (name.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
                    attachedText = TableFiles.readXlsx(bytes);
                    runOnUiThread(() -> setStatus("Excel прочитан: " + name + ". Таблица будет передана AI вместе с твоим запросом."));
                } else {
                    attachedText = new String(bytes, StandardCharsets.UTF_8);
                    runOnUiThread(() -> setStatus("Файл прикреплён: " + name));
                }
            } catch (Exception e) {
                runOnUiThread(() -> setStatus("Ошибка чтения файла: " + e.getMessage()));
            }
        });
    }

    private String getFileName(Uri uri) {
        String name = "attachment";
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) name = c.getString(idx);
            }
        } catch (Exception ignored) {}
        return name;
    }

    private byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int n;
        while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
        return out.toByteArray();
    }

    private void sendToAI() {
        String key = apiKey();
        String prompt = composer.getText().toString().trim();
        if (key.isEmpty()) { toast("Сначала введи OpenAI API key и сохрани подключения."); return; }
        if (prompt.isEmpty() && attachedText.isEmpty() && pendingImageBase64 == null) { toast("Напиши задачу или прикрепи файл."); return; }
        if (prompt.isEmpty()) prompt = "Посмотри приложенный материал и кратко объясни, что в нём.";
        if (!attachedText.isEmpty()) prompt += "\n\nПРИЛОЖЕННЫЙ ФАЙЛ / ТАБЛИЦА:\n" + attachedText;
        final String userPrompt = prompt;
        final String imageData = pendingImageBase64;
        final String imageMime = pendingImageMime;
        final String imageName = pendingImageName;
        composer.setText("");
        attachedText = "";
        pendingImageBase64 = null;
        pendingImageMime = null;
        pendingImageName = null;
        addBubble("user", userPrompt + (imageData != null ? "\n[Фото: " + imageName + "]" : ""));
        setStatus("Обращаюсь к AI…");
        executor.execute(() -> {
            try {
                String answer = callOpenAI(key, userPrompt, imageData, imageMime);
                JSONObject userItem = new JSONObject();
                userItem.put("role", "user");
                if (imageData == null) {
                    userItem.put("content", userPrompt);
                } else {
                    JSONArray parts = new JSONArray();
                    JSONObject textPart = new JSONObject();
                    textPart.put("type", "input_text");
                    textPart.put("text", userPrompt);
                    parts.put(textPart);
                    JSONObject imagePart = new JSONObject();
                    imagePart.put("type", "input_image");
                    imagePart.put("image_url", "data:" + imageMime + ";base64," + imageData);
                    parts.put(imagePart);
                    userItem.put("content", parts);
                }
                JSONObject assistantItem = new JSONObject();
                assistantItem.put("role", "assistant");
                assistantItem.put("content", answer);
                conversation.add(userItem);
                conversation.add(assistantItem);
                while (conversation.size() > 16) conversation.remove(0);
                runOnUiThread(() -> showAnswer(answer));
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setStatus("Ошибка AI: " + e.getMessage());
                    addBubble("assistant", "Не удалось получить ответ от AI. Проверь API-ключ, интернет и доступ к API.\n" + e.getMessage());
                });
            }
        });
    }

    private String callOpenAI(String key, String userPrompt, String imageBase64, String imageMime) throws Exception {
        JSONObject body = new JSONObject();
        body.put("model", MODEL);
        body.put("store", false);
        body.put("instructions",
            "Ты - AI-помощник украинского интернет-магазина Puho_vyk. Общайся с владельцем на русском языке, если он не попросил украинский. " +
            "Помогай составлять инструкции менеджерам, сообщения для Telegram, отчёты и таблицы. " +
            "Сохраняй все исходные цифры, имена, номера заказов и ТТН без изменений. Не выдумывай отсутствующие данные. " +
            "Когда пользователь просит таблицу, возвращай настоящую Markdown-таблицу с заголовком и строками, без псевдографики. " +
            "Старайся делать таблицы удобными для телефона: немного столбцов, короткие заголовки. При необходимости предложи разбить широкую таблицу. " +
            "Если пользователь прислал Excel или фото таблицы, сначала извлеки данные бережно, не исправляй значения без явной просьбы. " +
            "Не отправляй ничего в Telegram самостоятельно: только готовь результат для подтверждения владельцем. " +
            "Если запрос неоднозначен по суммам или правилам расчёта - задай уточняющий вопрос.");
        JSONArray input = new JSONArray();
        for (JSONObject item : conversation) input.put(item);
        JSONObject current = new JSONObject();
        current.put("role", "user");
        if (imageBase64 == null) {
            current.put("content", userPrompt);
        } else {
            JSONArray parts = new JSONArray();
            JSONObject textPart = new JSONObject();
            textPart.put("type", "input_text");
            textPart.put("text", userPrompt);
            parts.put(textPart);
            JSONObject imagePart = new JSONObject();
            imagePart.put("type", "input_image");
            imagePart.put("image_url", "data:" + imageMime + ";base64," + imageBase64);
            parts.put(imagePart);
            current.put("content", parts);
        }
        input.put(current);
        body.put("input", input);
        body.put("max_output_tokens", 2200);

        HttpURLConnection connection = (HttpURLConnection)new URL("https://api.openai.com/v1/responses").openConnection();
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(30000);
        connection.setReadTimeout(90000);
        connection.setDoOutput(true);
        connection.setRequestProperty("Authorization", "Bearer " + key);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream out = connection.getOutputStream()) { out.write(data); }
        int code = connection.getResponseCode();
        InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
        String json;
        try (InputStream in = stream) { json = new String(readAll(in), StandardCharsets.UTF_8); }
        JSONObject response = new JSONObject(json);
        if (code < 200 || code >= 300) {
            JSONObject error = response.optJSONObject("error");
            throw new Exception(error == null ? ("HTTP " + code) : error.optString("message", "HTTP " + code));
        }
        StringBuilder answer = new StringBuilder();
        JSONArray output = response.optJSONArray("output");
        if (output != null) {
            for (int i = 0; i < output.length(); i++) {
                JSONObject item = output.optJSONObject(i);
                if (item == null || !"message".equals(item.optString("type"))) continue;
                JSONArray content = item.optJSONArray("content");
                if (content == null) continue;
                for (int j = 0; j < content.length(); j++) {
                    JSONObject part = content.optJSONObject(j);
                    if (part != null && "output_text".equals(part.optString("type"))) {
                        if (answer.length() > 0) answer.append("\n");
                        answer.append(part.optString("text"));
                    }
                }
            }
        }
        if (answer.length() == 0) throw new Exception("API вернул пустой текстовый ответ.");
        return answer.toString().trim();
    }

    private void showAnswer(String answer) {
        lastAssistantText = answer;
        addBubble("assistant", answer);
        answerActions.setVisibility(View.VISIBLE);
        lastTable = TableFiles.parseMarkdownTable(answer);
        if (lastTable.size() >= 2) {
            lastTableBitmap = TableFiles.renderTable(lastTable, "PuhoVyk • таблица");
            lastXlsxFile = TableFiles.createXlsx(this, lastTable, "PuhoVyk");
            tableTextPreview.setText(TableFiles.toMonospace(lastTable));
            tableImagePreview.setImageBitmap(lastTableBitmap);
            tablePanel.setVisibility(View.VISIBLE);
            setStatus("AI подготовил таблицу. Проверь предпросмотр и выбери формат отправки.");
        } else {
            tablePanel.setVisibility(View.GONE);
            setStatus("Ответ готов. Если нужна таблица, попроси AI оформить данные именно в таблицу.");
        }
    }

    private void addBubble(String role, String text) {
        if (chatMessages == null) return;
        TextView bubble = new TextView(this);
        bubble.setText(text);
        bubble.setTextSize(14);
        bubble.setTextColor(Color.rgb(31, 42, 60));
        bubble.setPadding(dp(11), dp(9), dp(11), dp(9));
        bubble.setBackground(round("user".equals(role) ? Color.rgb(226, 238, 255) : Color.rgb(244, 246, 249), 12, Color.rgb(229, 233, 240)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = dp(8);
        chatMessages.addView(bubble, p);
        if (chatScrollView != null) chatScrollView.post(() -> chatScrollView.fullScroll(View.FOCUS_DOWN));
    }

    private void confirmSendAnswer() {
        if (lastAssistantText == null || lastAssistantText.trim().isEmpty()) { toast("Сначала получи ответ от AI."); return; }
        new AlertDialog.Builder(this)
            .setTitle("Отправить в Telegram?")
            .setMessage("Отправить последний ответ AI в рабочую группу?")
            .setNegativeButton("Отмена", (dialog, which) -> dialog.dismiss())
            .setPositiveButton("ОТПРАВИТЬ", (dialog, which) -> sendTelegramText(lastAssistantText, false))
            .show();
    }

    private String groupId() {
        return groupIdInput.getText().toString().trim();
    }

    private void sendTableText() {
        if (lastTable.size() < 2) return;
        String text = "<pre>" + TableFiles.escapeHtml(TableFiles.toMonospace(lastTable)) + "</pre>";
        sendTelegramText(text, true);
    }

    private void sendTableImage() {
        if (lastTable.size() < 2) return;
        String token = botToken();
        if (token.isEmpty() || groupId().isEmpty()) { toast("Сохрани новый токен бота и ID группы."); return; }
        setStatus("Отправляю картинку таблицы в Telegram…");
        executor.execute(() -> {
            try {
                File image = new File(getCacheDir(), "puhovyk-table.png");
                try (FileOutputStream out = new FileOutputStream(image)) {
                    lastTableBitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
                }
                uploadTelegramFile(token, "sendPhoto", "photo", image, "Таблица PuhoVyk");
                runOnUiThread(() -> setStatus("Картинка таблицы отправлена в Telegram."));
            } catch (Exception e) { runOnUiThread(() -> setStatus("Ошибка отправки картинки: " + e.getMessage())); }
        });
    }

    private void sendXlsx() {
        if (lastXlsxFile == null || !lastXlsxFile.exists()) { toast("Сначала создай таблицу."); return; }
        String token = botToken();
        if (token.isEmpty() || groupId().isEmpty()) { toast("Сохрани новый токен бота и ID группы."); return; }
        setStatus("Отправляю Excel в Telegram…");
        executor.execute(() -> {
            try {
                uploadTelegramFile(token, "sendDocument", "document", lastXlsxFile, "Таблица PuhoVyk Excel");
                runOnUiThread(() -> setStatus("Excel-файл отправлен в Telegram."));
            } catch (Exception e) { runOnUiThread(() -> setStatus("Ошибка отправки Excel: " + e.getMessage())); }
        });
    }

    private void sendTelegramText(String text, boolean html) {
        String token = botToken();
        if (token.isEmpty() || groupId().isEmpty()) { toast("Сохрани новый токен бота и ID группы."); return; }
        setStatus("Отправляю сообщение в Telegram…");
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("chat_id", groupId());
                body.put("text", text);
                if (html) body.put("parse_mode", "HTML");
                JSONObject result = telegramRequest(token, "sendMessage", body);
                if (!result.optBoolean("ok")) throw new Exception(result.optString("description", "Telegram error"));
                runOnUiThread(() -> setStatus("Текстовая таблица отправлена в Telegram."));
            } catch (Exception e) { runOnUiThread(() -> setStatus("Ошибка Telegram: " + e.getMessage())); }
        });
    }

    private void uploadTelegramFile(String token, String endpoint, String field, File file, String caption) throws Exception {
        String boundary = "----PuhoVyk" + System.currentTimeMillis();
        HttpURLConnection connection = (HttpURLConnection)new URL("https://api.telegram.org/bot" + token + "/" + endpoint).openConnection();
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setConnectTimeout(20000);
        connection.setReadTimeout(60000);
        connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
        try (DataOutputStream out = new DataOutputStream(connection.getOutputStream())) {
            writePart(out, boundary, "chat_id", groupId());
            if (caption != null && !caption.isEmpty()) writePart(out, boundary, "caption", caption);
            out.writeBytes("--" + boundary + "\r\n");
            out.writeBytes("Content-Disposition: form-data; name=\"" + field + "\"; filename=\"" + file.getName() + "\"\r\n");
            out.writeBytes("Content-Type: " + (field.equals("photo") ? "image/png" : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet") + "\r\n\r\n");
            try (FileInputStream in = new FileInputStream(file)) {
                byte[] buffer = new byte[8192];
                int n;
                while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
            }
            out.writeBytes("\r\n--" + boundary + "--\r\n");
            out.flush();
        }
        int code = connection.getResponseCode();
        InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
        String json;
        try (InputStream in = stream) { json = new String(readAll(in), StandardCharsets.UTF_8); }
        connection.disconnect();
        JSONObject response = new JSONObject(json);
        if (!response.optBoolean("ok")) throw new Exception(response.optString("description", "HTTP " + code));
    }

    private void writePart(DataOutputStream out, String boundary, String name, String value) throws Exception {
        out.writeBytes("--" + boundary + "\r\n");
        out.writeBytes("Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n");
        out.write(value.getBytes(StandardCharsets.UTF_8));
        out.writeBytes("\r\n");
    }

    private JSONObject telegramRequest(String token, String method, JSONObject body) throws Exception {
        HttpURLConnection c = (HttpURLConnection)new URL("https://api.telegram.org/bot" + token + "/" + method).openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        try (OutputStream out = c.getOutputStream()) { out.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
        int code = c.getResponseCode();
        InputStream stream = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
        String json;
        try (InputStream in = stream) { json = new String(readAll(in), StandardCharsets.UTF_8); }
        c.disconnect();
        JSONObject response = new JSONObject(json);
        if (!response.optBoolean("ok")) throw new Exception(response.optString("description", "HTTP " + code));
        return response;
    }

    private void saveXlsxToDownloads() {
        if (lastXlsxFile == null || !lastXlsxFile.exists()) { toast("Сначала создай таблицу."); return; }
        try {
            android.content.ContentValues values = new android.content.ContentValues();
            values.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, "PuhoVyk-table.xlsx");
            values.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            if (android.os.Build.VERSION.SDK_INT >= 29) values.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/PuhoVyk");
            Uri uri = getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new Exception("Не удалось создать файл в Загрузках.");
            try (OutputStream out = getContentResolver().openOutputStream(uri); FileInputStream in = new FileInputStream(lastXlsxFile)) {
                if (out == null) throw new Exception("Не удалось сохранить файл.");
                byte[] buffer = new byte[8192]; int n;
                while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
            }
            setStatus("Excel сохранён в Загрузки/PuhoVyk.");
        } catch (Exception e) { setStatus("Ошибка сохранения Excel: " + e.getMessage()); }
    }

    private void setStatus(String text) { if (status != null) status.setText(text); }
    private void toast(String text) { Toast.makeText(this, text, Toast.LENGTH_LONG).show(); }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
