package io.github.virtuouz.slop.core.api.scene;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.scene.net.SceneClockMessage;
import io.github.virtuouz.slop.core.api.scene.net.SceneMessages;
import io.github.virtuouz.slop.core.api.scene.net.SceneStartMessage;
import io.github.virtuouz.slop.core.api.scene.net.SceneStopMessage;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * A scene that plays. The server owns its clock: it moves a tick at a time, stands while a step
 * holds it or the scene is paused, and is told to everyone who watches.
 */
public final class SceneRun {
    // Watchers stay a little farther out than they join, so that the edge doesn't flicker.
    private static final double LEAVE_MARGIN = 16;
    private static final int RESYNC_TICKS = 20;

    private final UUID uuid;
    private final ResourceLocation id;
    // The scene as it was when it started: a reload or a restart doesn't change a running one.
    private final SceneDefinition scene;
    private final Vec3 origin;
    private final Map<String, Placed> placed = new LinkedHashMap<>();
    private final CompoundTag stepData = new CompoundTag();
    private final Set<ServerPlayer> watchers = Collections.newSetFromMap(new IdentityHashMap<>());
    private int clock;
    // The first step that isn't done.
    private int next;
    private int held;
    private boolean holding;
    private boolean paused;
    private boolean started;
    private boolean restarted;
    // Read from a save, and nobody has been near since: after a restart nobody has joined yet.
    private boolean awaited;
    private boolean over;
    boolean transientScene;

    /** For everybody in the dimension, whatever the radius says. */
    boolean everywhere;

    private int sinceSync;
    private long told = -1;
    private ServerLevel level;
    private SceneStorage storage;

    private static final class Placed {
        final UUID entity;
        final StepContext.Keep keep;
        boolean gone;

        Placed(UUID entity, StepContext.Keep keep) {
            this.entity = entity;
            this.keep = keep;
        }
    }

    SceneRun(UUID uuid, ResourceLocation id, SceneDefinition scene, Vec3 origin) {
        this.uuid = uuid;
        this.id = id;
        this.scene = scene;
        this.origin = origin;
    }

    public UUID uuid() {
        return uuid;
    }

    public ResourceLocation id() {
        return id;
    }

    public SceneDefinition scene() {
        return scene;
    }

    public Vec3 origin() {
        return origin;
    }

    /** Ticks into the scene. */
    public int clock() {
        return clock;
    }

    public boolean isPaused() {
        return paused;
    }

    /** A step is waiting. */
    public boolean isHolding() {
        return holding;
    }

    public boolean isOver() {
        return over;
    }

    /** What the step of this name placed, if it did and it hasn't gone. */
    public Optional<UUID> placed(String name) {
        return Optional.ofNullable(placed.get(name)).filter(p -> !p.gone).map(p -> p.entity);
    }

    void attach(ServerLevel level, SceneStorage storage) {
        this.level = level;
        this.storage = storage;
    }

    void tick() {
        if (restarted) {
            restarted = false;
            if (scene.restart() == SceneDefinition.Restart.END) {
                end(EndReason.RESTART);
                return;
            }
        }
        if (entityRemoved() && scene.whenRemoved() == SceneDefinition.WhenRemoved.END) {
            end(EndReason.ENTITY_REMOVED);
            return;
        }
        boolean empty = level.players().stream().noneMatch(this::counts);
        awaited &= empty;
        boolean ends = scene.whenEmpty() == SceneDefinition.WhenEmpty.END;
        if (empty && ends && !awaited) {
            end(EndReason.EMPTY);
            return;
        }
        paused = empty && (ends || scene.whenEmpty() == SceneDefinition.WhenEmpty.PAUSE);
        if (!paused) {
            if (started && !holding) {
                clock++;
            }
            started = true;
            runDue(false);
            if (!over && next == scene.steps().size() && clock >= scene.length()) {
                end(EndReason.COMPLETED);
            }
            storage.setDirty();
        }
        if (!over) {
            tellWatchers();
        }
    }

    /** Moves the clock, for building and testing. Steps passed over are done at once. */
    void jump(int to) {
        clock = Math.max(0, to);
        started = true;
        holding = false;
        runDue(true);
        // Those watching are sent the whole scene again, so that nothing of the old time stays.
        if (!over) {
            SceneStartMessage message = start();
            watchers.forEach(player -> SceneMessages.send(player, message));
        }
        storage.setDirty();
    }

