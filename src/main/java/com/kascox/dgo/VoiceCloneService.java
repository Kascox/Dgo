package com.kascox.dgo;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/**
 * 语音克隆服务类 - 负责所有 API 调用 实现声音复刻和实时语音合成功能
 *
 * @author kascox
 * @date 2026/02/16
 */
public class VoiceCloneService {
    // API Key 环境变量名 《- 自行获取QWEN API KEY结果并合成
    private static final String API_KEY_ENV     = "DASHSCOPE_API_KEY";
    // 音色创建 API
    private static final String ENROLLMENT_API  =
        "https://dashscope.aliyuncs.com/api/v1/services/audio/tts/customization";
    // 音色文件类型
    private static final String AUDIO_MIME_TYPE = "audio/mpeg";
    // 语音合成 API
    private static final String TTS_API         = "https://dashscope.aliyuncs.com/api/v1/services/audio/tts";

    /**
     * 音色信息
     */
    public class VoiceInfo {
        public String voice;
        public String name;
        public String createTime;

        public VoiceInfo(String voice, String name, String createTime) {
            this.voice = voice;
            this.name = name;
            this.createTime = createTime;
        }
    }

    /**
     * 语音合成结果
     */
    public class SynthesisResult {
        public byte[]  audioData;
        public String  outputPath;
        public boolean success;
        public String  errorMessage;

        public SynthesisResult(byte[] audioData, String outputPath) {
            this.audioData = audioData;
            this.outputPath = outputPath;
            this.success = true;
        }

        public SynthesisResult(String errorMessage) {
            this.errorMessage = errorMessage;
            this.success = false;
        }
    }

    /**
     * 将音频文件转换为 Data URL
     */
    public static String toDataUrl(String filePath) throws Exception {
        byte[] bytes = Files.readAllBytes(Paths.get(filePath));
        String encoded = Base64.getEncoder().encodeToString(bytes);
        return "data:" + AUDIO_MIME_TYPE + ";base64," + encoded;
    }

