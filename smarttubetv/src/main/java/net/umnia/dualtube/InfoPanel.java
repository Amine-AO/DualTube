package net.umnia.dualtube;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.liskovsoft.mediaserviceinterfaces.data.CommentGroup;
import com.liskovsoft.mediaserviceinterfaces.data.CommentItem;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.VideoPlayerGlue;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import java.text.NumberFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.disposables.Disposable;

/**
 * The official app's description and channel panels, beside the shrunken video. These have
 * layouts SmartTube's list dialogs can't make, so they are a window of their own.
 */
final class InfoPanel extends Dialog {
    private static final int LIGHT = Color.parseColor("#F1F1F1");
    private static final int GREY = Color.parseColor("#AAAAAA");
    private static final int LEFT_DP = 627;
    private static final int WIDTH_DP = 306;
    private static final int PADDING_DP = 12;
    private static final String TAG = "InfoPanel";
    private static final Pattern DAY_MONTH = Pattern.compile("\\d{1,2}\\.?\\s+\\p{L}{3,}\\.?");
    private static final Pattern MONTH_DAY = Pattern.compile("\\p{L}{3,}\\.?\\s+\\d{1,2}");
    private static final Pattern YEAR = Pattern.compile("(19|20)\\d\\d");

    private final Activity mPlaying;
    private final PlaybackView mPlayer;
    private final VideoPlayerGlue mGlue;
    private final Runnable mSubscribe;
    private final Video mVideo;
    private final MediaItemMetadata mMetadata;
    private final FrameLayout mPage;
    private Disposable mFirstComment;
    private View mMain;
    private View mReturnFocus;

    private InfoPanel(Activity playing, PlaybackView player, VideoPlayerGlue glue, Runnable subscribe,
                      Video video, MediaItemMetadata metadata) {
        super(playing, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen);
        mPlaying = playing;
        mPlayer = player;
        mGlue = glue;
        mSubscribe = subscribe;
        mVideo = video;
        mMetadata = metadata;

        FrameLayout root = new FrameLayout(getContext());
        mPage = new FrameLayout(getContext());
        FrameLayout.LayoutParams column = new FrameLayout.LayoutParams(dp(WIDTH_DP), ViewGroup.LayoutParams.MATCH_PARENT);
        column.leftMargin = dp(LEFT_DP);
        root.addView(mPage, column);
        setContentView(root);
        DialogFrame.behind(root, playing, player);
    }

    /** False when there is nothing to show yet. */
    static boolean description(Context context, VideoPlayerGlue glue, Runnable subscribe) {
        InfoPanel panel = create(context, glue, subscribe);
        if (panel == null) {
            return false;
        }
        panel.mMain = panel.descriptionPage();
        panel.open();
        return true;
    }

    static boolean channel(Context context, VideoPlayerGlue glue, Runnable subscribe) {
        InfoPanel panel = create(context, glue, subscribe);
        if (panel == null) {
            return false;
        }
        panel.mMain = panel.channelPage();
        panel.open();
        return true;
    }

    private static InfoPanel create(Context context, VideoPlayerGlue glue, Runnable subscribe) {
        PlaybackView player = PlaybackPresenter.instance(context).getView();
        Activity playing = player instanceof Fragment ? ((Fragment) player).getActivity() : null;
        if (playing == null || playing.isFinishing()) {
            return null;
        }

        Video video = player.getVideo();
        MediaItemMetadata metadata = data(context).get(video);
        return metadata == null ? null : new InfoPanel(playing, player, glue, subscribe, video, metadata);
    }

    private static PanelData data(Context context) {
        return PlaybackPresenter.instance(context).getController(PanelData.class);
    }

    private void open() {
        data(mPlaying).watch(this::dismiss);
        show();
        showPage(mMain);
    }

    private void showPage(View page) {
        mPage.removeAllViews();
        mPage.addView(page);
        page.post(() -> {
            if (page.findFocus() == null) {
                page.requestFocus(View.FOCUS_DOWN);
            }
        });
    }

