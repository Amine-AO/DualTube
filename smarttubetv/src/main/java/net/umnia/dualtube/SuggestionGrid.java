package net.umnia.dualtube;

import android.content.Context;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.leanback.app.RowsSupportFragment;
import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.BaseGridView;
import androidx.leanback.widget.ClassPresenterSelector;
import androidx.leanback.widget.HorizontalGridView;
import androidx.leanback.widget.ItemAlignmentFacet;
import androidx.leanback.widget.ListRow;
import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.OnChildViewHolderSelectedListener;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.RowPresenter;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.tv.presenter.CustomListRowPresenter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The player's suggestions as the official app shows them: one grid, three across.
 *
 * SmartTube goes on filling its own list of rows as before; this watches that list and
 * shows its videos as lines of three. Chapters, and the playlist being played, stay as
 * sideways rows above the grid.
 */
public class SuggestionGrid {
    private static final int ACROSS = 3;
    /** While browsing, rows moving up vanish here: the official app leaves the top empty. */
    private static final int CUT_DP = 208;
    /** Puts the sideways rows where the grid's lines are, their heading below the cut. */
    private static final int ROW_ALIGN_DP = 241;

    /** One line of the grid. */
    private static final class GridRow extends ListRow {
        GridRow(ArrayObjectAdapter videos) {
            super(videos);
        }
    }

    /** Where the player keeps its rows on screen; asked each time, as it can change. */
    public interface Rows {
        RowsSupportFragment get();
    }

    private final ArrayObjectAdapter mSource;
    private final ArrayObjectAdapter mShown;
    private final Presenter mCards;
    private final Rows mRows;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mRebuild = this::rebuild;
    private final List<GridRow> mLines = new ArrayList<>();
    private final Map<ObjectAdapter, ObjectAdapter.DataObserver> mWatched = new IdentityHashMap<>();
    private List<Video> mVideos = new ArrayList<>();
    private VerticalGridView mScreen;

    public SuggestionGrid(Context context, ArrayObjectAdapter source, ClassPresenterSelector presenters,
                          Presenter cards, Rows rows, Runnable onLineSelected) {
        mSource = source;
        mCards = cards;
        mRows = rows;

        for (Presenter row : presenters.getPresenters()) {
            if (row instanceof ListRowPresenter) {
                row.setFacet(ItemAlignmentFacet.class, alignAt(TopBar.dp(context, ROW_ALIGN_DP)));
            }
        }
        presenters.addClassPresenter(GridRow.class, new LinePresenter(context, onLineSelected));
        mShown = new ArrayObjectAdapter(presenters);
        mShown.add(source.get(0)); // the controls

        source.registerObserver(new ObjectAdapter.DataObserver() {
            @Override
            public void onChanged() {
                schedule();
            }

            @Override
            public void onItemRangeInserted(int start, int count) {
                schedule();
            }

            @Override
            public void onItemRangeRemoved(int start, int count) {
                schedule();
            }
        });
    }

    /** What the player is to show in place of SmartTube's own list. */
    public ArrayObjectAdapter getShown() {
        return mShown;
    }

    private void schedule() {
        mHandler.removeCallbacks(mRebuild);
        mHandler.post(mRebuild);
    }

    private void rebuild() {
        VerticalGridView screen = mRows.get() != null ? mRows.get().getVerticalGridView() : null;
        if (screen != null && screen.isComputingLayout()) {
            schedule();
            return;
        }

        cutAbove(screen);

        Context context = screen != null ? screen.getContext() : null;
        PlaybackView player = context != null ? PlaybackPresenter.instance(context).getView() : null;
        Video playing = context != null ? PlaybackPresenter.instance(context).getVideo() : null;

        List<Object> wanted = new ArrayList<>();
        List<Video> inOrder = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int i = 1; i < mSource.size(); i++) {
            if (!(mSource.get(i) instanceof ListRow)) {
                continue;
            }

            ListRow row = (ListRow) mSource.get(i);
            ObjectAdapter videos = row.getAdapter();
            watch(videos);
            if (staysARow(videos, playing)) {
                wanted.add(row);
                continue;
            }

            for (int j = 0; j < videos.size(); j++) {
                Video video = (Video) videos.get(j);
                if (video.videoId == null || (!isPlaying(video, playing) && seen.add(video.videoId))) {
                    inOrder.add(video);
                }
            }
        }

        // While someone is browsing, nothing may move under them: new videos go to the end.
        mVideos = player != null && player.isSuggestionsShown() ? keepPlaces(mVideos, inOrder) : inOrder;

