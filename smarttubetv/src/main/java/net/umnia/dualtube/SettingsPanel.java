package net.umnia.dualtube;

import android.content.Context;

import androidx.core.content.ContextCompat;
import androidx.leanback.widget.Action;

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.playback.other.VideoPlayerGlue;

import java.util.List;

/**
 * The gear's panel: quality, captions, audio, speed and repeat as the official app has them,
 * then SmartTube's own buttons that the row has no place for.
 */
final class SettingsPanel {
    private static int sModeBeforeRepeat = PlayerConstants.PLAYBACK_MODE_ALL;

    private final Context mContext;
    private final VideoPlayerGlue mGlue;
    private final AppDialogPresenter mDialog;
    private final PlaybackView mPlayer;

    private SettingsPanel(Context context, VideoPlayerGlue glue) {
        mContext = context;
        mGlue = glue;
        mDialog = AppDialogPresenter.instance(context);
        mPlayer = PlaybackPresenter.instance(context).getView();
    }

    static void show(Context context, VideoPlayerGlue glue, List<Action> others) {
        new SettingsPanel(context, glue).show(others);
    }

    private void show(List<Action> others) {
        if (mPlayer == null) {
            return;
        }

        formats(R.string.dualtube_panel_quality, R.drawable.dualtube_panel_quality, true);
        captions();
        formats(R.string.dualtube_panel_audio, R.drawable.dualtube_panel_audio, false);
        speed();
        repeat();

        for (Action action : others) {
            int id = (int) action.getId();
            if (id == R.id.action_video_speed || id == R.id.action_repeat) {
                continue; // above
            }
            mDialog.appendSingleButton(PanelDecor.add(UiOptionItem.from(action.getLabel1(), option -> {
                if (id != R.id.lb_control_high_quality && id != R.id.action_playback_queue
                        && id != R.id.action_video_zoom && id != R.id.action_seek_interval) {
                    mDialog.closeDialog(); // these act on the player itself
                }
                mGlue.onActionClicked(action);
            }), action.getIcon(), null));
        }

        mDialog.showDialog(mContext.getString(R.string.dualtube_player_settings));
    }

    /** Quality or audio: the current one on the row, the list behind it. */
    private void formats(int titleRes, int iconRes, boolean video) {
        String title = mContext.getString(titleRes);
        PanelDecor.Value current = () -> {
            FormatItem format = video ? mPlayer.getVideoFormat() : mPlayer.getAudioFormat();
            return format == null ? null : format.getTitle();
        };

        mDialog.appendSingleButton(PanelDecor.add(UiOptionItem.from(title, option -> {
            List<FormatItem> formats = video ? mPlayer.getVideoFormats() : mPlayer.getAudioFormats();
            if (formats == null) {
                return;
            }
            mDialog.appendRadioCategory(title, UiOptionItem.from(
                    formats, this::choose, mContext.getString(R.string.option_disabled)));
            mDialog.showDialog(title);
        }), icon(iconRes), current));
    }

    /** What SmartTube's own quality list does with a choice. */
    private void choose(OptionItem option) {
        FormatItem format = UiOptionItem.toFormat(option);
        PlayerData data = PlayerData.instance(mContext);
        mPlayer.setFormat(format);

        if (format.getType() == FormatItem.TYPE_VIDEO && data.getFormat(FormatItem.TYPE_VIDEO).isPreset()) {
            data.setTempVideoFormat(format);
        } else {
            data.setFormat(format);
        }

        if (!mPlayer.containsMedia()) {
            mPlayer.reloadPlayback();
        }
    }

    private void captions() {
        Action action = mGlue.getAction(R.id.lb_control_closed_captioning);
        if (action == null) {
            return;
        }

        String title = mContext.getString(R.string.dualtube_player_captions);
        PanelDecor.Value current = () -> {
            DualSubController lines = PlaybackPresenter.instance(mContext).getController(DualSubController.class);
            Boolean on = lines.captionsState();
            boolean shown = on != null ? on : mGlue.getButtonState(R.id.lb_control_closed_captioning) == 1;
            return mContext.getString(shown ? R.string.dualtube_panel_on : R.string.dualtube_panel_off);
        };
        mDialog.appendSingleButton(PanelDecor.add(UiOptionItem.from(title, option -> CaptionsPanel.show(mContext, mGlue)),
                icon(R.drawable.dualtube_panel_captions), current));
    }

    private void speed() {
        Action action = mGlue.getAction(R.id.action_video_speed);
        if (action == null) {
            return;
        }

        String title = mContext.getString(R.string.dualtube_panel_speed);
        PanelDecor.Value current = () -> {
            float speed = mPlayer.getSpeed();
            if (Math.abs(speed - 1) < 0.001f) {
                return mContext.getString(R.string.dualtube_panel_normal);
            }
            return String.valueOf(Math.round(speed * 100) / 100f) + "\u00d7";
        };
        // The long press is the one with the list.
        mDialog.appendSingleButton(PanelDecor.add(UiOptionItem.from(title, option -> mGlue.onActionLongClicked(action)),
                icon(R.drawable.dualtube_panel_speed), current));
    }

    private void repeat() {
        if (mGlue.getAction(R.id.action_repeat) == null) {
            return;
        }

        PlayerData data = PlayerData.instance(mContext);
        mDialog.appendSingleSwitch(PanelDecor.add(UiOptionItem.from(
                mContext.getString(R.string.dualtube_panel_repeat), option -> {
                    int mode = data.getPlaybackMode();
                    if (option.isSelected() && mode != PlayerConstants.PLAYBACK_MODE_ONE) {
                        sModeBeforeRepeat = mode;
                    }
                    int next = option.isSelected() ? PlayerConstants.PLAYBACK_MODE_ONE : sModeBeforeRepeat;
                    data.setPlaybackMode(next);
                    mPlayer.setButtonState(R.id.action_repeat, next);
                }, data.getPlaybackMode() == PlayerConstants.PLAYBACK_MODE_ONE),
                icon(R.drawable.dualtube_panel_repeat), null));
    }

    private android.graphics.drawable.Drawable icon(int resId) {
        return ContextCompat.getDrawable(mContext, resId);
    }
}
