package io.github.virtuouz.slop.mobaffixes.client.model;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * Everything one renderer needs. The settings are those of {@code art/TIERS.md}.
 *
 * @param animations searched in this order for each animation
 * @param standIns for a model without an animation such as {@code attack}, the one that is closest
 * @param anchors where held things go in a model without bones for them
 */
record LookSpec(
        ResourceLocation model,
        ResourceLocation texture,
        List<ResourceLocation> animations,
        float size,
        float shadow,
        boolean glow,
        Map<String, Float> strikes,
        Map<String, List<List<String>>> warnings,
        Map<String, Part> parts,
        @Nullable Tracking tracking,
        Map<String, String> standIns,
        Map<String, Anchor> anchors) {

    record Part(List<String> show, List<String> hide) {}

    record Tracking(String bone, float range, float yaw, float pitch) {}

    /**
     * A bone of the model, and how far from its pivot in pixels.
     *
     * @param bows whether a bow is drawn there, or the model has its own
     */
    record Anchor(String bone, float x, float y, float z, boolean bows) {
        Anchor(String bone, float x, float y, float z) {
            this(bone, x, y, z, true);
        }
    }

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
