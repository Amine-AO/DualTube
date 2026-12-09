package net.umnia.dualtube;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.leanback.widget.HeaderItem;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.service.SidebarService;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.tv.R;

/** The menu's sections as the official app has them: order, two groups and outline icons. */
public final class MenuItems {
    private static final int[] PERSONAL = {
            MediaGroup.TYPE_HOME, MediaGroup.TYPE_SHORTS, MediaGroup.TYPE_SUBSCRIPTIONS, MediaGroup.TYPE_USER_PLAYLISTS,
            MediaGroup.TYPE_HISTORY, MediaGroup.TYPE_CHANNEL_UPLOADS, MediaGroup.TYPE_MY_VIDEOS};
    private static final int[] EXPLORE = {
            MediaGroup.TYPE_NEWS, MediaGroup.TYPE_GAMING, MediaGroup.TYPE_LIVE, MediaGroup.TYPE_SPORTS,
            MediaGroup.TYPE_MUSIC, MediaGroup.TYPE_KIDS_HOME};

    /** Once only, so that moving sections around afterwards still works. */
    public static void applyOfficialOrder(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("dualtube", Context.MODE_PRIVATE);

        // SmartTube ships with the player's fades switched off.
        if (!prefs.getBoolean("player_animations", false)) {
            PlayerTweaksData.instance(context).setUIAnimationsEnabled(true);
            prefs.edit().putBoolean("player_animations", true).apply();
        }

        if (prefs.getBoolean("sections_ordered", false)) {
            return;
        }

        SidebarService sidebar = SidebarService.instance(context);
        int position = 0;
        for (int[] group : new int[][] {PERSONAL, EXPLORE}) {
            for (int id : group) {
                if (!sidebar.isSectionPinned(id)) {
                    continue; // hidden sections stay hidden
                }
                while (sidebar.getSectionIndex(id) > position) {
                    sidebar.moveSectionUp(id);
                }
                position++;
            }
        }
        while (sidebar.canMoveSectionDown(MediaGroup.TYPE_SETTINGS)) {
            sidebar.moveSectionDown(MediaGroup.TYPE_SETTINGS);
        }

        prefs.edit().putBoolean("sections_ordered", true).apply();
    }

    public static void decorate(View item, HeaderItem header) {
        int id = (int) header.getId();

        ImageView icon = item.findViewById(R.id.header_icon);
        if (icon != null && icon.getTag() == null) { // channel pictures stay
            int resId = icon(id, 0, false);
            if (resId != 0) {
                icon.setImageResource(resId);
            }
        }

        TextView label = item.findViewById(R.id.header_label);
        if (label != null && id == MediaGroup.TYPE_USER_PLAYLISTS) {
            label.setText(R.string.dualtube_library);
        }

        if (item instanceof MenuItemView) {
            ((MenuItemView) item).setHome(id == MediaGroup.TYPE_HOME);
            ((MenuItemView) item).setStartsGroup(id == firstExploreSection(item.getContext()));
        }
    }

    /** Our icon for a section, or [fallback] for the ones we don't draw. */
    static int icon(int id, int fallback, boolean current) {
        switch (id) {
            case MediaGroup.TYPE_HOME:
                return current ? R.drawable.dualtube_nav_home_current : R.drawable.dualtube_nav_home;
            case MediaGroup.TYPE_SHORTS:
                return R.drawable.dualtube_nav_shorts;
            case MediaGroup.TYPE_SUBSCRIPTIONS:
                return R.drawable.dualtube_nav_subscriptions;
            case MediaGroup.TYPE_USER_PLAYLISTS:
                return R.drawable.dualtube_nav_library;
            case MediaGroup.TYPE_HISTORY:
                return R.drawable.dualtube_nav_history;
            case MediaGroup.TYPE_CHANNEL_UPLOADS:
                return R.drawable.dualtube_nav_channels;
            case MediaGroup.TYPE_MY_VIDEOS:
                return R.drawable.dualtube_nav_my_videos;
            case MediaGroup.TYPE_NEWS:
                return R.drawable.dualtube_nav_news;
            case MediaGroup.TYPE_GAMING:
                return R.drawable.dualtube_nav_gaming;
            case MediaGroup.TYPE_LIVE:
                return R.drawable.dualtube_nav_live;
            case MediaGroup.TYPE_SPORTS:
                return R.drawable.dualtube_nav_sports;
            case MediaGroup.TYPE_MUSIC:
                return R.drawable.dualtube_nav_music;
            case MediaGroup.TYPE_KIDS_HOME:
                return R.drawable.dualtube_nav_kids;
            case MediaGroup.TYPE_SETTINGS:
                return R.drawable.dualtube_nav_settings;
            default:
                return fallback;
        }
    }

    static boolean isExplore(int id) {
        for (int explore : EXPLORE) {
            if (explore == id) {
                return true;
            }
        }
        return false;
    }

    /** The separator goes above whichever of the second group comes first. */
    private static int firstExploreSection(Context context) {
        for (Video pinned : SidebarService.instance(context).getPinnedItems()) {
            for (int id : EXPLORE) {
                if (pinned != null && pinned.sectionId == id) {
                    return id;
                }
            }
        }
        return -1;
    }
}
