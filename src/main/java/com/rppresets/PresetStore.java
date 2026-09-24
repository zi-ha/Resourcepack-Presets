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
 * Persists exactly three preset slots (null = empty) as JSON in the config folder.
 */
public final class PresetStore {
    public static final Logger LOGGER = LoggerFactory.getLogger("resource-pack-presets");
    public static final int MAX_PRESETS = 3;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("resource-pack-presets.json");

    private PresetStore() {
    }

    /** Loads the three slots; missing or corrupt data yields empty (null) slots. */
    public static Preset[] load() {
        Preset[] slots = new Preset[MAX_PRESETS];
        if (!Files.isRegularFile(FILE)) {
            return slots;
        }
        try {
            String text = Files.readString(FILE, StandardCharsets.UTF_8);
            JsonArray array = JsonParser.parseString(text)
                    .getAsJsonObject()
                    .getAsJsonArray("presets");
            for (int i = 0; i < Math.min(array.size(), MAX_PRESETS); i++) {
                JsonElement element = array.get(i);
                if (element == null || element.isJsonNull()) {
                    continue;
                }
                List<String> packs = new ArrayList<>();
                element.getAsJsonObject().getAsJsonArray("packs").forEach(pack -> packs.add(pack.getAsString()));
                slots[i] = new Preset(List.copyOf(packs));
            }
        } catch (Exception e) {
            LOGGER.error("Failed to read {}, starting with empty presets", FILE, e);
        }
        return slots;
    }

    public static void save(Preset[] slots) {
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
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.error("Failed to write {}", FILE, e);
        }
    }
}
