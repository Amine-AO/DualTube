package net.umnia.dualtube;

import android.content.Context;

import androidx.leanback.widget.Action;

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.VideoPlayerGlue;

import java.util.List;

/**
 * The captions panel as the official app has it: Off and the tracks, one of them ticked.
 * Below them what is DualTube's own: Translation, Show and, behind More, Appearance and
 * Subtitle details. SmartTube's own menu, with the text styles, is behind "Caption style".
 */
final class CaptionsPanel {
    static void show(Context context, VideoPlayerGlue glue) {
        Action action = glue.getAction(R.id.lb_control_closed_captioning);
        if (action == null) {
            return;
        }

        DualSubController lines = PlaybackPresenter.instance(context).getController(DualSubController.class);
        List<DualSubController.Choice> tracks = lines.captionChoices(
                context.getString(R.string.dualtube_panel_off), context.getString(R.string.dualtube_panel_auto));
        if (tracks.isEmpty()) {
            glue.onActionLongClicked(action); // nothing of ours for this video
            return;
        }

        AppDialogPresenter dialog = AppDialogPresenter.instance(context);
        for (DualSubController.Choice track : tracks) {
            dialog.appendSingleSwitch(PanelDecor.choice(UiOptionItem.from(track.getTitle(), option -> {
                track.select();
                PanelDecor.choiceMade();
            }, track.isChosen()), track::isChosen));
        }

        DualSubMenu menu = lines.menu();
        if (menu != null) {
            ChoiceStyle style = new ChoiceStyle() {
                @Override
                public OptionItem choice(OptionItem item, ChoiceStyle.Chosen chosen) {
                    return PanelDecor.choice(item, chosen::get);
                }

                @Override
                public OptionItem withValue(OptionItem item, ChoiceStyle.Value value) {
                    return PanelDecor.add(item, null, value::get);
                }

                @Override
                public void made() {
                    PanelDecor.choiceMade();
                }
            };
            dialog.appendSingleButton(PanelDecor.add(
                    UiOptionItem.from(menu.getTranslationTitle(), option -> menu.showTranslation(dialog, style)),
                    null, menu::translationSummary));
            dialog.appendSingleButton(PanelDecor.add(
                    UiOptionItem.from(menu.getDisplayTitle(), option -> menu.showDisplay(dialog, style)),
                    null, menu::displaySummary));
            if (menu.canTranslateNow()) {
                dialog.appendSingleButton(UiOptionItem.from(menu.getTranslateNowTitle(), option -> menu.translateNow()));
            }
            dialog.appendSingleButton(UiOptionItem.from(menu.getMoreTitle(), option -> {
                dialog.appendSingleButton(UiOptionItem.from(menu.getAppearanceTitle(), o -> menu.showAppearance(dialog)));
                dialog.appendSingleButton(UiOptionItem.from(menu.getDetailsTitle(), o -> menu.showDetails(dialog)));
                String style2 = context.getString(R.string.dualtube_panel_caption_style);
                dialog.appendSingleButton(UiOptionItem.from(style2, o -> glue.onActionLongClicked(action)));
                dialog.showDialog(menu.getMoreTitle());
            }));
        }

        dialog.showDialog(context.getString(R.string.dualtube_player_captions));
    }
}
