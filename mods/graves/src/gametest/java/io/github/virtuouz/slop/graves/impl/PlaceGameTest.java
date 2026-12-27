package io.github.virtuouz.slop.graves.impl;

import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Where graves stand. */
public final class PlaceGameTest implements FabricGameTest {
    private static void stands(Party party, Vec3 death, double y, String what) {
        Vec3 pos = Places.find(party.level, party.at(death.x, death.y, death.z), null, List.of());
        Vec3 should = party.at(4.5, y, 4.5);
        party.helper.assertTrue(
                pos.distanceTo(should) < 0.01, what + ": at " + pos + " instead of " + should);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onTheFirstGroundBelow(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            stands(party, new Vec3(4.3, 7, 4.8), 2, "From the air");
            stands(party, new Vec3(4.3, 2, 4.8), 2, "Standing");
            helper.setBlock(4, 2, 4, Blocks.STONE_SLAB);
            stands(party, new Vec3(4.3, 7, 4.8), 2.5, "From the air on a slab");
            stands(party, new Vec3(4.3, 2.5, 4.8), 2.5, "On a slab");
            helper.setBlock(4, 2, 4, Blocks.POWDER_SNOW);
            stands(party, new Vec3(4.3, 7, 4.8), 3, "Over powder snow");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void neverInsideBlocks(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            for (BlockPos pos : BlockPos.betweenClosed(3, 2, 3, 5, 3, 5)) {
                helper.setBlock(pos, Blocks.SAND);
            }
            Vec3 pos = Places.find(party.level, party.at(4.5, 2, 4.5), null, List.of());
            helper.assertTrue(
                    party.level.getBlockState(BlockPos.containing(pos)).isAir()
                            && Places.isGround(party.level, pos),
                    "In " + party.level.getBlockState(BlockPos.containing(pos)));
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aboveLava(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            for (int x = 1; x < 7; x++) {
                for (int z = 1; z < 7; z++) {
                    boolean rim = x == 1 || x == 6 || z == 1 || z == 6;
                    for (int y = 2; y < 4; y++) {
                        helper.setBlock(x, y, z, rim ? Blocks.STONE : Blocks.LAVA);
                    }
                }
            }
            stands(party, new Vec3(4.3, 2.2, 4.8), 4, "Sunk in lava");
            stands(party, new Vec3(4.3, 7, 4.8), 4, "Fallen towards lava");
            Vec3 firm = Places.firm(party.level, party.at(4.5, 4, 4.5));
            helper.assertTrue(
                    Places.isGround(party.level, firm),
                    "Items would fall into the lava at " + firm);
        }
        helper.succeed();
    }

    private static ServerLevel end(GameTestHelper helper) {
        ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        end.getChunk(BlockPos.containing(2000, 60, 2000));
        return end;
    }

    /** A small island in the void of the End, away from its real ones. */
    private static void island(ServerLevel end, int from, int to, BlockState state) {
        for (int x = from; x <= to; x++) {
            for (int z = 2000; z < 2008; z++) {
                end.setBlock(new BlockPos(x, 60, z), state, Block.UPDATE_CLIENTS);
            }
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void overTheVoidAndWhereABossBreaksTheGround(GameTestHelper helper) {
        ServerLevel end = end(helper);
        for (int x = 1990; x < 2012; x++) {
            for (int z = 1990; z < 2012; z++) {
                for (int y = 0; y < 120; y++) {
                    end.setBlock(
                            new BlockPos(x, y, z),
                            Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                }
            }
        }
        island(end, 2000, 2007, Blocks.END_STONE.defaultBlockState());
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4, 4);
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 40));
            player.teleportTo(end, 2001.5, 61, 2004.5, 0, 0);
            player.setOnGround(true);
            Ground.look(player);
            player.setOnGround(false);
            player.setPos(2001.5, -90, 1995.5);
            Ground.look(player);
            Party.die(player);
            GraveRecord grave = party.grave(player);
            Vec3 stood = new Vec3(2001.5, 61, 2004.5);
            helper.assertTrue(
                    grave.pos().distanceTo(stood) < 0.01, "At " + grave.pos() + " after the void");
            party.is(Party.in(grave, Items.DIAMOND), 40, "Diamonds");

            // Half of the island breaks away.
            island(end, 2000, 2004, Blocks.AIR.defaultBlockState());
            GraveKeeper.look(party.store(), end, grave.id());
            Vec3 moved = party.grave(player).pos();
            helper.assertTrue(
                    Places.isGround(end, moved) && moved.closerThan(stood, 6),
                    "It hangs in the air at " + moved);

            // All of it does.
            island(end, 2000, 2007, Blocks.AIR.defaultBlockState());
            GraveKeeper.look(party.store(), end, grave.id());
            helper.assertTrue(
                    party.grave(player).pos().equals(moved), "It left for " + party.grave(player));
            helper.assertTrue(party.store().bodies().isShown(grave.id()), "Nothing to click");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void outOfWhatIsBuiltOverIt(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(4.5, 4.5);
            player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 40));
            Party.die(player);
            GraveRecord grave = party.grave(player);
            helper.setBlock(4, 2, 4, Blocks.STONE);
            GraveKeeper.look(party.store(), party.level, grave.id());
            Vec3 pos = party.grave(player).pos();
            helper.assertTrue(
                    !pos.equals(grave.pos())
                            && party.level.getBlockState(BlockPos.containing(pos)).isAir(),
                    "Still in the stone");
            player = party.respawn(player);
            party.use(player, party.grave(player));
            party.is(Party.on(player, Items.DIAMOND), 40, "Diamonds");
        }
        helper.succeed();
    }
}
