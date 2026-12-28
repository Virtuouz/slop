package io.github.virtuouz.slop.testbed;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.impl.body.BodyClock;
import io.github.virtuouz.slop.combat.impl.body.BodyFile;
import io.github.virtuouz.slop.combat.impl.body.Figure;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.metals.impl.anvil.Rhythm;
import io.github.virtuouz.slop.metals.impl.anvil.SmithMoves;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The hammer blows that Slop Metals brings for Slop Combat, which neither of them sees whole. */
class HammerBodiesTest {
    private static final int PARTS = 4;
    private static final int BLOW = Rhythm.BEAT + Rhythm.STRIKE;
    private static final int BLOWS = 5;
    private static final Map<ResourceLocation, BodyFile> FILES = new HashMap<>();

    private static BodyFile file(ResourceLocation id) {
        return FILES.computeIfAbsent(id, HammerBodiesTest::read);
    }

    private static BodyFile read(ResourceLocation id) {
        String path = "/assets/" + id.getNamespace() + "/slop_combat/body/" + id.getPath();
        try (var in =
                new InputStreamReader(
                        SmithMoves.class.getResourceAsStream(path + ".json"),
                        StandardCharsets.UTF_8)) {
            return BodyFile.read(JsonParser.parseReader(in).getAsJsonObject());
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** Five blows on the beat, of which the third misses. */
    private static List<Figure> film() {
        List<Figure> film = new ArrayList<>();
        BodyClock clock = new BodyClock();
        for (int tick = 0; tick < BLOWS * BLOW; tick++) {
            int since = tick % BLOW;
            boolean falls = since >= Rhythm.BEAT;
            ResourceLocation move =
                    falls
                            ? SmithMoves.STRIKE
                            : tick / BLOW == 3 ? SmithMoves.BOUNCE : SmithMoves.RAISE;
            clock.tick(tick, file(move), tick - since + (falls ? Rhythm.BEAT : 0), 0, 0);
            for (int part = 0; part < PARTS; part++) {
                film.add(Figure.of(clock.at(tick + part / (double) PARTS), 1, false, 0, 0, null));
            }
        }
        return film;
    }

    private static Vector3f fist(Figure figure) {
        return Skeleton.fist(figure.hand(), -1);
    }

    @Test
    void itLandsAsTheSparksFlyAndFallsFasterThanItRose() {
        List<Figure> film = film();
        for (int blow = 1; blow < BLOWS; blow++) {
            int landing = blow * BLOW * PARTS;
            float down = fist(film.get(landing)).y;
            float up = fist(film.get(landing - Rhythm.STRIKE * PARTS)).y;
            assertTrue(down - up > 7, "Blow " + blow + " falls only " + (down - up) + " pixels");
            for (int i = landing - BLOW * PARTS / 2; i < landing; i++) {
                assertTrue(fist(film.get(i)).y < down + 0.3, "It is lower before it lands");
            }
            float rose = 0;
            float fell = 0;
            for (int i = landing - BLOW * PARTS + 1; i <= landing; i++) {
                float pace = fist(film.get(i)).y - fist(film.get(i - 1)).y;
                rose = Math.max(rose, -pace);
                fell = Math.max(fell, pace);
            }
            assertTrue(fell > 1.5 * rose, "Falls with " + fell + ", rises with " + rose);
        }
    }

    @Test
    void nothingJumpsAndTheHammerStaysOnItsSide() {
        List<Figure> film = film();
        Vector3f pace = new Vector3f();
        for (int i = PARTS; i < film.size(); i++) {
            Figure now = film.get(i);
            Figure last = film.get(i - 1);
            String at = " at tick " + i / (double) PARTS;
            assertTrue(fist(now).distance(fist(last)) < 3.5, "The hand jumps" + at);
            Vector3f moved = new Vector3f(now.body().at()).sub(last.body().at());
            assertTrue(moved.distance(pace) < 0.35, "The body jumps" + at);
            pace = moved;
            assertTrue(fist(now).x < 0.5, "The hammer crosses over" + at + ": " + fist(now).x);
            float head = Math.abs(now.head().transform(new Vector3f(0, 1, 0)).y);
            assertTrue(head > Math.cos(Math.toRadians(35)), "The head tilts" + at);
        }
    }
}
