package io.github.virtuouz.slop.core.client.scene;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.scene.SceneDefinition;
import io.github.virtuouz.slop.core.api.scene.SceneStep;
import io.github.virtuouz.slop.core.api.scene.SceneTimeline;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import io.github.virtuouz.slop.core.api.scene.net.SceneClockMessage;
import io.github.virtuouz.slop.core.api.scene.net.SceneStartMessage;
import io.github.virtuouz.slop.core.api.scene.net.SceneStopMessage;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.NbtOps;

/** The scenes this player sees, each with a clock that the server corrects. */
public final class ClientScenes {
    private static final Map<UUID, ClientScene> SCENES = new LinkedHashMap<>();
    private static final Map<Class<?>, StepPresenter<?>> PRESENTERS = new HashMap<>();

    static {
        BuiltInPresenters.register();
    }

    private ClientScenes() {}

    /** How a step type looks and sounds. One presenter a type. */
    public static <S extends SceneStep> void present(Class<S> type, StepPresenter<S> presenter) {
        PRESENTERS.put(type, presenter);
    }

    /** What is playing for this player, for what draws it. */
    public static Collection<ClientScene> watched() {
        return Collections.unmodifiableCollection(SCENES.values());
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                SceneStartMessage.TYPE, (message, context) -> start(message));
        ClientPlayNetworking.registerGlobalReceiver(
                SceneClockMessage.TYPE,
                (message, context) -> {
                    ClientScene scene = SCENES.get(message.run());
                    if (scene != null) {
                        scene.timeline.sync(message.clock(), message.next(), message.running());
                    }
                });
        ClientPlayNetworking.registerGlobalReceiver(
                SceneStopMessage.TYPE,
                (message, context) -> stop(SCENES.remove(message.run()), message.completed()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> SCENES.clear());
        ClientTickEvents.END_CLIENT_TICK.addPhaseOrdering(Scenes.BEFORE, Scenes.PHASE);
        ClientTickEvents.END_CLIENT_TICK.addPhaseOrdering(Scenes.PHASE, Event.DEFAULT_PHASE);
        ClientTickEvents.END_CLIENT_TICK.register(Scenes.PHASE, ClientScenes::tick);
    }

    private static void start(SceneStartMessage message) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var definition = SceneDefinition.CODEC.parse(ops, message.definition());
        if (definition.isError()) {
            SlopCore.LOGGER.error(
                    "Can't show scene {}: {}",
                    message.scene(),
                    definition.error().orElseThrow().message());
            return;
        }
        stop(SCENES.remove(message.run()), false);
        SCENES.put(
                message.run(),
                new ClientScene(
                        message.run(),
                        message.scene(),
                        message.origin(),
                        level,
                        new SceneTimeline(
                                definition.getOrThrow(),
                                message.clock(),
                                message.next(),
                                message.running())));
    }

    private static void tick(Minecraft client) {
        // Gone to another dimension: the server says so too, but maybe not at once.
        SCENES.values()
                .removeIf(scene -> {
                    boolean left = scene.level() != client.level;
                    if (left) {
                        stop(scene, false);
                    }
                    return left;
                });
        if (client.isPaused()) {
            return;
        }
        for (ClientScene scene : SCENES.values()) {
            for (SceneTimeline.Due due : scene.timeline.due()) {
                present(scene, due.step(), due.late());
                scene.shown.add(due.step());
            }
            scene.timeline.tick();
        }
    }

    @SuppressWarnings("unchecked")
    private static <S extends SceneStep> void present(ClientScene scene, S step, int late) {
        StepPresenter<S> presenter = (StepPresenter<S>) PRESENTERS.get(step.getClass());
        if (presenter != null) {
            presenter.present(scene, step, late);
        }
    }

    private static void stop(ClientScene scene, boolean completed) {
        if (scene != null) {
            scene.shown.forEach(step -> stopStep(scene, step, completed));
        }
    }

    @SuppressWarnings("unchecked")
    private static <S extends SceneStep> void stopStep(
            ClientScene scene, S step, boolean completed) {
        StepPresenter<S> presenter = (StepPresenter<S>) PRESENTERS.get(step.getClass());
        if (presenter != null) {
            presenter.stop(scene, step, completed);
        }
    }
}
