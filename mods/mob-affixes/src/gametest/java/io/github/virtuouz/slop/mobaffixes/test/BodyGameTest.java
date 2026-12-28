package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import io.github.virtuouz.slop.mobaffixes.body.Body;
import io.github.virtuouz.slop.mobaffixes.body.Hover;
import io.github.virtuouz.slop.mobaffixes.body.Slot;
import io.github.virtuouz.slop.mobaffixes.body.Stilts;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.Sizes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Bodies of parts: every hit on a part reaches the mob once, and no part stays behind. */
public final class BodyGameTest implements FabricGameTest {
    // Arenas of this class start here, clear of the other classes'.
    private static final int ARENAS = 300;

    private static final Arena.Boss EVOKER = Arena.Boss.ALL.get(6);

    /**
     * A Nether Star boss with the size and body its title gets once its model is in the game. The
     * numbers are those next to {@code Bodies.MODELLED}.
     */
    private static Mob bodied(Arena arena, Arena.Boss kind, double x, double z) {
        Mob mob = arena.boss(kind, Tier.NETHER_STAR, x, z);
        shape(mob, kind);
        return mob;
    }

    private static void shape(Mob mob, Arena.Boss kind) {
        if (kind.title() == Keywords.GRAVELORD) {
            Sizes.pin(mob, 3.4, 3, 5);
        } else if (kind.title() == Keywords.BONE_SOVEREIGN) {
            Sizes.pin(mob, 3.4, 3, 4);
        } else if (kind.title() == Keywords.VOID_HERALD) {
            Sizes.pin(mob, 3.1, 1.6, 9);
        }
        Bodies.allow(mob);
    }

    /**
     * Until its model is in the game, a boss is as large as before and has no body. The spider's is
     * in, so it has its stilts and its new size.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "bodies_off")
    public void nothingChangesBeforeTheModels(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 9, 40);
        // Spider: width and height, 0 where not checked. The zombie's, skeleton's, enderman's and
        // evoker's models are in, so they have their new sizes.
        int[] kinds = {3};
        double[][] boxes = {{6, 4.2}};
        Mob[] bosses = new Mob[kinds.length];
        for (int i = 0; i < kinds.length; i++) {
            bosses[i] = arena.boss(Arena.Boss.ALL.get(kinds[i]), Tier.NETHER_STAR, -32 + 16 * i, 0);
        }
        helper.runAtTickTime(
                20,
                () -> {
                    for (int i = 0; i < bosses.length; i++) {
                        Mob boss = bosses[i];
                        String name = boss.getType().toShortString();
                        if (kinds[i] == 3) {
                            helper.assertTrue(
                                    Bodies.of(boss) instanceof Stilts, name + " has no stilts");
                        } else {
                            helper.assertTrue(Bodies.of(boss) == null, name + " has a body");
                        }
                        if (boxes[i][0] > 0) {
                            near(helper, boxes[i][0], boss.getBbWidth(), name + " width");
                        }
                        if (boxes[i][1] > 0) {
                            near(helper, boxes[i][1], boss.getBbHeight(), name + " height");
                        }
                        near(helper, arena.spot(0, 0).y, boss.getY(), name + " on the floor");
                    }
                    arena.close(bosses);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "bodies_on")
    public void theSleepingGodFloatsSinceItsModelIsIn(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 9, 40);
        Mob boss = arena.boss(Arena.Boss.ALL.get(6), Tier.NETHER_STAR, 0, 0);
        helper.runAtTickTime(
                40,
                () -> {
                    helper.assertTrue(Bodies.of(boss) instanceof Hover, "it has no body");
                    double high = boss.getY() - arena.spot(0, 0).y;
                    helper.assertTrue(Math.abs(high - 1.25) < 0.1, "it floats " + high);
                    near(helper, 2.9, boss.getBbWidth(), "width");
                    arena.close(boss);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "bodies_on")
    public void anEvokerBossCannotBeHurtWhileItArrives(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 10, 40);
        Mob boss = arena.boss(Arena.Boss.ALL.get(6), Tier.NETHER_STAR, 0, 0);
        Behaviors.arrive(boss);
        helper.runAtTickTime(
                20,
                () -> {
                    float before = boss.getHealth();
                    boss.hurt(helper.getLevel().damageSources().generic(), 10);
                    near(helper, before, boss.getHealth(), "hurt while arriving");
                });
        helper.runAtTickTime(
                80,
                () -> {
                    heal(boss);
                    boss.hurt(helper.getLevel().damageSources().generic(), 10);
                    helper.assertTrue(boss.getHealth() < boss.getMaxHealth(), "still protected");
                    arena.close(boss);
                    helper.succeed();
                });
    }

    /**
     * A step up and down, a wall with its only gap far to one side, then a chasm and water. The
     * boss has no goals: it goes where its navigation is sent.
     */
    private static Mob course(Arena arena, Arena.Boss kind, Mob[] cow) {
        arena.fill(-20, 1, -14, 20, 1, -11, Blocks.STONE);
        arena.fill(-20, 1, -4, 20, 11, -4, Blocks.STONE);
        arena.fill(7, 1, -4, 16, 11, -4, Blocks.AIR);
        arena.fill(-20, -1, 14, 20, -1, 18, Blocks.BEDROCK);
        arena.fill(-20, 0, 14, 20, 0, 18, Blocks.WATER);
        cow[0] = arena.victim(0, 25);
        Mob boss = bodied(arena, kind, 0, -22);
        TestMobs.onlyMoves(boss, kind.title());
        return boss;
    }

