package net.umnia.dualtube;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.liskovsoft.smartyoutubetv2.tv.R;

/** A side panel row: one without a checkbox leads somewhere, so it gets an arrow. */
public class PanelRow extends LinearLayout {
    public PanelRow(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // The list reuses rows, so look each time at what this one has been given.
        ViewGroup widget = findViewById(android.R.id.widget_frame);
        View chevron = findViewById(R.id.dualtube_chevron);
        if (widget != null && chevron != null) {
            boolean hasWidget = widget.getChildCount() > 0 && widget.getVisibility() == VISIBLE;
            chevron.setVisibility(hasWidget ? GONE : VISIBLE);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }
}
