package io.github.virtuouz.slop.mobaffixes.client.model;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.LookMotion;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Everything one renderer needs. The settings are those of {@code art/TIERS.md}.
 *
 * @param boss a boss's own model, drawn as it is, without what the looks of the tiers add
 * @param animations searched in this order for each animation
 * @param speeds for a walk, run or climb, the blocks per second it was made for
 * @param standIns for a model without an animation such as {@code attack}, the one that is closest
 * @param anchors where held things go in a model without bones for them
 * @param motion how it moves apart from its animations
 */
record LookSpec(
        boolean boss,
        ResourceLocation model,
        ResourceLocation texture,
        List<ResourceLocation> animations,
        float size,
        float shadow,
        boolean glow,
        Map<String, Float> strikes,
        Map<String, Float> speeds,
        Map<String, List<List<String>>> warnings,
        Map<String, Part> parts,
        @Nullable Tracking tracking,
        Map<String, String> standIns,
        Map<String, Anchor> anchors,
        LookMotion motion) {

    boolean creeperBoss() {
        return switch (model.getPath()) {
            case "geo/look/creeper/creeper_netherite.geo.json",
                    "geo/look/creeper/creeper_nether_star.geo.json" ->
                    true;
            default -> false;
        };
    }

    record Part(List<String> show, List<String> hide) {}

    record Tracking(String bone, float range, float yaw, float pitch) {}

    /** A bone of the model, and how far from its pivot in pixels. */
    record Anchor(String bone, float x, float y, float z) {}

    static ResourceLocation geo(String path) {
        return SlopMobAffixes.id("geo/" + path + ".geo.json");
    }

    static ResourceLocation image(String path) {
        return SlopMobAffixes.id("textures/entity/" + path + ".png");
    }

    static ResourceLocation animation(String path) {
        return SlopMobAffixes.id("animations/" + path + ".animation.json");
    }
}
