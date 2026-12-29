package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.MobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class MinibossEndingKeywordsGameTest implements FabricGameTest {
    // Above the other tests, so strikes can't touch them.
    private static final int HIGH = 170;
    private static final int FLOOR = 200;

    private static final List<EntityType<? extends Mob>> TYPES =
            List.of(EntityType.HUSK, EntityType.SKELETON, EntityType.SPIDER);

    @GameTest(template = EMPTY_STRUCTURE)
    public void undyingRevivesOnceAndPaysOnlyAtTheRealDeath(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (EntityType<? extends Mob> type : TYPES) {
            Mob boss = spawn(helper, type, Tier.NETHERITE, Keywords.UNDYING);
            boss.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 400));
            boss.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 400));
            boss.igniteForSeconds(10);
            kill(helper, boss, player);
            helper.assertTrue(boss.isAlive(), "revived " + type.toShortString());
            near(helper, boss.getMaxHealth() * 0.5, boss.getHealth(), "revival health");
            helper.assertFalse(boss.isOnFire(), "fire");
            helper.assertFalse(boss.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "harmful effect");
            helper.assertTrue(boss.hasEffect(MobEffects.DAMAGE_BOOST), "helpful effect");
            same(helper, 0, drops(helper, boss).size(), "drops at revival");

            kill(helper, boss, player);
            helper.assertFalse(boss.isAlive(), "second death " + type.toShortString());
            helper.assertTrue(
                    drops(helper, boss).stream()
                            .anyMatch(item -> item.getItem().is(Items.NETHERITE_SCRAP)),
                    "reward at the real death");
            drops(helper, boss).forEach(ItemEntity::discard);
            boss.discard();
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void undyingStaysUsedAfterALoad(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (EntityType<? extends Mob> type : TYPES) {
            Mob boss = spawn(helper, type, Tier.NETHERITE, Keywords.UNDYING);
            Mob unused = reload(helper, boss);
            kill(helper, unused, player);
            helper.assertTrue(unused.isAlive(), "unused revival survives a load");

            Mob used = reload(helper, unused);
            kill(helper, used, player);
            helper.assertFalse(used.isAlive(), "revived twice: " + type.toShortString());
            drops(helper, used).forEach(ItemEntity::discard);
            used.discard();
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void devourerEatsOneBuffPerHit(GameTestHelper helper) {
        Mob golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, POS.south(2));
        for (EntityType<? extends Mob> type : TYPES) {
            Mob boss = spawn(helper, type, Tier.NETHERITE, Keywords.DEVOURER);
            golem.removeAllEffects();
            golem.setHealth(golem.getMaxHealth());
            golem.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 400));
            golem.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 400));
            golem.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 400));
            float start = boss.getMaxHealth() * 0.5F;
            float heal = boss.getMaxHealth() * 0.1F;
            boss.setHealth(start);
            for (int hit = 1; hit <= 3; hit++) {
                golem.invulnerableTime = 0;
                boss.doHurtTarget(golem);
                int eaten = Math.min(hit, 2);
                near(helper, start + heal * eaten, boss.getHealth(), "health after hit " + hit);
                same(helper, 2L - eaten, buffs(golem), "buffs left");
            }
            helper.assertTrue(golem.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "debuff kept");
            boss.discard();
        }
        golem.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void shieldbreakerWaitsForContact(GameTestHelper helper) {
        var zombie =
                spawn(
                        helper,
                        EntityType.ZOMBIE,
                        Tier.NETHERITE,
                        Keywords.ANCIENT,
                        Keywords.SHIELDBREAKER);
        Player player = shieldBearer(helper, zombie, true);
        zombie.setTarget(player);
        ZombieAttackGoal goal = new ZombieAttackGoal(zombie, 1, true);
        for (int i = 0; i <= 11; i++) {
            int tick = i;
            helper.runAtTickTime(
                    2 + tick,
                    () -> {
                        goal.tick();
                        near(helper, player.getMaxHealth(), player.getHealth(), "blocked damage");
                        if (tick < 11) {
                            helper.assertTrue(player.isBlocking(), "shield up during wind-up");
                        } else {
                            disabled(helper, player);
                            zombie.discard();
                            helper.succeed();
                        }
                    });
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void shieldbreakerDisablesShields(GameTestHelper helper) {
        for (EntityType<? extends Mob> type : TYPES) {
            Mob boss = spawn(helper, type, Tier.NETHERITE, Keywords.SHIELDBREAKER);
            Player blocking = shieldBearer(helper, boss, true);
            boss.doHurtTarget(blocking);
            near(helper, blocking.getMaxHealth(), blocking.getHealth(), "blocked damage");
            disabled(helper, blocking);

            Player idle = shieldBearer(helper, boss, false);
            boss.doHurtTarget(idle);
            disabled(helper, idle);
            boss.discard();
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void endingsWorkTogether(GameTestHelper helper) {
        Mob boss =
                spawn(
                        helper,
                        EntityType.HUSK,
                        Tier.NETHERITE,
                        Keywords.UNDYING,
                        Keywords.DEVOURER,
                        Keywords.SHIELDBREAKER);
        Player player = shieldBearer(helper, boss, true);
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 400));
        boss.setHealth(boss.getMaxHealth() * 0.5F);

        boss.doHurtTarget(player);
        disabled(helper, player);
        helper.assertTrue(player.hasEffect(MobEffects.MOVEMENT_SPEED), "blocked hits don't eat");
        near(helper, boss.getMaxHealth() * 0.5, boss.getHealth(), "no heal when blocked");

        player.invulnerableTime = 0;
        boss.doHurtTarget(player);
        helper.assertFalse(player.hasEffect(MobEffects.MOVEMENT_SPEED), "buff eaten");
        near(helper, boss.getMaxHealth() * 0.6, boss.getHealth(), "heal");

        kill(helper, boss, player);
        helper.assertTrue(boss.isAlive(), "revived");
        boss.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void warlordCallsLeatherMobsUpToALimit(GameTestHelper helper) {
        // Its own floor, out of reach of the other tests.
        floor(helper, Blocks.STONE);
        Mob golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, POS.south(2).above(FLOOR));
        golem.setInvulnerable(true);
        List<Mob> bosses = new ArrayList<>();
        for (EntityType<? extends Mob> type :
                List.of(EntityType.HUSK, EntityType.SKELETON, EntityType.BLAZE)) {
            Mob boss = spawn(helper, type, Tier.NETHERITE, Keywords.WARLORD);
            boss.setPos(boss.getX(), boss.getY() + FLOOR, boss.getZ());
            bosses.add(boss);
        }
        // Other tests' mock players are far off, so called mobs would despawn.
        for (int tick = 26; tick < 100; tick++) {
            helper.runAtTickTime(
                    tick,
                    () ->
                            bosses.stream()
                                    .flatMap(boss -> Summons.of(boss).stream())
                                    .forEach(Mob::setPersistenceRequired));
        }
        helper.runAtTickTime(
                25,
                () -> {
                    called(helper, bosses, 0);
                    bosses.forEach(boss -> boss.setTarget(golem));
                });
        helper.runAtTickTime(
                50,
                () -> {
                    called(helper, bosses, 3);
                    ready(bosses, 0);
                });
        helper.runAtTickTime(
                75,
                () -> {
                    called(helper, bosses, 6);
                    ready(bosses, 0);
                });
        helper.runAtTickTime(
                100,
                () -> {
                    called(helper, bosses, 6);
                    for (Mob boss : bosses) {
                        helper.assertTrue(
                                Cooldowns.ready(boss, Keywords.WARLORD.id()),
                                "no cooldown when nothing was called");
                        Summons.of(boss).forEach(Mob::discard);
                        boss.discard();
                    }
                    golem.discard();
                    floor(helper, Blocks.AIR);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void stormcallerStrikesAfterAWarning(GameTestHelper helper) {
        Mob golem = high(helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, POS.south(3)));
        golem.setNoGravity(true);
        List<Mob> bosses = new ArrayList<>();
        for (EntityType<? extends Mob> type : TYPES) {
            bosses.add(high(spawn(helper, type, Tier.NETHERITE, Keywords.STORMCALLER)));
        }
        float full = golem.getMaxHealth();
        Vec3 spot = golem.position();
        helper.runAtTickTime(5, () -> storm(bosses.get(0), golem));
        helper.runAtTickTime(20, () -> near(helper, full, golem.getHealth(), "during warning"));
        helper.runAtTickTime(
                37,
                () -> {
                    near(helper, full - 5, golem.getHealth(), "struck");
                    List<LightningBolt> bolts =
                            helper.getLevel()
                                    .getEntitiesOfClass(
                                            LightningBolt.class,
                                            golem.getBoundingBox().inflate(7, 3, 7));
                    same(helper, 3, bolts.size(), "bolts");
                    same(
                            helper,
                            1L,
                            bolts.stream().filter(b -> b.position().distanceTo(spot) < 0.1).count(),
                            "bolts on the target");
                    golem.setHealth(full);
                    golem.invulnerableTime = 0;
                    bosses.get(0).setTarget(null);
                });
        // Walking out of the marked areas.
        helper.runAtTickTime(45, () -> storm(bosses.get(1), golem));
        helper.runAtTickTime(55, () -> golem.setPos(spot.add(0, 15, 0)));
        helper.runAtTickTime(
                85,
                () -> {
                    near(helper, full, golem.getHealth(), "moved away");
                    golem.setPos(spot);
                    bosses.get(1).setTarget(null);
                });
        // A dead boss strikes no more.
        helper.runAtTickTime(90, () -> storm(bosses.get(2), golem));
        helper.runAtTickTime(100, () -> bosses.get(2).discard());
        helper.runAtTickTime(
                130,
                () -> {
                    near(helper, full, golem.getHealth(), "boss gone");
                    bosses.forEach(Mob::discard);
                    golem.discard();
                    helper.succeed();
                });
    }

    private static long buffs(LivingEntity entity) {
        return entity.getActiveEffects().stream()
                .filter(effect -> effect.getEffect().value().isBeneficial())
                .count();
    }

    private static void floor(GameTestHelper helper, Block block) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, FLOOR + 1, z, block);
            }
        }
    }

    private static void storm(Mob boss, LivingEntity target) {
        boss.setTarget(target);
        Cooldowns.start(boss, Keywords.STORMCALLER.id(), 0);
    }

    private static void ready(List<Mob> bosses, int ticks) {
        bosses.forEach(boss -> Cooldowns.start(boss, Keywords.WARLORD.id(), ticks));
    }

    private static void called(GameTestHelper helper, List<Mob> bosses, int count) {
        for (Mob boss : bosses) {
            EntityType<?> expected =
                    boss.getType() == EntityType.BLAZE ? EntityType.ZOMBIE : boss.getType();
            List<Mob> minions = Summons.of(boss);
            same(helper, count, minions.size(), "called by " + boss.getType().toShortString());
            for (Mob minion : minions) {
                MobAffixes affixes = AffixedMobs.get(minion);
                same(helper, expected, minion.getType(), "minion type");
                same(helper, Tier.LEATHER, affixes.tier(), "minion tier");
                same(helper, 1, affixes.keywords().size(), "minion keywords");
                helper.assertTrue(affixes.summoned(), "minions count as called");
                minion.setNoAi(true);
            }
        }
    }

    private static void kill(GameTestHelper helper, Mob mob, Player player) {
        mob.invulnerableTime = 0;
        mob.hurt(helper.getLevel().damageSources().playerAttack(player), 100_000);
    }

    private static List<ItemEntity> drops(GameTestHelper helper, Mob mob) {
        return helper.getLevel()
                .getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(3));
    }

    /** Saves the mob and brings it back, as a world reload would. */
    private static Mob reload(GameTestHelper helper, Mob mob) {
        CompoundTag saved = mob.saveWithoutId(new CompoundTag());
        mob.discard();
        Mob loaded = (Mob) mob.getType().create(helper.getLevel());
        loaded.load(saved);
        helper.getLevel().addFreshEntity(loaded);
        return loaded;
    }

    /** A player in front of the mob, facing it, with a shield. */
    private static Player shieldBearer(GameTestHelper helper, Mob mob, boolean raised) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(mob.getX(), mob.getY(), mob.getZ() + 1.5, 180, 0);
        player.setYHeadRot(180);
        // A miniboss could kill a bare player outright.
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        player.setHealth(200);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        if (raised) {
            player.startUsingItem(InteractionHand.OFF_HAND);
            for (int i = 0; i < 6; i++) {
                player.tick();
            }
            helper.assertTrue(player.isBlocking(), "blocking");
        }
        return player;
    }

    /** Checks for Weakness and a shield that is unusable for 5 seconds. */
    private static void disabled(GameTestHelper helper, Player player) {
        helper.assertTrue(player.hasEffect(MobEffects.WEAKNESS), "weakness");
        helper.assertFalse(player.isUsingItem(), "still using the shield");
        for (int i = 0; i < 99; i++) {
            player.getCooldowns().tick();
        }
        helper.assertTrue(player.getCooldowns().isOnCooldown(Items.SHIELD), "shield disabled");
        player.getCooldowns().tick();
        helper.assertFalse(player.getCooldowns().isOnCooldown(Items.SHIELD), "shield back");
    }

    private static Mob high(Mob mob) {
        mob.setPos(mob.getX(), mob.getY() + HIGH, mob.getZ());
        return mob;
    }
}
