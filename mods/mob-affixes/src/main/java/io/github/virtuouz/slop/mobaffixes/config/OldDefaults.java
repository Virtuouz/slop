package io.github.virtuouz.slop.mobaffixes.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/** Balance values that changed, so that a file that never touched them gets the new ones. */
final class OldDefaults {
    private OldDefaults() {}

    static Reward.Weapon weapon(ScoreRange score, double chance, double share) {
        var named =
                new Reward.Named(
                        ResourceLocation.parse("slop_weapons:gravemaker"), "gravelord", share);
        return new Reward.Weapon(new Reward.Wish(score, "any", Optional.of(named)), chance);
    }

    /** Version 18. Remove only the two unedited offers. */
    static void uniques(JsonObject file) {
        if (!(file.get("rewards") instanceof JsonObject rewards)) return;
        forgetWeapon(rewards, "netherite", weapon(Reward.GOOD, 0.4, 0.25));
        forgetWeapon(rewards, "nether_star", weapon(Reward.BEST, 0.4, 0.625));
    }

    private static void forgetWeapon(JsonObject rewards, String tier, Reward.Weapon old) {
        if (!(rewards.get(tier) instanceof com.google.gson.JsonArray entries)) return;
        for (JsonElement entry : entries) {
            if (Reward.CODEC
                    .parse(JsonOps.INSTANCE, entry)
                    .result()
                    .filter(old::equals)
                    .isPresent()) {
                entry.getAsJsonObject().getAsJsonObject("weapon").remove("named");
            }
        }
    }

    /** Version 10 made the bosses tougher, and changed their weak states to go with it. */
    static void forget(JsonObject file) {
        forget(file, 300, "tiers", "netherite", "health");
        forget(file, 600, "tiers", "nether_star", "health");
        // Version 13 gives everyone in the fight a bag instead.
        remove(file, "minibosses", "group", "reward_min_damage_percent");
        // Version 14, as the blows of a group no longer block each other. What tears a cocoon grows
        // as much as the health.
        forget(file, 60, "minibosses", "group", "threshold_percent_per_extra_player");
        forget(file, 0, "minibosses", "group", "health_percent_per_extra_player");
        forget(file, 0, "minibosses", "group", "combat_health_percent_per_extra_player");
        // Version 15, as it counts for swings only.
        forget(file, 25, "tiers", "nether_star", "combat_health_percent");
        // Version 16. Its longer swings also hit harder, so the two belong together.
        value(file, "gravelord", "cleave_windup_seconds", 0.6);
        value(file, "gravelord", "enraged_cleave_windup_seconds", 0.4);
        value(file, "gravelord", "unburdened_fall_windup_seconds", 1);
        value(file, "walking_cataclysm", "vulnerable_seconds", 8);
        value(file, "walking_cataclysm", "vulnerable_damage_multiplier", 1.75);
        value(file, "gravelord", "vulnerable_after_moves", 5);
        value(file, "gravelord", "vulnerable_enraged_after_moves", 4);
        value(file, "gravelord", "vulnerable_seconds", 6);
        value(file, "gravelord", "unburdened_back_multiplier", 2);
        value(file, "gravelord", "unburdened_max_seconds", 12);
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
        // Version 17 gave the spider bosses new movements, slower and as much harder.
        value(file, "silk_tyrant", "slash_windup_seconds", 0.5);
        value(file, "silk_tyrant", "slash_damage", 0.7);
        value(file, "silk_tyrant", "web_pounce_damage", 10);
        value(file, "silk_tyrant", "silk_spit_damage", 7);
        value(file, "silk_tyrant", "silk_lash_damage", 7);
        value(file, "silk_tyrant", "ambush_windup_seconds", 1);
        value(file, "silk_tyrant", "ambush_drop_damage", 11);
    }

    private static void value(JsonObject file, String keyword, String name, double old) {
        forget(file, old, "keywords", keyword, "values", name);
    }

    /** Drops a setting that still has its old default, so that it takes the new one. */
    private static void forget(JsonObject file, double old, String... path) {
        String name = path[path.length - 1];
        if (holder(file, path) instanceof JsonObject object
                && object.get(name) instanceof JsonPrimitive value
                && value.isNumber()
                && value.getAsDouble() == old) {
            object.remove(name);
        }
    }

    /** Drops a setting that is no longer used. */
    private static void remove(JsonObject file, String... path) {
        if (holder(file, path) instanceof JsonObject object) {
            object.remove(path[path.length - 1]);
        }
    }

    /** What the last name of a path is in, or null if the file lacks it. */
    private static JsonElement holder(JsonObject file, String... path) {
        JsonElement at = file;
        for (int i = 0; i < path.length - 1; i++) {
            if (!(at instanceof JsonObject object)) {
                return null;
            }
            at = object.get(path[i]);
        }
        return at;
    }
}
