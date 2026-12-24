package io.github.virtuouz.slop.bosses.test;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.placed.PlacedBlocks;
import io.github.virtuouz.slop.bosses.reset.ArenaArea;
import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.bosses.reset.ResetMode;
import io.github.virtuouz.slop.bosses.reset.ResetReport;
import io.github.virtuouz.slop.bosses.reset.Sweep;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What a reset removes and what it leaves. Each in a batch of its own: one reset at a time. */
public final class ResetGameTest implements FabricGameTest {
    private static BlockState half(BlockState state, DoubleBlockHalf half) {
        return state.setValue(DoorBlock.HALF, half);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "reset_things", timeoutTicks = 400)
    public void everythingBuiltGoesWithoutLeftovers(GameTestHelper helper) {
        Scene scene = new Scene(helper, 100);
        ServerLevel level = scene.level;
        ArenaArea area = Arena.area(scene);
        BlockPos base = scene.floor.above();
        List<BlockPos> built = new ArrayList<>();
        java.util.function.BiConsumer<BlockPos, BlockState> put =
                (pos, state) -> {
                    Arena.set(level, pos, state);
                    built.add(pos);
                };
        BlockState door = Blocks.OAK_DOOR.defaultBlockState();
        put.accept(base, half(door, DoubleBlockHalf.LOWER));
        put.accept(base.above(), half(door, DoubleBlockHalf.UPPER));
        BlockState plant = Blocks.SUNFLOWER.defaultBlockState();
        put.accept(base.east(2), plant.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER));
        put.accept(
                base.east(2).above(), plant.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
        BlockState bed =
                Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST);
        put.accept(base.south(2), bed.setValue(BedBlock.PART, BedPart.FOOT));
        put.accept(base.south(2).east(), bed.setValue(BedBlock.PART, BedPart.HEAD));
        put.accept(
                base.north(3),
                Blocks.PISTON
                        .defaultBlockState()
                        .setValue(PistonBaseBlock.FACING, Direction.UP)
                        .setValue(PistonBaseBlock.EXTENDED, true));
        put.accept(
                base.north(3).above(),
                Blocks.PISTON_HEAD
                        .defaultBlockState()
                        .setValue(PistonHeadBlock.FACING, Direction.UP));
        put.accept(base.west(3), Blocks.STONE.defaultBlockState());
        put.accept(base.west(3).above(), Blocks.TORCH.defaultBlockState());
        put.accept(base.west(4), Blocks.SAND.defaultBlockState());
        put.accept(base.west(6), Blocks.WATER.defaultBlockState());
        put.accept(base.west(7), Blocks.NETHER_PORTAL.defaultBlockState());
        put.accept(base.west(8), Blocks.REDSTONE_WIRE.defaultBlockState());
        // Or the piston would pull its head back in.
        put.accept(base.north(3).west(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        put.accept(base.west(9), Blocks.RAIL.defaultBlockState());
        Arena.fill(
                level,
                base.north(6),
                Blocks.CHEST.defaultBlockState(),
                new ItemStack(Items.DIAMOND, 2));
        Arena.fill(
                level,
                base.north(8),
                Blocks.BARREL.defaultBlockState(),
                new ItemStack(Items.EMERALD));
        Arena.set(level, base.north(10), Blocks.SHULKER_BOX.defaultBlockState());
        ((ShulkerBoxBlockEntity) level.getBlockEntity(base.north(10)))
                .setItem(0, new ItemStack(Items.GOLD_INGOT, 5));
        built.add(base.north(6));
        built.add(base.north(8));
        built.add(base.north(10));
        put.accept(base.north(12), Blocks.LECTERN.defaultBlockState());
        ((LecternBlockEntity) level.getBlockEntity(base.north(12)))
                .setBook(new ItemStack(Items.WRITABLE_BOOK));
        put.accept(base.north(14), Blocks.CAMPFIRE.defaultBlockState());

        ArmorStand stand = EntityType.ARMOR_STAND.create(level);
        stand.moveTo(base.getX() + 4.5, base.getY(), base.getZ() + 4.5);
        stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        level.addFreshEntity(stand);
        put.accept(base.east(6).above(), Blocks.STONE.defaultBlockState());
        ItemFrame frame = new ItemFrame(level, base.east(6).above().south(), Direction.SOUTH);
        frame.setItem(new ItemStack(Items.NETHER_STAR), false);
        level.addFreshEntity(frame);
        MinecartChest cart = EntityType.CHEST_MINECART.create(level);
        cart.moveTo(base.getX() + 6.5, base.getY(), base.getZ() + 6.5);
        cart.setItem(3, new ItemStack(Items.LAPIS_LAZULI, 7));
        level.addFreshEntity(cart);
        Entity crystal = EntityType.END_CRYSTAL.create(level);
        crystal.moveTo(base.getX() - 5.5, base.getY(), base.getZ() + 5.5);
        level.addFreshEntity(crystal);

        // A double chest goes as one, and at the edge stays as one.
        BlockState chest = Blocks.CHEST.defaultBlockState();
        BlockState left = chest.setValue(ChestBlock.TYPE, ChestType.LEFT);
        BlockState right = chest.setValue(ChestBlock.TYPE, ChestType.RIGHT);
        BlockPos pair = base.north(16);
        Arena.fill(level, pair, left, new ItemStack(Items.COAL));
        Arena.fill(level, pair.east(), right, new ItemStack(Items.COAL));
        built.add(pair);
        built.add(pair.east());
        BlockPos cut = base.west(Arena.RADIUS);
        Arena.set(level, cut, right);
        Arena.set(level, cut.west(), left);

        // A door that reaches past the edge stays whole, as does what is outside.
        BlockPos edge = base.east(Arena.RADIUS);
        BlockState outward =
                Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.EAST);
        Arena.set(level, edge, outward.setValue(BedBlock.PART, BedPart.FOOT));
        Arena.set(level, edge.east(), outward.setValue(BedBlock.PART, BedPart.HEAD));
        Arena.set(level, base.south(Arena.RADIUS + 2), Blocks.STONE.defaultBlockState());

        ResetReport[] preview = new ResetReport[1];
        boolean[] untouched = new boolean[1];
        scene.after(
                5,
                () ->
                        Arena.reset(
                                scene,
                                area,
                                null,
                                counted -> {
                                    // Checked later: a throw in here would stop the server.
                                    preview[0] = counted;
                                    untouched[0] = !level.getBlockState(base).isAir();
                                }));
        Arena.whenDone(
                helper,
                level,
                () -> {
                    // The water has flowed by then, so it is counted apart.
                    long water =
                            preview[0].blocks().get(ResourceLocation.withDefaultNamespace("water"));
                    scene.check(
                            preview[0].blockCount() - water == built.size() - 1,
                            "Counted " + preview[0].blocks() + " of " + built.size());
                    scene.check(preview[0].entityCount() == 4, "" + preview[0].entities());
                    // Four chests or barrels of 27, the box, book, helmet, star and lapis.
                    scene.check(preview[0].stacks() == 113, "Stacks " + preview[0].stacks());
                    scene.check(untouched[0], "A preview changes nothing");
                    built.forEach(pos ->
                            scene.check(
                                    level.getBlockState(pos).isAir(),
                                    pos.subtract(base) + " " + level.getBlockState(pos)));
                    scene.check(level.getBlockState(edge).is(Blocks.RED_BED), "Half a bed");
                    scene.check(
                            level.getBlockState(cut).is(Blocks.CHEST)
                                    && level.getBlockState(cut.west()).is(Blocks.CHEST),
                            "Half a double chest");
                    scene.check(Arena.dropped(level, base, 30, Items.COAL) == 54, "Double");
                    scene.check(level.getBlockState(edge.east()).is(Blocks.RED_BED), "Outside");
                    scene.check(
                            level.getBlockState(base.south(Arena.RADIUS + 2)).is(Blocks.STONE),
                            "Outside the area");
                    scene.check(level.getBlockState(scene.floor).is(Blocks.BEDROCK), "The floor");
                    AABB all = new AABB(base).inflate(Arena.RADIUS);
                    scene.check(
                            level.getEntitiesOfClass(ArmorStand.class, all).isEmpty()
                                    && level.getEntitiesOfClass(ItemFrame.class, all).isEmpty()
                                    && level.getEntitiesOfClass(MinecartChest.class, all).isEmpty(),
                            "Entities are gone");
                    scene.check(Arena.dropped(level, base, 30, Items.DIAMOND) == 54, "Chest");
                    scene.check(Arena.dropped(level, base, 30, Items.EMERALD) == 27, "Barrel");
                    scene.check(Arena.dropped(level, base, 30, Items.SHULKER_BOX) == 1, "Box");
                    scene.check(Arena.dropped(level, base, 30, Items.GOLD_INGOT) == 0, "Box keeps");
                    scene.check(Arena.dropped(level, base, 30, Items.WRITABLE_BOOK) == 1, "Book");
                    scene.check(Arena.dropped(level, base, 30, Items.IRON_HELMET) == 1, "Helmet");
                    scene.check(Arena.dropped(level, base, 30, Items.NETHER_STAR) == 1, "Frame");
                    scene.check(Arena.dropped(level, base, 30, Items.LAPIS_LAZULI) == 7, "Cart");
                    // Nothing broke on the way, so only contents lie around.
                    for (var item :
                            List.of(
                                    Items.OAK_DOOR,
                                    Items.RED_BED,
                                    Items.PISTON,
                                    Items.CHEST,
                                    Items.TORCH,
                                    Items.SUNFLOWER,
                                    Items.ITEM_FRAME,
                                    Items.ARMOR_STAND,
                                    Items.CHEST_MINECART,
                                    Items.REDSTONE)) {
                        scene.check(Arena.dropped(level, base, 30, item) == 0, "Dropped " + item);
                    }
                    scene.end();
                });
    }

