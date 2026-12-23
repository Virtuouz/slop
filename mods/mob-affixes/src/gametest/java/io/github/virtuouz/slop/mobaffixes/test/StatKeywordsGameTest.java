package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class StatKeywordsGameTest implements FabricGameTest {
    // None of these burn in daylight.
    private static final List<EntityType<? extends Mob>> TYPES =
            List.of(EntityType.HUSK, EntityType.SPIDER, EntityType.CREEPER);
    // Far enough above the other tests that auras don't reach them.
    private static final int HIGH = 40;

    @GameTest(template = EMPTY_STRUCTURE)
    public void statKeywordsStackOnOneMob(GameTestHelper helper) {
        for (EntityType<? extends Mob> type :
                List.<EntityType<? extends Mob>>of(
                        EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER)) {
            Mob plain = spawn(helper, type, Tier.GOLD);
            Mob mob =
                    spawn(
                            helper,
                            type,
                            Tier.GOLD,
                            Keywords.ARMORED,
                            Keywords.SWIFT,
                            Keywords.BRUTAL,
                            Keywords.STALWART);
            CompoundTag saved = new CompoundTag();
            helper.assertTrue(mob.save(saved), "mob should save");
            mob.discard();
            Mob loaded = (Mob) EntityType.loadEntityRecursive(saved, helper.getLevel(), e -> e);
            for (Mob checked : List.of(mob, loaded)) {
                plus(helper, plain, checked, Attributes.ARMOR, 8);
                plus(helper, plain, checked, Attributes.ARMOR_TOUGHNESS, 4);
                plus(helper, plain, checked, Attributes.KNOCKBACK_RESISTANCE, 0.5);
                times(helper, plain, checked, Attributes.MOVEMENT_SPEED, 1.25);
                times(helper, plain, checked, Attributes.ATTACK_DAMAGE, 1.3);
                times(helper, plain, checked, Attributes.MAX_HEALTH, 1.5);
                near(helper, checked.getMaxHealth(), checked.getHealth(), "full health");
            }
            plain.discard();
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void brutalRaisesOtherDamageExceptForMinibosses(GameTestHelper helper) {
        for (EntityType<? extends Mob> type : TYPES) {
            near(
                    helper,
                    magicDamage(helper, type, Tier.GOLD) * 1.3,
                    magicDamage(helper, type, Tier.GOLD, Keywords.BRUTAL),
                    "magic damage");
            near(
                    helper,
                    magicDamage(helper, type, Tier.NETHERITE),
                    magicDamage(helper, type, Tier.NETHERITE, Keywords.BRUTAL),
                    "miniboss magic damage");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void moltenIgnitesAndResistsFire(GameTestHelper helper) {
        List<Mob> mobs = new ArrayList<>();
        for (EntityType<? extends Mob> type : TYPES) {
            Mob mob = spawn(helper, type, Tier.LEATHER, Keywords.MOLTEN);
            mobs.add(mob);
            Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS);
            // Creepers have no melee attack of their own, but hurting with one is the same hit.
            cow.hurt(helper.getLevel().damageSources().mobAttack(mob), 1);
            same(helper, 80, cow.getRemainingFireTicks(), "fire ticks");
            cow.discard();

            CompoundTag saved = new CompoundTag();
            helper.assertTrue(mob.save(saved), "mob should save");
            Mob loaded = (Mob) EntityType.loadEntityRecursive(saved, helper.getLevel(), e -> e);
            resists(helper, loaded);
            mob.removeAllEffects();
        }

        // A shield only works after it has been up for a moment.
        Mob blocker = helper.spawnWithNoFreeWill(EntityType.HUSK, POS.south(2));
        blocker.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        blocker.setYRot(180);
        blocker.setYHeadRot(180);
        blocker.startUsingItem(InteractionHand.OFF_HAND);
        helper.runAtTickTime(
                20,
                () -> {
                    mobs.forEach(mob -> resists(helper, mob));
                    float before = blocker.getHealth();
                    mobs.getFirst().doHurtTarget(blocker);
                    near(helper, before, blocker.getHealth(), "blocked");
                    helper.assertTrue(blocker.getRemainingFireTicks() <= 0, "blocked, no fire");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 420)
    public void phantomTurnsInvisibleForAWhile(GameTestHelper helper) {
        List<Mob> mobs = new ArrayList<>();
        for (EntityType<? extends Mob> type : TYPES) {
            mobs.add(spawn(helper, type, Tier.LEATHER, Keywords.PHANTOM, Keywords.MOLTEN));
        }
        helper.runAtTickTime(
                280, () -> mobs.forEach(m -> helper.assertFalse(m.isInvisible(), "too early")));
        helper.runAtTickTime(
                320,
                () ->
                        mobs.forEach(mob -> {
                            helper.assertTrue(mob.isInvisible(), "should be invisible");
                            helper.assertTrue(
                                    mob.getActiveEffects().stream()
                                            .noneMatch(MobEffectInstance::isVisible),
                                    "no particles");
                            helper.assertFalse(mob.isCustomNameVisible(), "name hidden");
                        }));
        helper.startSequence()
                .thenIdle(330)
                .thenWaitUntil(() ->
                        mobs.forEach(m -> helper.assertFalse(m.isInvisible(), "visible again")))
                .thenSucceed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void regeneratingHealsOverTime(GameTestHelper helper) {
        List<Mob> mobs = new ArrayList<>();
        for (EntityType<? extends Mob> type : TYPES) {
            Mob mob = spawn(helper, type, Tier.LEATHER, Keywords.REGENERATING);
            mob.setHealth(5);
            mobs.add(mob);
        }
        helper.runAtTickTime(20, () -> mobs.forEach(m -> near(helper, 5, m.getHealth(), "early")));
        helper.runAtTickTime(
                100,
                () -> {
                    mobs.forEach(m -> near(helper, 7, m.getHealth(), "after two heals"));
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void packBuffsHostileAllies(GameTestHelper helper) {
        List<Mob> leaders = new ArrayList<>();
        for (EntityType<? extends Mob> type : TYPES) {
            leaders.add(high(helper, spawn(helper, type, Tier.LEATHER, Keywords.PACK)));
        }
        Mob ally = high(helper, spawn(helper, EntityType.HUSK, Tier.NONE));
        Mob boss = high(helper, spawn(helper, EntityType.SPIDER, Tier.NETHERITE));
        Mob cow = high(helper, spawn(helper, EntityType.COW, Tier.NONE));
        helper.runAtTickTime(
                5,
                () -> {
                    level(helper, ally, MobEffects.MOVEMENT_SPEED, 1);
                    level(helper, ally, MobEffects.DAMAGE_BOOST, 1);
                    level(helper, boss, MobEffects.MOVEMENT_SPEED, 1);
                    level(helper, boss, MobEffects.DAMAGE_BOOST, 0);
                    level(helper, cow, MobEffects.MOVEMENT_SPEED, 0);
                    // Leaders buff each other.
                    leaders.forEach(m -> level(helper, m, MobEffects.DAMAGE_BOOST, 1));
                });
        helper.runAtTickTime(
                60,
                () -> {
                    level(helper, ally, MobEffects.DAMAGE_BOOST, 1);
                    leaders.forEach(Mob::discard);
                });
        helper.runAtTickTime(
                110,
                () -> {
                    level(helper, ally, MobEffects.MOVEMENT_SPEED, 0);
                    level(helper, ally, MobEffects.DAMAGE_BOOST, 0);
                    ally.discard();
                    boss.discard();
                    cow.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void packAloneDoesNotBuffItself(GameTestHelper helper) {
        Mob mob = high(helper, spawn(helper, EntityType.HUSK, Tier.LEATHER, Keywords.PACK));
        // Higher still, away from the other pack test.
        high(helper, mob);
        helper.runAtTickTime(
                5,
                () -> {
                    level(helper, mob, MobEffects.DAMAGE_BOOST, 0);
                    mob.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void vengeanceGivesStrengthOnlyWhileHurt(GameTestHelper helper) {
        List<Mob> mobs = new ArrayList<>();
        for (EntityType<? extends Mob> type : TYPES) {
            mobs.add(
                    spawn(
                            helper,
                            type,
                            Tier.LEATHER,
                            Keywords.VENGEANCE,
                            Keywords.STALWART,
                            Keywords.REGENERATING));
        }
        helper.runAtTickTime(
                5,
                () ->
                        mobs.forEach(mob -> {
                            level(helper, mob, MobEffects.DAMAGE_BOOST, 0);
                            mob.setHealth(mob.getMaxHealth() * 0.2F);
                        }));
        helper.runAtTickTime(
                40,
                () ->
                        mobs.forEach(mob -> {
                            level(helper, mob, MobEffects.DAMAGE_BOOST, 2);
                            mob.setHealth(mob.getMaxHealth());
                        }));
        helper.runAtTickTime(
                70,
                () -> {
                    mobs.forEach(mob -> level(helper, mob, MobEffects.DAMAGE_BOOST, 0));
                    helper.succeed();
                });
    }

    private static void plus(
            GameTestHelper helper, Mob plain, Mob mob, Holder<Attribute> attribute, double extra) {
        near(
                helper,
                plain.getAttributeValue(attribute) + extra,
                mob.getAttributeValue(attribute),
                attribute.getRegisteredName());
    }

    private static void times(
            GameTestHelper helper, Mob plain, Mob mob, Holder<Attribute> attribute, double factor) {
        near(
                helper,
                plain.getAttributeValue(attribute) * factor,
                mob.getAttributeValue(attribute),
                attribute.getRegisteredName());
    }

    /** How much health a cow loses to a point of the mob's magic. */
    private static float magicDamage(
            GameTestHelper helper, EntityType<? extends Mob> type, Tier tier, Keyword... keywords) {
        ServerLevel level = helper.getLevel();
        Mob mob = spawn(helper, type, tier, keywords);
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS);
        cow.hurt(level.damageSources().indirectMagic(mob, mob), 2);
        float lost = cow.getMaxHealth() - cow.getHealth();
        helper.assertTrue(lost > 0, "magic should hurt");
        cow.discard();
        mob.discard();
        return lost;
    }

    private static void resists(GameTestHelper helper, Mob mob) {
        MobEffectInstance effect = mob.getEffect(MobEffects.FIRE_RESISTANCE);
        helper.assertTrue(effect != null && effect.isInfiniteDuration(), "fire resistance");
    }

    private static Mob high(GameTestHelper helper, Mob mob) {
        mob.setPos(mob.getX(), mob.getY() + HIGH, mob.getZ());
        return mob;
    }

    /** Level 0 means the mob shouldn't have the effect. */
    private static void level(GameTestHelper helper, Mob mob, Holder<MobEffect> effect, int level) {
        MobEffectInstance instance = mob.getEffect(effect);
        same(
                helper,
                level,
                instance == null ? 0 : instance.getAmplifier() + 1,
                effect.getRegisteredName() + " on " + mob.getType().toShortString());
    }
}
