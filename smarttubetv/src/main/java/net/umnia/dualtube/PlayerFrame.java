package net.umnia.dualtube;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * Sits unseen in the player controls and does what their layout can't: the title at the top
 * of the screen, and the seek preview with its time following the knob.
 */
public class PlayerFrame extends View {
    private static final int SIDE_DP = 48;
    private static final int TITLE_TOP_DP = 48;
    private static final int TITLE_WIDTH_DP = 560;
    private static final int HIDE_MS = 120;

    private final ViewTreeObserver.OnPreDrawListener mFollow = () -> {
        follow();
        return true;
    };
    private LinearLayout mTitle;
    private TextView mName;
    private TextView mDetails;
    private boolean mHiding;
    private boolean mBrowsing;

    public PlayerFrame(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        addTitle();
        getViewTreeObserver().addOnPreDrawListener(mFollow);
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnPreDrawListener(mFollow);
        if (mTitle != null && mTitle.getParent() instanceof ViewGroup) {
            ((ViewGroup) mTitle.getParent()).removeView(mTitle);
        }
        mTitle = null;
        super.onDetachedFromWindow();
    }

    private void addTitle() {
        Activity activity = activity(getContext());
        if (activity == null) {
            return;
        }

        Context context = getContext();
        mName = text(context, 21, "#F1F1F1");
        mName.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        mName.setMaxLines(2);
        mDetails = text(context, 12, "#F1F1F1");
        mDetails.setSingleLine(true);
        mDetails.setPadding(0, dp(6), 0, 0);

        mTitle = new LinearLayout(context);
        mTitle.setOrientation(LinearLayout.VERTICAL);
        mTitle.addView(mName);
        mTitle.addView(mDetails);
        mTitle.setVisibility(GONE);

        FrameLayout.LayoutParams params =
                new FrameLayout.LayoutParams(dp(TITLE_WIDTH_DP), ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(SIDE_DP), dp(TITLE_TOP_DP), 0, 0);
        activity.addContentView(mTitle, params);
    }

    private void follow() {
        View row = (View) getParent();
        View preview = row.findViewById(R.id.thumbs_row_wrapper);
        boolean seeking = preview != null && preview.getVisibility() == VISIBLE;

        View times = row.findViewById(R.id.time_info);
        if (times != null) {
            times.setVisibility(seeking ? INVISIBLE : VISIBLE); // the preview has its own
        }
        View buttons = row.findViewById(R.id.dualtube_buttons);
        if (buttons != null) {
            buttons.setVisibility(seeking ? INVISIBLE : VISIBLE);
        }
        if (seeking) {
            followKnob(row, preview);
        }
        showTitle(!seeking);
        hideWhileBrowsing(row);
    }

    /** As in the official app, the controls make way for the suggestion grid. */
    private void hideWhileBrowsing(View row) {
        View controls = row.findViewById(R.id.transport_row);
        PlaybackView player = PlaybackPresenter.instance(getContext()).getView();
        if (controls == null || player == null) {
            return;
        }

        boolean browsing = player.isSuggestionsShown();
        if (browsing != mBrowsing) {
            mBrowsing = browsing;
            controls.animate().alpha(browsing ? 0f : 1f).setDuration(HIDE_MS);
        }
    }

    private void followKnob(View row, View preview) {
        TextView time = preview.findViewById(R.id.dualtube_seek_time);
        TextView current = row.findViewById(R.id.current_time);
        if (!TextUtils.equals(time.getText(), current.getText())) {
            time.setText(current.getText());
        }

        ViewGroup thumbs = preview.findViewById(R.id.thumbs_row);
        int width = 0;
        for (int i = 0; i < thumbs.getChildCount(); i++) {
            View thumb = thumbs.getChildAt(i);
            width = Math.max(width, thumb.getWidth());
            round(thumb);
        }

        com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.misc.SeekBar bar = row.findViewById(R.id.playback_progress);
        if (width == 0 || bar.getMax() == 0) {
            return;
        }
        float knob = dp(SIDE_DP) + bar.getProgress() / (float) bar.getMax() * bar.getWidth();
        float centre = Math.max(dp(SIDE_DP) + width / 2f, Math.min(knob, row.getWidth() - dp(SIDE_DP) - width / 2f));
        preview.setTranslationX(centre - preview.getWidth() / 2f);
    }

    private void showTitle(boolean wanted) {
        if (mTitle == null) {
            return;
        }

        PlaybackView player = PlaybackPresenter.instance(getContext()).getView();
        boolean show = wanted && player != null && player.isControlsShown();

        if (!show) {
            // Started once: restarting it on every frame would keep it from ever moving.
            if (mTitle.getVisibility() == VISIBLE && !mHiding) {
                View title = mTitle;
                mHiding = true;
                title.animate().alpha(0f).setDuration(HIDE_MS).withEndAction(() -> {
                    mHiding = false;
                    title.setVisibility(GONE);
                });
            }
            return;
        }

        Video video = PlaybackPresenter.instance(getContext()).getVideo();
        if (video == null) {
            return;
        }
        set(mName, video.getTitleFull());
        // The card's line says "1 mo ago", as the official app does; the other has the full date.
        set(mDetails, video.getSecondTitle() != null ? video.getSecondTitle() : video.getSecondTitleFull());

        // As in the official app, it appears at once.
        if (mTitle.getVisibility() != VISIBLE || mHiding) {
            mTitle.animate().cancel();
            mHiding = false;
            mTitle.setAlpha(1f);
            mTitle.setVisibility(VISIBLE);
        }
    }

    private static void set(TextView view, CharSequence text) {
        if (!TextUtils.equals(view.getText(), text)) {
            view.setText(text);
        }
    }

    private void round(View thumb) {
        if (thumb.getClipToOutline()) {
            return;
        }
        thumb.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(8));
            }
        });
        thumb.setClipToOutline(true);
    }

    private static TextView text(Context context, int sp, String color) {
        TextView view = new TextView(context);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(Color.parseColor(color));
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setShadowLayer(4, 0, 1, Color.BLACK); // readable over bright pictures
        return view;
    }

    private static Activity activity(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) {
                return (Activity) context;
            }
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }

    private int dp(int value) {
        return TopBar.dp(getContext(), value);
    }
}
