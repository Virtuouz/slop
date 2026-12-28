package io.github.virtuouz.slop.events;

import com.google.gson.JsonObject;
import io.github.virtuouz.slop.core.api.event.EventActions;
import io.github.virtuouz.slop.core.api.world.StructureSearch;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Lantern Line. The first bearer finds the way and all others walk exactly where it walked, so
 * the empty place among them is a point on the same path.
 */
final class LanternLine extends Encounter {
    record Options(String look, int bearers, int gap, int distance) {}

    private static final Component NAME = Component.literal("a Lantern Bearer");
    private static final double SPACING = 3;
    private static final double PACE = 0.12;
    private static final double FASTEST = 0.212; // a little below a player's walk
    private static final int DAWN = 23000;
    private static final int LAST_LIGHT = 23700;
    private static final int TOO_NEAR = 120;
    private static final double SEEN = 72;
    private static final double WET = 20; // blocks over water

    private final Options options;
    private final List<Figure> line = new ArrayList<>(); // no entry for the gap
    private final Deque<Vec3> trail = new ArrayDeque<>(); // the newest first, a step apart
    private final Map<UUID, Integer> walked = new HashMap<>();
    private Vec3 head;
    private float heading;
    private float wanted;
    private double pace = PACE;
    private double wet;
    @Nullable private BlockPos goal;
    private boolean searching;
    @Nullable private ServerPlayer walker;
    private int lost;
    private Figure light;
    private int ending = -1;
    private long lastDay;
    @Nullable private ServerPlayer striker;

    private LanternLine(Options options) {
        this.options = options;
    }

    static Supplier<EventActions.Action> read(JsonObject json) {
        var f = new Fields(json, "look", "bearers", "gap", "distance");
        int bearers = f.number("bearers", 3, 15, 7);
        var options =
                new Options(
                        json.has("look") ? f.text("look") : "lantern_bearer_a",
                        bearers,
                        f.number("gap", 1, bearers - 1, 4),
                        f.number("distance", 100, 2000, 600));
        return () -> new LanternLine(options);
    }

    @Override
    void begin() {
        lastDay = level.getDayTime();
        var player = nearest(context.origin().getCenter());
        if (player == null) {
            finish(Set.of());
            return;
        }
        // It crosses where most of its lights can be seen, in front of whoever looks if it can.
        float side = player.getRandom().nextBoolean() ? 90 : -90;
        Route best = null;
        for (int view : new int[] {0, 30, -30, 60, -60, 100, -100, 180})
            for (float across : new float[] {side, -side}) {
                var route = route(player, player.getYRot() + view, across);
                if (route != null && (best == null || route.seen > best.seen)) best = route;
            }
        if (best == null || best.seen < options.bearers / 2) {
            finish(Set.of());
            return;
        }
        place(best);
        search(new LongOpenHashSet(), 0);
    }

    private record Route(List<Vec3> steps, float yaw, int seen) {}

    /** The way in, already walked, so that the last one has a place too. */
    @Nullable
    private Route route(ServerPlayer player, float view, float across) {
        var way = way(view + across);
        var passes = player.position().add(way(view).scale(22));
        var steps = new ArrayList<Vec3>();
        int seen = 0;
        double next = 0;
        for (double back = 0; back <= (options.bearers + 1) * SPACING; back += PACE) {
            var at = onGround(passes.subtract(way.scale(26 + back)));
            if (at == null || Math.abs(at.y - player.getY()) > 14) return null;
            steps.add(at);
            // Where each of them will be when the line is in front of the player.
            if (back < next) continue;
            next += SPACING;
            var later = onGround(passes.subtract(way.scale(back - 12)));
            if (later != null && sees(player, later.add(0, 0.9, 0))) seen++;
        }
        return new Route(steps, view + across, seen);
    }

    private void place(Route route) {
        heading = route.yaw;
        wanted = route.yaw;
        head = route.steps.getFirst();
        trail.addAll(route.steps);
        for (int slot = 0; slot <= options.bearers; slot++) {
            if (slot == options.gap) continue;
            var figure = new Figure(level, options.look, NAME, 20);
            figure.struck = this::strike;
            figure.state("unlit");
            line.add(add(figure, behind(slot * SPACING), heading));
        }
        light = add(new Figure(level, "lantern_light", NAME, 20), gapPlace(), heading);
        light.state("unlit");
        light.struck = (striker, amount) -> false;
    }

    @Nullable
    private Vec3 onGround(Vec3 at) {
        double y = ground(at.x, at.z);
        return Double.isNaN(y) ? null : new Vec3(at.x, y, at.z);
    }

    /** Where the first one was when it had this much less behind it. */
    private Vec3 behind(double distance) {
        Vec3 last = head;
        for (var at : trail) {
            double step = Math.sqrt(last.subtract(at).horizontalDistanceSqr());
            if (step >= distance && step > 0) return last.lerp(at, distance / step);
            distance -= step;
            last = at;
        }
        return last;
    }

    private Vec3 gapPlace() {
        return behind(options.gap * SPACING);
    }

