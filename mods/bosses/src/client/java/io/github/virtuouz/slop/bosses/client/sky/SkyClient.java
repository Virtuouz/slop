package io.github.virtuouz.slop.bosses.client.sky;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.client.scene.ClientScene;
import io.github.virtuouz.slop.bosses.client.scene.ClientScenes;
import io.github.virtuouz.slop.bosses.client.scene.StepPresenter;
import io.github.virtuouz.slop.bosses.sky.SkyMessage;
import io.github.virtuouz.slop.bosses.sky.SkyStep;
import io.github.virtuouz.slop.bosses.sky.SkyTimes;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;

/**
 * The breaks this player sees. Those of the sky are drawn right after the game's sky, so that the
 * world is in front of them; meanwhile the clouds fade away ({@link SkyClouds}). With a shader pack
 * that place belongs to the pack: then they are drawn after the world, at the farthest distance,
 * without the layer of another mod.
 */
public final class SkyClient {
    private static final float SKY_DISTANCE = 100;
    private static final int FADE_TICKS = 30;

    private static final Map<Object, SkyView> VIEWS = new LinkedHashMap<>();
    private static int ticks;
    // The world the player was in at the last tick.
    private static ClientLevel level;

    private SkyClient() {}

    private record SceneKey(Object run, String name) {}

    public static void register() {
        ClientScenes.present(
                SkyStep.class,
                new StepPresenter<SkyStep>() {
                    @Override
                    public void present(ClientScene scene, SkyStep step, int late) {
                        step(scene, step, late);
                    }

                    @Override
                    public void stop(ClientScene scene, SkyStep step, boolean completed) {
                        ended(new SceneKey(scene.run(), step.name()), completed);
                    }
                });
        ClientPlayNetworking.registerGlobalReceiver(
                SkyMessage.TYPE, (message, context) -> receive(message));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
        ClientTickEvents.END_CLIENT_TICK.register(SkyClient::tick);
        EarlyClouds.register();
        WorldRenderEvents.AFTER_SETUP.register(context -> {
            if (!shaderPack()) {
                render(context, true, true, false);
            }
        });
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            boolean pack = shaderPack();
            if (pack) {
                render(context, true, false, true);
            }
            render(context, false, false, pack);
        });
    }

    private static void step(ClientScene scene, SkyStep step, int late) {
        Object key = new SceneKey(scene.run(), step.name());
        SkyView view = VIEWS.get(key);
        float at = scene.clock(0) - late;
        if (view != null && !Float.isNaN(view.fadingSince)) {
            VIEWS.remove(key).close();
            view = null;
        }
        if (view == null) {
            if (step.effect() == SkyStep.Effect.CLOSE) {
                return;
            }
            view = new SkyView(step.pane(scene.origin()), scene.level(), scene::clock);
            VIEWS.put(key, view);
        }
        view.times =
                switch (step.effect()) {
                    case CRACK -> view.times.crackedAt(at);
                    case BREAK -> view.times.brokenAt(at);
                    case CLOSE -> view.times.closedAt(at, (float) (step.seconds() * 20));
                };
    }

    /**
     * Its scene is over: at its end it fades out; otherwise it is to be shown anew or not at all.
     */
    private static void ended(Object key, boolean completed) {
        SkyView view = VIEWS.get(key);
        if (view == null) {
            return;
        }
        if (completed) {
            // The scene's clock is gone with it: it runs on by this game's while it fades.
            float last = view.now(0);
            int since = ticks;
            view.clockOverride = partialTick -> last + ticks - since + partialTick;
            view.fadingSince = ticks;
        } else {
            VIEWS.remove(key).close();
        }
    }

    private static void receive(SkyMessage message) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        SkyView view = VIEWS.get(message.id());
        if (message.remove()) {
            if (view != null) {
                VIEWS.remove(message.id()).close();
            }
            return;
        }
        if (view == null) {
            view = new SkyView(message.pane(), level, partialTick -> ticks + partialTick);
            VIEWS.put(message.id(), view);
        }
        view.times =
                new SkyTimes(
                        ticks - message.crack(),
                        ticks - message.broken(),
                        ticks - message.close(),
                        message.ticks());
    }

    private static void clear() {
        VIEWS.values().forEach(SkyView::close);
        VIEWS.clear();
        SkyClouds.reset();
    }

    private static void tick(Minecraft game) {
        if (game.level != level) {
            level = game.level;
            SkyClouds.reset();
        }
        if (game.isPaused()) {
            return;
        }
        ticks++;
        VIEWS.values().forEach(SkyView::tick);
        VIEWS.values()
                .removeIf(view -> {
                    boolean over =
                            view.level != game.level
                                    || !Float.isNaN(view.fadingSince)
                                            && ticks - view.fadingSince >= FADE_TICKS;
                    if (over) {
                        view.close();
                    }
                    return over;
                });
        boolean soft = game.options.hideLightningFlash().get();
        SkyClouds.tick(VIEWS.values().stream().anyMatch(SkyClient::breaksTheSky), soft);
    }

    /** Whether it is a break in the sky that has something to show by now. */
    private static boolean breaksTheSky(SkyView view) {
        float now = view.now(0);
        return view.inSky()
                && Float.isNaN(view.fadingSince)
                && now >= view.times.crack()
                && !view.times.over(now);
    }

    private static void render(
            WorldRenderContext context, boolean inSky, boolean behindWorld, boolean plain) {
        if (VIEWS.isEmpty()) {
            return;
        }
        Camera camera = context.camera();
        if (inSky && hidden(camera)) {
            return;
        }
        float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(false);
        boolean soft = Minecraft.getInstance().options.hideLightningFlash().get();
        float far = context.gameRenderer().getDepthFar();
        // Behind the world it only has to fit; after it, it has to be beyond everything.
        float distance = behindWorld ? Math.min(SKY_DISTANCE, far * 0.6F) : far * 0.65F;
        List<SkyView> views = new ArrayList<>(VIEWS.values());
        for (SkyView view : views) {
            if (view.inSky() != inSky || view.level != context.world()) {
                continue;
            }
            float now = view.now(partialTick);
            float fade =
                    Float.isNaN(view.fadingSince)
                            ? 1
                            : Mth.clamp(
                                    1 - (ticks + partialTick - view.fadingSince) / FADE_TICKS,
                                    0,
                                    1);
            if (view.times.over(now) || fade <= 0) {
                continue;
            }
            view.update(now, soft, plain);
            var frame = new SkyView.Frame(view.pane, camera.getPosition().toVector3f(), distance);
            new SkyRenderer(
                            context.positionMatrix(),
                            view,
                            frame,
                            now,
                            partialTick,
                            soft,
                            behindWorld,
                            plain)
                    .draw(fade);
        }
    }

    /** As the game leaves out its own sky. */
    private static boolean hidden(Camera camera) {
        FogType fluid = camera.getFluidInCamera();
        return fluid != FogType.NONE
                || camera.getEntity() instanceof LivingEntity living
                        && (living.hasEffect(MobEffects.BLINDNESS)
                                || living.hasEffect(MobEffects.DARKNESS));
    }

    // Asked without depending on Iris; null without it.
    private static final BooleanSupplier SHADER_PACK = iris();

    static boolean shaderPack() {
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
            SlopBosses.LOGGER.warn("Can't ask Iris for its shader pack", e);
            // The plain way is drawn with a pack or without.
            return () -> true;
        }
    }
}
