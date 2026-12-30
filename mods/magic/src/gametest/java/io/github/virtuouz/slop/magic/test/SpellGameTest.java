package io.github.virtuouz.slop.magic.test;

import static io.github.virtuouz.slop.magic.test.Casters.BLOW;
import static io.github.virtuouz.slop.magic.test.Casters.cast;
import static io.github.virtuouz.slop.magic.test.Casters.end;
import static io.github.virtuouz.slop.magic.test.Casters.enemy;
import static io.github.virtuouz.slop.magic.test.Casters.floor;
import static io.github.virtuouz.slop.magic.test.Casters.player;

import io.github.virtuouz.slop.core.api.combat.Immovable;
import io.github.virtuouz.slop.core.api.combat.WithoutSwing;
import io.github.virtuouz.slop.magic.api.SpellStates;
import io.github.virtuouz.slop.magic.impl.MagicConfig;
import io.github.virtuouz.slop.magic.impl.cast.Casting;
import io.github.virtuouz.slop.magic.impl.cast.Runs;
import io.github.virtuouz.slop.magic.impl.data.MagicData;
import io.github.virtuouz.slop.magic.impl.spell.BuiltIn;
import io.github.virtuouz.slop.magic.impl.spell.SkinEntity;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What the shipped spells do. These run without Slop Combat. */
public final class SpellGameTest implements FabricGameTest {
    private static final ResourceLocation PINNED = ResourceLocation.parse("slop_weapons:pinned");
    private static final ResourceLocation CHILL = ResourceLocation.parse("slop_weapons:chill");

    /** Without armor, and with health for many blows. */
    static Mob dummy(GameTestHelper helper, Vec3 at) {
        Mob mob = enemy(helper, EntityType.HUSK, at);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        mob.setHealth(500);
        return mob;
    }

    private static double lost(LivingEntity mob) {
        return mob.getMaxHealth() - mob.getHealth();
    }

    private static boolean has(LivingEntity mob, ResourceLocation modifier) {
        return mob.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(modifier);
    }

    private static void near(GameTestHelper helper, double is, double wanted, String what) {
        helper.assertTrue(Math.abs(is - wanted) < 0.01, what + " is " + is + ", not " + wanted);
    }

    /** Far from the middle of the world, places are only exact to a part of a block. */
    private static double z(GameTestHelper helper, LivingEntity mob) {
        return helper.relativeVec(mob.position()).z;
    }

