package io.github.virtuouz.slop.bosses.aveline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.bosses.aveline.AvelineBoxes.Box;
import io.github.virtuouz.slop.bosses.beast.Drawn;
import io.github.virtuouz.slop.bosses.entity.BossKind;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.entity.Look;
import io.github.virtuouz.slop.bosses.entity.PartSpec;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Her hitboxes are where she is drawn, in every clip she has. */
class AvelineBoxesTest {
    // The tests run in build/run/test.
    private static final Path TABLE =
            Path.of("../../../src/main/resources" + AvelineBoxes.FILE).normalize();

    /** How far, in blocks, what one sees may be outside its box, or its box beyond it. */
    private static final double SLACK = 0.2;

    /** The same half way between two ticks, where only a clip at another pace can be. */
    private static final double SLACK_BETWEEN = 0.3;

    private static final String FIGHT = "/data/slop_bosses/boss_fight/aveline.json";
    private static final Map<String, Integer> LATER = later();

    private final Drawn drawn = new Drawn("aveline");
    private final BossKind kind =
            Bosses.kinds().stream()
                    .filter(one -> one.name().equals("aveline"))
                    .findFirst()
                    .orElseThrow();
    private final Look look = kind.looks().get("");

    /** Her flinch is laid over whatever else she does. */
    private List<String> clips() {
        return drawn.clips().stream().filter(clip -> !clip.startsWith("hurt")).sorted().toList();
    }

    /** What plays for as long as she stands or goes on: nobody knows how far it is. */
    private static boolean goesRound(String clip) {
        return clip.matches("(idle|walk|run)_\\d");
    }

    @Test
    void theTableIsUpToDate() throws IOException {
        StringBuilder now = new StringBuilder("{\n");
        for (String clip : clips()) {
            now.append(now.length() > 2 ? ",\n" : "").append("  \"").append(clip).append("\": {\n");
            for (int i = 0; i < kind.parts().size(); i++) {
                String part = kind.parts().get(i).name();
                now.append(i > 0 ? ",\n" : "").append("    \"").append(part).append("\": [");
                int last = last(clip);
                if (goesRound(clip)) {
                    now.append(line(around(part, clip)));
                } else {
                    for (int step = 0; step <= last; step++) {
                        now.append(step == 0 ? "" : ", ").append(line(seen(part, clip, step)));
                    }
                }
                now.append("]");
            }
            now.append("\n  }");
        }
        now.append("\n}\n");
        String before = Files.exists(TABLE) ? Files.readString(TABLE) : "";
        if (!before.contentEquals(now)) {
            Files.createDirectories(TABLE.getParent());
            Files.writeString(TABLE, now);
        }
        assertEquals(before, now.toString(), TABLE + " was old. It is new now: commit it");
    }

    private int last(String clip) {
        return (int) Math.round(drawn.seconds(clip) * 20);
    }

    /** From the least to the most right, up and ahead of what is drawn of a part. */
    private double[] seen(String part, String clip, double tick) {
        int[] stages = look.shownStages(stage(clip), clip, clip.equals("death"));
        boolean claws = drawnClaw(clip, stages);
        return drawn.bounds(
                bone -> !look.hides(bone, stages) && belongs(part, bone, claws),
                clip,
                Math.min(drawn.seconds(clip), tick / 20),
                look.drawScale());
    }

    /** Her moves are named after what they are. Her fight says in which stage they begin. */
    private int stage(String clip) {
        if (clip.startsWith("fight_")) {
            return LATER.getOrDefault(clip.substring("fight_".length()), 0);
        }
        return Math.max(Character.digit(clip.charAt(clip.length() - 1), 10), 0);
    }

