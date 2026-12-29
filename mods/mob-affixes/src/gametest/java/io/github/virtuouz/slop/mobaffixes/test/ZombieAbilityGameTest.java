package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Aggro;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The zombie's lesser abilities (#15). */
public final class ZombieAbilityGameTest implements FabricGameTest {
    // Not the default batch, where they would move other classes' tests about.
    private static final String BATCH = "zombie";
    // A move used at this tick strikes a wind-up later.
    private static final int START = 2;
    private static final int SLAM = START + 20;
    private static final int CHAIN = START + 30;
    // A grave is open for this long.
    private static final int GRAVE = 160;
    // A new player can't be hurt for this long.
    private static final int PLAYER_READY = 65;

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void leatherSwingHitsAtContact(GameTestHelper helper) {
        melee(helper, Tier.LEATHER, 8);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void goldSwingHitsAtContact(GameTestHelper helper) {
        melee(helper, Tier.GOLD, 10);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void ironSwingHitsAtContact(GameTestHelper helper) {
        melee(helper, Tier.IRON, 12);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void diamondSwingHitsAtContact(GameTestHelper helper) {
        melee(helper, Tier.DIAMOND, 11);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void netheriteSwingHitsAtContact(GameTestHelper helper) {
        melee(helper, Tier.NETHERITE, 11);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void netherStarSwingHitsAtContact(GameTestHelper helper) {
        melee(helper, Tier.NETHER_STAR, 11);
    }

    private static void melee(GameTestHelper helper, Tier tier, int contact) {
        boolean devourer = tier.isMiniboss();
        Scene scene =
                Scene.of(helper, tier, 1, null, devourer ? Keywords.DEVOURER : Keywords.VENOMOUS);
        Zombie zombie = scene.zombie;
        Mob cow = scene.cow;
        cow.setNoAi(true);
        if (devourer) {
            cow.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100));
        }
        zombie.setTarget(cow);
        ZombieAttackGoal goal = new ZombieAttackGoal(zombie, 1, true);
        for (int i = 0; i <= contact; i++) {
            int tick = i;
            helper.runAtTickTime(
                    START + tick,
                    () -> {
                        goal.tick();
                        if (tick == 0) {
                            helper.assertTrue(zombie.swinging, tier + " starts swinging");
                        }
                        if (tick < contact) {
                            scene.unhurt(tier + " before contact " + tick);
                            same(
                                    helper,
                                    devourer,
                                    cow.hasEffect(MobEffects.MOVEMENT_SPEED),
                                    "buff before hit");
                            helper.assertFalse(cow.hasEffect(MobEffects.POISON), "early poison");
                        } else {
                            helper.assertTrue(cow.getHealth() < scene.full, tier + " hit");
                            helper.assertFalse(
                                    cow.hasEffect(MobEffects.MOVEMENT_SPEED), "buff after hit");
                            same(
                                    helper,
                                    !devourer,
                                    cow.hasEffect(MobEffects.POISON),
                                    tier + " poison");
                            scene.finish();
                        }
                    });
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void ordinarySwingCanMiss(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 1, null, Keywords.VENOMOUS);
        scene.zombie.setTarget(scene.cow);
        ZombieAttackGoal goal = new ZombieAttackGoal(scene.zombie, 1, true);
        helper.runAtTickTime(START, goal::tick);
        helper.runAtTickTime(
                START + 12,
                () -> {
                    scene.cow.moveTo(scene.at(0, 5));
                    goal.tick();
                    scene.unhurt("out of reach at contact");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void graveSlamHits(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 2, "grave_slam");
        helper.runAtTickTime(SLAM - 2, () -> scene.unhurt("no damage before the strike"));
        helper.runAtTickTime(
                SLAM + 5,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "hit");
                    scene.finish();
                });
    }

    /** Its reach is 2.5 from the edge of its body to the edge of the target's. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void graveSlamReachIsFromTheEdge(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 2, "grave_slam");
        double edges = (scene.zombie.getBbWidth() + scene.cow.getBbWidth()) / 2;
        Mob beyond = scene.cow(2);
        helper.runAtTickTime(
                SLAM - 2,
                () -> {
                    scene.move(0, edges + 2.4);
                    Vec3 far = scene.at(0.4, edges + 2.7);
                    beyond.teleportTo(far.x, far.y, far.z);
                });
        helper.runAtTickTime(
                SLAM + 5,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "within reach");
                    near(helper, beyond.getMaxHealth(), beyond.getHealth(), "beyond reach");
                    beyond.discard();
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void graveSlamCanBeSteppedOutOf(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 2, "grave_slam");
        helper.runAtTickTime(SLAM - 8, () -> scene.move(0, 5));
        helper.runAtTickTime(
                SLAM + 5,
                () -> {
                    scene.unhurt("out of reach");
                    scene.finish();
                });
    }

    /** After it has stopped turning: beside it, outside the arc, is safe. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void graveSlamCanBeGotBeside(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 2, "grave_slam");
        // 70 degrees from where it faces, so outside 120 degrees but inside the boss's arc.
        helper.runAtTickTime(SLAM - 3, () -> scene.move(1.88, 0.68));
        helper.runAtTickTime(
                SLAM + 5,
                () -> {
                    scene.unhurt("beside it");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void dyingStopsGraveSlam(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 2, "grave_slam");
        helper.runAtTickTime(SLAM - 5, scene.zombie::kill);
        helper.runAtTickTime(
                SLAM + 20,
                () -> {
                    scene.unhurt("a dead zombie strikes nothing");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "zombie_slam_players")
    public void graveSlamReachesEveryPlayer(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 2, null, keyword("grave_slam"));
        scene.cow.discard();
        ServerPlayer first = player(helper, scene.at(-0.7, 2));
        ServerPlayer second = player(helper, scene.at(0.7, 2));
        helper.runAtTickTime(PLAYER_READY, () -> scene.use("grave_slam", first));
        helper.runAtTickTime(
                PLAYER_READY + 30,
                () -> {
                    helper.assertTrue(first.getHealth() < first.getMaxHealth(), "the first");
                    helper.assertTrue(second.getHealth() < second.getMaxHealth(), "the second");
                    remove(helper, first, second);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void rustPlateTakesThreeHitsFromBehind(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 2, null, keyword("rust_plate"));
        Zombie zombie = scene.zombie;
        Mob behind = scene.cow(-2);
        helper.runAtTickTime(
                START,
                () -> {
                    float full = damage(zombie, scene.cow, 10);
                    float less = damage(zombie, scene.cow, 6);
                    near(helper, less, damage(zombie, behind, 10), "the first from behind");
                    near(helper, full, damage(zombie, scene.cow, 10), "from the front");
                    near(helper, less, damage(zombie, behind, 10), "the second");
                    // The count is saved.
                    CompoundTag saved = zombie.saveWithoutId(new CompoundTag());
                    zombie.load(saved);
                    zombie.setYBodyRot(zombie.getYRot());
                    near(helper, less, damage(zombie, behind, 10), "the third");
                    near(helper, full, damage(zombie, behind, 10), "the plate is gone");
                });
        helper.runAtTickTime(
                START + 3,
                () -> {
                    helper.assertTrue(MobLooks.isMarked(zombie, "plate_lost"), "plate on model");
                    behind.discard();
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void shortChainDragsItsTargetIn(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 8, "short_chain");
        helper.runAtTickTime(CHAIN - 2, () -> scene.unhurt("no damage before the strike"));
        helper.runAtTickTime(
                CHAIN + 30,
                () -> {
                    near(helper, 4 * 1.4, scene.lost(), "damage, with the tier's bonus");
                    helper.assertTrue(
                            scene.cow.distanceTo(scene.zombie) < 3.5,
                            "left at " + scene.cow.distanceTo(scene.zombie));
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void shortChainCanBeSidestepped(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 8, "short_chain");
        helper.runAtTickTime(CHAIN - 6, () -> scene.move(3, 8));
        helper.runAtTickTime(
                CHAIN + 20,
                () -> {
                    scene.unhurt("beside the line");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "zombie_chain_wall")
    public void breakingSightEscapesShortChain(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 8, "short_chain");
        helper.runAtTickTime(START + 5, () -> scene.wall(5, Blocks.BEDROCK));
        helper.runAtTickTime(
                CHAIN + 20,
                () -> {
                    scene.unhurt("behind a wall");
                    scene.wall(5, Blocks.AIR);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void dyingStopsShortChain(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 8, "short_chain");
        helper.runAtTickTime(CHAIN - 5, scene.zombie::kill);
        helper.runAtTickTime(
                CHAIN + 20,
                () -> {
                    scene.unhurt("a dead zombie throws nothing");
                    scene.finish();
                });
    }

    /** It catches one player, and lets go of one who dies, leaves or changes dimension. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = "zombie_chain_players")
    public void shortChainLetsGoOfAPlayerWhoIsGone(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 8, null, keyword("short_chain"));
        scene.cow.discard();
        List<ServerPlayer> players = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            players.add(player(helper, scene.at(-3 + 3 * i, 14)));
        }
        ServerPlayer bystander = player(helper, scene.at(0, 9));
        Vec3 place = scene.at(0, 7);
        int apart = 60;
        for (int i = 0; i < players.size(); i++) {
            int round = i;
            ServerPlayer victim = players.get(i);
            int from = PLAYER_READY + apart * i;
            helper.runAtTickTime(
                    from,
                    () -> {
                        victim.teleportTo(place.x, place.y, place.z);
                        scene.zombie.setYRot(0);
                        scene.use("short_chain", victim);
                    });
            helper.runAtTickTime(
                    from + 33,
                    () -> {
                        helper.assertTrue(
                                victim.getHealth() < victim.getMaxHealth(),
                                "caught, round " + round);
                        near(helper, bystander.getMaxHealth(), bystander.getHealth(), "only one");
                        switch (round) {
                            case 0 -> victim.kill();
                            case 1 -> remove(helper, victim);
                            default -> {
                                ServerLevel nether =
                                        helper.getLevel().getServer().getLevel(Level.NETHER);
                                victim.teleportTo(nether, 0, 100, 0, 0, 0);
                            }
                        }
                    });
            helper.runAtTickTime(
                    from + 55,
                    () ->
                            helper.assertFalse(
                                    Behaviors.isAttacking(scene.zombie),
                                    "still at it, round " + round));
        }
        helper.runAtTickTime(
                PLAYER_READY + apart * 3,
                () -> {
                    remove(helper, players.get(0), players.get(2), bystander);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = BATCH)
    public void shallowGraveGetsUpOnceAndDropsOnce(GameTestHelper helper) {
        Scene scene = shallowGrave(helper);
        Zombie zombie = scene.zombie;
        ServerLevel level = helper.getLevel();
        helper.runAtTickTime(
                START,
                () -> {
                    zombie.hurt(level.damageSources().magic(), 1000);
                    helper.assertTrue(zombie.isAlive(), "died the first time");
                    same(helper, Pose.SLEEPING, zombie.getPose(), "pose");
                    helper.assertTrue(Behaviors.isImmobile(zombie), "not held");
                    helper.assertFalse(
                            zombie.hurt(level.damageSources().magic(), 1000), "hurt in its grave");
                });
        helper.runAtTickTime(
                START + GRAVE - 5,
                () -> {
                    same(helper, Pose.SLEEPING, zombie.getPose(), "up too early");
                    scene.drops(0, "while it lies there");
                });
        helper.runAtTickTime(
                START + GRAVE + 5,
                () -> {
                    same(helper, Pose.STANDING, zombie.getPose(), "not up");
                    near(helper, zombie.getMaxHealth() * 0.35, zombie.getHealth(), "health");
                    helper.assertFalse(zombie.isInvulnerable(), "still out of reach");
                    helper.assertFalse(Behaviors.isImmobile(zombie), "still held");
                    zombie.invulnerableTime = 0;
                    zombie.hurt(level.damageSources().magic(), 1000);
                    helper.assertTrue(zombie.isDeadOrDying(), "got up twice");
                    scene.drops(1, "at the real death");
                    scene.finish();
                });
    }

    /** The one who puts it down gets nothing until somebody seals it, who then gets it all. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 250, batch = "zombie_grave_seal")
    public void sealingItsGraveKillsItForTheSealer(GameTestHelper helper) {
        Scene scene = shallowGrave(helper);
        Zombie zombie = scene.zombie;
        ServerPlayer first = player(helper, scene.at(0, 6));
        ServerPlayer sealer = player(helper, scene.at(3, 6));
        Vec3 grave = scene.at(0, 0);
        Vec3 away = scene.at(0, 6);
        helper.runAtTickTime(
                START,
                () -> {
                    zombie.hurt(helper.getLevel().damageSources().playerAttack(first), 1000);
                    helper.assertTrue(zombie.isAlive(), "died the first time");
                    scene.drops(0, "when it falls");
                });
        // Half a second on it is not enough.
        helper.runAtTickTime(20, () -> sealer.teleportTo(grave.x, grave.y, grave.z));
        helper.runAtTickTime(30, () -> sealer.teleportTo(away.x, away.y, away.z));
        helper.runAtTickTime(40, () -> helper.assertTrue(zombie.isAlive(), "sealed too fast"));
        helper.runAtTickTime(50, () -> sealer.teleportTo(grave.x, grave.y, grave.z));
        helper.runAtTickTime(
                68, () -> helper.assertTrue(zombie.isAlive(), "sealed before a second was up"));
        helper.runAtTickTime(
                75,
                () -> {
                    helper.assertTrue(zombie.isDeadOrDying(), "not sealed");
                    same(helper, sealer, zombie.getKillCredit(), "the kill");
                    scene.drops(1, "when it is sealed");
                });
        helper.runAtTickTime(
                GRAVE + 20,
                () -> {
                    helper.assertFalse(zombie.isAlive(), "got up after all");
                    scene.drops(1, "later");
                    remove(helper, first, sealer);
                    scene.finish();
                });
    }

    /** Where it fell is the middle of its body, which is where the ring is. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 250, batch = BATCH)
    public void itLiesWithItsMiddleOnItsGrave(GameTestHelper helper) {
        liesAcross(helper, 0, -1, 0);
    }

    /** Facing west, its head lies to the south. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 250, batch = BATCH)
    public void itLiesWithItsMiddleOnItsGraveFacingWest(GameTestHelper helper) {
        liesAcross(helper, 90, 0, 1);
    }

    /**
     * @param x where its head then lies from its feet, as the client draws it
     * @param z likewise
     */
    private static void liesAcross(GameTestHelper helper, float yaw, int x, int z) {
        Scene scene = shallowGrave(helper);
        Zombie zombie = scene.zombie;
        Vec3 grave = scene.at(0, 0);
        double half = zombie.getBbHeight() / 2;
        helper.runAtTickTime(
                START,
                () -> {
                    zombie.setYBodyRot(yaw);
                    zombie.hurt(helper.getLevel().damageSources().magic(), 1000);
                });
        helper.runAtTickTime(
                START + 20,
                () -> {
                    near(helper, grave.x, zombie.getX() + x * half, "the middle, east");
                    near(helper, grave.z, zombie.getZ() + z * half, "the middle, south");
                });
        helper.runAtTickTime(
                START + GRAVE + 5,
                () -> {
                    near(helper, grave.x, zombie.getX(), "rises from its grave");
                    near(helper, grave.z, zombie.getZ(), "rises from its grave");
                    scene.finish();
                });
    }

    /** A storm that falls due while it lies there waits, and nobody comes to its help. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 450, batch = "zombie_grave_storm")
    public void nothingElseOfItActsInItsGrave(GameTestHelper helper) {
        Scene scene =
                Scene.of(
                        helper,
                        Tier.DIAMOND,
                        6,
                        null,
                        keyword("shallow_grave"),
                        Keywords.STORM,
                        Keywords.HORDE);
        Zombie zombie = scene.zombie;
        // The first storm is due after 12 seconds, so while it is down.
        int fall = 200;
        helper.runAtTickTime(START, () -> zombie.setTarget(scene.cow));
        helper.runAtTickTime(
                fall,
                () -> {
                    scene.unhurt("too early for a storm");
                    zombie.hurt(helper.getLevel().damageSources().magic(), 1000);
                    AABB around = zombie.getBoundingBox().inflate(6);
                    same(
                            helper,
                            1,
                            helper.getLevel().getEntitiesOfClass(Zombie.class, around).size(),
                            "zombies, after the blow that felled it");
                });
        helper.runAtTickTime(fall + GRAVE - 5, () -> scene.unhurt("a storm from its grave"));
        helper.runAtTickTime(
                fall + GRAVE + 45,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "the storm comes once it is up");
                    scene.finish();
                });
    }

    /** Its model lies in the grave, and its getting up ends at the tick it stands. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 250, batch = "zombie_grave_model")
    public void itsModelLiesAndGetsUp(GameTestHelper helper) {
        Scene scene = shallowGrave(helper);
        Zombie zombie = scene.zombie;
        helper.runAtTickTime(
                START, () -> zombie.hurt(helper.getLevel().damageSources().magic(), 1000));
        helper.runAtTickTime(
                START + GRAVE - 60,
                () -> {
                    same(helper, "buried", BossPoses.pose(zombie, null).loop(), "lying");
                    same(helper, "", BossPoses.pose(zombie, null).move(), "not yet rising");
                });
        helper.runAtTickTime(
                START + GRAVE - 20,
                () -> {
                    BossPoses.Pose pose = BossPoses.pose(zombie, null);
                    same(helper, "rise", pose.move(), "getting up");
                    helper.assertTrue(
                            Math.abs(pose.strikeIn() - 20) <= 1, "up in " + pose.strikeIn());
                    // One who sees it only now can tell how far along it is.
                    same(helper, 44, pose.windUp(), "of");
                });
        helper.runAtTickTime(
                START + GRAVE + 5,
                () -> {
                    BossPoses.Pose pose = BossPoses.pose(zombie, null);
                    same(helper, "", pose.loop(), "no longer lying");
                    same(helper, "", pose.move(), "up");
                    scene.finish();
                });
    }

    /**
     * It gets up going for who hurt it most, though that was longer ago than it remembers damage:
     * the time in the grave doesn't count.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 350, batch = "zombie_grave_aggro")
    public void itRisesForWhoHurtItMost(GameTestHelper helper) {
        Scene scene = shallowGrave(helper);
        Zombie zombie = scene.zombie;
        ServerPlayer hitter = player(helper, scene.at(0, 8));
        ServerPlayer near = player(helper, scene.at(0, 3));
        int fall = 100;
        helper.runAtTickTime(
                START,
                () -> zombie.hurt(helper.getLevel().damageSources().playerAttack(hitter), 5));
        helper.runAtTickTime(
                fall,
                () -> {
                    zombie.invulnerableTime = 0;
                    zombie.hurt(helper.getLevel().damageSources().magic(), 1000);
                });
        helper.runAtTickTime(
                fall + GRAVE + 5,
                () -> {
                    same(helper, hitter, zombie.getTarget(), "target");
                    helper.assertTrue(
                            Aggro.fight(zombie).getFirst().damage() > 0, "forgot the damage");
                    remove(helper, hitter, near);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 250, batch = "zombie_grave_nearest")
    public void itRisesForTheNearestIfNobodyHurtIt(GameTestHelper helper) {
        Scene scene = shallowGrave(helper);
        Zombie zombie = scene.zombie;
        ServerPlayer far = player(helper, scene.at(0, 8));
        ServerPlayer near = player(helper, scene.at(0, 3));
        helper.runAtTickTime(
                START, () -> zombie.hurt(helper.getLevel().damageSources().magic(), 1000));
        helper.runAtTickTime(
                START + GRAVE + 5,
                () -> {
                    same(helper, near, zombie.getTarget(), "target");
                    remove(helper, far, near);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = BATCH)
    public void shallowGraveLastsThroughSavingAndLoading(GameTestHelper helper) {
        Scene scene = shallowGrave(helper);
        ServerLevel level = helper.getLevel();
        Zombie[] zombie = {scene.zombie};
        helper.runAtTickTime(START, () -> zombie[0].hurt(level.damageSources().magic(), 1000));
        helper.runAtTickTime(
                60,
                () -> {
                    CompoundTag saved = zombie[0].saveWithoutId(new CompoundTag());
                    zombie[0].discard();
                    Zombie loaded = EntityType.ZOMBIE.create(level);
                    loaded.load(saved);
                    level.addFreshEntity(loaded);
                    zombie[0] = loaded;
                });
        helper.runAtTickTime(
                START + GRAVE - 5,
                () -> {
                    same(helper, Pose.SLEEPING, zombie[0].getPose(), "no longer lying");
                    helper.assertTrue(Behaviors.isImmobile(zombie[0]), "no longer held");
                });
        helper.runAtTickTime(
                START + GRAVE + 8,
                () -> {
                    same(helper, Pose.STANDING, zombie[0].getPose(), "not up");
                    zombie[0].invulnerableTime = 0;
                    zombie[0].hurt(level.damageSources().magic(), 1000);
                    helper.assertTrue(zombie[0].isDeadOrDying(), "got up twice after loading");
                    scene.drops(1, "once");
                    zombie[0].discard();
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 250, batch = BATCH)
    public void aBabyZombieHasItsGraveToo(GameTestHelper helper) {
        Scene scene = shallowGrave(helper);
        Zombie zombie = scene.zombie;
        zombie.setBaby(true);
        helper.runAtTickTime(
                START, () -> zombie.hurt(helper.getLevel().damageSources().magic(), 1000));
        helper.runAtTickTime(
                START + GRAVE + 5,
                () -> {
                    helper.assertTrue(zombie.isAlive() && zombie.isBaby(), "up, still a child");
                    same(helper, Pose.STANDING, zombie.getPose(), "pose");
                    scene.finish();
                });
    }

    /** It doesn't turn while it lies there, and as a drowned it is like any other. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = BATCH)
    public void aDrowningZombieTurnsOnlyAfterItIsUp(GameTestHelper helper) {
        Scene scene = shallowGrave(helper);
        Zombie zombie = scene.zombie;
        ServerLevel level = helper.getLevel();
        CompoundTag tag = zombie.saveWithoutId(new CompoundTag());
        tag.putInt("DrownedConversionTime", 40);
        zombie.load(tag);
        zombie.setNoAi(false);
        zombie.removeAllGoals(goal -> true);
        helper.runAtTickTime(START, () -> zombie.hurt(level.damageSources().magic(), 1000));
        helper.runAtTickTime(
                100, () -> helper.assertTrue(!zombie.isRemoved(), "turned in its grave"));
        helper.runAtTickTime(
                START + GRAVE + 60,
                () -> {
                    helper.assertTrue(zombie.isRemoved(), "never turned");
                    AABB around = new AABB(scene.at(0, 0), scene.at(0, 0)).inflate(2);
                    List<Drowned> turned = level.getEntitiesOfClass(Drowned.class, around);
                    same(helper, 1, turned.size(), "drowned");
                    Drowned drowned = turned.getFirst();
                    helper.assertFalse(drowned.isInvulnerable(), "out of reach");
                    helper.assertFalse(drowned.isNoAi(), "without AI");
                    drowned.invulnerableTime = 0;
                    drowned.hurt(level.damageSources().magic(), 1000);
                    helper.assertTrue(drowned.isDeadOrDying(), "it has no grave");
                    drowned.discard();
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void killAndTheVoidKillForGood(GameTestHelper helper) {
        Scene scene = shallowGrave(helper);
        ServerLevel level = helper.getLevel();
        Zombie lying = shallowGraveZombie(helper, scene.at(2, 4));
        Zombie voided = shallowGraveZombie(helper, scene.at(-2, 4));
        helper.runAtTickTime(
                START,
                () -> {
                    scene.zombie.kill();
                    helper.assertTrue(scene.zombie.isDeadOrDying(), "/kill");
                    voided.hurt(level.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
                    helper.assertTrue(voided.isDeadOrDying(), "the void");
                    lying.hurt(level.damageSources().magic(), 1000);
                    helper.assertTrue(lying.isAlive(), "the first death");
                });
        helper.runAtTickTime(
                START + 20,
                () -> {
                    lying.kill();
                    helper.assertTrue(lying.isDeadOrDying(), "/kill in its grave");
                    lying.discard();
                    voided.discard();
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void fallingIntoItsGraveStopsItsAbility(GameTestHelper helper) {
        Scene scene =
                Scene.of(
                        helper,
                        Tier.DIAMOND,
                        8,
                        "short_chain",
                        keyword("short_chain"),
                        keyword("shallow_grave"));
        helper.runAtTickTime(
                CHAIN - 5,
                () -> scene.zombie.hurt(helper.getLevel().damageSources().magic(), 1000));
        helper.runAtTickTime(
                CHAIN + 20,
                () -> {
                    scene.unhurt("thrown from its grave");
                    helper.assertFalse(Behaviors.isAttacking(scene.zombie), "still at it");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void vanillaZombiesDieTheFirstTime(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.NONE, 2, null);
        helper.runAtTickTime(
                START,
                () -> {
                    scene.zombie.hurt(helper.getLevel().damageSources().magic(), 1000);
                    helper.assertTrue(scene.zombie.isDeadOrDying(), "still alive");
                    scene.finish();
                });
    }

    private static Keyword keyword(String id) {
        return Keywords.get(id).orElseThrow();
    }

    /** A zombie that is sure to drop its stick, once for each real death. */
    private static Scene shallowGrave(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 6, null, keyword("shallow_grave"));
        scene.cow.discard();
        arm(scene.zombie);
        return scene;
    }

    private static Zombie shallowGraveZombie(GameTestHelper helper, Vec3 at) {
        Zombie zombie = spawn(helper, EntityType.ZOMBIE, Tier.DIAMOND, keyword("shallow_grave"));
        zombie.moveTo(at.x, at.y, at.z, 0, 0);
        return zombie;
    }

    private static void arm(Zombie zombie) {
        zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
        zombie.setDropChance(EquipmentSlot.MAINHAND, 2);
    }

    /** What would hurt it for this much, coming from where the other stands. */
    private static float damage(Zombie zombie, Mob from, float amount) {
        zombie.invulnerableTime = 0;
        zombie.setHealth(zombie.getMaxHealth());
        zombie.hurt(zombie.damageSources().mobAttack(from), amount);
        return zombie.getMaxHealth() - zombie.getHealth();
    }

    static void remove(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    static ServerPlayer player(GameTestHelper helper, Vec3 at) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "zombie-test"),
                        false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(),
                        level,
                        cookie.gameProfile(),
                        cookie.clientInformation()) {
                    @Override
                    public boolean isSpectator() {
                        return false;
                    }

                    @Override
                    public boolean isCreative() {
                        return false;
                    }
                };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level, at.x, at.y, at.z, 0, 0);
        // A new player can't be hurt for its first 60 ticks. They only pass once the chunks
        // around it have loaded, which can take longer than the test waits, so they pass now.
        for (int i = 0; i < 60; i++) {
            player.tick();
        }
        return player;
    }

