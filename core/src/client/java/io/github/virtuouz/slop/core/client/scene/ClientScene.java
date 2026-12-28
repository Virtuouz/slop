package io.github.virtuouz.slop.core.client.scene;

import io.github.virtuouz.slop.core.api.scene.SceneDefinition;
import io.github.virtuouz.slop.core.api.scene.SceneStep;
import io.github.virtuouz.slop.core.api.scene.SceneTimeline;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** A scene this player is watching. */
public final class ClientScene {
    private final UUID run;
    private final ResourceLocation id;
    private final Vec3 origin;
    private final ClientLevel level;
    final SceneTimeline timeline;
    final List<SceneStep> shown = new ArrayList<>();

    ClientScene(
            UUID run, ResourceLocation id, Vec3 origin, ClientLevel level, SceneTimeline timeline) {
        this.run = run;
        this.id = id;
        this.origin = origin;
        this.level = level;
        this.timeline = timeline;
    }

    public UUID run() {
        return run;
    }

    public ResourceLocation id() {
        return id;
    }

    public Vec3 origin() {
        return origin;
    }

    public ClientLevel level() {
        return level;
    }

    public SceneDefinition definition() {
        return timeline.scene();
    }

    public double radius() {
        return timeline.scene().radius();
    }

    /** Ticks into the scene, for drawing what changes all the time. */
    public float clock(float partialTick) {
        return timeline.clock() + (timeline.isRunning() ? partialTick : 0);
    }
}