        int lines = (mVideos.size() + ACROSS - 1) / ACROSS;
        for (int line = 0; line < lines; line++) {
            List<Video> videos = mVideos.subList(line * ACROSS, Math.min((line + 1) * ACROSS, mVideos.size()));
            if (line == mLines.size()) {
                mLines.add(new GridRow(new ArrayObjectAdapter(mCards)));
            }
            fill((ArrayObjectAdapter) mLines.get(line).getAdapter(), videos);
            wanted.add(mLines.get(line));
        }
        while (mLines.size() > lines) {
            mLines.remove(mLines.size() - 1);
        }

        for (int i = 0; i < wanted.size(); i++) {
            if (i + 1 >= mShown.size()) {
                mShown.add(wanted.get(i));
            } else if (mShown.get(i + 1) != wanted.get(i)) {
                mShown.replace(i + 1, wanted.get(i));
            }
        }
        if (mShown.size() > wanted.size() + 1) {
            mShown.removeItems(wanted.size() + 1, mShown.size() - wanted.size() - 1);
        }
    }

    /** Follows the selection: nothing is cut while it is on the controls. */
    private void cutAbove(VerticalGridView screen) {
        if (screen == null || screen == mScreen) {
            return;
        }

        mScreen = screen;
        screen.addOnChildViewHolderSelectedListener(new OnChildViewHolderSelectedListener() {
            @Override
            public void onChildViewHolderSelected(RecyclerView parent, RecyclerView.ViewHolder child,
                                                  int position, int subposition) {
                cut(parent, position > 0);
            }
        });
        cut(screen, screen.getSelectedPosition() > 0);
    }

    private static void cut(View screen, boolean browsing) {
        screen.setClipBounds(browsing
                ? new Rect(0, TopBar.dp(screen.getContext(), CUT_DP), screen.getWidth(), screen.getHeight())
                : null);
    }

    private static ItemAlignmentFacet alignAt(int offset) {
        ItemAlignmentFacet.ItemAlignmentDef top = new ItemAlignmentFacet.ItemAlignmentDef();
        top.setItemAlignmentOffset(offset);
        top.setItemAlignmentOffsetPercent(ItemAlignmentFacet.ITEM_ALIGN_OFFSET_PERCENT_DISABLED);
        ItemAlignmentFacet alignment = new ItemAlignmentFacet();
        alignment.setAlignmentDefs(new ItemAlignmentFacet.ItemAlignmentDef[] {top});
        return alignment;
    }

    private static boolean staysARow(ObjectAdapter videos, Video playing) {
        for (int i = 0; i < videos.size(); i++) {
            Video video = (Video) videos.get(i);
            // SmartTube also adds the home row a video was picked from, which holds it too:
            // only a real playlist counts.
            if (video.isChapter || (isPlaying(video, playing) && playing.hasPlaylist())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isPlaying(Video video, Video playing) {
        return playing != null && playing.videoId != null && playing.videoId.equals(video.videoId);
    }

    private static List<Video> keepPlaces(List<Video> shown, List<Video> now) {
        Set<Video> present = Collections.newSetFromMap(new IdentityHashMap<>());
        present.addAll(now);

        List<Video> result = new ArrayList<>();
        Set<Video> placed = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Video video : shown) {
            if (present.contains(video) && placed.add(video)) {
                result.add(video);
            }
        }
        for (Video video : now) {
            if (placed.add(video)) {
                result.add(video);
            }
        }
        return result;
    }

    private static void fill(ArrayObjectAdapter line, List<Video> videos) {
        for (int i = 0; i < videos.size(); i++) {
            if (i >= line.size()) {
                line.add(videos.get(i));
            } else if (line.get(i) != videos.get(i)) {
                line.replace(i, videos.get(i));
            }
        }
        if (line.size() > videos.size()) {
            line.removeItems(videos.size(), line.size() - videos.size());
        }
    }

    /** Follows one of SmartTube's rows: videos added to it, or changed (watch progress). */
    private void watch(ObjectAdapter videos) {
        if (mWatched.containsKey(videos)) {
            return;
        }

        ObjectAdapter.DataObserver observer = new ObjectAdapter.DataObserver() {
            @Override
            public void onChanged() {
                schedule();
            }

            @Override
            public void onItemRangeInserted(int start, int count) {
                schedule();
            }

            @Override
            public void onItemRangeRemoved(int start, int count) {
                schedule();
            }

            @Override
            public void onItemRangeChanged(int start, int count) {
                for (int i = start; i < start + count && i < videos.size(); i++) {
                    redraw(videos.get(i));
                }
            }
        };
        videos.registerObserver(observer);
        mWatched.put(videos, observer);
    }

    private void redraw(Object video) {
        for (GridRow line : mLines) {
            ArrayObjectAdapter videos = (ArrayObjectAdapter) line.getAdapter();
            for (int i = 0; i < videos.size(); i++) {
                if (videos.get(i) == video) {
                    videos.notifyArrayItemRangeChanged(i, 1);
                }
            }
        }
    }

    /** The arrows move through the grid as one: round the ends of lines, keeping the column. */
    private boolean move(RowPresenter.ViewHolder holder, HorizontalGridView line, KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN) {
            return false;
        }

        int row = mShown.indexOf(holder.getRow());
        int column = line.getSelectedPosition();
        int count = ((ListRow) holder.getRow()).getAdapter().size();

        switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                return column == count - 1 && select(row + 1, 0);
            case KeyEvent.KEYCODE_DPAD_LEFT:
                return column == 0 && select(row - 1, ACROSS - 1);
            case KeyEvent.KEYCODE_DPAD_DOWN:
                return select(row + 1, column);
            case KeyEvent.KEYCODE_DPAD_UP:
                return select(row - 1, column);
            default:
                return false;
        }
    }

    /** False if that isn't a line of the grid, leaving the key to the player. */
    private boolean select(int row, int column) {
        RowsSupportFragment rows = mRows.get();
        if (rows == null || row < 1 || row >= mShown.size() || !(mShown.get(row) instanceof GridRow)) {
            return false;
        }

        int last = ((ListRow) mShown.get(row)).getAdapter().size() - 1;
        rows.setSelectedPosition(row, true, new ListRowPresenter.SelectItemViewHolderTask(Math.min(column, last)));
        return true;
    }

    private final class LinePresenter extends CustomListRowPresenter {
        private static final int SIDE_DP = 48;
        private static final int TOP_DP = 5;
        private static final int BOTTOM_DP = 16;
        /** A card with a two-line title; fixed, so that shorter titles don't pull the next line up. */
        private static final int CARD_DP = 250;
        private static final int GAP_DP = 18;
        /** Puts the selected line's thumbnails where the official app has them. */
        private static final int ALIGN_DP = 209;

        private final Context mContext;
        private final Runnable mOnSelected;

        LinePresenter(Context context, Runnable onSelected) {
            mContext = context;
            mOnSelected = onSelected;
            setHeaderPresenter(null);
            setShadowEnabled(false);

            setFacet(ItemAlignmentFacet.class, alignAt(dp(ALIGN_DP)));
        }

        @Override
        protected void initializeRowViewHolder(RowPresenter.ViewHolder holder) {
            super.initializeRowViewHolder(holder);

            HorizontalGridView line = ((ViewHolder) holder).getGridView();
            line.setHorizontalSpacing(dp(GAP_DP));
            line.setWindowAlignment(BaseGridView.WINDOW_ALIGN_BOTH_EDGE);
            line.setOnKeyInterceptListener(event -> move(holder, line, event));
        }

        @Override
        protected void onBindRowViewHolder(RowPresenter.ViewHolder holder, Object item) {
            super.onBindRowViewHolder(holder, item);
            pad(holder);

            // Coming down from play/pause, in the middle, lands on the middle video.
            if (!mLines.isEmpty() && item == mLines.get(0)) {
                ((ViewHolder) holder).getGridView().setSelectedPosition(1);
            }
        }

        @Override
        protected void onRowViewSelected(RowPresenter.ViewHolder holder, boolean selected) {
            super.onRowViewSelected(holder, selected);
            pad(holder);
            mOnSelected.run();
        }

        @Override
        protected void onRowViewExpanded(RowPresenter.ViewHolder holder, boolean expanded) {
            super.onRowViewExpanded(holder, expanded);
            pad(holder);
        }

        /** Leanback changes these with the selection; the grid's lines must stay evenly spaced. */
        private void pad(RowPresenter.ViewHolder holder) {
            HorizontalGridView line = ((ViewHolder) holder).getGridView();
            line.setPadding(dp(SIDE_DP), dp(TOP_DP), dp(SIDE_DP), dp(BOTTOM_DP));
            line.setRowHeight(dp(CARD_DP));
        }

        private int dp(int value) {
            return TopBar.dp(mContext, value);
        }
    }
}