    @Override
    public void onBackPressed() {
        if (mPage.getChildAt(0) != mMain) {
            showPage(mMain);
            if (mReturnFocus != null) {
                mReturnFocus.requestFocus();
            }
        } else {
            dismiss();
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (KeyEvent.isMediaSessionKey(keyCode)) {
            return mPlaying.dispatchKeyEvent(event); // play and pause still work
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onStop() {
        if (mFirstComment != null) {
            mFirstComment.dispose();
        }
        super.onStop();
    }

    // Description

    private View descriptionPage() {
        LinearLayout column = column();

        TextView title = text(18, LIGHT, true);
        title.setText(mVideo.getTitleFull());
        title.setMaxLines(3);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setLineSpacing(dp(3), 1);
        column.addView(title, margins(PADDING_DP, 18, PADDING_DP, 0));
        column.addView(numbers(), margins(0, 21, 0, 18));

        LinearLayout channel = card(LinearLayout.HORIZONTAL);
        channel.setGravity(Gravity.CENTER_VERTICAL);
        channel.addView(avatar(mMetadata.getAuthorImageUrl()), new LinearLayout.LayoutParams(dp(27), dp(27)));
        TextView name = rowText(12, true, false);
        name.setText(mMetadata.getAuthor());
        name.setSingleLine();
        name.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams stretch = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        stretch.leftMargin = dp(PADDING_DP - 3);
        channel.addView(name, stretch);
        channel.addView(icon(R.drawable.dualtube_panel_chevron, 17));
        channel.setOnClickListener(v -> {
            mReturnFocus = v;
            showPage(channelPage());
        });
        column.addView(channel);

        String description = mMetadata.getDescription() != null ? mMetadata.getDescription() : mVideo.description;
        if (!TextUtils.isEmpty(description)) {
            LinearLayout card = card(LinearLayout.VERTICAL);
            card.addView(heading(R.string.dualtube_player_description));
            TextView preview = rowText(12, false, false);
            preview.setText(description);
            preview.setMaxLines(3);
            preview.setLineSpacing(dp(2.5f), 1);
            preview.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(preview, margins(0, 6, 0, 0));
            card.setOnClickListener(v -> {
                mReturnFocus = v;
                showPage(textPage(description));
            });
            column.addView(card);
        }

        if (mMetadata.getCommentsKey() != null && mMetadata.getLiveChatKey() == null) {
            column.addView(commentsCard());
        }

        return scrolling(column);
    }

    /** Likes, views and date, each a number over a word. */
    private View numbers() {
        LinearLayout row = new LinearLayout(getContext());

        String likes = firstWord(mMetadata.getLikeCount());
        if (likes != null) {
            row.addView(number(likes, getContext().getString(R.string.dualtube_panel_likes)), third());
        }

        String views = firstWord(mMetadata.getViewCount());
        if (views != null) {
            if (views.matches("\\d{1,18}")) {
                views = NumberFormat.getIntegerInstance().format(Long.parseLong(views));
            }
            row.addView(number(views, getContext().getString(R.string.dualtube_panel_views)), third());
        }

        String date = mMetadata.getPublishedDate();
        if (!TextUtils.isEmpty(date)) {
            Matcher year = YEAR.matcher(date);
            if (year.find()) {
                String rest = (date.substring(0, year.start()) + date.substring(year.end()))
                        .replaceAll("[\\s,./-]+$|^[\\s,./-]+", "");
                row.addView(number(dayAndMonth(rest), year.group()), third());
            } else {
                row.addView(number(date, ""), third()); // "3 days ago"
            }
        }

        return row;
    }

    /** Leaves out words such as "Published on" or "Premiered". */
    private static String dayAndMonth(String date) {
        for (Pattern pattern : new Pattern[] {DAY_MONTH, MONTH_DAY}) {
            Matcher found = pattern.matcher(date);
            if (found.find()) {
                return found.group();
            }
        }
        return date;
    }

    private static String firstWord(String text) {
        return TextUtils.isEmpty(text) ? null : text.trim().split("[ \\u00a0](?=\\p{L}{3,})")[0];
    }

    private View number(String value, String word) {
        LinearLayout column = column();
        TextView top = text(15, LIGHT, true);
        top.setText(value);
        top.setSingleLine();
        top.setGravity(Gravity.CENTER);
        column.addView(top);
        TextView bottom = text(10.5f, GREY, false);
        bottom.setText(word);
        bottom.setGravity(Gravity.CENTER);
        column.addView(bottom);
        return column;
    }

    /** The heading, then the first comment once it arrives. */
    private View commentsCard() {
        LinearLayout card = card(LinearLayout.VERTICAL);
        card.addView(heading(R.string.dualtube_panel_comments));

        LinearLayout first = new LinearLayout(getContext());
        first.setGravity(Gravity.CENTER_VERTICAL);
        first.setDuplicateParentStateEnabled(true);
        first.setVisibility(View.GONE);
        card.addView(first, margins(0, 6, 0, 0));

        mFirstComment = YouTubeServiceManager.instance().getCommentsService()
                .getCommentsObserve(mMetadata.getCommentsKey())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(group -> showFirst(first, group),
                        error -> Log.e(TAG, "first comment: " + error));

        card.setOnClickListener(v -> {
            dismiss();
            mGlue.onActionClicked(mGlue.getAction(R.id.action_chat));
        });
        return card;
    }

    private void showFirst(LinearLayout first, CommentGroup group) {
        if (group == null || group.getComments() == null || group.getComments().isEmpty()) {
            return;
        }
        CommentItem comment = null;
        for (CommentItem item : group.getComments()) {
            if (item.getMessage() != null && !item.getMessage().trim().isEmpty()) {
                comment = item;
                break;
            }
        }
        if (comment == null) {
            return;
        }

        first.addView(avatar(comment.getAuthorPhoto()), new LinearLayout.LayoutParams(dp(27), dp(27)));
        TextView text = rowText(12, false, false);
        android.text.SpannableStringBuilder line = new android.text.SpannableStringBuilder();
        line.append(String.valueOf(comment.getAuthorName()));
        line.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, line.length(), 0);
        line.append(" • ").append(comment.getMessage().replace('\n', ' '));
        text.setText(line);
        text.setMaxLines(2);
        text.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams stretch = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        stretch.leftMargin = dp(PADDING_DP - 3);
        first.addView(text, stretch);
        first.setVisibility(View.VISIBLE);
    }

    /** The whole description; up and down scroll it. */
    private View textPage(String description) {
        LinearLayout column = column();
        TextView title = text(18, LIGHT, true);
        title.setText(R.string.dualtube_player_description);
        title.setGravity(Gravity.CENTER_VERTICAL);
        column.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60)));

