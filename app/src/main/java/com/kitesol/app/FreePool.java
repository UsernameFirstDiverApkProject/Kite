package com.kitesol.app;

import android.content.Context;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Third-party free tiers, all speaking the OpenAI chat shape. Nothing here is operated by the
 * app: every request leaves the device for a vendor we do not control. Lines that need a key are
 * skipped until the user pastes one in, and the ones without a key act as a last resort.
 */
public final class FreePool {
    public static final String PREF_KEY = "free_pool_stats";
    public static final String PREF_ON = "free_mode";
    private static final String PREF_KEY_PREFIX = "fk_";

    public static final class Provider {
        public final String id, name, url, model, note;
        public final boolean requiresKey;
        public final boolean vision;
        public final int rpm, rpd;

        public Provider(String id, String name, String url, String model,
                        boolean requiresKey, boolean vision, int rpm, int rpd, String note) {
            this.id = id; this.name = name; this.url = url; this.model = model;
            this.requiresKey = requiresKey; this.vision = vision;
            this.rpm = rpm; this.rpd = rpd; this.note = note;
        }

        public String limit() {
            return rpm + " 次/分 · " + rpd + " 次/日";
        }

        public boolean ready(Context c) {
            return !requiresKey || !keyOf(c, id).isEmpty();
        }
    }

    public static List<Provider> builtin() {
        List<Provider> list = new ArrayList<>();
        list.add(new Provider("pollinations", "Pollinations", "https://text.pollinations.ai/openai",
                "openai", false, false, 10, 500, "零认证，最后兜底"));
        list.add(new Provider("groq", "Groq Llama 3.3", "https://api.groq.com/openai/v1/chat/completions",
                "llama-3.3-70b-versatile", true, false, 30, 14400, "注册即用，速度最快"));
        list.add(new Provider("cerebras", "Cerebras Llama 3.3", "https://api.cerebras.ai/v1/chat/completions",
                "llama3.3-70b", true, false, 30, 14400, "日限很大"));
        list.add(new Provider("gemini", "Google AI Studio", "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
                "gemini-2.5-flash", true, true, 15, 1500, "Gemini Flash 免费层"));
        list.add(new Provider("openrouter", "OpenRouter :free", "https://openrouter.ai/api/v1/chat/completions",
                "deepseek/deepseek-r1:free", true, false, 20, 200, "免费模型池"));
        list.add(new Provider("zhipu", "智谱 GLM-4.7-Flash", "https://open.bigmodel.cn/api/paas/v4/chat/completions",
                "glm-4.7-flash", true, false, 1, 1000, "长期 0 元，国内直连，并发 1"));
        list.add(new Provider("sili-qwen3", "硅基流动 Qwen3-8B", "https://api.siliconflow.cn/v1/chat/completions",
                "Qwen/Qwen3-8B", true, false, 20, 1000, "零价小模型"));
        list.add(new Provider("sili-glm4", "硅基流动 GLM-4-9B", "https://api.siliconflow.cn/v1/chat/completions",
                "THUDM/GLM-4-9B-0414", true, false, 20, 1000, "零价小模型"));
        list.add(new Provider("sili-glmz1", "硅基流动 GLM-Z1-9B", "https://api.siliconflow.cn/v1/chat/completions",
                "THUDM/GLM-Z1-9B-0414", true, false, 20, 1000, "零价推理小模型"));
        list.add(new Provider("sili-ds", "硅基流动 R1-Distill-8B", "https://api.siliconflow.cn/v1/chat/completions",
                "deepseek-ai/DeepSeek-R1-0528-Qwen3-8B", true, false, 20, 1000, "零价，带思考"));
        list.add(new Provider("sambanova", "SambaNova Llama 3.3", "https://api.sambanova.ai/v1/chat/completions",
                "Llama-3.3-70B-Instruct", true, false, 20, 1000, "免费额度"));
        list.add(new Provider("mistral", "Mistral Small", "https://api.mistral.ai/v1/chat/completions",
                "mistral-small-latest", true, false, 60, 1000, "免费实验层"));
        list.add(new Provider("nvidia", "NVIDIA NIM", "https://integrate.api.nvidia.com/v1/chat/completions",
                "meta/llama-3.3-70b-instruct", true, false, 40, 1000, "构建额度"));
        return list;
    }

    public static String keyOf(Context c, String id) {
        return KeyVault.get(c, PREF_KEY_PREFIX + id).trim();
    }

