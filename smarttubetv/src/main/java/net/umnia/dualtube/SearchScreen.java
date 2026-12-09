package net.umnia.dualtube;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.leanback.widget.ListRow;
import androidx.leanback.widget.ObjectAdapter;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.adapter.vineyard.TagAdapter;
import com.liskovsoft.smartyoutubetv2.tv.ui.mod.leanback.search.SearchSupportFragment;

/**
 * Gives SmartTube's search the official app's face: microphone, search bar and letter
 * keyboard above the results. SmartTube's own search bar stays, hidden, and still does
 * the work: the keyboard writes into its text field.
 */
public final class SearchScreen implements SearchKeyboard.Listener {
    private static final int LIGHT = Color.parseColor("#F1F1F1");
    private static final int DARK = Color.parseColor("#0F0F0F");
    private static final int SURFACE = Color.parseColor("#272727");
    private static final int HINT = Color.parseColor("#717171");
    private static final int TYPING_TOP_DP = 262;
    private static final int BROWSING_TOP_DP = 24;

    private final SearchSupportFragment mFragment;
    private final ViewGroup mRoot;
    private final View mResults;
    private final EditText mEditor;
    private final View mSubmit;
    private final FrameLayout mHeader;
    private final SearchKeyboard mKeyboard;

    private SearchScreen(SearchSupportFragment fragment, ViewGroup root, View bar, View results) {
        mFragment = fragment;
        mRoot = root;
        mResults = results;
        mEditor = bar.findViewById(androidx.leanback.R.id.lb_search_text_editor);
        mSubmit = bar.findViewById(R.id.lb_search_bar_search_orb);
        mHeader = new FrameLayout(root.getContext());
        mKeyboard = new SearchKeyboard(root.getContext(), this);
    }

    public static void install(View view, SearchSupportFragment fragment) {
        View bar = view.findViewById(androidx.leanback.R.id.lb_search_bar);
        View results = view.findViewById(androidx.leanback.R.id.lb_results_frame);

        if (bar == null || results == null || !(view instanceof ViewGroup)) {
            return; // not the search screen we know
        }

        new SearchScreen(fragment, (ViewGroup) view, bar, results).build(bar);
    }

    private void build(View bar) {
        Context context = mRoot.getContext();
        mRoot.setBackgroundColor(DARK);

        // SmartTube shows and hides its bar on its own, so it is the holder that is hidden.
        FrameLayout hidden = new FrameLayout(context);
        hidden.setVisibility(View.GONE);
        hidden.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        mRoot.removeView(bar);
        hidden.addView(bar);
        mRoot.addView(hidden);

        ImageView mic = circle(context, androidx.leanback.R.drawable.lb_ic_search_mic, mFragment::startRecognition);
        mHeader.addView(mic, at(78, 32, 36, 36));

        TextView pill = new TextView(context);
        pill.setTextSize(18);
        pill.setTypeface(Typeface.DEFAULT_BOLD);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(16), 0, dp(16), 0);
        pill.setSingleLine(true);
        pill.setHint(android.R.string.search_go);
        pill.setHintTextColor(HINT);
        pill.setTextColor(LIGHT);
        pill.setBackground(rounded(SURFACE, 18));
        pill.setText(mEditor.getText());
        mHeader.addView(pill, at(123, 32, 492, 36));

        ImageView settings = circle(context, R.drawable.search_bar_settings_orb, mFragment::onSearchSettingsClicked);
        mHeader.addView(settings, at(658, 32, 36, 36));

        FrameLayout.LayoutParams keyboardParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        keyboardParams.leftMargin = dp(357);
        keyboardParams.topMargin = dp(83);
        mHeader.addView(mKeyboard, keyboardParams);

        mRoot.addView(mHeader, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        mEditor.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                pill.setText(s);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        mRoot.getViewTreeObserver().addOnGlobalFocusChangeListener((before, now) -> {
            if (now != null) {
                show(isVideo(now));
            }
        });

        show(false);

        // The rows exist, and have set up their own alignment, only after this pass.
        mRoot.post(() -> {
            VerticalGridView grid = grid();
            if (grid != null) {
                grid.setOnKeyInterceptListener(this::onResultsKey);
                show(false);
            }
            mKeyboard.focusFirstKey();
        });
    }

