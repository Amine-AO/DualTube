package net.umnia.dualtube;

import android.content.Context;

import androidx.leanback.widget.Action;

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.VideoPlayerGlue;

import java.util.List;

/**
 * The captions panel as the official app has it: Off and the tracks, one of them ticked.
 * Translation takes the place of "Auto-translated", and SmartTube's own menu, with the
 * text styles, is behind "Caption style".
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

        List<DualSubController.Choice> targets = lines.targetChoices();
        if (!targets.isEmpty()) {
            String title = context.getString(R.string.dualtube_panel_translate);
            dialog.appendSingleButton(PanelDecor.add(UiOptionItem.from(title, option -> {
                for (DualSubController.Choice target : targets) {
                    dialog.appendSingleSwitch(PanelDecor.choice(UiOptionItem.from(target.getTitle(), chosen -> {
                        target.select();
                        PanelDecor.choiceMade();
                    }, target.isChosen()), target::isChosen));
                }
                dialog.showDialog(title);
            }), null, () -> {
                for (DualSubController.Choice target : targets) {
                    if (target.isChosen()) {
                        return target.getTitle();
                    }
                }
                return null;
            }));
        }

        lines.appendMenuEntry(dialog);
        String style = context.getString(R.string.dualtube_panel_caption_style);
        dialog.appendSingleButton(UiOptionItem.from(style, option -> glue.onActionLongClicked(action)));

        dialog.showDialog(context.getString(R.string.dualtube_player_captions));
    }
}
