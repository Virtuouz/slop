package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mixin.CreeperAccessor;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRequest;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class UndeadKeywordsGameTest implements FabricGameTest {
    // Above the other tests, so the blast and the cloud can't reach them.
    private static final int HIGH = 60;

    @GameTest(template = EMPTY_STRUCTURE)
    public void rottingAndHordeOnOneZombie(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        Zombie zombie =
                spawn(
                        helper,
                        EntityType.ZOMBIE,
                        Tier.IRON,
                        Keywords.ROTTING,
                        Keywords.HORDE,
                        Keywords.VENOMOUS);
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS.south(2));

        helper.assertTrue(zombie.doHurtTarget(cow), "the zombie should hit");
        effect(helper, cow, MobEffects.HUNGER, 1, 120);
        effect(helper, cow, MobEffects.CONFUSION, 1, 120);
        effect(helper, cow, MobEffects.POISON, 1, 100);

        // Nobody to fight, so nothing is called and the cooldown isn't used.
        zombie.hurt(helper.getLevel().damageSources().generic(), 1);
        same(helper, 0, Summons.of(zombie).size(), "called without an attacker");

        zombie.invulnerableTime = 0;
        zombie.hurt(helper.getLevel().damageSources().mobAttack(cow), 1);
        List<Mob> called = Summons.of(zombie);
        same(helper, 2, called.size(), "called");
        for (Mob mob : called) {
            same(helper, EntityType.ZOMBIE, mob.getType(), "called type");
            helper.assertTrue(mob.getTarget() == cow, "goes after the attacker");
        }

        zombie.invulnerableTime = 0;
        zombie.hurt(helper.getLevel().damageSources().mobAttack(cow), 1);
        same(helper, 2, Summons.of(zombie).size(), "called during the cooldown");

        for (Mob mob : called) {
            Entity vehicle = mob.getVehicle(); // a baby may come riding a chicken
            mob.discard();
            if (vehicle != null) {
                vehicle.discard();
            }
        }
        zombie.discard();
        cow.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void hexedAndFrostArrows(GameTestHelper helper) {
        Skeleton skeleton =
                spawn(
                        helper,
                        EntityType.SKELETON,
                        Tier.IRON,
                        Keywords.HEXED,
                        Keywords.FROST,
                        Keywords.VENOMOUS);
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS.south(3));
        Arrow arrow = new Arrow(helper.getLevel(), skeleton, new ItemStack(Items.ARROW), null);
        Vec3 aim = cow.getBoundingBox().getCenter().subtract(arrow.position());
        arrow.shoot(aim.x, aim.y, aim.z, 1.6F, 0);
        helper.getLevel().addFreshEntity(arrow);
        helper.succeedWhen(() -> {
            effect(helper, cow, MobEffects.WEAKNESS, 1, 0);
            effect(helper, cow, MobEffects.MOVEMENT_SLOWDOWN, 2, 0);
            effect(helper, cow, MobEffects.POISON, 1, 0);
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void unstableShortensTheFuseOnce(GameTestHelper helper) {
        Creeper creeper =
                spawn(helper, EntityType.CREEPER, Tier.GOLD, Keywords.UNSTABLE, Keywords.SWIFT);
        same(helper, 18, fuse(creeper), "fuse");
        AffixedMobs.assign(creeper, Tier.LEATHER, List.of(Keywords.UNSTABLE), false);
        same(helper, 18, fuse(creeper), "fuse after reassigning");

        CompoundTag saved = new CompoundTag();
        helper.assertTrue(creeper.save(saved), "creeper should save");
        creeper.discard();
        Creeper loaded = (Creeper) EntityType.loadEntityRecursive(saved, helper.getLevel(), e -> e);
        same(helper, 18, fuse(loaded), "fuse after loading");

        Creeper boss = spawn(helper, EntityType.CREEPER, Tier.NETHERITE, Keywords.UNSTABLE);
        same(helper, 30, fuse(boss), "miniboss fuse");
        boss.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void miasmaLeavesAPoisonCloud(GameTestHelper helper) {
        Creeper creeper =
                spawn(
                        helper,
                        EntityType.CREEPER,
                        Tier.IRON,
                        Keywords.MIASMA,
                        Keywords.UNSTABLE,
                        Keywords.SWIFT);
        creeper.setPos(creeper.position().add(0, HIGH, 0));
        creeper.ignite();
        Vec3 center = creeper.position();
        helper.runAtTickTime(
                30,
                () -> {
                    helper.assertTrue(creeper.isRemoved(), "should have blown up");
                    List<AreaEffectCloud> clouds = clouds(helper, center);
                    same(helper, 1, clouds.size(), "clouds");
                    AreaEffectCloud cloud = clouds.getFirst();
                    same(helper, 3F, cloud.getRadius(), "radius");
                    same(helper, 160, cloud.getDuration(), "duration");
                    helper.assertTrue(cloud.getOwner() == creeper, "owner");
                    Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS);
                    cow.setNoGravity(true); // there is nothing to stand on up here
                    cow.setPos(center);
                    helper.runAfterDelay(
                            30,
                            () -> {
                                effect(helper, cow, MobEffects.POISON, 1, 0);
                                same(helper, 3F, cloud.getRadius(), "radius after use");
                                cow.discard();
                                cloud.discard();
                                helper.succeed();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void miasmaNeedsABlast(GameTestHelper helper) {
        Creeper creeper = spawn(helper, EntityType.CREEPER, Tier.LEATHER, Keywords.MIASMA);
        Vec3 center = creeper.position();
        creeper.kill();
        helper.runAtTickTime(
                5,
                () -> {
                    same(helper, 0, clouds(helper, center).size(), "clouds");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void undeadKeywordsOnlyFitTheirMob(GameTestHelper helper) {
        fits(helper, EntityType.ZOMBIE, EntityType.HUSK, "rotting", "horde");
        fits(helper, EntityType.SKELETON, EntityType.STRAY, "hexed", "frost");
        fits(helper, EntityType.CREEPER, EntityType.SPIDER, "unstable", "miasma");
        helper.succeed();
    }

    private static void fits(
            GameTestHelper helper, EntityType<?> right, EntityType<?> wrong, String... words) {
        for (String word : words) {
            helper.assertTrue(parses(right, word), word + " on " + right.toShortString());
            helper.assertFalse(parses(wrong, word), word + " on " + wrong.toShortString());
        }
    }

    private static boolean parses(EntityType<?> type, String word) {
        try {
            AffixRequest.parse(EntityType.getKey(type), word);
            return true;
        } catch (AffixRequest.InvalidRequestException e) {
            return false;
        }
    }

    private static int fuse(Creeper creeper) {
        return ((CreeperAccessor) creeper).slop_mob_affixes$getFuse();
    }

    private static List<AreaEffectCloud> clouds(GameTestHelper helper, Vec3 center) {
        return helper.getLevel()
                .getEntitiesOfClass(AreaEffectCloud.class, new AABB(center, center).inflate(3));
    }

    /** A tick count of 0 means any duration. */
    private static void effect(
            GameTestHelper helper, Mob mob, Holder<MobEffect> effect, int level, int ticks) {
        MobEffectInstance instance = mob.getEffect(effect);
        helper.assertTrue(instance != null, effect.getRegisteredName() + " missing");
        same(helper, level, instance.getAmplifier() + 1, effect.getRegisteredName() + " level");
        if (ticks > 0) {
            same(helper, ticks, instance.getDuration(), effect.getRegisteredName() + " time");
        }
    }
}