    private void runDue(boolean skipping) {
        List<SceneDefinition.Timed> steps = scene.steps();
        while (!over && next < steps.size() && steps.get(next).at() <= clock) {
            SceneDefinition.Timed timed = steps.get(next);
            boolean done;
            try {
                done = timed.step().run(new Context(next, skipping));
            } catch (RuntimeException e) {
                SlopCore.LOGGER.error("Scene {} failed at step {}", id, next, e);
                end(EndReason.BROKEN);
                return;
            }
            if (over) {
                return;
            }
            if (!done) {
                held++;
                holding = true;
                clock = timed.at();
                return;
            }
            next++;
            held = 0;
            holding = false;
        }
        holding = false;
    }

    private boolean entityRemoved() {
        boolean removed = false;
        for (Placed p : placed.values()) {
            if (!p.gone
                    && level.getEntity(p.entity) instanceof LivingEntity living
                    && living.isDeadOrDying()) {
                p.gone = true;
            }
            removed |= p.gone;
        }
        return removed;
    }

    /** An entity was destroyed, not only unloaded. */
    void destroyed(Entity entity) {
        for (Placed p : placed.values()) {
            if (p.entity.equals(entity.getUUID())) {
                p.gone = true;
                storage.setDirty();
            }
        }
    }

    private boolean counts(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && within(player, 0);
    }

    private boolean within(ServerPlayer player, double margin) {
        return everywhere || player.position().distanceTo(origin) <= scene.radius() + margin;
    }

    void tellWatchers() {
        List<ServerPlayer> present = level.players();
        watchers.removeIf(player -> {
            boolean left =
                    !present.contains(player)
                            || transientScene && (!player.isAlive() || player.isSpectator())
                            || !within(player, LEAVE_MARGIN);
            if (left) {
                SceneMessages.send(player, new SceneStopMessage(uuid, false));
            }
            return left;
        });
        boolean running = !paused && !holding;
        long state = next * 2L + (running ? 1 : 0);
        if (state != told || ++sinceSync >= RESYNC_TICKS) {
            told = state;
            sinceSync = 0;
            SceneClockMessage message = new SceneClockMessage(uuid, clock, next, running);
            watchers.forEach(player -> SceneMessages.send(player, message));
        }
        for (ServerPlayer player : present) {
            if ((transientScene ? counts(player) : within(player, 0)) && watchers.add(player)) {
                SceneMessages.send(player, start());
            }
        }
    }

    private SceneStartMessage start() {
        return new SceneStartMessage(uuid, id, encoded(), origin, clock, next, !paused && !holding);
    }

    private CompoundTag encoded() {
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        return (CompoundTag) SceneDefinition.CODEC.encodeStart(ops, scene).getOrThrow();
    }

    void end(EndReason reason) {
        if (over) {
            return;
        }
        over = true;
        int reached = Math.min(next + (held > 0 ? 1 : 0), scene.steps().size());
        for (int i = 0; i < reached; i++) {
            try {
                scene.steps().get(i).step().ended(new Context(i, false), reason);
            } catch (RuntimeException e) {
                SlopCore.LOGGER.error("Scene {} failed to clean up step {}", id, i, e);
            }
        }
        for (Placed p : placed.values()) {
            // What died is left to show its death.
            if (!p.gone
                    && (p.keep == StepContext.Keep.NEVER
                            || p.keep == StepContext.Keep.FINISHED
                                    && reason != EndReason.COMPLETED)) {
                storage.remove(p.entity);
            }
        }
        SceneStopMessage message = new SceneStopMessage(uuid, reason == EndReason.COMPLETED);
        watchers.forEach(player -> SceneMessages.send(player, message));
        watchers.clear();
        storage.setDirty();
        Scenes.ENDED.invoker().ended(level, this, reason);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("run", uuid);
        tag.putString("scene", id.toString());
        tag.put("definition", encoded());
        tag.putDouble("x", origin.x);
        tag.putDouble("y", origin.y);
        tag.putDouble("z", origin.z);
        tag.putInt("clock", clock);
        tag.putInt("next", next);
        tag.putInt("held", held);
        tag.putBoolean("started", started);
        ListTag entities = new ListTag();
        placed.forEach((name, p) -> {
            CompoundTag entry = new CompoundTag();
            entry.putString("name", name);
            entry.putUUID("entity", p.entity);
            entry.putString("keep", p.keep.name());
            entry.putBoolean("gone", p.gone);
            entities.add(entry);
        });
        tag.put("placed", entities);
        tag.put("data", stepData.copy());
        return tag;
    }

