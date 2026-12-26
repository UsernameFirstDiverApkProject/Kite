package com.kitesol.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.media.MediaMetadataRetriever;
import android.view.View;

/** A settings row that shows the imported picture or video frame, so the import is visibly confirmed. */
public class PreviewRow extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Theme th;
    private final String title;
    private String hint;
    private Bitmap thumb;

    public PreviewRow(Context c, String title) {
        super(c);
        th = Theme.of(c);
        this.title = title;
        this.hint = "未设置";
        tp.setTypeface(U.MED);
        tp.setTextSize(Theme.sp(c, 14.5f));
        sp.setTypeface(U.REG);
        sp.setTextSize(Theme.sp(c, 11.5f));
        fill.setColor(th.night ? 0x22FFFFFF : 0x33FFFFFF);
        stroke.setColor(th.divider);
    }

    public void setMedia(String path, String type, String name) {
        if (path == null || path.isEmpty()) {
            thumb = null;
            hint = "未设置";
        } else {
            thumb = load(getContext(), path, "video".equals(type));
            hint = "已导入 · " + (name == null ? "" : name);
        }
        invalidate();
        requestLayout();
    }

    public static Bitmap load(Context c, String path, boolean video) {
        try {
            if (video) {
                MediaMetadataRetriever r = new MediaMetadataRetriever();
                r.setDataSource(path);
                Bitmap b = r.getFrameAtTime(300000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                r.release();
                return b;
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 4;
            return BitmapFactory.decodeFile(path, o);
        } catch (Exception e) {
            return null;
        }
    }

    /** True when the file decodes into an actual bitmap (used to reject unreadable picks). */
    public static boolean canDecode(String path) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            return o.outWidth > 0 && o.outHeight > 0;
        } catch (Exception e) {
            return false;
        }
    }

    /** True when MediaPlayer can prepare the file, i.e. it is a video this device can play. */
    public static boolean canPlayVideo(String path) {
        android.media.MediaPlayer probe = null;
        try {
            probe = new android.media.MediaPlayer();
            probe.setDataSource(path);
            probe.prepare();
            return probe.getDuration() > 0;
        } catch (Exception e) {
            return false;
        } finally {
            if (probe != null) { try { probe.release(); } catch (Exception ignored) {} }
        }
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        setMeasuredDimension(w > 0 ? w : (int) Theme.dp(getContext(), 240f), (int) Theme.dp(getContext(), 76f));
    }

    @Override
    protected void onDraw(Canvas c) {
        float pad = Theme.dp(getContext(), 16f);
        float h = getHeight();
        float cy = h / 2f;
        float side = Theme.dp(getContext(), 52f);
        RectF thumbRect = new RectF(pad, cy - side / 2f, pad + side, cy + side / 2f);

        float thumbRad = Theme.dp(getContext(), th.liquid ? 12f : 10f);
        if (th.liquid) {
            LiquidGlass.panel(c, thumbRect, thumbRad, th, -1);
        } else {
            fill.setStyle(Paint.Style.FILL);
            c.drawRoundRect(thumbRect, thumbRad, thumbRad, fill);
        }
        if (thumb != null) {
            c.save();
            Path clip = new Path();
            clip.addRoundRect(thumbRect, thumbRad, thumbRad, Path.Direction.CW);
            c.clipPath(clip);
            int s = Math.min(thumb.getWidth(), thumb.getHeight());
            Rect src = new Rect((thumb.getWidth() - s) / 2, (thumb.getHeight() - s) / 2,
                    (thumb.getWidth() + s) / 2, (thumb.getHeight() + s) / 2);
            c.drawBitmap(thumb, src, thumbRect, null);
            c.restore();
        } else {
            tp.setColor(th.faint);
            tp.setTextSize(Theme.sp(getContext(), 11f));
            tp.setTextAlign(Paint.Align.CENTER);
            c.drawText("无", thumbRect.centerX(), cy - (tp.descent() + tp.ascent()) / 2f, tp);
        }
        if (!th.liquid) {
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(Theme.dp(getContext(), 1f));
            c.drawRoundRect(thumbRect, thumbRad, thumbRad, stroke);
        }

        tp.setColor(th.text);
        tp.setTextSize(Theme.sp(getContext(), 14.5f));
        tp.setTextAlign(Paint.Align.LEFT);
        float x = pad + side + Theme.dp(getContext(), 12f);
        c.drawText(title, x, cy - Theme.dp(getContext(), 8f) - (tp.descent() + tp.ascent()) / 2f, tp);
        sp.setColor(th.faint);
        c.drawText(hint, x, cy + Theme.dp(getContext(), 12f) - (sp.descent() + sp.ascent()) / 2f, sp);

        stroke.setStyle(Paint.Style.STROKE);
        stroke.setColor(th.faint);
        stroke.setStrokeWidth(Theme.dp(getContext(), 1.6f));
        float cx = getWidth() - pad - Theme.dp(getContext(), 6f);
        Path path = new Path();
        path.moveTo(cx - Theme.dp(getContext(), 4f), cy - Theme.dp(getContext(), 5f));
        path.lineTo(cx, cy);
        path.lineTo(cx - Theme.dp(getContext(), 4f), cy + Theme.dp(getContext(), 5f));
        c.drawPath(path, stroke);
        stroke.setStrokeWidth(Theme.dp(getContext(), 1f));
    }
}
