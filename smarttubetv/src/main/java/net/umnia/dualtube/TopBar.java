package net.umnia.dualtube;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * Turns SmartTube's title bar into the official app's: account picture, microphone,
 * search bar and logo. SmartTube's own views stay in place (hidden), because its code
 * still looks them up.
 */
final class TopBar {
    static final int HEIGHT_DP = 78;
    private static final int ACCOUNT_ORB_DP = 52;
    private static final float ACCOUNT_SCALE = 27f / ACCOUNT_ORB_DP;
    private static final int SURFACE = Color.parseColor("#272727");
    private static final int LIGHT = Color.parseColor("#F1F1F1");
    private static final int DARK = Color.parseColor("#0F0F0F");
    private static final int HINT = Color.parseColor("#CCCCCC");

    private final ImageView mMic;
    private final TextView mPill;
    private final TextView mAccountName;
    private final View mAccount;
    private final View mAccountHolder;
    private final View mAccountLine; // the white bar the menu's lines get when selected
    private boolean mAccountSelected;

    private TopBar(ImageView mic, TextView pill, TextView accountName, View account, View accountHolder, View accountLine) {
        mMic = mic;
        mPill = pill;
        mAccountName = accountName;
        mAccount = account;
        mAccountHolder = accountHolder;
        mAccountLine = accountLine;
    }

    static TopBar install(ViewGroup title) {
        Context context = title.getContext();
        View account = title.findViewById(R.id.account_orb);
        View searchOrb = title.findViewById(R.id.title_orb);
        View clock = title.findViewById(R.id.global_time);

        if (account == null || searchOrb == null || clock == null) {
            return null; // not the title bar we know
        }

        title.setBackgroundColor(DARK); // content scrolls under the bar
        title.setPadding(0, dp(context, 25), 0, 0);
        title.setClipToPadding(false);
        ViewGroup.LayoutParams titleParams = title.getLayoutParams();
        titleParams.height = dp(context, HEIGHT_DP);
        title.setLayoutParams(titleParams);

        LinearLayout row = (LinearLayout) account.getParent();

        // Hidden: the old search button, the clock and SmartTube's logo.
        FrameLayout hidden = new FrameLayout(context);
        hidden.setVisibility(View.GONE);
        title.addView(hidden);
        move(searchOrb, hidden);
        // Android lets a view that was never laid out take focus, even inside a hidden parent.
        searchOrb.setFocusable(false);
        ((ViewGroup) searchOrb).setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        move((View) clock.getParent().getParent(), hidden);

        // The button resets its own size when focus changes, so its holder is what shrinks.
        int accountAt = row.indexOfChild(account);
        FrameLayout holder = new FrameLayout(context);
        holder.setScaleX(ACCOUNT_SCALE);
        holder.setScaleY(ACCOUNT_SCALE);
        holder.setClipChildren(false);
        row.removeView(account);
        holder.addView(account, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams holderParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        holderParams.setMarginStart(dp(context, 13));
        holderParams.gravity = Gravity.CENTER_VERTICAL;
        row.addView(holder, accountAt, holderParams);
        row.setClipChildren(false); // the selected picture grows past its holder
        title.setClipChildren(false);

        ImageView mic = new ImageView(context);
        mic.setId(View.generateViewId());
        mic.setImageResource(androidx.leanback.R.drawable.lb_ic_search_mic);
        mic.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        mic.setPadding(dp(context, 8), dp(context, 8), dp(context, 8), dp(context, 8));
        mic.setOnClickListener(v -> SearchPresenter.instance(context).startVoice());

        TextView pill = new TextView(context);
        pill.setId(View.generateViewId());
        pill.setText(android.R.string.search_go);
        pill.setTextSize(18);
        pill.setTypeface(Typeface.DEFAULT_BOLD);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(context, 16), 0, dp(context, 16), 0);
        pill.setOnClickListener(v -> SearchPresenter.instance(context).startSearch(null));

        int at = accountAt + 1;
        row.addView(mic, at, spaced(context, 36, 13));
        row.addView(pill, at + 1, spaced(context, 315, 9));
        makeFocusable(mic, () -> paintMic(mic));
        makeFocusable(pill, () -> paintPill(pill));

        // SmartTube's title bar moves left and right by these ids.
        account.setNextFocusRightId(mic.getId());
        mic.setNextFocusLeftId(account.getId());
        mic.setNextFocusRightId(pill.getId());
        pill.setNextFocusLeftId(mic.getId());
        pill.setNextFocusRightId(R.id.language_orb);

        TextView name = new TextView(context);
        name.setTextColor(LIGHT);
        name.setTextSize(15);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setGravity(Gravity.CENTER_VERTICAL);
        name.setVisibility(View.GONE);
        FrameLayout.LayoutParams nameParams =
                new FrameLayout.LayoutParams(dp(context, 180), dp(context, ACCOUNT_ORB_DP), Gravity.CENTER_VERTICAL | Gravity.START);
        nameParams.setMarginStart(dp(context, 61));
        title.addView(name, nameParams);

        FrameLayout.LayoutParams logoParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(context, ACCOUNT_ORB_DP), Gravity.CENTER_VERTICAL | Gravity.END);
        logoParams.setMarginEnd(dp(context, 54));
        title.addView(logo(context), logoParams);

