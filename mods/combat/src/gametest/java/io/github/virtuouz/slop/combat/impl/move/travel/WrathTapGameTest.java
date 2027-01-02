package io.github.virtuouz.slop.combat.impl.move.travel;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.AttackKey;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.Presses;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage.Kind;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** R01. Exercise the real server queue, weapon, hold clock and course with the trial ask window. */
public final class WrathTapGameTest implements FabricGameTest {
    private static Profile trial() throws IOException {
        String file = "/profile/sword_kit_tap.json";
        try (var reader =
                new InputStreamReader(
                        WrathTapGameTest.class.getResourceAsStream(file), StandardCharsets.UTF_8)) {
            return Profile.codec(file)
                    .parse(JsonOps.INSTANCE, JsonParser.parseReader(reader))
                    .getOrThrow();
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void oneReturnOrOneHeavy(GameTestHelper helper) throws IOException {
        Profile profile = trial();
        List<Line> lines = new ArrayList<>();
        Presses.provide((player, run) ->
                lines.stream().anyMatch(line -> line.player == player)
                                && run.plan().id().toString().equals("slop_combat:sword_kit/main")
                        ? profile
                        : Profile.LEGACY);
        for (int age : new int[] {11, 12, 13, 14, 15, 16}) {
            replay(helper, lines, age, false, false);
        }
        replay(helper, lines, 11, true, false);
        // The package clock stays fixed even at reduced attack speed.
        replay(helper, lines, 12, false, true);
        helper.runAfterDelay(
                48,
                () -> {
                    lines.forEach(Line::close);
                    Presses.provide((player, run) -> Profile.LEGACY);
                    helper.succeed();
                });
    }

    private static void replay(
            GameTestHelper helper, List<Line> lines, int age, boolean hold, boolean slow) {
        Line line =
                new Line(
                        helper, new Vec3(1.5 + lines.size(), 2, 1.5), 0, false, (wire, tick) -> {});
        line.mute = true;
        lines.add(line);
        var player = line.player;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        if (slow) player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(3.2);
        Sync.pin(player, "trial:revision", "start", 0, List.of());
        String label = (slow ? "slow " : "") + age + (hold ? " hold" : " tap");
        helper.assertTrue(
                Inbox.read(player, new InputMessage(1, Kind.PRESS, 0)), label + " opener");
        helper.assertTrue(
                Inbox.read(player, new InputMessage(2, Kind.RELEASE, 0)), label + " release");
        Run wrath = Engine.of(player).orElseThrow();
        double start = wrath.start();
        AttackKey key = new AttackKey();
        Presses presses = new Presses();
        List<Kind> sent = new ArrayList<>();
        for (int poll = 0; poll < 9; poll++) {
            int i = poll;
            helper.runAfterDelay(
                    age + i,
                    () -> {
                        if (i == 0 || hold || i == 1 && age == 11) {
                            Run run = Engine.of(player).orElse(null);
                            if (run == null) key.open();
                            else
                                presses.before(
                                        key,
                                        100 + i,
                                        start + age + i,
                                        run,
                                        Presses.profile(player, run),
                                        true);
                            key.press(101 + i, i == 0 || !hold ? 1 : 0, () -> false, true);
                        }
                        key.tick(101 + i, hold, false, 6);
                        presses.tick(
                                key,
                                i == 0 ? Steering.of(1, 0) : Steering.NONE,
                                true,
                                true,
                                (kind, held) -> {
                                    sent.add(kind);
                                    helper.assertTrue(
                                            held.equals(Steering.of(1, 0)),
                                            label + " changed steering");
                                    helper.assertTrue(
                                            Inbox.read(
                                                    player,
                                                    new InputMessage(
                                                            2 + sent.size(), kind, held.code())),
                                            label + " refused " + kind);
                                });
                    });
        }
        helper.runAfterDelay(
                age + (hold ? 8 : 5),
                () -> {
                    helper.assertTrue(
                            sent.equals(List.of(Kind.PRESS, hold ? Kind.HOLD : Kind.RELEASE)),
                            label + " " + sent);
                    Run next =
                            Engine.of(player)
                                    .orElseThrow(() ->
                                            new AssertionError(label + " no follow-up " + sent));
                    String expected = hold || age > 14 ? "forward" : "rise";
                    double when = hold ? age + 5 : Math.max(14, age);
                    helper.assertTrue(
                            // A late forward press starts the opener, then the sword rule
                            // redirects it through Run.linked in the same tick.
                            next.action() == wrath.action() + (age > 14 ? 2 : 1)
                                    && next.node().equals(expected)
                                    && Math.abs(next.start() - start - when) < 0.001
                                    && next.part().from() == (hold || age > 14 ? 0 : 14),
                            label + " got " + next.node() + " at " + (next.start() - start));
                });
        helper.runAfterDelay(
                47, () -> helper.assertTrue(Engine.of(player).isEmpty(), label + " repeated"));
    }
}
