package com.kitesol.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;

import java.util.Locale;

/**
 * 音色页的合成 / 播放进度条：
 *  - 空闲：提示点试听；
 *  - 合成中：真实合成进度百分比 + 流动高光；
 *  - 播放中：变成声音播放进度条（当前时间 / 总时长）；
 *  - 完成 / 失败也有明确状态。
 */
public final class VoiceProgressBar extends View {
    public static final int IDLE = 0, SYNTH = 1, PLAY = 2, DONE = 3, ERROR = 4;

    private final Theme th;
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final RectF trk = new RectF();
    private final RectF fl = new RectF();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private int state = IDLE;
    private float frac = 0f;
    private long posMs = 0, durMs = 0;
    private String stage = "";
    private String notice = "";
    private long animStart = SystemClock.uptimeMillis();
    private boolean looping = false;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (!looping) return;
            invalidate();
            ui.postDelayed(this, 33);
        }
    };

    public VoiceProgressBar(Context c) {
        super(c);
        th = Theme.of(c).overlay();
        tp.setTypeface(U.MED);
        tp.setTextSize(Theme.sp(c, 13.5f));
        sp.setTypeface(U.REG);
        sp.setTextSize(Theme.sp(c, 11f));
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(1f, Theme.dp(c, 1f)));
        setWillNotDraw(false);
    }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        if (MeasureSpec.getMode(wSpec) != MeasureSpec.EXACTLY) w = (int) Theme.dp(getContext(), 300f);
        setMeasuredDimension(w, (int) Theme.dp(getContext(), 68f));
    }

    public int state() { return state; }
    public float fraction() { return frac; }
    public long positionMs() { return posMs; }
    public long durationMs() { return durMs; }

    public void reset() {
        state = IDLE; frac = 0f; posMs = 0; durMs = 0; stage = ""; notice = "";
        stopLoop(); invalidate();
    }

    public void setSynth(float f, String label) {
        state = SYNTH;
        frac = Math.max(0f, Math.min(1f, f));
        stage = label == null ? "" : label;
        notice = "";
        startLoop(); invalidate();
    }

    public void setPlaying() {
        if (state != PLAY) {
            state = PLAY; posMs = 0; durMs = 0; frac = 0f;
        }
        startLoop(); invalidate();
    }

    public void setPlayback(long pos, long dur) {
        state = PLAY;
        durMs = Math.max(0, dur);
        posMs = Math.max(0, Math.min(durMs > 0 ? durMs : pos, pos));
        frac = durMs > 0 ? Math.max(0f, Math.min(1f, posMs / (float) durMs)) : 0f;
        startLoop(); invalidate();
    }

    public void setDone() {
        state = DONE; frac = 1f; stage = ""; notice = "";
        stopLoop(); invalidate();
    }

    public void setError(String msg) {
        state = ERROR; notice = msg == null ? "" : msg;
        stopLoop(); invalidate();
    }

    public void setNotice(String msg) {
        notice = msg == null ? "" : msg;
        invalidate();
    }

    private void startLoop() {
        if (looping) return;
        looping = true;
        animStart = SystemClock.uptimeMillis();
        ui.postDelayed(ticker, 33);
    }

    private void stopLoop() {
        looping = false;
        ui.removeCallbacks(ticker);
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopLoop();
    }

    private static String time(long ms) {
        if (ms < 0) ms = 0;
        long s = ms / 1000;
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    @Override protected void onDraw(Canvas c) {
        float d = Theme.dp(getContext(), 1f);
        float w = getWidth(), h = getHeight();
        box.set(1.5f * d, 2f * d, w - 1.5f * d, h - 2f * d);
        float rad = 18f * d;

        // 深色磨砂托底，保证亮银蓝文字在壁纸或亮背景上都能看清。
        bg.setShader(new LinearGradient(0, box.top, 0, box.bottom,
                th.night ? 0xB80B1B30 : 0xB80A1A2E, 0x99071124, Shader.TileMode.CLAMP));
        c.drawRoundRect(box, rad, rad, bg);
        bg.setShader(null);
        stroke.setColor(Theme.withAlpha(th.accent, state == ERROR ? 0.55f : 0.34f));
        c.drawRoundRect(box, rad, rad, stroke);

        float pad = 14f * d;
        float left = box.left + pad, right = box.right - pad;

        // 进度条自带深色磨砂底，文字固定用亮银蓝，不跟随浅色主题变黑。
        int mainColor = state == ERROR ? 0xFFFF8E8E
                : (state == SYNTH || state == PLAY ? 0xFF8BE0FF : 0xFFF6FBFF);
        tp.setColor(mainColor);
        tp.setTextAlign(Paint.Align.LEFT);
        String label;
        String rightText;
        String sub;
        switch (state) {
            case SYNTH:
                label = "正在合成音色";
                rightText = Math.round(frac * 100f) + "%";
                sub = stage.isEmpty() ? "本机合成中，请稍候…" : stage;
                break;
            case PLAY:
                label = "正在播放";
                rightText = time(posMs) + " / " + time(durMs);
                sub = "进度条会跟着声音走";
                break;
            case DONE:
                label = "试听完成";
                rightText = durMs > 0 ? time(durMs) : "100%";
                sub = "声音没问题的话，现在就可以正常使用；想再听一次点下方按钮";
                break;
            case ERROR:
                label = "合成失败";
                rightText = "点试听重试";
                sub = notice.isEmpty() ? "没有拿到音频，再点一次「试听当前声音」" : notice;
                break;
            default:
                label = "试听进度";
                rightText = "";
                sub = "点「试听当前声音」开始合成，进度会显示在这里";
                break;
        }
        // RVC 合成失败回退原声等提示：在播放中 / 合成中也保持可见。
        if (!notice.isEmpty() && state != ERROR) sub = notice;
        c.drawText(label, left, box.top + 23f * d, tp);
        tp.setTextAlign(Paint.Align.RIGHT);
        if (!rightText.isEmpty()) c.drawText(rightText, right, box.top + 23f * d, tp);
        tp.setTextAlign(Paint.Align.LEFT);

        sp.setColor(state == ERROR ? 0xFFFFB8B8 : 0xFFD2ECFF);
        float maxW = Math.max(10f, right - left);
        if (sp.measureText(sub) > maxW) {
            String tail = "…";
            int n = sp.breakText(sub, true, Math.max(0f, maxW - sp.measureText(tail)), null);
            sub = sub.substring(0, Math.max(0, n)) + tail;
        }
        c.drawText(sub, left, box.top + 41f * d, sp);

        // 进度槽
        float ty = box.bottom - 14f * d;
        trk.set(left, ty - 3f * d, right, ty + 3f * d);
        track.setColor(0x33FFFFFF);
        c.drawRoundRect(trk, 3f * d, 3f * d, track);
        float f = Math.max(0f, Math.min(1f, frac));
        if (f > 0.002f) {
            float fw = Math.max(6f * d, trk.width() * f);
            fl.set(trk.left, trk.top, trk.left + fw, trk.bottom);
            int c1 = state == ERROR ? 0xFFFF7A7A : 0xFF8BE0FF;
            int c2 = state == ERROR ? 0xFFFFA8A8 : (th.liquid ? LiquidGlass.accent2(th) : 0xFF4FA8FF);
            fill.setShader(new LinearGradient(fl.left, fl.top, fl.right, fl.bottom, c1, c2, Shader.TileMode.CLAMP));
            c.drawRoundRect(fl, 3f * d, 3f * d, fill);
            fill.setShader(null);

            if (state == SYNTH || state == PLAY) {
                // 流动高光：合成 / 播放时让进度条显得“活着”。
                c.save();
                c.clipRect(fl);
                float cycle = 1100f;
                float phase = ((SystemClock.uptimeMillis() - animStart) % (long) cycle) / cycle;
                float sx = fl.left - 30f * d + phase * (fl.width() + 60f * d);
                shine.setShader(new LinearGradient(sx - 26f * d, 0, sx + 26f * d, 0,
                        0x00FFFFFF, 0x70FFFFFF, Shader.TileMode.CLAMP));
                c.drawRect(sx - 26f * d, fl.top, sx + 26f * d, fl.bottom, shine);
                shine.setShader(null);
                c.restore();
            }
            // 进度头小圆点
            float hx = fl.right;
            fill.setColor(0x55FFFFFF);
            c.drawCircle(hx, ty, 5.5f * d, fill);
            fill.setColor(state == ERROR ? 0xFFFFD6D6 : 0xFFFFFFFF);
            c.drawCircle(hx, ty, 2.8f * d, fill);
        }
    }
}