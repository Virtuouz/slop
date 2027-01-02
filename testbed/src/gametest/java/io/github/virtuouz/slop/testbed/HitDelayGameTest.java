package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.SwingTimer;
import io.github.virtuouz.slop.combat.impl.Swings;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * How long a weapon takes from the attack key to the hit, so that it doesn't creep up again. A
 * light attack starts when the key is let go, a heavy one when it has been held long enough, and
 * each then hits within these ticks. With a tap of 2 ticks that makes a light sword hit 4 ticks
 * after the press; a heavy one hits 10 after it, the hold being 6.
 */
public final class HitDelayGameTest implements FabricGameTest {
    // A hammer is wound up for a few tenths of a second,
    // and then strikes as fast as any weapon. StrikeTest holds the strike to that.
    private static final int HAMMER_LIGHT = 7;
    // The stretch above the head gets seven ticks to gather and three to strike.
    private static final String ULTRA = "slop_weapons:ultra_greatsword";

    @GameTest(template = EMPTY_STRUCTURE)
    public void theUltraGreatswordKeepsItsCreatureAndPlayerTimings(GameTestHelper helper) {
        Moveset set = moveset(helper, item(ULTRA));
        helper.assertTrue(set.light().size() == 5, "Combo length");
        int[] limits = {7, 7, 9, 10, 9};
        for (int i = 0; i < limits.length; i++) {
            for (Attack attack : set.light().get(i).variants()) {
                check(helper, ULTRA, attack, limits[i]);
            }
        }
        check(helper, ULTRA, set.heavy().orElseThrow(), 7);
        // Creatures still use the attacks above. A player now enters the authored graph.
        ServerPlayer player = SwingEffectGameTest.player(helper, item(ULTRA));
        Mob target = husk(helper);
        helper.runAfterDelay(1, () -> helper.assertTrue(Cuts.tap(player), "Cut refused"));
        helper.runAfterDelay(
                5,
                () -> {
                    var run =
                            io.github.virtuouz.slop.combat.impl.move.engine.Engine.of(player)
                                    .orElseThrow();
                    var nodes = run.plan().graph().nodes();
                    int[] marks = {12, 30, 50, 72, 110};
                    double start = 0;
                    int i = 0;
                    for (var name : List.of("main", "wrap", "scoop", "drop", "dash")) {
                        var part = nodes.get(name);
                        var mark = part.blows().getFirst().contact().orElseThrow();
                        helper.assertTrue(start + mark == marks[i++], name + " timing");
                        start += part.ticks();
                    }
                    helper.assertTrue(target.getHealth() == 1000, "Early sweep");
                });
        helper.runAfterDelay(16, () -> hurt(helper, player, target));
    }

    /** A sword's cuts are moves: the blade has passed the enemy by the thirteenth tick. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aSwordsLightAttackHits(GameTestHelper helper) {
        ServerPlayer player = SwingEffectGameTest.player(helper, item("minecraft:diamond_sword"));
        Mob husk = husk(helper);
        helper.runAfterDelay(1, () -> helper.assertTrue(Cuts.tap(player), "Cut refused"));
        helper.runAfterDelay(1 + 10, () -> helper.assertTrue(husk.getHealth() == 1000, "Early"));
        helper.runAfterDelay(1 + 13, () -> hurt(helper, player, husk));
    }

    /** The key is held for 6 ticks first. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aSwordsHeavyAttackHits(GameTestHelper helper) {
        ServerPlayer player = SwingEffectGameTest.player(helper, item("minecraft:diamond_sword"));
        Mob husk = husk(helper);
        helper.runAfterDelay(1, () -> Cuts.hold(helper, player));
        helper.runAfterDelay(1 + 6 + 13, () -> hurt(helper, player, husk));
    }

    private static Mob husk(GameTestHelper helper) {
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        husk.setNoAi(true);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.setHealth(1000);
        return husk;
    }

    private static void hurt(GameTestHelper helper, ServerPlayer player, Mob husk) {
        helper.assertTrue(husk.getHealth() < 1000, "No damage yet");
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aDaggersLightAttackHits(GameTestHelper helper) {
        swing(helper, "slop_weapons:dagger", 0, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aDaggersHeavyAttackHits(GameTestHelper helper) {
        swing(helper, "slop_weapons:dagger", 1, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anAxesLightAttackHits(GameTestHelper helper) {
        swing(helper, "minecraft:diamond_axe", 0, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anAxesHeavyAttackHits(GameTestHelper helper) {
        swing(helper, "minecraft:diamond_axe", 1, 7);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aHammersLightAttackHits(GameTestHelper helper) {
        swing(helper, "slop_weapons:hammer", 0, HAMMER_LIGHT);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aHammersHeavyAttackHits(GameTestHelper helper) {
        swing(helper, "slop_weapons:hammer", 1, 9);
    }

    /** Every attack of every tier, the slow wooden axe among them. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void noAttackOfAnyTierIsSlower(GameTestHelper helper) {
        for (String tier :
                new String[] {"wooden", "stone", "iron", "golden", "diamond", "netherite"}) {
            every(helper, "minecraft:" + tier + "_sword", 2, 4);
            every(helper, "minecraft:" + tier + "_axe", 3, 7);
        }
        every(helper, "slop_weapons:dagger", 2, 3);
        every(helper, "slop_weapons:hammer", HAMMER_LIGHT, 9);
        helper.succeed();
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    private static Moveset moveset(GameTestHelper helper, ItemStack stack) {
        return Movesets.of(helper.getLevel().registryAccess(), stack).orElseThrow().moveset();
    }

    private static void every(GameTestHelper helper, String id, int light, int heavy) {
        Moveset moveset = moveset(helper, item(id));
        for (Attack attack : moveset.light()) {
            check(helper, id, attack, light);
        }
        check(helper, id, moveset.heavy().orElseThrow(), heavy);
    }

    private static void check(GameTestHelper helper, String id, Attack attack, int within) {
        // However slow the weapon is.
        int ticks = attack.hitTick(SwingTimer.length(attack, 0.1));
        helper.assertTrue(ticks <= within, id + " hits after " + ticks + " ticks");
    }

    /** A real swing: the damage is there {@code within} ticks after it starts. */
    private static void swing(GameTestHelper helper, String id, int kind, int within) {
        ServerPlayer player = SwingEffectGameTest.player(helper, item(id));
        // A bare item of the weapon mod has no stats yet: give its wielder its type's speed.
        if (id.startsWith("slop_weapons:")) {
            double speed = id.endsWith("hammer") || id.equals(ULTRA) ? 0.8 : 2.0;
            player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(speed);
        }
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.5));
        husk.setNoAi(true);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        husk.setHealth(1000);
        helper.runAfterDelay(
                1, () -> helper.assertTrue(Swings.attack(player, 1, kind), "Swing refused"));
        helper.runAfterDelay(
                1 + within,
                () -> {
                    helper.assertTrue(
                            Swings.hits(player, 1, List.of(husk.getId())), "Hits refused");
                    helper.assertTrue(husk.getHealth() < 1000, "No damage yet");
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    helper.succeed();
                });
    }
}
