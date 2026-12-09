package net.umnia.dualtube;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.AccountSelectionPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.AccountSettingsPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

import java.util.List;

/** "Who's watching", as in the official app: the accounts side by side, or watch as guest. */
public class AccountPickerActivity extends Activity {
    private static final int DARK = Color.parseColor("#0F0F0F");
    private static final int LIGHT = Color.parseColor("#F1F1F1");
    private static final int NAME = Color.parseColor("#BBBBBB");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        List<Account> accounts = YouTubeServiceManager.instance().getSignInService().getAccounts();

        if (accounts == null || accounts.isEmpty()) {
            AccountSettingsPresenter.instance(this).show(); // where signing in starts
            finish();
            return;
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {DARK, Color.parseColor("#1E0C12"), Color.parseColor("#5A0A22")}));

        FrameLayout.LayoutParams logoParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(40), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        logoParams.topMargin = dp(63);
        root.addView(TopBar.logo(this), logoParams);

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setFocusable(false);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);
        LinearLayout row = new LinearLayout(this);
        row.setPadding(dp(34), 0, dp(34), 0);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        scroll.addView(row);
        FrameLayout.LayoutParams scrollParams = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(236));
        scrollParams.topMargin = dp(165);
        root.addView(scroll, scrollParams);

        View first = null;
        View selected = null;

        for (Account account : accounts) {
            View item = item(account);
            row.addView(item, new LinearLayout.LayoutParams(dp(175), ViewGroup.LayoutParams.MATCH_PARENT));
            first = first == null ? item : first;
            selected = account.isSelected() ? item : selected;
        }

        TextView guest = guest();
        FrameLayout.LayoutParams guestParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        guestParams.topMargin = dp(456);
        root.addView(guest, guestParams);

        setContentView(root);
        (selected != null ? selected : first).requestFocus();
    }

    private View item(Account account) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER_HORIZONTAL);
        item.setFocusable(true);
        item.setClipChildren(false);

        FrameLayout picture = new FrameLayout(this);
        picture.setClipChildren(false);
        View ring = new View(this);
        ring.setBackground(ring());
        ring.setVisibility(View.INVISIBLE);
        picture.addView(ring, new FrameLayout.LayoutParams(dp(172), dp(172), Gravity.CENTER));

        ImageView image = new ImageView(this);
        picture.addView(image, new FrameLayout.LayoutParams(dp(148), dp(148), Gravity.CENTER));
        Glide.with(this).load(account.getAvatarImageUrl()).circleCrop().placeholder(circle()).into(image);
        item.addView(picture, new LinearLayout.LayoutParams(dp(175), dp(172)));

        TextView name = text(account.getName(), 18, NAME);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        item.addView(name, new LinearLayout.LayoutParams(dp(160), ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView email = text(account.getEmail(), 12, NAME);
        email.setVisibility(View.INVISIBLE);
        item.addView(email, new LinearLayout.LayoutParams(dp(170), ViewGroup.LayoutParams.WRAP_CONTENT));

        item.setOnFocusChangeListener((v, focused) -> {
            ring.setVisibility(focused ? View.VISIBLE : View.INVISIBLE);
            email.setVisibility(focused && !TextUtils.isEmpty(account.getEmail()) ? View.VISIBLE : View.INVISIBLE);
            name.setTextColor(focused ? Color.WHITE : NAME);
            image.animate().scaleX(focused ? 1.09f : 1).scaleY(focused ? 1.09f : 1).setDuration(150);
        });
        item.setOnClickListener(v -> select(account));

        return item;
    }

    private TextView guest() {
        TextView guest = text(getString(R.string.dualtube_watch_as_guest), 13, LIGHT);
        guest.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        guest.setGravity(Gravity.CENTER);
        guest.setPadding(dp(19), 0, dp(19), 0);
        guest.setFocusable(true);
        guest.setBackground(pill(Color.parseColor("#26FFFFFF")));
        guest.setOnFocusChangeListener((v, focused) -> {
            guest.setBackground(pill(focused ? LIGHT : Color.parseColor("#26FFFFFF")));
            guest.setTextColor(focused ? DARK : LIGHT);
        });
        guest.setOnClickListener(v -> select(null));
        return guest;
    }

    private void select(Account account) {
        AccountSelectionPresenter.instance(this).selectAccount(account);
        finish();
    }

    private TextView text(String value, int sizeSp, int color) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(sizeSp);
        text.setTextColor(color);
        text.setGravity(Gravity.CENTER_HORIZONTAL);
        text.setSingleLine(true);
        text.setEllipsize(TextUtils.TruncateAt.END);
        return text;
    }

    private GradientDrawable ring() {
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setStroke(dp(5), LIGHT);
        return ring;
    }

    private GradientDrawable circle() {
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(Color.parseColor("#272727"));
        return circle;
    }

    private GradientDrawable pill(int color) {
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(dp(18));
        pill.setColor(color);
        return pill;
    }

    private int dp(int value) {
        Context context = this;
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
