package io.github.virtuouz.slop.combat.impl.move;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.AttackKey;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Actor;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Id;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Kind;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Sample;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.View;
import io.github.virtuouz.slop.combat.impl.move.TraceEvent.Visit;
import io.github.virtuouz.slop.combat.impl.move.net.MoveHeader;
import io.github.virtuouz.slop.combat.impl.move.travel.Live;
import io.github.virtuouz.slop.core.api.combat.Observation;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CombatTraceTest {
    private static final Actor PLAYER = new Actor(new UUID(0, 1), 2);
    private static final Visit VISIT = new Visit(PLAYER, 1, 7, 2);
    private static final Vec3 TIP = new Vec3(-.277, .894, 1.638);

    private static TraceEvent event(Kind kind, View view, long row) {
        var id = new Id(VISIT, "wrath", Optional.empty(), Optional.empty(), kind, 1);
        var sample =
                new Sample(
                        new UUID(0, 772),
                        view,
                        new UUID(0, view.ordinal()),
                        row,
                        view == View.SERVER ? -1 : 30 + row,
                        11,
                        2,
                        "v1",
                        14,
                        100,
                        4,
                        4);
        var edge =
                new TraceEvent.Sweep(
                        Graph.Side.MAIN,
                        "blade",
                        List.of(Vec3.ZERO, TIP),
                        .05,
                        Optional.of(new AABB(TIP, TIP).inflate(.01)),
                        OptionalDouble.of(13),
                        OptionalDouble.of(.12),
                        OptionalDouble.empty(),
                        OptionalDouble.empty(),
                        Optional.empty(),
                        Optional.empty());
        return new TraceEvent(id, sample, "", edge);
    }

    @Test
    void recordingDoesNotChangeTheLegacyTapOrReach() {
        var fixture =
                JsonParser.parseString(
                                """
                                {"move":"slop_combat:sword","speed":1.6,"fixedFeet":true,
                                 "targets":[{"at":[-0.277,0.884,1.638],"size":[0.02,0.02]}]}
                                """)
                        .getAsJsonObject();
        for (boolean recording : List.of(false, true)) {
            try (CombatTrace trace = recording ? new CombatTrace(4) : null) {
                AttackKey key = new AttackKey();
                key.busyUntil(6.5);
                key.press(5 + 1, 1, () -> false, true);
                key.tick(6, false, false, 6);
                assertFalse(key.coming());
                fixture.addProperty("length", 1);
                var plain = new Trace(fixture).play();
                assertEquals(0, plain.getAsJsonArray("contacts").size());
                CombatTrace.emit(() -> event(Kind.MISS, View.SERVER, 1));
                fixture.addProperty("length", 1.08 / .90);
                var extended = new Trace(fixture).play();
                assertEquals(1, extended.getAsJsonArray("contacts").size());
                if (trace != null) assertEquals(1, trace.rows().size());
            }
        }
    }

    @Test
    void unrelatedSamplesCannotCrowdOutTheStrike() {
        try (var all = new CombatTrace(500);
                var server = new CombatTrace(500, row -> row.sample().view().equals("server"))) {
            for (int n = 0; n < 500; n++) {
                CombatTrace.emit(() -> event(Kind.ACTIVE, View.REMOTE, 1));
            }
            CombatTrace.emit(() -> event(Kind.ACTIVE, View.SERVER, 2));
            assertEquals("overflow", all.rows().getLast().reason());
            assertEquals(1, server.rows().size());
            assertEquals(2, server.rows().getFirst().sample().row());
        }
    }

    @Test
    void offUnlessSubscribedAndBounded() {
        CombatTrace.emit(() -> fail("built while off"));
        CombatTrace trace = new CombatTrace(2);
        try (trace) {
            for (int i = 1; i <= 20; i++) {
                int row = i;
                CombatTrace.emit(() -> event(Kind.ACTIVE, View.SERVER, row));
            }
        }
        CombatTrace.emit(() -> fail("built after close"));
        assertEquals(2, trace.rows().size());
        var gap = trace.rows().getLast();
        assertEquals("gap", gap.id().kind());
        assertEquals("overflow", gap.reason());
        assertEquals(2, gap.sample().row());
    }

    @Test
    void entryInsideAPassRecordsOnlyTheRemainingPassAsActive() {
        var plan = Trace.plan("spans");
        var ask = new Ask(plan.id(), 1, 1, 1, false, Set.of(), Steering.NONE);
        var run = Run.opening(7, plan, ask, "heavy", 100, 42);
        var header = new MoveHeader(VISIT, 1, "trial", 0, 0);
        try (CombatTrace trace = new CombatTrace(8)) {
            new Live(View.SERVER, new UUID(0, 0), header, 100).enter(run, "middle");
            var active = trace.rows().stream().filter(r -> r.id().kind().equals("active")).toList();
            assertEquals(1, active.size());
            assertEquals("high", active.getFirst().id().blow());
            assertEquals(42, active.getFirst().sample().phase());
        }
    }

    @Test
    void oneActiveIdentityEvenOnAMiss(@TempDir Path dir) throws IOException {
        CombatTrace trace = new CombatTrace(6);
        try (trace) {
            for (View view : List.of(View.SERVER, View.OWNER, View.REMOTE)) {
                CombatTrace.emit(() -> event(Kind.ACTIVE, view, 1));
                CombatTrace.emit(() -> event(Kind.MISS, view, 2));
            }
        }
        var rows = trace.rows();
        assertEquals(6, rows.size());
        assertEquals(rows.getFirst().id(), rows.get(2).id());
        assertEquals(rows.get(1).id(), rows.getLast().id());
        Observation.Sweep sweep = (Observation.Sweep) rows.getFirst().detail();
        assertThrows(UnsupportedOperationException.class, () -> sweep.edge().clear());
        Path file = dir.resolve("events.jsonl");
        trace.write(file);
        var lines = Files.readAllLines(file);
        assertEquals(6, lines.size());
        var miss = JsonParser.parseString(lines.getLast()).getAsJsonObject();
        assertEquals("remote", miss.getAsJsonObject("sample").get("view").getAsString());
        assertEquals("miss", miss.getAsJsonObject("id").get("kind").getAsString());
        var detail = miss.getAsJsonObject("detail");
        assertEquals("main", detail.get("hand").getAsString());
        assertEquals(
                TIP.z, detail.getAsJsonArray("edge").get(1).getAsJsonArray().get(2).getAsDouble());
        assertEquals(13, detail.get("history").getAsDouble());
        assertFalse(detail.has("contact"));
    }
}