    public static void setKey(Context c, String id, String key) {
        KeyVault.set(c, PREF_KEY_PREFIX + id, key);
    }

    public static boolean enabled(Context c) {
        return c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).getBoolean(PREF_ON, false);
    }

    public static void setEnabled(Context c, boolean on) {
        c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit().putBoolean(PREF_ON, on).apply();
    }

    /** {id: {ok, fail, ms, t}} — t is the last attempt time, used for a slow decay. */
    public static JSONObject stats(Context c) {
        try {
            return new JSONObject(c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE)
                    .getString(PREF_KEY, "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public static void record(Context c, String id, boolean ok, long ms) {
        if (c == null) return;
        JSONObject all = stats(c);
        try {
            JSONObject o = all.optJSONObject(id);
            if (o == null) o = new JSONObject();
            int okN = o.optInt("ok", 0) + (ok ? 1 : 0);
            int failN = o.optInt("fail", 0) + (ok ? 0 : 1);
            long avg = o.optLong("ms", ms);
            if (ok) avg = avg <= 0 ? ms : (avg * 3 + ms) / 4;
            o.put("ok", okN).put("fail", failN).put("ms", avg).put("t", System.currentTimeMillis());
            all.put(id, o);
        } catch (Exception ignored) {}
        c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit()
                .putString(PREF_KEY, all.toString()).apply();
    }

    public static int successRate(Context c, String id) {
        JSONObject o = stats(c).optJSONObject(id);
        if (o == null) return -1;
        int ok = o.optInt("ok", 0), fail = o.optInt("fail", 0);
        if (ok + fail == 0) return -1;
        return Math.round(100f * ok / (ok + fail));
    }

    public static long avgMs(Context c, String id) {
        JSONObject o = stats(c).optJSONObject(id);
        return o == null ? 0 : o.optLong("ms", 0);
    }

    public interface Ping { void done(boolean ok, long ms); }

    /** A one-token probe so the panel can show which lines are alive right now. */
    public static void ping(final Provider p, final Ping cb) {
        final Context ctx = App.context();
        if (ctx == null) { cb.done(false, 0); return; }
        if (p.requiresKey && keyOf(ctx, p.id).isEmpty()) { cb.done(false, 0); return; }
        new Thread(() -> {
            long t0 = System.currentTimeMillis();
            boolean ok = false;
            java.net.HttpURLConnection conn = null;
            try {
                conn = (java.net.HttpURLConnection) new java.net.URL(p.url).openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(12000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                conn.setRequestProperty("Accept-Encoding", "identity");
                String key = keyOf(ctx, p.id);
                if (!key.isEmpty()) conn.setRequestProperty("Authorization", "Bearer " + key);
                String body = "{\"model\":\"" + p.model + "\",\"messages\":[{\"role\":\"user\",\"content\":\"hi\"}],\"max_tokens\":1,\"stream\":false}";
                java.io.OutputStream os = conn.getOutputStream();
                os.write(body.getBytes("UTF-8"));
                os.flush();
                os.close();
                int code = conn.getResponseCode();
                ok = code >= 200 && code < 300;
            } catch (Exception e) {
                ok = false;
            } finally {
                if (conn != null) conn.disconnect();
            }
            long ms = System.currentTimeMillis() - t0;
            record(ctx, p.id, ok, ms);
            cb.done(ok, ms);
        }).start();
    }

    /** Lines with a key come first, zero-auth ones sit at the back as the last resort. */
    public static List<Provider> ranked(Context c) {
        final List<Provider> list = builtin();
        Collections.sort(list, new Comparator<Provider>() {
            @Override public int compare(Provider a, Provider b) {
                return Double.compare(score(c, b), score(c, a));
            }
        });
        return list;
    }

    public static List<Provider> ready(Context c) {
        List<Provider> out = new ArrayList<>();
        for (Provider p : ranked(c)) if (p.ready(c)) out.add(p);
        return out;
    }

    private static double score(Context c, Provider p) {
        // Lines you configured yourself go first; keyless community lines are the last resort.
        double base = p.requiresKey ? (p.ready(c) ? 3000d : 2000d) : 300d;
        JSONObject o = stats(c).optJSONObject(p.id);
        if (o == null) return base + 500d;
        int ok = o.optInt("ok", 0), fail = o.optInt("fail", 0);
        double rate = (ok + 1d) / (ok + fail + 2d);
        long ms = o.optLong("ms", 4000);
        double speed = 1d - Math.min(ms, 20000d) / 20000d;
        return base + rate * 1000d + speed * 200d;
    }
}
