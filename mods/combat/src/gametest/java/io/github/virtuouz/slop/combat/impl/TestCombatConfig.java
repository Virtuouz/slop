package io.github.virtuouz.slop.combat.impl;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import java.nio.file.Path;

/** Override one setting for a game test batch. Never write the server's file. */
public final class TestCombatConfig {
    private static ConfigFile<CombatConfig> original;

    private TestCombatConfig() {}

    public static void enable(String key) {
        set(key, true);
    }

    public static void set(String key, boolean value) {
        original = CombatConfig.file;
        JsonObject json = new JsonObject();
        JsonObject node = json;
        String[] parts = key.split("[.]");
        for (int i = 0; i < parts.length - 1; i++) {
            JsonObject child = new JsonObject();
            node.add(parts[i], child);
            node = child;
        }
        node.addProperty(parts[parts.length - 1], value);
        CombatConfig settings = CombatConfig.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        CombatConfig.file =
                new ConfigFile<>(
                        "slop_combat", Path.of("unused.json"), CombatConfig.CODEC, settings);
    }

    public static void restore() {
        CombatConfig.file = original;
    }
}
