package net.umnia.dualtube;

import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;

import androidx.preference.CheckBoxPreference;
import androidx.preference.Preference;

import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * An icon and a second line (the current value) for a side panel row, which SmartTube's
 * dialog items have no room for.
 */
public final class PanelDecor {
    public interface Value {
        CharSequence get();
    }

    public interface Chosen {
        boolean get();
    }

    private static final class Decor {
        final Drawable mIcon;
        final Value mValue;

        Decor(Drawable icon, Value value) {
            mIcon = icon;
            mValue = value;
        }
    }

    private static final Map<OptionItem, Decor> sItems = new WeakHashMap<>();
    private static final Map<Preference, Value> sShown = new WeakHashMap<>();
    private static final Map<OptionItem, Chosen> sChoices = new WeakHashMap<>();
    private static final Map<Preference, Chosen> sTicks = new WeakHashMap<>();

    static OptionItem add(OptionItem item, Drawable icon, Value value) {
        sItems.put(item, new Decor(icon, value));
        return item;
    }

    /** A switch row that is one of several: ticked when it is the chosen one. */
    static OptionItem choice(OptionItem item, Chosen chosen) {
        sChoices.put(item, chosen);
        return item;
    }

    /** After a choice: the tick moves, once the clicked row has finished changing itself. */
    static void choiceMade() {
        new Handler(Looper.getMainLooper()).post(PanelDecor::refresh);
    }

    /** Called as SmartTube makes the row for [item]. */
    public static void apply(Preference preference, OptionItem item) {
        Chosen chosen = sChoices.get(item);
        if (chosen != null && preference instanceof CheckBoxPreference) {
            preference.setWidgetLayoutResource(R.layout.dualtube_panel_tick_widget);
            preference.setDefaultValue(chosen.get());
            sTicks.put(preference, chosen);
        }

        Decor decor = sItems.get(item);
        if (decor == null) {
            return;
        }

        preference.setIcon(decor.mIcon);
        if (decor.mValue != null) {
            sShown.put(preference, decor.mValue);
            preference.setSummary(decor.mValue.get());
        }
    }

    /** Coming back from a list, the value on its row may have changed. */
    public static void refresh() {
        for (Map.Entry<Preference, Value> row : sShown.entrySet()) {
            row.getKey().setSummary(row.getValue().get());
        }
        for (Map.Entry<Preference, Chosen> row : sTicks.entrySet()) {
            ((CheckBoxPreference) row.getKey()).setChecked(row.getValue().get());
        }
    }
}
