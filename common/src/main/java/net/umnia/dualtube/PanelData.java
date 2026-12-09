package net.umnia.dualtube;

import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.BasePlayerController;

/**
 * Keeps what YouTube says about the playing video, for the side panels (SmartTube keeps only
 * part of it), and tells an open panel when that video goes away.
 */
public class PanelData extends BasePlayerController {
    private MediaItemMetadata mMetadata;
    private Runnable mOnGone;

    @Override
    public void onMetadata(MediaItemMetadata metadata) {
        mMetadata = metadata;
    }

    @Override
    public void onNewVideo(Video item) {
        gone();
    }

    @Override
    public void onEngineReleased() {
        gone();
    }

    public MediaItemMetadata get(Video video) {
        return mMetadata != null && video != null && video.videoId != null
                && video.videoId.equals(mMetadata.getVideoId()) ? mMetadata : null;
    }

    /** [onGone] runs once, when another video starts or the player stops. */
    public void watch(Runnable onGone) {
        mOnGone = onGone;
    }

    private void gone() {
        Runnable onGone = mOnGone;
        mOnGone = null;
        if (onGone != null) {
            onGone.run();
        }
    }
}