    /**
     * 获取 API Key
     */
    public String getApiKey() {
        String apiKey = System.getenv(API_KEY_ENV);
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new RuntimeException("未找到 API Key，请设置系统变量：" + API_KEY_ENV);
        }
        return apiKey;
    }

    /**
     * 加载音色列表
     *
     * @param callback 回调函数，接收音色列表
     */
    public void loadVoiceList(Consumer<List<VoiceInfo>> callback, Consumer<String> errorCallback) {
        CompletableFuture.runAsync(() -> {
            try {
                String apiKey = getApiKey();

                URL url = new URL(ENROLLMENT_API);
                HttpURLConnection conn = (HttpURLConnection)url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Authorization", "Bearer " + apiKey);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);

                String jsonPayload = """
                    {
                        "model": "qwen-voice-enrollment",
                        "input": {
                            "action": "list",
                            "page_size": 100,
                            "page_index": 0
                        }
                    }
                    """;

                try (OutputStream os = conn.getOutputStream()) {
                    os.write(jsonPayload.getBytes("UTF-8"));
                }

                int status = conn.getResponseCode();
                BufferedReader in = new BufferedReader(new InputStreamReader(status >= 200 && status < 300
                    ? conn.getInputStream() : conn.getErrorStream(), "UTF-8"));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = in.readLine()) != null) {
                    response.append(line);
                }
                in.close();

                if (status == 200) {
                    JsonObject jsonResponse = new Gson().fromJson(response.toString(), JsonObject.class);
                    JsonArray voiceList = jsonResponse.getAsJsonObject("output").getAsJsonArray("voice_list");
                    List<VoiceInfo> voices = new ArrayList<>();
                    for (int i = 0; i < voiceList.size(); i++) {
                        JsonObject voiceItem = voiceList.get(i).getAsJsonObject();
                        String voice = voiceItem.get("voice").getAsString();
                        String name = voiceItem.has("name") ? voiceItem.get("name").getAsString() : voice;
                        String createTime =
                            voiceItem.has("create_time") ? voiceItem.get("create_time").getAsString() : "";
                        voices.add(new VoiceInfo(voice, name, createTime));
                    }
                    callback.accept(voices);
                } else {
                    errorCallback.accept("加载音色失败：" + response.toString());
                }
            } catch (Exception e) {
                errorCallback.accept("加载音色失败：" + e.getMessage());
            }
        });
    }

    /**
     * 创建音色（声音复刻）
     *
     * @param voiceFilePath 音频文件路径
     * @param voiceName 音色名称
     * @param callback 回调函数
     */
    public void enrollVoice(String voiceFilePath, String voiceName, Runnable callback, Consumer<String> errorCallback) {
        CompletableFuture.runAsync(() -> {
            try {
                String apiKey = getApiKey();
                performEnrollment(apiKey, voiceFilePath, voiceName);
                callback.run();
            } catch (Exception e) {
                errorCallback.accept("音色创建失败：" + e.getMessage());
            }
        });
    }

    /**
     * 执行音色创建
     */
    private void performEnrollment(String apiKey, String voiceFilePath, String voiceName) throws Exception {
        URL url = new URL(ENROLLMENT_API);
        HttpURLConnection conn = (HttpURLConnection)url.openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Authorization", "Bearer " + apiKey);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setDoOutput(true);

        String jsonPayload = "{\"model\":\"qwen-voice-enrollment\",\"input\":{\"action\":\"create\",\"voice\":\""
            + voiceName + "\",\"audio_file\":\"" + voiceFilePath + "\"}}";

        try (OutputStream os = conn.getOutputStream()) {
            os.write(jsonPayload.getBytes("UTF-8"));
        }

        int status = conn.getResponseCode();
        BufferedReader in = new BufferedReader(new InputStreamReader(status >= 200 && status < 300
            ? conn.getInputStream() : conn.getErrorStream(), "UTF-8"));
        StringBuilder response = new StringBuilder();
        String line;
        while ((line = in.readLine()) != null) {
            response.append(line);
        }
        in.close();

        if (status != 200) {
            throw new Exception("创建音色失败：" + response.toString());
        }

        System.out.println("音色创建成功：" + response.toString());
    }

    /**
     * 语音合成
     *
     * @param voice 音色名称
     * @param text 合成文本
     * @param language 语言
     * @param callback 回调函数
     */
    public void synthesizeSpeech(String voice,
                                 String text,
                                 String language,
                                 Consumer<SynthesisResult> callback,
                                 Consumer<String> errorCallback) {
        CompletableFuture.runAsync(() -> {
            try {
                String apiKey = getApiKey();
                SynthesisResult result = performCloning(apiKey, voice, text, language);
                callback.accept(result);
            } catch (Exception e) {
                errorCallback.accept("语音合成失败：" + e.getMessage());
            }
        });
    }

    /**
     * 执行语音合成
     */
    private SynthesisResult performCloning(String apiKey, String voice, String text, String language) throws Exception {
        URL url = new URL(TTS_API);
        HttpURLConnection conn = (HttpURLConnection)url.openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Authorization", "Bearer " + apiKey);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setDoOutput(true);

        String jsonPayload = "{" + "\"model\":\"qwen3-tts-vc-realtime-2026-01-15\"," + "\"input\":{\"text\":\""
            + text.replace("\"", "\\\"") + "\"}," + "\"parameters\":{" + "\"voice\":\"" + voice + "\","
            + "\"format\":\"wav\"," + "\"sample_rate\":22050," + "\"volume\":50," + "\"rate\":1.0," + "\"pitch\":1.0"
            + "}" + "}";

        try (OutputStream os = conn.getOutputStream()) {
            os.write(jsonPayload.getBytes("UTF-8"));
        }

        int status = conn.getResponseCode();
        InputStream inputStream = status >= 200 && status < 300 ? conn.getInputStream() : conn.getErrorStream();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        int len;
        while ((len = inputStream.read(buffer)) != -1) {
            baos.write(buffer, 0, len);
        }
        inputStream.close();

        if (status != 200) {
            return new SynthesisResult("语音合成失败 (HTTP " + status + "): " + baos.toString("UTF-8"));
        }

        byte[] audioData = baos.toByteArray();
        if (audioData.length > 0) {
            String outputPath = System.getProperty("user.dir") + "/output_" + System.currentTimeMillis() + ".wav";
            try (FileOutputStream fos = new FileOutputStream(outputPath)) {
                fos.write(audioData);
            }
            return new SynthesisResult(audioData, outputPath);
        }

        return new SynthesisResult("语音合成结果为空");
    }
}