    /** Sends it to the cow, and remembers when it got there. */
    private static boolean[] sendTo(GameTestHelper helper, Mob boss, Mob cow, double close) {
        boolean[] there = {false};
        helper.onEachTick(() -> {
            if (there[0] || helper.getTick() < 20 || !boss.isAlive()) {
                return;
            }
            if (helper.getTick() % 20 == 0) {
                boss.getNavigation().moveTo(cow, 1.0);
            }
            if (boss.position().subtract(cow.position()).horizontalDistance() < close) {
                there[0] = true;
                boss.getNavigation().stop();
            }
        });
        return there;
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700, batch = "bodies_hover")
    public void theSleepingGodFloatsToItsTarget(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 1, 30);
        Mob[] cow = new Mob[1];
        // A chasm as well, which no walking mob crosses.
        arena.fill(-20, 0, 2, 20, 0, 7, Blocks.AIR);
        Mob boss = course(arena, EVOKER, cow);
        boolean[] there = sendTo(helper, boss, cow[0], 4);
        double floor = arena.spot(0, 0).y;
        double[] highest = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() > 40 && boss.getZ() < arena.spot(0, -16).z) {
                highest[0] = Math.max(highest[0], boss.getY() - floor);
            }
        });
        helper.runAtTickTime(
                40,
                () -> {
                    double up = boss.getY() - floor;
                    helper.assertTrue(up > 1 && up < 1.5, "floats " + up);
                });
        helper.runAtTickTime(
                600,
                () -> {
                    Vec3 at = boss.position().subtract(arena.spot(0, 0));
                    helper.assertTrue(there[0], "stopped at " + at);
                    helper.assertTrue(highest[0] < 1.6, "never far out of reach: " + highest[0]);
                    helper.assertTrue(Math.abs(at.y - 1.25) < 0.3, "floats at the end " + at);
                    Mob hit = boss;
                    heal(hit);
                    hit.hurt(helper.getLevel().damageSources().generic(), 10);
                    helper.assertTrue(hit.getHealth() < hit.getMaxHealth(), "hurt");
                    helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "weak state");
                });
        helper.runAtTickTime(
                640,
                () -> {
                    double up = boss.getY() - floor;
                    helper.assertTrue(up < 0.2, "sinks in its weak state " + up);
                    arena.close(boss, cow[0]);
                    helper.succeed();
                });
    }

    private static final Arena.Boss ENDERMAN = Arena.Boss.ALL.get(4);

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700, batch = "bodies_tall")
    public void theStarEaterFitsWhereAWideBossCannot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Arena arena = Arena.at(level, ARENAS + 2, 30);
        // A step up and down, and a doorway two wide and ten high, far to one side.
        arena.fill(-20, 1, -14, 20, 1, -11, Blocks.STONE);
        arena.fill(-20, 1, -4, 20, 10, -4, Blocks.STONE);
        arena.fill(8, 1, -4, 9, 10, -4, Blocks.AIR);
        // A trench.
        arena.fill(-20, 0, 6, 20, 0, 6, Blocks.AIR);
        Mob cow = arena.victim(0, 16);
        Mob boss = bodied(arena, ENDERMAN, 0, -20);
        TestMobs.onlyMoves(boss, ENDERMAN.title());
        near(helper, 9, boss.getBbHeight(), "height");
        near(helper, 1.6, boss.getBbWidth(), "width");
        boolean[] there = sendTo(helper, boss, cow, 3);
        helper.runAtTickTime(
                600,
                () -> {
                    helper.assertTrue(
                            there[0], "stopped at " + boss.position().subtract(arena.spot(0, 0)));
                    heal(boss);
                    boss.hurt(level.damageSources().generic(), 10);
                    helper.assertTrue(boss.getHealth() < boss.getMaxHealth(), "hurt");
                    // A ceiling too low for it, then one with just room enough.
                    arena.fill(-18, 9, 20, -12, 9, 26, Blocks.STONE);
                    arena.fill(12, 10, 20, 18, 10, 26, Blocks.STONE);
                    Vec3 low = arena.spot(-15, 23);
                    Vec3 high = arena.spot(15, 23);
                    helper.assertFalse(
                            boss.randomTeleport(low.x, low.y, low.z, false), "under 8 blocks");
                    helper.assertTrue(
                            boss.randomTeleport(high.x, high.y, high.z, false), "under 9 blocks");
                    near(helper, high.y, boss.getY(), "on the floor");
                    arena.close(boss, cow);
                    helper.succeed();
                });
    }

    private static final Arena.Boss SPIDER = Arena.Boss.ALL.get(3);

    /**
     * A step up and down, a wall with its only opening far to one side and wide enough for the
     * body, and a trench.
     */
    private static Mob[] walkCourse(Arena arena, Arena.Boss kind) {
        arena.fill(-20, 1, -14, 20, 1, -11, Blocks.STONE);
        arena.fill(-20, 1, -4, 20, 11, -4, Blocks.STONE);
        arena.fill(6, 1, -4, 16, 11, -4, Blocks.AIR);
        arena.fill(-20, 0, 6, 20, 0, 6, Blocks.AIR);
        Mob cow = arena.victim(0, 16);
        Mob boss = bodied(arena, kind, 0, -22);
        TestMobs.onlyMoves(boss, kind.title());
        return new Mob[] {boss, cow};
    }

    /** A blow from a player on each part costs the boss the same as one on its own box. */
    private static void everyPartCanBeHit(GameTestHelper helper, Arena arena, Mob boss) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(level, arena.spot(0, -25));
        try {
            player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1000);
            // Every blow from the same side, whichever part it lands on.
            float blow = lost(boss, () -> player.attack(boss));
            helper.assertTrue(blow > 0, "a blow hurts it at all");
            for (Interaction part : Bodies.parts(boss)) {
                helper.assertTrue(part.isPickable(), "players can aim at it");
                near(helper, blow, lost(boss, () -> player.attack(part)), "a blow on a part");
            }
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800, batch = "bodies_stilts")
    public void theThousandfoldMawStandsOnStilts(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 3, 30);
        Mob[] mobs = walkCourse(arena, SPIDER);
        Mob boss = mobs[0];
        boolean[] there = sendTo(helper, boss, mobs[1], 6);
        // From a player's eyes, a sword reaches 4.62 blocks up from their feet.
        helper.runAtTickTime(
                600,
                () -> {
                    helper.assertTrue(
                            there[0], "stopped at " + boss.position().subtract(arena.spot(0, 0)));
                    List<Interaction> parts = Bodies.parts(boss);
                    same(helper, 9, parts.size(), "a body and eight legs");
                    helper.assertTrue(
                            parts.getFirst().getY() - boss.getY() > 4.65, "the body is high");
                    for (Interaction leg : parts.subList(1, parts.size())) {
                        near(helper, boss.getY(), leg.getY(), "a leg is on the ground");
                    }
                    everyPartCanBeHit(helper, arena, boss);
                    boss.setTarget(mobs[1]);
                    helper.assertTrue(Behaviors.startMove(boss, "slash"), "strikes");
                });
        helper.runAtTickTime(
                610,
                () -> {
                    Interaction body = Bodies.parts(boss).getFirst();
                    near(helper, 1, body.getY() - boss.getY(), "lowered to strike");
                    boss.setTarget(null);
                });
        helper.runAtTickTime(
                // Before it strikes again.
                667,
                () -> {
                    Interaction body = Bodies.parts(boss).getFirst();
                    near(helper, 5, body.getY() - boss.getY(), "up again");
                    helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "weak state");
                });
        helper.runAtTickTime(
                687,
                () -> {
                    Interaction body = Bodies.parts(boss).getFirst();
                    near(helper, 1, body.getY() - boss.getY(), "down in her weak state");
                    arena.close(mobs);
                    helper.succeed();
                });
    }

    private static final Arena.Boss ZOMBIE = Arena.Boss.ALL.get(1);

    /** No part is in a block: they went the way the head took, through the opening. */
    private static void partsAreClear(GameTestHelper helper, Mob boss) {
        for (Interaction part : Bodies.parts(boss)) {
            helper.assertTrue(
                    helper.getLevel().noBlockCollision(part, part.getBoundingBox().deflate(0.05)),
                    "a part in a block at " + part.position().subtract(boss.position()));
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800, batch = "bodies_trail")
    public void theGraveOfNationsTrailsItsBodyBehind(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 4, 30);
        Mob[] mobs = walkCourse(arena, ZOMBIE);
        Mob boss = mobs[0];
        boolean[] there = sendTo(helper, boss, mobs[1], 4);
        helper.runAtTickTime(
                600,
                () -> {
                    helper.assertTrue(
                            there[0], "stopped at " + boss.position().subtract(arena.spot(0, 0)));
                    List<Interaction> parts = Bodies.parts(boss);
                    same(helper, 5, parts.size(), "parts");
                    double tail = parts.getLast().position().distanceTo(boss.position());
                    helper.assertTrue(tail > 7 && tail < 10, "tail " + tail + " behind");
                    partsAreClear(helper, boss);
                    everyPartCanBeHit(helper, arena, boss);
                    arena.close(mobs);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600, batch = "bodies_ledge")
    public void theRearFollowsDownALedge(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 5, 30);
        arena.fill(-8, 1, -28, 8, 3, -6, Blocks.STONE);
        Mob cow = arena.victim(0, 20);
        Mob boss = bodied(arena, ZOMBIE, 0, -12);
        boss.moveTo(arena.spot(0, -12).add(0, 3, 0));
        TestMobs.onlyMoves(boss, ZOMBIE.title());
        double floor = arena.spot(0, 0).y;
        boolean[] draped = {false};
        sendTo(helper, boss, cow, 4);
        helper.onEachTick(() -> {
            List<Interaction> parts = Bodies.parts(boss);
            // The head below while the tail is still up.
            draped[0] |=
                    !parts.isEmpty()
                            && boss.getY() < floor + 0.1
                            && parts.getLast().getY() > floor + 2.9;
        });
        helper.runAtTickTime(
                500,
                () -> {
                    helper.assertTrue(draped[0], "the tail came down after the head");
                    for (Interaction part : Bodies.parts(boss)) {
                        near(helper, floor, part.getY(), "all of it arrived");
                    }
                    arena.close(boss, cow);
                    helper.succeed();
                });
    }

    /** Dying, unloading and saving leave no part, and a loaded boss has its body again. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = "bodies_life")
    public void noPartIsLeftBehind(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Arena arena = Arena.at(level, ARENAS + 6, 30);
        Mob dies = bodied(arena, ZOMBIE, -20, 0);
        Mob unloads = bodied(arena, SPIDER, 0, 0);
        Mob leaves = bodied(arena, EVOKER, 20, 0);
        List<Interaction> old = new ArrayList<>();
        CompoundTag saved = new CompoundTag();
        CompoundTag savedSpider = new CompoundTag();
        Mob[] loaded = new Mob[1];
        helper.runAtTickTime(
                20,
                () -> {
                    old.addAll(Bodies.parts(dies));
                    old.addAll(Bodies.parts(unloads));
                    same(helper, 14, old.size(), "parts");
                    leaves.saveAsPassenger(saved);
                    unloads.saveAsPassenger(savedSpider);
                    helper.assertFalse(
                            saved.toString().contains("slop_mob_affixes:hover"),
                            "nothing of the floating is saved");
                    same(helper, 0, savedSpider.getList("Passengers", 10).size(), "passengers");
                    old.forEach(part -> helper.assertFalse(part.shouldBeSaved(), "saved part"));
                    dies.kill();
                    unloads.discard();
                    leaves.changeDimension(
                            new DimensionTransition(
                                    level.getServer().getLevel(Level.NETHER),
                                    new Vec3(0, 100, 0),
                                    Vec3.ZERO,
                                    0,
                                    0,
                                    DimensionTransition.DO_NOTHING));
                });
        helper.runAtTickTime(
                23,
                () -> {
                    helper.assertTrue(old.stream().allMatch(Interaction::isRemoved), "all gone");
                    loaded[0] = (Mob) EntityType.loadEntityRecursive(savedSpider, level, e -> e);
                    shape(loaded[0], SPIDER);
                    level.addFreshEntity(loaded[0]);
                });
        helper.runAtTickTime(
                30,
                () -> {
                    same(helper, 9, Bodies.parts(loaded[0]).size(), "its body again");
                    AABB around = loaded[0].getBoundingBox().inflate(30, 10, 10);
                    same(
                            helper,
                            9,
                            level.getEntitiesOfClass(
                                            Interaction.class,
                                            around,
                                            part -> Bodies.owner(part) != null)
                                    .size(),
                            "no other parts");
                    arena.close(loaded[0]);
                    helper.succeed();
                });
    }

    private static final Arena.Boss SKELETON = Arena.Boss.ALL.get(2);

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 800, batch = "bodies_ground")
    public void theOssuaryLeviathanSwimsInTheGround(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 7, 30);
        Mob[] mobs = walkCourse(arena, SKELETON);
        Mob boss = mobs[0];
        boolean[] there = sendTo(helper, boss, mobs[1], 5);
        helper.runAtTickTime(
                600,
                () -> {
                    helper.assertTrue(
                            there[0], "stopped at " + boss.position().subtract(arena.spot(0, 0)));
                    same(helper, 5, Bodies.parts(boss).size(), "parts");
                    everyPartCanBeHit(helper, arena, boss);
                    near(helper, 1.5, Bodies.of(boss).sink(), "swims in the ground");
                    boss.setTarget(mobs[1]);
                    helper.assertTrue(Behaviors.startMove(boss, "royal_guard"), "dives");
                });
        helper.runAtTickTime(
                615,
                () -> {
                    near(helper, boss.getBbHeight(), Bodies.of(boss).sink(), "under");
                    helper.assertTrue(
                            Bodies.parts(boss).getFirst().getBbHeight() < 2, "little shows");
                    helper.assertFalse(Bodies.parts(boss).getFirst().isRemoved(), "still there");
                    boss.setTarget(null);
                });
        helper.runAtTickTime(
                690,
                () -> {
                    near(helper, 1.5, Bodies.of(boss).sink(), "swimming again");
                    arena.close(mobs);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600, batch = "bodies_bridge")
    public void theLeviathanCrossesANarrowBridge(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 8, 30);
        arena.fill(-20, 0, -6, 20, 0, 6, Blocks.AIR);
        arena.fill(-1, 0, -6, 1, 0, 6, Blocks.STONE);
        Mob cow = arena.victim(0, 20);
        Mob boss = bodied(arena, SKELETON, 0, -20);
        TestMobs.onlyMoves(boss, SKELETON.title());
        boolean[] there = sendTo(helper, boss, cow, 5);
        double floor = arena.spot(0, 0).y;
        double[] sunk = {-1};
        helper.onEachTick(() -> {
            if (helper.getTick() > 40 && Math.abs(boss.getZ() - arena.spot(0, 0).z) < 1) {
                sunk[0] = Bodies.of(boss) == null ? -1 : Bodies.of(boss).sink();
                helper.assertTrue(boss.getY() > floor - 0.1, "fell off the bridge");
            }
        });
        helper.runAtTickTime(
                500,
                () -> {
                    helper.assertTrue(
                            there[0], "stopped at " + boss.position().subtract(arena.spot(0, 0)));
                    helper.assertTrue(sunk[0] == 0, "on top of a bridge: " + sunk[0]);
                    for (int x = -1; x <= 1; x++) {
                        BlockPos under = BlockPos.containing(arena.spot(x, 0).add(0, -0.5, 0));
                        helper.assertTrue(
                                helper.getLevel().getBlockState(under).is(Blocks.STONE),
                                "no block changed");
                    }
                    arena.close(boss, cow);
                    helper.succeed();
                });
    }

    /** A tail of two boxes, far behind a creeper that faces south. */
    private static final class Tail extends Body {
        @Override
        protected List<Slot> layout(Mob mob) {
            return List.of(
                    new Slot(point(mob, 0, 0, -8), 2, 2), new Slot(point(mob, 0, 0, -11), 2, 2));
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = "bodies_parts")
    public void everyHitOnAPartReachesTheMobOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Arena arena = Arena.at(level, ARENAS, 24);
        Mob boss = arena.boss(Arena.Boss.ALL.getFirst(), Tier.NETHERITE, 0, 0);
        boss.setNoAi(true);
        Bodies.give(boss, new Tail());
        helper.runAtTickTime(70, () -> hitParts(helper, arena, boss));
        List<Arrow> arrows = new ArrayList<>();
        helper.runAtTickTime(
                80,
                () -> {
                    heal(boss);
                    arrows.add(shoot(arena, 0, 0));
                });
        helper.runAtTickTime(
                100,
                () -> {
                    helper.assertTrue(
                            boss.getHealth() < boss.getMaxHealth(), "an arrow in the tail");
                    heal(boss);
                    // Through both boxes.
                    arrows.add(shoot(arena, 0, 4));
                });
        helper.runAtTickTime(
                110,
                () -> {
                    Arrow arrow = arrows.getLast();
                    helper.assertTrue(boss.getHealth() < boss.getMaxHealth(), "pierced");
                    helper.assertTrue(arrow.getDeltaMovement().z > 0, "and flew on, not back");
                    arrows.forEach(Arrow::discard);
                    heal(boss);
                    potion(
                            arena,
                            Items.SPLASH_POTION,
                            Bodies.parts(boss).getLast().position().add(1.8, 1, 0));
                });
        helper.runAtTickTime(
                125,
                () -> {
                    float lost = boss.getMaxHealth() - boss.getHealth();
                    // Harming does 6, less by protection from magic if any.
                    helper.assertTrue(lost > 0 && lost <= 6.01, "a potion at the tail: " + lost);
                });
        List<ThrownTrident> tridents = new ArrayList<>();
        helper.runAtTickTime(
                130,
                () -> {
                    heal(boss);
                    tridents.add(trident(arena));
                });
        helper.runAtTickTime(
                145,
                () -> {
                    float lost = boss.getMaxHealth() - boss.getHealth();
                    // A thrown trident does 8, less by armor.
                    helper.assertTrue(lost > 0 && lost <= 8.01, "a trident in the tail: " + lost);
                    helper.assertTrue(
                            tridents.getFirst().getDeltaMovement().z <= 0, "and it stopped there");
                    tridents.getFirst().discard();
                    heal(boss);
                    // Beside the tail, far outside the cloud's reach of the boss itself.
                    potion(
                            arena,
                            Items.LINGERING_POTION,
                            Bodies.parts(boss).getLast().position().add(1.8, 1, 0));
                });
        // The cloud waits half a second, and reaches the same mob again a second later.
        helper.runAtTickTime(
                165,
                () -> {
                    float lost = boss.getMaxHealth() - boss.getHealth();
                    // A cloud's harming does half of 6.
                    helper.assertTrue(lost > 0 && lost <= 3.01, "a lingering potion: " + lost);
                    helper.getLevel()
                            .getEntitiesOfClass(
                                    AreaEffectCloud.class,
                                    Bodies.parts(boss).getLast().getBoundingBox().inflate(4))
                            .forEach(AreaEffectCloud::discard);
                });
        helper.runAtTickTime(
                175,
                () -> {
                    List<Interaction> parts = Bodies.parts(boss);
                    boss.kill();
                    helper.assertTrue(
                            parts.stream().allMatch(Interaction::isRemoved), "gone with it");
                    arena.close(boss);
                    helper.succeed();
                });
    }

    private static void heal(Mob boss) {
        boss.invulnerableTime = 0;
        boss.setHealth(boss.getMaxHealth());
    }

    private static void hitParts(GameTestHelper helper, Arena arena, Mob boss) {
        ServerLevel level = helper.getLevel();
        List<Interaction> parts = Bodies.parts(boss);
        same(helper, 2, parts.size(), "parts");
        parts.forEach(part -> helper.assertFalse(part.shouldBeSaved(), "parts aren't saved"));
        Interaction tail = parts.getLast();

        ServerPlayer player = player(level, arena.spot(0, -13));
        try {
            player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(1000);
            float blow = lost(boss, () -> player.attack(boss));
            helper.assertTrue(blow > 0, "a blow hurts it at all");
            near(helper, blow, lost(boss, () -> player.attack(tail)), "a blow on the tail");

            // A sweep next to the tail catches it, one on the tail catches what is beside it.
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            Mob husk = arena.victim(1.8, -11);
            player.moveTo(arena.spot(1, -12.5));
            player.setOnGround(true);
            float swept = lost(boss, () -> player.attack(husk));
            helper.assertTrue(swept > 0 && swept < 3, "swept once: " + swept);
            float before = husk.getHealth();
            husk.invulnerableTime = 0;
            lost(boss, () -> player.attack(tail));
            helper.assertTrue(husk.getHealth() < before, "the sweep starts at the tail");
            husk.discard();
        } finally {
            level.getServer().getPlayerList().remove(player);
        }

        // Three boxes at once, as an explosion reaches them.
        var blast = level.damageSources().explosion(null, null);
        float strongest = lost(boss, () -> boss.hurt(blast, 8));
        float all =
                lost(
                        boss,
                        () -> {
                            boss.hurt(blast, 6);
                            parts.getFirst().hurt(blast, 8);
                            tail.hurt(blast, 7);
                        });
        helper.assertTrue(all > 0 && all <= strongest + 0.01, "once: " + all + " " + strongest);
    }

    private static Arrow shoot(Arena arena, double x, int piercing) {
        Vec3 from = arena.spot(x, -15).add(0, 1, 0);
        ItemStack item = new ItemStack(Items.ARROW);
        Arrow arrow = new Arrow(arena.level(), from.x, from.y, from.z, item, null);
        if (piercing > 0) {
            ItemStack bow = new ItemStack(Items.CROSSBOW);
            bow.enchant(
                    arena.level()
                            .registryAccess()
                            .lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                            .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.PIERCING),
                    piercing);
            arrow = new Arrow(arena.level(), from.x, from.y, from.z, item, bow);
        }
        arrow.shoot(0, 0, 1, 2, 0);
        arena.level().addFreshEntity(arrow);
        return arrow;
    }

    private static ThrownTrident trident(Arena arena) {
        Vec3 from = arena.spot(0, -15).add(0, 1, 0);
        ThrownTrident trident = EntityType.TRIDENT.create(arena.level());
        trident.setPos(from);
        trident.shoot(0, 0, 1, 2, 0);
        arena.level().addFreshEntity(trident);
        return trident;
    }

    private static void potion(Arena arena, Item kind, Vec3 at) {
        ThrownPotion potion = new ThrownPotion(arena.level(), at.x, at.y, at.z);
        ItemStack stack = new ItemStack(kind);
        stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.HARMING));
        potion.setItem(stack);
        potion.setDeltaMovement(0, -0.6, 0);
        arena.level().addFreshEntity(potion);
    }

    private static float lost(Mob boss, Runnable hit) {
        boss.invulnerableTime = 0;
        boss.setHealth(boss.getMaxHealth());
        hit.run();
        float lost = boss.getMaxHealth() - boss.getHealth();
        boss.invulnerableTime = 0;
        return lost;
    }

    static ServerPlayer player(ServerLevel level, Vec3 at) {
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "body-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level, at.x, at.y, at.z, 0, 0);
        return player;
    }
}
