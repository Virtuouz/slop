package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.body.Bodies;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.HitProxy;
import io.github.virtuouz.slop.mobaffixes.mob.Sizes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The sizes of the tiers, and that giants can get about, fight, spawn and be hit. */
public final class GiantsGameTest implements FabricGameTest {
    // Arenas of this class start here, clear of the other classes'.
    private static final int ARENAS = 100;
    private static final List<String> BASICS =
            List.of(
                    "headbutt",
                    "cleave",
                    "aimed_arrow",
                    "slash",
                    "swipe",
                    "potion_bolt",
                    "fang_line");
    // Where the wall with the gap is, and the target behind it.
    private static final int WALL = 6;
    private static final int TARGET = 16;

    @GameTest(template = EMPTY_STRUCTURE)
    public void sizesGoByMobAndTier(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS, 12);
        Tier[] tiers = {Tier.LEATHER, Tier.DIAMOND, Tier.NETHERITE, Tier.NETHER_STAR};
        double[] scales = {1, 1.5, 2.2, 3.5};
        double[] widths = {0.6, 0.9, 3.5, 5.8};
        for (int i = 0; i < tiers.length; i++) {
            Mob creeper = EntityType.CREEPER.create(helper.getLevel());
            creeper.moveTo(arena.spot(0, 0));
            AffixedMobs.assign(creeper, tiers[i], List.of(), false);
            near(helper, 1.7 * scales[i], creeper.getBbHeight(), "height");
            near(helper, widths[i], creeper.getBbWidth(), "width");
        }
        Mob husk = EntityType.HUSK.create(helper.getLevel());
        husk.moveTo(arena.spot(0, 0));
        AffixedMobs.assign(husk, Tier.NETHER_STAR, List.of(), false);
        near(helper, 2, husk.getScale(), "a mob without a boss variant");
        arena.close();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700, batch = "giants_walk_netherite")
    public void netheriteBossesWalkToTheirTargetAndHitIt(GameTestHelper helper) {
        walkAll(helper, Tier.NETHERITE, ARENAS + 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700, batch = "giants_walk_star")
    public void netherStarBossesWalkToTheirTargetAndHitIt(GameTestHelper helper) {
        walkAll(helper, Tier.NETHER_STAR, ARENAS + 8, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700, batch = "giants_walk_planned")
    public void netheriteBodiesStillToComeWalkAndHit(GameTestHelper helper) {
        walkAll(helper, Tier.NETHERITE, ARENAS + 30, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700, batch = "giants_walk_planned_star")
    public void netherStarBodiesStillToComeWalkAndHit(GameTestHelper helper) {
        walkAll(helper, Tier.NETHER_STAR, ARENAS + 37, true);
    }

    /**
     * The other walks send the boss along a path. Here it finds its player and walks up by its own
     * goals, as a spawned one does. Only the two that fight up close: the others keep their
     * distance.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 260, batch = "giants_chase")
    public void netherStarBossesComeForAPlayer(GameTestHelper helper) {
        List<Arena> arenas = new ArrayList<>();
        List<Mob> bosses = new ArrayList<>();
        List<ServerPlayer> players = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            Arena.Boss kind = Arena.Boss.ALL.get(i);
            Arena arena = Arena.at(helper.getLevel(), ARENAS + 45 + i, 24);
            Mob boss = kind.type().create(helper.getLevel());
            boss.moveTo(arena.spot(0, -10));
            boss.setPersistenceRequired();
            AffixedMobs.assign(boss, Tier.NETHER_STAR, List.of(kind.title()), false);
            helper.getLevel().addFreshEntity(boss);
            TestMobs.onlyMoves(boss, kind.title());
            arenas.add(arena);
            bosses.add(boss);
            players.add(player(helper.getLevel(), arena.spot(0, 2)));
        }
        helper.runAtTickTime(
                200,
                () -> {
                    try {
                        for (int i = 0; i < bosses.size(); i++) {
                            double left = bosses.get(i).distanceTo(players.get(i));
                            helper.assertTrue(left <= 8, Arena.Boss.ALL.get(i) + ": " + left);
                        }
                    } finally {
                        players.forEach(helper.getLevel().getServer().getPlayerList()::remove);
                        for (int i = 0; i < bosses.size(); i++) {
                            arenas.get(i).close(bosses.get(i));
                        }
                    }
                    helper.succeed();
                });
    }

    /** Far from as tall as wide: a thin tower and a low, broad slab. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 700, batch = "giants_walk_shapes")
    public void oddlyShapedBossesWalkAndHit(GameTestHelper helper) {
        List<String> failed = new ArrayList<>();
        double[][] shapes = {{1.2, 9}, {6, 1.6}};
        for (int i = 0; i < shapes.length; i++) {
            double[] box = shapes[i];
            Arena.Boss zombie = Arena.Boss.ALL.get(1);
            Consumer<Mob> shape = boss -> Sizes.pin(boss, 3.4, box[0], box[1]);
            walk(helper, zombie, Tier.NETHER_STAR, ARENAS + 22 + i, "cleave", shape, failed);
        }
        helper.runAtTickTime(
                680,
                () -> {
                    helper.assertTrue(failed.isEmpty(), "failed: " + failed);
                    helper.succeed();
                });
    }

    /** The boxes planned for the models still to come, by boss. */
    private static final double[][][] PLANNED = {
        {{4.6, 3.7}, {5.8, 6}},
        {{3.4, 4.5}, {6, 6.8}},
        {{2.8, 4.8}, {5, 6}},
        {{3.5, 2.8}, {6, 4.2}},
        {{1.6, 5}, {3, 7}},
        {{2.6, 4.2}, {3, 5.8}},
        {{2, 4.3}, {3.7, 6}}
    };

    private static void plan(Mob boss, int which, Tier tier) {
        double[] box = PLANNED[which][tier == Tier.NETHERITE ? 0 : 1];
        Sizes.pin(boss, boss.getScale(), box[0], box[1]);
    }

    /**
     * A step up, a step down and a wall with one gap, as wide as path finding counts the body. The
     * boss then hits what is at the edge of its body.
     */
    private static void walkAll(GameTestHelper helper, Tier tier, int first, boolean planned) {
        List<String> failed = new ArrayList<>();
        for (int i = 0; i < Arena.Boss.ALL.size(); i++) {
            Arena.Boss kind = Arena.Boss.ALL.get(i);
            int which = i;
            Consumer<Mob> shape =
                    boss -> {
                        if (planned) {
                            plan(boss, which, tier);
                        }
                    };
            walk(helper, kind, tier, first + i, BASICS.get(i), shape, failed);
        }
        helper.runAtTickTime(
                680,
                () -> {
                    helper.assertTrue(failed.isEmpty(), "failed: " + failed);
                    helper.succeed();
                });
    }

    private static void walk(
            GameTestHelper helper,
            Arena.Boss kind,
            Tier tier,
            int number,
            String basic,
            Consumer<Mob> shape,
            List<String> failed) {
        Arena arena = Arena.at(helper.getLevel(), number, 24);
        Mob boss = arena.boss(kind, tier, 0, -12);
        shape.accept(boss);
        int gap = (int) Math.floor(boss.getBbWidth() + 1);
        int height = (int) Math.ceil(boss.getBbHeight()) + 1;
        // Two steps of one block: up onto a terrace and down again.
        arena.fill(-24, 1, -5, 24, 1, -1, Blocks.STONE);
        arena.fill(-24, 1, WALL, 24, height, WALL, Blocks.STONE);
        arena.fill(-gap / 2, 1, WALL, -gap / 2 + gap - 1, height, WALL, Blocks.AIR);
        Mob cow = arena.victim(-gap / 2 + gap / 2.0, TARGET);
        TestMobs.onlyMoves(boss, kind.title());
        // Its target is only set once it is there, so that it uses no move on the way.
        boolean[] there = {false};
        helper.onEachTick(() -> {
            if (there[0] || helper.getTick() < 20 || !boss.isAlive()) {
                return;
            }
            if (helper.getTick() % 20 == 0) {
                boss.getNavigation().moveTo(cow, 1.0);
            }
            if (boss.getBoundingBox().inflate(1.5).intersects(cow.getBoundingBox())) {
                there[0] = true;
                boss.getNavigation().stop();
                // On the floor, also under one that floats.
                cow.moveTo(Bodies.foot(boss).add(0, 0, boss.getBbWidth() / 2 + 0.7));
                boss.lookAt(cow, 360, 90);
                boss.setYBodyRot(boss.getYRot());
                boss.setTarget(cow);
                Behaviors.startMove(boss, basic);
                TestMobs.onlyMoves(boss, kind.title());
            }
        });
        helper.runAtTickTime(
                670,
                () -> {
                    String name = kind.title().id();
                    if (!there[0]) {
                        Vec3 at = boss.position().subtract(arena.spot(0, 0));
                        failed.add(name + " stopped at " + at);
                    } else if (cow.getHealth() >= 1000) {
                        failed.add(name + " missed with " + basic);
                    }
                    arena.close(boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500, batch = "giants_climb")
    public void theSpiderBossStillClimbs(GameTestHelper helper) {
        List<Mob> spiders = new ArrayList<>();
        List<Arena> arenas = new ArrayList<>();
        Tier[] tiers = {Tier.NETHERITE, Tier.NETHER_STAR};
        for (int i = 0; i < tiers.length; i++) {
            Arena arena = Arena.at(helper.getLevel(), ARENAS + 20 + i, 24);
            // A ledge four blocks up, too high to step or jump onto.
            arena.fill(-24, 1, 0, 24, 4, 24, Blocks.STONE);
            Mob spider = arena.boss(Arena.Boss.ALL.get(3), tiers[i], 0, -10);
            plan(spider, 3, tiers[i]);
            Mob cow = arena.victim(0, 10);
            cow.moveTo(cow.position().add(0, 4, 0));
            TestMobs.onlyMoves(spider, Keywords.SILK_TYRANT);
            helper.onEachTick(() -> {
                if (helper.getTick() % 20 == 10 && spider.distanceTo(cow) > 6) {
                    spider.getNavigation().moveTo(cow, 1.0);
                }
            });
            arenas.add(arena);
            spiders.add(spider);
        }
        helper.runAtTickTime(
                480,
                () -> {
                    for (int i = 0; i < spiders.size(); i++) {
                        Vec3 at = spiders.get(i).position().subtract(arenas.get(i).spot(0, 0));
                        helper.assertTrue(at.y > 3.9 && at.z > 0, tiers[i] + " at " + at);
                        arenas.get(i).close(spiders.get(i));
                    }
                    helper.succeed();
                });
    }

    /** A body far wider than the vanilla box, against hits, arrows and clicks. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aWideBodyIsHitLikeItIsDrawn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Arena arena = Arena.at(level, ARENAS + 15, 16);
        Mob boss = arena.boss(Arena.Boss.ALL.getFirst(), Tier.NETHERITE, 0, 0);
        boss.setNoAi(true);
        Sizes.pin(boss, 2.2, 4.6, 3.74);
        near(helper, 4.6, boss.getBbWidth(), "width");
        helper.runAtTickTime(
                60,
                () -> {
                    List<Entity> proxies = proxies(boss);
                    helper.assertTrue(!proxies.isEmpty(), "players' games need one to hit it");
                    AABB body = boss.getBoundingBox();
                    AABB covered = proxies.getFirst().getBoundingBox();
                    for (Entity proxy : proxies) {
                        covered = covered.minmax(proxy.getBoundingBox());
                    }
                    near(helper, body.minX, covered.minX, "side");
                    near(helper, body.maxX, covered.maxX, "side");
                    near(helper, body.minY, covered.minY, "feet");
                    near(helper, body.maxY, covered.maxY, "head");
                    CompoundTag saved = new CompoundTag();
                    boss.saveAsPassenger(saved);
                    same(helper, 0, saved.getList("Passengers", 10).size(), "saved proxies");
                    helper.assertFalse(boss.startRiding(new Minecart(level, 0, 0, 0)), "minecart");
                    click(helper, boss, proxies.getFirst(), arena.spot(0, 5));
                });
        helper.runAtTickTime(
                90,
                () -> {
                    // Far outside the 1.3 blocks of the vanilla box at this scale.
                    boss.invulnerableTime = 0;
                    float before = boss.getHealth();
                    Vec3 from = arena.spot(2, 6).add(0, 1.5, 0);
                    ItemStack item = new ItemStack(Items.ARROW);
                    Arrow arrow = new Arrow(level, from.x, from.y, from.z, item, null);
                    arrow.shoot(0, 0, -1, 2, 0);
                    level.addFreshEntity(arrow);
                    helper.runAfterDelay(
                            10,
                            () -> {
                                helper.assertTrue(boss.getHealth() < before, "arrow hit");
                                boss.kill();
                            });
                });
        helper.runAtTickTime(
                150,
                () -> {
                    helper.assertTrue(proxies(boss).isEmpty(), "none left riding");
                    AABB around = boss.getBoundingBox().inflate(8);
                    int left =
                            level.getEntitiesOfClass(Interaction.class, around, HitProxy::is)
                                    .size();
                    same(helper, 0, left, "none left behind");
                    arena.close(boss);
                    helper.succeed();
                });
    }

    /**
     * A player's left and right click on the proxy. The player is only there for this: with one
     * about, the mobs of other tests far from it would despawn.
     */
    private static void click(GameTestHelper helper, Mob boss, Entity proxy, Vec3 from) {
        ServerPlayer player = player(helper.getLevel(), from);
        try {
            float full = boss.getHealth();
            player.attack(proxy);
            helper.assertTrue(boss.getHealth() < full, "a hit on it hurts the boss");
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            proxy.interact(player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.isUsingItem(), "the shield is raised anyway");
        } finally {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    private static List<Entity> proxies(Mob boss) {
        return boss.getPassengers().stream().filter(HitProxy::is).toList();
    }

    private static ServerPlayer player(ServerLevel level, Vec3 at) {
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "giants-test"),
                        false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level, at.x, at.y, at.z, 180, 0);
        return player;
    }

    /** A saved boss of an older version has no size of its own yet. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void savedBossesGrowWithoutGettingStuck(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Arena arena = Arena.at(level, ARENAS + 17, 24);
        arena.fill(3, 1, -20, 3, 9, 20, Blocks.STONE);
        // One against a wall, one walled in.
        arena.fill(-18, 1, -1, -16, 3, 1, Blocks.STONE);
        arena.fill(-17, 1, 0, -17, 2, 0, Blocks.AIR);
        Mob[] bosses = {old(level, arena.spot(2.2, 0.5)), old(level, arena.spot(-16.5, 0.5))};
        helper.runAtTickTime(
                60,
                () -> {
                    for (Mob boss : bosses) {
                        near(helper, 2.2, boss.getScale(), "grown");
                        helper.assertTrue(level.noCollision(boss), "stuck: " + boss.position());
                    }
                    helper.assertTrue(bosses[0].getX() < arena.floor().getX() + 3, "same side");
                    helper.assertFalse(
                            state(arena, 3, 2, 0).isAir(), "stepped aside, not through the wall");
                    helper.assertTrue(state(arena, -16, 2, 0).isAir(), "broke out");
                    arena.close(bosses);
                    helper.succeed();
                });
    }

    private static Mob old(ServerLevel level, Vec3 at) {
        Mob mob = EntityType.ZOMBIE.create(level);
        mob.moveTo(at);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        AffixedMobs.assign(mob, Tier.NETHERITE, List.of(Keywords.GRAVELORD), false);
        mob.getAttribute(Attributes.SCALE)
                .removeModifier(ResourceLocation.parse("slop_mob_affixes:tier_size"));
        Sizes.forget(mob);
        level.addFreshEntity(mob);
        return mob;
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void giantsBreakLeavesAndGoToATargetOutOfReach(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Arena arena = Arena.at(level, ARENAS + 18, 24);
        Mob boss = arena.boss(Arena.Boss.ALL.get(1), Tier.NETHERITE, 0, 0);
        TestMobs.onlyMoves(boss, Keywords.GRAVELORD);
        arena.fill(1, 3, 0, 1, 4, 0, Blocks.OAK_LEAVES);
        arena.fill(-2, 1, 0, -2, 1, 0, Blocks.WHEAT);
        arena.fill(0, 1, 2, 0, 1, 2, Blocks.CHEST);
        Mob cow = arena.victim(0, 18);
        arena.fill(-24, 1, 9, 24, 8, 9, Blocks.STONE);
        helper.runAtTickTime(20, () -> boss.setTarget(cow));
        helper.runAtTickTime(
                40,
                () -> {
                    helper.assertTrue(state(arena, 1, 3, 0).isAir(), "leaves");
                    helper.assertFalse(state(arena, -2, 1, 0).isAir(), "crops stay");
                    helper.assertFalse(state(arena, 0, 1, 2).isAir(), "containers stay");
                    helper.assertTrue(boss.distanceTo(cow) > 10, "not moved yet");
                });
        helper.runAtTickTime(
                260,
                () -> {
                    helper.assertTrue(boss.distanceTo(cow) < 7, "moved: " + boss.distanceTo(cow));
                    helper.assertTrue(level.noCollision(boss), "into a free place");
                    arena.close(boss, cow);
                    helper.succeed();
                });
    }

    private static BlockState state(Arena arena, int x, int y, int z) {
        return arena.level().getBlockState(arena.floor().offset(x, y, z));
    }

    /** Pinned numbers stand in for any in the config. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aWidthIsOnlyANumber(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 19, 8);
        Mob zombie = EntityType.ZOMBIE.create(helper.getLevel());
        zombie.moveTo(arena.spot(0, 0));
        Sizes.pin(zombie, 2.2, 3.3, 1.2);
        near(helper, 3.3, zombie.getBbWidth(), "width");
        near(helper, 1.2, zombie.getBbHeight(), "height");
        near(helper, 1.74 * 1.2 / 1.95, zombie.getEyeHeight(), "eyes");
        Sizes.pin(zombie, 2.2, 0, 0);
        near(helper, 0.6 * 2.2, zombie.getBbWidth(), "the scaled width");
        near(helper, 1.95 * 2.2, zombie.getBbHeight(), "the scaled height");
        arena.close();
        helper.succeed();
    }
}
