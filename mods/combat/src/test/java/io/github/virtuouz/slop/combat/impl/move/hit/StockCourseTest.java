package io.github.virtuouz.slop.combat.impl.move.hit;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
import io.github.virtuouz.slop.combat.impl.move.engine.Course;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Repeated stock lights against moving boxes. Neither gear rolls nor mob AI affect the replay. */
class StockCourseTest implements Field, Course.Striker {
    private final List<Target> crowd = new ArrayList<>();
    private int hits;

    public boolean able(Run run) {
        return true;
    }

    public boolean strike(Run run, Graph.Blow blow, Contact contact) {
        hits++;
        return true;
    }

    public List<Target> near(AABB bounds) {
        return crowd;
    }

    public boolean clear(Vec3 from, Vec3 to) {
        return true;
    }

    public double eyes() {
        return 1.62;
    }

    private static <T> T sword(String folder, Codec<T> codec) throws IOException {
        String file = "/data/slop_combat/slop_combat/" + folder + "/sword.json";
        try (var stream = StockCourseTest.class.getResourceAsStream(file)) {
            return codec.parse(
                            JsonOps.INSTANCE,
                            JsonParser.parseString(
                                    new String(stream.readAllBytes(), StandardCharsets.UTF_8)))
                    .getOrThrow();
        }
    }

    @Test
    void stockSwordsKeepTheirContactCounts() throws IOException {
        var id = ResourceLocation.parse("slop_combat:sword");
        var path = sword("path", BladePath.CODEC);
        var plan = Plan.of(id, sword("graph", Graph.CODEC), clip -> path).getOrThrow();
        var random = new Random(840);
        var feet = new Stand(Vec3.ZERO, 0, 0);
        List<Integer> totals = new ArrayList<>();
        for (int players : new int[] {1, 10, 30}) {
            hits = 0;
            for (int actor = 1; actor <= players; actor++) {
                for (int light = 1; light <= 10; light++) {
                    crowd.clear();
                    for (int target = 0; target < 24; target++) {
                        Vec3 base =
                                new Vec3(random.nextDouble() * 4 - 2, 0, random.nextDouble() * 3);
                        var box = new AABB(base, base.add(.45, 1.8, .45));
                        crowd.add(new Target(100 + target, box, box));
                    }
                    var ask = new Ask(id, 1.6, 1, 1, actor % 2 == 0, Set.of(), Steering.NONE);
                    var course =
                            new Course(
                                    actor, Run.begin(light, plan, ask, 0, r -> true).orElseThrow());
                    for (int tick = 1; tick <= 8; tick++) {
                        crowd.replaceAll(target ->
                                new Target(
                                        target.id(),
                                        target.to(),
                                        target.to().move(random.nextDouble() * .4 - .2, 0, 0)));
                        course.tick(new Footing(tick, feet, feet, true), this, this);
                    }
                }
            }
            totals.add(hits);
        }
        assertEquals(List.of(47, 529, 1550), totals);
    }
}
