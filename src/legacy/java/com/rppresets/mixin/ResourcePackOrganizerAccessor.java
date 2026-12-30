package com.rppresets.mixin;

import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.client.gui.screen.pack.ResourcePackOrganizer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/**
 * Exposes the organizer's internal pack lists (package-private final lists,
 * mutated in place like the vanilla screen code does).
 */
@Mixin(ResourcePackOrganizer.class)
public interface ResourcePackOrganizerAccessor {
    @Accessor("enabledPacks")
    List<ResourcePackProfile> rppresets$getEnabledPacks();
}
