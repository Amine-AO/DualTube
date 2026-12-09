package net.umnia.dualtube;

import android.content.Context;
import android.util.Pair;

import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter;

/** The cards of the player's suggestion grid: three fill the screen. */
public class GridCardPresenter extends VideoCardPresenter {
    @Override
    protected Pair<Integer, Integer> getCardDimensPx(Context context) {
        return new Pair<>(TopBar.dp(context, 276), TopBar.dp(context, 155));
    }
}
