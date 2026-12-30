package com.rppresets.mixin;

import com.rppresets.Preset;
import com.rppresets.PresetStore;
import com.rppresets.compat.PackCompat;
import com.rppresets.compat.WidgetCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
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
 * <p>26.1+ (unobfuscated, Mojang names) port of the Yarn-named mixin in
 * {@code src/legacy/java}. The vanilla screen is now
 * {@link PackSelectionScreen}, the organizer is {@link PackSelectionModel} and
 * its enabled list is the private {@code selected} field. The selector always
 * shows the slot the current selection belongs to; matching ignores server
 * packs, missing packs and fixed/required packs, tolerates a different order,
 * remembers the last applied slot as tie-breaker and reports a custom state
 * instead of guessing.
 */
@Mixin(PackSelectionScreen.class)
public abstract class PackScreenMixin extends Screen {
    @Shadow
    @Final
    private PackSelectionModel model;

    @Unique
    private CycleButton<Integer> rppresets$presetCycle;

    @Unique
    private Button rppresets$saveButton;

    @Unique
    private Button rppresets$applyButton;

    @Unique
    private Preset[] rppresets$slots;

    /** Slot that was applied/saved last, or {@link PresetStore#NO_ACTIVE_SLOT}. */
    @Unique
    private int rppresets$activeSlot = PresetStore.NO_ACTIVE_SLOT;

    protected PackScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init()V", at = @At("TAIL"))
    private void rppresets$addPresetControls(CallbackInfo ci) {
        PresetStore.State state = PresetStore.load();
        this.rppresets$slots = state.slots();
        this.rppresets$activeSlot = state.active();

        // The header's own content (title, drop hint, search box) is centered,
        // so the right side of the header is free. Stack the selector above the
        // two buttons, right-aligned. The selector row and the button row
        // (58px + 4px gap + 58px = 120px) share the same left/right edges.
        // Positions are applied in rppresets$layoutControls(), which also runs
        // on resize (26.x no longer rebuilds the screen when the window changes).
        this.rppresets$presetCycle = WidgetCompat.presetCycle(
                this::rppresets$slotLabel,
                this.rppresets$detectCurrentSlot(),
                List.of(0, 1, 2),
                0, 3, 120, 20,
                (button, value) -> this.rppresets$updateButtons());
        this.rppresets$saveButton = Button.builder(
                        Component.translatable("resource-pack-presets.save"), button -> this.rppresets$save())
                .bounds(0, 25, 58, 20)
                .build();
        this.rppresets$applyButton = Button.builder(
                        Component.translatable("resource-pack-presets.apply"), button -> this.rppresets$apply())
                .bounds(0, 25, 58, 20)
                .build();
        this.addRenderableWidget(this.rppresets$presetCycle);
        this.addRenderableWidget(this.rppresets$saveButton);
        this.addRenderableWidget(this.rppresets$applyButton);
        this.rppresets$layoutControls();
        this.rppresets$updateButtons();
    }

    /**
     * Keeps the three controls pinned to the top-right of the screen. In 26.x
     * {@code Screen#init(int, int)} runs {@code init()} only once and then calls
     * {@code repositionElements()} on every resize, so the absolute coordinates
     * have to be refreshed there as well.
     */
    @Inject(method = "repositionElements", at = @At("TAIL"))
    private void rppresets$repositionControls(CallbackInfo ci) {
        this.rppresets$layoutControls();
    }

    @Unique
    private void rppresets$layoutControls() {
        int right = this.width - 8;
        if (this.rppresets$presetCycle != null) {
            this.rppresets$presetCycle.setX(right - 120);
            this.rppresets$presetCycle.setY(3);
        }
        if (this.rppresets$saveButton != null) {
            this.rppresets$saveButton.setX(right - 120);
            this.rppresets$saveButton.setY(25);
        }
        if (this.rppresets$applyButton != null) {
            this.rppresets$applyButton.setX(right - 58);
            this.rppresets$applyButton.setY(25);
        }
    }

