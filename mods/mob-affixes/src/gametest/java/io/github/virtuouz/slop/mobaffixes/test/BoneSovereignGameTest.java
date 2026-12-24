package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.BoneShards;
import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.behavior.Steering;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.behavior.TestExposure;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Sizes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class BoneSovereignGameTest implements FabricGameTest {
    // Where the cow stands, three blocks south of the boss.
    private static final BlockPos AHEAD = POS.south(3);
    // Out of the way of everything the boss does.
    private static final BlockPos AWAY = new BlockPos(0, 2, 0);
    private static final int SEED = 7;
    // For the wide floors: not so close under another test's floor that it would shelter it.
    private static final int HIGH = 22;
    // A skeleton of 1.99 blocks, at his size.
    private static final double FULL = 1.99 * 1.2;

    @GameTest(template = EMPTY_STRUCTURE)
    public void sovereignHasItsFiveMoves(GameTestHelper helper) {
        same(
                helper,
                "[aimed_arrow, royal_guard, arrow_rain, soul_lance, bone_prison]",
                Behaviors.moveNames(Keywords.BONE_SOVEREIGN).toString(),
                "moves");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
    public void aimedArrowFliesAtItsStrike(GameTestHelper helper) {
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "aimed_arrow");
        helper.runAtTickTime(
                21,
                () -> {
                    same(helper, 0, arrows(helper), "no arrow yet");
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "no damage before");
                });
        helper.runAtTickTime(
                35,
                () -> {
                    helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "hit");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
    public void aimedArrowCanBeDodged(GameTestHelper helper) {
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "aimed_arrow");
        // The aim has stopped following by now.
        helper.runAtTickTime(19, () -> move(helper, cow, AHEAD.west(3)));
        helper.runAtTickTime(
                23, () -> same(helper, 1, arrows(helper), "one arrow, past where it stood"));
        helper.runAtTickTime(
                40,
                () -> {
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "dodged");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void enragedSovereignFiresThreeArrows(GameTestHelper helper) {
        Mob boss = boss(helper);
        boss.setHealth(boss.getMaxHealth() * 0.3F);
        Mob cow = cow(helper, AHEAD);
        // The roar comes first.
        helper.runAtTickTime(70, () -> start(helper, boss, "aimed_arrow", cow));
        helper.runAtTickTime(87, () -> move(helper, cow, AWAY));
        helper.runAtTickTime(
                91,
                () -> {
                    same(helper, 3, arrows(helper), "arrows");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 180)
    public void royalGuardIsCalledUpToItsLimit(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, POS.south(2));
        // The guards go after it, and it has to stay alive.
        cow.setInvulnerable(true);
        helper.onEachTick(() -> Summons.of(boss).forEach(Mob::setPersistenceRequired));
        start(helper, boss, cow, "royal_guard");
        helper.runAtTickTime(38, () -> same(helper, 0, Summons.of(boss).size(), "warning first"));
        helper.runAtTickTime(
                50,
                () -> {
                    same(helper, 3, Summons.of(boss).size(), "first call");
                    for (Mob guard : Summons.of(boss)) {
                        same(helper, EntityType.SKELETON, guard.getType(), "guard");
                        // One in a hundred rolls Diamond, and throws bone shards instead.
                        same(
                                helper,
                                BoneShards.throwsShards(guard) ? Items.AIR : Items.BOW,
                                guard.getMainHandItem().getItem(),
                                "weapon");
                        same(
                                helper,
                                Items.IRON_HELMET,
                                guard.getItemBySlot(EquipmentSlot.HEAD).getItem(),
                                "helmet");
                        CompoundTag tag = new CompoundTag();
                        guard.saveWithoutId(tag);
                        // Only the helmet: the bow drops as usual.
                        near(
                                helper,
                                0,
                                tag.getList("ArmorDropChances", 5)
                                        .getFloat(EquipmentSlot.HEAD.getIndex()),
                                "drop chance");
                        guard.setNoAi(true);
                    }
                });
        helper.runAtTickTime(80, () -> again(helper, boss, "royal_guard"));
        helper.runAtTickTime(
                125,
                () -> {
                    same(helper, 6, Summons.of(boss).size(), "second call");
                    Summons.of(boss).forEach(guard -> guard.setNoAi(true));
                    Cooldowns.start(boss, "move.royal_guard", 0);
                });
        helper.runAtTickTime(
                160,
                () -> {
                    helper.assertTrue(!Behaviors.isAttacking(boss), "not at the limit");
                    same(helper, 6, Summons.of(boss).size(), "at the limit");
                    Summons.of(boss).forEach(Mob::discard);
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void arrowRainHitsTheMarkedCircle(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "arrow_rain");
        helper.runAtTickTime(
                38, () -> near(helper, cow.getMaxHealth(), cow.getHealth(), "no damage before"));
        helper.runAtTickTime(
                75,
                () -> {
                    helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "rained on");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void arrowRainCanBeLeftOrSheltered(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "arrow_rain");
        // The mark has stopped following by now, and a roof goes up over it.
        helper.runAtTickTime(
                24,
                () -> {
                    for (int x = -1; x <= 1; x++) {
                        for (int z = -1; z <= 1; z++) {
                            helper.setBlock(AHEAD.offset(x, 3, z), Blocks.STONE);
                        }
                    }
                });
        helper.runAtTickTime(
                48,
                () -> {
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "sheltered");
                    move(helper, cow, AWAY);
                });
        helper.runAtTickTime(
                75,
                () -> {
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "gone");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
    public void soulLanceHitsOnceAndSlows(GameTestHelper helper) {
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "soul_lance");
        float[] health = {0};
        helper.runAtTickTime(
                31, () -> near(helper, cow.getMaxHealth(), cow.getHealth(), "no damage before"));
        helper.runAtTickTime(
                34,
                () -> {
                    health[0] = cow.getHealth();
                    helper.assertTrue(health[0] < cow.getMaxHealth() - 20, "hit hard");
                    helper.assertTrue(cow.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "slowed");
                });
        helper.runAtTickTime(
                60,
                () -> {
                    near(helper, health[0], cow.getHealth(), "one shot, not a beam");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
    public void soulLanceLineLocksBeforeTheShot(GameTestHelper helper) {
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "soul_lance");
        // Half a second before the shot the line stays where it is.
        helper.runAtTickTime(25, () -> move(helper, cow, AHEAD.west(2)));
        helper.runAtTickTime(
                40,
                () -> {
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "stepped out of the line");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void guardsWardOffProjectiles(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "royal_guard");
        helper.runAtTickTime(
                50,
                () -> {
                    float full = boss.getHealth();
                    Arrow arrow = EntityType.ARROW.create(helper.getLevel());
                    arrow.setPos(boss.position().add(0, 1, 1));
                    DamageSources sources = helper.getLevel().damageSources();
                    boss.hurt(sources.arrow(arrow, cow), 10);
                    boss.hurt(sources.thrown(arrow, cow), 10);
                    near(helper, full, boss.getHealth(), "shatters on the ward");
                    boss.invulnerableTime = 0;
                    boss.hurt(sources.mobAttack(cow), 10);
                    helper.assertTrue(boss.getHealth() < full, "melee gets through");
                    boss.setHealth(full);
                    Summons.of(boss).forEach(Mob::kill);
                });
        helper.runAtTickTime(
                55,
                () -> {
                    float full = boss.getHealth();
                    Arrow arrow = EntityType.ARROW.create(helper.getLevel());
                    arrow.setPos(boss.position().add(0, 1, 1));
                    boss.invulnerableTime = 0;
                    boss.hurt(helper.getLevel().damageSources().arrow(arrow, cow), 10);
                    helper.assertTrue(boss.getHealth() < full, "no guards, no ward");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void guardsAreKeptClose(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        move(helper, boss, new BlockPos(0, 2, 0));
        Mob cow = cow(helper, new BlockPos(1, 2, 1));
        cow.setInvulnerable(true);
        start(helper, boss, cow, "royal_guard");
        Vec3 far = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(7, 2, 7)));
        helper.runAtTickTime(
                50,
                () ->
                        Summons.of(boss)
                                .forEach(guard -> {
                                    guard.setPersistenceRequired();
                                    // Their keywords are random, and a blinking one that is hit
                                    // by a stray arrow can end up where no thread gets it back.
                                    guard.setInvulnerable(true);
                                    guard.setPos(far);
                                }));
        helper.runAtTickTime(
                110,
                () -> {
                    for (Mob guard : Summons.of(boss)) {
                        helper.assertTrue(
                                guard.distanceTo(boss) < 7.5,
                                "stayed " + guard.distanceTo(boss) + " away");
                    }
                    Summons.of(boss).forEach(Mob::discard);
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void guardsNeverTurnOnTheKingOrEachOther(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        cow.setInvulnerable(true);
        start(helper, boss, cow, "royal_guard");
        boolean[] struck = {false};
        helper.runAtTickTime(
                50,
                () -> {
                    List<Mob> guards = Summons.of(boss);
                    Mob guard = guards.get(0);
                    guard.setTarget(guards.get(1));
                    same(helper, cow, guard.getTarget(), "instead of a guard");
                    guard.setTarget(boss);
                    same(helper, cow, guard.getTarget(), "instead of the king");
                    // A stray arrow, which its own AI would avenge.
                    guard.hurt(helper.getLevel().damageSources().mobAttack(guards.get(1)), 1);
                    struck[0] = true;
                });
        helper.onEachTick(() -> {
            if (struck[0]) {
                for (Mob guard : Summons.of(boss)) {
                    var target = guard.getTarget();
                    helper.assertTrue(
                            target != boss && !Summons.of(boss).contains(target),
                            "turned on its own");
                }
            }
        });
        helper.runAtTickTime(
                70,
                () -> {
                    boss.setTarget(null);
                    Mob guard = Summons.of(boss).get(0);
                    guard.setTarget(Summons.of(boss).get(1));
                    helper.assertTrue(guard.getTarget() == null, "nobody, without a king's target");
                    Summons.of(boss).forEach(Mob::discard);
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
    public void aGuardStuckBelowALedgeIsBroughtBack(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        cow.setInvulnerable(true);
        start(helper, boss, cow, "royal_guard");
        Mob[] lost = {null};
        helper.runAtTickTime(
                50,
                () -> {
                    List<Mob> guards = Summons.of(boss);
                    lost[0] = guards.get(0);
                    guards.stream().skip(1).forEach(Mob::discard);
                    // The king on a high ledge, his guard at the foot of it.
                    for (int x = 0; x < 5; x++) {
                        for (int z = 0; z < 5; z++) {
                            helper.setBlock(new BlockPos(x, 8, z), Blocks.STONE);
                        }
                    }
                    move(helper, boss, new BlockPos(2, 9, 2));
                    move(helper, lost[0], new BlockPos(6, 2, 6));
                    lost[0].setNoAi(true);
                });
        helper.runAtTickTime(
                90, () -> helper.assertTrue(lost[0].getY() < boss.getY() - 5, "not at once"));
        helper.runAtTickTime(
                130,
                () -> {
                    helper.assertTrue(lost[0].distanceTo(boss) < 3.5, "back at the king");
                    helper.assertTrue(helper.getLevel().noCollision(lost[0]), "not in a block");
                    lost[0].discard();
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "guardDrawn", timeoutTicks = 100)
    public void aPlayerCanDrawAGuardOffAndItStaysDrawn(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        cow.setInvulnerable(true);
        start(helper, boss, cow, "royal_guard");
        ServerPlayer player = survivor(helper, POS.west(3));
        helper.runAtTickTime(
                50,
                () -> {
                    List<Mob> guards = Summons.of(boss);
                    Mob guard = guards.get(0);
                    // A guard that is drawing its bow keeps its target until it has shot.
                    guard.setNoAi(true);
                    guard.stopUsingItem();
                    var sources = helper.getLevel().damageSources();
                    guard.hurt(sources.playerAttack(player), 6);
                    guard.setTarget(player);
                    same(helper, player, guard.getTarget(), "drawn");
                    // A stray arrow must not pull it back off the player.
                    guard.setTarget(guards.get(1));
                    same(helper, player, guard.getTarget(), "still the player");
                });
        helper.runAtTickTime(
                60,
                () -> {
                    same(helper, player, Summons.of(boss).get(0).getTarget(), "and stays");
                    remove(helper, player);
                    Summons.of(boss).forEach(Mob::discard);
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void noGuardJumpsAfterAFleeingSkull(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        cow.setInvulnerable(true);
        start(helper, boss, cow, "royal_guard");
        Mob[] lost = {null};
        helper.runAtTickTime(
                50,
                () -> {
                    List<Mob> guards = Summons.of(boss);
                    lost[0] = guards.get(0);
                    guards.stream().skip(1).forEach(Mob::discard);
                    for (int x = 0; x < 5; x++) {
                        for (int z = 0; z < 5; z++) {
                            helper.setBlock(new BlockPos(x, 8, z), Blocks.STONE);
                        }
                    }
                    move(helper, boss, new BlockPos(2, 9, 2));
                    move(helper, lost[0], new BlockPos(6, 2, 6));
                    lost[0].setNoAi(true);
                });
        helper.runAtTickTime(
                70, () -> helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "starts"));
        // Long past the three seconds that would otherwise bring it back.
        helper.runAtTickTime(
                260, () -> helper.assertTrue(lost[0].getY() < boss.getY() - 5, "left to walk"));
        // The state is over after 210 ticks, and then the three seconds count.
        helper.runAtTickTime(
                370,
                () -> {
                    helper.assertTrue(lost[0].distanceTo(boss) < 3.5, "back once he stands");
                    lost[0].discard();
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "unstrungTurns", timeoutTicks = 300)
    public void heStandsUpAndGoesForWhoHurtHimMost(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        ServerPlayer close = survivor(helper, POS.west(2));
        ServerPlayer hurting = survivor(helper, POS.east(3));
        helper.runAtTickTime(2, () -> Behaviors.startMove(boss, "vulnerable"));
        helper.runAtTickTime(
                40,
                () -> {
                    boss.hurt(helper.getLevel().damageSources().playerAttack(hurting), 5);
                    helper.assertTrue(boss.getTarget() == null, "a skull only flees");
                });
        helper.runAtTickTime(
                214,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(boss), "over");
                    same(helper, hurting, boss.getTarget(), "who hurt him");
                    remove(helper, close);
                    remove(helper, hurting);
                    done(helper, boss);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "unstrungNobody", timeoutTicks = 300)
    public void unhurtHeStandsUpAndGoesForTheNearest(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        ServerPlayer close = survivor(helper, POS.west(2));
        ServerPlayer far = survivor(helper, POS.east(3));
        helper.runAtTickTime(2, () -> Behaviors.startMove(boss, "vulnerable"));
        helper.runAtTickTime(
                214,
                () -> {
                    same(helper, close, boss.getTarget(), "the nearest");
                    remove(helper, close);
                    remove(helper, far);
                    done(helper, boss);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void aBoxedInSkullKeepsMovingAndRebuilds(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        boss.setNoAi(false);
        helper.runAtTickTime(2, () -> Behaviors.startMove(boss, "vulnerable"));
        // A closed room of 3 x 3 around it, once the king has collapsed.
        helper.runAtTickTime(
                15,
                () -> {
                    for (int x = 2; x <= 6; x++) {
                        for (int z = 2; z <= 6; z++) {
                            if (x == 2 || x == 6 || z == 2 || z == 6) {
                                for (int y = 2; y <= 5; y++) {
                                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                                }
                            }
                        }
                    }
                });
        Vec3[] last = {null};
        double[] walked = {0};
        int[] jumps = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() < 30 || helper.getTick() > 175) {
                return;
            }
            if (last[0] != null) {
                double step = boss.position().distanceTo(last[0]);
                walked[0] += step;
                if (step > 1) {
                    jumps[0]++;
                }
            }
            last[0] = boss.position();
        });
        helper.runAtTickTime(
                216,
                () -> {
                    helper.assertTrue(walked[0] > 5, "froze: " + walked[0]);
                    helper.assertTrue(jumps[0] <= 1, "vanished " + jumps[0] + " times");
                    helper.assertTrue(!Behaviors.isExposed(boss), "over");
                    near(helper, FULL, boss.getBbHeight(), "whole");
                    helper.assertTrue(helper.getLevel().noCollision(boss), "not in a wall");
                    done(helper, boss);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSavedSkullsPlaceIsKnownBeforeTheWorldLoads(GameTestHelper helper) {
        helper.assertTrue(SavedDataAtStart.knowsTheSkull, "registered too late: it is dropped");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
    public void bonePrisonIsOnlyForThoseWhoComeClose(GameTestHelper helper) {
        floor(helper);
        Mob boss = spawn(helper, EntityType.SKELETON, Tier.NETHERITE, Keywords.BONE_SOVEREIGN);
        TestMobs.onlyMoves(boss, Keywords.BONE_SOVEREIGN, "bone_prison");
        move(helper, boss, new BlockPos(1, 2, 1));
        Mob cow = cow(helper, new BlockPos(6, 2, 6));
        helper.runAtTickTime(2, () -> boss.setTarget(cow));
        helper.runAtTickTime(
                20,
                () -> {
                    helper.assertTrue(!Behaviors.isAttacking(boss), "too far");
                    move(helper, cow, new BlockPos(3, 2, 3));
                });
        helper.runAtTickTime(
                25,
                () -> {
                    helper.assertTrue(Behaviors.isAttacking(boss), "close enough");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
    public void heStepsBackFromHisPrison(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, POS.south(2));
        start(helper, boss, cow, "bone_prison");
        Vec3 from = boss.position();
        helper.runAtTickTime(28, () -> near(helper, 0, boss.position().distanceTo(from), "stays"));
        helper.runAtTickTime(
                35,
                () -> {
                    helper.assertTrue(boss.distanceTo(cow) > 4.5, "stepped back");
                    helper.assertTrue(helper.getLevel().noCollision(boss), "not stuck in a wall");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
    public void coverStopsTheSoulLance(GameTestHelper helper) {
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "soul_lance");
        // Ducking behind a wall works even after the line has locked.
        helper.runAtTickTime(
                27,
                () -> {
                    for (int x = 2; x <= 6; x++) {
                        for (int y = 2; y <= 5; y++) {
                            helper.setBlock(x, y, POS.getZ() + 2, Blocks.STONE);
                        }
                    }
                });
        helper.runAtTickTime(
                40,
                () -> {
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "behind the wall");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 140)
    public void bonePrisonHoldsThenSnapsShut(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        double gap = prison(helper, boss, cow);
        float[] health = {cow.getMaxHealth()};
        helper.runAtTickTime(
                28, () -> near(helper, cow.getMaxHealth(), cow.getHealth(), "no damage before"));
        helper.runAtTickTime(
                36,
                () -> {
                    near(helper, health[0], cow.getHealth(), "inside the ring is only slowed");
                    helper.assertTrue(cow.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "slowed");
                    // Walking into the ribs gets pushed back.
                    onRing(helper, cow, gap + Math.PI, 2.9);
                });
        helper.runAtTickTime(
                38,
                () -> {
                    Vec3 push = cow.getDeltaMovement();
                    double out =
                            push.x * Math.cos(gap + Math.PI) + push.z * Math.sin(gap + Math.PI);
                    helper.assertTrue(out < 0, "held in: " + push);
                    move(helper, cow, AHEAD);
                });
        helper.runAtTickTime(
                95,
                () -> {
                    helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "snapped shut");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 140)
    public void bonePrisonHurtsOnTheRing(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        double gap = prison(helper, boss, cow);
        helper.runAtTickTime(29, () -> onRing(helper, cow, gap + Math.PI, 3));
        helper.runAtTickTime(
                33,
                () -> {
                    helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "speared");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
    public void enragedPrisonHasANarrowerGap(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        boss.setHealth(boss.getMaxHealth() * 0.3F);
        Mob cow = cow(helper, AHEAD);
        // The roar comes first.
        helper.runAtTickTime(
                70,
                () -> {
                    boss.getRandom().setSeed(SEED);
                    start(helper, boss, "bone_prison", cow);
                });
        double gap = RandomSource.create(SEED).nextDouble() * Math.PI * 2;
        // 35 degrees off the middle of the gap is inside the calm one, outside this one.
        helper.runAtTickTime(97, () -> onRing(helper, cow, gap + Math.toRadians(35), 3));
        helper.runAtTickTime(
                102,
                () -> {
                    helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "speared");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 140)
    public void bonePrisonCanBeLeftByItsGap(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        double gap = prison(helper, boss, cow);
        helper.runAtTickTime(29, () -> onRing(helper, cow, gap, 3));
        helper.runAtTickTime(36, () -> onRing(helper, cow, gap, 4.5));
        helper.runAtTickTime(
                95,
                () -> {
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "walked out");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 140)
    public void dyingCancelsMovesAndWhatTheyLeft(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        prison(helper, boss, cow);
        helper.runAtTickTime(40, () -> boss.kill());
        helper.runAtTickTime(
                100,
                () -> {
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "nothing snaps shut");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void dyingMidWindUpFiresNothing(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "arrow_rain");
        helper.runAtTickTime(15, () -> boss.kill());
        helper.runAtTickTime(
                70,
                () -> {
                    same(helper, 0, arrows(helper), "arrows");
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "unhurt");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void unstrungAfterFiveMovesOrTheCommand(GameTestHelper helper) {
        floor(helper);
        Mob counted = boss(helper);
        TestExposure.movesDone(counted, 5);
        helper.runAtTickTime(
                3,
                () -> {
                    helper.assertTrue(Behaviors.isExposed(counted), "by itself");
                    counted.discard();
                    Mob boss = boss(helper);
                    helper.runAfterDelay(
                            3,
                            () -> {
                                helper.assertTrue(
                                        Behaviors.startMove(boss, "vulnerable"), "the command");
                                near(helper, FULL, boss.getBbHeight(), "whole as he collapses");
                            });
                    helper.runAfterDelay(
                            33,
                            () -> {
                                near(helper, FULL * 0.29, boss.getBbHeight(), "only the skull");
                                near(
                                        helper,
                                        FULL * 0.232,
                                        boss.getBbWidth(),
                                        "as wide as it looks");
                                helper.assertTrue(heap(helper) > 8, "a heap stays behind");
                                boss.discard();
                                helper.succeed();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void unstrungBreaksTheWardAndTakesDouble(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        cow.setInvulnerable(true);
        start(helper, boss, cow, "royal_guard");
        // Called guards roll keywords and shoot past each other. A stray arrow can float one or
        // blink it off the floor, so make them plain and unarmed before they draw.
        helper.runAtTickTime(
                45,
                () -> {
                    helper.assertTrue(!Summons.of(boss).isEmpty(), "guards called");
                    for (Mob guard : Summons.of(boss)) {
                        AffixedMobs.assign(guard, Tier.NONE, List.of(), true);
                        guard.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                    }
                });
        helper.runAtTickTime(
                70,
                () -> {
                    Arrow arrow = EntityType.ARROW.create(helper.getLevel());
                    arrow.setPos(boss.position().add(0, 1, 1));
                    var shot = helper.getLevel().damageSources().arrow(arrow, cow);
                    near(helper, 0, Behaviors.incomingDamageMultiplier(boss, shot), "warded");
                    Summons.of(boss).forEach(Mob::setPersistenceRequired);
                    helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "starts");
                    near(helper, 2, Behaviors.incomingDamageMultiplier(boss, shot), "arrows work");
                });
        helper.runAtTickTime(
                105,
                () -> {
                    helper.assertTrue(!Summons.of(boss).isEmpty(), "guards live");
                    helper.assertTrue(!warded(boss), "no ward shown");
                    for (Mob guard : Summons.of(boss)) {
                        helper.assertTrue(Steering.isHeld(guard), "under orders");
                        helper.assertTrue(guard.distanceTo(boss) < 4, "at the skull");
                    }
                    Summons.of(boss).forEach(Mob::discard);
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void heRebuildsInTime(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        var magic = helper.getLevel().damageSources().magic();
        helper.runAtTickTime(2, () -> Behaviors.startMove(boss, "vulnerable"));
        // A second of collapse, eight as a skull, and a second and a half to stand up.
        helper.runAtTickTime(
                170, () -> near(helper, FULL * 0.29, boss.getBbHeight(), "still a skull"));
        helper.runAtTickTime(
                195,
                () -> {
                    near(helper, FULL, boss.getBbHeight(), "standing up");
                    near(helper, 1, Behaviors.incomingDamageMultiplier(boss, magic), "closed");
                });
        helper.runAtTickTime(
                216,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(boss), "over");
                    helper.assertTrue(heap(helper) == 0, "bones used up");
                    done(helper, boss);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void aCrackedCrownSlowsTheRebuild(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        var magic = helper.getLevel().damageSources().magic();
        helper.runAtTickTime(2, () -> Behaviors.startMove(boss, "vulnerable"));
        // 12% of 300 is 36. Twice 17 is just short of it.
        helper.runAtTickTime(40, () -> boss.hurt(magic, 17));
        helper.runAtTickTime(
                195,
                () -> near(helper, 1, Behaviors.incomingDamageMultiplier(boss, magic), "whole"));
        helper.runAtTickTime(
                197,
                () -> {
                    // Too late for the short rebuild: he falls apart again and takes twice as much.
                    boss.invulnerableTime = 0;
                    boss.hurt(magic, 20);
                    near(helper, 2, Behaviors.incomingDamageMultiplier(boss, magic), "cracked");
                });
        helper.runAtTickTime(255, () -> helper.assertTrue(Behaviors.isExposed(boss), "slowly"));
        helper.runAtTickTime(
                268,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(boss), "over");
                    done(helper, boss);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void deathAndUnloadingGiveTheSkullItsSizeBack(GameTestHelper helper) {
        floor(helper);
        Mob dying = boss(helper);
        Mob leaving = boss(helper);
        move(helper, leaving, new BlockPos(1, 2, 1));
        Behaviors.startMove(dying, "vulnerable");
        Behaviors.startMove(leaving, "vulnerable");
        helper.runAtTickTime(
                30,
                () -> {
                    move(helper, dying, POS.east(2));
                    Vec3 where = dying.position();
                    dying.hurt(helper.getLevel().damageSources().magic(), 10_000);
                    near(helper, FULL, dying.getBbHeight(), "size after death");
                    near(helper, 0, dying.position().distanceTo(where), "drops where it was");
                    leaving.discard();
                    near(helper, FULL, leaving.getBbHeight(), "size after unloading");
                });
        helper.runAtTickTime(
                40,
                () -> {
                    same(helper, 0, heap(helper), "no heap left");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void aSkullSavedInATightPlaceComesBackInTheOpen(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Behaviors.startMove(boss, "vulnerable");
        helper.runAtTickTime(
                30,
                () -> {
                    BlockPos tight = new BlockPos(1, 2, 1);
                    helper.setBlock(tight.above(), Blocks.STONE);
                    move(helper, boss, tight);
                    CompoundTag saved = new CompoundTag();
                    boss.saveWithoutId(saved);
                    boss.discard();
                    Mob loaded = EntityType.SKELETON.create(helper.getLevel());
                    loaded.load(saved);
                    loaded.setUUID(UUID.randomUUID());
                    // The size pinned for the test isn't saved, so it would grow to a giant.
                    Sizes.pin(loaded, Behaviors.designSize(Keywords.BONE_SOVEREIGN), 0, 0);
                    helper.getLevel().addFreshEntity(loaded);
                    helper.runAfterDelay(
                            5,
                            () -> {
                                helper.assertTrue(!Behaviors.isExposed(loaded), "back to normal");
                                near(helper, FULL, loaded.getBbHeight(), "whole");
                                helper.assertTrue(
                                        helper.getLevel().noCollision(loaded), "not in a block");
                                loaded.discard();
                                helper.succeed();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void heNeverStandsUpInsideABlock(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        helper.runAtTickTime(2, () -> Behaviors.startMove(boss, "vulnerable"));
        // The skull is under a low roof when the bones come for it.
        helper.runAtTickTime(
                175,
                () -> {
                    for (int x = 0; x < 3; x++) {
                        for (int z = 0; z < 3; z++) {
                            helper.setBlock(new BlockPos(x, 3, z), Blocks.STONE);
                        }
                    }
                    move(helper, boss, new BlockPos(1, 2, 1));
                });
        helper.runAtTickTime(
                216,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(boss), "over");
                    near(helper, FULL, boss.getBbHeight(), "whole");
                    helper.assertTrue(helper.getLevel().noCollision(boss), "not in the roof");
                    done(helper, boss);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "unstrungLeash", timeoutTicks = 600)
    public void theSkullStaysOnItsLeashAndOutOfLava(GameTestHelper helper) {
        platform(helper, HIGH);
        Mob boss = high(helper, boss(helper), POS, HIGH);
        boss.setNoAi(false);
        Vec3 heap = boss.position();
        boolean[] free = {false};
        whenTicking(
                helper,
                40,
                () -> {
                    Behaviors.startMove(boss, "vulnerable");
                    helper.runAfterDelay(38, () -> strayTooFar(helper, boss, heap, free));
                });
        // Running by itself it never goes further than that either.
        helper.onEachTick(() -> {
            if (free[0] && Behaviors.isExposed(boss)) {
                helper.assertTrue(boss.position().distanceTo(heap) < 16, "within the leash");
            }
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "unstrungChase", timeoutTicks = 600)
    public void aLoneSprinterCanCatchTheSkull(GameTestHelper helper) {
        platform(helper, HIGH);
        Mob boss = high(helper, boss(helper), POS, HIGH);
        boss.setNoAi(false);
        ServerPlayer player = survivor(helper, POS.west(4).above(HIGH));
        // Ticks since it started.
        int[] age = {-1};
        int[] inReach = {0};
        double[] ran = {0};
        double[] highest = {0};
        Vec3[] last = {null};
        whenTicking(
                helper,
                40,
                () -> {
                    Behaviors.startMove(boss, "vulnerable");
                    age[0] = 0;
                });
        helper.onEachTick(() -> {
            if (age[0] < 0 || ++age[0] < 22 || age[0] > 178) {
                if (age[0] == 180) {
                    helper.assertTrue(ran[0] > 10, "it fled: " + ran[0]);
                    helper.assertTrue(inReach[0] > 30, "in reach for " + inReach[0] + " ticks");
                    helper.assertTrue(highest[0] < 1.5, "one player never makes it leap");
                    remove(helper, player);
                    clear(helper, HIGH);
                    done(helper, boss);
                }
                return;
            }
            Vec3 way = boss.position().subtract(player.position()).multiply(1, 0, 1);
            // Sprinting is 0.28 blocks a tick.
            Vec3 step = way.length() > 1 ? way.normalize().scale(0.28) : Vec3.ZERO;
            Vec3 next = player.position().add(step);
            player.teleportTo(next.x, next.y, next.z);
            if (way.length() < 3) {
                inReach[0]++;
            }
            if (last[0] != null) {
                ran[0] += boss.position().distanceTo(last[0]);
            }
            last[0] = boss.position();
            highest[0] = Math.max(highest[0], boss.getY() - player.getY());
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "unstrungNearest", timeoutTicks = 600)
    public void theSkullFleesTheNearestPlayerNotItsTarget(GameTestHelper helper) {
        platform(helper, HIGH);
        Mob boss = high(helper, boss(helper), POS, HIGH);
        boss.setNoAi(false);
        ServerPlayer target = survivor(helper, POS.east(12).above(HIGH));
        ServerPlayer near = survivor(helper, POS.west(3).above(HIGH));
        whenTicking(
                helper,
                40,
                () -> {
                    boss.setTarget(target);
                    Behaviors.startMove(boss, "vulnerable");
                    helper.runAfterDelay(
                            48,
                            () -> {
                                helper.assertTrue(
                                        boss.distanceTo(near) > 5,
                                        "away from " + boss.distanceTo(near));
                                remove(helper, near);
                                remove(helper, target);
                                clear(helper, HIGH);
                                done(helper, boss);
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "unstrungSurrounded", timeoutTicks = 600)
    public void theSkullLeapsOutWhenPlayersSurroundIt(GameTestHelper helper) {
        platform(helper, HIGH);
        Mob boss = high(helper, boss(helper), POS, HIGH);
        boss.setNoAi(false);
        ServerPlayer west = survivor(helper, POS.west(2).above(HIGH));
        ServerPlayer east = survivor(helper, POS.east(2).above(HIGH));
        double floor = boss.getY();
        boolean[] leapt = {false};
        helper.onEachTick(() -> leapt[0] |= boss.getY() > floor + 1.5);
        whenTicking(
                helper,
                40,
                () -> {
                    Behaviors.startMove(boss, "vulnerable");
                    helper.runAfterDelay(
                            38,
                            () -> {
                                helper.assertTrue(leapt[0], "leapt");
                                // Losing one in the middle of it breaks nothing.
                                remove(helper, west);
                            });
                    helper.runAfterDelay(
                            58,
                            () -> {
                                helper.assertTrue(Behaviors.isExposed(boss), "goes on");
                                remove(helper, east);
                                clear(helper, HIGH);
                                done(helper, boss);
                            });
                });
    }

    /**
     * Puts the skull far off its leash and waits for it to be back. On a loaded computer a distant
     * chunk can stop ticking for a while, which ends the state, so this tries again then.
     */
    private static void strayTooFar(GameTestHelper helper, Mob boss, Vec3 heap, boolean[] free) {
        if (!Behaviors.isExposed(boss)) {
            boss.teleportTo(heap.x, heap.y, heap.z);
            Behaviors.startMove(boss, "vulnerable");
            helper.runAfterDelay(38, () -> strayTooFar(helper, boss, heap, free));
            return;
        }
        boss.teleportTo(heap.x + 20, heap.y, heap.z);
        helper.runAfterDelay(
                3,
                () -> {
                    if (boss.position().distanceTo(heap) > 14.5) {
                        helper.runAfterDelay(30, () -> strayTooFar(helper, boss, heap, free));
                        return;
                    }
                    BlockPos pool = POS.west(6).above(HIGH - 1);
                    helper.setBlock(pool, Blocks.LAVA);
                    Vec3 lava = Vec3.atBottomCenterOf(helper.absolutePos(pool));
                    boss.teleportTo(lava.x, lava.y, lava.z);
                    helper.runAfterDelay(
                            5,
                            () -> {
                                helper.assertTrue(!boss.isInLava(), "out of the lava");
                                free[0] = true;
                            });
                    helper.runAfterDelay(
                            60,
                            () -> {
                                clear(helper, HIGH);
                                done(helper, boss);
                            });
                });
    }

    /** A boss that only does what the test tells it to. */
    private static Mob boss(GameTestHelper helper) {
        Mob boss = spawn(helper, EntityType.SKELETON, Tier.NETHERITE, Keywords.BONE_SOVEREIGN);
        TestMobs.onlyMoves(boss, Keywords.BONE_SOVEREIGN, "enrage");
        return boss;
    }

    private static Mob cow(GameTestHelper helper, BlockPos at) {
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, at);
        // A miniboss's hit would kill most mobs outright.
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        cow.setHealth(200);
        cow.setNoGravity(true);
        cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        return cow;
    }

    private static void start(GameTestHelper helper, Mob boss, Mob cow, String move) {
        helper.runAtTickTime(2, () -> start(helper, boss, move, cow));
    }

    private static void start(GameTestHelper helper, Mob boss, String move, Mob cow) {
        boss.setTarget(cow);
        helper.assertTrue(Behaviors.startMove(boss, move), "starts " + move);
    }

    private static void again(GameTestHelper helper, Mob boss, String move) {
        Cooldowns.start(boss, "move." + move, 0);
        helper.assertTrue(Behaviors.startMove(boss, move), "starts " + move);
    }

    /** Starts a prison around the cow and says at which angle its gap will be. */
    private static double prison(GameTestHelper helper, Mob boss, Mob cow) {
        helper.runAtTickTime(
                2,
                () -> {
                    boss.getRandom().setSeed(SEED);
                    start(helper, boss, "bone_prison", cow);
                });
        return RandomSource.create(SEED).nextDouble() * Math.PI * 2;
    }

    /** Puts the cow at an angle and distance from where it first stood. */
    private static void onRing(GameTestHelper helper, Mob cow, double angle, double distance) {
        Vec3 center = Vec3.atBottomCenterOf(helper.absolutePos(AHEAD));
        cow.setPos(center.add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance));
        cow.setDeltaMovement(Vec3.ZERO);
    }

    private static void move(GameTestHelper helper, Mob mob, BlockPos to) {
        mob.setPos(Vec3.atBottomCenterOf(helper.absolutePos(to)));
        mob.setDeltaMovement(Vec3.ZERO);
    }

    /** Those inside this test's own space. */
    private static int arrows(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(Arrow.class, inside(helper)).size();
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
    }

    private static boolean warded(Mob boss) {
        return boss.getAttribute(Attributes.KNOCKBACK_RESISTANCE)
                .hasModifier(SlopMobAffixes.id("bone_ward"));
    }

    /** The bones lying about inside this test's own space. */
    private static int heap(GameTestHelper helper) {
        return helper.getLevel()
                .getEntitiesOfClass(Display.BlockDisplay.class, inside(helper))
                .size();
    }

    private static AABB inside(GameTestHelper helper) {
        return new AABB(
                Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)),
                Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(8, 8, 8))));
    }

    /** A wide open floor high above the tests, with room to run. */
    private static void platform(GameTestHelper helper, int height) {
        force(helper);
        // Now and not in the background: the server runs its test ticks without waiting.
        for (int x = -48; x <= 56; x += 8) {
            for (int z = -48; z <= 56; z += 8) {
                BlockPos at = helper.absolutePos(new BlockPos(x, 0, z));
                helper.getLevel().getChunk(at.getX() >> 4, at.getZ() >> 4);
            }
        }
        // Cleaning up after another test may let go of a chunk that this one still needs.
        helper.onEachTick(() -> force(helper));
        for (int x = -16; x <= 24; x++) {
            for (int z = -16; z <= 24; z++) {
                helper.setBlock(new BlockPos(x, height + 1, z), Blocks.STONE);
            }
        }
    }

    /** Takes the floor away again, or it would roof over the tests of a later batch. */
    private static void clear(GameTestHelper helper, int height) {
        for (int x = -16; x <= 24; x++) {
            for (int z = -16; z <= 24; z++) {
                helper.setBlock(new BlockPos(x, height + 1, z), Blocks.AIR);
            }
        }
    }

    private static void force(GameTestHelper helper) {
        for (int x = -16; x <= 24; x += 8) {
            for (int z = -16; z <= 24; z += 8) {
                BlockPos at = helper.absolutePos(new BlockPos(x, 0, z));
                helper.getLevel().setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
            }
        }
    }

    /** The server doesn't wait between test ticks, so a forced chunk may take many to load. */
    private static void whenTicking(GameTestHelper helper, int height, Runnable then) {
        boolean ready = true;
        for (int x = -16; x <= 24; x += 8) {
            for (int z = -16; z <= 24; z += 8) {
                BlockPos at = helper.absolutePos(new BlockPos(x, height, z));
                ready &= helper.getLevel().isPositionEntityTicking(at);
            }
        }
        if (ready && helper.getTick() > 2) {
            then.run();
        } else {
            helper.runAfterDelay(1, () -> whenTicking(helper, height, then));
        }
    }

    private static Mob high(GameTestHelper helper, Mob mob, BlockPos at, int height) {
        move(helper, mob, at.above(height));
        return mob;
    }

    /** A real server player in survival, as the helper's own are always in creative. */
    private static ServerPlayer survivor(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "bone-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = Vec3.atBottomCenterOf(helper.absolutePos(pos));
        player.teleportTo(spot.x, spot.y, spot.z);
        return player;
    }

    private static void remove(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    private static void done(GameTestHelper helper, Mob boss) {
        boss.discard();
        helper.succeed();
    }

    private static void done(GameTestHelper helper, Mob boss, Mob cow) {
        boss.discard();
        cow.discard();
        helper.succeed();
    }
}
