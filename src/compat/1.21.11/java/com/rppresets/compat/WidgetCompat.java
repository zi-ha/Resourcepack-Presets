package com.rppresets.compat;

import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Builds the preset selector, hiding the fact that
 * {@code CyclingButtonWidget.builder(...)} changed shape across versions.
 *
 * <p><b>1.21.11 and newer.</b> The single-argument {@code builder(Function)} is gone;
 * the two-argument {@code builder(Function, T)} takes the initial value directly.
 * {@code build(...)}, {@code values(...)} and {@code omitKeyText()} are identical in
 * every supported version.
 */
public final class WidgetCompat {

    private WidgetCompat() {
    }

    public static CyclingButtonWidget<Integer> presetCycle(
            Function<Integer, Text> valueToText,
            int initialValue,
            List<Integer> values,
            int x, int y, int width, int height,
            BiConsumer<CyclingButtonWidget<Integer>, Integer> onValueChange) {

        // `initialValue` may legitimately be outside `values` (the "custom" state);
        // the widget keeps it until the next click.
        return CyclingButtonWidget.<Integer>builder(valueToText, initialValue)
                .values(values)
                .omitKeyText()
                .build(x, y, width, height, Text.empty(),
                        (b, value) -> onValueChange.accept(b, value));
    }
}
