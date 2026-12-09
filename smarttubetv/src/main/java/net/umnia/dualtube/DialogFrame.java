package net.umnia.dualtube;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.view.ViewGroup;

import androidx.fragment.app.Fragment;

import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;

/**
 * Behind a side panel opened from the player: the video moves into a rounded box on the left,
 * on the official app's dark background.
 *
 * The panel is a screen of its own on top of the player, so this draws the background there
 * with a hole in it, and shrinks the player's whole content (picture and subtitles) to fit.
 */
public class DialogFrame extends View {
    private static final float LEFT_DP = 27;
    private static final float WIDTH_DP = 573;
    private static final float RADIUS_DP = 18;
    private static final int ANIMATION_MS = 150;

    /** The frame the video is currently shrunk for; an older one must not undo it. */
    private static DialogFrame sCurrent;

    private final View mVideo;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mSurround = new Path();

    private DialogFrame(Context context, View video) {
        super(context);
        mVideo = video;
        mPaint.setColor(Color.parseColor("#0F0F0F"));
    }

    /** Called whenever a dialog shows its content. */
    public static void show(Activity dialog, boolean seeThrough) {
        ViewGroup content = dialog.findViewById(android.R.id.content);
        if (seeThrough || content == null || content.getChildAt(0) instanceof DialogFrame) {
            return;
        }

        PlaybackView player = PlaybackPresenter.instance(dialog).getView();
        Activity playing = player instanceof Fragment ? ((Fragment) player).getActivity() : null;
        // Only if the player is what the dialog covers.
        if (playing == null || playing.isFinishing()
                || playing.getWindow().getDecorView().getWindowVisibility() != VISIBLE) {
            return;
        }

        behind(content, playing, player);
    }

    /** Shrinks the video of [playing] and draws the surroundings behind what [content] holds. */
    static void behind(ViewGroup content, Activity playing, PlaybackView player) {
        View video = playing.findViewById(android.R.id.content);
        if (video == null) {
            return;
        }

        player.showControls(false);
        content.addView(new DialogFrame(content.getContext(), video), 0, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        float density = getResources().getDisplayMetrics().density;
        float left = LEFT_DP * density;
        float boxWidth = WIDTH_DP * density;
        float scale = boxWidth / width;
        float boxHeight = height * scale;
        float top = (height - boxHeight) / 2;

        mSurround.reset();
        mSurround.setFillType(Path.FillType.EVEN_ODD);
        mSurround.addRect(0, 0, width, height, Path.Direction.CW);
        mSurround.addRoundRect(left, top, left + boxWidth, top + boxHeight,
                RADIUS_DP * density, RADIUS_DP * density, Path.Direction.CW);

        sCurrent = this;
        mVideo.setPivotX(0);
        mVideo.setPivotY(0);
        mVideo.animate().scaleX(scale).scaleY(scale).translationX(left).translationY(top)
                .setDuration(ANIMATION_MS);
        setAlpha(0);
        animate().alpha(1).setDuration(ANIMATION_MS);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawPath(mSurround, mPaint);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (sCurrent == this) {
            sCurrent = null;
            mVideo.animate().cancel();
            mVideo.setScaleX(1);
            mVideo.setScaleY(1);
            mVideo.setTranslationX(0);
            mVideo.setTranslationY(0);
        }
        super.onDetachedFromWindow();
    }
}
