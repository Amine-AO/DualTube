package net.umnia.dualtube;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

/** The white frame just outside the selected card's thumbnail. */
final class OutlineDrawable extends Drawable {
    private final View mThumbnail;
    private final int mThickness;
    private final int mRadius;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mFrame = new RectF();

    OutlineDrawable(View thumbnail, int thickness, int radius) {
        mThumbnail = thumbnail;
        mThickness = thickness;
        mRadius = radius;
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeWidth(thickness);
        mPaint.setColor(Color.parseColor("#F1F1F1"));
    }

    @Override
    public void draw(Canvas canvas) {
        // Read each time: the card changes size when its row becomes the current one.
        float half = mThickness / 2f;
        mFrame.set(mThumbnail.getLeft() - half, mThumbnail.getTop() - half,
                mThumbnail.getRight() + half, mThumbnail.getBottom() + half);
        canvas.drawRoundRect(mFrame, mRadius + half, mRadius + half, mPaint);
    }

    @Override
    public void setAlpha(int alpha) {
        mPaint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        mPaint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
