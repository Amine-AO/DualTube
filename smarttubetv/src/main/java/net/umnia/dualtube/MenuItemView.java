package net.umnia.dualtube;

import android.content.Context;
import android.graphics.Color;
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

    public MenuItemView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // SmartTube inflates menu lines without a parent, which drops the sizes in the XML.
        super.onMeasure(
                MeasureSpec.makeMeasureSpec(TopBar.dp(getContext(), WIDTH_DP), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(TopBar.dp(getContext(), HEIGHT_DP), MeasureSpec.EXACTLY));
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        paint();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        paint();
    }

    private void paint() {
        boolean focused = isFocused();
        setBackground(focused ? TopBar.rounded(getContext(), LIGHT, 8) : null);

        TextView label = findViewById(R.id.header_label);
        if (label != null) {
            label.setTextColor(focused ? DARK : LIGHT);
        }

        ImageView icon = findViewById(R.id.header_icon);
        if (icon != null) {
            // A tagged icon is a channel picture, which must not be tinted.
            if (focused && icon.getTag() == null) {
                icon.setColorFilter(DARK);
            } else {
                icon.clearColorFilter();
            }
        }
    }
}
