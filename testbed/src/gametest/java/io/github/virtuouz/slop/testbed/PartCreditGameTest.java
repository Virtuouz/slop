package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.move.CombatTrace;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Graph.Side;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import io.github.virtuouz.slop.core.api.combat.EnemyHitboxes;
import io.github.virtuouz.slop.core.api.combat.Observation;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** R09 at the strike boundary. Supply contacts in order so the beast's pose cannot choose them. */
public final class PartCreditGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE, batch = "part_credit")
    public void aBlowThroughTwoPartsOfTheSameBoss(GameTestHelper helper) {
        ServerPlayer player =
                SwingEffectGameTest.player(
                        helper, SwingEffectGameTest.weapon(helper, List.of("bleeding")));
        Boss parent = beast(helper, 1.5);
        Boss mixed = beast(helper, 5.5);
        helper.runAfterDelay(
                45,
                () -> {
                    helper.assertTrue(Cuts.tap(player), "Cut refused");
                    Run run = Engine.of(player).orElseThrow();
                    helper.assertTrue(mixed.parts().size() >= 2, "Expected two beast parts");
                    BossPart first = mixed.parts().getFirst();
                    BossPart second = mixed.parts().get(1);
                    helper.assertTrue(first.getId() != second.getId(), "Expected distinct parts");
                    Entry missing = strike(player, run, blow("missing", "off", 0.25), mixed, first);
                    helper.assertTrue(missing.empty(), "Empty off hand " + missing);
                    Graph.Blow blow = blow("whole", "main", 1);
                    Entry control = strike(player, run, blow, parent, parent);
                    Entry direct = strike(player, run, blow, mixed, mixed);
                    Entry one = strike(player, run, blow, mixed, first);
                    Entry two = strike(player, run, blow, mixed, second);
                    helper.assertTrue(
                            control.hit
                                    && control.loss > 0
                                    && control.stagger == 15
                                    && control.procs == 1
                                    && control.equals(direct),
                            "Parent hits " + control + direct);
                    helper.assertTrue(one.empty() && two.empty(), "Extra part credit " + one + two);

                    // #783 caps this action at 40 per boss. The whole hit already spent 15.
                    partsFirst(helper, player, run, mixed, blow("half", "main", 0.5), 15);
                    partsFirst(helper, player, run, mixed, blow("quarter_one", "main", 0.25), 10);
                    partsFirst(helper, player, run, mixed, blow("quarter_two", "main", 0.25), 0);
                    helper.assertTrue(
                            StaggerBars.points(parent) == 15 && StaggerBars.points(mixed) == 40,
                            "Stagger must stay with each owner");
                    helper.assertTrue(
                            player.getMainHandItem().getDamageValue() == 0,
                            "Wear before the action ended");
                    parent.discard();
                    mixed.discard();
                });
        helper.runAfterDelay(
                75,
                () -> {
                    int wear = player.getMainHandItem().getDamageValue();
                    LoggerFactory.getLogger(PartCreditGameTest.class)
                            .info("R09 final wear {}", wear);
                    helper.assertTrue(wear == 2, "Whole plus three shares should cost two wear");
                    SwingEffectGameTest.ACTED.remove(player.getUUID());
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "part_credit")
    public void trialPartsPayOneBudgetPerBoss(GameTestHelper helper) {
        ServerPlayer player =
                SwingEffectGameTest.player(
                        helper, SwingEffectGameTest.weapon(helper, List.of("bleeding")));
        Boss a = beast(helper, 1.5);
        Boss b = beast(helper, 5.5);
        helper.runAfterDelay(
                45,
                () -> {
                    helper.assertTrue(Cuts.tap(player), "Cut refused");
                    var base = Engine.of(player).orElseThrow();
                    List<Graph.Blow> blows =
                            List.of(
                                    blow("half", "main", .5),
                                    blow("quarter", "main", .25),
                                    blow("last", "main", .25),
                                    blow("extra", "main", 1),
                                    blow("missing", "off", .25));
                    var strokes = new HashMap<String, Profile.Stroke>();
                    for (var blow : blows) {
                        double n = blow.damage();
                        strokes.put(
                                blow.id(),
                                new Profile.Stroke(
                                        blow.track().equals("off") ? Side.OFF : Side.MAIN,
                                        "edge",
                                        "blade",
                                        Optional.empty(),
                                        new Profile.Budget(n, n, n, n, n, n, n)));
                    }
                    var id = base.plan().id();
                    var binding =
                            new Profile.Binding(
                                    id,
                                    id,
                                    id,
                                    Optional.of(id),
                                    id,
                                    List.of(id),
                                    Map.of(),
                                    List.of());
                    var node =
                            new Profile.Node(
                                    new Profile.Motion(id, 0, 0, 0, 0),
                                    List.of(),
                                    List.of(),
                                    new Profile.Budget(1, 30, 1, 1, 1, 1, 1),
                                    strokes,
                                    Optional.empty());
                    var profile =
                            new Profile(
                                    2,
                                    Optional.of(
                                            new Profile.Companion(
                                                    binding, Map.of(base.node(), node))));
                    var plan = new Plan(id, base.plan().graph(), base.plan().paths(), profile);
                    Run run =
                            Run.begin(base.action(), plan, base.ask(), base.start(), r -> true)
                                    .orElseThrow();
                    try (var trace = new CombatTrace(128)) {
                        for (Boss boss : List.of(a, b)) {
                            for (BossPart part : boss.parts())
                                helper.assertTrue(
                                        EnemyHitboxes.owner(part) == boss, "wrong parent");
                            helper.assertTrue(
                                    strike(player, run, blows.get(4), boss, boss.parts().getFirst())
                                            .empty(),
                                    "missing hand");
                            for (int i = 0; i < 3; i++)
                                partsFirst(
                                        helper, player, run, boss, blows.get(i), i == 0 ? 15 : 7.5);
                            helper.assertTrue(
                                    strike(player, run, blows.get(3), boss, boss).empty(),
                                    "over budget");
                            helper.assertTrue(StaggerBars.points(boss) == 30, "per-owner stagger");
                            var rows =
                                    trace.rows().stream()
                                            .filter(row ->
                                                    row.id()
                                                            .victim()
                                                            .map(v ->
                                                                    v.uuid().equals(boss.getUUID()))
                                                            .orElse(false))
                                            .toList();
                            helper.assertTrue(
                                    rows.stream()
                                                    .filter(row ->
                                                            row.detail()
                                                                            instanceof
                                                                            Observation.Result
                                                                    && row.reason().isEmpty()
                                                                    && row.id()
                                                                            .part()
                                                                            .orElseThrow()
                                                                            .uuid()
                                                                            .equals(
                                                                                    boss.parts()
                                                                                            .getFirst()
                                                                                            .getUUID()))
                                                    .count()
                                            == 3,
                                    "trace lost the winning part");
                            boss.discard();
                        }
                        double wear =
                                trace.rows().stream()
                                        .map(Observation::detail)
                                        .filter(Observation.Payment.class::isInstance)
                                        .map(Observation.Payment.class::cast)
                                        .filter(payment -> payment.resource().equals("wear"))
                                        .mapToDouble(Observation.Payment::amount)
                                        .sum();
                        helper.assertTrue(wear == 1, "trace wear " + wear);
                    }
                });
        helper.runAfterDelay(
                75,
                () -> {
                    helper.assertTrue(
                            player.getMainHandItem().getDamageValue() == 1, "one striking hand");
                    SwingEffectGameTest.ACTED.remove(player.getUUID());
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    helper.succeed();
                });
    }

    // Direct calls also test the strike boundary independently of the sweep.
    private static void partsFirst(
            GameTestHelper helper,
            ServerPlayer player,
            Run run,
            Boss boss,
            Graph.Blow blow,
            double stagger) {
        Entry first = strike(player, run, blow, boss, boss.parts().getFirst());
        Entry second = strike(player, run, blow, boss, boss.parts().get(1));
        Entry body = strike(player, run, blow, boss, boss);
        helper.assertTrue(
                first.hit
                        && first.loss > 0
                        && first.stagger == stagger
                        && first.procs == 1
                        && second.empty()
                        && body.empty(),
                blow.id() + " through two parts then parent " + first + second + body);
    }

    private static Boss beast(GameTestHelper helper, double x) {
        Boss boss = Bosses.type("morwenna_beast").create(helper.getLevel());
        boss.moveTo(helper.absoluteVec(new Vec3(x, 2, 6.5)));
        boss.setNoAi(true);
        helper.getLevel().addFreshEntity(boss);
        return boss;
    }

    private static Graph.Blow blow(String id, String track, double share) {
        return new Graph.Blow(
                id, new Graph.Span(2, 5), track, "blade", 0.05, share, 15, false, Optional.empty());
    }

    private record Entry(boolean hit, float loss, double stagger, int procs) {
        boolean empty() {
            return !hit && loss == 0 && stagger == 0 && procs == 0;
        }
    }

    private static Entry strike(
            ServerPlayer player, Run run, Graph.Blow blow, Boss owner, Entity target) {
        float health = owner.getHealth() + owner.getAbsorptionAmount();
        double points = StaggerBars.points(owner);
        int before = procs(player);
        Contact contact =
                new Contact(
                        player.getId(),
                        run.action(),
                        blow.id(),
                        blow.track().equals("off") ? Side.OFF : Side.MAIN,
                        3,
                        target.getId(),
                        target.position());
        boolean hit = PlayerStrikes.strike(player, run, blow, contact, target);
        Entry entry =
                new Entry(
                        hit,
                        health - owner.getHealth() - owner.getAbsorptionAmount(),
                        StaggerBars.points(owner) - points,
                        procs(player) - before);
        LoggerFactory.getLogger(PartCreditGameTest.class)
                .info(
                        "R09 action {} blow {} target {} owner {} {} wear {}",
                        run.action(),
                        blow.id(),
                        target.getId(),
                        owner.getId(),
                        entry,
                        player.getMainHandItem().getDamageValue());
        return entry;
    }

    private static int procs(ServerPlayer player) {
        return SwingEffectGameTest.ACTED.getOrDefault(player.getUUID(), List.of()).size();
    }
}
