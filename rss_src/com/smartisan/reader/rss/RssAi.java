package com.smartisan.reader.rss;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.GZIPInputStream;

/**
 * Minimal OpenAI-compatible chat-completions client used by the article "AI 总结" card.
 * Endpoint / key / model / prompt come from {@link RssPrefs} (configured in the settings page).
 *
 * v4.5: the user-editable prompt is sent as the system instruction itself (so a customized
 * prompt is never overridden by a fixed built-in system message), and summarization retries
 * automatically when the model fails or returns nothing usable; a {@link Request} handle lets
 * the caller interrupt the retry loop at any time.
 */
public final class RssAi {

    /** v4.5: callback for the retry-aware summarization. */
    public interface RetryCallback {
        /**
         * Fired on the main thread right before an attempt starts.
         *
         * @param attempt     1-based attempt number
         * @param maxAttempts total attempts allowed
         * @param lastError   error text of the previous attempt, or null for the first one
         */
        void onAttempt(int attempt, int maxAttempts, String lastError);

        /**
         * Fired once on the main thread when the loop finishes (success, final failure or cancel).
         *
         * @param summary   generated text on success, null otherwise
         * @param error     error text when not successful, null on success
         * @param cancelled true when {@link Request#cancel()} interrupted the loop
         * @param attempts  number of attempts actually started
         */
        void onResult(String summary, String error, boolean cancelled, int attempts);
    }

    /** v4.5: callback for the model list fetched from GET {base}/models. */
    public interface ModelsCallback {
        void onResult(java.util.List<String> models, String error);
    }

    /** v5.4: callback for paragraph-by-paragraph translation (fired on the main thread). */
    public interface TranslateCallback {
        /** Called for each paragraph once its translation arrives (0-based paragraph index). */
        void onParagraph(int index, String translation);

        /** Called once when the whole article finished, failed or was cancelled. */
        void onDone(String error, boolean cancelled);
    }

    /** v4.5: handle for an in-flight summarization; cancel() stops the HTTP call and the retry loop. */
    public static final class Request {
        private volatile boolean cancelled;
        private volatile HttpURLConnection conn;

        public boolean isCancelled() {
            return cancelled;
        }

        public void cancel() {
            cancelled = true;
            HttpURLConnection c = conn;
            if (c != null) {
                try {
                    c.disconnect();
                } catch (Throwable ignored) {
                }
            }
        }

        private void attach(HttpURLConnection c) {
            conn = c;
            if (cancelled && c != null) {
                try {
                    c.disconnect();
                } catch (Throwable ignored) {
                }
            }
        }

        private void detach() {
            conn = null;
        }
    }

    /** v4.5: total attempts (1 initial + 2 automatic retries) when the model fails or outputs nothing usable. */
    public static final int MAX_ATTEMPTS = 3;
    /** Pause before retry #1 and retry #2. */
    private static final long[] RETRY_DELAYS = {1000L, 2000L};

    private static final int CONNECT_TIMEOUT = 15000;
    private static final int READ_TIMEOUT = 60000;
    private static final int MAX_BODY = 16000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private RssAi() {
    }

    /** True when an API key is configured (otherwise the card shows a setup hint). */
    public static boolean isConfigured(Context ctx) {
        return ctx != null && RssPrefs.aiKey(ctx).length() > 0;
    }

    /** v5.4: true when the AI translation endpoint + key are configured. */
    public static boolean isTranslateConfigured(Context ctx) {
        return ctx != null && RssPrefs.aiTrKey(ctx).length() > 0;
    }

    public static String endpoint(Context ctx) {
        return chatUrl(RssPrefs.aiUrl(ctx));
    }

    /** {base}/chat/completions for any OpenAI-compatible base URL shape. */
    private static String chatUrl(String base) {
        if (base == null) base = "";
        base = base.trim();
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        if (base.length() == 0) base = RssPrefs.AI_DEFAULT_URL;
        if (base.endsWith("/chat/completions")) return base;
        if (base.endsWith("/v1")) return base + "/chat/completions";
        return base + "/v1/chat/completions";
    }

    /** {base}/models for listing available models (GET). */
    public static String modelsUrl(Context ctx) {
        return modelsUrlFor(RssPrefs.aiUrl(ctx));
    }

    /** {base}/models for any OpenAI-compatible base URL shape. */
    private static String modelsUrlFor(String url) {
        String base = url;
        if (base == null) base = "";
        base = base.trim();
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        if (base.length() == 0) base = RssPrefs.AI_DEFAULT_URL;
        if (base.endsWith("/chat/completions")) {
            base = base.substring(0, base.length() - "/chat/completions".length());
        }
        if (base.endsWith("/models")) return base;
        if (base.endsWith("/v1")) return base + "/models";
        return base + "/v1/models";
    }

