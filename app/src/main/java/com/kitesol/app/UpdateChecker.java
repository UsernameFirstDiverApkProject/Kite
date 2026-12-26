package com.kitesol.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 1.9.4：每次启动自动检查 GitHub 仓库最新 Release。
 * 有新版本时用 App 同一套 GlassDialog（自动跟随液态玻璃 / 经典两种主题）弹出更新提示：
 *   标题「有新版本，最新版本 xxx 立即下载安装」
 *   中间：本次更新内容（从 Release 说明里的列表项解析而来）
 *   底部：「更新」按钮 → 下载 APK → 自动拉起系统安装器
 */
public final class UpdateChecker {
    private static final String RELEASES_LATEST =
            "https://api.github.com/repos/UsernameFirstDiverApkProject/Kite/releases/latest";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static boolean checked = false;     // 每次进程启动只检查一次
    private static boolean dialogShown = false;

    private UpdateChecker() {}

    public static void checkOnLaunch(Activity act) {
        if (checked) return;
        checked = true;
        final Context app = act.getApplicationContext();
        final String cur = versionName(app);
        new Thread(() -> {
            HttpURLConnection c = null;
            try {
                c = open(RELEASES_LATEST);
                if (c.getResponseCode() != 200) return;
                String json = readAll(c.getInputStream());
                JSONObject rel = new JSONObject(json);
                String tag = rel.optString("tag_name", "");
                String ver = (tag.startsWith("v") || tag.startsWith("V")) ? tag.substring(1) : tag;
                if (ver.isEmpty() || compare(ver, cur) <= 0) return;
                final String body = rel.optString("body", "");
                String url = "";
                long size = 0;
                JSONArray assets = rel.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject o = assets.getJSONObject(i);
                        String n = o.optString("name", "").toLowerCase(java.util.Locale.US);
                        if (n.endsWith(".apk")) {
                            url = o.optString("browser_download_url", "");
                            size = o.optLong("size", 0);
                            break;
                        }
                    }
                }
                if (url.isEmpty()) return;
                final String fv = ver, fu = url;
                final long fs = size;
                MAIN.post(() -> {
                    if (act.isFinishing() || act.isDestroyed()) return;
                    if (dialogShown) return;
                    dialogShown = true;
                    showDialog(act, fv, body, fu, fs);
                });
            } catch (Exception ignored) {
                // 离线、限流等情况静默跳过，不影响正常使用
            } finally {
                if (c != null) c.disconnect();
            }
        }, "kite-update-check").start();
    }

    // ------------------------------------------------------------------ 弹框

    private static void showDialog(final Activity a, final String ver, final String body,
                                   final String url, final long size) {
        final Theme th = Theme.of(a);
        final GlassDialog d = new GlassDialog(a,
                "有新版本，最新版本 " + ver + " 立即下载安装", null, true);

        // —— 中间区域：本次更新内容（由 Release 说明里的列表项计算而来）——
        final List<String> notes = parseNotes(body);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.bottomMargin = (int) Theme.dp(a, 8f);
        d.addView(U.text(a, "本次更新内容", 12.5f, th.sub, U.MED), hlp);
        if (notes.isEmpty()) {
            d.addView(U.text(a, "细节见发布页说明。", 13f, th.sub, U.REG));
        } else {
            for (String line : notes) {
                TextView tv = U.text(a, "• " + line, 13f, th.sub, U.REG);
                tv.setLineSpacing(0f, 1.15f);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.bottomMargin = (int) Theme.dp(a, 7f);
                d.addView(tv, lp);
            }
        }

        final TextView progress = U.text(a, "", 12f, th.faint, U.REG);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
        plp.topMargin = (int) Theme.dp(a, 8f);
        d.addView(progress, plp);

        final boolean[] busy = {false};
        d.addButton("更新", true, () -> {
            if (busy[0]) return;
            if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
                progress.setVisibility(View.VISIBLE);
                progress.setText("请先允许「风筝」安装未知应用，返回后再点一次「更新」。");
                try {
                    a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:" + a.getPackageName())));
                } catch (Exception e) {
                    Tip.show(a, "请到系统设置里允许本应用安装未知应用");
                }
                return;
            }
            busy[0] = true;
            progress.setVisibility(View.VISIBLE);
            progress.setText("正在下载… 0%");
            download(a, url, size, progress, () -> busy[0] = false);
        });
        d.show();
    }

    /** 只取 Release 说明里的列表项（- / * / • / 1. 开头）作为更新条目。 */
    static List<String> parseNotes(String body) {
        List<String> out = new ArrayList<>();
        if (body == null) return out;
        for (String raw : body.replace("\r", "").split("\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            boolean bullet = line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ");
            boolean numbered = line.matches("^\\d+[.、)]\\s+.*");
            if (!bullet && !numbered) continue;   // 标题、段落、校验值等不显示
            if (bullet) line = line.substring(2).trim();
            else line = line.replaceFirst("^\\d+[.、)]\\s+", "");
            line = line.replace("**", "").replace("`", "").trim();
            if (line.isEmpty()) continue;
            if (line.length() > 90) line = line.substring(0, 90) + "…";
            out.add(line);
            if (out.size() >= 12) break;
        }
        return out;
    }

    // ------------------------------------------------------------------ 下载与安装

    private static void download(final Activity a, final String url, final long expectSize,
                                 final TextView progress, final Runnable onFail) {
        final Context app = a.getApplicationContext();
        new Thread(() -> {
            HttpURLConnection c = null;
            try {
                File out = ApkProvider.fileOf(app);
                File dir = out.getParentFile();
                if (dir != null && !dir.exists()) dir.mkdirs();
                if (out.exists()) out.delete();
                c = open(url);
                if (c.getResponseCode() != 200) throw new Exception("服务器返回 " + c.getResponseCode());
                long total = c.getContentLengthLong() > 0 ? c.getContentLengthLong() : expectSize;
                InputStream in = new BufferedInputStream(c.getInputStream(), 1 << 16);
                FileOutputStream fo = new FileOutputStream(out);
                byte[] buf = new byte[1 << 16];
                long got = 0;
                int lastPct = -1;
                long lastUi = 0;
                int n;
                while ((n = in.read(buf)) > 0) {
                    fo.write(buf, 0, n);
                    got += n;
                    if (total > 0) {
                        long now = System.currentTimeMillis();
                        if (now - lastUi > 150) {
                            lastUi = now;
                            final int pct = (int) Math.min(100, got * 100 / total);
                            if (pct != lastPct) {
                                lastPct = pct;
                                MAIN.post(() -> {
                                    if (a.isFinishing() || a.isDestroyed()) return;
                                    progress.setText("正在下载… " + pct + "%");
                                });
                            }
                        }
                    }
                }
                fo.flush();
                fo.close();
                in.close();
                if (expectSize > 0 && got < expectSize) throw new Exception("下载不完整");
                MAIN.post(() -> {
                    progress.setText("下载完成，正在打开系统安装器…");
                    install(a);
                });
            } catch (Exception e) {
                MAIN.post(() -> {
                    if (a.isFinishing() || a.isDestroyed()) return;
                    String msg = e.getMessage() == null ? "网络错误" : e.getMessage();
                    progress.setText("下载失败：" + msg + "，请稍后再试。");
                    onFail.run();
                });
            } finally {
                if (c != null) c.disconnect();
            }
        }, "kite-update-download").start();
    }

    private static void install(Activity a) {
        try {
            Uri uri = ApkProvider.uriOf(a);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            a.startActivity(i);
        } catch (Exception e) {
            Tip.show(a, "无法打开系统安装器，请检查未知来源安装权限");
        }
    }

    // ------------------------------------------------------------------ 工具

    private static HttpURLConnection open(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(12000);
        c.setReadTimeout(20000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "Kite-Android");
        c.setRequestProperty("Accept", "application/vnd.github+json, application/octet-stream");
        return c;
    }

    private static String readAll(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) sb.append(new String(buf, 0, n, StandardCharsets.UTF_8));
        in.close();
        return sb.toString();
    }

    private static String versionName(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return pi.versionName == null ? "0" : pi.versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    static int compare(String a, String b) {
        String[] x = a.split("[^0-9]+");
        String[] y = b.split("[^0-9]+");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int xi = i < x.length ? parse(x[i]) : 0;
            int yi = i < y.length ? parse(y[i]) : 0;
            if (xi != yi) return xi < yi ? -1 : 1;
        }
        return 0;
    }

    private static int parse(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return 0; }
    }
}
