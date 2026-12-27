package io.github.virtuouz.slop.core.client.sky;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.scene.step.SkyStep;
import io.github.virtuouz.slop.core.client.scene.ClientScene;
import io.github.virtuouz.slop.core.client.scene.ClientScenes;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import org.jetbrains.annotations.Nullable;

/** Backgrounds share the scene clock. Sky breaks draw over the winning background. */
public final class SceneSkies {
    private static final Map<ResourceLocation, Look> LOOKS = new HashMap<>();

    private SceneSkies() {}

    public interface Look {
        Frame frame(SkyStep step, float age, float time, boolean soft);

        void draw(WorldRenderContext context, Frame frame);
    }

    /** Fog and extra outdoor light are packed RGB. */
    public record Frame(
            float opacity, int fog, int light, float stage, float time, float dawn, boolean soft) {}

    public static void offer(ResourceLocation id, Look look) {
        LOOKS.put(id, look);
    }

    public static void register() {
        EarlyClouds.register();
        var phase = ResourceLocation.fromNamespaceAndPath("slop_core", "sky");
        WorldRenderEvents.AFTER_SETUP.addPhaseOrdering(phase, Event.DEFAULT_PHASE);
        WorldRenderEvents.AFTER_SETUP.register(
                phase,
                context -> {
                    var sky = current();
                    if (sky != null) sky.look.draw(context, sky.frame);
                });
    }

    private record View(ClientScene scene, Look look, Frame frame) {}

    // No second list of runs to clean up on a stop, jump or disconnect.
    private static @Nullable View current() {
        if (LOOKS.isEmpty() || ClientScenes.watched().isEmpty()) return null;
        var game = Minecraft.getInstance();
        if (game.player == null
                || !game.player.isAlive()
                || hidden(game.gameRenderer.getMainCamera())
                || shaderPack()) return null;
        float partial = game.getTimer().getGameTimeDeltaPartialTick(false);
        View winner = null;
        for (var scene : ClientScenes.watched()) {
            if (scene.level() != game.level
                    || winner != null && scene.run().compareTo(winner.scene.run()) > 0) continue;
            float clock = scene.clock(partial);
            for (var timed : scene.definition().steps()) {
                if (timed.at() > clock) break;
                if (!(timed.step() instanceof SkyStep step)
                        || clock - timed.at() >= step.duration()) continue;
                Look look = LOOKS.get(step.sky());
                if (look != null)
                    winner =
                            new View(
                                    scene,
                                    look,
                                    look.frame(
                                            step,
                                            clock - timed.at(),
                                            scene.level().getGameTime() % 24000 + partial,
                                            game.options.hideLightningFlash().get()));
            }
        }
        return winner;
    }

    public static @Nullable Frame frame() {
        View view = current();
        return view == null ? null : view.frame;
    }

    static float opacity() {
        Frame frame = frame();
        return frame == null ? 0 : frame.opacity;
    }

    /** As the game leaves out its own sky. */
    public static boolean hidden(Camera camera) {
        FogType fluid = camera.getFluidInCamera();
        return fluid != FogType.NONE
                || camera.getEntity() instanceof LivingEntity living
                        && (living.hasEffect(MobEffects.BLINDNESS)
                                || living.hasEffect(MobEffects.DARKNESS));
    }

    // Asked without depending on Iris; null without it.
    private static final BooleanSupplier SHADER_PACK = iris();

    public static boolean shaderPack() {
        return SHADER_PACK != null && SHADER_PACK.getAsBoolean();
    }

    private static BooleanSupplier iris() {
        if (!FabricLoader.getInstance().isModLoaded("iris")) {
            return null;
        }
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object iris = api.getMethod("getInstance").invoke(null);
            Method inUse = api.getMethod("isShaderPackInUse");
            return () -> {
                try {
                    return (boolean) inUse.invoke(iris);
                } catch (ReflectiveOperationException e) {
                    return true;
                }
            };
        } catch (ReflectiveOperationException e) {
            SlopCore.LOGGER.warn("Can't ask Iris for its shader pack", e);
            return () -> true;
        }
    }
}
