package com.rppresets.mixin;

import com.rppresets.Preset;
import com.rppresets.PresetStore;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.gui.screen.pack.ResourcePackOrganizer;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.resource.ResourcePackManager;import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Adds a preset selector and save/apply buttons to the top-right of the
 * vanilla resource pack screen. Purely additive: existing widgets, the layout
 * and other mods' widgets are untouched.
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
    private ButtonWidget rppresets$applyButton;

    @Unique
    private Preset[] rppresets$slots;

    protected PackScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init()V", at = @At("TAIL"))
    private void rppresets$addPresetControls(CallbackInfo ci) {
        this.rppresets$slots = PresetStore.load();

        // The header's own content (title, drop hint, search box) is centered,
        // so the right side of the 45px-tall header is free. Stack the selector
        // above the two buttons, right-aligned.
        // The selector row and the button row (58px + 4px gap + 58px = 120px)
        // share the same left/right edges.
        int right = this.width - 8;
        this.rppresets$presetCycle = CyclingButtonWidget.<Integer>builder(this::rppresets$slotLabel, this.rppresets$detectCurrentSlot())
                .values(0, 1, 2)
                .omitKeyText()
                .build(right - 120, 3, 120, 20, Text.empty(), (button, value) -> this.rppresets$updateButtons());
        ButtonWidget saveButton = ButtonWidget.builder(
                        Text.translatable("resource-pack-presets.save"), button -> this.rppresets$save())
                .dimensions(right - 120, 25, 58, 20)
                .build();
        this.rppresets$applyButton = ButtonWidget.builder(
                        Text.translatable("resource-pack-presets.apply"), button -> this.rppresets$apply())
                .dimensions(right - 58, 25, 58, 20)
                .build();
        this.addDrawableChild(this.rppresets$presetCycle);
        this.addDrawableChild(saveButton);
        this.addDrawableChild(this.rppresets$applyButton);
        this.rppresets$updateButtons();
    }

    /** The slot whose saved order exactly matches the screen's current selection, or 0 if none. */
    @Unique
    private int rppresets$detectCurrentSlot() {
        List<String> current = new ArrayList<>();
        this.organizer.getEnabledPacks().forEach(pack -> current.add(pack.getName()));
        for (int i = 0; i < this.rppresets$slots.length; i++) {
            Preset preset = this.rppresets$slots[i];
            if (preset != null && preset.packs().equals(current)) {
                return i;
            }
        }
        return 0;
    }

    @Unique
    private Text rppresets$slotLabel(Integer slot) {
        Preset preset = this.rppresets$slots[slot];
        if (preset == null) {
            return Text.translatable("resource-pack-presets.slot.empty", slot + 1);
        }
        return Text.translatable("resource-pack-presets.slot.packs", slot + 1, preset.packs().size());
    }

    @Unique
    private void rppresets$updateButtons() {
        this.rppresets$applyButton.active = this.rppresets$slots[this.rppresets$presetCycle.getValue()] != null;
    }

    @Unique
    private void rppresets$save() {
        List<String> ids = new ArrayList<>();
        this.organizer.getEnabledPacks().forEach(pack -> ids.add(pack.getName()));
        int slot = this.rppresets$presetCycle.getValue();
        this.rppresets$slots[slot] = new Preset(List.copyOf(ids));
        PresetStore.save(this.rppresets$slots);
        // Re-run the label function so the pack count updates.
        this.rppresets$presetCycle.setValue(slot);
        this.rppresets$updateButtons();
    }

    @Unique
    private void rppresets$apply() {
        Preset preset = this.rppresets$slots[this.rppresets$presetCycle.getValue()];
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

        // Repaint both lists, then run the exact vanilla "Done" flow:
        // write manager state, save options and reload resources.
        this.refresh();
        this.close();
    }
}
