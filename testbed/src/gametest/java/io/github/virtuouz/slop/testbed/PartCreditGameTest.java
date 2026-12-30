package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Graph.Side;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import java.util.List;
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
                                    && control.procs == 1
                                    && control.equals(direct),
                            "Parent hits " + control + direct);
                    helper.assertTrue(one.empty() && two.empty(), "Extra part credit " + one + two);

                    // C3 will reserve the owner before the first callback. Today each part gets
                    // its own attempt, and the forwarded attack meets the owner check inside it.
                    for (Graph.Blow partial :
                            List.of(
                                    blow("half", "main", 0.5),
                                    blow("quarter_one", "main", 0.25),
                                    blow("quarter_two", "main", 0.25))) {
                        Entry proxy = strike(player, run, partial, mixed, first);
                        Entry other = strike(player, run, partial, mixed, second);
                        Entry body = strike(player, run, partial, mixed, mixed);
                        helper.assertTrue(
                                proxy.hit && proxy.loss > 0 && other.empty() && body.empty(),
                                partial.id()
                                        + " through two parts then parent "
                                        + proxy
                                        + other
                                        + body);
                        // C3 shares the stagger budget. Today each damaging blow offers it all.
                        helper.assertTrue(
                                proxy.stagger == control.stagger,
                                "Stagger " + proxy + " vs " + control);
                    }
                    helper.assertTrue(
                            player.getMainHandItem().getDamageValue() == 0,
                            "Wear before the action ended");
                    parent.discard();
                    mixed.discard();
                });
        helper.runAfterDelay(
                75,
                () -> {
                    helper.assertTrue(
                            player.getMainHandItem().getDamageValue() == 2,
                            "Whole plus three shares should cost two wear");
                    SwingEffectGameTest.ACTED.remove(player.getUUID());
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    helper.succeed();
                });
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