        ScrollView scroll = new ScrollView(getContext());
        scroll.setFocusable(true);
        scroll.setVerticalScrollBarEnabled(false);
        TextView text = text(12, LIGHT, false);
        text.setText(description);
        text.setPadding(dp(PADDING_DP), 0, dp(PADDING_DP), dp(PADDING_DP));
        scroll.addView(text);
        column.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        scroll.post(scroll::requestFocus);
        return column;
    }

    // Channel

    private View channelPage() {
        LinearLayout column = column();
        column.setGravity(Gravity.CENTER_HORIZONTAL);

        LinearLayout.LayoutParams picture = new LinearLayout.LayoutParams(dp(171), dp(171));
        picture.topMargin = dp(18);
        column.addView(avatar(mMetadata.getAuthorImageUrl()), picture);

        TextView name = text(18, LIGHT, true);
        name.setText(mMetadata.getAuthor());
        name.setGravity(Gravity.CENTER);
        column.addView(name, margins(0, 12, 0, 0));

        TextView subscribers = text(15, GREY, false);
        subscribers.setText(mMetadata.getSubscriberCount());
        subscribers.setGravity(Gravity.CENTER);
        column.addView(subscribers, margins(0, 6, 0, 18));

        if (mGlue.getAction(R.id.action_subscribe) != null) {
            boolean subscribed = mGlue.getButtonState(R.id.action_subscribe) == 1;
            LinearLayout row = button(subscribed ? R.string.dualtube_panel_subscribed : R.string.dualtube_player_subscribe,
                    subscribed ? R.drawable.dualtube_player_bell : 0);
            row.setOnClickListener(v -> {
                dismiss();
                mSubscribe.run();
            });
            column.addView(row);
        }

        LinearLayout go = button(R.string.dualtube_panel_go_to_channel, 0);
        go.setOnClickListener(v -> {
            dismiss();
            mGlue.onActionClicked(mGlue.getAction(R.id.action_channel));
        });
        column.addView(go);

        return scrolling(column);
    }

    private LinearLayout button(int titleRes, int iconRes) {
        LinearLayout row = card(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(48));
        TextView title = rowText(15, true, false);
        title.setText(titleRes);
        row.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (iconRes != 0) {
            row.addView(icon(iconRes, 18));
        }
        return row;
    }

    // Parts

    private ScrollView scrolling(View content) {
        ScrollView scroll = new ScrollView(getContext());
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFocusable(false); // or it takes the selection itself, and no row shows it
        scroll.addView(content);
        return scroll;
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(getContext());
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private LinearLayout card(int orientation) {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(orientation);
        card.setBackgroundResource(R.drawable.dualtube_panel_row);
        card.setFocusable(true);
        card.setClickable(true);
        card.setPadding(dp(PADDING_DP), dp(PADDING_DP), dp(PADDING_DP), dp(PADDING_DP));
        card.setLayoutParams(margins(0, 0, 0, 6));
        return card;
    }

    private TextView heading(int titleRes) {
        TextView heading = rowText(12, true, false);
        heading.setText(titleRes);
        return heading;
    }

    /** Text inside a card, which turns dark when the card is selected. */
    private TextView rowText(float sp, boolean bold, boolean grey) {
        TextView text = text(sp, LIGHT, bold);
        text.setTextColor(ContextCompat.getColorStateList(getContext(),
                grey ? R.color.dualtube_panel_subtext : R.color.dualtube_panel_text));
        text.setDuplicateParentStateEnabled(true);
        return text;
    }

    private TextView text(float sp, int color, boolean bold) {
        TextView text = new TextView(getContext());
        text.setTextSize(sp);
        text.setTextColor(color);
        if (bold) {
            text.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return text;
    }

    private ImageView icon(int resId, int sizeDp) {
        ImageView icon = new ImageView(getContext());
        icon.setImageResource(resId);
        icon.setImageTintList(ContextCompat.getColorStateList(getContext(), R.color.dualtube_panel_text));
        icon.setDuplicateParentStateEnabled(true);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return icon;
    }

    private ImageView avatar(String url) {
        ImageView avatar = new ImageView(getContext());
        Glide.with(mPlaying).load(url).circleCrop().into(avatar);
        return avatar;
    }

    private LinearLayout.LayoutParams third() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
    }

    private LinearLayout.LayoutParams margins(int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return params;
    }

    private int dp(float dp) {
        return Math.round(dp * getContext().getResources().getDisplayMetrics().density);
    }
}