    /**
     * Keeps the selector honest while the screen is open: whenever the game
     * rebuilds its pack lists (enable/disable, move up/down, reload), the shown
     * slot is recomputed. Runs once during init too, before the widgets exist.
     *
     * <p>The handler deliberately declares no target arguments — Mixin passes
     * only what the handler asks for — and {@code require = 0} keeps this purely
     * cosmetic hook from ever taking the game down if a future version moves it.
     */
    @Inject(method = "populateLists", at = @At("TAIL"), require = 0)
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
        this.rppresets$selectedPacks().forEach(pack -> ids.add(pack.getId()));
        return ids;
    }

    @Unique
    private List<Pack> rppresets$selectedPacks() {
        return ((PackSelectionModelAccessor) (Object) this.model).rppresets$getSelectedPacks();
    }

    /**
     * Drops every pack that must not decide whether a preset matches:
     * <ul>
     *   <li>packs the repository does not know right now — a pack deleted from disk, or a
     *       server resource pack that only exists while connected to that server;</li>
     *   <li>always-on / pinned packs (vanilla, fabric, ...) the player cannot reorder;</li>
     *   <li>server resource packs, whose ids are session scoped.</li>
     * </ul>
     * Without this, a single absent pack makes every preset fail to match and the
     * selector falls back to "preset 1".
     */
    @Unique
    private List<String> rppresets$userPacks(List<String> ids) {
        PackRepository repository = this.minecraft != null ? this.minecraft.getResourcePackRepository() : null;
        List<String> result = new ArrayList<>(ids.size());
        for (String id : ids) {
            // Server packs come and go with the connection; they are never part of
            // a preset's identity.
            if (id.startsWith("server/")) {
                continue;
            }
            Pack pack = repository != null ? repository.getPack(id) : null;
            if (repository != null && pack == null) {
                // Not loaded right now: deleted from disk, or a server pack from a
                // session that has ended. Applying still skips it, so keeping the id
                // in the preset is harmless — it just must not break matching.
                continue;
            }
            if (pack != null && PackCompat.isFixed(pack)) {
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
    private Component rppresets$slotLabel(Integer slot) {
        if (slot == null || slot < 0 || slot >= this.rppresets$slots.length) {
            return Component.translatable("resource-pack-presets.slot.custom");
        }
        Preset preset = this.rppresets$slots[slot];
        if (preset == null) {
            return Component.translatable("resource-pack-presets.slot.empty", slot + 1);
        }
        // Count only the packs that are actually part of this preset's identity, so
        // the number on the button matches what the list really holds right now.
        return Component.translatable("resource-pack-presets.slot.packs", slot + 1,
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
        PackRepository repository = this.minecraft.getResourcePackRepository();

        // Rebuild the "selected" list in the preset's exact on-screen order,
        // skipping ids that no longer exist. Pinned packs (vanilla, fabric...)
        // must always stay enabled, so re-append any that are missing.
        List<Pack> enabled = new ArrayList<>();
        for (String id : preset.packs()) {
            Pack pack = repository.getPack(id);
            if (pack != null && !enabled.contains(pack)) {
                enabled.add(pack);
            }
        }
        for (Pack pack : repository.getSelectedPacks()) {
            if (pack.isFixedPosition() && !enabled.contains(pack)) {
                enabled.add(pack);
            }
        }

        List<Pack> enabledList = this.rppresets$selectedPacks();
        enabledList.clear();
        enabledList.addAll(enabled);
        this.rppresets$activeSlot = slot;

        // Deliberately NOT rewriting the slot with what the screen now shows: a
        // missing pack (deleted, or a server pack from an ended session) would be
        // erased from the preset for good, and the tolerant matching above already
        // handles the difference.
        PresetStore.save(this.rppresets$slots, this.rppresets$activeSlot);

        // Run the exact vanilla "Done" flow: commit the selection back to the
        // repository, let the owning screen refresh options/reload resources and
        // switch back to its parent screen, and close the folder watcher.
        this.onClose();
    }
}
