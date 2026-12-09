package net.umnia.dualtube;

import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.os.Build;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewParent;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A video card as the official app draws it: a rounded thumbnail with the text straight
 * on the background, and a white outline around the thumbnail of the selected one.
 */
public final class CardStyle {
    private static final int RADIUS_DP = 12;
    private static final int OUTLINE_DP = 4;
    private static final int SELECTED_TITLE_COLOR = Color.parseColor("#F1F1F1");
    private static final int MUTED_COLOR = Color.parseColor("#AAAAAA");
    private static final int TITLE_SP = 18;
    private static final int LENGTH_SP = 12;
    private static final int LENGTH_RADIUS_DP = 4;

    // SmartTube separates "channel   views   date" with several spaces; views are a bare number.
    private static final Pattern VIEWS = Pattern.compile(
            "(?<=[\\s\\u00A0]{2})\\d+(?:[.,]\\d+)?[kKmMbB]?(?=[\\s\\u00A0]{2}|$)");

    /** Marks the view count with the official app's small triangle. */
    public static CharSequence details(CharSequence text) {
        if (text == null) {
            return null;
        }

        Matcher views = VIEWS.matcher(text);
        if (!views.find()) {
            return text;
        }

        SpannableStringBuilder marked = new SpannableStringBuilder(text).insert(views.start(), "\u25B7 ");
        marked.setSpan(new RelativeSizeSpan(1.25f), views.start(), views.start() + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return marked;
    }

    public static void apply(View card, boolean selected) {
        card.setBackgroundColor(Color.TRANSPARENT);

        View info = card.findViewById(R.id.info_field);
        if (info != null) {
            info.setBackgroundColor(Color.TRANSPARENT);
            info.setPadding(0, info.getPaddingTop(), 0, info.getPaddingBottom()); // text lines up with the thumbnail
        }

        TextView title = card.findViewById(R.id.title_text);
        if (title != null) {
            title.setTextColor(selected ? SELECTED_TITLE_COLOR : MUTED_COLOR);
            title.setTextSize(TITLE_SP);
            title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            title.setLineSpacing(dp(title, 3), 1f);
            // A short title takes one line, so the details follow straight after it.
            title.setMinLines(1);
            title.setMaxLines(2);
        }

        TextView details = card.findViewById(R.id.content_text);
        if (details != null) {
            details.setTextColor(MUTED_COLOR);
            details.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            details.setMinLines(1);
            details.setMaxLines(1);
            details.setEllipsize(TextUtils.TruncateAt.END);
        }

        TextView length = card.findViewById(R.id.extra_text_badge);
        if (length != null) {
            length.setTextSize(LENGTH_SP);
            length.setTypeface(Typeface.DEFAULT_BOLD);
            length.setPadding(dp(length, 5), dp(length, 1), dp(length, 5), dp(length, 1));
            round(length, LENGTH_RADIUS_DP);
        }

        View thumbnail = card.findViewById(R.id.main_image_wrapper);
        if (thumbnail != null && Build.VERSION.SDK_INT >= 23) {
            round(thumbnail, RADIUS_DP);
            // Drawn by the card, because the thumbnail clips anything outside itself.
            card.setForeground(selected ? new OutlineDrawable(thumbnail, dp(card, OUTLINE_DP), dp(card, RADIUS_DP)) : null);
            if (selected) {
                // Leanback rounds the whole card by clipping it; we round the thumbnail ourselves.
                card.setClipToOutline(false);
                letDrawOutside(card);
            }
        }
    }

    /** The frame lies outside the card, which the lists around it would otherwise cut off. */
    private static void letDrawOutside(View card) {
        ViewParent parent = card.getParent();
        for (int level = 0; level < 2 && parent instanceof ViewGroup; level++, parent = parent.getParent()) {
            ((ViewGroup) parent).setClipChildren(false);
        }
    }

    private static void round(View view, int radiusDp) {
        if (Build.VERSION.SDK_INT < 21 || view.getClipToOutline()) {
            return;
        }

        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View target, Outline outline) {
                outline.setRoundRect(0, 0, target.getWidth(), target.getHeight(), dp(target, radiusDp));
            }
        });
        view.setClipToOutline(true);
    }

    private static int dp(View view, int value) {
        return Math.round(value * view.getResources().getDisplayMetrics().density);
    }
}
