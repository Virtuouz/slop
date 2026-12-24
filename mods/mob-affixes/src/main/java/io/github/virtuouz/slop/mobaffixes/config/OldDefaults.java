package io.github.virtuouz.slop.mobaffixes.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/** Brings what an older version of the mod wrote up to date, and keeps the owner's own values. */
final class OldDefaults {
    private OldDefaults() {}

    static void takeOver(JsonObject file) {
        // Only once, or weapons the owner has taken out since would come back.
        if (!(file.get("config_version") instanceof JsonPrimitive version)
                || version.getAsInt() < 3) {
            Reward.addWeapons(file);
        }
        forgetBalance(file);
    }

    /** Version 4 made the bosses tougher, and changed their weak states to go with it. */
    private static void forgetBalance(JsonObject file) {
        forget(file, 300, "tiers", "netherite", "health");
        forget(file, 600, "tiers", "nether_star", "health");
        value(file, "walking_cataclysm", "vulnerable_seconds", 8);
        value(file, "walking_cataclysm", "vulnerable_damage_multiplier", 1.75);
        value(file, "gravelord", "vulnerable_after_moves", 5);
        value(file, "gravelord", "vulnerable_enraged_after_moves", 4);
        value(file, "gravelord", "vulnerable_seconds", 6);
        value(file, "gravelord", "unburdened_back_multiplier", 2);
        value(file, "bone_sovereign", "unstrung_crack_percent", 12);
        value(file, "silk_tyrant", "vulnerable_damage_multiplier", 1.5);
        value(file, "silk_tyrant", "cocoon_heal_percent", 3);
        value(file, "silk_tyrant", "cocoon_break_percent", 8);
        value(file, "silk_tyrant", "cocoon_heal_cap_percent", 30);
        value(file, "hexmother", "curse_heal_per_mark", 0.4);
        value(file, "hexmother", "reckoning_health_step", 0.1);
        value(file, "archsummoner", "vulnerable_damage_multiplier", 1.6);
        value(file, "archsummoner", "price_heal_percent", 4);
        value(file, "archsummoner", "price_heal_cap_percent", 25);
        value(file, "archsummoner", "price_own_blood_percent", 1);
    }

    private static void value(JsonObject file, String keyword, String name, double old) {
        forget(file, old, "keywords", keyword, "values", name);
    }

    /** Drops a setting that still has its old default, so that it takes the new one. */
    private static void forget(JsonObject file, double old, String... path) {
        JsonElement at = file;
        for (int i = 0; i < path.length - 1; i++) {
            if (!(at instanceof JsonObject object)) {
                return;
            }
            at = object.get(path[i]);
        }
        String name = path[path.length - 1];
        if (at instanceof JsonObject object
                && object.get(name) instanceof JsonPrimitive value
                && value.isNumber()
                && value.getAsDouble() == old) {
            object.remove(name);
        }
    }
}
