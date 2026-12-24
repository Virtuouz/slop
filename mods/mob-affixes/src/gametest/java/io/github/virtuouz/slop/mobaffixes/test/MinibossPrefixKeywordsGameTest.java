package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class MinibossPrefixKeywordsGameTest implements FabricGameTest {
    private static final List<EntityType<? extends Mob>> TYPES =
            List.of(EntityType.HUSK, EntityType.SPIDER, EntityType.CREEPER);
    // Far enough above the other tests that auras stay in this one.
    private static final int HIGH = 90;

    @GameTest(template = EMPTY_STRUCTURE)
    public void ancientResistsKnockbackAndDamage(GameTestHelper helper) {
        List<Mob> mobs = bosses(helper, Keywords.ANCIENT, Keywords.STALWART);
        for (Mob mob : mobs) {
            helper.assertTrue(
                    mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 0.8, "knockback");
            hidden(helper, mob, MobEffects.DAMAGE_RESISTANCE, 1);
            mob.removeAllEffects();
        }
        helper.runAfterDelay(
                3,
                () -> {
                    mobs.forEach(mob -> hidden(helper, mob, MobEffects.DAMAGE_RESISTANCE, 1));
                    mobs.forEach(Mob::discard);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void infernalIgnitesPlayersInRange(GameTestHelper helper) {
        List<Mob> mobs = new ArrayList<>();
        for (Mob mob : bosses(helper, Keywords.INFERNAL, Keywords.MOLTEN)) {
            mobs.add(high(mob));
        }
        ServerPlayer close = survivor(helper, POS.south(2).above(HIGH));
        ServerPlayer distant = survivor(helper, POS.south(7).above(HIGH));
        mobs.forEach(mob -> {
            hidden(helper, mob, MobEffects.FIRE_RESISTANCE, 1);
            mob.removeAllEffects();
        });
        helper.runAfterDelay(
                5,
                () -> {
                    helper.assertTrue(close.getRemainingFireTicks() > 40, "not ignited");
                    helper.assertTrue(distant.getRemainingFireTicks() <= 0, "ignited too far away");
                    mobs.forEach(mob -> hidden(helper, mob, MobEffects.FIRE_RESISTANCE, 1));
                    close.clearFire();
                });
        helper.runAfterDelay(
                30,
                () -> {
                    helper.assertTrue(close.getRemainingFireTicks() > 0, "not ignited again");
                    remove(helper, close);
                    remove(helper, distant);
                    mobs.forEach(Mob::discard);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void abyssalWarnsThenBlindsWhoeverStayed(GameTestHelper helper) {
        List<Mob> mobs = new ArrayList<>();
        for (Mob mob : bosses(helper, Keywords.ABYSSAL, Keywords.ARMORED)) {
            mobs.add(high(mob));
        }
        ServerPlayer stays = survivor(helper, POS.south(3).above(HIGH + 10));
        ServerPlayer leaves = survivor(helper, POS.north(3).above(HIGH + 10));
        mobs.forEach(mob -> mob.setPos(mob.getX(), mob.getY() + 10, mob.getZ()));
        helper.runAfterDelay(
                20,
                () -> {
                    effect(helper, stays, MobEffects.BLINDNESS, 0);
                    leaves.teleportTo(leaves.getX(), leaves.getY(), leaves.getZ() - 20);
                });
        helper.runAfterDelay(
                45,
                () -> {
                    effect(helper, stays, MobEffects.BLINDNESS, 1);
                    effect(helper, leaves, MobEffects.BLINDNESS, 0);
                    stays.removeAllEffects();
                });
        // The interval is far longer than this test.
        helper.runAfterDelay(
                90,
                () -> {
                    effect(helper, stays, MobEffects.BLINDNESS, 0);
                    remove(helper, stays);
                    remove(helper, leaves);
                    mobs.forEach(Mob::discard);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void abyssalWaitsForAPlayerAndDiesWithoutBlinding(GameTestHelper helper) {
        Mob boss = high(spawn(helper, EntityType.HUSK, Tier.NETHERITE, Keywords.ABYSSAL));
        boss.setPos(boss.getX(), boss.getY() + 30, boss.getZ());
        List<ServerPlayer> players = new ArrayList<>();
        helper.runAfterDelay(
                10, () -> players.add(survivor(helper, POS.south(2).above(HIGH + 30))));
        helper.runAfterDelay(20, boss::kill);
        helper.runAfterDelay(
                50,
                () -> {
                    effect(helper, players.get(0), MobEffects.BLINDNESS, 0);
                    remove(helper, players.get(0));
                    boss.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void titanicLaunchesWhatItHits(GameTestHelper helper) {
        List<Mob> mobs = new ArrayList<>();
        List<LivingEntity> targets = new ArrayList<>();
        // The ravager adds knockback of its own after the hit. A creeper has no melee attack.
        for (EntityType<? extends Mob> type :
                List.<EntityType<? extends Mob>>of(
                        EntityType.HUSK, EntityType.SPIDER, EntityType.RAVAGER)) {
            Mob mob = spawn(helper, type, Tier.LEATHER, Keywords.TITANIC, Keywords.VENOMOUS);
            near(helper, 1, mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), "knockback");
            Mob cow = sturdy(still(helper, EntityType.COW, POS.south(2)));
            helper.assertTrue(mob.doHurtTarget(cow), "the hit did not land");
            mobs.add(mob);
            targets.add(cow);
        }
        Mob creeper = spawn(helper, EntityType.CREEPER, Tier.LEATHER, Keywords.TITANIC);
        near(helper, 1, creeper.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), "creeper");
        mobs.add(creeper);

        Mob husk = mobs.get(0);
        Mob braced = sturdy(still(helper, EntityType.COW, POS.south(2)));
        braced.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.5);
        husk.doHurtTarget(braced);
        Mob golem = still(helper, EntityType.IRON_GOLEM, POS.south(2));
        husk.doHurtTarget(golem);
        Mob byMagic = sturdy(still(helper, EntityType.COW, POS.south(2)));
        byMagic.hurt(helper.getLevel().damageSources().indirectMagic(husk, husk), 2);

        // High up, where nothing from the neighbouring tests reaches them.
        ServerPlayer open = survivor(helper, POS.south(2).above(HIGH + 60));
        ServerPlayer shielded = survivor(helper, POS.south(2).above(HIGH + 60));
        helper.runAfterDelay(
                2,
                () -> {
                    for (LivingEntity target : targets) {
                        Vec3 motion = target.getDeltaMovement();
                        helper.assertTrue(motion.y > 0.7, "not launched up: " + motion);
                        helper.assertTrue(motion.z > 0.7, "not launched away: " + motion);
                    }
                    double half = braced.getDeltaMovement().y;
                    helper.assertTrue(half > 0.3 && half < 0.45, "half resistance: " + half);
                    helper.assertTrue(golem.getDeltaMovement().y < 0.1, "golem launched");
                    helper.assertTrue(byMagic.getDeltaMovement().y < 0.5, "magic launched");
                });
        // New players can't be hurt for a few seconds.
        helper.runAfterDelay(
                70,
                () -> {
                    block(shielded);
                    open.setDeltaMovement(Vec3.ZERO);
                    helper.assertTrue(husk.doHurtTarget(open), "the hit did not land");
                    husk.doHurtTarget(shielded);
                });
        helper.runAfterDelay(
                72,
                () -> {
                    helper.assertTrue(open.getDeltaMovement().y > 0.7, "player not launched");
                    helper.assertTrue(shielded.getDeltaMovement().y < 0.5, "launched a shield");
                    remove(helper, open);
                    remove(helper, shielded);
                    targets.forEach(LivingEntity::discard);
                    List.of(braced, golem, byMagic).forEach(Mob::discard);
                    mobs.forEach(Mob::discard);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ascendedIsFasterAndJumpsHigher(GameTestHelper helper) {
        for (EntityType<? extends Mob> type : TYPES) {
            Mob plain = spawn(helper, type, Tier.NONE);
            Mob mob = spawn(helper, type, Tier.NETHERITE, Keywords.ASCENDED);
            near(
                    helper,
                    plain.getAttributeValue(Attributes.MOVEMENT_SPEED) * 1.3,
                    mob.getAttributeValue(Attributes.MOVEMENT_SPEED),
                    "speed");
            hidden(helper, mob, MobEffects.JUMP, 2);
            plain.discard();
            mob.discard();
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void ascendedLeapsOnlyFromTheGroundAtDistantTargets(GameTestHelper helper) {
        BlockPos corner = new BlockPos(0, 2, 0);
        Mob distant = still(helper, EntityType.COW, new BlockPos(6, 2, 6));
        // Within leaping distance of none, and clear of the widest leaper, which would push it.
        Mob close = still(helper, EntityType.COW, new BlockPos(3, 2, 3));
        Mob tooFar = still(helper, EntityType.COW, new BlockPos(6, 2, 6));
        tooFar.setPos(tooFar.getX(), tooFar.getY() + 40, tooFar.getZ());

        List<Mob> leapers = new ArrayList<>();
        for (EntityType<? extends Mob> type : TYPES) {
            leapers.add(leaper(helper, type, corner, distant, true));
        }
        Mob airborne = leaper(helper, EntityType.HUSK, corner, distant, false);
        Mob near = leaper(helper, EntityType.HUSK, corner, close, true);
        Mob far = leaper(helper, EntityType.HUSK, corner, tooFar, true);
        // Mobs that don't walk have to cope too.
        List<Mob> others = new ArrayList<>();
        for (EntityType<? extends Mob> type :
                List.<EntityType<? extends Mob>>of(
                        EntityType.SHULKER, EntityType.GHAST, EntityType.VEX, EntityType.PHANTOM)) {
            others.add(leaper(helper, type, corner, distant, true));
        }

        helper.runAfterDelay(
                3,
                () -> {
                    for (Mob mob : leapers) {
                        Vec3 motion = mob.getDeltaMovement();
                        helper.assertTrue(
                                motion.x > 0.3 && motion.y > 0.3 && motion.z > 0.3,
                                "no leap: " + motion);
                    }
                    for (Mob mob : List.of(airborne, near, far)) {
                        near(helper, 0, mob.getDeltaMovement().horizontalDistance(), "leapt");
                    }
                    leapers.forEach(mob -> {
                        mob.setDeltaMovement(Vec3.ZERO);
                        mob.setOnGround(true);
                    });
                });
        // Landed, but the cooldown is still running.
        helper.runAfterDelay(
                30,
                () -> {
                    for (Mob mob : leapers) {
                        near(
                                helper,
                                0,
                                mob.getDeltaMovement().horizontalDistance(),
                                "cooldown"
                                        + mob.getType()
                                        + mob.position()
                                        + mob.getDeltaMovement());
                    }
                });
        helper.runAfterDelay(
                90,
                () -> {
                    leapers.forEach(Mob::discard);
                    others.forEach(Mob::discard);
                    List.of(airborne, near, far, distant, close, tooFar).forEach(Mob::discard);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void ascendedLeapReachesTheTargetWithoutFallDamage(GameTestHelper helper) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                blocks.add(new BlockPos(x, HIGH + 20, z));
            }
        }
        // A ledge high enough that dropping from it would hurt.
        BlockPos ledge = new BlockPos(0, HIGH + 28, 0);
        blocks.add(ledge);
        blocks.forEach(pos -> helper.setBlock(pos, Blocks.STONE));

        Mob cow = still(helper, EntityType.COW, new BlockPos(5, HIGH + 21, 5));
        Mob husk = spawn(helper, EntityType.HUSK, Tier.NETHERITE, Keywords.ASCENDED);
        Vec3 top = Vec3.atBottomCenterOf(helper.absolutePos(ledge.above()));
        husk.setPos(top);
        husk.setNoAi(false);
        husk.setTarget(cow);

        helper.runAfterDelay(
                40,
                () -> {
                    helper.assertTrue(husk.getY() < top.y - 6, "did not leave the ledge");
                    helper.assertTrue(husk.distanceTo(cow) < 3, "missed: " + husk.distanceTo(cow));
                    near(helper, husk.getMaxHealth(), husk.getHealth(), "fall damage");
                    husk.discard();
                    cow.discard();
                    blocks.forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void allPrefixesWorkOnOneMob(GameTestHelper helper) {
        Mob boss =
                spawn(
                        helper,
                        EntityType.HUSK,
                        Tier.NETHER_STAR,
                        Keywords.ANCIENT,
                        Keywords.INFERNAL,
                        Keywords.ABYSSAL,
                        Keywords.TITANIC,
                        Keywords.ASCENDED,
                        Keywords.MOLTEN);
        high(boss);
        boss.setPos(boss.getX(), boss.getY() + 45, boss.getZ());
        ServerPlayer player = survivor(helper, POS.south(2).above(HIGH + 45));
        // Enough to live through the hit.
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        player.setHealth(500);
        helper.runAfterDelay(
                40,
                () -> {
                    hidden(helper, boss, MobEffects.DAMAGE_RESISTANCE, 1);
                    hidden(helper, boss, MobEffects.FIRE_RESISTANCE, 1);
                    hidden(helper, boss, MobEffects.JUMP, 2);
                    near(helper, 1, boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), "kb");
                    helper.assertTrue(player.getRemainingFireTicks() > 0, "not ignited");
                    effect(helper, player, MobEffects.BLINDNESS, 1);
                });
        helper.runAfterDelay(
                70, () -> helper.assertTrue(boss.doHurtTarget(player), "the hit did not land"));
        helper.runAfterDelay(
                72,
                () -> {
                    helper.assertTrue(player.getDeltaMovement().y > 0.7, "not launched");
                    remove(helper, player);
                    boss.discard();
                    helper.succeed();
                });
    }

    /** One miniboss of each test type. */
    private static List<Mob> bosses(GameTestHelper helper, Keyword... keywords) {
        List<Mob> mobs = new ArrayList<>();
        for (EntityType<? extends Mob> type : TYPES) {
            mobs.add(spawn(helper, type, Tier.NETHERITE, keywords));
        }
        return mobs;
    }

    private static Mob leaper(
            GameTestHelper helper,
            EntityType<? extends Mob> type,
            BlockPos pos,
            Mob target,
            boolean onGround) {
        Mob mob = spawn(helper, type, Tier.NETHERITE, Keywords.ASCENDED);
        mob.setPos(Vec3.atBottomCenterOf(helper.absolutePos(pos)));
        mob.setOnGround(onGround);
        mob.setTarget(target);
        return mob;
    }

    private static Mob still(GameTestHelper helper, EntityType<? extends Mob> type, BlockPos pos) {
        Mob mob = helper.spawnWithNoFreeWill(type, pos);
        mob.setNoAi(true);
        return mob;
    }

    private static Mob sturdy(Mob mob) {
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        mob.setHealth(500);
        return mob;
    }

    private static Mob high(Mob mob) {
        mob.setPos(mob.getX(), mob.getY() + HIGH, mob.getZ());
        return mob;
    }

    /** A real server player in survival. The helper's own mock is always in creative. */
    private static ServerPlayer survivor(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "prefix-test"), false);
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

    /** Raises a shield towards a mob to the north. */
    private static void block(ServerPlayer player) {
        Vec3 home = player.position();
        player.setYRot(180);
        player.setYHeadRot(180);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.OFF_HAND);
        for (int i = 0; i < 8; i++) {
            player.doTick();
        }
        player.teleportTo(home.x, home.y, home.z);
        player.setDeltaMovement(Vec3.ZERO);
    }

    private static void hidden(
            GameTestHelper helper, Mob mob, Holder<MobEffect> effect, int level) {
        effect(helper, mob, effect, level);
        MobEffectInstance instance = mob.getEffect(effect);
        helper.assertTrue(
                instance.isInfiniteDuration() && !instance.isVisible() && !instance.showIcon(),
                "not hidden and endless: " + effect.getRegisteredName());
    }

    /** Level 0 means it shouldn't have the effect. */
    private static void effect(
            GameTestHelper helper, LivingEntity entity, Holder<MobEffect> effect, int level) {
        MobEffectInstance instance = entity.getEffect(effect);
        same(
                helper,
                level,
                instance == null ? 0 : instance.getAmplifier() + 1,
                effect.getRegisteredName() + " on " + entity.getType().toShortString());
    }
}
