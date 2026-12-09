package net.umnia.dualtube;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.leanback.app.BrowseSupportFragment;
import androidx.leanback.widget.BaseGridView;
import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.PageRow;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.SectionHeaderItem;

import java.util.ArrayList;
import java.util.List;

/**
 * The official app's frame around the home screen: the top bar, and a rail of icons on
 * the left while SmartTube's sliding menu (which stands in for the opened rail) is shut.
 */
public final class BrowseChrome {
    private static final int RAIL_WIDTH_DP = 72; // stops short of the selected card's frame
    private static final int ICON_CENTRE_DP = 39; // from the left edge
    private static final int CONTENT_INSET_DP = 22; // with leanback's 56dp: cards start at 78dp
    private static final int SEARCH_ICON_DP = 117; // centres, from the top of the screen
    private static final int FIRST_ICON_DP = 156;
    private static final int ICON_PITCH_DP = 39;
    private static final int LAST_ICON_DP = 453;
    private static final int PINNED_ICON_DP = 492;
    private static final int ICON_DP = 20;
    private static final float OTHER_ICON_ALPHA = 0.65f;
    private static final int MENU_PADDING_DP = 16;
    private static final int MENU_TOP_DP = 117; // below the menu's search line
    private static final int MENU_BOTTOM_DP = 29; // the last line ends up level with the rail's settings
    private static final int MENU_KEYLINE_DP = 312; // where the highlight stops and the list scrolls
    private static final int ANIMATION_MS = 170; // same as the content's slide (see integers.xml)
    private static final int UNROLL_MS = 185;
    private static final int SETTLE_MS = 220;
    private static final int OFF_SCREEN_DP = 55; // takes the settings icon below the screen
    private static final int UNROLL_FROM_DP = 62; // just around the icons
    private static final int UNROLL_TO_DP = 238; // the highlight's right end
    private static final float GLIDE_DP = 19.5f; // how much higher the first group sits when open

    private final BrowseSupportFragment mFragment;
    private final ObjectAdapter mSections;
    private final FrameLayout mRail;
    private final TopBar mTopBar;
    private final View mRoot;
    private VerticalGridView mMenu; // created after this screen
    private final View mSearch;
    private ValueAnimator mAnimator;
    private Boolean mMenuWasOpen;
    private String mShown;
    private float mGlide; // how far the opening motion still has to move up
    private int mSearchEdge = -1; // how much of "Search" has unrolled, -1 for all
    private final List<View> mLeaving = new ArrayList<>(); // icons only the opened menu has room for
    private final ImageView mSettings; // outside the rail: it slides off screen as the menu opens

    public static void install(BrowseSupportFragment fragment, ObjectAdapter sections) {
        View root = fragment.getView();
        View title = fragment.getTitleView();

        if (!(root instanceof ViewGroup) || !(title instanceof ViewGroup)) {
            return;
        }

        new BrowseChrome(fragment, sections, (ViewGroup) root, (ViewGroup) title);
    }

    private BrowseChrome(BrowseSupportFragment fragment, ObjectAdapter sections, ViewGroup root, ViewGroup title) {
        mFragment = fragment;
        mSections = sections;
        Context context = root.getContext();

        mTopBar = TopBar.install(title);
        mRoot = root;

        View content = root.findViewById(androidx.leanback.R.id.browse_container_dock);
        if (content != null) {
            content.setPadding(dp(context, CONTENT_INSET_DP), 0, 0, 0);
        }

        mRail = new FrameLayout(context);
        mRail.setBackgroundColor(Color.parseColor("#0F0F0F"));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                dp(context, RAIL_WIDTH_DP), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START);
        params.topMargin = dp(context, TopBar.HEIGHT_DP);
        root.addView(mRail, params);

