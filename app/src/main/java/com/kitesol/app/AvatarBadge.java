package com.kitesol.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Path;
import android.graphics.RectF;

/** Small round portrait stand-in: gradient disc plus the first character of the name. */
public final class AvatarBadge extends android.view.View {
    private final Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Theme th;
    private final String initial;
    private Bitmap face;

    public AvatarBadge(Context c, String name) {
        this(c, name, null);
    }

    public AvatarBadge(Context c, String name, String avatarPath) {
        super(c);
        th = Theme.of(c);
        initial = name == null || name.isEmpty() ? "Ta" : name.substring(0, 1);
        if (avatarPath != null && !avatarPath.isEmpty()) {
            try {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inSampleSize = 4;
                face = BitmapFactory.decodeFile(avatarPath, o);
            } catch (Exception ignored) {}
        }
        tp.setColor(0xFFFFFFFF);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(U.MED);
        tp.setTextSize(Theme.sp(c, 13f));
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension((int) Theme.dp(getContext(), 30f), (int) Theme.dp(getContext(), 30f));
    }

    @Override
    protected void onDraw(Canvas c) {
        float r = Math.min(getWidth(), getHeight()) / 2f;
        disc.setShader(new LinearGradient(0, 0, getWidth(), getHeight(),
                0xFF7FA8FF, 0xFF3F5FCC, Shader.TileMode.CLAMP));
        if (face != null) {
            c.save();
            Path clip = new Path();
            clip.addCircle(r, r, r * 0.92f, Path.Direction.CW);
            c.clipPath(clip);
            int side = Math.min(face.getWidth(), face.getHeight());
            android.graphics.Rect src = new android.graphics.Rect(
                    (face.getWidth() - side) / 2, (face.getHeight() - side) / 2,
                    (face.getWidth() + side) / 2, (face.getHeight() + side) / 2);
            c.drawBitmap(face, src, new RectF(0, 0, getWidth(), getHeight()), null);
            c.restore();
            return;
        }
        c.drawCircle(r, r, r * 0.92f, disc);
        halo.setShader(new RadialGradient(r, r * 0.4f, r, 0x33FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(r, r, r, halo);
        c.drawText(initial, r, r - (tp.descent() + tp.ascent()) / 2f, tp);
    }
}
