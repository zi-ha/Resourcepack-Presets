package com.rppresets.compat;

import net.minecraft.resource.ResourcePackProfile;

/**
 * Version-sensitive bits of {@link ResourcePackProfile}, isolated so the mixin itself
 * stays version agnostic.
 *
 * <p><b>1.20.5 and newer.</b> Both {@code isPinned()} and {@code isRequired()} exist.
 */
public final class PackCompat {

    private PackCompat() {
    }

    /**
     * True when the player cannot control this pack: it is pinned to a fixed position
     * and/or the game insists it stays enabled. Such packs must not decide whether a
     * preset matches the current selection.
     */
    public static boolean isFixed(ResourcePackProfile profile) {
        return profile.isPinned() || profile.isRequired();
    }
}
