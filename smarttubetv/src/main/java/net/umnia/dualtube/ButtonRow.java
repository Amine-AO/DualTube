package net.umnia.dualtube;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.leanback.widget.Action;
import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.PlaybackControlsRow;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.PlaybackFragment;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.VideoPlayerGlue;

import java.util.ArrayList;
import java.util.List;

/**
 * The official app's single row of player buttons. Each one runs SmartTube's own action, so
 * SmartTube's button settings still decide which appear; the ones the official app doesn't
 * have are listed behind the gear.
 */
public class ButtonRow extends FrameLayout {
    private static final int LIGHT = Color.parseColor("#F1F1F1");
    private static final int DARK = Color.parseColor("#0F0F0F");
    private static final int RESTING = Color.parseColor("#26FFFFFF");
    private static final int SIZE_DP = 36;
    private static final int PLAY_DP = 48;
    private static final int GAP_DP = 6;
    private static final int CENTER_GAP_DP = 9;
    private static final int PILL_PADDING_DP = 18;
    private static final int CENTER_Y_DP = 24;
    private static final int LABEL_BELOW_DP = 32;

    /** Buttons with their own place in the row; every other enabled one goes behind the gear. */
    private static final int[] IN_ROW = {
            R.id.action_channel, R.id.action_info, R.id.action_subscribe, R.id.action_thumbs_up,
            R.id.action_thumbs_down, R.id.action_chat, R.id.action_playlist_add, R.id.lb_control_closed_captioning};

    private final ViewTreeObserver.OnPreDrawListener mRefresh = () -> {
        refresh();
        return true;
    };
    private final ObjectAdapter.DataObserver mObserver = new ObjectAdapter.DataObserver() {
        @Override
        public void onChanged() {
            refresh();
        }

        @Override
        public void onItemRangeChanged(int positionStart, int itemCount) {
            refresh();
        }
    };
    private final List<ObjectAdapter> mObserved = new ArrayList<>();

    private final Button mChannel;
    private final Button mDescription;
    private final Button mSubscribe;
    private final Button mPrevious;
    private final Button mPlay;
    private final Button mNext;
    private final Button mLike;
    private final Button mDislike;
    private final Button mComments;
    private final Button mSave;
    private final Button mCaptions;
    private final Button mSettings;
    private final LinearLayout mRatings;
    private final TextView mLabel;
    private Drawable mChannelIcon;