    /** The moves that come only once the ash has taken her arm, and in which stage they begin. */
    private static Map<String, Integer> later() {
        Map<String, Integer> moves = new HashMap<>();
        try (var in = AvelineBoxes.class.getResourceAsStream(FIGHT)) {
            JsonObject attacks =
                    JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                            .getAsJsonObject()
                            .getAsJsonObject("attacks");
            for (JsonElement each : attacks.asMap().values()) {
                JsonObject attack = each.getAsJsonObject();
                int from = attack.has("from_phase") ? attack.get("from_phase").getAsInt() : 1;
                if (from > 1) {
                    for (JsonElement stroke :
                            attack.getAsJsonObject("settings").getAsJsonArray("strokes")) {
                        String move = stroke.getAsJsonObject().get("move").getAsString();
                        moves.put(move.substring(move.indexOf('/') + 1), from);
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return moves;
    }

    /** Before the ash has taken her arm the box of the claw is no more than that of her body. */
    private static boolean drawnClaw(String clip, int[] stages) {
        for (int stage : stages) {
            if (stage >= 2) {
                return true;
            }
        }
        return false;
    }

    private static boolean belongs(String part, String bone, boolean claws) {
        String own = bone.replaceFirst("^s\\d+_", "");
        return switch (part) {
            case "head" -> own.equals("head");
            case "claw" -> claws ? own.matches("claw_.*|hand_left") : belongs("torso", bone, false);
            default -> own.matches("hips|waist|chest");
        };
    }

    private double[] around(String part, String clip) {
        double[] sum = new double[6];
        int count = last(clip);
        for (int tick = 0; tick < count; tick++) {
            double[] one = seen(part, clip, tick);
            for (int i = 0; i < 6; i++) {
                sum[i] += one[i] / count;
            }
        }
        return sum;
    }

    /** A hitbox is as deep as it is wide, and stands on its underside. */
    private static String line(double[] seen) {
        return String.format(
                Locale.ROOT,
                "[%s, %s, %s, %s, %s]",
                round((seen[0] + seen[3]) / 2),
                round(seen[1]),
                round((seen[2] + seen[5]) / 2),
                round(Math.max(seen[3] - seen[0], seen[5] - seen[2])),
                round(seen[4] - seen[1]));
    }

    private static double round(double value) {
        return Math.round(value * 100) / 100.0 + 0.0;
    }

    /**
     * At every moment of what goes round, and between two places in the table too. Only not while a
     * change is under way: there something grows out of her from one moment to the next.
     */
    @Test
    void whatOneSeesIsInItsBox() {
        for (String clip : clips()) {
            // In her second stage the claw swings far as she walks and runs, and no server knows
            // which foot is in front. Its box is where the claw is on average.
            boolean swings = clip.equals("walk_2") || clip.equals("run_2");
            // Her claw is too fast for places between two ticks. Nothing asks for them in a fight:
            // her moves go at their own pace, a whole tick at a time.
            boolean whole = stage(clip) >= 2 && clip.startsWith("fight_");
            double step = whole || clip.startsWith("change") || clip.equals("death") ? 1 : 0.5;
            for (PartSpec part : kind.parts()) {
                if (swings && !part.name().equals("head")) {
                    continue;
                }
                for (double tick = 0; tick <= last(clip); tick += step) {
                    double[] seen = seen(part.name(), clip, tick);
                    Box box = AvelineBoxes.at(clip, part.name(), tick);
                    double slack = tick % 1 == 0 ? SLACK : SLACK_BETWEEN;
                    compare(clip + " " + tick + " " + part.name(), seen, box, slack);
                }
            }
        }
    }

    private static void compare(String where, double[] seen, Box box, double slack) {
        double[] low = {box.at().x - box.width() / 2, box.at().y, box.at().z - box.width() / 2};
        double[] size = {box.width(), box.height(), box.width()};
        double wide = Math.max(seen[3] - seen[0], seen[5] - seen[2]);
        double[] room = {wide, seen[4] - seen[1], wide};
        for (int i = 0; i < 3; i++) {
            String what =
                    where + " on axis " + i + ": " + seen[i] + " to " + seen[i + 3] + ", " + box;
            assertTrue(seen[i] > low[i] - slack, what);
            assertTrue(seen[i + 3] < low[i] + size[i] + slack, what);
            assertTrue(size[i] < room[i] + 2 * slack, what);
        }
    }

    /** While she is stuck a sword has to be enough, however high she flies the rest of the time. */
    @Test
    void aSwordReachesHerWhileSheIsStuck() throws IOException {
        List<String> stuck = new ArrayList<>();
        try (var in = AvelineBoxes.class.getResourceAsStream(FIGHT)) {
            JsonObject attacks =
                    JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                            .getAsJsonObject()
                            .getAsJsonObject("attacks");
            for (JsonElement attack : attacks.asMap().values()) {
                for (JsonElement each :
                        attack.getAsJsonObject()
                                .getAsJsonObject("settings")
                                .getAsJsonArray("strokes")) {
                    JsonObject stroke = each.getAsJsonObject();
                    if (!stroke.has("stuck_from")) {
                        continue;
                    }
                    String move = stroke.get("move").getAsString();
                    move = move.substring(move.indexOf('/') + 1);
                    stuck.add(move);
                    int to = stroke.get("stuck_to").getAsInt();
                    for (int tick = stroke.get("stuck_from").getAsInt() + 2; tick < to; tick++) {
                        double far = fromTheFloor(AvelineBoxes.at("fight_" + move, "torso", tick));
                        assertTrue(far < 3, move + " at " + tick + ": " + far);
                    }
                }
            }
        }
        assertTrue(stuck.containsAll(List.of("split", "hang", "plunge")), stuck.toString());
        // It is worth something only if she is out of reach at other times.
        assertTrue(fromTheFloor(AvelineBoxes.at("fight_bows", "torso", 24)) > 3);
    }

    /** From the eyes of a player who stands a block from under her. */
    private static double fromTheFloor(Box box) {
        double up = Math.max(0, box.at().y - 1.62);
        return Math.hypot(Math.max(0, 1 - box.width() / 2), up);
    }

    /** Whoever aims at the claw they see has to hit the claw. */
    @Test
    void theClawHasABoxOfItsOwn() {
        assertEquals(2, LATER.get("split"));
        assertEquals(3, LATER.get("hang"));
        for (String move : LATER.keySet()) {
            String clip = "fight_" + move;
            double off = 0;
            for (int tick = 0; tick <= last(clip); tick++) {
                Vec3 claw = AvelineBoxes.at(clip, "claw", tick).at();
                off = Math.max(off, claw.distanceTo(AvelineBoxes.at(clip, "torso", tick).at()));
            }
            assertTrue(off > 0.5, clip + ": " + off);
        }
    }

    /** The places in her kind are where her boxes are before she has moved. */
    @Test
    void sheBeginsWhereSheStands() {
        for (PartSpec part : kind.parts()) {
            compare(
                    part.name() + " as she appears",
                    around(part.name(), "idle_0"),
                    new Box(
                            new Vec3(part.right(), part.up(), part.ahead()),
                            part.width(),
                            part.height()),
                    SLACK);
        }
    }
}
