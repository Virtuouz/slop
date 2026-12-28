package io.github.virtuouz.slop.bosses.client.render;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Look;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * The files of a look that are there.
 *
 * @param texture unused with the viewer's skin
 * @param overlay or null for one pass
 * @param drawScale how much larger than made it is drawn
 */
record BossFiles(
        ResourceLocation model,
        ResourceLocation slimModel,
        ResourceLocation texture,
        ResourceLocation animations,
        @Nullable ResourceLocation overlay,
        boolean viewerSkin,
        float drawScale) {
    // The placeholder is as tall as this.
    private static final float PLACEHOLDER_HEIGHT = 2;

    /** The look's own, or the placeholder's as large as the boss if one is missing. */
    static BossFiles of(String name, float height, Look look) {
        ResourceLocation model = found("geo", look.model(false) + ".geo.json");
        ResourceLocation animations = found("animations", look.animations() + ".animation.json");
        ResourceLocation texture = texture(look.texture());
        if (model != null && animations != null && (look.viewerSkin() || exists(texture))) {
            ResourceLocation slim = found("geo", look.model(true) + ".geo.json");
            ResourceLocation overlay = look.overlay() == null ? null : texture(look.overlay());
            return new BossFiles(
                    model,
                    slim == null ? model : slim,
                    texture,
                    animations,
                    overlay != null && exists(overlay) ? overlay : null,
                    look.viewerSkin(),
                    look.drawScale());
        }
        SlopBosses.LOGGER.warn(
                "Files of the look {} of {} are missing: drawing the placeholder",
                look.model(),
                name);
        ResourceLocation standIn = SlopBosses.id("geo/entity/placeholder.geo.json");
        return new BossFiles(
                standIn,
                standIn,
                texture("placeholder"),
                SlopBosses.id("animations/entity/placeholder.animation.json"),
                null,
                false,
                height / PLACEHOLDER_HEIGHT);
    }

    /** In the folder's {@code entity} folder or directly in it, or null. */
    @Nullable
    private static ResourceLocation found(String folder, String file) {
        ResourceLocation nested = SlopBosses.id(folder + "/entity/" + file);
        if (exists(nested)) {
            return nested;
        }
        ResourceLocation flat = SlopBosses.id(folder + "/" + file);
        return exists(flat) ? flat : null;
    }

    private static ResourceLocation texture(String name) {
        return SlopBosses.id("textures/entity/" + name + ".png");
    }

    static boolean exists(ResourceLocation file) {
        return Minecraft.getInstance().getResourceManager().getResource(file).isPresent();
    }

    /** The texture's glowing pixels, which is a file of its own. */
    static boolean glows(ResourceLocation texture) {
        return exists(texture.withPath(path -> path.replace(".png", "_glowmask.png")));
    }

    /** The texels a slow glow wanders through, see {@link Embers}, or null. */
    @Nullable
    static ResourceLocation embers(ResourceLocation texture) {
        ResourceLocation embers = texture.withPath(path -> path.replace(".png", "_embers.png"));
        return exists(embers) ? embers : null;
    }
}