    /** Browsing the results gives them the whole screen; typing shows the keyboard above them. */
    private void show(boolean browsing) {
        mHeader.setVisibility(browsing ? View.INVISIBLE : View.VISIBLE);

        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) mResults.getLayoutParams();
        int top = dp(browsing ? BROWSING_TOP_DP : TYPING_TOP_DP);
        if (params.topMargin != top) {
            params.topMargin = top;
            mResults.setLayoutParams(params);
        }

        VerticalGridView grid = grid();
        if (grid != null && grid.getWindowAlignmentOffset() != 0) {
            grid.setWindowAlignmentOffset(0);
        }
    }

    /** On a video, not on a suggested search: those belong with the keyboard. */
    private boolean isVideo(View focused) {
        VerticalGridView grid = grid();

        if (grid == null || !isInside(focused, mResults) || !(mFragment instanceof SearchSupportFragment.SearchResultProvider)) {
            return false;
        }

        RecyclerView.ViewHolder line = grid.findContainingViewHolder(focused);
        ObjectAdapter rows = ((SearchSupportFragment.SearchResultProvider) mFragment).getResultsAdapter();

        if (line == null || rows == null || line.getAdapterPosition() < 0 || line.getAdapterPosition() >= rows.size()) {
            return false;
        }

        Object row = rows.get(line.getAdapterPosition());

        return row instanceof ListRow && !(((ListRow) row).getAdapter() instanceof TagAdapter);
    }

    /** Up from the first row returns to the keyboard, which is hidden and so not found by itself. */
    private boolean onResultsKey(KeyEvent event) {
        VerticalGridView grid = grid();

        if (event.getKeyCode() != KeyEvent.KEYCODE_DPAD_UP || grid == null || grid.getSelectedPosition() > 0) {
            return false;
        }

        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            show(false);
            mKeyboard.focusSearchKey();
        }

        return true;
    }

    @Override
    public void onText(String text) {
        setText(mEditor.getText() + text);
    }

    @Override
    public void onDelete() {
        String text = mEditor.getText().toString();
        if (!text.isEmpty()) {
            setText(text.substring(0, text.length() - 1));
        }
    }

    @Override
    public void onClear() {
        setText("");
    }

    @Override
    public void onSearch() {
        if (mEditor.getText().length() > 0) {
            mSubmit.performClick();
        }
    }

    @Override
    public void onLeaveDown() {
        VerticalGridView grid = grid();
        if (grid != null && grid.getAdapter() != null && grid.getAdapter().getItemCount() > 0) {
            grid.requestFocus();
        }
    }

    private void setText(String text) {
        mEditor.setText(text);
        mEditor.setSelection(mEditor.getText().length());
    }

    private VerticalGridView grid() {
        return mFragment.getRowsSupportFragment() != null ? mFragment.getRowsSupportFragment().getVerticalGridView() : null;
    }

    private static boolean isInside(View view, View container) {
        for (Object parent = view; parent instanceof View; parent = ((View) parent).getParent()) {
            if (parent == container) {
                return true;
            }
        }
        return false;
    }

    private ImageView circle(Context context, int icon, Runnable action) {
        ImageView circle = new ImageView(context);
        circle.setImageResource(icon);
        circle.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        circle.setPadding(dp(8), dp(8), dp(8), dp(8));
        circle.setFocusable(true);
        circle.setBackground(rounded(SURFACE, 18));
        circle.setColorFilter(LIGHT);
        circle.setOnFocusChangeListener((v, focused) -> {
            circle.setBackground(rounded(focused ? LIGHT : SURFACE, 18));
            circle.setColorFilter(focused ? DARK : LIGHT);
        });
        circle.setOnClickListener(v -> action.run());
        return circle;
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setCornerRadius(dp(radiusDp));
        drawable.setColor(color);
        return drawable;
    }

    private FrameLayout.LayoutParams at(int leftDp, int topDp, int widthDp, int heightDp) {
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(dp(widthDp), dp(heightDp));
        params.leftMargin = dp(leftDp);
        params.topMargin = dp(topDp);
        return params;
    }

    private int dp(int value) {
        return Math.round(value * mRoot.getResources().getDisplayMetrics().density);
    }
}
