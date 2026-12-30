package io.github.virtuouz.slop.combat.impl.move.hit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Field;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Target;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** R05. Keep the feet fixed so that only the edge gains reach. */
class SurfaceSweepTest {
    private static final Stand LEVEL = new Stand(Vec3.ZERO, 0, 0);
    private static final AABB OUTER = cube(new Vec3(-0.277, 0.894, 1.638));
    private static final double EXTENDED = 1.08 / 0.90;

    private final Plan sword;

    SurfaceSweepTest() throws IOException {
        ResourceLocation id = ResourceLocation.parse("slop_combat:sword");
        BladePath path = read(BladePath.CODEC, "path");
        sword =
                Plan.of(id, read(Graph.CODEC, "graph"), clip -> id.equals(clip) ? path : null)
                        .getOrThrow();
    }

    private static <T> T read(Codec<T> codec, String folder) throws IOException {
        String file = "/data/slop_combat/slop_combat/" + folder + "/sword.json";
        try (var input = SurfaceSweepTest.class.getResourceAsStream(file)) {
            assertNotNull(input, file);
            String json = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
        }
    }

    private Run wrath(double length, boolean mirrored) {
        Ask ask = new Ask(sword.id(), 1.6, length, 1, mirrored, Set.of(), Steering.NONE);
        return Run.begin(1, sword, ask, 0, leap -> true).orElseThrow();
    }

    private static AABB cube(Vec3 center) {
        return new AABB(center, center).inflate(0.01);
    }

    private record Room(Target victim, AABB... solids) implements Field {
        Room(AABB box, AABB... solids) {
            this(new Target(2, box, box), solids);
        }

        @Override
        public List<Target> near(AABB box) {
            return List.of(victim);
        }

        @Override
        public boolean clear(Vec3 from, Vec3 to) {
            for (AABB solid : solids) {
                if (solid.contains(from) || solid.clip(from, to).isPresent()) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public double eyes() {
            return 1.62;
        }
    }

    private static List<Contact> hits(Run run, Stand stand, Room room, int tick) {
        Graph.Blow blow = run.part().blows().getFirst();
        Footing feet = new Footing(tick, stand, stand, true);
        double from = Math.max(tick - 1, run.time(blow.at().first()));
        return Sweep.find(1, run, blow, feet, from, tick, room, id -> true);
    }

    private static double gap(Run run, Stand stand, double time, AABB box) {
        Graph.Blow blow = run.part().blows().getFirst();
        Vec3 nearest = Sweep.closest(run.edge(blow, stand, time), box);
        return Math.sqrt(box.distanceToSqr(nearest)) - blow.radius();
    }

    @Test
    void extraLengthAloneReachesTheOuterCube() {
        Run plain = wrath(1, false);
        Run longer = wrath(EXTENDED, false);
        AABB inner = cube(new Vec3(-0.291, 0.853, 1.463));
        assertEquals(-0.05, gap(plain, LEVEL, 4, inner), 1e-6);
        assertEquals(1, hits(plain, LEVEL, new Room(inner), 4).size());

        // C1 will tie this stretch to the actual weapon.
        assertEquals(0.11763, gap(plain, LEVEL, 4, OUTER), 1e-5);
        assertEquals(-0.05, gap(longer, LEVEL, 4, OUTER), 1e-6);
        Room room = new Room(OUTER);
        assertTrue(hits(plain, LEVEL, room, 4).isEmpty());
        assertTrue(hits(plain, LEVEL, room, 5).isEmpty());
        assertEquals(1, hits(longer, LEVEL, room, 4).size());
    }

    @Test
    void bothHandsReachTheTiltedTipAtSteepAim() {
        for (boolean mirrored : new boolean[] {false, true}) {
            for (int pitch : new int[] {-85, 85}) {
                Stand stand = new Stand(Vec3.ZERO, 0, pitch);
                Vector3d tip = new Vector3d(mirrored ? 0.277 : -0.277, 0.894, 1.638);
                AABB box = cube(stand.world(tip, 45, 1.23));
                Run longer = wrath(EXTENDED, mirrored);
                assertEquals(-0.05, gap(longer, stand, 4, box), 1e-6);
                assertEquals(1, hits(longer, stand, new Room(box), 4).size());
                assertTrue(hits(wrath(1, mirrored), stand, new Room(box), 4).isEmpty());
            }
        }
    }

    @Test
    void movingCubeCrossesBetweenClearEndpoints() {
        Run run = wrath(1, false);
        Graph.Blow blow = run.part().blows().getFirst();
        AABB middle = cube(run.edge(blow, LEVEL, 3.6).getLast());
        Target crossing = new Target(2, middle.move(-0.6, 0, 0), middle.move(0.4, 0, 0));
        assertTrue(gap(run, LEVEL, 3.2, crossing.at(0.2)) > Sweep.NEAR);
        assertEquals(-0.05, gap(run, LEVEL, 3.6, crossing.at(0.6)), 1e-6);
        assertTrue(gap(run, LEVEL, 4, crossing.to()) > Sweep.NEAR);
        Contact hit = hits(run, LEVEL, new Room(crossing), 4).getFirst();
        assertTrue(hit.time() > 3.2 && hit.time() < 3.6);
        AABB box = crossing.at(hit.time() - 3);
        assertEquals(0, box.distanceToSqr(hit.place()), 1e-12);
        assertTrue(gap(run, LEVEL, hit.time(), box) <= Sweep.NEAR);
    }

    @Test
    void shaftMeetsCornerBeforeVictimButOnlyTheEyeRayBlocksTheHit() {
        Run run = wrath(EXTENDED, false);
        Graph.Blow blow = run.part().blows().getFirst();
        AABB corner = new AABB(-1.2, -0.18, 0.9, -0.2, 0.82, 1.9);
        Room room = new Room(OUTER, corner);
        Footing feet = new Footing(4, LEVEL, LEVEL, true);
        Sweep.Touch stone = Sweep.first(run, blow, feet, 3.2, 4, new Target(3, corner, corner));
        assertNotNull(stone);
        Contact open = hits(run, LEVEL, new Room(OUTER), 4).getFirst();
        assertTrue(stone.time() < open.time());
        Vec3 grip = run.world(blow.track(), Vec3.ZERO, LEVEL, open.time());
        Vec3 tip = run.edge(blow, LEVEL, open.time()).getLast();
        assertTrue(corner.clip(grip, tip).isPresent());
        assertTrue(corner.distanceToSqr(tip) > blow.radius() * blow.radius());
        Vec3 eyes = new Vec3(0, room.eyes(), 0);
        assertTrue(room.clear(eyes, open.place()));

        // C2 must stop the cut at the earlier solid even with a clear eye ray.
        assertEquals(List.of(open), hits(run, LEVEL, room, 4));
        Room wall = new Room(OUTER, new AABB(-1, 0, 0.5, 1, 2, 1.5));
        assertTrue(!wall.clear(eyes, open.place()));
        assertTrue(hits(run, LEVEL, wall, 4).isEmpty());
    }
}
