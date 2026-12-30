package com.rppresets.mixin;

import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/**
 * Exposes the selection model's internal pack list (a private final list, mutated
 * in place like the vanilla screen code does).
 *
 * <p>On 26.1+ the vanilla {@code ResourcePackOrganizer} is called
 * {@link PackSelectionModel} and its "enabled" list is {@code selected}. The list
 * is ordered top of the "selected" column first, exactly how presets store it.
 */
@Mixin(PackSelectionModel.class)
public interface PackSelectionModelAccessor {
    @Accessor("selected")
    List<Pack> rppresets$getSelectedPacks();
}
