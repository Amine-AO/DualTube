package net.umnia.dualtube;

import android.content.Context;
import android.util.Pair;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;

import androidx.leanback.widget.BaseGridView;
import androidx.leanback.widget.HorizontalGridView;
import androidx.leanback.widget.ImageCardView;
import androidx.leanback.widget.RowPresenter;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.CustomListRowPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.video.GridFragmentHelper;

/** Shows the video cards of the current row bigger than those of the other rows. */
public class FocusedRowPresenter extends CustomListRowPresenter {
    private static final float OTHER_HEADING_ALPHA = 0.65f;

    @Override
    protected void initializeRowViewHolder(RowPresenter.ViewHolder holder) {
        super.initializeRowViewHolder(holder);

        keepSelectionOnTheLeft(grid(holder));

        // Cards that scroll into view take their row's size.
        grid(holder).addOnChildAttachStateChangeListener(new RecyclerView.OnChildAttachStateChangeListener() {
            @Override
            public void onChildViewAttachedToWindow(View card) {
                resize(card, holder.isSelected());
            }

            @Override
            public void onChildViewDetachedFromWindow(View card) {
                // nothing to undo
            }
        });
    }

    /** As in the official app: the row slides, so a big selected card never runs off screen. */
    private static void keepSelectionOnTheLeft(HorizontalGridView grid) {
        grid.setWindowAlignment(BaseGridView.WINDOW_ALIGN_NO_EDGE);
        grid.setWindowAlignmentOffsetPercent(BaseGridView.WINDOW_ALIGN_OFFSET_PERCENT_DISABLED);
        grid.setWindowAlignmentOffset(grid.getPaddingStart());
        grid.setItemAlignmentOffsetPercent(BaseGridView.ITEM_ALIGN_OFFSET_PERCENT_DISABLED);
        grid.setItemAlignmentOffset(0);
    }

    @Override
    protected void onRowViewSelected(RowPresenter.ViewHolder holder, boolean selected) {
        super.onRowViewSelected(holder, selected);
        highlightHeading(holder);
        resizeAll(grid(holder), holder);

        VerticalGridView rows = rowList(holder.view);
        if (selected && rows != null) {
            rows.post(() -> hideRowsAbove(rows));
        }
    }

    @Override
    protected void onRowViewAttachedToWindow(RowPresenter.ViewHolder holder) {
        super.onRowViewAttachedToWindow(holder);

        // A recycled row may still be hidden from its earlier place above the current one.
        ViewParent container = holder.view.getParent();
        if (container instanceof View && !(container instanceof VerticalGridView)) {
            ((View) container).setAlpha(1f);
        }
        holder.view.setAlpha(1f);

        // Rows can attach after the selection has moved, so hide again.
        VerticalGridView rows = rowList(holder.view);
        if (rows != null) {
            rows.post(() -> hideRowsAbove(rows));
        }
    }

    /** As in the official app, nothing shows above the current row. */
    private static void hideRowsAbove(VerticalGridView rows) {
        int current = rows.getSelectedPosition();

        for (int i = 0; i < rows.getChildCount(); i++) {
            View row = rows.getChildAt(i);
            row.setAlpha(rows.getChildAdapterPosition(row) < current ? 0f : 1f);
        }
    }

    private static VerticalGridView rowList(View row) {
        for (ViewParent parent = row.getParent(); parent != null; parent = parent.getParent()) {
            if (parent instanceof VerticalGridView) {
                return (VerticalGridView) parent;
            }
        }
        return null;
    }

    @Override
    protected void onBindRowViewHolder(RowPresenter.ViewHolder holder, Object item) {
        super.onBindRowViewHolder(holder, item);
        highlightHeading(holder);
    }

    /** The current row's heading is bright, the others grey. */
    private static void highlightHeading(RowPresenter.ViewHolder holder) {
        if (holder.getHeaderViewHolder() != null) {
            holder.getHeaderViewHolder().view.setAlpha(holder.isSelected() ? 1f : OTHER_HEADING_ALPHA);
        }
    }

    private void resizeAll(HorizontalGridView grid, RowPresenter.ViewHolder holder) {
        // Sizes can't change in the middle of a layout pass.
        if (grid.isComputingLayout()) {
            grid.post(() -> resizeAll(grid, holder));
            return;
        }

        for (int i = 0; i < grid.getChildCount(); i++) {
            resize(grid.getChildAt(i), holder.isSelected());
        }
    }

    private static HorizontalGridView grid(RowPresenter.ViewHolder holder) {
        return ((ViewHolder) holder).getGridView();
    }

    /** Whether the card has the current row's size. */
    public static boolean isLarge(ImageCardView card) {
        View image = card.getMainImageView();
        return image != null && image.getLayoutParams() != null
                && image.getLayoutParams().width == largeWidth(card.getContext());
    }

    private static int largeWidth(Context context) {
        return (int) (context.getResources().getDimensionPixelSize(R.dimen.dualtube_large_card_width)
                * MainUIData.instance(context).getVideoGridScale());
    }

    private static void resize(View card, boolean large) {
        if (!(card instanceof ImageCardView)) {
            return;
        }

        View image = ((ImageCardView) card).getMainImageView();
        if (image == null) {
            return;
        }

        Context context = card.getContext();
        Pair<Integer, Integer> small = GridFragmentHelper.getCardDimensPx(
                context, R.dimen.card_width, R.dimen.card_height, MainUIData.instance(context).getVideoGridScale());
        float scale = MainUIData.instance(context).getVideoGridScale();
        int largeWidth = largeWidth(context);
        int largeHeight = (int) (context.getResources().getDimensionPixelSize(R.dimen.dualtube_large_card_height) * scale);

        // Only the usual video cards: Shorts and other card shapes keep their size.
        ViewGroup.LayoutParams current = image.getLayoutParams();
        if (current.width != small.first && current.width != largeWidth) {
            return;
        }

        int width = large ? largeWidth : small.first;
        if (current.width != width) {
            ((ImageCardView) card).setMainImageDimensions(width, large ? largeHeight : small.second);
        }
    }
}
