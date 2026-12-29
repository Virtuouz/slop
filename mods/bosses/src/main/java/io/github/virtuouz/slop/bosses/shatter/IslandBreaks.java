package io.github.virtuouz.slop.bosses.shatter;

import com.google.gson.JsonParseException;
import io.github.virtuouz.slop.bosses.Parts;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.celophane.CelophaneArrival;
import io.github.virtuouz.slop.bosses.mixin.EndDragonFightAccessor;
import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.bosses.reset.ArenaRules;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Parts of an arena that break away during a fight and grow back after it.
 *
 * <p>{@link #breakOff} warns everybody, writes down what stands there, and breaks it. It stays
 * broken as long as something {@linkplain #keptBy asks for that}, or for the time given to {@link
 * #keep}. Without either it grows back by itself, also after a crash. So whoever breaks something
 * never has to remember to mend it.
 */
public final class IslandBreaks {
    /**
     * How far a part is.
     *
     * @param blocks how many stand there, as far as they have been counted
     * @param holders of those, how many hold something, such as chests and gateways
     * @param entities how many crystals and the like belong to it
     * @param changed how many blocks this stage has changed so far
     * @param ticks how many ticks it has worked in this stage
     * @param longestNanos the most time it took in one of them
     */
    public record Report(
            ResourceLocation shape,
            String stage,
            int blocks,
            int holders,
            int entities,
            long changed,
            int ticks,
            long totalNanos,
            long longestNanos) {}

    /** After the last sign of a fight. */
    private static final int LINGER_TICKS = 20 * 10;

    /** After a start of the server, for players to come back into their fight. */
    private static final int RETURN_TICKS = 20 * 60;

    /** What is broken in one dimension. */
    private static final class State {
        final List<Part> parts = new ArrayList<>();
        long until;
    }

    private static final Map<ServerLevel, State> levels = new HashMap<>();
    private static final List<Predicate<ServerLevel>> keepers = new ArrayList<>();
    private static final List<BiConsumer<ServerLevel, ResourceLocation>> whole = new ArrayList<>();

    // With where they came in. Looked at once they are really there.
    private static final Map<ServerPlayer, ServerLevel> arrived = new HashMap<>();

    private IslandBreaks() {}

    public static void register() {
        BreakShapes.register();
        BreakMarks.register();
        BreakMessages.register();
        BreakCommand.register();
        ServerWorldEvents.LOAD.register((server, level) -> load(level));
        ServerTickEvents.END_WORLD_TICK.register(
                Scenes.BEFORE, Parts.SHATTER.world(IslandBreaks::tick));
        ServerLifecycleEvents.AFTER_SAVE.register((server, flush, force) ->
                levels.values().forEach(state -> state.parts.forEach(Part::saved)));
        ServerLifecycleEvents.SERVER_STOPPING.register(
                server -> levels.values().forEach(state -> state.parts.forEach(Part::stopping)));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            levels.values().forEach(state -> state.parts.forEach(Part::stopped));
            levels.clear();
            arrived.clear();
        });
        ServerChunkEvents.CHUNK_LOAD.register(
                (level, chunk) -> parts(level).forEach(part -> part.loaded(chunk)));
        ServerEntityEvents.ENTITY_LOAD.register(
                (entity, level) -> parts(level).forEach(part -> part.entityLoaded(entity)));
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            Entity.RemovalReason reason = entity.getRemovalReason();
            if (reason != null
                    && (reason.shouldDestroy()
                            || reason == Entity.RemovalReason.CHANGED_DIMENSION
                            // Saved with who rides it from now on.
                            || reason == Entity.RemovalReason.UNLOADED_WITH_PLAYER)) {
                parts(level).forEach(part -> part.entityRemoved(entity));
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                arrived.put(handler.player, handler.player.serverLevel()));
        ArenaReset.refuseWhile(level ->
                parts(level).stream().anyMatch(Part::isOpen)
                        ? Optional.of("a part of the arena is broken and has to grow back first")
                        : Optional.empty());
    }

    /**
     * What is broken in a dimension stays so while any of these says that a fight goes on there.
     */
    public static void keptBy(Predicate<ServerLevel> fight) {
        keepers.add(fight);
    }

    /** Told of each part that is whole again. */
    public static void onWhole(BiConsumer<ServerLevel, ResourceLocation> listener) {
        whole.add(listener);
    }

    /**
     * Warns of a blow and then breaks a part of the arena off. Returns why it won't, or empty.
     *
     * @param shape a file in {@code data/<namespace>/arena_break}
     * @param blow where it falls, or null for the place in the file. The wave runs outward from it
     * @param clearsBuilt whether what players built there goes for good, as with a reset of the
     *     arena and by the same settings. For a fight that has cleared the arena at its beginning.
     *     Otherwise all that stands there when the warning begins comes back
     */
    public static Optional<String> breakOff(
            ServerLevel level, ResourceLocation shape, @Nullable Vec3 blow, boolean clearsBuilt) {
        try {
            Part part = part(level, shape, blow, clearsBuilt, false, List.of());
            State state = levels.computeIfAbsent(level, key -> new State());
            state.parts.removeIf(part::follows);
            state.parts.add(part);
            keep(level, part.shape().warningTicks() + LINGER_TICKS);
            SlopBosses.LOGGER.info("Breaking {} off", shape);
            return Optional.empty();
        } catch (JsonParseException e) {
            return Optional.of(e.getMessage());
        }
    }

    /**
     * Warns of several parts at once, which then break in the same tick, or not at all: when {@link
     * JointBreak#strike} says so, and not by themselves once the warning is over.
     *
     * @param blows the parts, each with where the blow on it falls
     * @throws JsonParseException if one of them can't be broken off now. Then nothing has begun
     */
    public static JointBreak breakOff(
            ServerLevel level, Map<ResourceLocation, Vec3> blows, boolean clearsBuilt) {
        List<Part> parts = new ArrayList<>();
        for (var one : blows.entrySet()) {
            parts.add(part(level, one.getKey(), one.getValue(), clearsBuilt, false, parts));
        }
        State state = levels.computeIfAbsent(level, key -> new State());
        for (Part part : parts) {
            state.parts.removeIf(part::follows);
            state.parts.add(part);
            keep(level, part.shape().warningTicks() + LINGER_TICKS);
        }
        SlopBosses.LOGGER.info("Breaking {} off together", blows.keySet());
        return new JointBreak(parts);
    }

    /**
     * Shows the warning and counts what would go. Changes nothing.
     *
     * @throws JsonParseException if it could not be broken off now
     */
    static void preview(ServerLevel level, ResourceLocation shape, Consumer<Report> done) {
        Part part = part(level, shape, null, false, true, List.of());
        levels.computeIfAbsent(level, key -> new State()).parts.add(part);
        counting.put(part, done);
    }

    private static final Map<Part, Consumer<Report>> counting = new HashMap<>();

    private static Part part(
            ServerLevel level,
            ResourceLocation id,
            @Nullable Vec3 blow,
            boolean clearsBuilt,
            boolean dry,
            List<Part> with) {
        BreakShape shape = BreakShapes.get(id);
        ArenaRules rules = ArenaRules.now(level, shape.area());
        if (!rules.area().dimension().equals(level.dimension())) {
            throw new JsonParseException(id + " is in " + rules.area().dimension().location());
        }
        List<BreakShape> others = new ArrayList<>(with.stream().map(Part::shape).toList());
        Part before = null;
        for (Part part : parts(level)) {
            boolean same = part.shape().id().equals(id);
            if (part.stage() == Part.Stage.RESTORING) {
                throw new JsonParseException("a part is still growing back");
            }
            if (same && (part.isOpen() || part.dry())) {
                throw new JsonParseException(id + " is already broken or about to be");
            }
            if (part.isOpen()) {
                others.add(part.shape());
            } else if (same && part.isKept()) {
                throw new JsonParseException("not all of " + id + " could grow back, see the log");
            } else if (same && part.stage() == Part.Stage.SAVING) {
                before = part;
                if (!part.shape().json().equals(shape.json()) || !part.isWritten()) {
                    throw new JsonParseException(id + " isn't saved yet from the last time");
                }
            } else if (same) {
                // Its last file is being deleted.
                part.settle();
            }
        }
        if (before == null && Vault.of(level, id).holds(Vault.LAND)) {
            throw new JsonParseException(
                    "an earlier break of " + id + " can't be read, see the log");
        }
        if (ArenaReset.isRunning(level)) {
            throw new JsonParseException("the arena is being cleared");
        }
        CelophaneArrival.State arrival = CelophaneArrival.state(level);
        if (arrival == CelophaneArrival.State.DUE || arrival == CelophaneArrival.State.PLAYING) {
            // Her beam clears the island.
            throw new JsonParseException("Celophane is arriving");
        }
        var dragons = level.getDragonFight();
        if (!level.getDragons().isEmpty()
                || dragons != null
                        && ((EndDragonFightAccessor) dragons).slop_bosses$respawnStage() != null) {
            throw new JsonParseException("a dragon lives there or is being summoned");
        }
        if (blow == null) {
            BlockPos at = BlockPos.containing(shape.blow());
            level.getChunk(at);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
            blow =
                    new Vec3(
                            shape.blow().x,
                            y <= level.getMinBuildHeight() ? 64 : y,
                            shape.blow().z);
        }
        return new Part(level, shape, rules, clearsBuilt, blow, others, dry ? null : before, dry);
    }

    /** Leaves what is broken there as it is for at least so many ticks from now. Not saved. */
    public static void keep(ServerLevel level, int ticks) {
        State state = levels.computeIfAbsent(level, key -> new State());
        state.until = Math.max(state.until, level.getGameTime() + ticks);
    }

    /** Lets everything in the dimension grow back now. False if nothing is broken. */
    public static boolean restore(ServerLevel level) {
        boolean any = false;
        for (Part part : parts(level)) {
            any |= part.isOpen();
            part.restore();
        }
        State state = levels.get(level);
        if (state != null) {
            state.until = 0;
        }
        return any;
    }

    /** Whether some of the dimension's arena is missing, about to go, or growing back. */
    public static boolean isOpen(ServerLevel level) {
        return parts(level).stream().anyMatch(Part::isOpen);
    }

    /** Whether ground of this part is missing: from the blow on until it has grown back. */
    public static boolean isMissing(ServerLevel level, ResourceLocation shape) {
        return parts(level).stream()
                .anyMatch(part -> part.shape().id().equals(shape) && part.isMissing());
    }

    /** How many ticks players are warned of it. */
    public static int warningTicks(ResourceLocation shape) {
        return BreakShapes.get(shape).warningTicks();
    }

    /** Whether the whole of this part is gone. */
    public static boolean isBroken(ServerLevel level, ResourceLocation shape) {
        return parts(level).stream()
                .anyMatch(part -> part.shape().id().equals(shape) && part.isBroken());
    }

    public static List<Report> status(ServerLevel level) {
        return parts(level).stream().map(Part::report).toList();
    }

    static Collection<ResourceLocation> names() {
        return BreakShapes.names();
    }

    /** For the fluids beside ground that breaks or grows. */
    public static boolean holdsFluids(ServerLevel level, BlockPos pos) {
        for (Part part : parts(level)) {
            if (part.holdsFluids(pos)) {
                return true;
            }
        }
        return false;
    }

    private static List<Part> parts(ServerLevel level) {
        State state = levels.get(level);
        return state == null ? List.of() : state.parts;
    }

    static void whole(ServerLevel level, ResourceLocation shape) {
        whole.forEach(listener -> listener.accept(level, shape));
    }

    /**
     * For tests: forgets everything about the level that isn't on the disk and reads that again, as
     * a restart does. The chunks stay as they are.
     */
    public static void reload(ServerLevel level) {
        parts(level).forEach(Part::forget);
        levels.remove(level);
        load(level);
    }

    /** For tests: as if this chunk had last been saved before the blow. */
    public static void unmark(ServerLevel level, ChunkPos chunk) {
        parts(level).forEach(part -> part.unmark(chunk));
    }

    /** What was broken when the server stopped, whether it meant to stop or not. */
    private static void load(ServerLevel level) {
        List<Vault> found;
        try {
            found = Vault.all(level);
        } catch (IOException e) {
            SlopBosses.LOGGER.error("Can't look for broken parts of {}", level.dimension(), e);
            return;
        }
        for (Vault vault : found) {
            try {
                if (!vault.holds(Vault.LAND)) {
                    // It stopped while this was still being written, so nothing had gone yet.
                    vault.delete();
                    continue;
                }
                Part part = Part.load(level, vault);
                if (part.stage() == Part.Stage.GONE) {
                    // Nothing of it is missing.
                    part.settle();
                    continue;
                }
                levels.computeIfAbsent(level, key -> new State()).parts.add(part);
                keep(level, RETURN_TICKS);
                SlopBosses.LOGGER.info("{} is broken and will grow back", part.shape().id());
            } catch (IOException | RuntimeException e) {
                // Kept, so that nothing is lost for good.
                SlopBosses.LOGGER.error(
                        "What stood in a broken part can't be read. Please keep {}",
                        vault.folder(),
                        e);
            }
        }
    }

    /** Not for others to call: a block of the level has become another one. */
    public static void blockChanged(ServerLevel level, BlockPos pos, BlockState now) {
        if (!levels.isEmpty()) {
            parts(level).forEach(part -> part.blockChanged(pos, now));
        }
    }

    /**
     * Not for others to call: false if this chunk may not be saved yet.
     *
     * @param now whether there is no later time for it
     */
    public static boolean beforeSave(ServerLevel level, ChunkPos chunk, boolean now) {
        boolean ready = true;
        for (Part part : parts(level)) {
            ready &= part.beforeSave(chunk, now);
        }
        return ready;
    }

    /** Not for others to call: false if the entities of a chunk may not be saved. */
    public static boolean beforeSave(ServerLevel level, ChunkPos chunk, List<Entity> entities) {
        boolean ready = true;
        for (Part part : parts(level)) {
            ready &= part.beforeSave(chunk, entities);
        }
        return ready;
    }

    /** Not for others to call: a player is about to be saved, with what they ride. */
    public static void beforeSave(ServerPlayer player) {
        parts(player.serverLevel()).forEach(part -> part.beforeSave(player));
    }

    /**
     * Blocks whose mod is gone, for which some of a part waits.
     *
     * @param chunks how many of them stay broken
     */
    record Unknown(ResourceLocation shape, Set<String> names, int chunks) {}

    static List<Unknown> unknown(ServerLevel level) {
        return parts(level).stream()
                .filter(part -> part.waitingChunks() > 0)
                .map(part ->
                        new Unknown(
                                part.shape().id(),
                                Set.copyOf(part.unknown()),
                                part.waitingChunks()))
                .toList();
    }

    /**
     * Doesn't wait for them any longer: air comes back in their place, and the rest as it was.
     *
     * @return where a copy of the files is now
     * @throws JsonParseException if nothing waits, or it can't be done now
     */
    static Path giveUp(ServerLevel level, ResourceLocation shape) {
        for (Part part : parts(level)) {
            if (part.shape().id().equals(shape) && part.waitingChunks() > 0) {
                if (part.stage() != Part.Stage.SAVING && part.stage() != Part.Stage.BROKEN) {
                    throw new JsonParseException("wait until the rest has grown back");
                }
                try {
                    return part.giveUp();
                } catch (IOException e) {
                    SlopBosses.LOGGER.error("Can't give up on {}", shape, e);
                    throw new JsonParseException("the files can't be copied, see the log");
                }
            }
        }
        throw new JsonParseException("nothing of " + shape + " waits for a mod");
    }

    /** The ground may have gone, or come back, since they left. */
    private static void arrive(ServerLevel level, ServerPlayer player) {
        if (!player.isAlive() || !Rescue.walks(player)) {
            return;
        }
        BlockPos pos = player.blockPosition();
        for (Part part : parts(level)) {
            if (part.lacks(pos)) {
                Rescue.put(player, part.safe(player.position()));
                return;
            }
        }
        if (Rescue.buried(player) && breaks(level, pos)) {
            Rescue.unstick(player);
        }
    }

    /** Whether it is where parts of this dimension break off. */
    private static boolean breaks(ServerLevel level, BlockPos pos) {
        for (ResourceLocation id : BreakShapes.names()) {
            try {
                BreakShape shape = BreakShapes.get(id);
                if (shape.contains(pos.getX(), pos.getY(), pos.getZ())
                        && ArenaRules.now(level, shape.area())
                                .area()
                                .dimension()
                                .equals(level.dimension())) {
                    return true;
                }
            } catch (JsonParseException e) {
                // Logged when it was read.
            }
        }
        return false;
    }

    private static void tick(ServerLevel level) {
        arrived.entrySet()
                .removeIf(entry -> {
                    if (entry.getValue() != level) {
                        return false;
                    }
                    if (entry.getKey().serverLevel() == level) {
                        arrive(level, entry.getKey());
                    }
                    return true;
                });
        State state = levels.get(level);
        if (state == null || state.parts.isEmpty()) {
            return;
        }
        if (state.parts.stream().anyMatch(Part::isOpen)) {
            for (Predicate<ServerLevel> fight : keepers) {
                if (fight.test(level)) {
                    keep(level, LINGER_TICKS);
                }
            }
            if (level.getGameTime() >= state.until) {
                state.parts.forEach(part -> {
                    if (!part.dry()) {
                        part.restore();
                    }
                });
            }
        }
        long deadline = ArenaReset.nanos() + (long) (ArenaReset.millisPerTick() * 1_000_000);
        List<Part> parts = List.copyOf(state.parts);
        for (int i = 0; i < parts.size(); i++) {
            Part part = parts.get(i);
            // None takes the time of the others, or one side would fall long after the other.
            long now = ArenaReset.nanos();
            part.tick(now + Math.max(0, deadline - now) / (parts.size() - i));
            if (part.counted() && counting.containsKey(part)) {
                counting.remove(part).accept(part.report());
            }
        }
        state.parts.removeIf(Part::isGone);
    }
}
