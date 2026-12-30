package com.rppresets.compat;

import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Builds the preset selector, hiding the fact that the cycling button changed
 * shape between the obfuscated and unobfuscated lines.
 *
 * <p><b>26.1 and newer (unobfuscated / Mojang names).</b> The widget is
 * {@code CycleButton}; {@code values()} is {@code withValues()},
 * {@code omitKeyText()} is {@code displayOnlyValue()} and {@code build(...)} is
 * {@code create(...)}. The initial value is passed straight to {@code builder}.
 * From 26.4 a {@code CycleButton} extends {@code AbstractCycleButton} and its
 * change callback receives the abstract base type, so the callback parameter is
 * cast back to {@code CycleButton} (a no-op on 26.1-26.3).
 */
public final class WidgetCompat {

    private WidgetCompat() {
    }

    public static CycleButton<Integer> presetCycle(
            Function<Integer, Component> valueToText,
            int initialValue,
            List<Integer> values,
            int x, int y, int width, int height,
            BiConsumer<CycleButton<Integer>, Integer> onValueChange) {

        // `initialValue` may legitimately be outside `values` (the "custom" state);
        // the widget keeps it until the next click.
        return CycleButton.<Integer>builder(valueToText, initialValue)
                .withValues(values)
                .displayOnlyValue()
                .create(x, y, width, height, Component.empty(),
                        (button, value) -> onValueChange.accept((CycleButton<Integer>) button, value));
    }
}
