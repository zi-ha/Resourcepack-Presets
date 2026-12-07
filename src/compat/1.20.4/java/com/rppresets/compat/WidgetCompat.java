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
 * <p><b>1.20.4 – 1.21.10.</b> Only the single-argument
 * {@code builder(Function)} exists, so the initial value is applied afterwards with
 * {@code setValue}. {@code build(...)}, {@code values(...)} and {@code omitKeyText()}
 * are identical in every supported version.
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

        CyclingButtonWidget<Integer> button = CyclingButtonWidget.<Integer>builder(valueToText)
                .values(values)
                .omitKeyText()
                .build(x, y, width, height, Text.empty(),
                        (b, value) -> onValueChange.accept(b, value));
        // May legitimately be outside `values` (the "custom" state), which the widget
        // tolerates: it simply keeps that value until the next click.
        button.setValue(initialValue);
        return button;
    }
}
