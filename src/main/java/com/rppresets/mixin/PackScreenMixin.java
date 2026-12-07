package com.rppresets.mixin;

import com.rppresets.Preset;
import com.rppresets.PresetStore;
import com.rppresets.compat.PackCompat;
import com.rppresets.compat.WidgetCompat;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.gui.screen.pack.ResourcePackOrganizer;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.resource.ResourcePackManager;
import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Adds a preset selector and save/apply buttons to the top-right of the
 * vanilla resource pack screen. Purely additive: existing widgets, the layout
 * and other mods' widgets are untouched.
 *
 * <p>The selector always shows the slot the current selection belongs to. A
 * naive "compare the pack lists" check fails for reasons that have nothing to do
 * with the player: a server resource pack only exists while connected, a pack
 * deleted from disk is still in the preset, and vanilla/fabric are always on and
 * cannot be reordered. Any one of those makes the lists differ, and the old
 * fallback then claimed "preset 1". So the comparison ignores all of them,
 * tolerates a different order, remembers the slot that was applied last as a
 * tie-breaker, and reports a custom state instead of guessing when nothing
 * matches.
 */
@Mixin(PackScreen.class)
public abstract class PackScreenMixin extends Screen {
    @Shadow
    @Final
    private ResourcePackOrganizer organizer;

    @Shadow
    private void refresh() {
        throw new AssertionError();
    }

    @Unique
    private CyclingButtonWidget<Integer> rppresets$presetCycle;

    @Unique
    private ButtonWidget rppresets$saveButton;

    @Unique
    private ButtonWidget rppresets$applyButton;

    @Unique
    private Preset[] rppresets$slots;

    /** Slot that was applied/saved last, or {@link PresetStore#NO_ACTIVE_SLOT}. */
    @Unique
    private int rppresets$activeSlot = PresetStore.NO_ACTIVE_SLOT;

    protected PackScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init()V", at = @At("TAIL"))
    private void rppresets$addPresetControls(CallbackInfo ci) {
        PresetStore.State state = PresetStore.load();
        this.rppresets$slots = state.slots();
        this.rppresets$activeSlot = state.active();

        // The header's own content (title, drop hint, search box) is centered,
        // so the right side of the 45px-tall header is free. Stack the selector
        // above the two buttons, right-aligned.
        // The selector row and the button row (58px + 4px gap + 58px = 120px)
        // share the same left/right edges.
        int right = this.width - 8;
        this.rppresets$presetCycle = WidgetCompat.presetCycle(
                this::rppresets$slotLabel,
                this.rppresets$detectCurrentSlot(),
                List.of(0, 1, 2),
                right - 120, 3, 120, 20,
                (button, value) -> this.rppresets$updateButtons());
        this.rppresets$saveButton = ButtonWidget.builder(
                        Text.translatable("resource-pack-presets.save"), button -> this.rppresets$save())
                .dimensions(right - 120, 25, 58, 20)
                .build();
        this.rppresets$applyButton = ButtonWidget.builder(
                        Text.translatable("resource-pack-presets.apply"), button -> this.rppresets$apply())
                .dimensions(right - 58, 25, 58, 20)
                .build();
        this.addDrawableChild(this.rppresets$presetCycle);
        this.addDrawableChild(this.rppresets$saveButton);
        this.addDrawableChild(this.rppresets$applyButton);
        this.rppresets$updateButtons();
    }

    /**
     * Keeps the selector honest while the screen is open: whenever the game
     * rebuilds its pack lists (enable/disable, move up/down), the shown slot is
     * recomputed. Runs once during init too, before the widgets exist.
     *
     * <p>{@code updatePackLists} gained a parameter in 1.21.9, and
     * {@code ResourcePackOrganizer.AbstractPack} is private on 1.20.4, so the handler
     * deliberately declares no target arguments — Mixin passes only what the handler
     * asks for. {@code require = 0} keeps this purely cosmetic hook from ever taking
     * the game down if a future version moves it.
     */
    @Inject(method = "updatePackLists", at = @At("TAIL"), require = 0)
    private void rppresets$onPackListsUpdated(CallbackInfo ci) {
        this.rppresets$syncDisplayedSlot();
    }

