package io.github.virtuouz.slop.core.api.scene;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** The run of a scene, as one of its steps sees it on the server. */
public interface StepContext {
    ServerLevel level();

    /** Where the scene plays. */
    Vec3 origin();

    /** How far around the origin the scene is seen. */
    double radius();

    UUID run();

    /** Ticks this step has held the clock. */
    int held();

    /** How far the clock is past the step, after a jump. */
    int late();

    /** The clock is being jumped forward, so nothing should be waited for. */
    boolean skipping();

    /** The step's own memory, saved with the run. */
    CompoundTag data();

    /** What the step with this name placed, if it is loaded and there. */
    Optional<Entity> placed(String name);

    /** Whether the placed thing of this name has died or was removed. */
    boolean gone(String name);

    /**
     * Makes this entity one the run knows by the name. The step adds it to the world itself.
     *
     * @param keep what becomes of it when the scene is over
     */
    void place(String name, Entity entity, Keep keep);

    /** Ends the scene now. */
    void end(EndReason reason);

    /** What becomes of a placed entity. */
    enum Keep {
        /** It stays. */
        ALWAYS,
        /** It stays if the scene ran to its end, and is removed otherwise. */
        FINISHED,
        /** It is removed with the scene. */
        NEVER
    }
}
