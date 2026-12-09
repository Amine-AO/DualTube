package net.umnia.dualtube;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.core.content.ContextCompat;
import androidx.leanback.app.BrowseSupportFragment;
import androidx.leanback.widget.BaseGridView;
import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.PageRow;
import androidx.leanback.widget.VerticalGridView;

import com.bumptech.glide.Glide;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.SectionHeaderItem;

import java.util.ArrayList;
import java.util.List;

/**
 * The official app's frame around the home screen: the top bar, and a rail of icons on
 * the left while SmartTube's sliding menu (which stands in for the opened rail) is shut.
 */
public final class BrowseChrome {
    private static final int RAIL_WIDTH_DP = 78;
    private static final int CONTENT_INSET_DP = 22; // with leanback's 56dp: cards start at 78dp
    private static final int FIRST_ICON_DP = 117; // centre, from the top of the screen
    private static final int ICON_PITCH_DP = 39;
    private static final int LAST_ICON_DP = 453;
    private static final int PINNED_ICON_DP = 492;
    private static final int ICON_DP = 20;
    private static final float OTHER_ICON_ALPHA = 0.65f;
    private static final int MENU_PADDING_DP = 16;
    private static final int MENU_TOP_DP = 84;

    private final BrowseSupportFragment mFragment;
    private final ObjectAdapter mSections;
    private final FrameLayout mRail;
    private final TopBar mTopBar;
    private final View mRoot;
    private VerticalGridView mMenu; // created after this screen
    private String mShown;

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
        boolean menuOpen = mFragment.isShowingHeaders();

        if (menuOpen) {
            keepMenuStill();
        }

        List<SectionHeaderItem> sections = sections();
        int selected = mFragment.getSelectedPosition();
        StringBuilder state = new StringBuilder().append(menuOpen).append(selected);
        for (SectionHeaderItem section : sections) {
            state.append(',').append(section.getId());
        }

        if (state.toString().equals(mShown)) {
            return;
        }
        mShown = state.toString();

        mRail.setVisibility(menuOpen ? View.GONE : View.VISIBLE);
        if (mTopBar != null) {
            // The same distance the content moves when the menu opens.
            mTopBar.setMenuOpen(menuOpen, (int) (mRail.getResources()
                    .getDimension(androidx.leanback.R.dimen.lb_browse_rows_margin_start)
                    / mRail.getResources().getDisplayMetrics().density));
        }
        drawIcons(sections, selected);
    }

    /** The menu is a fixed list: it only scrolls when the selection nears an end. */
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
        mMenu.setPadding(dp(context, MENU_PADDING_DP), dp(context, MENU_TOP_DP), 0, dp(context, MENU_PADDING_DP));
        mMenu.setClipToPadding(true);
        mMenu.setWindowAlignment(BaseGridView.WINDOW_ALIGN_BOTH_EDGE);
        mMenu.setWindowAlignmentOffset(0);
        mMenu.setWindowAlignmentOffsetPercent(50);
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

        List<Integer> top = new ArrayList<>();
        for (int i = 0; i < sections.size(); i++) {
            if (sections.get(i).getId() == MediaGroup.TYPE_SETTINGS) {
                addIcon(sections.get(i), PINNED_ICON_DP, i == selected);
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
    }

    private void addIcon(SectionHeaderItem section, int centreDp, boolean current) {
        Context context = mRail.getContext();
        ImageView icon = new ImageView(context);
        icon.setAlpha(current ? 1f : OTHER_ICON_ALPHA);

        FrameLayout.LayoutParams params =
                new FrameLayout.LayoutParams(dp(context, ICON_DP), dp(context, ICON_DP), Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        params.topMargin = dp(context, centreDp - ICON_DP / 2 - TopBar.HEIGHT_DP);
        mRail.addView(icon, params);

        if (section.getIconUrl() != null) {
            Glide.with(context).load(section.getIconUrl()).circleCrop().into(icon);
        } else if (section.getResId() > 0) {
            icon.setImageDrawable(ContextCompat.getDrawable(context, section.getResId()));
        } else {
            icon.setImageResource(R.drawable.icon_pin);
        }
    }

    private static int dp(Context context, int value) {
        return TopBar.dp(context, value);
    }
}
