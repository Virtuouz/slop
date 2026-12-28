package io.github.virtuouz.slop.core.client.sky;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.scene.step.SkyStep;
import io.github.virtuouz.slop.core.client.scene.ClientScenes;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.FogType;
import org.jetbrains.annotations.Nullable;

/** Backgrounds share the scene clock. Sky breaks draw over the winning background. */
public final class SceneSkies {
    // Slower than a player crossing the edge, quicker than what a look does by itself.
    private static final float EASE = 1 / 80F;
    private static final float OPENING = 1 / 40F;
    private static final Map<ResourceLocation, Look> LOOKS = new HashMap<>();

    private SceneSkies() {}

    public interface Look {
        /** Called often, also for a sky that fades after its scene. Keep it cheap. */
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
        ClientTickEvents.END_CLIENT_TICK.register(SceneSkies::tick);
        var phase = ResourceLocation.fromNamespaceAndPath("slop_core", "sky");
        WorldRenderEvents.AFTER_SETUP.addPhaseOrdering(phase, Event.DEFAULT_PHASE);
        WorldRenderEvents.AFTER_SETUP.register(
                phase,
                context -> {
                    var frame = hidden(context.camera()) ? null : frame();
                    if (frame != null) look.draw(context, frame);
                });
    }

    private record View(UUID run, Look look, Frame frame) {}

    // What the player sees follows the scenes a little later, so that a stop, a skipped phase or a
    // step over the edge of the scene never makes the sky jump.
    private static @Nullable ClientLevel level;
    private static @Nullable Look look;
    private static Frame last;
    private static float opacity;
    private static float opacityBefore;
    private static float stage;
    private static float stageBefore;
    private static float open;
    private static float openBefore;

    private static void tick(Minecraft game) {
        if (game.level != level) {
            level = game.level;
            look = null;
        }
        if (level == null || game.isPaused() || look == null && ClientScenes.watched().isEmpty())
            return;
        var next = current(0);
        opacityBefore = opacity;
        stageBefore = stage;
        openBefore = open;
        boolean outside = outside(game);
        if (look == null) {
            if (next == null) return;
            look = next.look;
            opacity = opacityBefore = 0;
            stage = stageBefore = next.frame.stage;
            open = openBefore = outside ? 1 : 0;
        }
        open = Mth.approach(open, outside ? 1 : 0, OPENING);
        if (next != null && next.look == look) {
            last = next.frame;
            opacity = Mth.approach(opacity, last.opacity, EASE);
            stage = Mth.approach(stage, last.stage, EASE);
        } else {
            // Another look waits until this one is gone.
            opacity = Mth.approach(opacity, 0, EASE);
            if (opacity == 0 && opacityBefore == 0) look = null;
        }
    }

    // Deep below, the fog would glow in the dark of a cave.
    private static boolean outside(Minecraft game) {
        var camera = game.gameRenderer.getMainCamera();
        return camera.isInitialized()
                && level.getBrightness(LightLayer.SKY, camera.getBlockPosition()) > 0;
    }

    // No second list of runs to clean up on a stop, jump or disconnect.
    private static @Nullable View current(float partial) {
        var game = Minecraft.getInstance();
        View winner = null;
        for (var scene : ClientScenes.watched()) {
            if (scene.level() != game.level
                    || winner != null && scene.run().compareTo(winner.run) > 0) continue;
            float clock = scene.clock(partial);
            for (var timed : scene.definition().steps()) {
                if (timed.at() > clock) break;
                if (!(timed.step() instanceof SkyStep step)
                        || clock - timed.at() >= step.duration()) continue;
                Look offered = LOOKS.get(step.sky());
                if (offered != null)
                    winner =
                            new View(
                                    scene.run(),
                                    offered,
                                    offered.frame(
                                            step,
                                            clock - timed.at(),
                                            time(scene.level(), partial),
                                            game.options.hideLightningFlash().get()));
            }
        }
        return winner;
    }

    private static float time(ClientLevel level, float partial) {
        return level.getGameTime() % 24000 + partial;
    }

    /** What to draw now, also while it fades after its scene. Null without a sky to show. */
    public static @Nullable Frame frame() {
        if (look == null || last == null || shaderPack()) return null;
        var game = Minecraft.getInstance();
        if (game.level != level) return null;
        float partial = game.getTimer().getGameTimeDeltaPartialTick(false);
        return new Frame(
                Mth.lerp(partial, opacityBefore, opacity),
                last.fog,
                last.light,
                Mth.lerp(partial, stageBefore, stage),
                time(level, partial),
                last.dawn,
                last.soft);
    }

    static float opacity() {
        Frame frame = frame();
        return frame == null ? 0 : frame.opacity;
    }

    /** How much of the fog belongs to the sky: nothing where no daylight reaches. */
    public static float fog(Frame frame) {
        float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        return frame.opacity * Mth.lerp(partial, openBefore, open);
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
