package io.github.virtuouz.slop.bosses.test;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import io.github.virtuouz.slop.core.api.scene.SceneRun;
import io.github.virtuouz.slop.core.api.scene.SceneStorage;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.phys.AABB;

/** The old keys and values are independent of the code that writes them today. */
public final class OldSceneGameTest implements FabricGameTest {
    private static final String KEY = "slop_bosses_scenes";

    @GameTest(template = EMPTY_STRUCTURE, batch = "old_scene")
    public void anOldWorldContinuesItsScene(GameTestHelper helper)
            throws IOException, CommandSyntaxException {
        Scene scene = new Scene(helper, 129);
        ServerLevel level = scene.level;
        Boss boss = scene.still("placeholder", 2, 0);
        checkBlocks(scene);
        SceneStorage previous = SceneStorage.of(level, level.getDataStorage());
        level.getDataStorage().set(KEY, read(scene, boss));
        SceneRun run = Scenes.running(level).getFirst();
        scene.check(run.id().toString().equals("slop_bosses:old"), "Scene id");
        scene.check(run.clock() == 20, "Back to the safe step");
        scene.check(run.placed("star").orElseThrow().equals(boss.getUUID()), "Same boss");
        scene.after(
                10,
                () -> {
                    scene.check(boss.animation().equals("weak"), "Next step ran on the saved boss");
                    scene.check(
                            level.getEntitiesOfClass(Boss.class, new AABB(scene.floor).inflate(10))
                                            .size()
                                    == 1,
                            "The first step did not run again");
                });
        scene.after(
                35,
                () -> {
                    scene.check(run.isOver() && !Scenes.isRunning(level, run.uuid()), "Finished");
                    scene.check(boss.isRemoved(), "Removed what the old scene placed");
                    level.getDataStorage().set(KEY, previous);
                    scene.end();
                });
    }

    private static SceneStorage read(Scene scene, Boss boss)
            throws CommandSyntaxException, IOException {
        ServerLevel level = scene.level;
        CompoundTag saved =
                TagParser.parseTag(
                        """
                        {data:{remove:[],runs:[{
                          run:[I;1,2,3,4],scene:"slop_bosses:old",clock:22,next:2,held:0,started:1b,
                          placed:[{name:"star",keep:"NEVER",gone:0b}],data:{},
                          definition:{when_empty:"continue",steps:[
                            {at:0d,type:"slop_bosses:place_entity",entity:"slop_bosses:placeholder",
                             name:"star",keep:"never"},
                            {at:1d,safe:1b,type:"slop_bosses:shake",seconds:0.5d,strength:0.5f},
                            {at:1.25d,type:"slop_bosses:animation",target:"star",animation:"weak",seconds:1d}
                          ]}
                        }]}}
                        """);
        CompoundTag run =
                saved.getCompound("data").getList("runs", Tag.TAG_COMPOUND).getCompound(0);
        run.putDouble("x", scene.floor.getX());
        run.putDouble("y", scene.floor.getY() + 1);
        run.putDouble("z", scene.floor.getZ());
        run.getList("placed", Tag.TAG_COMPOUND).getCompound(0).putUUID("entity", boss.getUUID());
        Path folder = Files.createTempDirectory("slop-scenes");
        Path file = folder.resolve(KEY + ".dat");
        try {
            NbtIo.writeCompressed(NbtUtils.addCurrentDataVersion(saved), file);
            return SceneStorage.of(
                    level,
                    new DimensionDataStorage(
                            folder.toFile(),
                            level.getServer().getFixerUpper(),
                            level.registryAccess()));
        } finally {
            Files.deleteIfExists(file);
            Files.delete(folder);
        }
    }

    private static void checkBlocks(Scene scene) {
        ServerLevel level = scene.level;
        LevelChunk chunk = level.getChunkAt(scene.floor);
        CompoundTag saved = ChunkSerializer.write(level, chunk);
        // Read a second copy without queuing the live chunk's lighting again.
        saved.remove("isLightOn");
        CompoundTag section = new CompoundTag();
        section.putInt("y", 2);
        long[] bits = new long[64];
        bits[33] = 1L << 19; // local x=3, y=8, z=5
        section.putLongArray("bits", bits);
        ListTag sections = new ListTag();
        sections.add(section);
        CompoundTag attachments = new CompoundTag();
        attachments.put("slop:placed_blocks", sections);
        saved.put("fabric:attachments", attachments);
        var info = new RegionStorageInfo("test", level.dimension(), "chunk");
        var copy =
                (ImposterProtoChunk)
                        ChunkSerializer.read(
                                level, level.getPoiManager(), info, chunk.getPos(), saved);
        BlockPos marked = chunk.getPos().getBlockAt(3, 40, 5);
        scene.check(PlacedBlocks.isPlaced(copy.getWrapped(), marked), "Old block mark");
        scene.check(!PlacedBlocks.isPlaced(copy.getWrapped(), marked.east()), "Unmarked neighbor");
        PlacedBlocks.set(copy.getWrapped(), marked, false);
        scene.check(!PlacedBlocks.isPlaced(copy.getWrapped(), marked), "Cleared old mark");

        FallingBlockEntity falling = new FallingBlockEntity(EntityType.FALLING_BLOCK, level);
        CompoundTag entity = falling.saveWithoutId(new CompoundTag());
        CompoundTag mark = new CompoundTag();
        mark.putBoolean("slop:placed_falling", true);
        entity.put("fabric:attachments", mark);
        falling.load(entity);
        scene.check(falling.hasAttached(PlacedBlocks.fallingMark()), "Old falling block mark");
    }
}