        View line = new View(context);
        line.setBackground(rounded(context, LIGHT, 8));
        line.setVisibility(View.GONE);
        FrameLayout.LayoutParams lineParams =
                new FrameLayout.LayoutParams(dp(context, 222), dp(context, 39), Gravity.CENTER_VERTICAL | Gravity.START);
        lineParams.setMarginStart(dp(context, 16));
        title.addView(line, 0, lineParams); // behind the picture and the name

        return new TopBar(mic, pill, name, account, holder, line);
    }

    /** With the menu open, the search bar makes room and the account shows its name. */
    void setMenuOpen(boolean open, float shift, int duration) {
        for (View view : new View[] {mMic, mPill}) {
            view.animate()
                    .translationX(open ? shift : 0)
                    .setDuration(duration)
                    .setInterpolator(new LinearInterpolator());
        }

        Account account = MediaServiceManager.instance().getSelectedAccount();
        mAccountName.setText(account != null ? account.getName() : null);
        mAccountName.setVisibility(open ? View.VISIBLE : View.GONE);
    }

    /** With the menu open, the selected account looks like any other selected line. */
    void followAccount(boolean menuOpen) {
        // SmartTube puts a tooltip on the picture, anew with every account; it covers "Search".
        if (mAccount.getOnFocusChangeListener() != null) {
            mAccount.setOnFocusChangeListener(null);
        }

        boolean selected = menuOpen && mAccount.isFocused();
        if (selected == mAccountSelected) {
            return;
        }
        mAccountSelected = selected;

        mAccountLine.setVisibility(selected ? View.VISIBLE : View.GONE);
        mAccountName.setTextColor(selected ? DARK : LIGHT);

        // The picture grows when focused, which the menu's lines don't: shrink its holder as much.
        Resources resources = mAccount.getResources();
        float zoom = resources.getFraction(androidx.leanback.R.fraction.lb_search_orb_focused_zoom, 1, 1);
        float scale = selected ? ACCOUNT_SCALE / zoom : ACCOUNT_SCALE;
        mAccountHolder.animate().scaleX(scale).scaleY(scale)
                .setDuration(resources.getInteger(androidx.leanback.R.integer.lb_search_orb_scale_duration_ms));
    }

    /** Shows the account name only left of [edge], while the menu unrolls. */
    void clipAccountName(int edge) {
        int start = ((FrameLayout.LayoutParams) mAccountName.getLayoutParams()).getMarginStart();
        mAccountName.setClipBounds(edge < 0 ? null : new Rect(0, 0, Math.max(0, edge - start), mAccountName.getHeight()));
    }

    private static void makeFocusable(View view, Runnable paint) {
        view.setFocusable(true);
        view.setOnFocusChangeListener((v, focused) -> paint.run());
        paint.run();
    }

    private static void paintMic(ImageView mic) {
        mic.setBackground(rounded(mic.getContext(), mic.isFocused() ? LIGHT : SURFACE, 18));
        if (mic.isFocused()) {
            mic.setColorFilter(DARK);
        } else {
            mic.clearColorFilter();
        }
    }

    private static void paintPill(TextView pill) {
        pill.setBackground(rounded(pill.getContext(), pill.isFocused() ? LIGHT : SURFACE, 18));
        pill.setTextColor(pill.isFocused() ? DARK : HINT);
    }

    /** The official logo's look: a red play button and a tight condensed name. */
    private static View logo(Context context) {
        LinearLayout logo = new LinearLayout(context);
        logo.setGravity(Gravity.CENTER_VERTICAL);
        logo.addView(new PlayBadge(context), new LinearLayout.LayoutParams(dp(context, 31), dp(context, 22)));

        TextView name = new TextView(context);
        name.setText("DualTube");
        name.setTextColor(Color.WHITE);
        name.setTextSize(21);
        name.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        name.setLetterSpacing(-0.05f);
        name.setIncludeFontPadding(false);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nameParams.setMarginStart(dp(context, 4));
        logo.addView(name, nameParams);

        return logo;
    }

    private static LinearLayout.LayoutParams spaced(Context context, int widthDp, int startDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(context, widthDp), dp(context, 36));
        params.setMarginStart(dp(context, startDp));
        params.gravity = Gravity.CENTER_VERTICAL;
        return params;
    }

    private static void move(View view, ViewGroup target) {
        ((ViewGroup) view.getParent()).removeView(view);
        target.addView(view);
    }

    static GradientDrawable rounded(Context context, int color, int radiusDp) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(context, radiusDp));
        return shape;
    }

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