    public ButtonRow(Context context, AttributeSet attrs) {
        super(context, attrs);
        setClipChildren(false);
        setClipToPadding(false);

        mChannel = new Button(context, SIZE_DP, true);
        mDescription = new Button(context, SIZE_DP, true);
        mSubscribe = new Button(context, SIZE_DP, true);
        mPrevious = new Button(context, SIZE_DP, true);
        mPlay = new Button(context, PLAY_DP, true);
        mNext = new Button(context, SIZE_DP, true);
        mLike = new Button(context, SIZE_DP, false);
        mDislike = new Button(context, SIZE_DP, false);
        mComments = new Button(context, SIZE_DP, false);
        mSave = new Button(context, SIZE_DP, false);
        mCaptions = new Button(context, SIZE_DP, false);
        mSettings = new Button(context, SIZE_DP, false);

        LinearLayout left = group(Gravity.START);
        add(left, mChannel, 0);
        add(left, mDescription, GAP_DP);
        add(left, mSubscribe, GAP_DP);

        LinearLayout center = group(Gravity.CENTER_HORIZONTAL);
        add(center, mPrevious, 0);
        add(center, mPlay, CENTER_GAP_DP);
        add(center, mNext, CENTER_GAP_DP);

        LinearLayout right = group(Gravity.END);
        mRatings = pill(mLike, mDislike, mComments, mSave);
        right.addView(mRatings);
        LinearLayout.LayoutParams apart = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        apart.leftMargin = dp(GAP_DP);
        right.addView(pill(mCaptions, mSettings), apart);

        mLabel = text(context, LIGHT);
        mLabel.setVisibility(GONE);
        addView(mLabel, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

        mDescription.setText(context.getString(R.string.dualtube_player_description));
        mPrevious.setIcon(R.drawable.dualtube_player_previous);
        mNext.setIcon(R.drawable.dualtube_player_next);
        mSettings.setIcon(R.drawable.dualtube_nav_settings);

        bind(mChannel, R.id.action_channel);
        bind(mDescription, R.id.action_info);
        // These two open the official app's panels; holding does what SmartTube's button does.
        mChannel.setOnClickListener(v -> openPanel(R.id.action_channel));
        mDescription.setOnClickListener(v -> openPanel(R.id.action_info));
        bind(mLike, R.id.action_thumbs_up);
        bind(mDislike, R.id.action_thumbs_down);
        bind(mComments, R.id.action_chat);
        bind(mSave, R.id.action_playlist_add);
        bind(mCaptions, R.id.lb_control_closed_captioning);
        // A press switches the subtitles on and off; holding still opens the captions menu.
        mCaptions.setOnLongClickListener(v -> {
            VideoPlayerGlue glue = glue();
            if (glue != null) {
                CaptionsPanel.show(getContext(), glue);
            }
            return true;
        });
        mCaptions.setOnClickListener(v -> {
            VideoPlayerGlue glue = glue();
            if (dualLines().toggleCaptions()) {
                refresh();
            } else if (glue != null) {
                glue.onActionClicked(glue.getAction(R.id.lb_control_closed_captioning));
            }
        });
        mSubscribe.setOnClickListener(v -> subscribe());
        mPrevious.setOnClickListener(v -> {
            VideoPlayerGlue glue = glue();
            if (glue != null) glue.previous();
        });
        mPlay.setOnClickListener(v -> {
            VideoPlayerGlue glue = glue();
            if (glue != null) glue.togglePlayback();
        });
        mNext.setOnClickListener(v -> {
            VideoPlayerGlue glue = glue();
            if (glue != null) glue.next();
        });
        mSettings.setOnClickListener(v -> showSettings());
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnPreDrawListener(mRefresh);

        VideoPlayerGlue glue = glue();
        if (glue != null && glue.getControlsRow() != null) {
            observe(glue.getControlsRow().getPrimaryActionsAdapter());
            observe(glue.getControlsRow().getSecondaryActionsAdapter());
        }
        refresh();
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnPreDrawListener(mRefresh);
        for (ObjectAdapter adapter : mObserved) {
            adapter.unregisterObserver(mObserver);
        }
        mObserved.clear();
        super.onDetachedFromWindow();
    }

    /**
     * Coming down from the progress bar lands on play/pause, as in the official app.
     * SmartTube's controls hand the focus to the row as a whole, which would pick the first button.
     */
    @Override
    protected boolean onRequestFocusInDescendants(int direction, android.graphics.Rect previouslyFocused) {
        return mPlay.requestFocus() || super.onRequestFocusInDescendants(direction, previouslyFocused);
    }

    private void observe(ObjectAdapter adapter) {
        if (adapter != null) {
            adapter.registerObserver(mObserver);
            mObserved.add(adapter);
        }
    }

    /** Brings the buttons in line with SmartTube's actions. Only changes do anything. */
    private void refresh() {
        VideoPlayerGlue glue = glue();
        if (glue == null || glue.getControlsRow() == null) {
            return;
        }

        show(mChannel, isEnabled(glue, R.id.action_channel));
        show(mDescription, isEnabled(glue, R.id.action_info));
        show(mSubscribe, isEnabled(glue, R.id.action_subscribe));
        show(mLike, isEnabled(glue, R.id.action_thumbs_up));
        show(mDislike, isEnabled(glue, R.id.action_thumbs_down));
        show(mComments, isEnabled(glue, R.id.action_chat));
        show(mSave, isEnabled(glue, R.id.action_playlist_add));
        show(mCaptions, isEnabled(glue, R.id.lb_control_closed_captioning));
        show(mRatings, mLike.getVisibility() == VISIBLE || mDislike.getVisibility() == VISIBLE
                || mComments.getVisibility() == VISIBLE || mSave.getVisibility() == VISIBLE);

        mPlay.setIcon(glue.isPlaying() ? R.drawable.dualtube_player_pause : R.drawable.dualtube_player_play);
        mLike.setIcon(isOn(glue, R.id.action_thumbs_up) ? R.drawable.dualtube_player_like_on : R.drawable.dualtube_player_like);
        mDislike.setIcon(isOn(glue, R.id.action_thumbs_down)
                ? R.drawable.dualtube_player_dislike_on : R.drawable.dualtube_player_dislike);
        mComments.setIcon(R.drawable.dualtube_player_comments);
        mSave.setIcon(isOn(glue, R.id.action_playlist_add) ? R.drawable.dualtube_player_save_on : R.drawable.dualtube_nav_library);
        Boolean lines = dualLines().captionsState();
        mCaptions.setIcon((lines != null ? lines : isOn(glue, R.id.lb_control_closed_captioning))
                ? R.drawable.dualtube_player_captions_on : R.drawable.dualtube_player_captions);

        if (isOn(glue, R.id.action_subscribe)) {
            mSubscribe.setIcon(R.drawable.dualtube_player_bell);
        } else {
            mSubscribe.setText(getContext().getString(R.string.dualtube_player_subscribe));
        }

        Action channel = glue.getAction(R.id.action_channel);
        if (channel != null && channel.getIcon() != mChannelIcon) {
            mChannelIcon = channel.getIcon();
            mChannel.setPicture(mChannelIcon);
        }
    }

    private void openPanel(int actionId) {
        VideoPlayerGlue glue = glue();
        if (glue == null) {
            return;
        }

        boolean shown = actionId == R.id.action_info
                ? InfoPanel.description(getContext(), glue, this::subscribe)
                : InfoPanel.channel(getContext(), glue, this::subscribe);
        if (!shown) {
            glue.onActionClicked(glue.getAction(actionId)); // says why, or does its own thing
        }
    }

    private void bind(Button button, int actionId) {
        button.setOnClickListener(v -> {
            VideoPlayerGlue glue = glue();
            if (glue != null) glue.onActionClicked(glue.getAction(actionId));
        });
        button.setOnLongClickListener(v -> {
            VideoPlayerGlue glue = glue();
            return glue != null && glue.onActionLongClicked(glue.getAction(actionId));
        });
    }

    /** A press on the bell must not unsubscribe straight away, so it asks. */
    private void subscribe() {
        VideoPlayerGlue glue = glue();
        if (glue == null) {
            return;
        }

        Action action = glue.getAction(R.id.action_subscribe);
        if (!isOn(glue, R.id.action_subscribe)) {
            glue.onActionClicked(action);
            return;
        }

        AppDialogPresenter dialog = AppDialogPresenter.instance(getContext());
        dialog.appendSingleButton(UiOptionItem.from(getContext().getString(R.string.dualtube_player_notifications),
                option -> glue.onActionLongClicked(action)));
        dialog.appendSingleButton(UiOptionItem.from(getContext().getString(R.string.dualtube_player_unsubscribe), option -> {
            dialog.closeDialog();
            glue.onActionClicked(action);
        }));
        dialog.showDialog(getContext().getString(R.string.dualtube_player_subscribe));
    }

    /** SmartTube's other buttons, as a list. New ones from upstream show up here by themselves. */
    private void showSettings() {
        VideoPlayerGlue glue = glue();
        if (glue == null || glue.getControlsRow() == null) {
            return;
        }

        List<Action> others = new ArrayList<>();
        collectOthers(others, glue.getControlsRow().getPrimaryActionsAdapter());
        collectOthers(others, glue.getControlsRow().getSecondaryActionsAdapter());

        SettingsPanel.show(getContext(), glue, others);
    }

    private static void collectOthers(List<Action> others, ObjectAdapter adapter) {
        if (!(adapter instanceof ArrayObjectAdapter)) {
            return;
        }

        for (int i = 0; i < adapter.size(); i++) {
            Action action = (Action) adapter.get(i);
            boolean transport = action instanceof PlaybackControlsRow.PlayPauseAction
                    || action instanceof PlaybackControlsRow.SkipPreviousAction
                    || action instanceof PlaybackControlsRow.SkipNextAction;
            if (!transport && !inRow((int) action.getId())) {
                others.add(action);
            }
        }
    }

    private static boolean inRow(int actionId) {
        for (int id : IN_ROW) {
            if (id == actionId) {
                return true;
            }
        }
        return false;
    }

    private static boolean isEnabled(VideoPlayerGlue glue, int actionId) {
        Action action = glue.getAction(actionId);
        return action != null
                && (indexOf(glue.getControlsRow().getPrimaryActionsAdapter(), action) >= 0
                || indexOf(glue.getControlsRow().getSecondaryActionsAdapter(), action) >= 0);
    }

    private static int indexOf(ObjectAdapter adapter, Action action) {
        return adapter instanceof ArrayObjectAdapter ? ((ArrayObjectAdapter) adapter).indexOf(action) : -1;
    }

    private static boolean isOn(VideoPlayerGlue glue, int actionId) {
        return glue.getAction(actionId) != null && glue.getButtonState(actionId) == 1;
    }

    private DualSubController dualLines() {
        return PlaybackPresenter.instance(getContext()).getController(DualSubController.class);
    }

    private VideoPlayerGlue glue() {
        PlaybackView player = PlaybackPresenter.instance(getContext()).getView();
        return player instanceof PlaybackFragment ? ((PlaybackFragment) player).getPlayerGlue() : null;
    }

    /** The name under the selected button; the two worded buttons need none. */
    private CharSequence label(Button button) {
        Context context = getContext();
        Video video = PlaybackPresenter.instance(context).getVideo();

        if (button == mChannel) return context.getString(R.string.dualtube_player_channel);
        if (button == mPrevious) return context.getString(R.string.dualtube_player_previous);
        if (button == mNext) return context.getString(R.string.dualtube_player_next);
        if (button == mDislike) return context.getString(R.string.dualtube_player_dislike);
        if (button == mSave) return context.getString(R.string.dualtube_player_save);
        if (button == mCaptions) return context.getString(R.string.dualtube_player_captions);
        if (button == mSettings) return context.getString(R.string.dualtube_player_settings);
        if (button == mLike) {
            return video != null && video.likeCount != null ? video.likeCount : context.getString(R.string.dualtube_player_like);
        }
        if (button == mComments) {
            return context.getString(video != null && video.isLive
                    ? R.string.dualtube_player_chat : R.string.dualtube_player_comments);
        }
        return null;
    }

    private void showLabel(Button button) {
        CharSequence text = label(button);
        if (text == null) {
            mLabel.setVisibility(GONE);
            return;
        }

        mLabel.setText(text);
        mLabel.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
        android.graphics.Rect place = new android.graphics.Rect();
        button.getDrawingRect(place);
        offsetDescendantRectToMyCoords(button, place);
        mLabel.setTranslationX(place.exactCenterX() - mLabel.getMeasuredWidth() / 2f);
        mLabel.setTranslationY(dp(CENTER_Y_DP + LABEL_BELOW_DP) - mLabel.getMeasuredHeight() / 2f);
        mLabel.setVisibility(VISIBLE);
    }

    private LinearLayout group(int side) {
        LinearLayout group = new LinearLayout(getContext());
        group.setOrientation(LinearLayout.HORIZONTAL);
        group.setGravity(Gravity.CENTER_VERTICAL);
        group.setClipChildren(false);
        LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT, dp(PLAY_DP), side | Gravity.TOP);
        params.topMargin = dp(CENTER_Y_DP - PLAY_DP / 2);
        addView(group, params);
        return group;
    }

