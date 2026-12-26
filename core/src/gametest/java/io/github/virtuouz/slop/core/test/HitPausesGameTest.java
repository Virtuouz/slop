package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.combat.HitPauses;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Each player's own pause after a hit. */
// The mock server player is who strikes.
@SuppressWarnings("removal")
public final class HitPausesGameTest implements FabricGameTest {
    private static final float HEALTH = 1000;

    /** One that is struck, by up to two players with all they have. */
    private static final class Scene {
        final GameTestHelper helper;
        final ServerLevel level;
        final Mob mob;
        final HitPauses pauses = new HitPauses();
        final List<ServerPlayer> players = new ArrayList<>();

        Scene(GameTestHelper helper) {
            this.helper = helper;
            level = helper.getLevel();
            mob = victim();
            players.add(helper.makeMockServerPlayerInLevel());
            players.add(helper.makeMockServerPlayerInLevel());
        }

        Mob victim() {
            Mob mob = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(1, 2, 1));
            mob.setNoGravity(true);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
            mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            mob.setHealth(HEALTH);
            return mob;
        }

        DamageSource sword(int player) {
            return level.damageSources().playerAttack(players.get(player));
        }

        DamageSource arrow(int player) {
            ServerPlayer by = players.get(player);
            Arrow arrow =
                    new Arrow(level, by, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            return level.damageSources().arrow(arrow, by);
        }

        DamageSource pet(int player) {
            Wolf wolf = EntityType.WOLF.create(level);
            wolf.tame(players.get(player));
            return level.damageSources().mobAttack(wolf);
        }

        boolean hit(DamageSource source, float amount) {
            return pauses.hurt(mob, source, () -> mob.hurt(source, amount));
        }

        /** As a combat engine strikes past the pause. */
        boolean strikePast(DamageSource source, float amount) {
            int before = mob.invulnerableTime;
            mob.invulnerableTime = 0;
            boolean done = hit(source, amount);
            if (!done && mob.invulnerableTime == 0) {
                mob.invulnerableTime = before;
            }
            return done;
        }

        void lost(float amount, String what) {
            float lost = HEALTH - mob.getHealth();
            helper.assertTrue(Math.abs(lost - amount) < 0.01, what + ": lost " + lost);
        }

        void end() {
            players.forEach(level.getServer().getPlayerList()::remove);
            helper.succeed();
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twoPlayersInTheSameTickBothCount(GameTestHelper helper) {
        Scene scene = new Scene(helper);
        helper.assertTrue(scene.hit(scene.sword(0), 10), "The first");
        helper.assertTrue(scene.hit(scene.sword(1), 10), "The second");
        scene.lost(20, "Both");
        helper.assertFalse(scene.hit(scene.sword(0), 10), "The first again");
        helper.assertFalse(scene.hit(scene.sword(1), 10), "The second again");
        scene.lost(20, "Nobody twice");
        helper.assertTrue(scene.hit(scene.sword(0), 13), "A stronger one");
        scene.lost(23, "It does the difference");
        // Theirs is over after ten ticks, as ever.
        helper.runAfterDelay(
                9, () -> helper.assertFalse(scene.hit(scene.sword(0), 13), "Not over yet"));
        helper.runAfterDelay(
                11,
                () -> {
                    helper.assertTrue(scene.hit(scene.sword(0), 10), "The first, after it");
                    helper.assertTrue(scene.hit(scene.sword(1), 10), "The second, after it");
                    scene.lost(43, "Both again");
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void allThatIsAPlayersSharesOnePause(GameTestHelper helper) {
        Scene scene = new Scene(helper);
        helper.assertTrue(scene.hit(scene.arrow(0), 10), "An arrow");
        helper.assertTrue(scene.hit(scene.sword(1), 10), "The other's sword");
        helper.assertFalse(scene.hit(scene.arrow(0), 10), "A second arrow of the shot");
        helper.assertFalse(scene.hit(scene.sword(0), 10), "The archer's sword");
        helper.assertFalse(scene.hit(scene.pet(0), 10), "The archer's wolf");
        helper.assertFalse(scene.hit(scene.pet(1), 10), "The other's wolf");
        scene.lost(20, "One hit each");
        scene.end();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatNobodyDealtHasNoPauseOfItsOwn(GameTestHelper helper) {
        Scene scene = new Scene(helper);
        DamageSource magic = scene.level.damageSources().magic();
        helper.assertTrue(scene.hit(magic, 1), "Poison");
        helper.assertTrue(scene.hit(scene.sword(0), 10), "A blow does the rest");
        scene.lost(10, "As the game has it");
        helper.assertFalse(scene.hit(magic, 1), "Poison after a blow");
        helper.assertTrue(scene.hit(scene.sword(1), 10), "The other's blow");
        helper.assertFalse(scene.hit(magic, 1), "Poison after two");
        scene.lost(20, "The blows alone");
        scene.end();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aStrikePastThePauseTakesNobodysAway(GameTestHelper helper) {
        Scene scene = new Scene(helper);
        helper.assertTrue(scene.hit(scene.arrow(0), 10), "An arrow");
        helper.assertTrue(scene.strikePast(scene.sword(1), 10), "A strike");
        helper.assertFalse(scene.hit(scene.arrow(0), 10), "The archer still has to wait");
        helper.assertFalse(scene.hit(scene.arrow(1), 10), "So does the one who struck");
        // With both hands, and with somebody else's blow between them.
        helper.assertTrue(scene.strikePast(scene.sword(1), 10), "The other hand");
        helper.assertTrue(scene.strikePast(scene.sword(0), 10), "The archer strikes too");
        helper.assertTrue(scene.strikePast(scene.sword(1), 10), "A strike goes past their own");
        scene.lost(50, "All five");
        scene.end();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aHitThatDoesNothingChangesNothing(GameTestHelper helper) {
        Scene scene = new Scene(helper);
        scene.hit(scene.sword(0), 10);
        int left = scene.mob.invulnerableTime;
        scene.mob.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100));
        DamageSource fireball =
                scene.level.damageSources().source(DamageTypes.FIREBALL, scene.players.get(1));
        helper.assertFalse(scene.hit(fireball, 20), "Fire can't hurt it");
        helper.assertTrue(scene.mob.invulnerableTime == left, "The first's pause is there");
        helper.assertFalse(scene.hit(scene.sword(0), 10), "And still theirs");
        helper.assertTrue(scene.hit(scene.sword(1), 10), "The second never had one");
        scene.lost(20, "One each");
        scene.end();
    }

    /** Whatever one player does, all of it hurts exactly as much as without this class. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500)
    public void onePlayerAloneGainsNothing(GameTestHelper helper) {
        Scene scene = new Scene(helper);
        Mob usual = scene.victim();
        Random random = new Random(325);
        helper.onEachTick(() -> {
            if (helper.getTick() > 400 || !usual.isAlive()) {
                return;
            }
            for (int i = random.nextInt(4); i > 0; i--) {
                DamageSource source =
                        switch (random.nextInt(6)) {
                            case 0, 1 -> scene.sword(0);
                            case 2 -> scene.arrow(0);
                            case 3 -> scene.pet(0);
                            case 4 -> scene.level.damageSources().magic();
                            default -> scene.level.damageSources().onFire();
                        };
                float amount = 1 + random.nextInt(6);
                if (random.nextInt(12) == 0) {
                    usual.invulnerableTime = 0;
                    scene.mob.invulnerableTime = 0;
                }
                boolean expected = usual.hurt(source, amount);
                helper.assertTrue(scene.hit(source, amount) == expected, "The same hits count");
                helper.assertTrue(
                        scene.mob.getHealth() == usual.getHealth(),
                        "It lost " + scene.mob.getHealth() + ", not " + usual.getHealth());
            }
        });
        helper.runAfterDelay(
                401,
                () -> {
                    helper.assertTrue(usual.getHealth() < HEALTH - 100, "It was hurt at all");
                    scene.end();
                });
    }
}