        mSettings = new ImageView(context);
        mSettings.setImageResource(R.drawable.dualtube_nav_settings);
        mSettings.setElevation(dp(context, 30)); // above the opening menu
        FrameLayout.LayoutParams settings =
                new FrameLayout.LayoutParams(dp(context, ICON_DP), dp(context, ICON_DP), Gravity.START | Gravity.TOP);
        settings.setMarginStart(dp(context, ICON_CENTRE_DP - ICON_DP / 2));
        settings.topMargin = dp(context, PINNED_ICON_DP - ICON_DP / 2);
        root.addView(mSettings, settings);

        mSearch = addMenuSearch(root);
        returnFromAccount(root);

        followMenu(root);
    }

    /** Keeps the rail and the top bar in step with SmartTube's menu and sections. */
    private void followMenu(View root) {
        ViewTreeObserver.OnPreDrawListener follow = () -> {
            update();
            return true;
        };

        root.getViewTreeObserver().addOnPreDrawListener(follow);
        mRail.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View view) {
                // added above
            }

            @Override
            public void onViewDetachedFromWindow(View view) {
                root.getViewTreeObserver().removeOnPreDrawListener(follow);
            }
        });
    }

    private void update() {
        boolean menuOpen = isMenuOnScreen();

        if (mTopBar != null) {
            mTopBar.followAccount(menuOpen);
        }
        if (menuOpen) {
            keepMenuStill();
            placeSearch();
        }

        List<SectionHeaderItem> sections = sections();
        int selected = mFragment.getSelectedPosition();
        StringBuilder state = new StringBuilder().append(selected);
        for (SectionHeaderItem section : sections) {
            state.append(',').append(section.getId());
        }

        // Only when they change: icons added now would be blank for a frame.
        if (!state.toString().equals(mShown)) {
            mShown = state.toString();
            drawIcons(sections, selected);
        }

        boolean animate = mMenuWasOpen != null;
        if (!animate || mMenuWasOpen != menuOpen) {
            mMenuWasOpen = menuOpen;
            showMenu(menuOpen, animate ? ANIMATION_MS : 0);
        }
    }

    /**
     * SmartTube announces the menu a moment before it moves it, so look at where it is.
     */
    private boolean isMenuOnScreen() {
        View menu = menuPanel();
        return menu == null ? mFragment.isShowingHeaders() : menu.getLeft() >= 0;
    }

    private View menuPanel() {
        return mRoot.findViewById(androidx.leanback.R.id.browse_headers_root);
    }

    /**
     * The official motion. Opening: the icons stay put and the labels unroll from them,
     * while the first group moves up a little. Closing: the labels go at once and the
     * icons settle back.
     */
    private void showMenu(boolean open, int duration) {
        // The same distance the content moves when the menu opens.
        float shift = mRail.getResources().getDimension(androidx.leanback.R.dimen.lb_browse_rows_margin_start);

        if (mAnimator != null) {
            mAnimator.cancel();
        }

        // Invisible rather than gone, so both are laid out by the time they show.
        mRail.setVisibility(open ? View.INVISIBLE : View.VISIBLE);
        if (mSearch != null) {
            mSearch.setVisibility(open ? View.VISIBLE : View.INVISIBLE);
        }
        if (!open) {
            clearHighlight();
        }
        if (mTopBar != null) {
            mTopBar.setMenuOpen(open, shift, duration);
        }

        mAnimator = ValueAnimator.ofFloat(duration == 0 ? 1f : 0f, 1f);
        mAnimator.setDuration(duration == 0 ? 0 : open ? UNROLL_MS : SETTLE_MS);
        mAnimator.setInterpolator(new DecelerateInterpolator());
        mAnimator.addUpdateListener(animation -> {
            float done = (float) animation.getAnimatedValue();
            if (open) {
                unroll(done);
            } else {
                settle(done);
            }
        });
        mAnimator.start();
    }

    private void unroll(float done) {
        Context context = mRail.getContext();
        float density = context.getResources().getDisplayMetrics().density;
        boolean finished = done >= 1f;
        int edge = finished ? -1 : dp(context, UNROLL_FROM_DP + (int) ((UNROLL_TO_DP - UNROLL_FROM_DP) * done));
        float glide = GLIDE_DP * density * (1f - done);

        clip(menuPanel(), edge);
        mGlide = glide;
        mSearchEdge = finished ? -1 : edge - dp(context, MENU_PADDING_DP);
        placeSearch();
        if (mTopBar != null) {
            mTopBar.clipAccountName(edge);
        }
        mSettings.setTranslationY(OFF_SCREEN_DP * density * between(done, 0f, 0.8f));
        moveLines(glide, done);
    }

    private void clearHighlight() {
        for (int i = 0; mMenu != null && i < mMenu.getChildCount(); i++) {
            if (mMenu.getChildAt(i) instanceof MenuItemView) {
                ((MenuItemView) mMenu.getChildAt(i)).setAboutToFocus(false);
            }
        }
    }

    /** The first group moves up, the line appears in the gap and the further sections fade in. */
    private void moveLines(float offset, float done) {
        if (mMenu == null) {
            return;
        }

        int groupStart = Integer.MAX_VALUE;
        for (int i = 0; i < mMenu.getChildCount(); i++) {
            View line = mMenu.getChildAt(i);
            if (line instanceof MenuItemView && ((MenuItemView) line).startsGroup()) {
                groupStart = mMenu.getChildAdapterPosition(line);
            }
        }

        for (int i = 0; i < mMenu.getChildCount(); i++) {
            View line = mMenu.getChildAt(i);
            line.setTranslationY(mMenu.getChildAdapterPosition(line) < groupStart ? offset : 0);

            if (line instanceof MenuItemView) {
                int centre = mMenu.getTop() + line.getBottom() - dp(line.getContext(), ICON_PITCH_DP) / 2;
                boolean further = centre > dp(line.getContext(), LAST_ICON_DP + ICON_DP);
                ((MenuItemView) line).reveal(done, further ? done : 1f);
                ((MenuItemView) line).setAboutToFocus(
                        !mMenu.hasFocus() && mMenu.getChildAdapterPosition(line) == mMenu.getSelectedPosition());
            }
        }
    }

    /** How far [done] is on the way from [start] to [end], from 0 to 1. */
    private static float between(float done, float start, float end) {
        return Math.max(0f, Math.min(1f, (done - start) / (end - start)));
    }

    private void settle(float done) {
        // The further sections' icons fade away while settings slides up into its place.
        for (View icon : mLeaving) {
            icon.setAlpha(OTHER_ICON_ALPHA * (1f - between(done, 0f, 0.9f)));
        }
        mSettings.setTranslationY(OFF_SCREEN_DP * mRail.getResources().getDisplayMetrics().density * (1f - done));

        float offset = -GLIDE_DP * mRail.getResources().getDisplayMetrics().density * (1f - done);
        for (int i = 0; i < mRail.getChildCount(); i++) {
            View icon = mRail.getChildAt(i);
            if (Boolean.TRUE.equals(icon.getTag())) { // an icon of the first group
                icon.setTranslationY(offset);
            }
        }
    }

    private static void clip(View view, int width) {
        if (view != null) {
            view.setClipBounds(width < 0 ? null : new Rect(0, 0, width, view.getHeight()));
        }
    }

    /**
     * "Search" above the sections. It isn't one of SmartTube's sections, which are pages,
     * so it is our own line placed in the menu.
     */
    private View addMenuSearch(ViewGroup root) {
        ViewGroup dock = root.findViewById(androidx.leanback.R.id.browse_headers_dock);
        if (dock == null) {
            return null;
        }

        Context context = root.getContext();
        View search = LayoutInflater.from(context).inflate(R.layout.icon_header_item, dock, false);
        ((ImageView) search.findViewById(R.id.header_icon)).setImageResource(R.drawable.dualtube_nav_search);
        ((TextView) search.findViewById(R.id.header_label)).setText(android.R.string.search_go);
        search.setFocusable(true);
        search.setVisibility(View.GONE);
        search.setOnClickListener(v -> SearchPresenter.instance(context).startSearch(null));
        search.setOnKeyListener((v, keyCode, event) -> {
            // Up from "Search" is the account above it, not the search bar beside it.
            View target = keyCode == KeyEvent.KEYCODE_DPAD_DOWN ? mMenu
                    : keyCode == KeyEvent.KEYCODE_DPAD_UP ? root.findViewById(R.id.account_orb) : null;
            if (target == null || !target.isShown()) {
                return false;
            }
            return event.getAction() != KeyEvent.ACTION_DOWN || target.requestFocus();
        });
        // Above the menu, which is raised, without casting a shadow of its own.
        search.setElevation(dp(context, 30));
        search.setOutlineProvider(null);

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.START);
        params.setMarginStart(dp(context, MENU_PADDING_DP));
        params.topMargin = dp(context, TopBar.HEIGHT_DP);
        dock.addView(search, params);
        return search;
    }

    /** With the menu open, down from the account goes back to "Search". */
    private void returnFromAccount(View root) {
        View account = root.findViewById(R.id.account_orb);
        if (account == null || mSearch == null) {
            return;
        }

        account.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode != KeyEvent.KEYCODE_DPAD_DOWN || !mSearch.isShown() || mSearch.getAlpha() == 0) {
                return false;
            }
            return event.getAction() != KeyEvent.ACTION_DOWN || mSearch.requestFocus();
        });
    }

    /** "Search" scrolls with the sections, as the line above the first one. */
    private void placeSearch() {
        if (mSearch == null || mMenu == null) {
            return;
        }

        RecyclerView.ViewHolder first = mMenu.findViewHolderForAdapterPosition(0);
        if (first == null || first.itemView.getParent() != mMenu) {
            mSearch.setAlpha(0); // scrolled far away
            return;
        }

        int top = mMenu.getTop() + first.itemView.getTop() - mSearch.getHeight();
        mSearch.setAlpha(1);
        mSearch.setTranslationY(top - mSearch.getTop() + mGlide);

        int hidden = Math.max(0, dp(mSearch.getContext(), TopBar.HEIGHT_DP) - top); // under the account
        int width = mSearchEdge < 0 ? mSearch.getWidth() : mSearchEdge;
        mSearch.setClipBounds(new Rect(0, hidden, width, Math.max(hidden, mSearch.getHeight())));
    }

    /** The highlight moves down to a point, then stays there while the list scrolls. */
    private void keepMenuStill() {
        if (mMenu == null) {
            mMenu = mRoot.findViewById(androidx.leanback.R.id.browse_headers);
        }

        // SmartTube sets its own alignment again when the screen comes back, so check each time.
        if (mMenu == null || mMenu.getWindowAlignment() == BaseGridView.WINDOW_ALIGN_BOTH_EDGE) {
            return;
        }

        View fade = mRoot.findViewById(androidx.leanback.R.id.fade_out_edge);
        if (fade != null) {
            fade.setVisibility(View.GONE); // it would cut off the highlight
        }

        Context context = mMenu.getContext();
        mMenu.setPadding(dp(context, MENU_PADDING_DP), dp(context, MENU_TOP_DP), 0, dp(context, MENU_BOTTOM_DP));
        // Lines scroll up past the padding, as far as the account.
        mMenu.setClipToPadding(false);
        mMenu.setClipBounds(new Rect(0, dp(context, TopBar.HEIGHT_DP), Short.MAX_VALUE, Short.MAX_VALUE));
        mMenu.setWindowAlignment(BaseGridView.WINDOW_ALIGN_BOTH_EDGE);
        mMenu.setWindowAlignmentOffset(dp(context, MENU_KEYLINE_DP));
        mMenu.setWindowAlignmentOffsetPercent(BaseGridView.WINDOW_ALIGN_OFFSET_PERCENT_DISABLED);
        // Up from the first section reaches "Search".
        mMenu.setOnKeyInterceptListener(event -> mSearch != null
                && event.getKeyCode() == KeyEvent.KEYCODE_DPAD_UP
                && mMenu.getSelectedPosition() == 0
                && (event.getAction() != KeyEvent.ACTION_DOWN || mSearch.requestFocus()));
    }

    private List<SectionHeaderItem> sections() {
        List<SectionHeaderItem> sections = new ArrayList<>();
        for (int i = 0; i < mSections.size(); i++) {
            Object row = mSections.get(i);
            if (row instanceof PageRow && ((PageRow) row).getHeaderItem() instanceof SectionHeaderItem) {
                sections.add((SectionHeaderItem) ((PageRow) row).getHeaderItem());
            }
        }
        return sections;
    }

    /** As many sections as fit, always including the current one; settings sits at the bottom. */
    private void drawIcons(List<SectionHeaderItem> sections, int selected) {
        mRail.removeAllViews();
        mLeaving.clear();
        mSettings.setVisibility(View.GONE);

        addIcon(R.drawable.dualtube_nav_search, null, SEARCH_ICON_DP, false).setTag(true);

        List<Integer> top = new ArrayList<>();
        for (int i = 0; i < sections.size(); i++) {
            if (sections.get(i).getId() == MediaGroup.TYPE_SETTINGS) {
                mSettings.setVisibility(View.VISIBLE);
                mSettings.setAlpha(i == selected ? 1f : OTHER_ICON_ALPHA);
            } else {
                top.add(i);
            }
        }

        int room = (LAST_ICON_DP - FIRST_ICON_DP) / ICON_PITCH_DP + 1;
        int first = Math.max(0, Math.min(top.indexOf(selected) - room + 1, top.size() - room));
        for (int i = first; i < Math.min(first + room, top.size()); i++) {
            int index = top.get(i);
            addIcon(sections.get(index), FIRST_ICON_DP + (i - first) * ICON_PITCH_DP, index == selected);
        }

        for (int i = first + room; i < Math.min(first + room + 2, top.size()); i++) {
            ImageView icon = addIcon(sections.get(top.get(i)), FIRST_ICON_DP + (i - first) * ICON_PITCH_DP, false);
            icon.setAlpha(0f);
            mLeaving.add(icon);
        }
    }

    private ImageView addIcon(SectionHeaderItem section, int centreDp, boolean current) {
        int id = (int) section.getId();
        ImageView icon = addIcon(MenuItems.icon(id, section.getResId(), current), section.getIconUrl(), centreDp, current);
        if (section.getIconUrl() == null) { // picture loading keeps its own tag
            icon.setTag(id != MediaGroup.TYPE_SETTINGS && !MenuItems.isExplore(id));
        }
        return icon;
    }

    private ImageView addIcon(int resId, String url, int centreDp, boolean current) {
        Context context = mRail.getContext();
        ImageView icon = new ImageView(context);
        icon.setAlpha(current ? 1f : OTHER_ICON_ALPHA);

        FrameLayout.LayoutParams params =
                new FrameLayout.LayoutParams(dp(context, ICON_DP), dp(context, ICON_DP), Gravity.START | Gravity.TOP);
        params.setMarginStart(dp(context, ICON_CENTRE_DP - ICON_DP / 2));
        params.topMargin = dp(context, centreDp - ICON_DP / 2 - TopBar.HEIGHT_DP);
        mRail.addView(icon, params);

        if (url != null) {
            Glide.with(context).load(url).circleCrop().into(icon);
        } else {
            icon.setImageDrawable(ContextCompat.getDrawable(context, resId > 0 ? resId : R.drawable.icon_pin));
        }
        return icon;
    }

    private static int dp(Context context, int value) {
        return TopBar.dp(context, value);
    }
}
