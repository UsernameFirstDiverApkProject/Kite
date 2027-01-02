package com.kitesol.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** DeepSeek-compatible chat endpoint. Messages are real roles now, not concatenated text. */
public final class ApiClient {
    public static final String DEFAULT_URL = "https://api.deepseek.com/v1/chat/completions";
    public static final String DEFAULT_MODEL = "deepseek-flash";

    public interface Cb {
        void ok(String content, String reasoning);
        void fail(String message);
    }

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private ApiClient() {}

    public static String url(Context c) {
        return prefs(c).getString("apiUrl", DEFAULT_URL);
    }

    public static String model(Context c) {
        return prefs(c).getString("model", DEFAULT_MODEL);
    }

    public static String key(Context c) {
        return KeyVault.get(c, "apiKey");
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE);
    }

    /** Models we can safely attach an image to. Unknown names are treated as text-only. */
    public static boolean supportsVision(String model) {
        if (model == null) return false;
        String m = model.toLowerCase(java.util.Locale.US);
        String[] keys = {"vision", "-vl", "vl-", "4o", "gpt-4.1", "gpt-5", "claude-3", "claude-4",
                "gemini", "glm-4v", "glm-4.5v", "qwen-vl", "qwen2-vl", "qwen2.5-vl", "llava", "pixtral",
                "internvl", "minicpm-v", "step-1v", "yi-vision", "doubao-vision"};
        for (String k : keys) if (m.contains(k)) return true;
        return false;
    }

    public static boolean visionAvailable(Context c) {
        // Pictures never go to the free pool, so the button follows the user's own key + model.
        return !key(c).trim().isEmpty() && supportsVision(model(c));
    }

    public static void chat(final Context c, final Persona p, final Profile prof, final String memory,
                            final List<Store.Msg> history, final String userText, final String imagePath,
                            final boolean deepThink, final Cb cb) {
        EXEC.execute(() -> {
            String text = userText == null ? "" : userText;
            boolean hasImage = imagePath != null && !imagePath.isEmpty();
            boolean keyless = key(c).trim().isEmpty();
            if (hasImage && !supportsVision(model(c))) {
                MAIN.post(() -> cb.fail("当前模型不支持图片，换个能看图的多模态模型再发。"));
                return;
            }

            // 1.9.5：儿童模式（推算年龄 < 10）禁止使用第三方免费线路，只允许用户自己填的接口
            boolean child = prof != null && prof.childMode();
            if (child && keyless) {
                MAIN.post(() -> cb.fail("儿童模式下只允许使用你自己填写的接口，请先到设置里填写 API Key。"));
                return;
            }
            boolean useFree = !hasImage && !child && (FreePool.enabled(c) || keyless);

            if (useFree) {
                String lastErr = null;
                for (FreePool.Provider pr : FreePool.ready(c)) {
                    long t0 = System.currentTimeMillis();
                    try {
                        // 1.9.4：免费线路是匿名第三方，不发送生日推算出的年龄画像（prof 传 null）
                        String body = buildBody(c, p, null, memory, history, text, imagePath,
                                false, pr.model, false).toString();
                        String[] r = callOnce(pr.url, FreePool.keyOf(c, pr.id).isEmpty() ? "free" : FreePool.keyOf(c, pr.id), body, 8000, 30000);
                        FreePool.record(c, pr.id, true, System.currentTimeMillis() - t0);
                        final String fc = r[0], fr = r[1];
                        MAIN.post(() -> cb.ok(fc, fr));
                        return;
                    } catch (Exception e) {
                        FreePool.record(c, pr.id, false, System.currentTimeMillis() - t0);
                        lastErr = e.getMessage();
                    }
                }
                if (keyless) {
                    final String msg = "免费线路这会儿都没连上，等一会儿再发，或者去设置里填一个 Key。";
                    MAIN.post(() -> cb.fail(msg));
                    return;
                }
                if (lastErr != null) { /* silently fall through to the user's own key */ }
            }

            if (key(c).trim().isEmpty()) {
                MAIN.post(() -> cb.fail("还没有填 API Key，去设置里补一下。"));
                return;
            }
            try {
                boolean talking = talkingWanted(c);
                String body = buildBody(c, p, prof, memory, history, text, imagePath,
                        deepThink, model(c), talking).toString();
                String[] r = callOnce(url(c), key(c), body, 15000, deepThink ? 180000 : 120000);
                final String fc = r[0], fr = r[1];
                MAIN.post(() -> cb.ok(fc, fr));
            } catch (Exception e) {
                final String msg = e.getMessage() == null ? "网络或解析出错" : e.getMessage();
                MAIN.post(() -> cb.fail(msg));
            }
        });
    }

    /** Reading in English helps the model plan; the answer itself still has to be Chinese. */
    public static boolean talkingWanted(Context c) {
        boolean on = c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE)
                .getBoolean("talking_mode", false);
        if (!on) return false;
        return !FreePool.enabled(c) && !key(c).trim().isEmpty()
                && !modelSupportsThinking(model(c)).isEmpty();
    }

    public static String modelSupportsThinking(String model) {
        if (model == null) return "";
        String m = model.toLowerCase(java.util.Locale.US);
        if (m.contains("deepseek")) return "deepseek";
        if (m.contains("qwen3") || m.contains("qwq")) return "qwen";
        if (m.contains("glm-z1") || m.contains("glm-4.7")) return "glm";
        if (m.contains("r1")) return "r1";
        return "";
    }

    private static JSONObject buildBody(Context c, Persona p, Profile prof, String memory,
                                        List<Store.Msg> history, String userText, String imagePath,
                                        boolean deepThink, String model, boolean talking) throws Exception {
        JSONArray msgs = new JSONArray();
        JSONObject sys = new JSONObject();
        sys.put("role", "system");
        String prompt = Prompt.build(p, prof, memory, deepThink);
        if (talking && deepThink) {
            prompt = prompt + "\nWhen producing reasoning_content, think in English. "
                    + "Your final answer to the user must remain in Chinese.";
        }
        sys.put("content", prompt);
        msgs.put(sys);

        // 最近没被压缩掉的对话要原样带上；只受上下文预算限制，不按条数硬截。
        int budget = 24000;
        int total = 0;
        int start = history.size();
        for (int i = history.size() - 1; i >= 0; i--) {
            Store.Msg m = history.get(i);
            int len = m.text == null ? 0 : m.text.length();
            if (total + len > budget && start < history.size()) break;
            total += len;
            start = i;
        }
        for (int i = start; i < history.size(); i++) {
            Store.Msg m = history.get(i);
            JSONObject o = new JSONObject();
            o.put("role", m.user ? "user" : "assistant");
            o.put("content", m.text);
            msgs.put(o);
        }

        JSONObject u = new JSONObject();
        u.put("role", "user");
        if (imagePath != null && !imagePath.isEmpty()) {
            JSONArray parts = new JSONArray();
            JSONObject tp = new JSONObject();
            tp.put("type", "text");
            tp.put("text", userText.isEmpty() ? "看看这张图" : userText);
            parts.put(tp);
            JSONObject ip = new JSONObject();
            ip.put("type", "image_url");
            JSONObject url = new JSONObject();
            url.put("url", "data:" + mimeOf(imagePath) + ";base64," + base64File(imagePath));
            ip.put("image_url", url);
            parts.put(ip);
            u.put("content", parts);
        } else {
            u.put("content", userText);
        }
        msgs.put(u);

        JSONObject body = new JSONObject();
        body.put("model", model);
        body.put("messages", msgs);
        body.put("stream", false);
        body.put("temperature", 0.9);
        body.put("max_tokens", deepThink ? 1600 : 700);
        if (deepThink) {
            JSONObject thinking = new JSONObject();
            thinking.put("type", "enabled");
            body.put("thinking", thinking);
        }
        return body;
    }

    private static String mimeOf(String path) {
        String n = path.toLowerCase(java.util.Locale.US);
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".webp")) return "image/webp";
        if (n.endsWith(".gif")) return "image/gif";
        return "image/jpeg";
    }

    private static String base64File(String path) throws Exception {
        java.io.File f = new java.io.File(path);
        byte[] raw = new byte[(int) f.length()];
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        int off = 0;
        while (off < raw.length) {
            int n = in.read(raw, off, raw.length - off);
            if (n < 0) break;
            off += n;
        }
        in.close();
        return android.util.Base64.encodeToString(raw, android.util.Base64.NO_WRAP);
    }

    /** One blocking call. Returns {content, reasoning}; throws with a human message on failure. */
    private static String[] callOnce(String endpoint, String apiKey, String payload,
                                     int connectMs, int readMs) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(connectMs);
            conn.setReadTimeout(readMs);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            if (apiKey != null && !apiKey.trim().isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + apiKey.trim());
            }
            conn.setRequestProperty("Accept-Encoding", "identity");
            conn.setRequestProperty("Accept", "application/json");
            OutputStream os = conn.getOutputStream();
            os.write(payload.getBytes(StandardCharsets.UTF_8));
            os.flush();
            os.close();

            int code = conn.getResponseCode();
            InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            StringBuilder sb = new StringBuilder();
            if (in != null) {
                BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();
            }
            String raw = sb.toString();
            if (code < 200 || code >= 300) throw new Exception("接口返回 " + code + "：" + shortError(raw));
            JSONObject o = new JSONObject(raw);
            JSONArray choices = o.optJSONArray("choices");
            if (choices == null || choices.length() == 0) throw new Exception("没有拿到回复内容");
            JSONObject msg = choices.getJSONObject(0).optJSONObject("message");
            if (msg == null) msg = new JSONObject();
            String content = msg.optString("content", "").trim();
            String reasoning = msg.optString("reasoning_content", msg.optString("reasoning", ""));
            if (content.isEmpty()) throw new Exception("回复是空的，稍后再试一次");
            return new String[]{content, reasoning};
        } finally {
            conn.disconnect();
        }
    }

    public static void compress(String transcript, Cb cb) {
        Context app = App.context();
        if (app == null) { cb.fail("no context"); return; }
        String apiKey = key(app);
        if (apiKey.trim().isEmpty()) { cb.fail("no key"); return; }
        JSONArray msgs = new JSONArray();
        try {
            JSONObject sys = new JSONObject();
            sys.put("role", "system");
            sys.put("content", Prompt.COMPRESS_SYSTEM);
            msgs.put(sys);
            JSONObject u = new JSONObject();
            u.put("role", "user");
            u.put("content", transcript);
            msgs.put(u);

            JSONObject body = new JSONObject();
            body.put("model", model(app));
            body.put("messages", msgs);
            body.put("stream", false);
            body.put("temperature", 0.3);
            body.put("max_tokens", 500);
            post(url(app), apiKey, body.toString(), false, cb);
        } catch (Exception e) {
            cb.fail(e.getMessage());
        }
    }

    private static void post(String url, String apiKey, String payload, boolean chat, Cb cb) {
        EXEC.execute(() -> {
            String result = null;
            String error = null;
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(chat ? 120000 : 60000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                conn.setRequestProperty("Authorization", "Bearer " + apiKey);
                conn.setRequestProperty("Accept", "application/json");
                OutputStream os = conn.getOutputStream();
                os.write(payload.getBytes(StandardCharsets.UTF_8));
                os.flush();
                os.close();

                int code = conn.getResponseCode();
                InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
                StringBuilder sb = new StringBuilder();
                if (in != null) {
                    BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                    br.close();
                }
                String raw = sb.toString();
                if (code < 200 || code >= 300) {
                    error = "接口返回 " + code + "：" + shortError(raw);
                } else {
                    JSONObject o = new JSONObject(raw);
                    JSONArray choices = o.optJSONArray("choices");
                    if (choices == null || choices.length() == 0) {
                        error = "没有拿到回复内容";
                    } else {
                        JSONObject msg = choices.getJSONObject(0).optJSONObject("message");
                        if (msg == null) msg = new JSONObject();
                        String content = msg.optString("content", "").trim();
                        String reasoning = msg.optString("reasoning_content", msg.optString("reasoning", ""));
                        if (content.isEmpty()) {
                            error = "回复是空的，稍后再试一次";
                        } else {
                            result = content;
                            final String fr = reasoning;
                            final String fc = content;
                            MAIN.post(() -> cb.ok(fc, fr));
                            return;
                        }
                    }
                }
            } catch (Exception e) {
                error = "网络或解析出错：" + e.getMessage();
            }
            final String fe = error == null ? "未知错误" : error;
            MAIN.post(() -> cb.fail(fe));
        });
    }

    private static String shortError(String raw) {
        if (raw == null || raw.isEmpty()) return "无内容";
        try {
            JSONObject o = new JSONObject(raw);
            JSONObject err = o.optJSONObject("error");
            if (err != null) return err.optString("message", raw.substring(0, Math.min(120, raw.length())));
        } catch (Exception ignored) {}
        return raw.substring(0, Math.min(160, raw.length()));
    }
}
