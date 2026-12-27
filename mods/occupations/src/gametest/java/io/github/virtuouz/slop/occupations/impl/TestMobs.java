package io.github.virtuouz.slop.occupations.impl;

import io.github.virtuouz.slop.occupations.SlopOccupations;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

final class TestMobs {
    static final ResourceLocation GUARD = SlopOccupations.id("guard");
    static final ResourceLocation MARKSMAN = SlopOccupations.id("marksman");
    static final ResourceLocation GRAVEDIGGER = test("gravedigger");
    static final ResourceLocation ANYBODY = test("anybody");
    static final Vec3 MIDDLE = new Vec3(4, 2, 4);

    private TestMobs() {}

    static ResourceLocation test(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_occupations_test", path);
    }

    /** Grown up and safe from the Overworld, with the game's own gear, but not in the world yet. */
    static <T extends Mob> T create(
            GameTestHelper helper, EntityType<T> type, MobSpawnType reason, Vec3 pos) {
        ServerLevel level = helper.getLevel();
        T mob = type.create(level);
        mob.moveTo(helper.absoluteVec(pos));
        mob.finalizeSpawn(
                level, level.getCurrentDifficultyAt(mob.blockPosition()), reason, null);
        mob.setBaby(false);
        mob.setPersistenceRequired();
        if (mob instanceof AbstractPiglin piglin) {
            piglin.setImmuneToZombification(true);
        }
        return mob;
    }

    static <T extends Mob> T spawn(
            GameTestHelper helper, EntityType<T> type, MobSpawnType reason, Vec3 pos) {
        T mob = create(helper, type, reason, pos);
        helper.getLevel().addFreshEntity(mob);
        return mob;
    }

    /** One that nobody gave an occupation, with nothing on it. */
    static <T extends Mob> T plain(GameTestHelper helper, EntityType<T> type) {
        return plain(helper, type, MIDDLE);
    }

    static <T extends Mob> T plain(GameTestHelper helper, EntityType<T> type, Vec3 pos) {
        T mob = create(helper, type, MobSpawnType.COMMAND, pos);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            mob.setItemSlot(slot, ItemStack.EMPTY);
        }
        helper.getLevel().addFreshEntity(mob);
        return mob;
    }

    static <T extends Mob> T with(
            GameTestHelper helper, EntityType<T> type, ResourceLocation occupation, Vec3 pos) {
        T mob = plain(helper, type, pos);
        helper.assertTrue(Occupied.give(mob, occupation), type + " should become " + occupation);
        return mob;
    }

    static <T extends Mob> T with(
            GameTestHelper helper, EntityType<T> type, ResourceLocation occupation) {
        return with(helper, type, occupation, MIDDLE);
    }

    /** Takes it out of the world and brings it back from what was saved. */
    static Mob reload(GameTestHelper helper, Mob mob) {
        CompoundTag saved = new CompoundTag();
        helper.assertTrue(mob.save(saved), "It should save");
        return load(helper, mob, saved);
    }

    static Mob load(GameTestHelper helper, Mob mob, CompoundTag saved) {
        ServerLevel level = helper.getLevel();
        mob.discard();
        Mob loaded =
                (Mob) EntityType.loadEntityRecursive(saved, level, entity -> entity);
        level.addWithUUID(loaded);
        return loaded;
    }

    /** Where nothing else sees anything of this test. */
    static void walls(GameTestHelper helper, int height) {
        for (int y = 1; y <= height; y++) {
            for (int i = 0; i < 8; i++) {
                for (BlockPos pos :
                        new BlockPos[] {
                            new BlockPos(i, y, 0),
                            new BlockPos(i, y, 7),
                            new BlockPos(0, y, i),
                            new BlockPos(7, y, i)
                        }) {
                    helper.getLevel()
                            .setBlockAndUpdate(
                                    helper.absolutePos(pos),
                                    Blocks.STONE
                                            .defaultBlockState());
                }
            }
        }
    }
}
