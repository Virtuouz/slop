package io.github.virtuouz.slop.events;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.PriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DoorBlock;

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

    private record Step(BlockPos pos, BlockPos next, int cost) {}

    private final PriorityQueue<Step> frontier =
            new PriorityQueue<>(Comparator.comparingInt(Step::cost));
    private final Map<BlockPos, Step> routes = new HashMap<>();
    private final ServerLevel level;
    private final Breach breach;
    private final Budget budget;
    private final boolean tall;
    private BlockPos goal;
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
        goal = null;
        granted = false;
    }

    void seek(BlockPos player) {
        boolean refresh = goal == null || ++age >= 100 || age >= 10 && goal.distSqr(player) > 4;
        if (!granted) {
            if (refresh) budget.queue.add(this);
            return;
        }
        // Do the work inside the owning run, so an exception only cancels that event.
        granted = false;
        if (refresh) {
            frontier.clear();
            routes.clear();
            goal = player;
            age = 0;
            var start = new Step(goal, goal, 0);
            routes.put(goal, start);
            frontier.add(start);
        }
        expand();
        if (!frontier.isEmpty()) budget.queue.add(this);
    }

    BlockPos next(BlockPos pos) {
        var step = routes.get(pos);
        return step == null ? null : step.next;
    }

    private void expand() {
        for (int i = 0; i < 80 && !frontier.isEmpty(); i++) {
            if (routes.size() >= 3200) {
                frontier.clear();
                return;
            }
            var step = frontier.remove();
            if (routes.get(step.pos) != step) continue;
            for (var side : Direction.Plane.HORIZONTAL) {
                var pos = step.pos.relative(side);
                if (!visit(step, pos) && !visit(step, pos.above())) visit(step, pos.below());
            }
        }
    }

    private boolean visit(Step from, BlockPos pos) {
        var known = routes.get(pos);
        if (known != null) return true;
        if (Math.abs(pos.getY() - goal.getY()) > 5 || !floor(pos)) return false;
        if (tall
                && pos.getY() != from.pos.getY()
                && !passable((pos.getY() < from.pos.getY() ? pos : from.pos).above(2)))
            return false;
        int cost = 1;
        if (!passable(pos)) {
            if (!breach.allowed(pos)) return false;
            cost += Home.state(level, pos).getBlock() instanceof DoorBlock ? 32 : 96;
        }
        if (tall
                && !passable(pos.above())
                && !(Home.state(level, pos).getBlock() instanceof DoorBlock)) {
            if (!breach.allowed(pos.above()) || cost > 1 && breach.left < 2) return false;
            cost += 96;
        }
        var step = new Step(pos, from.pos, from.cost + cost);
        routes.put(pos, step);
        frontier.add(step);
        return true;
    }

    // Only use the chunk that is already present, even at the edge of simulation distance.
    private boolean floor(BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return false;
        var below = pos.below();
        var state = chunk.getBlockState(below);
        return state.is(Blocks.DIRT_PATH)
                || state.getFluidState().isEmpty()
                        && state.isFaceSturdy(chunk, below, Direction.UP);
    }

    boolean passable(BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return false;
        var state = chunk.getBlockState(pos);
        return state.isAir()
                || state.getBlock() instanceof CarpetBlock
                || state.getFluidState().isEmpty()
                        && (Breach.open(state) || state.getCollisionShape(chunk, pos).isEmpty());
    }

    boolean walkable(BlockPos pos) {
        return floor(pos) && passable(pos) && (!tall || passable(pos.above()));
    }
}
