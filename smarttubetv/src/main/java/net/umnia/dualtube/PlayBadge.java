package net.umnia.dualtube;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** A red play button, drawn so it stays sharp. */
final class PlayBadge extends View {
    private static final int RED = Color.parseColor("#FF0033");

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mTriangle = new Path();
    private final RectF mButton = new RectF();

    PlayBadge(Context context) {
        super(context);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float width = getWidth();
        float height = getHeight();

        mButton.set(0, 0, width, height);
        mPaint.setColor(RED);
        canvas.drawRoundRect(mButton, height * 0.28f, height * 0.28f, mPaint);

        mTriangle.rewind();
        mTriangle.moveTo(width * 0.40f, height * 0.28f);
        mTriangle.lineTo(width * 0.66f, height * 0.50f);
        mTriangle.lineTo(width * 0.40f, height * 0.72f);
        mTriangle.close();
        mPaint.setColor(Color.WHITE);
        canvas.drawPath(mTriangle, mPaint);
    }
}