    /**
     * A zombie on a strip of bedrock, facing a sturdy cow. It has no goals of its own, and no AI
     * unless a test gives it back.
     */
    private record Scene(
            GameTestHelper helper, Zombie zombie, Mob cow, BlockPos start, float full) {
        // Above the walls the game puts around a test.
        private static final int HEIGHT = 20;

        /**
         * @param ahead how far in front of the zombie the cow stands
         * @param move an ability to use at {@link #START}, at the cow, or null
         */
        static Scene of(
                GameTestHelper helper, Tier tier, int ahead, String move, Keyword... keywords) {
            floor(helper, true);
            if (move != null && keywords.length == 0) {
                keywords = new Keyword[] {keyword(move)};
            }
            Zombie zombie = spawn(helper, EntityType.ZOMBIE, tier, keywords);
            zombie.setBaby(false);
            // The sun doesn't matter here.
            zombie.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, -1));
            BlockPos start = new BlockPos(4, HEIGHT + 1, 2);
            zombie.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(start)));
            zombie.setOnGround(true);
            zombie.removeAllGoals(goal -> true);
            Mob cow = cow(helper, start.south(ahead));
            Scene scene = new Scene(helper, zombie, cow, start, cow.getHealth());
            if (move != null) {
                helper.runAtTickTime(START, () -> scene.use(move, cow));
            }
            return scene;
        }

        void use(String move, net.minecraft.world.entity.LivingEntity target) {
            zombie.setTarget(null);
            zombie.setTarget(target);
            helper.assertTrue(Behaviors.startMove(zombie, move), "starts " + move);
        }

        private static Mob cow(GameTestHelper helper, BlockPos pos) {
            Mob cow = spawn(helper, EntityType.COW, Tier.NONE);
            cow.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(pos)));
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
            cow.setHealth(400);
            // It can be dragged.
            cow.removeAllGoals(goal -> true);
            cow.setNoAi(false);
            return cow;
        }

        Mob cow(int ahead) {
            return cow(helper, start.south(ahead));
        }

        Vec3 at(double side, double ahead) {
            return Vec3.atBottomCenterOf(helper.absolutePos(start)).add(side, 0, ahead);
        }

        /** Puts the cow this far to the side of the zombie's start and in front of it. */
        void move(double side, double ahead) {
            Vec3 to = at(side, ahead);
            cow.teleportTo(to.x, to.y, to.z);
        }

        void wall(int ahead, net.minecraft.world.level.block.Block block) {
            for (int x = -4; x <= 4; x++) {
                for (int y = 0; y < 3; y++) {
                    helper.setBlock(start.offset(x, y, ahead), block);
                }
            }
        }

        float lost() {
            return full - cow.getHealth();
        }

        void unhurt(String what) {
            near(helper, full, cow.getHealth(), what);
        }

        /** The sticks it has dropped, and whether its experience came with them. */
        void drops(int times, String when) {
            AABB around = new AABB(at(0, 0), at(0, 0)).inflate(4);
            int sticks =
                    helper
                            .getLevel()
                            .getEntitiesOfClass(
                                    ItemEntity.class,
                                    around,
                                    item -> item.getItem().is(Items.STICK))
                            .stream()
                            .mapToInt(item -> item.getItem().getCount())
                            .sum();
            same(helper, times, sticks, "sticks " + when);
            boolean player = zombie.getKillCredit() instanceof ServerPlayer;
            boolean xp =
                    !helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, around).isEmpty();
            // Experience only comes for a player's kill.
            if (player || times == 0) {
                same(helper, times > 0, xp, "experience " + when);
            }
        }

        void finish() {
            zombie.discard();
            cow.discard();
            AABB around = new AABB(at(0, 0), at(0, 0)).inflate(20);
            helper.getLevel()
                    .getEntitiesOfClass(ItemEntity.class, around)
                    .forEach(ItemEntity::discard);
            helper.getLevel()
                    .getEntitiesOfClass(ExperienceOrb.class, around)
                    .forEach(ExperienceOrb::discard);
            floor(helper, false);
            helper.succeed();
        }

        private static void floor(GameTestHelper helper, boolean there) {
            for (int x = 0; x < 9; x++) {
                // No further than the next test's place, or one would clear the other's floor.
                for (int z = 0; z < 12; z++) {
                    BlockPos pos = new BlockPos(x, HEIGHT, z);
                    ChunkPos chunk = new ChunkPos(helper.absolutePos(pos));
                    helper.getLevel().setChunkForced(chunk.x, chunk.z, true);
                    // Barriers, which shade nothing: other tests below need the sun.
                    helper.setBlock(pos, there ? Blocks.BARRIER : Blocks.AIR);
                }
            }
        }
    }
}
