package net.umnia.dualtube;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.InsetDrawable;
import android.util.AttributeSet;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.tv.R;

/** A line of the opened menu: the focused one is a white pill with dark text. */
public class MenuItemView extends LinearLayout {
    private static final int WIDTH_DP = 222;
    private static final int HEIGHT_DP = 39;
    private static final int LIGHT = Color.parseColor("#F1F1F1");
    private static final int DARK = Color.parseColor("#0F0F0F");
    private static final int LINE = Color.parseColor("#3F3F3F");
    private static final int GROUP_GAP_DP = 19;

    private final Paint mLine = new Paint();
    private boolean mStartsGroup;
    private boolean mIsHome;
    private boolean mAboutToFocus;

    public MenuItemView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mLine.setColor(LINE);
    }

    /** Leaves room above for the line that separates the two groups of sections. */
    void setStartsGroup(boolean startsGroup) {
        mStartsGroup = startsGroup;
        setPaddingRelative(getPaddingStart(), startsGroup ? TopBar.dp(getContext(), GROUP_GAP_DP) : 0, getPaddingEnd(), 0);
        setWillNotDraw(!startsGroup);
        requestLayout();
        paint();
    }

    void setHome(boolean home) {
        mIsHome = home;
    }

    /** For the opening motion: the group's line, and lines the shut rail has no icon for, fade in. */
    void reveal(float line, float content) {
        mLine.setAlpha((int) (255 * line));
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).setAlpha(content);
        }
        invalidate();
    }

    /** Highlights the line while the menu opens: the focus only arrives afterwards. */
    void setAboutToFocus(boolean aboutToFocus) {
        if (mAboutToFocus != aboutToFocus) {
            mAboutToFocus = aboutToFocus;
            paint();
        }
    }

    boolean startsGroup() {
        return mStartsGroup;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (mStartsGroup) {
            float middle = TopBar.dp(getContext(), GROUP_GAP_DP) / 2f;
            canvas.drawRect(0, middle - 1.5f, getWidth(), middle + 1.5f, mLine);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // SmartTube inflates menu lines without a parent, which drops the sizes in the XML.
        super.onMeasure(
                MeasureSpec.makeMeasureSpec(TopBar.dp(getContext(), WIDTH_DP), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(TopBar.dp(getContext(), HEIGHT_DP) + getPaddingTop(), MeasureSpec.EXACTLY));
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        if (isFocused()) {
            mAboutToFocus = false; // the real thing from here on
        }
        paint();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        paint();
    }

    private void paint() {
        boolean focused = isFocused() || mAboutToFocus;
        // Setting a background resets the padding, so put it back.
        int start = getPaddingStart();
        int top = getPaddingTop();
        setBackground(focused ? new InsetDrawable(TopBar.rounded(getContext(), LIGHT, 8), 0, top, 0, 0) : null);
        setPaddingRelative(start, top, 0, 0);

        TextView label = findViewById(R.id.header_label);
        if (label != null) {
            label.setTextColor(focused ? DARK : LIGHT);
        }

        ImageView icon = findViewById(R.id.header_icon);
        if (icon != null) {
            // As in the official app, the highlighted Home icon is filled in.
            if (mIsHome) {
                icon.setImageResource(focused ? R.drawable.dualtube_nav_home_current : R.drawable.dualtube_nav_home);
            }

            // A tagged icon is a channel picture, which must not be tinted.
            if (focused && icon.getTag() == null) {
                icon.setColorFilter(DARK);
            } else {
                icon.clearColorFilter();
            }
        }
    }
}