    /** The slot whose saved order exactly matches the screen's current selection, or -1 if none. */
    @Unique
    private int rppresets$detectCurrentSlot() {
        List<String> current = this.rppresets$userPacks(this.rppresets$currentPacks());

        // 1) Same packs in the same order -> that slot. Prefer the last applied one
        //    when several slots hold identical content.
        Integer firstOrdered = null;
        for (int i = 0; i < this.rppresets$slots.length; i++) {
            Preset preset = this.rppresets$slots[i];
            if (preset == null) {
                continue;
            }
            if (this.rppresets$userPacks(preset.packs()).equals(current)) {
                if (i == this.rppresets$activeSlot) {
                    return i;
                }
                if (firstOrdered == null) {
                    firstOrdered = i;
                }
            }
        }
        if (firstOrdered != null) {
            return firstOrdered;
        }

        // 2) Same packs, order changed (e.g. the game re-inserted an always-on pack
        //    somewhere else) -> still that slot, unless the order belongs to another.
        List<String> sortedCurrent = new ArrayList<>(current);
        Collections.sort(sortedCurrent);
        Integer firstUnordered = null;
        for (int i = 0; i < this.rppresets$slots.length; i++) {
            Preset preset = this.rppresets$slots[i];
            if (preset == null) {
                continue;
            }
            List<String> sortedStored = new ArrayList<>(this.rppresets$userPacks(preset.packs()));
            Collections.sort(sortedStored);
            if (sortedStored.equals(sortedCurrent)) {
                if (i == this.rppresets$activeSlot) {
                    return i;
                }
                if (firstUnordered == null) {
                    firstUnordered = i;
                }
            }
        }
        if (firstUnordered != null) {
            return firstUnordered;
        }

        // Nothing saved yet: keep the familiar "preset 1 (empty)" instead of a
        // scary custom state, so "Save" stays available on a fresh install.
        for (Preset preset : this.rppresets$slots) {
            if (preset != null) {
                return PresetStore.NO_ACTIVE_SLOT;
            }
        }
        return 0;
    }

    /** The enabled pack ids in screen order (top of the "selected" list first). */
    @Unique
    private List<String> rppresets$currentPacks() {
        List<String> ids = new ArrayList<>();
        this.organizer.getEnabledPacks().forEach(pack -> ids.add(pack.getName()));
        return ids;
    }

    /**
     * Drops every pack that must not decide whether a preset matches:
     * <ul>
     *   <li>packs the manager does not know right now — a pack deleted from disk, or a
     *       server resource pack that only exists while connected to that server;</li>
     *   <li>always-on / pinned packs (vanilla, fabric, ...) the player cannot reorder;</li>
     *   <li>server resource packs, whose ids are session scoped.</li>
     * </ul>
     * Without this, a single absent pack makes every preset fail to match and the
     * selector falls back to "preset 1".
     */
    @Unique
    private List<String> rppresets$userPacks(List<String> ids) {
        ResourcePackManager manager = this.client != null ? this.client.getResourcePackManager() : null;
        List<String> result = new ArrayList<>(ids.size());
        for (String id : ids) {
            // Server packs come and go with the connection; they are never part of
            // a preset's identity.
            if (id.startsWith("server/")) {
                continue;
            }
            ResourcePackProfile profile = manager != null ? manager.getProfile(id) : null;
            if (manager != null && profile == null) {
                // Not loaded right now: deleted from disk, or a server pack from a
                // session that has ended. Applying still skips it, so keeping the id
                // in the preset is harmless — it just must not break matching.
                continue;
            }
            if (profile != null && PackCompat.isFixed(profile)) {
                continue;
            }
            result.add(id);
        }
        return result;
    }

    @Unique
    private void rppresets$syncDisplayedSlot() {
        if (this.rppresets$presetCycle == null) {
            return;
        }
        this.rppresets$showSlot(this.rppresets$detectCurrentSlot());
    }

