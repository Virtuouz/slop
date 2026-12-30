package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Field;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.engine.Wish;
import io.github.virtuouz.slop.combat.impl.move.hit.Sweep;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class DistanceGameTest implements FabricGameTest {
    private record Room(AABB cube) implements Field {
        public List<Target> near(AABB box) {
            return List.of(new Target(2, cube, cube));
        }

        public boolean clear(Vec3 from, Vec3 to) {
            return true;
        }

        public double eyes() {
            return 1.62;
        }
    }

    private static boolean hits(Run run, Stand stand, Vec3 point) {
        var room = new Room(new AABB(point, point).inflate(.01));
        var blow = run.part().blows().getFirst();
        return !Sweep.find(
                        1, run, blow, new Footing(4, stand, stand, true), 3.2, 4, room, id -> true)
                .isEmpty();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void visibleLengthLimitsWrath(GameTestHelper test) {
        var id = ResourceLocation.parse("c1_test:wrath");
        var trial = MoveData.bundle(test.getLevel().registryAccess(), id).getOrThrow().root();
        // Replay the shipped wrath path with the trial edge and feet fixed as in R05.
        var sword =
                MoveData.plan(
                                test.getLevel().registryAccess(),
                                ResourceLocation.parse("slop_combat:sword"))
                        .orElseThrow();
        var plan = new Plan(id, trial.graph(), sword.paths(), trial.profile());
        for (var mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            var player = test.makeMockPlayer(mode);
            player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1.6);
            if (mode == GameType.CREATIVE)
                player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE).setBaseValue(5);
            double previous = 0;
            for (double extra : new double[] {-.06, 0, .18, .445}) {
                var stack = new ItemStack(Items.STICK);
                stack.set(
                        DataComponents.ATTRIBUTE_MODIFIERS,
                        ItemAttributeModifiers.EMPTY.withModifierAdded(
                                Attributes.ENTITY_INTERACTION_RANGE,
                                new AttributeModifier(
                                        id, extra, AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.MAINHAND));
                var saved = stack.copy();
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                var ask = Wish.of(player, id, Steering.NONE, false, false).orElseThrow();
                var run = Run.begin(1, plan, ask, 0, leap -> true).orElseThrow();
                var blow = run.part().blows().getFirst();
                double length = Math.min(1.08, .9 + extra);
                test.assertTrue(
                        Math.abs(ask.mainLength() * .9 - length) < 1e-8 && ask.offLength() == 1,
                        "length " + ask);
                test.assertTrue(ItemStack.matches(stack, saved), "saved roll changed");
                double spacing = Distance.of(run);
                test.assertTrue(
                        extra > .18 ? spacing == previous : spacing > previous,
                        "spacing " + spacing);
                previous = spacing;
                test.assertTrue(
                        run.edge(blow).getLast().z + blow.radius() + 1.0 / 64 <= length,
                        "tip inset");
                var level = new Stand(Vec3.ZERO, 0, 0);
                test.assertTrue(
                        !hits(run, level, new Vec3(-.277, .894, 1.638)), "R05 outside inset edge");
                for (boolean mirror : new boolean[] {false, true}) {
                    var hand =
                            new Ask(
                                    id,
                                    ask.speed(),
                                    ask.mainLength(),
                                    1,
                                    mirror,
                                    ask.from(),
                                    ask.held());
                    var swing = Run.begin(1, plan, hand, 0, leap -> true).orElseThrow();
                    var seen =
                            RunMessage.of(1, 1, swing, level, 4)
                                    .run(key -> Optional.of(plan), 4)
                                    .orElseThrow();
                    for (int pitch : new int[] {-85, 0, 85}) {
                        var stand = new Stand(Vec3.ZERO, 0, pitch);
                        var steel = swing.world("main", new Vec3(0, 0, length * .90), stand, 4);
                        test.assertTrue(hits(swing, stand, steel), "missed steel at " + pitch);
                        var tip = swing.edge(blow, stand, 4).getLast();
                        test.assertTrue(
                                tip.distanceTo(seen.edge(blow, stand, 4).getLast()) < 1e-6,
                                "observer tip");
                    }
                }
            }
        }
        test.succeed();
    }
}
