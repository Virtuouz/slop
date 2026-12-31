package io.github.virtuouz.slop.combat.impl.move.hit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class HurtSweepTest {
    private record Scene(List<Target> targets) implements Field {
        @Override
        public List<Target> near(AABB box) {
            return targets;
        }

        @Override
        public boolean clear(Vec3 a, Vec3 b) {
            return true;
        }

        @Override
        public double eyes() {
            return 1.62;
        }
    }

    private static Run sword() throws IOException {
        var dir =
                Path.of(
                        System.getProperty("slop.combat.folder"),
                        "src/main/resources/data/slop_combat/slop_combat");
        var graph =
                Graph.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        Files.readString(dir.resolve("graph/sword.json"))))
                        .getOrThrow();
        var path =
                BladePath.CODEC
                        .parse(
                                JsonOps.INSTANCE,
                                JsonParser.parseString(
                                        Files.readString(dir.resolve("path/sword.json"))))
                        .getOrThrow();
        var id = ResourceLocation.parse("slop_combat:sword");
        var plan = Plan.of(id, graph, key -> path).getOrThrow();
        return Run.begin(
                        1,
                        plan,
                        new Ask(id, 1.6, 1, 1, false, Set.of(), Steering.NONE),
                        0,
                        leap -> true)
                .orElseThrow();
    }

    private static Stand attacker(Run sword, double t) {
        return new Stand(new Vec3(2.2 - sword.stepped(t).z, .5, 3.5), 90, 0);
    }

    private static List<Contact> contacts(Run sword, int tick, List<Target> targets) {
        var footing = new Footing(tick, attacker(sword, tick - 1), attacker(sword, tick), true);
        return Sweep.find(
                1,
                sword,
                sword.part().blows().getFirst(),
                footing,
                Math.max(tick - 1, 3.2),
                tick,
                new Scene(targets),
                id -> true);
    }

    private static AABB part(double x, double y, double z) {
        Vec3 center = new Vec3(x, y, z);
        return new AABB(center, center).inflate(.25);
    }

    // The still variant of the trial dagger dash, sampled at server ticks 3, 4 and 5.
    private static final List<List<AABB>> DASH =
            List.of(
                    List.of(
                            part(0, .97137, 1.936),
                            part(0, 1.10058, 2.38659),
                            part(-.00076, 1.10849, 2.83929)),
                    List.of(
                            part(0, .93384, 3.564),
                            part(0, 1.10549, 4.00019),
                            part(-.11275, 1.23596, 4.41885)),
                    List.of(
                            part(0, .60608, 4.9573),
                            part(-.00912, .99646, 5.21446),
                            part(-.05524, 1.40724, 5.39633)));

    private static List<Target> dash(int tick) {
        var a = DASH.get(tick - 4);
        var b = DASH.get(tick - 3);
        return List.of(
                new Target(9, a.get(0), b.get(0)),
                new Target(9, a.get(1), b.get(1)),
                new Target(9, a.get(2), b.get(2)));
    }

    @Test
    void cutFromASlabMissesTheTiltedDash() throws IOException {
        Run sword = sword();
        var box = new AABB(-.3, 0, -.3, .3, 1.8, .3);
        var old = new Target(9, box.move(0, 0, 1.936), box.move(0, 0, 3.564));
        var hit = contacts(sword, 4, List.of(old));
        assertEquals(1, hit.size());
        var earlier = new Target(9, box.move(.2, 0, 1.936), box.move(.2, 0, 3.564));
        var together = contacts(sword, 4, List.of(old, earlier));
        assertEquals(1, together.size());
        assertEquals(
                Math.min(
                        hit.getFirst().time(),
                        contacts(sword, 4, List.of(earlier)).getFirst().time()),
                together.getFirst().time());
        assertTrue(contacts(sword, 4, dash(4)).isEmpty());
        assertTrue(contacts(sword, 5, dash(5)).isEmpty());
    }
}
