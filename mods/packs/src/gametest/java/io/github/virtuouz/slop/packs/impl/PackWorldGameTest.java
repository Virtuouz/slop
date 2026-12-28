package io.github.virtuouz.slop.packs.impl;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;

/** Packs that nobody holds. */
public final class PackWorldGameTest implements FabricGameTest {
    private static ItemStack full(PackKind kind) {
        return Party.pack(kind, new ItemStack(Items.APPLE, 40));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void dispensers(GameTestHelper helper) {
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at, Blocks.DISPENSER);
        DispenserBlockEntity dispenser = helper.getBlockEntity(at);
        dispenser.setItem(0, full(PackKind.IRON));
        helper.setBlock(at.below(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(
                10,
                () -> {
                    try (Party party = new Party(helper)) {
                        helper.assertTrue(dispenser.isEmpty(), "Still in there");
                        party.same(party.count(Items.APPLE), 40, "Apples");
                    }
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void mobs(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
            zombie.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            zombie.equipItemIfPossible(full(PackKind.IRON));
            helper.assertTrue(
                    zombie.getMainHandItem().getItem() instanceof PackItem, "Not picked up");
            helper.assertTrue(zombie.isPersistenceRequired(), "May vanish with it");
            zombie.kill();
            party.same(party.count(Items.APPLE), 40, "Apples");
        }
        helper.succeed();
    }

    /** A burnt pack spills what is in it, once. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void burning(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            var at = helper.absoluteVec(new net.minecraft.world.phys.Vec3(3, 2, 3));
            var level = helper.getLevel();
            ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, full(PackKind.IRON));
            level.addFreshEntity(item);
            item.hurt(level.damageSources().cactus(), 100);
            helper.assertTrue(item.isRemoved(), "Still there");
            party.same(party.count(Items.APPLE), 40, "Apples");

            ItemEntity coffin = new ItemEntity(level, at.x, at.y, at.z, full(PackKind.NETHERITE));
            level.addFreshEntity(coffin);
            coffin.hurt(level.damageSources().lava(), 100);
            helper.assertTrue(!coffin.isRemoved(), "A coffin burns");
        }
        helper.succeed();
    }
}
