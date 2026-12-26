package com.kitesol.app;

import android.graphics.Paint;
import android.text.TextPaint;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, application = App.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MetricsTest {
    @Test
    public void print() {
        var dm = RuntimeEnvironment.getApplication().getResources().getDisplayMetrics();
        System.out.println("METRICS w=" + dm.widthPixels + " h=" + dm.heightPixels + " density=" + dm.density);
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextSize(15 * dm.scaledDensity);
        System.out.println("textSize=" + tp.getTextSize());
        System.out.println("measure=" + tp.measureText("（他从柜台底下抽出一本，封面磨得发白）这本。看完别怪我。"));
        System.out.println("breakText 700=" + tp.breakText("（他从柜台底下抽出一本，封面磨得发白）这本。看完别怪我。", true, 700f, null));

        BubbleView b = new BubbleView(RuntimeEnvironment.getApplication(), false, 799);
        b.setText("（他从柜台底下抽出一本，封面磨得发白）这本。看完别怪我。");
        b.measure(android.view.View.MeasureSpec.makeMeasureSpec(799, android.view.View.MeasureSpec.AT_MOST),
                android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED));
        System.out.println("bubble=" + b.getMeasuredWidth() + "x" + b.getMeasuredHeight());
    }
}
