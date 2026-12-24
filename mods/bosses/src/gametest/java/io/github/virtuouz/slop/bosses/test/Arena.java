package io.github.virtuouz.slop.bosses.test;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.reset.ArenaArea;
import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.bosses.reset.ResetMode;
import io.github.virtuouz.slop.bosses.reset.ResetReport;
import io.github.virtuouz.slop.bosses.reset.ResetSaved;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.phys.AABB;

/** What the reset tests share: an area on a {@link Scene}'s floor, and building on it. */
final class Arena {
    static final int RADIUS = 20;

    private Arena() {}

    /** Around the scene's floor, which alone belongs to it. */
    static ArenaArea area(Scene scene) {
        BlockPos floor = scene.floor;
        String json =
                """
                {"dimension": "minecraft:overworld", "center": [%d, %d], "radius": %d,
                 "min_y": %d, "max_y": %d,
                 "belongs": [{"blocks": ["minecraft:bedrock"]}],
                 "removes_entities": ["minecraft:armor_stand", "minecraft:item_frame",
                  "minecraft:painting", "minecraft:chest_minecart", "minecraft:boat",
                  "minecraft:end_crystal"],
                 "belonging_entities": []}
                """
                        .formatted(
                                floor.getX(),
                                floor.getZ(),
                                RADIUS,
                                floor.getY(),
                                floor.getY() + 60);
        return ArenaArea.parse(SlopBosses.id("test"), JsonParser.parseString(json));
    }

    /** Previews and then starts, as an operator does. */
    static void reset(Scene scene, ArenaArea area, ResetMode mode, Consumer<ResetReport> counted) {
        ArenaReset.preview(
                scene.level,
                area,
                mode,
                preview -> {
                    counted.accept(preview.report());
                    preview.start(ArenaReset.centre(area))
                            .ifPresent(reason -> {
                                throw new AssertionError(reason);
                            });
                });
    }

    /** What a restart does to a running reset: written to disk, and read from there. */
    static void restart(ServerLevel level) {
        try {
            Path folder = Files.createTempDirectory("slop-reset");
            ResetSaved running = ResetSaved.get(level);
            running.setDirty();
            DimensionDataStorage out = storage(level, folder);
            out.set(ResetSaved.NAME, running);
            out.save();
            level.getDataStorage()
                    .set(
                            ResetSaved.NAME,
                            storage(level, folder)
                                    .computeIfAbsent(ResetSaved.factory(level), ResetSaved.NAME));
            Files.delete(folder.resolve(ResetSaved.NAME + ".dat"));
            Files.delete(folder);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static DimensionDataStorage storage(ServerLevel level, Path folder) {
        return new DimensionDataStorage(
                folder.toFile(), level.getServer().getFixerUpper(), level.registryAccess());
    }

    static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    static void fill(ServerLevel level, BlockPos pos, BlockState state, ItemStack held) {
        set(level, pos, state);
        Container container = (Container) level.getBlockEntity(pos);
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            container.setItem(slot, held.copy());
        }
        container.setChanged();
    }

    static int dropped(ServerLevel level, BlockPos around, int reach, Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(around).inflate(reach)).stream()
                .filter(entity -> entity.getItem().is(item))
                .mapToInt(entity -> entity.getItem().getCount())
                .sum();
    }

    /** Runs the step once there is no reset left in the level. */
    static void whenDone(GameTestHelper helper, ServerLevel level, Runnable step) {
        boolean[] started = new boolean[1];
        boolean[] done = new boolean[1];
        helper.onEachTick(() -> {
            if (ArenaReset.isRunning(level)) {
                started[0] = true;
            } else if (started[0] && !done[0]) {
                done[0] = true;
                step.run();
            }
        });
    }
}
