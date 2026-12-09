package net.umnia.dualtube;

import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

/** The progress bar's colours: white, and red towards a white knob while it is selected. */
public final class BarStyle {
    private static final int WHITE = Color.parseColor("#F1F1F1");
    private static final int RED = Color.parseColor("#FF0033");
    private static final int PINK = Color.parseColor("#FF2791");
    private static final int TRACK = Color.parseColor("#80FFFFFF");
    private static final int BUFFERED = Color.parseColor("#33FFFFFF");
    private static final int FADE_DP = 40;

    public static void apply(View bar, Paint played, Paint buffered, Paint track, Paint knob, float playedEnd) {
        track.setColor(TRACK);
        buffered.setColor(BUFFERED);
        knob.setColor(WHITE);

        if (bar.isFocused()) {
            float fade = FADE_DP * bar.getResources().getDisplayMetrics().density;
            played.setColor(RED);
            played.setShader(new LinearGradient(playedEnd - fade, 0, playedEnd, 0, RED, PINK, Shader.TileMode.CLAMP));
        } else {
            played.setShader(null);
            played.setColor(WHITE);
        }
    }
}