    /** Places of the POI engine first, then old things of the game itself. */
    private void search(LongOpenHashSet without, int tries) {
        search(without, tries, true);
    }

    private void search(LongOpenHashSet without, int tries, boolean places) {
        var known = TagKey.create(Registries.STRUCTURE, SlopEvents.id("lantern_line_leads_to"));
        searching = true;
        boolean begun =
                StructureSearch.near(level, context.origin(), options.distance)
                        .only(structure ->
                                places
                                        ? structure
                                                .unwrapKey()
                                                .filter(key ->
                                                        key.location()
                                                                .getNamespace()
                                                                .equals("slop_poi"))
                                                .isPresent()
                                        : structure.is(known))
                        .except(without)
                        .start(
                                "slop_events",
                                context.run(),
                                () -> searching,
                                found -> {
                                    if (!searching) return;
                                    searching = false;
                                    if (found.isEmpty()) {
                                        if (places) search(without, tries, false);
                                        return;
                                    }
                                    var place = found.get();
                                    double far =
                                            Math.sqrt(
                                                    place.pos()
                                                            .getCenter()
                                                            .subtract(head)
                                                            .horizontalDistanceSqr());
                                    if ((far < TOO_NEAR || overSea(place.pos())) && tries < 8) {
                                        without.add(place.chunk().toLong());
                                        search(without, tries + 1, places);
                                    } else if (!overSea(place.pos())) goal = place.pos();
                                },
                                () -> searching = false);
        if (!begun) searching = false;
    }