    /** More than one tick's share of items, and a restart between them. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "reset_restart", timeoutTicks = 400)
    public void aRestartGoesOnAndNothingDropsTwice(GameTestHelper helper) {
        Scene scene = new Scene(helper, 101);
        ServerLevel level = scene.level;
        ArenaArea area = Arena.area(scene);
        BlockPos base = scene.floor.above();
        for (int i = 0; i < 6; i++) {
            Arena.fill(
                    level,
                    base.east(i * 2),
                    Blocks.CHEST.defaultBlockState(),
                    new ItemStack(Items.DIAMOND, 64));
        }
        int[] restarts = new int[1];
        scene.after(5, () -> Arena.reset(scene, area, null, counted -> {}));
        helper.onEachTick(() -> {
            // While some of the 162 stacks are out and some still in.
            ArenaReset.progress(level)
                    .ifPresent(progress -> {
                        if (progress.stacks() > 0 && progress.stacks() < 162 && restarts[0] < 3) {
                            restarts[0]++;
                            Arena.restart(level);
                            scene.check(
                                    ArenaReset.progress(level).orElseThrow().stacks()
                                            == progress.stacks(),
                                    "Counts are kept");
                        }
                    });
        });
        Arena.whenDone(
                helper,
                level,
                () -> {
                    scene.check(restarts[0] == 3, "Restarts " + restarts[0]);
                    for (int i = 0; i < 6; i++) {
                        scene.check(level.getBlockState(base.east(i * 2)).isAir(), "Chest " + i);
                    }
                    int diamonds = Arena.dropped(level, base, 30, Items.DIAMOND);
                    scene.check(diamonds == 162 * 64, "Diamonds " + diamonds);
                    scene.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "reset_recorded", timeoutTicks = 200)
    public void recordedOnlyLeavesWhatNobodyWasSeenPlacing(GameTestHelper helper) {
        Scene scene = new Scene(helper, 102);
        ServerLevel level = scene.level;
        BlockPos seen = scene.floor.above();
        BlockPos unseen = seen.east(3);
        PlacedBlocks.placing(() -> level.setBlockAndUpdate(seen, Blocks.STONE.defaultBlockState()));
        level.setBlockAndUpdate(unseen, Blocks.STONE.defaultBlockState());
        long[] counted = new long[1];
        scene.after(
                5,
                () ->
                        Arena.reset(
                                scene,
                                Arena.area(scene),
                                ResetMode.RECORDED,
                                report -> counted[0] = report.blockCount()));
        Arena.whenDone(
                helper,
                level,
                () -> {
                    scene.check(counted[0] == 1, "Counted " + counted[0]);
                    scene.check(level.getBlockState(seen).isAir(), "Recorded");
                    scene.check(level.getBlockState(unseen).is(Blocks.STONE), "Unrecorded");
                    scene.end();
                });
    }

    /** Tens of thousands of blocks, at the default time per tick. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "reset_time", timeoutTicks = 2000)
    public void aBigBuildGoesAFewMillisecondsATick(GameTestHelper helper) {
        Scene scene = new Scene(helper, 103);
        ServerLevel level = scene.level;
        BlockPos from = scene.floor.offset(-14, 1, -14);
        BlockState[] kinds = {
            Blocks.STONE.defaultBlockState(),
            Blocks.GLOWSTONE.defaultBlockState(),
            Blocks.GLASS.defaultBlockState(),
            Blocks.OAK_PLANKS.defaultBlockState()
        };
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(from, from.offset(27, 49, 27))) {
            Arena.set(level, pos, kinds[count++ % kinds.length]);
        }
        int built = count;
        List<ResetReport> last = new ArrayList<>();
        float[] worstServerTick = new float[1];
        scene.after(5, () -> Arena.reset(scene, Arena.area(scene), null, preview -> {}));
        helper.onEachTick(() ->
                ArenaReset.progress(level)
                        .ifPresent(progress -> {
                            last.add(progress);
                            worstServerTick[0] =
                                    Math.max(
                                            worstServerTick[0],
                                            level.getServer().getCurrentSmoothedTickTime());
                        }));
        Arena.whenDone(
                helper,
                level,
                () -> {
                    ResetReport report = last.get(last.size() - 1);
                    double longest = report.maxTickNanos() / 1_000_000.0;
                    double typical = typicalShare(last);
                    SlopBosses.LOGGER.info(
                            "MEASURED reset of {} blocks: {} ticks, typical share {} ms,"
                                    + " longest share {} ms,"
                                    + " smoothed server tick up to {} ms",
                            built,
                            report.ticks(),
                            typical,
                            longest,
                            worstServerTick[0]);
                    for (BlockPos pos : BlockPos.betweenClosed(from, from.offset(27, 49, 27))) {
                        scene.check(level.getBlockState(pos).isAir(), "Left at " + pos);
                    }
                    scene.check(report.ticks() > 5, "Spread over ticks: " + report.ticks());
                    // 3 ms, one piece over it, and room for a busy machine. The longest share is
                    // only logged: a pause of the machine can fall into any of them.
                    scene.check(typical < 8, "A share typically took " + typical + " ms");
                    scene.end();
                });
    }

    /** The median of the shares, in milliseconds. */
    private static double typicalShare(List<ResetReport> progress) {
        List<Long> shares = new ArrayList<>();
        int ticks = 0;
        long nanos = 0;
        for (ResetReport report : progress) {
            if (report.ticks() > ticks) {
                shares.add((report.totalNanos() - nanos) / (report.ticks() - ticks));
                ticks = report.ticks();
                nanos = report.totalNanos();
            }
        }
        shares.sort(null);
        return shares.get(shares.size() / 2) / 1_000_000.0;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "reset_files")
    public void filesWithMistakesAreRefused(GameTestHelper helper) {
        String good =
                """
                {"dimension": "minecraft:the_end", "center": [0, 0], "radius": 8, "min_y": 0,
                 "max_y": 9, "belongs": [{"blocks": ["minecraft:end_stone"],
                 "where": {"type": "slop_bosses:box", "from": [0, 0, 0], "to": [1, 1, 1]}}],
                 "removes_entities": [], "belonging_entities": []}
                """;
        ArenaArea.parse(SlopBosses.id("good"), JsonParser.parseString(good));
        String[][] mistakes = {
            {"\"radius\"", "\"raduis\""},
            {"\"radius\": 8", "\"radius\": 8.5"},
            {"\"radius\": 8", "\"radius\": 100000"},
            {"\"max_y\": 9", "\"max_y\": -1"},
            {"minecraft:end_stone", "minecraft:end_ston"},
            {"\"where\"", "\"wher\""},
            {"slop_bosses:box", "slop_bosses:bocks"},
            {"\"to\": [1, 1, 1]", "\"to\": [1, 1]"},
            {"\"to\": [1, 1, 1]", "\"to\": [1, 1, 1], \"extra\": 1"},
            {"\"removes_entities\": []", "\"removes_entities\": [\"minecraft:pantings\"]"},
            {", \"belonging_entities\": []", ""},
        };
        for (String[] mistake : mistakes) {
            String bad = good.replace(mistake[0], mistake[1]);
            helper.assertTrue(!bad.equals(good), "No change: " + mistake[0]);
            try {
                ArenaArea.parse(SlopBosses.id("bad"), JsonParser.parseString(bad));
                helper.fail("Accepted " + mistake[1]);
            } catch (JsonParseException expected) {
                // Refused.
            }
        }
        // A tag is only known in a world, so it is refused when asked for.
        ArenaArea tag =
                ArenaArea.parse(
                        SlopBosses.id("tag"),
                        JsonParser.parseString(
                                good.replace("minecraft:end_stone", "#minecraft:no_such_tag")));
        try {
            ArenaReset.preview(
                    helper.getLevel().getServer().getLevel(Level.END), tag, null, done -> {});
            helper.fail("Accepted an unknown tag");
        } catch (JsonParseException expected) {
            // Refused.
        }
        helper.assertTrue(
                ArenaReset.start(
                                helper.getLevel(),
                                SlopBosses.id("no_such_area"),
                                new Sweep(List.of(Vec3.ZERO), 0))
                        .isPresent(),
                "An unknown area");
        helper.succeed();
    }
}
