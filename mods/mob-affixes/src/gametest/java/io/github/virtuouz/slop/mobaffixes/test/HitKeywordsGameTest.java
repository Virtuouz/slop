package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

public final class HitKeywordsGameTest implements FabricGameTest {
    private static final List<EntityType<? extends Mob>> ATTACKERS =
            List.of(EntityType.ZOMBIE, EntityType.SPIDER, EntityType.VINDICATOR);

    @GameTest(template = EMPTY_STRUCTURE)
    public void hitsGiveDebuffs(GameTestHelper helper) {
        debuffs(helper, Keywords.VENOMOUS, MobEffects.POISON, 100, 0);
        debuffs(helper, Keywords.FROSTBOUND, MobEffects.MOVEMENT_SLOWDOWN, 80, 1);
        debuffs(helper, Keywords.ENFEEBLING, MobEffects.WEAKNESS, 120, 0);
        debuffs(helper, Keywords.WITHERING, MobEffects.WITHER, 100, 0);
        debuffs(helper, Keywords.LEVITATION, MobEffects.LEVITATION, 40, 0);
        debuffs(helper, Keywords.LEECH, MobEffects.HUNGER, 120, 1);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hitKeywordsLayer(GameTestHelper helper) {
        Mob zombie =
                spawn(
                        helper,
                        EntityType.ZOMBIE,
                        Tier.DIAMOND,
                        Keywords.VENOMOUS,
                        Keywords.FROSTBOUND,
                        Keywords.CORROSIVE,
                        Keywords.RUIN,
                        Keywords.WITHERING);
        Mob target = target(helper);
        target.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        target.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        hit(helper, zombie, target);
        helper.assertTrue(
                target.hasEffect(MobEffects.POISON)
                        && target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                        && target.hasEffect(MobEffects.WITHER),
                "all debuffs");
        same(helper, 4, damage(target, EquipmentSlot.CHEST), "chestplate damage");
        same(helper, 6, damage(target, EquipmentSlot.MAINHAND), "sword damage");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void levitationCooldownIsPerMob(GameTestHelper helper) {
        Mob first = spawn(helper, EntityType.ZOMBIE, Tier.LEATHER, Keywords.LEVITATION);
        Mob second = spawn(helper, EntityType.SPIDER, Tier.LEATHER, Keywords.LEVITATION);
        Mob target = target(helper);
        hit(helper, first, target);
        target.removeAllEffects();
        hit(helper, first, target);
        helper.assertFalse(target.hasEffect(MobEffects.LEVITATION), "still cooling down");
        hit(helper, second, target);
        helper.assertTrue(target.hasEffect(MobEffects.LEVITATION), "other mob has its own timer");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void durabilityCooldownIsOnTheTarget(GameTestHelper helper) {
        for (Keyword keyword : List.of(Keywords.CORROSIVE, Keywords.RUIN)) {
            EquipmentSlot slot =
                    keyword == Keywords.RUIN ? EquipmentSlot.MAINHAND : EquipmentSlot.HEAD;
            int extra = keyword == Keywords.RUIN ? 6 : 4;
            for (EntityType<? extends Mob> type : ATTACKERS) {
                Mob target = target(helper);
                target.setItemSlot(
                        slot,
                        new ItemStack(
                                keyword == Keywords.RUIN ? Items.IRON_SWORD : Items.IRON_HELMET));
                Mob first = spawn(helper, type, Tier.LEATHER, keyword);
                Mob second = spawn(helper, EntityType.HUSK, Tier.LEATHER, keyword);
                hit(helper, first, target);
                same(helper, extra, damage(target, slot), keyword.id() + " from " + type);
                hit(helper, second, target);
                same(helper, extra, damage(target, slot), keyword.id() + " cooldown");
                first.discard();
                second.discard();
                target.discard();
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void corrosiveWearsOnePlayerArmorPiece(GameTestHelper helper) {
        Mob zombie = spawn(helper, EntityType.ZOMBIE, Tier.LEATHER, Keywords.CORROSIVE);
        Player plain = helper.makeMockPlayer(GameType.SURVIVAL);
        Player corroded = helper.makeMockPlayer(GameType.SURVIVAL);
        for (Player player : List.of(plain, corroded)) {
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        }
        // What the hit itself does to armor, without the keyword.
        Mob normal = spawn(helper, EntityType.ZOMBIE, Tier.LEATHER);
        normal.doHurtTarget(plain);
        zombie.doHurtTarget(corroded);
        int vanilla = damage(plain, EquipmentSlot.HEAD) + damage(plain, EquipmentSlot.FEET);
        int total = damage(corroded, EquipmentSlot.HEAD) + damage(corroded, EquipmentSlot.FEET);
        same(helper, vanilla + 4, total, "armor damage");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void leechHealsTheMob(GameTestHelper helper) {
        Mob spider = spawn(helper, EntityType.SPIDER, Tier.LEATHER, Keywords.LEECH);
        Mob vindicator = spawn(helper, EntityType.VINDICATOR, Tier.LEATHER, Keywords.LEECH);
        for (Mob mob : List.of(spider, vindicator)) {
            hit(helper, mob, target(helper));
            helper.assertTrue(mob.hasEffect(MobEffects.REGENERATION), "regeneration");
        }
        Mob zombie = spawn(helper, EntityType.ZOMBIE, Tier.LEATHER, Keywords.LEECH);
        // Keeps the sun off it.
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.STONE_BUTTON));
        zombie.setHealth(10);
        Mob target = target(helper);
        hit(helper, zombie, target);
        // A second hit refreshes the time and doesn't add healing.
        hit(helper, zombie, target);
        helper.assertFalse(zombie.hasEffect(MobEffects.REGENERATION), "undead");
        helper.runAfterDelay(
                90,
                () -> {
                    TestMobs.near(helper, 11, zombie.getHealth(), "zombie health");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void skeletonArrowsCount(GameTestHelper helper) {
        Skeleton skeleton =
                spawn(helper, EntityType.SKELETON, Tier.LEATHER, Keywords.VENOMOUS, Keywords.RUIN);
        skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        skeleton.moveTo(skeleton.getX(), skeleton.getY(), skeleton.getZ() - 2);
        Mob target = target(helper);
        target.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        skeleton.performRangedAttack(target, 1);
        helper.succeedWhen(() -> {
            helper.assertTrue(target.hasEffect(MobEffects.POISON), "poisoned");
            same(helper, 6, damage(target, EquipmentSlot.MAINHAND), "sword damage");
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void blockedHitsOnlyRuinTheShield(GameTestHelper helper) {
        Mob zombie =
                spawn(
                        helper,
                        EntityType.ZOMBIE,
                        Tier.DIAMOND,
                        Keywords.VENOMOUS,
                        Keywords.FROSTBOUND,
                        Keywords.ENFEEBLING,
                        Keywords.WITHERING,
                        Keywords.LEVITATION,
                        Keywords.LEECH,
                        Keywords.CORROSIVE,
                        Keywords.RUIN);
        Mob target = target(helper);
        zombie.moveTo(zombie.getX(), zombie.getY(), zombie.getZ() + 1);
        target.setYHeadRot(0);
        target.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        target.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        target.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        target.startUsingItem(InteractionHand.OFF_HAND);
        // A shield only works after being up for a moment.
        helper.runAfterDelay(
                10,
                () -> {
                    float health = target.getHealth();
                    zombie.doHurtTarget(target);
                    TestMobs.near(helper, health, target.getHealth(), "blocked");
                    same(helper, List.of(), List.copyOf(target.getActiveEffects()), "effects");
                    same(helper, 6, damage(target, EquipmentSlot.OFFHAND), "shield damage");
                    same(helper, 0, damage(target, EquipmentSlot.MAINHAND), "sword damage");
                    same(helper, 0, damage(target, EquipmentSlot.CHEST), "armor damage");
                    helper.succeed();
                });
    }

    private static void debuffs(
            GameTestHelper helper,
            Keyword keyword,
            Holder<MobEffect> effect,
            int ticks,
            int amplifier) {
        for (EntityType<? extends Mob> type : ATTACKERS) {
            Mob mob = spawn(helper, type, Tier.LEATHER, keyword);
            Mob target = target(helper);
            hit(helper, mob, target);
            MobEffectInstance given = target.getEffect(effect);
            helper.assertTrue(given != null, keyword.id() + " from " + type);
            same(helper, ticks, given.getDuration(), keyword.id() + " duration");
            same(helper, amplifier, given.getAmplifier(), keyword.id() + " level");
            mob.discard();
            target.discard();
        }
    }

    /** Something that takes hits and can have any effect. */
    private static Mob target(GameTestHelper helper) {
        return spawn(helper, EntityType.IRON_GOLEM, Tier.NONE);
    }

    private static void hit(GameTestHelper helper, Mob mob, LivingEntity target) {
        target.invulnerableTime = 0;
        helper.assertTrue(mob.doHurtTarget(target), "the hit should land");
    }

    private static int damage(LivingEntity entity, EquipmentSlot slot) {
        return entity.getItemBySlot(slot).getDamageValue();
    }
}
