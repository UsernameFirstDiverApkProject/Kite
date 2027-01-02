package com.kitesol.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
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
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 每次启动（最多 24 小时一次）检查 GitHub 仓库最新 Release。
 * 有新版本时用 App 同一套 GlassDialog（自动跟随液态玻璃 / 经典两种主题）弹出更新提示：
 *   标题「有新版本，最新版本 xxx 立即下载安装」
 *   中间：本次更新内容（从 Release 说明里的列表项解析而来）
 *   底部：「忽略此版本」+「更新」→ 下载 APK → 校验 SHA-256 / 签名 → 自动拉起系统安装器
 *
 * 1.9.5 增加：只接受 vX.Y.Z 形式的 tag；24 小时节流；「忽略此版本」；
 *             下载后校验 SHA-256（取自 Release 说明的「校验值」）与签名证书（与当前包一致才安装）；
 *             只允许 https 且域名属于 GitHub；响应读取有 1MB 上限；已安装新版后自动清理残留更新包。
 */
public final class UpdateChecker {
    private static final String RELEASES_LATEST =
            "https://api.github.com/repos/UsernameFirstDiverApkProject/Kite/releases/latest";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Pattern TAG = Pattern.compile("^v?(\\d+)\\.(\\d+)\\.(\\d+)$");
    private static final long CHECK_INTERVAL_MS = 24L * 3600 * 1000;
    private static final long MAX_RESPONSE = 1024 * 1024;      // GitHub API 响应最大 1MB
    private static final String PREF_LAST = "update_last_check";
    private static final String PREF_IGNORE = "update_ignored_ver";
    private static boolean checked = false;     // 每次进程启动只检查一次
    private static boolean dialogShown = false;

    private UpdateChecker() {}