    private LinearLayout pill(Button... buttons) {
        LinearLayout pill = new LinearLayout(getContext());
        pill.setBackground(TopBar.rounded(getContext(), RESTING, SIZE_DP / 2));
        for (Button button : buttons) {
            add(pill, button, 0);
        }
        return pill;
    }

    private void add(LinearLayout group, Button button, int gapDp) {
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, dp(button.mSizeDp));
        params.leftMargin = dp(gapDp);
        group.addView(button, params);
    }

    private static void show(View view, boolean visible) {
        int visibility = visible ? VISIBLE : GONE;
        if (view.getVisibility() != visibility) {
            view.setVisibility(visibility);
        }
    }

    private static TextView text(Context context, int color) {
        TextView view = new TextView(context);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setTextColor(color);
        view.setSingleLine(true);
        return view;
    }

    private int dp(int value) {
        return TopBar.dp(getContext(), value);
    }

    /** A round button with an icon or picture, or a wider one with a word on it. */
    private final class Button extends FrameLayout {
        private final int mSizeDp;
        private final boolean mHasBackground;
        private final ImageView mIcon;
        private final TextView mText;
        private int mIconRes;

        Button(Context context, int sizeDp, boolean hasBackground) {
            super(context);
            mSizeDp = sizeDp;
            mHasBackground = hasBackground; // buttons inside a pill share the pill's
            setFocusable(true);

            mIcon = new ImageView(context);
            int icon = ButtonRow.this.dp(sizeDp == PLAY_DP ? 24 : 20);
            addView(mIcon, new LayoutParams(icon, icon, Gravity.CENTER));

            mText = ButtonRow.text(context, LIGHT);
            mText.setPadding(ButtonRow.this.dp(PILL_PADDING_DP), 0, ButtonRow.this.dp(PILL_PADDING_DP), 0);
            mText.setVisibility(GONE);
            addView(mText, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));

            paint(false);
        }

        void setIcon(int resId) {
            if (mIconRes == resId && mText.getVisibility() == GONE) {
                return;
            }
            mIconRes = resId;
            mIcon.setImageResource(resId);
            mIcon.setVisibility(VISIBLE);
            mText.setVisibility(GONE);
            setMinimumWidth(ButtonRow.this.dp(mSizeDp));
            paint(isFocused());
        }

        void setText(CharSequence text) {
            if (mText.getVisibility() == VISIBLE) {
                return;
            }
            mText.setText(text);
            mText.setVisibility(VISIBLE);
            mIcon.setVisibility(GONE);
            setMinimumWidth(0);
            paint(isFocused());
        }

        /** The channel's own picture: round, and never tinted. */
        void setPicture(Drawable picture) {
            Drawable.ConstantState state = picture != null ? picture.getConstantState() : null;
            // A copy, because SmartTube's hidden button bar sizes the original for itself.
            mIcon.setImageDrawable(state != null ? state.newDrawable(getResources()) : picture);
            int size = ButtonRow.this.dp(32);
            mIcon.setLayoutParams(new LayoutParams(size, size, Gravity.CENTER));
            mIcon.setTag(Boolean.TRUE);
            mIcon.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setOval(0, 0, view.getWidth(), view.getHeight());
                }
            });
            mIcon.setClipToOutline(true);
            setMinimumWidth(ButtonRow.this.dp(mSizeDp));
        }

        @Override
        protected void onFocusChanged(boolean gainFocus, int direction, android.graphics.Rect previous) {
            super.onFocusChanged(gainFocus, direction, previous);
            paint(gainFocus);
            if (gainFocus) {
                showLabel(this);
            } else {
                mLabel.setVisibility(GONE);
            }
        }

        private void paint(boolean focused) {
            int color = focused ? LIGHT : mHasBackground ? RESTING : Color.TRANSPARENT;
            setBackground(TopBar.rounded(getContext(), color, mSizeDp / 2));
            mText.setTextColor(focused ? DARK : LIGHT);
            if (mIcon.getTag() == null) {
                if (focused) {
                    mIcon.setColorFilter(DARK);
                } else {
                    mIcon.clearColorFilter();
                }
            }
        }
    }
}
