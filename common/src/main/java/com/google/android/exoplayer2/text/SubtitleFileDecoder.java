package com.google.android.exoplayer2.text;

/**
 * Decodes a whole subtitle file at once. Lives in ExoPlayer's package because
 * {@link SimpleSubtitleDecoder#decode} is protected.
 */
public final class SubtitleFileDecoder {
    private SubtitleFileDecoder() {}

    public static Subtitle decode(SimpleSubtitleDecoder decoder, byte[] data) throws SubtitleDecoderException {
        return decoder.decode(data, data.length, false);
    }
}
