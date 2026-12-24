package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRequest;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class RaiderKeywordsGameTest implements FabricGameTest {
    // Far enough above the other tests that auras don't reach them.
    private static final int HIGH = 60;

    @GameTest(template = EMPTY_STRUCTURE)
    public void whiteflameOnlyComesWithFireballs(GameTestHelper helper) {
        Mob blaze =
                spawn(
                        helper,
                        EntityType.BLAZE,
                        Tier.IRON,
                        Keywords.WHITEFLAME,
                        Keywords.SMOKE,
                        Keywords.VENOMOUS);
        Mob melee = helper.spawnWithNoFreeWill(EntityType.COW, POS.east(3));
        blaze.doHurtTarget(melee);
        effect(helper, melee, MobEffects.BLINDNESS, 1);
        effect(helper, melee, MobEffects.POISON, 1);
        effect(helper, melee, MobEffects.WEAKNESS, 0);
        melee.discard();

        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS.south(3));
        SmallFireball fireball = new SmallFireball(helper.getLevel(), blaze, new Vec3(0, 0, 1));
        fireball.setPos(cow.getX(), cow.getY(0.5), cow.getZ() - 1.5);
        helper.getLevel().addFreshEntity(fireball);
        helper.succeedWhen(() -> {
            effect(helper, cow, MobEffects.WEAKNESS, 1);
            effect(helper, cow, MobEffects.BLINDNESS, 1);
            effect(helper, cow, MobEffects.POISON, 1);
            cow.discard();
            blaze.discard();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void phantomHitsBringDarknessAndLevitation(GameTestHelper helper) {
        Mob phantom =
                spawn(
                        helper,
                        EntityType.PHANTOM,
                        Tier.IRON,
                        Keywords.UMBRAL,
                        Keywords.TALONS,
                        Keywords.FROSTBOUND);
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS.south(2));
        phantom.doHurtTarget(cow);
        effect(helper, cow, MobEffects.DARKNESS, 1);
        effect(helper, cow, MobEffects.LEVITATION, 2);
        effect(helper, cow, MobEffects.MOVEMENT_SLOWDOWN, 2);
        cow.discard();
        phantom.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void gildedStacksArmorAndDropsGoldToPlayers(GameTestHelper helper) {
        Mob plain = spawn(helper, EntityType.PIGLIN, Tier.GOLD);
        Mob both = spawn(helper, EntityType.PIGLIN, Tier.GOLD, Keywords.GILDED, Keywords.ARMORED);
        near(
                helper,
                plain.getAttributeValue(Attributes.ARMOR) + 16,
                both.getAttributeValue(Attributes.ARMOR),
                "armor");
        plain.discard();
        both.discard();

        ServerLevel level = helper.getLevel();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < 20; i++) {
            Mob piglin = piglin(helper, Tier.LEATHER, false);
            piglin.hurt(level.damageSources().playerAttack(player), 1000);
            int gold = takeGold(helper, piglin);
            helper.assertTrue(gold >= 1 && gold <= 3, "gold from a player kill: " + gold);
        }

        Mob other = piglin(helper, Tier.LEATHER, false);
        other.hurt(level.damageSources().generic(), 1000);
        same(helper, 0, takeGold(helper, other), "gold without a player");

        Mob summoned = piglin(helper, Tier.LEATHER, true);
        summoned.hurt(level.damageSources().playerAttack(player), 1000);
        same(helper, 0, takeGold(helper, summoned), "gold from a called piglin");

        GameRules.BooleanValue rule = level.getGameRules().getRule(GameRules.RULE_DOMOBLOOT);
        boolean before = rule.get();
        rule.set(false, level.getServer());
        Mob noLoot = piglin(helper, Tier.LEATHER, false);
        noLoot.hurt(level.damageSources().playerAttack(player), 1000);
        int gold = takeGold(helper, noLoot);
        rule.set(before, level.getServer());
        same(helper, 0, gold, "gold with mob loot off");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void warbandStrengthensOtherPiglins(GameTestHelper helper) {
        Mob leader =
                high(
                        helper,
                        spawn(
                                helper,
                                EntityType.PIGLIN,
                                Tier.GOLD,
                                Keywords.WARBAND,
                                Keywords.STALWART));
        Mob piglin = high(helper, spawn(helper, EntityType.PIGLIN, Tier.NONE));
        Mob brute = high(helper, spawn(helper, EntityType.PIGLIN_BRUTE, Tier.NONE));
        Mob boss = high(helper, spawn(helper, EntityType.PIGLIN, Tier.NETHERITE));
        Mob husk = high(helper, spawn(helper, EntityType.HUSK, Tier.NONE));
        Mob far = high(helper, spawn(helper, EntityType.PIGLIN, Tier.NONE));
        far.setPos(far.getX(), far.getY() + 12, far.getZ());
        List<Mob> all = List.of(leader, piglin, brute, boss, husk, far);
        for (Mob mob : all) {
            if (mob instanceof AbstractPiglin abstractPiglin) {
                abstractPiglin.setImmuneToZombification(true);
            }
        }
        helper.runAtTickTime(
                50,
                () -> {
                    effect(helper, piglin, MobEffects.DAMAGE_BOOST, 1);
                    effect(helper, brute, MobEffects.DAMAGE_BOOST, 1);
                    effect(helper, leader, MobEffects.DAMAGE_BOOST, 0);
                    effect(helper, boss, MobEffects.DAMAGE_BOOST, 0);
                    effect(helper, husk, MobEffects.DAMAGE_BOOST, 0);
                    effect(helper, far, MobEffects.DAMAGE_BOOST, 0);
                    leader.discard();
                });
        helper.runAtTickTime(
                100,
                () -> {
                    effect(helper, piglin, MobEffects.DAMAGE_BOOST, 0);
                    all.forEach(Mob::discard);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hexboundWeakensPlayersNearby(GameTestHelper helper) {
        Mob evoker =
                high(
                        helper,
                        spawn(
                                helper,
                                EntityType.EVOKER,
                                Tier.GOLD,
                                Keywords.HEXBOUND,
                                Keywords.REGENERATING));
        ServerPlayer close = player(helper, evoker.position().add(3, 0, 0), GameType.SURVIVAL);
        ServerPlayer creative = player(helper, evoker.position().add(2, 0, 0), GameType.CREATIVE);
        ServerPlayer far = player(helper, evoker.position().add(0, 8, 0), GameType.SURVIVAL);
        Mob cow = high(helper, spawn(helper, EntityType.COW, Tier.NONE));
        helper.runAtTickTime(
                30,
                () -> {
                    effect(helper, close, MobEffects.WEAKNESS, 1);
                    effect(helper, creative, MobEffects.WEAKNESS, 0);
                    effect(helper, far, MobEffects.WEAKNESS, 0);
                    effect(helper, cow, MobEffects.WEAKNESS, 0);
                    MinecraftServer server = helper.getLevel().getServer();
                    List.of(close, creative, far).forEach(server.getPlayerList()::remove);
                    cow.discard();
                    evoker.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void legionCallsVindicatorsUpToALimit(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
        Mob evoker =
                spawn(helper, EntityType.EVOKER, Tier.GOLD, Keywords.LEGION, Keywords.STALWART);
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS.south(2));
        // The vindicators go after it, and it has to stay alive.
        cow.setInvulnerable(true);
        // Other tests' mock players may be far off, so called mobs would despawn.
        helper.onEachTick(() -> Summons.of(evoker).forEach(Mob::setPersistenceRequired));
        helper.runAtTickTime(
                25,
                () -> {
                    same(helper, 0, vindicators(evoker).size(), "without a target");
                    evoker.setTarget(cow);
                });
        helper.runAtTickTime(
                50,
                () -> {
                    same(helper, 2, vindicators(evoker).size(), "first call");
                    calm(evoker);
                });
        helper.runAtTickTime(
                80,
                () -> {
                    same(helper, 2, vindicators(evoker).size(), "cooling down");
                    Cooldowns.start(evoker, Keywords.LEGION.id(), 0);
                });
        helper.runAtTickTime(
                105,
                () -> {
                    same(helper, 4, vindicators(evoker).size(), "second call");
                    calm(evoker);
                    Cooldowns.start(evoker, Keywords.LEGION.id(), 0);
                });
        helper.runAtTickTime(
                135,
                () -> {
                    same(helper, 4, vindicators(evoker).size(), "at the limit");
                    helper.assertTrue(
                            Cooldowns.ready(evoker, Keywords.LEGION.id()),
                            "no cooldown when nothing was called");
                    vindicators(evoker).forEach(Mob::discard);
                    cow.discard();
                    evoker.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void raiderKeywordsRefuseOtherMobs(GameTestHelper helper) {
        refused(helper, EntityType.GHAST, Keywords.WHITEFLAME);
        refused(helper, EntityType.GHAST, Keywords.SMOKE);
        refused(helper, EntityType.PIGLIN_BRUTE, Keywords.GILDED);
        refused(helper, EntityType.ZOMBIFIED_PIGLIN, Keywords.WARBAND);
        refused(helper, EntityType.HUSK, Keywords.UMBRAL);
        refused(helper, EntityType.HUSK, Keywords.TALONS);
        refused(helper, EntityType.ILLUSIONER, Keywords.HEXBOUND);
        refused(helper, EntityType.VINDICATOR, Keywords.LEGION);
        helper.succeed();
    }

    private static void refused(GameTestHelper helper, EntityType<?> type, Keyword keyword) {
        try {
            AffixRequest.parse(EntityType.getKey(type), keyword.id());
            helper.fail(keyword.id() + " should be refused on " + type.toShortString());
        } catch (AffixRequest.InvalidRequestException expected) {
            // Refused.
        }
    }

    private static Mob piglin(GameTestHelper helper, Tier tier, boolean summoned) {
        var piglin = EntityType.PIGLIN.create(helper.getLevel());
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(POS));
        piglin.moveTo(pos.x, pos.y, pos.z, 0, 0);
        piglin.setNoAi(true);
        piglin.setImmuneToZombification(true);
        AffixedMobs.assign(piglin, tier, List.of(Keywords.GILDED), summoned);
        helper.getLevel().addFreshEntity(piglin);
        return piglin;
    }

    /** Counts and removes the gold a dead mob left, and the mob. */
    private static int takeGold(GameTestHelper helper, Mob mob) {
        int count = 0;
        for (ItemEntity item :
                helper.getLevel()
                        .getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(2))) {
            if (item.getItem().is(Items.GOLD_INGOT)) {
                count += item.getItem().getCount();
                item.discard();
            }
        }
        mob.discard();
        return count;
    }

    /** Wherever they have walked to. */
    private static List<Mob> vindicators(Mob evoker) {
        return Summons.of(evoker).stream().filter(mob -> mob instanceof Vindicator).toList();
    }

    /** Keeps called mobs where they are. */
    private static void calm(Mob evoker) {
        vindicators(evoker).forEach(v -> v.setNoAi(true));
    }

    /** A player that auras can find. The helper's own is always in creative mode. */
    private static ServerPlayer player(GameTestHelper helper, Vec3 pos, GameType mode) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "raider-test"),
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
                        return mode.isCreative();
                    }
                };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.teleportTo(level, pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    private static Mob high(GameTestHelper helper, Mob mob) {
        mob.setPos(mob.getX(), mob.getY() + HIGH, mob.getZ());
        return mob;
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
