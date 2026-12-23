package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SilkTyrantGameTest implements FabricGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger(SilkTyrantGameTest.class);
    // Where the boss stands, so that its targets have room to the south of it.
    private static final BlockPos NEST = new BlockPos(3, 2, 1);
    // Above the other tests, for shots that travel further than the structure is wide.
    private static final int HIGH = 60;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void slashStrikesAfterItsWindUpAndCanBeDodged(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, NEST);
        Mob cow = cow(helper, NEST.south(2));
        float full = cow.getHealth();
        use(helper, boss, cow, "slash", 2);
        helper.runAtTickTime(10, () -> near(helper, full, cow.getHealth(), "before the strike"));
        helper.runAtTickTime(
                15,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "cut");
                    cow.setHealth(full);
                });
        use(helper, boss, cow, "slash", 45);
        helper.runAtTickTime(46, () -> move(helper, cow, NEST.south(5)));
        helper.runAtTickTime(
                70,
                () -> {
                    near(helper, full, cow.getHealth(), "stepped out of reach");
                    end(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void webPounceSnaresTheMarkAndLandsOnIt(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, new BlockPos(1, 2, 1));
        boss.setNoAi(false);
        BlockPos mark = new BlockPos(5, 2, 5);
        Mob cow = cow(helper, mark);
        float full = cow.getHealth();
        use(helper, boss, cow, "web_pounce", 5);
        helper.runAtTickTime(
                33,
                () -> {
                    same(helper, "web_pounce", pose(boss).move(), "animation");
                    same(helper, 0, webs(helper).size(), "warning first");
                    near(helper, full, cow.getHealth(), "before the strike");
                });
        helper.runAtTickTime(
                37,
                () -> {
                    same(helper, 5, webs(helper).size(), "webs");
                    helper.assertTrue(webs(helper).contains(mark), "web on the mark");
                    helper.assertTrue(!boss.onGround(), "in the air");
                    near(helper, full, cow.getHealth(), "not before it lands");
                });
        helper.runAtTickTime(
                50,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "landed on it");
                });
        helper.runAtTickTime(
                140,
                () -> {
                    same(helper, 0, webs(helper).size(), "webs gone");
                    end(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void webPounceCanBeEscaped(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, new BlockPos(1, 2, 1));
        boss.setNoAi(false);
        Mob cow = cow(helper, new BlockPos(5, 2, 5));
        float full = cow.getHealth();
        use(helper, boss, cow, "web_pounce", 5);
        // After the mark stopped following.
        helper.runAtTickTime(28, () -> move(helper, cow, new BlockPos(0, 2, 7)));
        // Just after it lands.
        helper.runAtTickTime(
                50,
                () -> {
                    Vec3 mark = center(helper, new BlockPos(5, 2, 5));
                    double miss = boss.position().subtract(mark).horizontalDistance();
                    LOGGER.info("Pounce landed {} blocks from its mark", miss);
                    helper.assertTrue(miss < 0.6, "missed the mark by " + miss);
                });
        helper.runAtTickTime(
                60,
                () -> {
                    near(helper, full, cow.getHealth(), "escaped");
                    webs(helper).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    end(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void silkSpitSlowsAndCanBeDodged(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, NEST);
        Mob cow = cow(helper, NEST.south(6));
        float full = cow.getHealth();
        use(helper, boss, cow, "silk_spit", 2);
        helper.runAtTickTime(
                21,
                () -> {
                    near(helper, full, cow.getHealth(), "before the strike");
                    helper.assertTrue(!cow.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "not yet");
                });
        helper.runAtTickTime(
                35,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "spat on");
                    helper.assertTrue(cow.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "slowed");
                    cow.removeAllEffects();
                    cow.setHealth(full);
                });
        use(helper, boss, cow, "silk_spit", 70);
        // After the aim locked.
        helper.runAtTickTime(86, () -> move(helper, cow, NEST.south(6).east(3)));
        helper.runAtTickTime(
                120,
                () -> {
                    near(helper, full, cow.getHealth(), "dodged");
                    end(helper, boss, cow);
                });
    }

    /** It crosses from the boss's right to its left, so a target on the left is cut late. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void silkLashSweepsAnArc(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, NEST);
        BlockPos middle = NEST.south(5);
        Mob cow = cow(helper, middle);
        float full = cow.getHealth();
        List<Long> hits = new ArrayList<>();
        float[] health = {full};
        helper.onEachTick(() -> {
            if (cow.getHealth() < health[0]) {
                hits.add(helper.getTick());
            }
            health[0] = cow.getHealth();
        });
        use(helper, boss, cow, "silk_lash", 2);
        // Well off the middle, to the boss's left, after the aim locked.
        helper.runAtTickTime(26, () -> move(helper, cow, middle.east(3)));
        helper.runAtTickTime(31, () -> near(helper, full, cow.getHealth(), "before the strike"));
        helper.runAtTickTime(
                75,
                () -> {
                    same(helper, 1, hits.size(), "cut once at " + hits);
                    helper.assertTrue(hits.getFirst() >= 47, "late in the sweep: " + hits);
                    cow.setHealth(full);
                    health[0] = full;
                });
        // Behind it is out of the arc.
        use(helper, boss, cow, "silk_lash", 100);
        helper.runAtTickTime(124, () -> move(helper, cow, new BlockPos(3, 2, 0)));
        helper.runAtTickTime(
                170,
                () -> {
                    near(helper, full, cow.getHealth(), "out of the arc");
                    end(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void silkLashIsStoppedByAWall(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, NEST);
        Mob cow = cow(helper, NEST.south(5));
        float full = cow.getHealth();
        use(helper, boss, cow, "silk_lash", 2);
        helper.runAtTickTime(
                20,
                () -> {
                    for (int x = 0; x < 8; x++) {
                        for (int y = 2; y < 6; y++) {
                            helper.setBlock(x, y, 4, Blocks.STONE);
                        }
                    }
                });
        helper.runAtTickTime(
                70,
                () -> {
                    near(helper, full, cow.getHealth(), "behind a wall");
                    end(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void venomVolleyPoisonsAndCanBeDodged(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, NEST);
        Mob cow = cow(helper, NEST.south(5));
        float full = cow.getHealth();
        use(helper, boss, cow, "venom_volley", 2);
        helper.runAtTickTime(21, () -> near(helper, full, cow.getHealth(), "before the strike"));
        helper.runAtTickTime(
                40,
                () -> {
                    helper.assertTrue(cow.getHealth() < full, "hit");
                    helper.assertTrue(cow.hasEffect(MobEffects.POISON), "poisoned");
                    cow.removeAllEffects();
                    cow.setHealth(full);
                });
        use(helper, boss, cow, "venom_volley", 70);
        // Behind the boss, after the aim locked.
        helper.runAtTickTime(86, () -> move(helper, cow, new BlockPos(3, 2, 0)));
        helper.runAtTickTime(
                120,
                () -> {
                    near(helper, full, cow.getHealth(), "dodged");
                    end(helper, boss, cow);
                });
    }

    /** A gap between two of the calm volley's five globs, where one of the seven flies. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void enragedVolleyThrowsMoreGlobs(GameTestHelper helper) {
        Mob calm = boss(helper, NEST.above(HIGH));
        Mob raging = boss(helper, NEST.above(HIGH + 15));
        raging.setHealth(raging.getMaxHealth() * 0.3F);
        List<Mob> cows = new ArrayList<>();
        for (Mob boss : List.of(calm, raging)) {
            BlockPos at = boss == calm ? NEST.above(HIGH) : NEST.above(HIGH + 15);
            Mob cow = cow(helper, at.south(13));
            cow.setNoGravity(true);
            cows.add(cow);
            // After the roar that enraging brings.
            use(helper, boss, cow, "venom_volley", 50);
        }
        float full = cows.getFirst().getHealth();
        // A sixth of the spread off the middle, after the aim locked.
        double turn = Math.toRadians(56.0 / 6);
        helper.runAtTickTime(
                66,
                () -> {
                    for (Mob cow : cows) {
                        Vec3 from = center(helper, NEST).add(0, 0, 1);
                        cow.setPos(
                                from.x + Math.sin(turn) * 12,
                                cow.getY(),
                                from.z + Math.cos(turn) * 12);
                    }
                });
        helper.runAtTickTime(
                100,
                () -> {
                    near(helper, full, cows.get(0).getHealth(), "five globs miss");
                    helper.assertTrue(cows.get(1).getHealth() < full, "seven don't");
                    end(helper, calm, cows.get(0));
                    raging.discard();
                    cows.get(1).discard();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 260)
    public void enragedPounceRestsLessLong(GameTestHelper helper) {
        floor(helper);
        Mob calm = boss(helper, NEST);
        Mob raging = boss(helper, NEST.east(2));
        raging.setHealth(raging.getMaxHealth() * 0.3F);
        Mob cow = cow(helper, NEST.south(5));
        // After the roar that enraging brings.
        helper.runAtTickTime(
                45,
                () -> {
                    for (Mob boss : List.of(calm, raging)) {
                        boss.setTarget(cow);
                        helper.assertTrue(Behaviors.startMove(boss, "web_pounce"), "starts");
                    }
                });
        helper.runAtTickTime(
                46,
                () -> {
                    helper.assertTrue(!rested(raging) && !rested(calm), "both resting");
                });
        // Nine seconds on: past the enraged rest of 8 s, within the calm one of 14 s.
        helper.runAtTickTime(
                45 + 180,
                () -> {
                    helper.assertTrue(rested(raging), "enraged one is ready");
                    helper.assertTrue(!rested(calm), "calm one still rests");
                    calm.discard();
                    raging.discard();
                    cow.discard();
                    helper.succeed();
                });
    }

    private static boolean rested(Mob mob) {
        return Cooldowns.ready(mob, "move.web_pounce");
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 250)
    public void broodburstHatchesUpToSix(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, POS);
        Mob cow = cow(helper, POS.south(3));
        cow.setInvulnerable(true);
        helper.onEachTick(() ->
                Summons.of(boss)
                        .forEach(spider -> {
                            spider.setPersistenceRequired();
                            spider.setNoAi(true);
                        }));
        use(helper, boss, cow, "broodburst", 2);
        helper.runAtTickTime(40, () -> same(helper, 0, Summons.of(boss).size(), "warning first"));
        helper.runAtTickTime(
                45,
                () -> {
                    same(helper, 3, Summons.of(boss).size(), "first brood");
                    for (Mob spider : Summons.of(boss)) {
                        same(helper, EntityType.CAVE_SPIDER, spider.getType(), "brood");
                        helper.assertTrue(
                                AffixedMobs.get(spider).tier() == Tier.NONE
                                        || AffixedMobs.get(spider).summoned(),
                                "no bonus loot");
                    }
                });
        use(helper, boss, cow, "broodburst", 70);
        use(helper, boss, cow, "broodburst", 140);
        helper.runAtTickTime(115, () -> same(helper, 6, Summons.of(boss).size(), "second"));
        helper.runAtTickTime(
                190,
                () -> {
                    same(helper, 6, Summons.of(boss).size(), "no more than six");
                    Summons.of(boss).forEach(Mob::discard);
                    end(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void enrageShrieksWithoutHurting(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, NEST);
        Mob cow = cow(helper, NEST.south(2));
        float full = cow.getHealth();
        helper.runAtTickTime(2, () -> Cooldowns.start(boss, "move.enrage", 0));
        helper.runAtTickTime(
                3,
                () -> {
                    boss.setTarget(cow);
                    boss.setHealth(boss.getMaxHealth() * 0.3F);
                });
        helper.runAtTickTime(10, () -> same(helper, "enrage", pose(boss).move(), "roar"));
        helper.runAtTickTime(
                60,
                () -> {
                    near(helper, full, cow.getHealth(), "harmless");
                    end(helper, boss, cow);
                });
    }

    /** Dying in a wind-up or in the middle of the sweep leaves nothing behind. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void deathCancelsItsMoves(GameTestHelper helper) {
        floor(helper);
        Mob cow = cow(helper, NEST.south(5));
        float full = cow.getHealth();
        List<Mob> bosses = new ArrayList<>();
        List<String> moves = List.of("web_pounce", "broodburst", "venom_volley", "silk_spit");
        for (int i = 0; i < moves.size(); i++) {
            Mob boss = boss(helper, new BlockPos(1 + i, 2, 1));
            bosses.add(boss);
            use(helper, boss, cow, moves.get(i), 2);
        }
        Mob lasher = boss(helper, new BlockPos(5, 2, 1));
        bosses.add(lasher);
        use(helper, lasher, cow, "silk_lash", 2);
        helper.runAtTickTime(15, () -> bosses.forEach(boss -> kill(helper, boss)));
        helper.runAtTickTime(
                90,
                () -> {
                    near(helper, full, cow.getHealth(), "no damage");
                    same(helper, 0, webs(helper).size(), "no webs");
                    for (Mob boss : bosses) {
                        same(helper, 0, Summons.of(boss).size(), "no brood");
                        boss.discard();
                    }
                    cow.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void deathMidSweepStopsTheLash(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper, NEST);
        BlockPos left = NEST.south(5).east(3);
        Mob cow = cow(helper, NEST.south(5));
        float full = cow.getHealth();
        use(helper, boss, cow, "silk_lash", 2);
        helper.runAtTickTime(26, () -> move(helper, cow, left));
        // Before the sweep has got round to it.
        helper.runAtTickTime(36, () -> kill(helper, boss));
        helper.runAtTickTime(
                70,
                () -> {
                    near(helper, full, cow.getHealth(), "no damage");
                    end(helper, boss, cow);
                });
    }

    /** Netherite with Protection IV survives each move at the highest tier. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500, batch = "silk_players")
    public void movesLeaveNetheriteStandingAndShieldsBlock(GameTestHelper helper) {
        floor(helper);
        Mob boss =
                spawn(
                        helper,
                        EntityType.SPIDER,
                        Tier.NETHER_STAR,
                        Keywords.SILK_TYRANT,
                        Keywords.VENOMOUS);
        boss.setPos(center(helper, NEST));
        TestMobs.onlyMoves(boss, Keywords.SILK_TYRANT);
        Vec3 stand = center(helper, NEST.south(2));
        ServerPlayer player = tank(helper, stand);
        // A new player can't be hurt for 60 ticks.
        int at = 65;
        for (String name :
                List.of("slash", "web_pounce", "silk_spit", "venom_volley", "silk_lash")) {
            helper.runAtTickTime(
                    at,
                    () -> {
                        ready(player, stand);
                        boss.setTarget(player);
                        helper.assertTrue(Behaviors.startMove(boss, name), "starts " + name);
                        Cooldowns.start(boss, "move." + name, 1_000_000);
                    });
            helper.runAtTickTime(
                    at + 60,
                    () -> {
                        float damage = player.getMaxHealth() - player.getHealth();
                        LOGGER.info(
                                "{} did {} damage through Protection IV netherite", name, damage);
                        helper.assertTrue(damage > 0, name + " did no damage");
                        helper.assertTrue(player.isAlive() && damage < 15, name + " did " + damage);
                    });
            at += 65;
        }
        // The lash before it is still recovering.
        int blocked = at + 20;
        helper.runAtTickTime(
                blocked,
                () -> {
                    ready(player, stand);
                    player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                    player.startUsingItem(InteractionHand.OFF_HAND);
                    boss.setTarget(player);
                    helper.assertTrue(Behaviors.startMove(boss, "silk_spit"), "starts");
                });
        helper.runAtTickTime(
                blocked + 50,
                () -> {
                    helper.assertTrue(player.isBlocking(), "shield up");
                    near(helper, player.getMaxHealth(), player.getHealth(), "blocked");
                    helper.assertTrue(
                            !player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "not slowed");
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    webs(helper).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    boss.discard();
                    helper.succeed();
                });
    }

    private static void ready(ServerPlayer player, Vec3 stand) {
        player.removeAllEffects();
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        // Facing north, toward the boss.
        player.teleportTo(player.serverLevel(), stand.x, stand.y, stand.z, 180, 0);
    }

    /** A survival player in netherite with Protection IV. */
    private static ServerPlayer tank(GameTestHelper helper, Vec3 stand) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "silk-test"), false);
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
        player.teleportTo(level, stand.x, stand.y, stand.z, 180, 0);
        Holder<Enchantment> protection =
                level.registryAccess()
                        .registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.PROTECTION);
        wear(player, EquipmentSlot.HEAD, Items.NETHERITE_HELMET, protection);
        wear(player, EquipmentSlot.CHEST, Items.NETHERITE_CHESTPLATE, protection);
        wear(player, EquipmentSlot.LEGS, Items.NETHERITE_LEGGINGS, protection);
        wear(player, EquipmentSlot.FEET, Items.NETHERITE_BOOTS, protection);
        // Nobody ticks a test player's equipment, so its armor is counted once here.
        player.doTick();
        same(helper, 20, player.getArmorValue(), "armor");
        // And nothing else does either, which a raised shield needs.
        helper.onEachTick(() -> {
            if (player.isUsingItem()) {
                player.doTick();
            }
        });
        return player;
    }

    private static void wear(
            ServerPlayer player, EquipmentSlot slot, Item item, Holder<Enchantment> protection) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(protection, 4);
        player.setItemSlot(slot, stack);
    }

    /** A Silk Tyrant that only moves when told to. */
    private static Mob boss(GameTestHelper helper, BlockPos pos) {
        Mob boss = spawn(helper, EntityType.SPIDER, Tier.NETHERITE, Keywords.SILK_TYRANT);
        boss.setPos(center(helper, pos));
        TestMobs.onlyMoves(boss, Keywords.SILK_TYRANT);
        return boss;
    }

    private static Mob cow(GameTestHelper helper, BlockPos pos) {
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, pos);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        cow.setHealth(200);
        // Or a hit moves it out of the next one.
        cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        return cow;
    }

    private static void use(GameTestHelper helper, Mob boss, Mob target, String move, int tick) {
        helper.runAtTickTime(
                tick,
                () -> {
                    boss.setTarget(target);
                    helper.assertTrue(Behaviors.startMove(boss, move), "starts " + move);
                    // Or it would use it again by itself once it has rested.
                    Cooldowns.start(boss, "move." + move, 1_000_000);
                });
    }

    private static void move(GameTestHelper helper, Mob mob, BlockPos to) {
        Vec3 at = center(helper, to);
        mob.teleportTo(at.x, at.y, at.z);
    }

    private static Vec3 center(GameTestHelper helper, BlockPos pos) {
        return Vec3.atBottomCenterOf(helper.absolutePos(pos));
    }

    private static BossPoses.Pose pose(Mob boss) {
        return BossPoses.pose(boss, Keywords.SILK_TYRANT);
    }

    private static void kill(GameTestHelper helper, Mob mob) {
        mob.hurt(helper.getLevel().damageSources().generic(), 100000);
    }

    private static void end(GameTestHelper helper, Mob boss, Mob cow) {
        boss.discard();
        cow.discard();
        helper.succeed();
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
    }

    private static List<BlockPos> webs(GameTestHelper helper) {
        return BlockPos.betweenClosedStream(0, 1, 0, 7, 4, 7)
                .filter(pos ->
                        helper.getLevel().getBlockState(helper.absolutePos(pos)).is(Blocks.COBWEB))
                .map(BlockPos::immutable)
                .toList();
    }
}
