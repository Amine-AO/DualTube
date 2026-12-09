package net.umnia.dualtube;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The official app's on-screen keyboard: a grid of letters, driven by the remote. */
final class SearchKeyboard extends LinearLayout {
    interface Listener {
        void onText(String text);
        void onDelete();
        void onClear();
        void onSearch();
        /** Down from the bottom row. */
        void onLeaveDown();
    }

    private static final int LIGHT = Color.parseColor("#F1F1F1");
    private static final int DARK = Color.parseColor("#0F0F0F");
    private static final int LETTER = Color.parseColor("#AAAAAA");
    private static final int SURFACE = Color.parseColor("#272727");
    private static final int COLUMNS = 7;
    private static final int CELL_DP = 33;
    private static final int SMALL_CELL_DP = 27;

    private static final String[] LANGUAGES = {"EN", "DE", "AR"};
    private static final String[] LETTERS = {
            "ABCDEFGHIJKLMNOPQRSTUVWXYZ-'",
            "ABCDEFGHIJKLMNOPQRSTUVWXYZÄÖÜß-'",
            "ابتثجحخدذرزسشصضطظعغفقكلمنهويةىءأ"
    };
    private static final String SYMBOLS = "1234567890&#()[]@!?:;.,_+=/$%\"";

    private final Listener mListener;
    private int mLanguage;
    private int mRowDp = CELL_DP;
    private boolean mSymbols;
    private View mFirstKey;
    private View mSearchKey;

    SearchKeyboard(Context context, Listener listener) {
        super(context);
        mListener = listener;
        setOrientation(VERTICAL);
        build();
    }

    void focusFirstKey() {
        mFirstKey.requestFocus();
    }

    /** Where the selector comes back to from the results. */
    void focusSearchKey() {
        mSearchKey.requestFocus();
    }

    private void build() {
        removeAllViews();

        String characters = mSymbols ? SYMBOLS : LETTERS[mLanguage];
        int rows = (characters.length() + COLUMNS - 1) / COLUMNS;

        // A fifth row must not push the keyboard into the suggestions below.
        mRowDp = rows > 4 ? SMALL_CELL_DP : CELL_DP;
        boolean rightToLeft = !mSymbols && "AR".equals(LANGUAGES[mLanguage]);

        for (int row = 0; row < rows; row++) {
            LinearLayout line = new LinearLayout(getContext());
            line.setBaselineAligned(false); // the smaller side labels would drop and be cut off

            for (int column = 0; column < COLUMNS; column++) {
                int index = row * COLUMNS + (rightToLeft ? COLUMNS - 1 - column : column);
                if (index < characters.length()) {
                    String character = String.valueOf(characters.charAt(index));
                    // Typed in lower case, as the official keyboard's capitals are only the look.
                    View key = key(character, 18, () -> mListener.onText(character.toLowerCase(java.util.Locale.ROOT)));
                    line.addView(key, cell(CELL_DP, 0));
                    if (index == 0) {
                        mFirstKey = key;
                    }
                } else {
                    line.addView(new View(getContext()), cell(CELL_DP, 0));
                }
            }

            line.addView(side(row), cell(48, 11));
            addView(line);
        }

        LinearLayout bottom = new LinearLayout(getContext());
        View space = button(com.liskovsoft.smartyoutubetv2.tv.R.string.dualtube_key_space, () -> mListener.onText(" "));
        View clear = button(com.liskovsoft.smartyoutubetv2.tv.R.string.dualtube_key_clear, mListener::onClear);
        mSearchKey = button(com.liskovsoft.smartyoutubetv2.tv.R.string.dualtube_key_search, mListener::onSearch);

        for (View view : new View[] {space, clear, mSearchKey}) {
            LayoutParams params = new LayoutParams(dp(66), dp(27));
            params.setMarginStart(view == space ? dp(10) : dp(6));
            params.topMargin = dp(3);
            view.setOnKeyListener((v, keyCode, event) -> {
                if (keyCode != KeyEvent.KEYCODE_DPAD_DOWN) {
                    return false;
                }
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    mListener.onLeaveDown();
                }
                return true;
            });
            bottom.addView(view, params);
        }

        addView(bottom);
    }

    /** The column right of the letters: delete, numbers and symbols, language. */
    private View side(int row) {
        if (row == 0) {
            return key("⌫", 18, mListener::onDelete);
        }
        if (row == 1) {
            return key(mSymbols ? "ABC" : "&123", 13, () -> {
                mSymbols = !mSymbols;
                rebuild(1);
            });
        }
        if (row == 2) {
            return key(LANGUAGES[mLanguage], 13, () -> {
                mLanguage = (mLanguage + 1) % LANGUAGES.length;
                mSymbols = false;
                rebuild(2);
            });
        }
        return new View(getContext());
    }

    /** Redraws the keys and keeps the selector on the side key that was pressed. */
    private void rebuild(int sideRow) {
        build();
        ViewGroup line = (ViewGroup) getChildAt(sideRow);
        line.getChildAt(COLUMNS).requestFocus();
    }

    private TextView key(String label, int sizeSp, Runnable action) {
        TextView key = new TextView(getContext());
        key.setText(label);
        key.setTextSize(sizeSp);
        key.setGravity(Gravity.CENTER);
        key.setFocusable(true);
        key.setOnClickListener(v -> action.run());
        paint(key, Color.TRANSPARENT);
        key.setOnFocusChangeListener((v, focused) -> paint(key, Color.TRANSPARENT));
        return key;
    }

    private TextView button(int label, Runnable action) {
        TextView button = key(getContext().getString(label), 12, action);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        paint(button, SURFACE);
        button.setOnFocusChangeListener((v, focused) -> paint(button, SURFACE));
        return button;
    }

    private void paint(TextView key, int resting) {
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(6));
        background.setColor(key.isFocused() ? LIGHT : resting);
        key.setBackground(background);
        key.setTextColor(key.isFocused() ? DARK : LETTER);
    }

    private LayoutParams cell(int widthDp, int startDp) {
        LayoutParams params = new LayoutParams(dp(widthDp), dp(mRowDp));
        params.setMarginStart(dp(startDp));
        return params;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