    public static void checkOnLaunch(Activity act) {
        if (checked) return;
        checked = true;
        final Context app = act.getApplicationContext();
        cleanupOldApk(app);
        final SharedPreferences sp = app.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE);
        long last = sp.getLong(PREF_LAST, 0);
        if (last > 0 && System.currentTimeMillis() - last < CHECK_INTERVAL_MS) return;
        final String cur = versionName(app);
        new Thread(() -> {
            HttpURLConnection c = null;
            try {
                c = open(RELEASES_LATEST, "api.github.com");
                if (c.getResponseCode() != 200) return;
                String json = readAll(c.getInputStream());
                JSONObject rel = new JSONObject(json);
                String tag = rel.optString("tag_name", "").trim();
                Matcher mt = TAG.matcher(tag);
                if (!mt.matches()) return;    // 只认 vX.Y.Z，带后缀的预发布 tag 一律忽略
                final String ver = mt.group(1) + "." + mt.group(2) + "." + mt.group(3);
                sp.edit().putLong(PREF_LAST, System.currentTimeMillis()).apply();
                if (compare(ver, cur) <= 0) return;
                if (ver.equals(sp.getString(PREF_IGNORE, ""))) return;   // 用户忽略过这个版本
                final String body = rel.optString("body", "");
                String url = "";
                long size = 0;
                JSONArray assets = rel.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject o = assets.getJSONObject(i);
                        String n = o.optString("name", "").toLowerCase(Locale.US);
                        if (n.endsWith(".apk")) {
                            url = o.optString("browser_download_url", "");
                            size = o.optLong("size", 0);
                            break;
                        }
                    }
                }
                if (url.isEmpty()) return;
                final String fv = ver, fu = url, fsha = expectedSha(body);
                final long fs = size;
                MAIN.post(() -> {
                    if (act.isFinishing() || act.isDestroyed()) return;
                    if (dialogShown) return;
                    dialogShown = true;
                    showDialog(act, fv, body, fu, fs, fsha);
                });
            } catch (Exception ignored) {
                // 离线、限流等情况静默跳过，不影响正常使用；不记录检查时间，下次启动会再试
            } finally {
                if (c != null) c.disconnect();
            }
        }, "kite-update-check").start();
    }

    // ------------------------------------------------------------------ 弹框

    private static void showDialog(final Activity a, final String ver, final String body,
                                   final String url, final long size, final String sha) {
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

        // 1.9.5：签名更换提醒（1.9.3 及更早 → 1.9.4 起改了签名证书，必须卸载重装，先导出对话包）
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = (int) Theme.dp(a, 4f);
        d.addView(U.text(a, "提示：如果当前是 1.9.3 或更早版本、需要先卸载旧版才能装新版，"
                + "卸载前请先在旧版里导出对话包，新版可直接导入。1.9.4 及之后的版本可直接覆盖升级，不会丢数据。",
                11.5f, th.faint, U.REG), nlp);

        final TextView progress = U.text(a, "", 12f, th.faint, U.REG);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
        plp.topMargin = (int) Theme.dp(a, 8f);
        d.addView(progress, plp);

        final boolean[] busy = {false};
        d.addButton("忽略此版本", false, () -> {
            a.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit()
                    .putString(PREF_IGNORE, ver).apply();
            Tip.show(a, "已忽略 " + ver + "，下个版本还会提醒");
            d.dismiss();
        });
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
            download(a, url, size, sha, progress, () -> busy[0] = false);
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

    /** 从 Release 说明里找「xxx.apk SHA-256：<64位十六进制>」这一行的哈希。找不到返回 ""。 */
    static String expectedSha(String body) {
        if (body == null) return "";
        Pattern hex = Pattern.compile("[0-9a-fA-F]{64}");
        for (String line : body.replace("\r", "").split("\n")) {
            String l = line.toLowerCase(Locale.US);
            if (!l.contains("apk")) continue;
            if (!l.contains("sha-256") && !l.contains("sha256")) continue;
            Matcher m = hex.matcher(line);
            if (m.find()) return m.group().toLowerCase(Locale.US);
        }
        return "";
    }

    /** 是否是形如 v1.9.5 / 1.9.5 的正式版本 tag。 */
    static boolean isReleaseTag(String tag) {
        return tag != null && TAG.matcher(tag.trim()).matches();
    }

    // ------------------------------------------------------------------ 下载、校验与安装

    private static void download(final Activity a, final String url, final long expectSize,
                                 final String expectedSha, final TextView progress, final Runnable onFail) {
        final Context app = a.getApplicationContext();
        new Thread(() -> {
            HttpURLConnection c = null;
            try {
                File out = ApkProvider.fileOf(app);
                File dir = out.getParentFile();
                if (dir != null && !dir.exists()) dir.mkdirs();
                if (out.exists()) out.delete();
                c = open(url, null);
                if (c.getResponseCode() != 200) throw new Exception("服务器返回 " + c.getResponseCode());
                // 1.9.5：重定向后的最终地址也必须是 https 的 GitHub 域名
                URL finalUrl = c.getURL();
                if (finalUrl == null || !"https".equals(finalUrl.getProtocol())
                        || !allowedDownloadHost(finalUrl.getHost())) {
                    throw new Exception("下载地址不在 github.com 域内，已中止");
                }
                long total = c.getContentLengthLong() > 0 ? c.getContentLengthLong() : expectSize;
                InputStream in = new BufferedInputStream(c.getInputStream(), 1 << 16);
                FileOutputStream fo = new FileOutputStream(out);
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                byte[] buf = new byte[1 << 16];
                long got = 0;
                int lastPct = -1;
                long lastUi = 0;
                int n;
                while ((n = in.read(buf)) > 0) {
                    fo.write(buf, 0, n);
                    md.update(buf, 0, n);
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
                if (expectSize > 0 && got != expectSize) throw new Exception("下载不完整");
                // 1.9.5：先校验 SHA-256（与 Release 说明「校验值」一致），不一致直接删除
                String gotSha = hex(md.digest());
                if (expectedSha != null && !expectedSha.isEmpty() && !expectedSha.equals(gotSha)) {
                    out.delete();
                    throw new Exception("安装包校验失败（SHA-256 不一致），请到发布页手动下载");
                }
                // 1.9.5：再核对签名证书必须与当前安装的 App 一致（防止被替换成其他签名的包）
                String selfCert = certSha256(app);
                String apkCert = apkCertSha256(app, out.getAbsolutePath());
                if (apkCert.isEmpty() || (!selfCert.isEmpty() && !selfCert.equals(apkCert))) {
                    out.delete();
                    throw new Exception("安装包签名与当前版本不一致，已删除，请到发布页手动下载");
                }
                MAIN.post(() -> {
                    progress.setText("校验通过，正在打开系统安装器…");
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

    // ------------------------------------------------------------------ 缓存清理

    /** 1.9.5：启动时若残留的更新包版本已经装上（或更旧），就把它删掉，避免白占 ~200MB。 */
    public static void cleanupOldApk(Context c) {
        try {
            File f = ApkProvider.fileOf(c);
            if (!f.exists()) return;
            int apkCode = apkVersionCode(c, f.getAbsolutePath());
            long installed = appVersionCode(c);
            if (apkCode > 0 && installed >= apkCode) f.delete();
        } catch (Exception ignored) {}
    }

    /** 已下载更新包的大小（字节）；不存在返回 0。设置页「清理更新缓存」用。 */
    public static long cachedApkSize(Context c) {
        File f = ApkProvider.fileOf(c);
        return f.exists() ? f.length() : 0;
    }

    public static boolean clearCachedApk(Context c) {
        File f = ApkProvider.fileOf(c);
        return !f.exists() || f.delete();
    }

    private static long appVersionCode(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception e) {
            return Long.MAX_VALUE;
        }
    }

    private static int apkVersionCode(Context c, String path) {
        try {
            PackageManager pm = c.getPackageManager();
            PackageInfo pi = pm.getPackageArchiveInfo(path, 0);
            if (pi == null) return 0;
            long v = Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
            return (int) v;
        } catch (Exception e) {
            return 0;
        }
    }

    // ------------------------------------------------------------------ 签名证书

    private static String certSha256(Context c) {
        try {
            PackageManager pm = c.getPackageManager();
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo pi = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
                if (pi.signingInfo != null) {
                    Signature[] s = pi.signingInfo.getApkContentsSigners();
                    if (s != null && s.length > 0) return sha256Hex(s[0].toByteArray());
                }
            }
            PackageInfo pi = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES);
            if (pi.signatures != null && pi.signatures.length > 0) return sha256Hex(pi.signatures[0].toByteArray());
        } catch (Exception ignored) {}
        return "";
    }

    private static String apkCertSha256(Context c, String path) {
        try {
            PackageManager pm = c.getPackageManager();
            int flags = Build.VERSION.SDK_INT >= 28
                    ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
            PackageInfo pi = pm.getPackageArchiveInfo(path, flags);
            if (pi == null) return "";
            if (Build.VERSION.SDK_INT >= 28 && pi.signingInfo != null) {
                Signature[] s = pi.signingInfo.getApkContentsSigners();
                if (s != null && s.length > 0) return sha256Hex(s[0].toByteArray());
            }
            if (pi.signatures != null && pi.signatures.length > 0) return sha256Hex(pi.signatures[0].toByteArray());
        } catch (Exception ignored) {}
        return "";
    }

    // ------------------------------------------------------------------ 工具

    /** 打开连接：必须 https；host 非空时必须命中白名单。 */
    private static HttpURLConnection open(String url, String host) throws Exception {
        if (url == null || !url.startsWith("https://")) throw new Exception("不安全的下载地址");
        URL u = new URL(url);
        if (host != null && !host.equalsIgnoreCase(u.getHost())) throw new Exception("接口地址异常");
        if (host == null && !allowedDownloadHost(u.getHost())) throw new Exception("下载地址不在 github.com 域内");
        HttpURLConnection c = (HttpURLConnection) u.openConnection();
        c.setConnectTimeout(12000);
        c.setReadTimeout(20000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "Kite-Android");
        c.setRequestProperty("Accept", "application/vnd.github+json, application/octet-stream");
        return c;
    }

    private static boolean allowedDownloadHost(String host) {
        if (host == null) return false;
        String h = host.toLowerCase(Locale.US);
        return h.equals("github.com") || h.endsWith(".github.com")
                || h.equals("githubusercontent.com") || h.endsWith(".githubusercontent.com");
    }

    private static String readAll(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        byte[] buf = new byte[8192];
        int n;
        long total = 0;
        while ((n = in.read(buf)) > 0) {
            total += n;
            if (total > MAX_RESPONSE) throw new Exception("响应过大");
            sb.append(new String(buf, 0, n, StandardCharsets.UTF_8));
        }
        in.close();
        return sb.toString();
    }

    private static String sha256Hex(byte[] data) {
        try {
            return hex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (Exception e) {
            return "";
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(String.format(Locale.US, "%02x", b & 0xFF));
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
