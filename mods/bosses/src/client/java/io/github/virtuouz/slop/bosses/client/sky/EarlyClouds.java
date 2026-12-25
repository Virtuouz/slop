package io.github.virtuouz.slop.bosses.client.sky;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * The game draws its clouds last. Light and other see-through things leave no depth behind, so the
 * clouds would cover them even from far behind. While something asks for it, the clouds are drawn
 * before all creatures and effects instead.
 *
 * <p>Drawing the effects after the clouds isn't a way out: water and glass before them would then
 * hide them altogether.
 */
public final class EarlyClouds {
    private static boolean wanted;
    private static boolean drawn;

    private EarlyClouds() {}

    /** Something see-through was drawn. From the next frame on, for as long as it is asked for. */
    public static void want() {
        wanted = true;
    }

    /** Whether they are drawn already in this frame. */
    public static boolean drawn() {
        return drawn;
    }

    static void register() {
        WorldRenderEvents.BEFORE_ENTITIES.register(EarlyClouds::render);
    }

    private static void render(WorldRenderContext context) {
        boolean now = wanted;
        wanted = false;
        drawn = false;
        Minecraft game = Minecraft.getInstance();
        Vec3 camera = context.camera().getPosition();
        // From above, the sea has to be there before the clouds. Fabulous graphics and shader packs
        // put the clouds together with the rest in their own way.
        if (!now
                || game.options.getCloudsType() == CloudStatus.OFF
                || Minecraft.useShaderTransparency()
                || SkyClient.shaderPack()
                || !(camera.y < context.world().effects().getCloudHeight())) {
            return;
        }
        SkyClouds.start();
        context.worldRenderer()
                .renderClouds(
                        new PoseStack(),
                        context.positionMatrix(),
                        context.projectionMatrix(),
                        context.tickCounter().getGameTimeDeltaPartialTick(false),
                        camera.x,
                        camera.y,
                        camera.z);
        SkyClouds.end();
        drawn = true;
    }
}
