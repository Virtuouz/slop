package io.github.virtuouz.slop.events;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/** One reverse search for the entire wave. Vanilla navigation also searches on block updates. */
final class Approach {
    static final class Budget {
        private final LinkedHashSet<Approach> queue = new LinkedHashSet<>();
        int slices;

        void tick() {
            slices = Math.min(2, queue.size());
            for (int i = 0; i < slices; i++) queue.removeFirst().granted = true;
        }
    }

    record Step(BlockPos pos, BlockPos next, int cost, UUID player, int height, int breaks) {}

    private final PriorityQueue<Step> frontier =
            new PriorityQueue<>(Comparator.comparingInt(Step::cost));
    private Map<BlockPos, Step> routes = new HashMap<>();
    private final ServerLevel level;
    private final Breach breach;
    private final Budget budget;
    private final boolean tall;
    private final Map<UUID, BlockPos> goals = new HashMap<>();
    private Map<BlockPos, Step> previous = new HashMap<>();
    private final ArrayList<BlockPos> candidates = new ArrayList<>();
    private int age;
    private boolean granted;

    Approach(ServerLevel level, Breach breach, Budget budget, boolean tall) {
        this.level = level;
        this.breach = breach;
        this.budget = budget;
        this.tall = tall;
    }

    void stop() {
        budget.queue.remove(this);
        frontier.clear();
        routes.clear();
        candidates.clear();
        goals.clear();
        previous.clear();
        granted = false;
    }

    void seek(Map<UUID, BlockPos> players) {
        boolean refresh =
                goals.isEmpty() || ++age >= 100 || !goals.keySet().equals(players.keySet());
        if (!refresh && age >= 10 && (frontier.isEmpty() || age >= 32)) {
            for (var entry : goals.entrySet())
                if (entry.getValue().distSqr(players.get(entry.getKey())) > 4) {
                    refresh = true;
                    break;
                }
        }
        if (!granted) {
            if (refresh) budget.queue.add(this);
            return;
        }
        granted = false;
        if (refresh) {
            // Keep steering distant mobs while a fresh search reaches them.
            var scratch = previous;
            previous = routes;
            routes = scratch;
            routes.clear();
            frontier.clear();
            candidates.clear();
            goals.clear();
            goals.putAll(players);
            age = 0;
            players.forEach((id, goal) -> {
                var start = new Step(goal, goal, 0, id, goal.getY(), 0);
                if (routes.putIfAbsent(goal, start) == null) frontier.add(start);
            });
        }
        expand();
        if (!frontier.isEmpty()) budget.queue.add(this);
        else previous.clear();
    }

    BlockPos candidate() {
        return candidates.isEmpty()
                ? null
                : candidates.get(level.random.nextInt(candidates.size()));
    }

    boolean preferConnected() {
        return !frontier.isEmpty() || routes.size() > 250;
    }

    Step next(BlockPos pos) {
        var step = routes.get(pos);
        return step == null ? previous.get(pos) : step;
    }

    private void expand() {
        // Leave room for steering the other waves on a contested tick.
        int cells = budget.slices == 1 ? 80 : 56;
        for (int i = 0; i < cells && !frontier.isEmpty(); i++) {
            if (routes.size() >= 3200) {
                frontier.clear();
                return;
            }
            var step = frontier.remove();
            boolean ladderBelow = Home.state(level, step.pos.below()).is(Blocks.LADDER);
            for (var side : Direction.Plane.HORIZONTAL) {
                var pos = step.pos.relative(side);
                if (visit(step, pos)) continue;
                // Reverse edges. An attacker can step up one or drop at most three.
                // Walk to the foot of a ladder before climbing. A diagonal jump
                // from the side can overshoot the first rung.
                if (!ladderBelow && passable(pos)) visit(step, pos.below());
                for (int dy = 1; dy <= 3; dy++) {
                    if (!passable(step.pos.above((tall ? 1 : 0) + dy))) break;
                    if (visit(step, pos.above(dy))) break;
                }
            }
            if (ladderBelow) visit(step, step.pos.below());
            if (Home.state(level, step.pos).is(Blocks.LADDER)) {
                visit(step, step.pos.above());
            }
        }
    }

    private boolean visit(Step from, BlockPos pos) {
        var known = routes.get(pos);
        if (known != null) return true;
        if (Math.abs(pos.getY() - from.height) > 12 || !floor(pos)) return false;
        if (tall
                && pos.getY() != from.pos.getY()
                && !passable((pos.getY() < from.pos.getY() ? pos : from.pos).above(2)))
            return false;
        int breaks = from.breaks;
        int cost = 1;
        if (!passable(pos)) {
            if (++breaks > breach.left || !breach.allowed(pos)) return false;
            cost += Home.state(level, pos).getBlock() instanceof DoorBlock ? 32 : 96;
        }
        if (tall
                && !passable(pos.above())
                && !(Home.state(level, pos).getBlock() instanceof DoorBlock)) {
            if (++breaks > breach.left || !breach.allowed(pos.above())) return false;
            cost += 96;
        }
        var step = new Step(pos, from.pos, from.cost + cost, from.player, from.height, breaks);
        if (cost == 1
                && pos.distSqr(goals.get(from.player)) >= 100
                && candidates.size() < 640
                && Home.state(level, pos).getFluidState().isEmpty()) candidates.add(pos);
        routes.put(pos, step);
        frontier.add(step);
        return true;
    }

    static boolean partial(BlockState state) {
        return state.is(Blocks.DIRT_PATH)
                || state.getBlock() instanceof StairBlock
                || state.getBlock() instanceof SlabBlock;
    }

    // Only use chunks already present, even at the edge of simulation distance.
    private boolean floor(BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return false;
        var below = pos.below();
        var state = chunk.getBlockState(below);
        return partial(state)
                || state.getFluidState().isEmpty() && state.isFaceSturdy(chunk, below, Direction.UP)
                || chunk.getBlockState(pos).is(Blocks.LADDER)
                || state.is(Blocks.LADDER)
                || state.is(Blocks.WATER)
                        && chunk.getBlockState(pos).is(Blocks.WATER)
                        && !chunk.getBlockState(pos.above()).is(Blocks.WATER);
    }

    boolean passable(BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return false;
        var state = chunk.getBlockState(pos);
        return state.isAir()
                || state.is(Blocks.WATER)
                || state.is(Blocks.LADDER)
                || state.getBlock() instanceof CarpetBlock
                || state.getFluidState().isEmpty()
                        && (Breach.open(state) || state.getCollisionShape(chunk, pos).isEmpty());
    }

    boolean walkable(BlockPos pos) {
        return floor(pos) && passable(pos) && (!tall || passable(pos.above()));
    }
}