    /** Asks only for biomes, as most of the land between isn't there yet. */
    private boolean overSea(BlockPos place) {
        var way = place.getCenter().subtract(head);
        int steps = (int) (way.horizontalDistance() / 16);
        int wide = 0;
        for (int i = 1; i <= steps; i++) {
            var at = head.add(way.scale((double) i / steps));
            var biome =
                    level.getUncachedNoiseBiome(
                            (int) Math.floor(at.x) >> 2,
                            level.getSeaLevel() >> 2,
                            (int) Math.floor(at.z) >> 2);
            wide = biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) ? wide + 1 : 0;
            if (wide > 1) return true;
        }
        return false;
    }

    @Override
    void step() {
        for (int i = 0; i < line.size(); i++) if (age == 10 + i * 9) line.get(i).state("walk");
        if (ending >= 0) {
            end();
            return;
        }
        long now = level.getDayTime();
        // Whoever sleeps or changes the time skips the rest of the way.
        if (now - lastDay > 200 || now < lastDay) {
            vanish();
            finish(Set.of());
            return;
        }
        lastDay = now;
        if (!lead() || wet > WET) {
            vanish();
            finish(cameAlong());
            return;
        }
        for (int i = 0; i < line.size(); i++) {
            int slot = i < options.gap ? i : i + 1;
            var figure = line.get(i);
            var at = behind(slot * SPACING);
            var way = at.subtract(figure.position());
            figure.setPos(at);
            if (way.horizontalDistanceSqr() > 1e-5)
                figure.turn(Mth.approachDegrees(figure.getYRot(), yaw(way), 8));
        }
        company();
        if (age % 20 == 0) {
            context.follow(BlockPos.containing(head));
            boolean watched =
                    players().stream()
                            .anyMatch(p -> line.stream().anyMatch(f -> f.closerThan(p, SEEN)));
            if (!watched) {
                vanish();
                finish(Set.of());
                return;
            }
        }
        long time = Math.floorMod(now, 24000L);
        boolean there =
                goal != null && goal.getCenter().subtract(head).horizontalDistanceSqr() < 12 * 12;
        // The last stretch may take them into the gray of the morning.
        long morning = time < 12000 ? time + 24000 : time;
        if (there || morning >= (goal == null ? DAWN : LAST_LIGHT)) {
            ending = 0;
            for (var figure : line) figure.state("arrive");
            light.state("unlit");
        }
    }

    private boolean lead() {
        var at = gapPlace();
        double ideal = PACE;
        if (walker != null) {
            var way = way(heading);
            double ahead = walker.position().subtract(at).dot(way);
            ideal = Mth.clamp(0.17 + ahead * 0.05, 0.09, FASTEST);
        }
        pace += Mth.clamp(ideal - pace, -0.004, 0.004);
        if (age % 5 == 0) wanted = findWay();
        heading = Mth.approachDegrees(heading, wanted, 3);
        var next = onGround(head.add(way(heading).scale(pace)));
        if (next == null) return false;
        // Up a step or down a slope without a jolt.
        head = new Vec3(next.x, head.y + Mth.clamp(next.y - head.y, -0.22, 0.22), next.z);
        boolean water = level.getFluidState(BlockPos.containing(head).below()).is(FluidTags.WATER);
        wet = water ? wet + pace : 0;
        trail.addFirst(head);
        while (trail.size() > 1200) trail.removeLast();
        return true;
    }

    /** The direction with the easiest ground that still leads there. */
    private float findWay() {
        float straight = goal == null ? heading : yaw(goal.getCenter().subtract(head));
        float best = straight;
        double least = Double.MAX_VALUE;
        for (int turn = -105; turn <= 105; turn += 15) {
            float yaw = straight + turn;
            var way = way(yaw);
            double cost = Math.abs(turn) * 0.03 + Math.abs(Mth.wrapDegrees(yaw - heading)) * 0.02;
            double last = head.y;
            for (int step = 1; step <= 10; step++) {
                var at = onGround(head.add(way.scale(step)));
                if (at == null) {
                    cost += 3;
                    break;
                }
                double climb = Math.abs(at.y - last);
                if (climb > 1.1) cost += 4 + climb * 2;
                last = at.y;
                cost += trouble(BlockPos.containing(at));
            }
            if (cost < least) {
                least = cost;
                best = yaw;
            }
        }
        return best;
    }

    private double trouble(BlockPos feet) {
        var floor = level.getBlockState(feet.below());
        // Over a brook if there is no other way, but never out to sea.
        if (floor.getFluidState().is(FluidTags.WATER)) return 6;
        if (floor.is(Blocks.LAVA) || floor.is(Blocks.MAGMA_BLOCK) || floor.is(Blocks.CACTUS))
            return 40;
        if (floor.is(BlockTags.LOGS)) return 5;
        return io.github.virtuouz.slop.core.api.placed.PlacedBlocks.isPlaced(level, feet.below())
                ? 8
                : 0;
    }

    /** Who walks in the empty place, and who goes along beside them. */
    private void company() {
        var at = gapPlace();
        if (walker != null) {
            boolean in = near(walker) && inPlace(walker, at, 2.4);
            lost = in ? 0 : lost + 1;
            if (lost > 60 || !near(walker)) {
                walker = null;
                light.state("unlit");
                sound(at, SoundEvents.CANDLE_EXTINGUISH, 0.8, 0.6);
            }
        } else if (age > 60) {
            for (var player : players()) {
                if (!inPlace(player, at, 1.3)) continue;
                walker = player;
                lost = 0;
                light.state("walk");
                sound(at, SoundEvents.SOUL_ESCAPE.value(), 1.2, 0.5);
                break;
            }
        }
        light.setPos(at);
        light.turn(heading);
        if (walker != null)
            for (var player : players())
                if (player.position().closerThan(at, 14))
                    walked.merge(player.getUUID(), 1, Integer::sum);
        // The two beside the gap look at whoever comes close to it.
        for (int i : new int[] {options.gap - 1, options.gap}) {
            var figure = line.get(i);
            var guest = level.getNearestPlayer(figure, 7);
            if (guest != null && walker == null) figure.lookAt(guest.getEyePosition());
            else {
                figure.setYHeadRot(figure.getYRot());
                figure.setXRot(0);
            }
        }
    }

    private static boolean inPlace(ServerPlayer player, Vec3 at, double range) {
        var off = player.position().subtract(at);
        return Math.abs(off.y) < 3 && off.horizontalDistanceSqr() < range * range;
    }

    private boolean strike(ServerPlayer player, float amount) {
        if (ending >= 0) return false;
        ending = 0;
        striker = player;
        for (var figure : line) {
            figure.state("dark");
            sound(figure.position(), SoundEvents.CANDLE_EXTINGUISH, 1, 0.5);
        }
        light.state("unlit");
        sound(player.position(), SoundEvents.WARDEN_HEARTBEAT, 1.5, 0.5);
        return false;
    }

    private void end() {
        ending++;
        if (striker != null) {
            // They only stand and look, until they are not there any more.
            if (ending > 8)
                for (var figure : line) {
                    float to = yaw(striker.position().subtract(figure.position()));
                    figure.turn(Mth.approachDegrees(figure.getYRot(), to, 14));
                    figure.lookAt(striker.getEyePosition());
                }
            if (ending >= 90) {
                vanish();
                finish(Set.of());
            }
            return;
        }
        var guest = nearest(head);
        if (guest != null && ending > 10)
            for (var figure : line) figure.lookAt(guest.getEyePosition());
        int first = 70;
        if (ending >= first && (ending - first) % 12 == 0) {
            int i = line.size() - 1 - (ending - first) / 12;
            if (i >= 0) {
                line.get(i).state("out");
                sound(line.get(i).position(), SoundEvents.CANDLE_EXTINGUISH, 1, 0.7);
            }
        }
        if (ending >= first + line.size() * 12 + 30) {
            vanish();
            finish(cameAlong());
        }
    }

    /** Half a minute beside whoever walked in the place counts. */
    @Override
    protected List<UUID> cameAlong() {
        return walked.entrySet().stream()
                .filter(e -> e.getValue() >= 600)
                .map(Map.Entry::getKey)
                .toList();
    }

    @Override
    public void close() {
        searching = false;
        super.close();
    }

    // For tests.
    @Nullable
    ServerPlayer walker() {
        return walker;
    }

    static ResourceLocation places() {
        return SlopEvents.id("lantern_line_leads_to");
    }
}
