package io.github.virtuouz.slop.mobaffixes.mob;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/** The names of tier looks, such as {@code creeper_iron}. See {@code art/TIERS.md}. */
public final class LookNames {
    /** The mobs that have looks, and the boss model that each falls back to. */
    private static final Map<String, String> BOSS_MODELS =
            Map.of(
                    "minecraft:creeper", "walking_cataclysm",
                    "minecraft:zombie", "gravelord",
                    "minecraft:skeleton", "bone_sovereign",
                    "minecraft:spider", "silk_tyrant",
                    "minecraft:enderman", "void_herald",
                    "minecraft:witch", "hexmother",
                    "minecraft:evoker", "archsummoner");

    private LookNames() {}

    /** The look of a mob such as {@code minecraft:zombie}, if it has one. */
    public static Optional<String> of(String mob, Tier tier) {
        if (tier == Tier.NONE || !BOSS_MODELS.containsKey(mob)) {
            return Optional.empty();
        }
        return Optional.of(mob.substring(mob.indexOf(':') + 1) + "_" + tier.getSerializedName());
    }

    /** The mob part of a look name, such as {@code zombie}. */
    public static String mob(String look) {
        return look.substring(0, look.indexOf('_'));
    }

    public static Tier tier(String look) {
        return Tier.valueOf(look.substring(look.indexOf('_') + 1).toUpperCase(Locale.ROOT));
    }

    /** The look itself and every lower one of the same mob, highest first. */
    public static List<String> chain(String look) {
        List<String> chain = new ArrayList<>();
        for (int at = tier(look).ordinal(); at > Tier.NONE.ordinal(); at--) {
            chain.add(mob(look) + "_" + Tier.values()[at].getSerializedName());
        }
        return chain;
    }

    /** The highest look that exists, at most the one asked for. */
    public static Optional<String> resolve(String look, Predicate<String> exists) {
        return chain(look).stream().filter(exists).findFirst();
    }

    /** The boss model that a look falls back to when no look exists. */
    public static String bossModel(String look) {
        return BOSS_MODELS.get("minecraft:" + mob(look));
    }
}