    /** Reads a run saved before a restart. Empty if it can't go on; what it placed is tidied. */
    static Optional<SceneRun> load(CompoundTag tag, ServerLevel level, SceneStorage storage) {
        ResourceLocation id = ResourceLocation.parse(tag.getString("scene"));
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var definition = SceneDefinition.CODEC.parse(ops, tag.get("definition"));
        ListTag entities = tag.getList("placed", Tag.TAG_COMPOUND);
        if (definition.isError()) {
            SlopCore.LOGGER.error(
                    "Scene {} can't go on after the restart: {}",
                    id,
                    definition.error().orElseThrow().message());
            for (int i = 0; i < entities.size(); i++) {
                CompoundTag entry = entities.getCompound(i);
                if (!entry.getString("keep").equals(StepContext.Keep.ALWAYS.name())) {
                    storage.remove(entry.getUUID("entity"));
                }
            }
            return Optional.empty();
        }
        SceneRun run =
                new SceneRun(
                        tag.getUUID("run"),
                        id,
                        definition.getOrThrow(),
                        new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z")));
        run.attach(level, storage);
        run.next = tag.getInt("next");
        run.held = tag.getInt("held");
        run.started = tag.getBoolean("started");
        for (int i = 0; i < entities.size(); i++) {
            CompoundTag entry = entities.getCompound(i);
            Placed p =
                    new Placed(
                            entry.getUUID("entity"),
                            StepContext.Keep.valueOf(entry.getString("keep")));
            p.gone = entry.getBoolean("gone");
            run.placed.put(entry.getString("name"), p);
        }
        run.stepData.merge(tag.getCompound("data"));
        // Back to the last safe step. What is done stays done; only what is seen plays again.
        int saved = tag.getInt("clock");
        run.clock =
                run.scene.steps().stream()
                        .filter(timed -> timed.safe() && timed.at() <= saved)
                        .mapToInt(SceneDefinition.Timed::at)
                        .max()
                        .orElse(0);
        run.restarted = true;
        run.awaited = true;
        return Optional.of(run);
    }

    /** Where it would disturb another. */
    boolean sharesPlace(SceneDefinition other, Vec3 at) {
        return !transientScene && origin.distanceTo(at) <= Math.max(scene.area(), other.area());
    }

    private final class Context implements StepContext {
        private final int step;
        private final boolean skipping;

        Context(int step, boolean skipping) {
            this.step = step;
            this.skipping = skipping;
        }

        @Override
        public ServerLevel level() {
            return level;
        }

        @Override
        public Vec3 origin() {
            return origin;
        }

        @Override
        public double radius() {
            return scene.radius();
        }

        @Override
        public UUID run() {
            return uuid;
        }

        @Override
        public int held() {
            return step == next ? held : 0;
        }

        @Override
        public int late() {
            return Math.max(0, clock - scene.steps().get(step).at());
        }

        @Override
        public boolean skipping() {
            return skipping;
        }

        @Override
        public CompoundTag data() {
            String key = Integer.toString(step);
            if (!stepData.contains(key)) {
                stepData.put(key, new CompoundTag());
            }
            return stepData.getCompound(key);
        }

        @Override
        public Optional<Entity> placed(String name) {
            return SceneRun.this.placed(name).map(level::getEntity).filter(e -> !e.isRemoved());
        }

        @Override
        public boolean gone(String name) {
            Placed p = placed.get(name);
            return p != null
                    && (p.gone
                            || level.getEntity(p.entity) instanceof LivingEntity living
                                    && living.isDeadOrDying());
        }

        @Override
        public void place(String name, Entity entity, Keep keep) {
            placed.put(name, new Placed(entity.getUUID(), keep));
            storage.setDirty();
        }

        @Override
        public void end(EndReason reason) {
            SceneRun.this.end(reason);
        }
    }
}
