package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.mobaffixes.behavior.Aggro;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.behavior.TestExposure;
import io.github.virtuouz.slop.mobaffixes.behavior.TestFight;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Whom a mob with a tier fights. Each test with players has its own batch, so that no other test's
 * player is ever the nearest one.
 */
public final class AggroGameTest implements FabricGameTest {

    private static final Set<UUID> DOWN = Collections.synchronizedSet(new HashSet<>());

    static {
        // As a mod that brings players down says it.
        Downed.when(player -> DOWN.contains(player.getUUID()));
    }

    private static final Logger LOG = LoggerFactory.getLogger("slop_mob_affixes_test");

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_down", timeoutTicks = 200)
    public void turnsFromWhoeverIsDownWhileSomebodyStands(GameTestHelper helper) {
        Fight fight = new Fight(helper, Tier.LEATHER, 2);
        Mob mob = fight.mob;
        ServerPlayer first = fight.players.get(0);
        ServerPlayer second = fight.players.get(1);
        mob.setTarget(first);
        fight.hurt(first, 6);
        fight.hurt(second, 1);
        helper.runAtTickTime(
                4,
                () -> {
                    same(helper, first, mob.getTarget(), "the higher damage");
                    DOWN.add(first.getUUID());
                });
        helper.runAtTickTime(
                10,
                () -> {
                    same(helper, second, mob.getTarget(), "who stands");
                    same(helper, first, Aggro.fight(mob).getLast().player(), "down comes last");
                    DOWN.add(second.getUUID());
                });
        helper.runAtTickTime(
                30,
                () -> {
                    helper.assertTrue(mob.getTarget() != null, "nobody is spared");
                    DOWN.clear();
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_damage")
    public void theHigherDamageWinsByEnough(GameTestHelper helper) {
        Fight fight = new Fight(helper, Tier.LEATHER, 2);
        Mob mob = fight.mob;
        ServerPlayer first = fight.players.get(0);
        ServerPlayer second = fight.players.get(1);
        mob.setTarget(first);
        fight.hurt(first, 5);
        fight.hurt(second, 6);
        helper.runAtTickTime(
                3,
                () -> {
                    same(helper, first, mob.getTarget(), "6 is not 1.3 times 5");
                    // As HurtByTargetGoal would on that hit.
                    mob.setTarget(second);
                    same(helper, first, mob.getTarget(), "vanilla doesn't get its way");
                    fight.hurt(second, 2);
                });
        helper.runAtTickTime(
                6,
                () -> {
                    same(helper, second, mob.getTarget(), "8 is");
                    same(helper, "[aggro-1, aggro-0]", names(mob), "the list");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_equal", timeoutTicks = 300)
    public void equalDamageDoesNotFlicker(GameTestHelper helper) {
        Fight fight = new Fight(helper, Tier.LEATHER, 3);
        Mob mob = fight.mob;
        mob.setTarget(fight.players.get(0));
        helper.onEachTick(() -> {
            if (helper.getTick() % 10 == 0 && helper.getTick() <= 100) {
                fight.players.forEach(player -> fight.hurt(player, 0.5F));
            }
            if (mob.isAlive()) {
                same(helper, fight.players.get(0), mob.getTarget(), "stays");
            }
        });
        helper.runAtTickTime(120, fight::end);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_percent")
    public void aBossNeedsAShareOfItsHealth(GameTestHelper helper) {
        Fight fight = new Fight(helper, Tier.NETHERITE, 2);
        Mob boss = fight.mob;
        ServerPlayer second = fight.players.get(1);
        boss.setTarget(fight.players.get(0));
        fight.hurt(second, 18); // under 3% of 900
        helper.runAtTickTime(
                3,
                () -> {
                    same(helper, fight.players.get(0), boss.getTarget(), "too little");
                    fight.hurt(second, 60);
                });
        helper.runAtTickTime(
                6,
                () -> {
                    same(helper, second, boss.getTarget(), "enough");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_hold", timeoutTicks = 200)
    public void staysWithANewTargetForAWhile(GameTestHelper helper) {
        Fight fight = new Fight(helper, Tier.LEATHER, 2);
        Mob mob = fight.mob;
        ServerPlayer first = fight.players.get(0);
        ServerPlayer second = fight.players.get(1);
        mob.setTarget(first);
        fight.hurt(second, 4);
        helper.runAtTickTime(
                4,
                () -> {
                    same(helper, second, mob.getTarget(), "turned");
                    fight.hurt(first, 12);
                });
        helper.runAtTickTime(75, () -> same(helper, second, mob.getTarget(), "4 s aren't over"));
        helper.runAtTickTime(
                90,
                () -> {
                    same(helper, first, mob.getTarget(), "now they are");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_memory", timeoutTicks = 300)
    public void oldDamageIsForgotten(GameTestHelper helper) {
        Fight fight = new Fight(helper, Tier.LEATHER, 2);
        Mob mob = fight.mob;
        ServerPlayer first = fight.players.get(0);
        mob.setTarget(first);
        fight.hurt(first, 12);
        helper.runAtTickTime(190, () -> same(helper, 1, Aggro.damage(mob).size(), "remembered"));
        helper.runAtTickTime(
                210,
                () -> {
                    same(helper, 0, Aggro.damage(mob).size(), "forgotten");
                    fight.hurt(fight.players.get(1), 3);
                });
        helper.runAtTickTime(
                214,
                () -> {
                    same(helper, fight.players.get(1), mob.getTarget(), "taken over");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_move", timeoutTicks = 200)
    public void neverChangesInTheMiddleOfAMove(GameTestHelper helper) {
        Fight fight = new Fight(helper, Tier.NETHERITE, 2);
        Mob boss = fight.mob;
        ServerPlayer first = fight.players.get(0);
        ServerPlayer second = fight.players.get(1);
        boss.setTarget(first);
        helper.runAtTickTime(
                2,
                () -> {
                    helper.assertTrue(Behaviors.startMove(boss, "grasping_dead"), "starts");
                    fight.hurt(second, 40);
                });
        int[] checked = {0};
        helper.onEachTick(() -> {
            if (Behaviors.isAttacking(boss)) {
                same(helper, first, boss.getTarget(), "in the move");
                checked[0]++;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(checked[0] > 10 && !Behaviors.isAttacking(boss), "move over");
            same(helper, second, boss.getTarget(), "turns afterwards");
            fight.end();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_fuse")
    public void neverChangesWithALitFuseOrADrawnBow(GameTestHelper helper) {
        Fight fight = new Fight(helper, EntityType.CREEPER, Tier.LEATHER, 2);
        Creeper creeper = (Creeper) fight.mob;
        Mob skeleton = spawn(helper, EntityType.SKELETON, Tier.LEATHER);
        skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        ServerPlayer first = fight.players.get(0);
        ServerPlayer second = fight.players.get(1);
        creeper.setTarget(first);
        skeleton.setTarget(first);
        creeper.setSwellDir(1);
        skeleton.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
        fight.hurt(second, 8);
        skeleton.hurt(helper.getLevel().damageSources().playerAttack(second), 8);
        helper.runAtTickTime(
                8,
                () -> {
                    same(helper, first, creeper.getTarget(), "fuse lit");
                    same(helper, first, skeleton.getTarget(), "bow drawn");
                    creeper.setSwellDir(-1);
                    skeleton.stopUsingItem();
                });
        helper.runAtTickTime(
                12,
                () -> {
                    same(helper, second, creeper.getTarget(), "fuse out");
                    same(helper, second, skeleton.getTarget(), "arrow gone");
                    skeleton.discard();
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_gone", timeoutTicks = 200)
    public void theNextOneTakesOverFromATargetThatIsGone(GameTestHelper helper) {
        Fight fight = new Fight(helper, Tier.NETHERITE, 6);
        Mob boss = fight.mob;
        List<ServerPlayer> all = fight.players;
        boss.setTarget(all.get(0));
        // Too little to take over, so only the order of the list is at work.
        for (int i = 0; i < 5; i++) {
            fight.hurt(all.get(i), 6 - i);
        }
        helper.runAtTickTime(3, () -> all.get(0).setGameMode(GameType.CREATIVE));
        helper.runAtTickTime(
                6,
                () -> {
                    same(helper, all.get(1), boss.getTarget(), "creative");
                    all.get(1).setInvisible(true);
                });
        helper.runAtTickTime(
                9,
                () -> {
                    same(helper, all.get(2), boss.getTarget(), "invisible");
                    all.get(2).kill();
                });
        helper.runAtTickTime(
                12,
                () -> {
                    same(helper, all.get(3), boss.getTarget(), "dead");
                    helper.getLevel().getServer().getPlayerList().remove(all.get(3));
                });
        helper.runAtTickTime(
                15,
                () -> {
                    same(helper, all.get(4), boss.getTarget(), "left");
                    ServerLevel nether =
                            helper.getLevel()
                                    .getServer()
                                    .getLevel(net.minecraft.world.level.Level.NETHER);
                    all.get(4).teleportTo(nether, 0, 100, 0, 0, 0);
                });
        helper.runAtTickTime(
                18,
                () -> {
                    // The last one never hit it: without a list, the nearest it can see.
                    same(helper, all.get(5), boss.getTarget(), "another dimension");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_far")
    public void aTargetOutOfRangeLosesItsPlace(GameTestHelper helper) {
        Fight fight = new Fight(helper, Tier.LEATHER, 2);
        Mob mob = fight.mob;
        mob.setTarget(fight.players.get(0));
        fight.hurt(fight.players.get(0), 5);
        helper.runAtTickTime(
                3,
                () -> {
                    mob.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(8);
                    Vec3 away = mob.position().add(20, 0, 0);
                    fight.players.get(0).teleportTo(away.x, away.y, away.z);
                });
        helper.runAtTickTime(
                6,
                () -> {
                    same(helper, fight.players.get(1), mob.getTarget(), "out of range");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_pillar", timeoutTicks = 400)
    public void aBossGivesUpOnSomeoneOnAPillar(GameTestHelper helper) {
        // In plain health, not more of it for a group.
        TestFight.rules(0);
        Fight fight = new Fight(helper, Tier.NETHERITE, 2);
        Mob boss = fight.mob;
        for (int y = 2; y < 8; y++) {
            helper.setBlock(new BlockPos(1, y, 1), Blocks.STONE);
        }
        ServerPlayer high = fight.players.get(0);
        ServerPlayer low = fight.players.get(1);
        Vec3 top = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 8, 1)));
        high.teleportTo(top.x, top.y, top.z);
        boss.setOnGround(true);
        boss.setTarget(high);
        fight.hurt(high, 90);
        fight.hurt(low, 6);
        helper.runAtTickTime(150, () -> same(helper, high, boss.getTarget(), "not yet 8 s"));
        helper.runAtTickTime(
                200,
                () -> {
                    same(helper, low, boss.getTarget(), "can't get up there");
                    fight.hurt(high, 180);
                });
        helper.runAtTickTime(
                340,
                () -> {
                    same(helper, low, boss.getTarget(), "more damage doesn't win it back");
                    Vec3 floor = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 3)));
                    high.teleportTo(floor.x, floor.y, floor.z);
                    fight.hurt(high, 15);
                });
        helper.runAtTickTime(
                375,
                () -> {
                    same(helper, high, boss.getTarget(), "down again");
                    TestFight.configRules();
                    for (int y = 2; y < 8; y++) {
                        helper.setBlock(new BlockPos(1, y, 1), Blocks.AIR);
                    }
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_credit")
    public void countsTheHealthLostForWhoeverCausedIt(GameTestHelper helper) {
        Fight fight = new Fight(helper, Tier.LEATHER, 5);
        ServerLevel level = helper.getLevel();
        Mob mob = fight.mob;
        ServerPlayer archer = fight.players.get(0);
        ServerPlayer owner = fight.players.get(1);
        ServerPlayer potion = fight.players.get(2);
        Arrow arrow = new Arrow(level, archer, new ItemStack(Items.ARROW), null);
        Wolf wolf = EntityType.WOLF.create(level);
        wolf.setOwnerUUID(owner.getUUID());

        // Armor takes its share, and absorption counts as health.
        mob.getAttribute(Attributes.ARMOR).setBaseValue(20);
        mob.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(4);
        mob.setAbsorptionAmount(4);
        float before = mob.getHealth() + mob.getAbsorptionAmount();
        fight.hurt(level.damageSources().arrow(arrow, archer), 10);
        float lost = before - mob.getHealth() - mob.getAbsorptionAmount();
        helper.assertTrue(lost > 0 && lost < 10, "armor helped: " + lost);
        near(helper, lost, of(mob, archer), "health really lost");
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);

        fight.hurt(level.damageSources().mobAttack(wolf), 2);
        near(helper, 2, of(mob, owner), "a pet's damage is its owner's");
        fight.hurt(level.damageSources().indirectMagic(null, potion), 1);
        near(helper, 1, of(mob, potion), "thrown potion");
        fight.hurt(level.damageSources().thorns(potion), 1);
        near(helper, 2, of(mob, potion), "thorns");

        // A totem keeps it alive, or its list would go with it.
        mob.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        float left = mob.getHealth() + mob.getAbsorptionAmount();
        float had = of(mob, potion);
        fight.hurt(level.damageSources().playerAttack(potion), 1000);
        near(helper, had + left, of(mob, potion), "never more than it had");
        fight.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_burning", timeoutTicks = 200)
    public void burningAndPoisonCountForTheOneWhoCausedThem(GameTestHelper helper) {
        Fight fight = new Fight(helper, EntityType.CREEPER, Tier.LEATHER, 3);
        ServerLevel level = helper.getLevel();
        Mob burning = fight.mob;
        Mob shot = spawn(helper, EntityType.CREEPER, Tier.LEATHER);
        Mob poisoned = spawn(helper, EntityType.CREEPER, Tier.LEATHER);
        ServerPlayer swords = fight.players.get(0);
        ServerPlayer archer = fight.players.get(1);
        ServerPlayer brewer = fight.players.get(2);

        ItemStack sword = new ItemStack(Items.WOODEN_SWORD);
        sword.enchant(
                level.registryAccess()
                        .registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.FIRE_ASPECT),
                2);
        swords.setItemSlot(EquipmentSlot.MAINHAND, sword);
        swords.attack(burning);
        helper.assertTrue(burning.isOnFire(), "fire aspect lit it");

        Arrow arrow = new Arrow(level, archer, new ItemStack(Items.ARROW), null);
        arrow.igniteForSeconds(100);
        shot.igniteForSeconds(5);
        shot.hurt(level.damageSources().arrow(arrow, archer), 2);
        poisoned.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1), brewer);

        float[] first = {of(burning, swords), of(shot, archer)};
        helper.runAtTickTime(
                70,
                () -> {
                    helper.assertTrue(of(burning, swords) >= first[0] + 2, "burning, sword");
                    helper.assertTrue(of(shot, archer) >= first[1] + 2, "burning, arrow");
                    helper.assertTrue(of(poisoned, brewer) >= 2, "poison");
                    shot.discard();
                    poisoned.discard();
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_vanilla")
    public void mobsWithoutATierAndNeutralOnesStayVanilla(GameTestHelper helper) {
        Fight fight = new Fight(helper, Tier.NONE, 2);
        Mob plain = fight.mob;
        ServerPlayer first = fight.players.get(0);
        ServerPlayer second = fight.players.get(1);
        plain.setTarget(first);
        fight.hurt(second, 10);
        same(helper, 0, Aggro.damage(plain).size(), "no list");
        plain.setTarget(second);
        same(helper, second, plain.getTarget(), "vanilla decides");
        plain.setTarget(null);
        helper.assertTrue(plain.getTarget() == null, "and may let go");

        Mob calm = spawn(helper, EntityType.ENDERMAN, Tier.LEATHER);
        Mob angry = spawn(helper, EntityType.ENDERMAN, Tier.LEATHER);
        angry.setTarget(first);
        angry.hurt(helper.getLevel().damageSources().playerAttack(first), 2);
        helper.runAtTickTime(3, () -> first.setGameMode(GameType.CREATIVE));
        helper.runAtTickTime(
                6,
                () -> {
                    helper.assertTrue(calm.getTarget() == null, "never hurt");
                    helper.assertTrue(angry.getTarget() != second, "a neutral one picks nobody");
                    calm.discard();
                    angry.discard();
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_called")
    public void calledMobsFollowTheirCallerUntilAPlayerHitsThem(GameTestHelper helper) {
        Fight fight = new Fight(helper, Tier.NETHERITE, 3);
        Mob boss = fight.mob;
        ServerPlayer first = fight.players.get(0);
        ServerPlayer second = fight.players.get(1);
        ServerPlayer third = fight.players.get(2);
        boss.setTarget(first);
        List<Mob> called =
                new ArrayList<>(
                        Summons.call(
                                boss,
                                EntityType.HUSK,
                                2,
                                2,
                                husk -> {
                                    husk.setNoAi(true);
                                    // With a tier it would weigh the hits it took itself.
                                    AffixedMobs.assign(husk, Tier.NONE, List.of(), true);
                                }));
        same(helper, 2, called.size(), "called");
        same(helper, first, called.get(0).getTarget(), "takes over the target");
        Mob own = called.get(1);
        own.invulnerableTime = 0;
        own.hurt(helper.getLevel().damageSources().playerAttack(third), 4);
        own.setTarget(third);
        fight.hurt(second, 40);
        helper.runAtTickTime(
                3,
                () -> {
                    same(helper, second, boss.getTarget(), "boss turned");
                    same(helper, second, called.get(0).getTarget(), "so did its call");
                    same(helper, third, own.getTarget(), "but not the one that was hit");
                    // As /affix move with a target does.
                    Aggro.turnTo(boss, third);
                    same(helper, third, boss.getTarget(), "the command wins");
                    same(helper, 2, Aggro.fight(boss).size(), "in the fight");
                    same(helper, second, Aggro.fight(boss).get(0).player(), "most damage first");
                    called.forEach(Mob::discard);
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_silk", timeoutTicks = 200)
    public void silkComesFirstAndThenTheList(GameTestHelper helper) {
        Fight fight = new Fight(helper, EntityType.SPIDER, Tier.NETHERITE, 2);
        Mob boss = fight.mob;
        ServerPlayer first = fight.players.get(0);
        ServerPlayer caught = fight.players.get(1);
        boss.setTarget(first);
        fight.hurt(first, 40);
        BlockPos web = caught.blockPosition();
        helper.runAtTickTime(
                2,
                () -> helper.getLevel().setBlockAndUpdate(web, Blocks.COBWEB.defaultBlockState()));
        helper.runAtTickTime(
                10,
                () -> {
                    same(helper, caught, boss.getTarget(), "caught");
                    boss.setTarget(first);
                    same(helper, caught, boss.getTarget(), "whatever else asks");
                    helper.getLevel().setBlockAndUpdate(web, Blocks.AIR.defaultBlockState());
                });
        helper.runAtTickTime(
                16,
                () -> {
                    same(helper, first, boss.getTarget(), "back to the list at once");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_weak")
    public void aWeakStateCanSwitchItOff(GameTestHelper helper) {
        Fight fight = new Fight(helper, Tier.NETHERITE, 2);
        Mob boss = fight.mob;
        TestExposure state = TestExposure.give(boss);
        state.aggro = false;
        boss.setTarget(fight.players.get(0));
        helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "starts");
        fight.hurt(fight.players.get(1), 40);
        helper.runAtTickTime(
                5,
                () -> {
                    same(helper, fight.players.get(0), boss.getTarget(), "damage doesn't turn it");
                    boss.setTarget(fight.players.get(1));
                    same(helper, fight.players.get(1), boss.getTarget(), "the state may");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "aggro_load", timeoutTicks = 300)
    public void aHundredMobsInAFightStayCheap(GameTestHelper helper) {
        Fight fight = new Fight(helper, Tier.LEATHER, 2);
        ServerLevel level = helper.getLevel();
        List<Mob> mobs = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            Mob mob = spawn(helper, EntityType.HUSK, Tier.LEATHER);
            Vec3 spot = helper.absoluteVec(new Vec3(3 + i % 10 * 0.4, 2, 3 + i / 10 * 0.4));
            mob.setPos(spot);
            mob.setOnGround(true);
            mob.setTarget(fight.players.get(0));
            mobs.add(mob);
        }
        long[] total = {0};
        long[] before = {0};
        int[] ticks = {0};
        ServerCpu.inTicks();
        helper.onEachTick(() -> {
            if (helper.getTick() % 20 == 1) {
                for (Mob mob : mobs) {
                    for (ServerPlayer player : fight.players) {
                        mob.invulnerableTime = 0;
                        mob.hurt(level.damageSources().playerAttack(player), 0.05F);
                    }
                }
            }
            if (helper.getTick() == 21) {
                before[0] = ServerCpu.inTicks();
            }
            if (helper.getTick() > 20 && helper.getTick() <= 220) {
                long start = ServerCpu.now();
                Aggro.tick(level);
                total[0] += ServerCpu.now() - start;
                ticks[0]++;
            }
        });
        helper.runAtTickTime(
                230,
                () -> {
                    double millis = total[0] / 1e6 / ticks[0];
                    // Everything else in the same ticks, most of it the game running these mobs.
                    // The mod ticks its aggro itself too, so that is taken out a second time:
                    // otherwise an expensive one would raise its own limit.
                    double rest =
                            (ServerCpu.inTicks() - before[0]) / 1e6 / (helper.getTick() - 21)
                                    - 2 * millis;
                    LOG.info(
                            "Aggro load: 100 mobs, {} ms of processor time per tick over {} ticks,"
                                    + " {} ms of everything else",
                            String.format("%.3f", millis),
                            ticks[0],
                            String.format("%.3f", rest));
                    mobs.forEach(Mob::discard);
                    helper.assertTrue(
                            millis < rest,
                            "aggro took " + millis + " ms, everything else " + rest + " ms");
                    fight.end();
                });
    }

    private static String names(Mob mob) {
        return Aggro.damage(mob).stream().map(Aggro.Damage::name).toList().toString();
    }

    private static float of(Mob mob, ServerPlayer player) {
        return (float)
                Aggro.damage(mob).stream()
                        .filter(entry -> entry.player().equals(player.getUUID()))
                        .mapToDouble(Aggro.Damage::damage)
                        .sum();
    }

    /** A mob that only stands there, on a floor, with survival players around it. */
    private static final class Fight {
        private static final List<BlockPos> STANDS =
                List.of(
                        new BlockPos(2, 2, 4),
                        new BlockPos(6, 2, 4),
                        new BlockPos(4, 2, 6),
                        new BlockPos(2, 2, 6),
                        new BlockPos(6, 2, 6),
                        new BlockPos(4, 2, 1));

        final GameTestHelper helper;
        final Mob mob;
        final List<ServerPlayer> players = new ArrayList<>();

        Fight(GameTestHelper helper, Tier tier, int count) {
            this(helper, tier.isMiniboss() ? EntityType.ZOMBIE : EntityType.HUSK, tier, count);
        }

        Fight(GameTestHelper helper, EntityType<? extends Mob> type, Tier tier, int count) {
            this.helper = helper;
            for (int x = 0; x < 8; x++) {
                for (int z = 0; z < 8; z++) {
                    helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                }
            }
            if (tier.isMiniboss()) {
                Keyword title =
                        type == EntityType.SPIDER ? Keywords.SILK_TYRANT : Keywords.GRAVELORD;
                mob = spawn(helper, type, tier, title);
                // Or it starts a move by itself, and its target can't change.
                TestMobs.onlyMoves(mob, title);
            } else {
                mob = spawn(helper, type, tier);
            }
            mob.setPos(Vec3.atBottomCenterOf(helper.absolutePos(POS)));
            for (int i = 0; i < count; i++) {
                players.add(player("aggro-" + i, STANDS.get(i)));
            }
        }

        private ServerPlayer player(String name, BlockPos stand) {
            ServerLevel level = helper.getLevel();
            CommonListenerCookie cookie =
                    CommonListenerCookie.createInitial(
                            new com.mojang.authlib.GameProfile(UUID.randomUUID(), name), false);
            ServerPlayer player =
                    new ServerPlayer(
                            level.getServer(),
                            level,
                            cookie.gameProfile(),
                            cookie.clientInformation());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(connection);
            level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL);
            Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(stand));
            player.teleportTo(level, at.x, at.y, at.z, 0, 0);
            return player;
        }

        void hurt(ServerPlayer player, float amount) {
            hurt(helper.getLevel().damageSources().playerAttack(player), amount);
        }

        void hurt(DamageSource source, float amount) {
            mob.invulnerableTime = 0;
            mob.hurt(source, amount);
        }

        void end() {
            for (ServerPlayer player : players) {
                if (helper.getLevel().getServer().getPlayerList().getPlayers().contains(player)) {
                    helper.getLevel().getServer().getPlayerList().remove(player);
                }
            }
            mob.discard();
            helper.succeed();
        }
    }
}
