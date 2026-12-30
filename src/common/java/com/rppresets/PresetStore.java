package com.rppresets;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Persists exactly three preset slots (null = empty) as JSON in the config folder,
 * plus the slot that was applied (or saved) last.
 */
public final class PresetStore {
    public static final Logger LOGGER = LoggerFactory.getLogger("resource-pack-presets");
    public static final int MAX_PRESETS = 3;

    /** No slot is currently selected (custom / unsaved state). */
    public static final int NO_ACTIVE_SLOT = -1;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("resource-pack-presets.json");

    private PresetStore() {
    }

    /** The three slots plus the last applied slot (-1 when unknown). */
    public record State(Preset[] slots, int active) {
    }

    /** Loads the three slots; missing or corrupt data yields empty (null) slots. */
    public static State load() {
        Preset[] slots = new Preset[MAX_PRESETS];
        int active = NO_ACTIVE_SLOT;
        if (!Files.isRegularFile(FILE)) {
            return new State(slots, active);
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray array = root.getAsJsonArray("presets");
            if (array != null) {
                for (int i = 0; i < Math.min(array.size(), MAX_PRESETS); i++) {
                    JsonElement element = array.get(i);
                    if (element == null || element.isJsonNull()) {
                        continue;
                    }
                    JsonArray packArray = element.getAsJsonObject().getAsJsonArray("packs");
                    if (packArray == null) {
                        continue;
                    }
                    List<String> packs = new ArrayList<>();
                    packArray.forEach(pack -> packs.add(pack.getAsString()));
                    slots[i] = new Preset(List.copyOf(packs));
                }
            }
            JsonElement activeElement = root.get("active");
            if (activeElement != null && activeElement.isJsonPrimitive()) {
                int candidate = activeElement.getAsInt();
                // Only trust it if that slot still holds a preset.
                if (candidate >= 0 && candidate < MAX_PRESETS && slots[candidate] != null) {
                    active = candidate;
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to read {}, starting with empty presets", FILE, e);
            return new State(new Preset[MAX_PRESETS], NO_ACTIVE_SLOT);
        }
        return new State(slots, active);
    }

    public static void save(Preset[] slots, int active) {
        JsonObject root = new JsonObject();
        JsonArray array = new JsonArray();
        for (Preset preset : slots) {
            if (preset == null) {
                array.add(JsonNull.INSTANCE);
                continue;
            }
            JsonObject obj = new JsonObject();
            JsonArray packs = new JsonArray();
            preset.packs().forEach(packs::add);
            obj.add("packs", packs);
            array.add(obj);
        }
        root.add("presets", array);
        root.addProperty("active", active >= 0 && active < MAX_PRESETS ? active : NO_ACTIVE_SLOT);
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.error("Failed to write {}", FILE, e);
        }
    }
}
