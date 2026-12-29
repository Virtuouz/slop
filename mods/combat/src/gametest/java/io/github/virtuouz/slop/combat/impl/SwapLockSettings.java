package io.github.virtuouz.slop.combat.impl;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.config.ConfigFile;
import java.nio.file.Path;

/** Only the opt-in batch uses this setting. Never write the server's file. */
public final class SwapLockSettings {
    private static ConfigFile<CombatConfig> original;

    private SwapLockSettings() {}

    public static void enable() {
        original = CombatConfig.file;
        JsonObject json = new JsonObject();
        json.addProperty("lock_abilities_on_swap", true);
        CombatConfig locked = CombatConfig.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        CombatConfig.file =
                new ConfigFile<>("slop_combat", Path.of("unused.json"), CombatConfig.CODEC, locked);
    }

    public static void restore() {
        CombatConfig.file = original;
    }
}
