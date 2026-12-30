package com.rppresets;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ResourcePackPresetsClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("resource-pack-presets");

    @Override
    public void onInitializeClient() {
        LOGGER.info("Resource Pack Presets loaded");
    }
}
