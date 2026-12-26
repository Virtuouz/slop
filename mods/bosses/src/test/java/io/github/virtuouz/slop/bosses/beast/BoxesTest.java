package io.github.virtuouz.slop.bosses.beast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.entity.PartSpec;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** Her hitboxes are where she is drawn. */
class BoxesTest {
    // The tests run in build/run/test.
    private static final Path TABLE =
            Path.of("../../../src/main/resources" + Boxes.FILE).normalize();

    private static final Map<String, String> BONES =
            Map.of(
                    "head", "head",
                    "body", "chest",
                    "scythe_right", "scythe_right_blade",
                    "scythe_left", "scythe_left_blade");

    /** All that she plays once in a fight. How she stands and runs is in her kind. */
    private static final List<String> CLIPS =
            List.of(
                    "swipe_right",
                    "swipe_left",
                    "swipe_right_follow",
                    "swipe_left_follow",
                    "swipe_both",
                    "swipe_both_follow",
                    "swipe_both_follow_left",
                    "dive",
                    "rise",
                    "uppercut",
                    "pool_swipe",
                    "portal_dash",
                    "volley");

    private final Drawn drawn = new Drawn("morwenna_beast");
    private final BossKind kind =
            Bosses.kinds().stream()
                    .filter(one -> one.name().equals("morwenna_beast"))
                    .findFirst()
                    .orElseThrow();

    @Test
    void theTableIsUpToDate() throws IOException {
        StringBuilder now = new StringBuilder("{\n");
        for (String clip : CLIPS) {
            now.append("  \"").append(clip).append("\": {\n");
            for (int i = 0; i < kind.parts().size(); i++) {
                PartSpec part = kind.parts().get(i);
                now.append("    \"").append(part.name()).append("\": [");
                int last = (int) Math.round(drawn.seconds(clip) * 20);
                for (int step = 0; step <= last; step++) {
                    double seconds = Math.min(drawn.seconds(clip), step / 20.0);
                    Vector3d at = middle(part.name(), clip, seconds);
                    now.append(step == 0 ? "" : ", ").append(place(at, part));
                }
                now.append(i < kind.parts().size() - 1 ? "],\n" : "]\n");
            }
            now.append("  },\n");
        }
        for (String gait : List.of("walk", "run")) {
            now.append("  \"").append(gait).append("\": {\n");
            for (int i = 0; i < kind.parts().size(); i++) {
                PartSpec part = kind.parts().get(i);
                Vector3d at = around(part, gait);
                now.append("    \"").append(part.name()).append("\": [");
                now.append(place(at, part)).append(i < kind.parts().size() - 1 ? "],\n" : "]\n");
            }
            now.append(gait.equals("run") ? "  }\n" : "  },\n");
        }
        now.append("}\n");
        String before = Files.exists(TABLE) ? Files.readString(TABLE) : "";
        if (!before.contentEquals(now)) {
            Files.createDirectories(TABLE.getParent());
            Files.writeString(TABLE, now);
        }
        assertEquals(before, now.toString(), TABLE + " was old. It is new now: commit it");
    }

    private static String place(Vector3d at, PartSpec part) {
        // So that nothing is -0.00.
        return String.format(
                Locale.ROOT,
                "[%s, %s, %s]",
                round(at.x),
                round(at.y - part.height() / 2),
                round(at.z));
    }

    private static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }

    /** The middle over a whole round of a clip that repeats. */
    private Vector3d around(PartSpec part, String clip) {
        Vector3d sum = new Vector3d();
        int count = 0;
        for (int tick = 0; tick < drawn.seconds(clip) * 20; tick++) {
            sum.add(middle(part.name(), clip, tick / 20.0));
            count++;
        }
        return sum.div(count);
    }

    private Vector3d middle(String part, String clip, double seconds) {
        return drawn.middle(BONES.get(part), clip, seconds);
    }

    /** Between two places in the table too. */
    @Test
    void theHeadIsInItsBoxAllThroughALunge() {
        PartSpec head = kind.parts().get(0);
        assertEquals("head", head.name());
        for (String clip : CLIPS) {
            for (double tick = 0; tick <= drawn.seconds(clip) * 20; tick += 0.5) {
                Vector3d seen = middle("head", clip, tick / 20);
                Vec3 box = Boxes.at(clip, "head", tick);
                String where = clip + " " + tick + ": " + seen + ", box at " + box;
                assertTrue(Math.abs(seen.x - box.x) < head.width() / 2, where);
                assertTrue(Math.abs(seen.z - box.z) < head.width() / 2, where);
                assertTrue(seen.y > box.y && seen.y < box.y + head.height(), where);
            }
        }
    }

    @Test
    void soItIsWhenSheStandsAndWhenSheIsWeak() {
        for (PartSpec part : kind.parts()) {
            inside(part, "idle");
        }
        for (PartSpec part : kind.weak().parts()) {
            inside(part, "weak");
        }
    }

    private void inside(PartSpec part, String clip) {
        Vector3d at = around(part, clip);
        String where =
                String.format(
                        Locale.ROOT,
                        "%s in %s is around %.2f %.2f %.2f, but its box begins at %s",
                        part.name(),
                        clip,
                        at.x,
                        at.y,
                        at.z,
                        part);
        assertTrue(Math.abs(at.x - part.right()) < part.width() * 0.4, where);
        assertTrue(Math.abs(at.z - part.ahead()) < part.width() * 0.4, where);
        assertTrue(at.y > part.up() && at.y < part.up() + part.height(), where);
    }
}
