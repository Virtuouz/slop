package io.github.virtuouz.slop.poi.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.poi.planner.FamilyPacks;
import io.github.virtuouz.slop.poi.planner.Planner;
import io.github.virtuouz.slop.poi.planner.Recipe;
import io.github.virtuouz.slop.poi.planner.plan.Marker;
import io.github.virtuouz.slop.poi.planner.plan.Plan;
import io.github.virtuouz.slop.poi.planner.plan.Pos;
import io.github.virtuouz.slop.poi.planner.plan.Room;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Who stands where in the Watch House, and what its barrels hold. */
class ResidentsTest {
    private static final int SEEDS = 60;
    private static final List<Plan> PLANS = new ArrayList<>();
    private static Recipe recipe;

    @BeforeAll
    static void plan() throws IOException {
        recipe = FamilyPacks.recipe("watch_house");
        for (long seed = 0; seed < SEEDS; seed++) {
            PLANS.add(
                    Planner.standard()
                            .plan(recipe, FamilyPacks.site(recipe, seed), seed)
                            .plan()
                            .orElseThrow());
        }
    }

    private static List<Marker> in(Plan plan, String room, Marker.Kind kind) {
        Set<Integer> spots = new HashSet<>();
        for (Room one : plan.rooms()) {
            if (plan.map().spots().get(one.spot()).room().orElse("").endsWith("/" + room)) {
                spots.add(one.spot());
            }
        }
        return plan.markers().stream()
                .filter(m -> m.kind() == kind && spots.contains(m.spot()))
                .toList();
    }

    /** Mud is the lowest course of the loopholes, so somebody stands behind each of them. */
    @Test
    void loopholesAreManned() {
        for (Plan plan : PLANS) {
            List<Marker> mud =
                    in(plan, "gate_hall", Marker.Kind.FURNITURE).stream()
                            .filter(m -> m.id().equals("minecraft:packed_mud"))
                            .toList();
            List<Marker> posts = in(plan, "gate_hall", Marker.Kind.POST);
            assertEquals(mud.size(), posts.size(), "seed " + plan.seed());
            for (Marker post : posts) {
                Pos before =
                        switch (post.facing()) {
                            case NORTH -> at(post.pos(), 0, -1);
                            case EAST -> at(post.pos(), 1, 0);
                            case SOUTH -> at(post.pos(), 0, 1);
                            case WEST -> at(post.pos(), -1, 0);
                        };
                assertTrue(
                        mud.stream().anyMatch(m -> m.pos().equals(before)),
                        "looks through no hole in seed " + plan.seed());
            }
        }
    }

    private static Pos at(Pos pos, int x, int z) {
        return new Pos(pos.x() + x, pos.y(), pos.z() + z);
    }

    @Test
    void someoneIsHeldBehindBars() {
        for (Plan plan : PLANS) {
            List<Marker> held = in(plan, "cell_block", Marker.Kind.CAPTIVE);
            assertFalse(held.isEmpty(), "nobody is held in seed " + plan.seed());
            var blocks = BlockPictures.draw(saved(plan)).blocks;
            for (Marker captive : held) {
                Pos pos = captive.pos();
                // From the cell nothing that is open leads on.
                Set<Pos> reached = new HashSet<>();
                List<Pos> open = new ArrayList<>(List.of(pos));
                while (!open.isEmpty()) {
                    Pos next = open.remove(open.size() - 1);
                    BlockState state =
                            blocks.getOrDefault(
                                    new net.minecraft.core.BlockPos(next.x(), next.y(), next.z()),
                                    Blocks.AIR.defaultBlockState());
                    boolean free =
                            state.isAir()
                                    || state.getCollisionShape(
                                                    net.minecraft.world.level.EmptyBlockGetter
                                                            .INSTANCE,
                                                    net.minecraft.core.BlockPos.ZERO)
                                            .isEmpty();
                    if (!free || state.getBlock() instanceof IronBarsBlock || !reached.add(next)) {
                        continue;
                    }
                    assertTrue(reached.size() < 8, "the cell is open in seed " + plan.seed());
                    open.addAll(
                            List.of(
                                    at(next, 1, 0),
                                    at(next, -1, 0),
                                    at(next, 0, 1),
                                    at(next, 0, -1)));
                }
            }
        }
    }

    @Test
    void nobodyStandsInTheFurniture() {
        for (Plan plan : PLANS) {
            Set<Pos> solid = new HashSet<>();
            for (Marker marker : plan.markers()) {
                if (marker.kind() == Marker.Kind.FURNITURE || marker.kind() == Marker.Kind.LOOT) {
                    solid.add(marker.pos());
                }
            }
            for (Marker marker : plan.markers()) {
                if (marker.kind() == Marker.Kind.MOB || marker.kind() == Marker.Kind.POST) {
                    Pos pos = marker.pos();
                    assertFalse(
                            solid.contains(pos)
                                    || solid.contains(new Pos(pos.x(), pos.y() + 1, pos.z())),
                            "somebody stands in something in seed " + plan.seed());
                }
            }
        }
    }

    @Test
    void barrelsHoldWhatTheRoomIsFor() {
        int kitchens = 0;
        int empty = 0;
        for (Plan plan : PLANS) {
            for (Marker barrel : in(plan, "kitchen", Marker.Kind.LOOT)) {
                if (barrel.container().isPresent()) {
                    assertEquals("slop_poi:themes/small/kitchen", barrel.table());
                    assertTrue(barrel.container().get().startsWith("minecraft:barrel["));
                    kitchens++;
                }
            }
            for (Marker chest : in(plan, "armory", Marker.Kind.LOOT)) {
                if (chest.container().filter(b -> b.startsWith("minecraft:vault")).isPresent()) {
                    assertEquals("slop_poi:themes/vault", chest.table());
                    continue;
                }
                String small = chest.container().isPresent() ? "small/" : "";
                assertEquals("slop_poi:themes/" + small + "armory", chest.table());
            }
            empty +=
                    (int)
                            in(plan, "kitchen", Marker.Kind.FURNITURE).stream()
                                    .filter(m -> m.id().startsWith("minecraft:barrel["))
                                    .count();
        }
        assertTrue(kitchens > 10, "only " + kitchens + " filled barrels in the kitchens");
        assertTrue(empty > 0, "every barrel is filled");
    }

    @Test
    void plansAreSavedWithTheirResidents() {
        for (Plan plan : PLANS) {
            var saved =
                    Plan.CODEC
                            .encodeStart(com.mojang.serialization.JsonOps.INSTANCE, plan)
                            .getOrThrow();
            assertEquals(
                    Optional.of(plan),
                    Plan.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, saved).result());
        }
    }

    private static SavedPlace saved(Plan plan) {
        return BlockPictures.place(recipe, plan, FamilyPacks.site(recipe, plan.seed()));
    }
}
