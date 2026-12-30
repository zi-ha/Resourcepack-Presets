package com.rppresets.compat;

import net.minecraft.server.packs.repository.Pack;

/**
 * Version-sensitive bits of {@link Pack}, isolated so the mixin itself stays
 * version agnostic.
 *
 * <p><b>26.1 and newer (unobfuscated / Mojang names).</b> The old
 * {@code ResourcePackProfile} is now {@code Pack}: {@code isPinned()} became
 * {@code isFixedPosition()} and {@code isRequired()} is unchanged.
 */
public final class PackCompat {

    private PackCompat() {
    }

    /**
     * True when the player cannot control this pack: it is pinned to a fixed position
     * and/or the game insists it stays enabled. Such packs must not decide whether a
     * preset matches the current selection.
     */
    public static boolean isFixed(Pack pack) {
        return pack.isFixedPosition() || pack.isRequired();
    }
}