    private static void wall(GameTestHelper helper, int z) {
        for (int x = 0; x < 8; x++) {
            for (int y = 2; y < 5; y++) {
                helper.setBlock(x, y, z, Blocks.STONE);
            }
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aNailThrowsWhomItStrikesBack(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, new Vec3(3.5, 2, 0.5));
        Mob mob = dummy(helper, new Vec3(3.5, 2, 2.5));
        cast(player, "long_nail", 1);
        near(helper, lost(mob), 3 * BLOW, "The damage");
        helper.runAfterDelay(
                12,
                () -> {
                    double far = z(helper, mob) - 2.5;
                    helper.assertTrue(far > 3.5 && far < 4.5, "Thrown " + far + " blocks");
                    near(helper, lost(mob), 3 * BLOW, "The damage without a wall");
                    helper.assertTrue(!has(mob, PINNED), "Held by nothing");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aNailHoldsAtAWallAndHurtsMore(GameTestHelper helper) {
        floor(helper);
        wall(helper, 5);
        ServerPlayer player = player(helper, new Vec3(3.5, 2, 0.5));
        Mob mob = dummy(helper, new Vec3(3.5, 2, 2.5));
        cast(player, "long_nail", 0.7);
        helper.runAfterDelay(
                10,
                () -> {
                    near(helper, lost(mob), 4 * BLOW * 0.7, "The damage at a wall");
                    helper.assertTrue(has(mob, PINNED), "Not held");
                    helper.assertTrue(z(helper, mob) > 4.3, "Held at " + z(helper, mob));
                });
        helper.runAfterDelay(
                45,
                () -> {
                    helper.assertTrue(!has(mob, PINNED), "Held for ever");
                    end(helper, player);
                });
    }

    /** One place says for gems, effects and spells who is never moved. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void bossesAreHurtButNeitherThrownNorHeld(GameTestHelper helper) {
        floor(helper);
        wall(helper, 6);
        ServerPlayer player = player(helper, new Vec3(3.5, 2, 0.5));
        Mob boss = enemy(helper, EntityType.WARDEN, new Vec3(3.5, 2, 2.8));
        boss.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
        helper.assertTrue(Immovable.is(boss), "A warden may be moved");
        cast(player, "long_nail", 1);
        near(helper, lost(boss), 3 * BLOW, "The damage");
        player.setXRot((float) Math.toDegrees(Math.atan2(player.getEyeHeight(), 2.3)));
        cast(player, "many_hands", 1);
        helper.runAfterDelay(
                16,
                () -> {
                    helper.assertTrue(
                            Math.abs(z(helper, boss) - 2.8) < 0.6, "Thrown to " + z(helper, boss));
                    helper.assertTrue(!has(boss, PINNED), "Held");
                    helper.assertTrue(has(boss, CHILL), "Not slowed either");
                    end(helper, player);
                });
    }

    /** Large bosses can be stood in, and a crowd presses close. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aBoltStrikesWhoStandsInItsCaster(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, new Vec3(3.5, 2, 3.5));
        Mob mob = dummy(helper, new Vec3(3.5, 2, 3.6));
        cast(player, "long_nail", 1);
        near(helper, lost(mob), 3 * BLOW, "What it lost");
        end(helper, player);
    }

    /** Bosses take less from the swings of a combat engine. A spell gets nothing from it. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aSpellIsMarkedAsNoSwing(GameTestHelper helper) {
        helper.assertTrue(
                helper.getLevel()
                        .registryAccess()
                        .registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(BuiltIn.DAMAGE)
                        .is(WithoutSwing.TAG),
                "The damage of spells isn't in the tag");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSpellLeavesTheHitProtectionAlone(GameTestHelper helper) {
        ServerPlayer player = player(helper, new Vec3(3.5, 2, 0.5));
        Mob mob = dummy(helper, new Vec3(3.5, 2, 2.5));
        mob.setNoGravity(true);
        cast(player, "long_nail", 1);
        mob.hurt(player.damageSources().playerAttack(player), 5);
        near(helper, lost(mob), 3 * BLOW + 5, "Spell and blow together");
        cast(player, "long_nail", 1);
        near(helper, lost(mob), 6 * BLOW + 5, "A spell right after a blow");
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void handsWarnThenHoldFoesOnly(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, new Vec3(3.5, 2, 0.5));
        // At the ground three blocks ahead.
        player.setXRot((float) Math.toDegrees(Math.atan2(player.getEyeHeight(), 3.5)));
        Mob near = dummy(helper, new Vec3(3.5, 2, 4));
        Mob side = dummy(helper, new Vec3(5.5, 2, 4));
        Mob far = dummy(helper, new Vec3(0.5, 2, 7.6));
        Mob villager = enemy(helper, EntityType.VILLAGER, new Vec3(2.5, 2, 4));
        ServerPlayer friend = player(helper, new Vec3(3.5, 2, 5));
        cast(player, "many_hands", 1.25);
        helper.runAfterDelay(
                9, () -> helper.assertTrue(!has(near, PINNED), "Held without a warning"));
        helper.runAfterDelay(
                15,
                () -> {
                    helper.assertTrue(has(near, PINNED) && has(side, PINNED), "Not held");
                    helper.assertTrue(!has(far, PINNED), "Held too far away");
                    helper.assertTrue(!has(villager, PINNED), "Held a villager");
                    helper.assertTrue(!has(friend, PINNED), "Held a friend");
                    near(helper, lost(near), 0, "The damage");
                });
        // 2.5 seconds, a quarter more for the strength, and the warning.
        helper.runAfterDelay(70, () -> helper.assertTrue(has(near, PINNED), "Let go too early"));
        helper.runAfterDelay(
                80,
                () -> {
                    helper.assertTrue(!has(near, PINNED), "Held for ever");
                    end(helper, player, friend);
                });
    }

    /** Pushes a mob on, as its legs would. */
    private static void drive(GameTestHelper helper, LivingEntity mob, double speed, int ticks) {
        for (int i = 1; i <= ticks; i++) {
            helper.runAfterDelay(
                    i, () -> mob.setDeltaMovement(0, Math.min(0, mob.getDeltaMovement().y), speed));
        }
    }

    /** Stands three blocks ahead of the player. */
    private static ServerPlayer fenced(GameTestHelper helper, double strength) {
        floor(helper);
        ServerPlayer player = player(helper, new Vec3(3.5, 2, 0.5));
        player.setXRot((float) Math.toDegrees(Math.atan2(player.getEyeHeight(), 3)));
        cast(player, "bone_fence", strength);
        return player;
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aFenceStopsEnemiesForItsTime(GameTestHelper helper) {
        ServerPlayer player = fenced(helper, 1);
        Mob slow = dummy(helper, new Vec3(3.5, 2, 6));
        Mob fast = dummy(helper, new Vec3(2.5, 2, 6));
        Mob cow = enemy(helper, EntityType.COW, new Vec3(4.5, 2, 6));
        drive(helper, slow, -0.2, 140);
        drive(helper, fast, -1.5, 100);
        drive(helper, cow, -0.2, 40);
        helper.runAfterDelay(
                100,
                () -> {
                    helper.assertTrue(z(helper, slow) > 3.5, "Through at " + z(helper, slow));
                    helper.assertTrue(z(helper, fast) > 3.5, "Leapt to " + z(helper, fast));
                    helper.assertTrue(z(helper, cow) < 3, "A cow is stopped");
                });
        helper.runAfterDelay(
                140,
                () -> {
                    helper.assertTrue(z(helper, slow) < 3, "Stands after its time");
                    helper.assertTrue(Runs.count(player) == 0, "It runs on");
                    end(helper, player);
                });
    }

    static Arrow arrow(GameTestHelper helper, LivingEntity owner, Vec3 at, double speed) {
        Arrow arrow =
                new Arrow(
                        helper.getLevel(),
                        owner,
                        new ItemStack(Items.ARROW),
                        new ItemStack(Items.BOW));
        Vec3 spot = helper.absoluteVec(at);
        arrow.setPos(spot);
        arrow.setNoGravity(true);
        arrow.setDeltaMovement(0, 0, speed);
        helper.getLevel().addFreshEntity(arrow);
        return arrow;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aFenceStopsTheShotsOfEnemiesOnly(GameTestHelper helper) {
        ServerPlayer player = fenced(helper, 1);
        ServerPlayer friend = player(helper, new Vec3(6.5, 2, 0.5));
        Mob archer = enemy(helper, EntityType.SKELETON, new Vec3(5.5, 2, 7));
        Arrow theirs = arrow(helper, archer, new Vec3(3.5, 3, 6.5), -3);
        Arrow own = arrow(helper, player, new Vec3(2.5, 3, 1.5), 0.5);
        Arrow friends = arrow(helper, friend, new Vec3(4.5, 3, 1.5), 0.5);
        Arrow beside = arrow(helper, archer, new Vec3(0.3, 3, 6.5), -1);
        helper.runAfterDelay(
                5,
                () -> {
                    helper.assertTrue(theirs.isRemoved(), "The enemy's shot flies on");
                    near(helper, lost(player), 0, "The player's loss");
                    helper.assertTrue(!own.isRemoved(), "The player's own shot is stopped");
                    helper.assertTrue(!friends.isRemoved(), "The friend's shot is stopped");
                    helper.assertTrue(!beside.isRemoved(), "Stopped beside the fence");
                    end(helper, player, friend);
                });
    }

    /** Eight blows of six are 48. An arrow of 20 damage at one block a tick does 20. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aFenceBreaks(GameTestHelper helper) {
        ServerPlayer player = fenced(helper, 1);
        Mob archer = enemy(helper, EntityType.SKELETON, new Vec3(5.5, 2, 7));
        for (int i = 0; i < 3; i++) {
            int shot = i;
            helper.runAfterDelay(
                    2 + 4 * i,
                    () -> {
                        helper.assertTrue(Runs.count(player) == 1, "Broken by " + shot + " shots");
                        arrow(helper, archer, new Vec3(3.5, 3, 5.5), -1).setBaseDamage(20);
                    });
        }
        helper.runAfterDelay(
                16,
                () -> {
                    helper.assertTrue(Runs.count(player) == 0, "It took 60 damage and stands");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aPlayerHasOneFenceAtATime(GameTestHelper helper) {
        ServerPlayer player = fenced(helper, 1);
        cast(player, "bone_fence", 1);
        cast(player, "bone_fence", 1);
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(
                            Runs.count(player) == 1, Runs.count(player) + " fences stand");
                    player.kill();
                });
        helper.runAfterDelay(
                4,
                () -> {
                    helper.assertTrue(Runs.count(player) == 0, "It outlives its owner");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void enemiesGoForTheShedSkin(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, new Vec3(3.5, 2, 1.5));
        player.setOnGround(true);
        Mob after = dummy(helper, new Vec3(3.5, 2, 5));
        after.setTarget(player);
        Mob other = dummy(helper, new Vec3(1.5, 2, 5));
        Mob boss = enemy(helper, EntityType.ELDER_GUARDIAN, new Vec3(6, 3, 6));
        boss.setTarget(player);
        cast(player, "shed_skin", 1);
        helper.assertTrue(after.getTarget() instanceof SkinEntity, "Not fooled at once");
        helper.assertTrue(other.getTarget() == null, "It calls those who want nothing");
        helper.assertTrue(boss.getTarget() == player, "A boss is fooled");
        SkinEntity skin = (SkinEntity) after.getTarget();
        helper.assertTrue(!skin.shouldBeSaved(), "It is saved with the world");
        helper.runAfterDelay(
                2,
                () -> {
                    Vec3 speed = player.getDeltaMovement();
                    // Without any fall the player's own game would think they left the ground.
                    helper.assertTrue(speed.y < 0, "Lifted off the ground");
                    helper.assertTrue(speed.z > 0.9 && speed.x == 0, "Slides at " + speed);
                    after.doHurtTarget(skin);
                    helper.assertTrue(skin.isAlive(), "A blow ends it");
                });
        helper.runAfterDelay(
                10,
                () ->
                        helper.assertTrue(
                                player.getDeltaMovement().horizontalDistance() < 0.01,
                                "Slides on for ever"));
        helper.runAfterDelay(
                55, () -> helper.assertTrue(after.getTarget() == skin, "Not fooled for long"));
        helper.runAfterDelay(
                66,
                () -> {
                    helper.assertTrue(skin.isRemoved(), "It stands on");
                    helper.assertTrue(
                            after.getTarget() == player, "It has forgotten " + after.getTarget());
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSkinGoesWithItsOwner(GameTestHelper helper) {
        ServerPlayer player = player(helper, new Vec3(3.5, 2, 1.5));
        Mob after = dummy(helper, new Vec3(3.5, 2, 5));
        after.setNoGravity(true);
        after.setTarget(player);
        cast(player, "shed_skin", 1);
        LivingEntity skin = after.getTarget();
        Casters.remove(player);
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(skin.isRemoved(), "Left behind");
                    // It may have found the player of a test next door by now.
                    LivingEntity next = after.getTarget();
                    helper.assertTrue(next != skin && next != player, "Still after " + next);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aForkedTongueSplitsTheShots(GameTestHelper helper) {
        ServerPlayer player = player(helper, new Vec3(3.5, 2, 0.5));
        Mob mob = dummy(helper, new Vec3(3.5, 2, 2.5));
        mob.setNoGravity(true);
        cast(player, "forked_tongue", 1);
        helper.assertTrue(
                SpellStates.get(player, BuiltIn.SPLIT_SHOTS).isPresent(), "Nothing granted");
        Casting.attack(player);
        helper.runAfterDelay(
                3,
                () -> {
                    near(
                            helper,
                            lost(mob),
                            3 * MagicConfig.get().bolt().damage() * 0.5,
                            "The damage of three shots");
                    player.kill();
                });
        helper.runAfterDelay(
                5,
                () -> {
                    helper.assertTrue(
                            SpellStates.get(player, BuiltIn.SPLIT_SHOTS).isEmpty(),
                            "It outlasts death");
                    end(helper, player);
                });
    }

    /** The README's example, a spell of a data pack: a cone that throws back, and bleeding. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theExampleOfTheReadmeWorks(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, new Vec3(3.5, 2, 2.5));
        Mob front = dummy(helper, new Vec3(3.5, 2, 4));
        Mob behind = dummy(helper, new Vec3(3.5, 2, 0.8));
        ResourceLocation gust = ResourceLocation.parse("mypack:grave_wind");
        helper.assertTrue(
                MagicData.spell(player.registryAccess(), gust).isPresent(),
                "Not read: " + MagicData.problems(player.registryAccess()));
        helper.getLevel()
                .getServer()
                .getCommands()
                .performPrefixedCommand(
                        player.createCommandSourceStack().withPermission(2),
                        "slopmagic cast mypack:grave_wind 1 8");
        near(helper, lost(front), 8, "One blow of netherite");
        helper.runAfterDelay(
                14,
                () -> {
                    helper.assertTrue(z(helper, front) > 6, "Thrown to " + z(helper, front));
                    helper.assertTrue(lost(front) > 8, "It doesn't bleed");
                    near(helper, lost(behind), 0, "Behind the back");
                    end(helper, player);
                });
    }

    /** A pack with mistakes costs its own spells only, and its author is told. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void brokenSpellsAreReported(GameTestHelper helper) {
        var problems = MagicData.problems(helper.getLevel().registryAccess());
        helper.assertTrue(problems.size() == 2, "Problems: " + problems);
        helper.assertTrue(
                problems.stream()
                        .anyMatch(line ->
                                line.contains("data/mypack/slop_magic/spell/broken.json")
                                        && line.contains("needs somebody to act on")),
                "The mistake isn't named: " + problems);
        helper.assertTrue(
                problems.stream().anyMatch(line -> line.contains("there is no sigil mypack:none")),
                "The missing sigil isn't named: " + problems);
        helper.succeed();
    }
}