    /** Article title + body sent as the user message; the prompt itself goes into the system message. */
    private static String buildUserContent(String title, String plain) {
        String body = plain == null ? "" : plain.trim();
        if (body.length() > MAX_BODY) body = body.substring(0, MAX_BODY);
        StringBuilder sb = new StringBuilder(body.length() + 64);
        if (title != null && title.length() > 0) {
            sb.append("标题：").append(title).append("\n\n");
        }
        sb.append("正文：\n").append(body);
        return sb.toString();
    }

    /**
     * v4.5: summarizes the article on a background thread with automatic retries. The callback
     * always fires on the main thread. Cancel the returned handle to interrupt the loop.
     */
    public static Request summarize(final Context ctx, final String title, final String plainText,
                                    final RetryCallback cb) {
        final Context app = ctx.getApplicationContext();
        final Request req = new Request();
        new Thread(new Runnable() {
            @Override
            public void run() {
                String summary = null;
                String lastError = null;
                int attempts = 0;
                for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
                    if (req.isCancelled()) break;
                    attempts = attempt;
                    final int a = attempt;
                    final String prevErr = lastError;
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!req.isCancelled() && cb != null) cb.onAttempt(a, MAX_ATTEMPTS, prevErr);
                        }
                    });
                    try {
                        String text = request(app, title, plainText, req);
                        if (isUsableSummary(text)) {
                            summary = text;
                            lastError = null;
                            break;
                        }
                        lastError = "AI 返回内容为空";
                    } catch (Throwable t) {
                        if (req.isCancelled()) break;
                        String m = t.getMessage();
                        lastError = (m == null || m.length() == 0) ? t.getClass().getSimpleName() : m;
                    }
                    if (attempt < MAX_ATTEMPTS && !req.isCancelled()) {
                        sleepInterruptible(RETRY_DELAYS[Math.min(attempt - 1, RETRY_DELAYS.length - 1)], req);
                    }
                }
                final String fSummary = summary;
                final String fError;
                if (fSummary != null) {
                    fError = null;
                } else if (req.isCancelled()) {
                    fError = "已停止重试";
                } else if (attempts > 1 && lastError != null) {
                    fError = "已自动重试 " + (attempts - 1) + " 次仍失败：" + lastError;
                } else {
                    fError = lastError;
                }
                final boolean fCancelled = req.isCancelled();
                final int fAttempts = attempts;
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (cb != null) cb.onResult(fSummary, fError, fCancelled, fAttempts);
                    }
                });
            }
        }).start();
        return req;
    }

    /** A summary must contain at least a couple of real characters; empty or punctuation-only output is retried. */
    private static boolean isUsableSummary(String text) {
        if (text == null) return false;
        String t = text.trim();
        if (t.length() == 0) return false;
        int meaningful = 0;
        for (int i = 0; i < t.length(); i++) {
            if (Character.isLetterOrDigit(t.charAt(i))) meaningful++;
        }
        return meaningful >= 2;
    }

    /** Sleeps up to {@code ms}, waking early when the request is cancelled. */
    private static void sleepInterruptible(long ms, Request req) {
        long end = System.currentTimeMillis() + ms;
        while (true) {
            if (req.isCancelled()) return;
            long left = end - System.currentTimeMillis();
            if (left <= 0) return;
            try {
                Thread.sleep(Math.min(100L, left));
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    /** Fetches the model list for the summary endpoint (GET {base}/models). */
    public static void listModels(final Context ctx, final ModelsCallback cb) {
        listModels(ctx, RssPrefs.aiUrl(ctx), RssPrefs.aiKey(ctx), cb);
    }

    /** v5.4: fetches the model list for an explicit endpoint + key (used by the AI translation module). */
    public static void listModels(final Context ctx, final String baseUrl, final String apiKey,
                                  final ModelsCallback cb) {
        final Context app = ctx.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                java.util.List<String> models = null;
                String error = null;
                try {
                    models = fetchModels(app, baseUrl, apiKey);
                } catch (Throwable t) {
                    String m = t.getMessage();
                    error = (m == null || m.length() == 0) ? t.getClass().getSimpleName() : m;
                }
                final java.util.List<String> fModels = models;
                final String fError = error;
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (cb != null) cb.onResult(fModels, fError);
                    }
                });
            }
        }).start();
    }

    /**
     * v5.4: translates a list of paragraphs sequentially; each translation is delivered as soon
     * as it arrives (progressive paragraph-by-paragraph output), then onDone fires once.
     * Cancel the returned handle to stop the loop.
     */
    public static Request translateAll(final Context ctx, final java.util.List<String> paragraphs,
                                       final TranslateCallback cb) {
        final Request req = new Request();
        final Context app = ctx.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                if (paragraphs == null || paragraphs.isEmpty()) {
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            if (cb != null) cb.onDone(null, req.isCancelled());
                        }
                    });
                    return;
                }
                String error = null;
                for (int i = 0; i < paragraphs.size(); i++) {
                    if (req.isCancelled()) break;
                    String para = paragraphs.get(i);
                    if (para == null || para.trim().length() == 0) continue;
                    String translated = null;
                    String lastErr = null;
                    for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
                        if (req.isCancelled()) break;
                        try {
                            translated = translateOnce(app, para, req);
                            if (isUsableSummary(translated)) {
                                lastErr = null;
                                break;
                            }
                            translated = null;
                            lastErr = "AI 返回内容为空";
                        } catch (Throwable t) {
                            if (req.isCancelled()) break;
                            String m = t.getMessage();
                            lastErr = (m == null || m.length() == 0) ? t.getClass().getSimpleName() : m;
                        }
                        if (attempt < MAX_ATTEMPTS && !req.isCancelled()) {
                            sleepInterruptible(RETRY_DELAYS[Math.min(attempt - 1, RETRY_DELAYS.length - 1)], req);
                        }
                    }
                    if (translated != null) {
                        final int idx = i;
                        final String tr = translated;
                        MAIN.post(new Runnable() {
                            @Override
                            public void run() {
                                if (!req.isCancelled() && cb != null) cb.onParagraph(idx, tr);
                            }
                        });
                    } else if (!req.isCancelled()) {
                        error = lastErr;
                        break;
                    }
                }
                final String fError = req.isCancelled() ? "已停止翻译" : error;
                final boolean fCancelled = req.isCancelled();
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (cb != null) cb.onDone(fError, fCancelled);
                    }
                });
            }
        }).start();
        return req;
    }

    private static String translateOnce(Context ctx, String text, Request req) throws Exception {
        String key = RssPrefs.aiTrKey(ctx);
        if (key == null || key.length() == 0) throw new Exception("请先在设置中配置 AI 翻译");
        String body = text == null ? "" : text.trim();
        if (body.length() > MAX_BODY) body = body.substring(0, MAX_BODY);
        return chat(ctx, RssPrefs.aiTrUrl(ctx), key, RssPrefs.aiTrModel(ctx), RssPrefs.aiTrPrompt(ctx),
                body, 1200, 0.2f, req);
    }

    private static final int MAX_RESPONSE_BYTES = 4 * 1024 * 1024;

    private static java.util.List<String> fetchModels(Context ctx, String baseUrl, String key) throws Exception {
        if (key == null || key.length() == 0) throw new Exception("请先填写 API Key");
        String urlStr = modelsUrlFor(baseUrl);
        if (!RssFetcher.isHttpUrl(urlStr)) throw new Exception("AI 接口地址必须以 http:// 或 https:// 开头");
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(CONNECT_TIMEOUT);
            conn.setReadTimeout(20000);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Accept-Encoding", "gzip");
            conn.setRequestProperty("Authorization", "Bearer " + key);
            int code = conn.getResponseCode();
            InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            String text = readAll(in, conn.getContentEncoding());
            if (code < 200 || code >= 300) {
                String detail = text == null ? "" : text.trim();
                if (detail.length() > 160) detail = detail.substring(0, 160);
                throw new Exception("获取模型列表失败（HTTP " + code + "）" + (detail.length() > 0 ? "：" + detail : ""));
            }
            return parseModels(text);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static java.util.List<String> parseModels(String text) throws Exception {
        if (text == null || text.trim().length() == 0) throw new Exception("模型列表为空");
        JSONObject root = new JSONObject(text);
        JSONArray data = root.optJSONArray("data");
        if (data == null) data = root.optJSONArray("models");
        if (data == null) throw new Exception("返回中没有模型列表");
        java.util.TreeSet<String> ids = new java.util.TreeSet<String>();
        for (int i = 0; i < data.length(); i++) {
            Object o = data.opt(i);
            String id = null;
            if (o instanceof JSONObject) {
                JSONObject m = (JSONObject) o;
                id = m.optString("id", m.optString("name", ""));
            } else if (o instanceof String) {
                id = (String) o;
            }
            if (id != null && id.trim().length() > 0) ids.add(id.trim());
        }
        if (ids.isEmpty()) throw new Exception("返回中没有模型");
        return new java.util.ArrayList<String>(ids);
    }

    private static String request(Context ctx, String title, String plain, Request req) throws Exception {
        String key = RssPrefs.aiKey(ctx);
        if (key == null || key.length() == 0) throw new Exception("请先在设置中配置 AI 总结");
        // v4.5: the user-editable prompt is the system instruction itself; the article
        // (title + body) is the user message. A customized prompt is therefore fully honoured.
        return chat(ctx, RssPrefs.aiUrl(ctx), key, RssPrefs.aiModel(ctx), RssPrefs.aiPrompt(ctx),
                buildUserContent(title, plain), 800, 0.3f, req);
    }

    /** Shared OpenAI-compatible /chat/completions call for summarization. */
    private static String chat(Context ctx, String baseUrl, String key, String model, String system,
                               String userContent, int maxTokens, float temperature, Request req) throws Exception {
        if (key == null || key.length() == 0) throw new Exception("请先在设置中配置 AI 接口与 API Key");
        String urlStr = chatUrl(baseUrl);
        if (!RssFetcher.isHttpUrl(urlStr)) throw new Exception("AI 接口地址必须以 http:// 或 https:// 开头");

        JSONObject payload = new JSONObject();
        payload.put("model", model);
        payload.put("temperature", temperature);
        payload.put("max_tokens", maxTokens);
        payload.put("stream", false);
        JSONArray messages = new JSONArray();
        JSONObject sys = new JSONObject();
        sys.put("role", "system");
        sys.put("content", system == null ? "" : system);
        messages.put(sys);
        JSONObject user = new JSONObject();
        user.put("role", "user");
        user.put("content", userContent == null ? "" : userContent);
        messages.put(user);
        payload.put("messages", messages);
        byte[] body = payload.toString().getBytes("UTF-8");

        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setInstanceFollowRedirects(false);
            req.attach(conn);
            if (req.isCancelled()) throw new Exception("已停止重试");
            conn.setConnectTimeout(CONNECT_TIMEOUT);
            conn.setReadTimeout(READ_TIMEOUT);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Accept-Encoding", "gzip");
            conn.setRequestProperty("Authorization", "Bearer " + key);
            conn.setFixedLengthStreamingMode(body.length);
            OutputStream os = conn.getOutputStream();
            try {
                os.write(body);
                os.flush();
            } finally {
                os.close();
            }
            int code = conn.getResponseCode();
            if (req.isCancelled()) throw new Exception("已停止重试");
            InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            String text = readAll(in, conn.getContentEncoding());
            if (req.isCancelled()) throw new Exception("已停止重试");
            if (code < 200 || code >= 300) {
                String detail = text == null ? "" : text.trim();
                if (detail.length() > 160) detail = detail.substring(0, 160);
                throw new Exception("请求失败（HTTP " + code + "）" + (detail.length() > 0 ? "：" + detail : ""));
            }
            return parseContent(text);
        } finally {
            req.detach();
            if (conn != null) conn.disconnect();
        }
    }

    private static String readAll(InputStream in, String encoding) throws Exception {
        if (in == null) return "";
        InputStream src = in;
        try {
            if (encoding != null && encoding.toLowerCase(java.util.Locale.US).contains("gzip")) {
                src = new GZIPInputStream(in);
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int total = 0;
            int n;
            while ((n = src.read(buf)) > 0) {
                total += n;
                if (total > MAX_RESPONSE_BYTES) {
                    throw new Exception("AI 响应体积超出上限");
                }
                bos.write(buf, 0, n);
            }
            return new String(bos.toByteArray(), "UTF-8");
        } finally {
            try {
                src.close();
            } catch (Throwable ignored) {
            }
        }
    }

    private static String parseContent(String text) throws Exception {
        if (text == null || text.trim().length() == 0) throw new Exception("AI 返回为空");
        JSONObject root = new JSONObject(text);
        if (root.has("error") && !root.isNull("error")) {
            Object err = root.get("error");
            if (err instanceof JSONObject) {
                String msg = ((JSONObject) err).optString("message", "");
                if (msg.length() > 0) throw new Exception(msg);
            }
        }
        JSONArray choices = root.optJSONArray("choices");
        if (choices == null || choices.length() == 0) throw new Exception("AI 返回中没有内容");
        JSONObject c0 = choices.optJSONObject(0);
        if (c0 == null) throw new Exception("AI 返回中没有内容");
        JSONObject msg = c0.optJSONObject("message");
        String content = msg == null ? "" : msg.optString("content", "");
        if (content == null) content = "";
        content = content.trim();
        if (content.length() == 0) throw new Exception("AI 返回为空");
        return content;
    }
}