    @Unique
    private void rppresets$showSlot(int slot) {
        if (this.rppresets$presetCycle.getValue() != slot) {
            if (slot == PresetStore.NO_ACTIVE_SLOT) {
                // Leave the cycle index on the slot before "preset 1" so the next
                // click lands on 预设 1, then show the custom label.
                this.rppresets$presetCycle.setValue(this.rppresets$slots.length - 1);
                this.rppresets$presetCycle.setValue(PresetStore.NO_ACTIVE_SLOT);
            } else {
                this.rppresets$presetCycle.setValue(slot);
            }
        }
        if (slot != PresetStore.NO_ACTIVE_SLOT) {
            this.rppresets$activeSlot = slot;
        }
        this.rppresets$updateButtons();
    }

    @Unique
    private Text rppresets$slotLabel(Integer slot) {
        if (slot == null || slot < 0 || slot >= this.rppresets$slots.length) {
            return Text.translatable("resource-pack-presets.slot.custom");
        }
        Preset preset = this.rppresets$slots[slot];
        if (preset == null) {
            return Text.translatable("resource-pack-presets.slot.empty", slot + 1);
        }
        // Count only the packs that are actually part of this preset's identity, so
        // the number on the button matches what the list really holds right now.
        return Text.translatable("resource-pack-presets.slot.packs", slot + 1,
                this.rppresets$userPacks(preset.packs()).size());
    }

    @Unique
    private void rppresets$updateButtons() {
        if (this.rppresets$presetCycle == null || this.rppresets$slots == null) {
            return;
        }
        int slot = this.rppresets$presetCycle.getValue();
        boolean isSlot = slot >= 0 && slot < this.rppresets$slots.length;
        boolean filled = isSlot && this.rppresets$slots[slot] != null;
        if (this.rppresets$saveButton != null) {
            this.rppresets$saveButton.active = isSlot;
        }
        if (this.rppresets$applyButton != null) {
            this.rppresets$applyButton.active = filled;
        }
    }

    @Unique
    private void rppresets$save() {
        int slot = this.rppresets$presetCycle.getValue();
        if (slot < 0) {
            return;
        }
        this.rppresets$slots[slot] = new Preset(List.copyOf(this.rppresets$currentPacks()));
        this.rppresets$activeSlot = slot;
        PresetStore.save(this.rppresets$slots, this.rppresets$activeSlot);
        // Re-run the label function so the pack count updates.
        this.rppresets$presetCycle.setValue(slot);
        this.rppresets$updateButtons();
    }

    @Unique
    private void rppresets$apply() {
        int slot = this.rppresets$presetCycle.getValue();
        if (slot < 0) {
            return;
        }
        Preset preset = this.rppresets$slots[slot];
        if (preset == null) {
            return;
        }
        ResourcePackManager manager = this.client.getResourcePackManager();

        // Rebuild the "selected" list in the preset's exact on-screen order,
        // skipping ids that no longer exist. Pinned packs (vanilla, fabric...)
        // must always stay enabled, so re-append any that are missing.
        List<ResourcePackProfile> enabled = new ArrayList<>();
        for (String id : preset.packs()) {
            ResourcePackProfile profile = manager.getProfile(id);
            if (profile != null && !enabled.contains(profile)) {
                enabled.add(profile);
            }
        }
        for (ResourcePackProfile profile : manager.getEnabledProfiles()) {
            if (profile.isPinned() && !enabled.contains(profile)) {
                enabled.add(profile);
            }
        }

        List<ResourcePackProfile> enabledList =
                ((ResourcePackOrganizerAccessor) (Object) this.organizer).rppresets$getEnabledPacks();
        enabledList.clear();
        enabledList.addAll(enabled);
        this.rppresets$activeSlot = slot;

        // Repaint both lists; the game normalises them here (drops packs it no
        // longer knows, re-inserts always-on ones at their own spot).
        this.refresh();

        // Deliberately NOT rewriting the slot with what the screen now shows: a
        // missing pack (deleted, or a server pack from an ended session) would be
        // erased from the preset for good, and the tolerant matching above already
        // handles the difference.
        PresetStore.save(this.rppresets$slots, this.rppresets$activeSlot);
        this.rppresets$showSlot(slot);

        // Then run the exact vanilla "Done" flow: write manager state, save
        // options and reload resources.
        this.close();
    }
}
