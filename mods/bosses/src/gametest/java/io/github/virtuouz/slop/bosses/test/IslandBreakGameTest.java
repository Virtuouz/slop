package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.FightFiles;
import io.github.virtuouz.slop.bosses.celophane.CelophaneBattle;
import io.github.virtuouz.slop.bosses.celophane.SkyShard;
import io.github.virtuouz.slop.bosses.config.GroupRules;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.lives.BetweenLives;
import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.bosses.reset.Sweep;
import io.github.virtuouz.slop.bosses.shatter.BreakShape;
import io.github.virtuouz.slop.bosses.shatter.IslandBreaks;
import io.github.virtuouz.slop.bosses.shatter.mixin.EntityManagerAccessor;
import io.github.virtuouz.slop.bosses.shatter.mixin.EntityStorageAccessor;
import io.github.virtuouz.slop.bosses.shatter.mixin.ServerLevelAccessor;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Breaking the sides of a real End island off and having them back. Each test has a batch of its
 * own, as they share the island. How fast the computer is only decides how many ticks they take.
 */
public final class IslandBreakGameTest implements FabricGameTest {
    private static final ResourceLocation WEST = SlopBosses.id("end_west");
    private static final ResourceLocation EAST = SlopBosses.id("end_east");
    private static final int REACH = 10;
    private static final AABB ALL = new AABB(-176, 0, -176, 176, 256, 176);
    private static final int LONG = 60_000;
    // Many times what any of them takes. While it waits for the disk, a tick takes at least 20 ms.
    private static final int STEP_TICKS = 10_000;
    // Leaves enough of LONG to put the island back after a failure.
    private static final int TEST_TICKS = LONG - 3 * STEP_TICKS;

    /**
     * @param from the line of the test that asked for it
     */
    private record Step(String from, BooleanSupplier until, Runnable then) {}

    private static final class After implements BooleanSupplier {
        private int left;

        After(int ticks) {
            left = ticks;
        }

        @Override
        public boolean getAsBoolean() {
            return left-- <= 0;
        }
    }

    /** How long whole ticks of the server take, with the light and what is sent to players. */
    private static final class Ticks {
        private static final ThreadMXBean CPU = ManagementFactory.getThreadMXBean();
        private static List<Double> took;
        private static long began;

        static {
            ServerTickEvents.START_SERVER_TICK.register(
                    server -> began = CPU.getCurrentThreadCpuTime());
            ServerTickEvents.END_SERVER_TICK.register(server -> {
                if (took != null && began != 0) {
                    took.add((CPU.getCurrentThreadCpuTime() - began) / 1e6);
                }
            });
        }

        static void start() {
            took = new ArrayList<>();
            // From the next one on: this one has the test's own work in it.
            began = 0;
        }

        static void stop(String what) {
            List<Double> all = took.stream().sorted().toList();
            took = null;
            SlopBosses.LOGGER.info(
                    "MEASURED {}: {} whole ticks, processor time: half below {} ms, 99 of 100"
                            + " below {} ms, longest {} ms",
                    what,
                    all.size(),
                    all.get(all.size() / 2),
                    all.get(all.size() * 99 / 100),
                    all.getLast());
        }
    }

    /**
     * The whole island, loaded, with a dragon fight that keeps to itself. A test that fails or
     * waits for too long first puts the island back as it was, as the next one needs it.
     */
    @SuppressWarnings("deprecation") // the dragon fight is only ever set by tests
    private static final class Island {
        final GameTestHelper helper;
        final ServerLevel end;
        final Scene scene;
        final BreakShape west;
        final BreakShape east;
        private final EndDragonFight fight;
        private final List<Step> steps = new ArrayList<>();
        private final Map<ChunkPos, List<PalettedContainer<BlockState>>> stood = new HashMap<>();
        private Set<String> stoodCrystals = Set.of();
        private boolean ready;
        private int ticks;
        // Since the last step.
        private int waited;
        @Nullable private RuntimeException failure;

        Island(GameTestHelper helper, int number) {
            this.helper = helper;
            end = helper.getLevel().getServer().getLevel(Level.END);
            scene = new Scene(helper, number);
            west = shape(end, WEST);
            east = shape(end, EAST);
            chunks().forEach(c -> end.setChunkForced(c.x, c.z, true));
            long giveUp = System.nanoTime() + TimeUnit.SECONDS.toNanos(180);
            while (!chunks().stream()
                    .allMatch(c -> end.isPositionEntityTicking(c.getWorldPosition()))) {
                if (System.nanoTime() > giveUp) {
                    chunks().forEach(c -> end.setChunkForced(c.x, c.z, false));
                    throw new GameTestAssertException("the End didn't load");
                }
                if (!end.getChunkSource().pollTask()) {
                    LockSupport.parkNanos(100_000);
                }
            }
            fight = end.getDragonFight();
            end.setDragonFight(
                    new EndDragonFight(
                            end,
                            0,
                            new EndDragonFight.Data(
                                    false,
                                    true,
                                    true,
                                    false,
                                    Optional.empty(),
                                    Optional.of(new BlockPos(0, 60, 0)),
                                    Optional.empty())));
            helper.onEachTick(this::tick);
        }

        static List<ChunkPos> chunks() {
            return ChunkPos.rangeClosed(new ChunkPos(-REACH, -REACH), new ChunkPos(REACH, REACH))
                    .toList();
        }

        private void tick() {
            ticks++;
            waited++;
            try {
                advance();
                if (waited > STEP_TICKS || failure == null && ticks > TEST_TICKS) {
                    throw new GameTestAssertException(tooLong());
                }
            } catch (RuntimeException e) {
                if (failure != null) {
                    if (e != failure) {
                        SlopBosses.LOGGER.error("The island is not as it was", e);
                        release();
                    }
                    throw failure;
                }
                failure = e;
                SlopBosses.LOGGER.error("A test failed. Putting the island back", e);
                putBack();
            }
        }

        private String tooLong() {
            String from =
                    !ready
                            ? "the island to load"
                            : steps.isEmpty()
                                    ? "a step, but none is left"
                                    : steps.getFirst().from();
            return "Waited "
                    + waited
                    + " ticks, "
                    + ticks
                    + " in all, for "
                    + from
                    + ". Chunks there: "
                    + chunks().stream().filter(this::isThere).count()
                    + " of "
                    + chunks().size()
                    + ", players in the End: "
                    + end.players()
                    + ", broken: "
                    + IslandBreaks.status(end);
        }

        /** Takes ticks, as the ground grows back in its own time. Fails the test at the end. */
        private void putBack() {
            waited = 0;
            steps.clear();
            end.noSave = false;
            Ticks.took = null;
            // They would keep their chunks loaded, and her fight going.
            strangers();
            Scenes.running(end).forEach(run -> Scenes.stop(end, run));
            for (Boss boss : all(Boss.class)) {
                if (boss.isDeadOrDying()) {
                    // Or her next life would come.
                    boss.kill();
                }
                boss.discard();
            }
            chunks().forEach(c -> end.setChunkForced(c.x, c.z, true));
            when(this::isLoaded, () -> IslandBreaks.restore(end));
            when(
                    this::whole,
                    () -> {
                        for (IslandBreaks.Report part : IslandBreaks.status(end)) {
                            // Only does something if blocks of a missing mod are waited for.
                            command(end, "slop_bosses island give_up " + part.shape() + " confirm");
                        }
                    });
            when(
                    this::whole,
                    () -> {
                        if (!stood.isEmpty()) {
                            putBlocksBack();
                            for (Entity entity : all(Entity.class)) {
                                boolean stays =
                                        entity instanceof ServerPlayer
                                                || entity instanceof EndCrystal crystal
                                                        && stoodCrystals.contains(name(crystal));
                                if (!stays) {
                                    entity.discard();
                                }
                            }
                        }
                        release();
                        throw failure;
                    });
        }

        private void putBlocksBack() {
            stood.forEach((at, sections) -> {
                var chunk = end.getChunk(at.x, at.z);
                for (int index = 0; index < sections.size(); index++) {
                    int bottom = end.getSectionYFromSectionIndex(index) << 4;
                    var then = sections.get(index);
                    var now = chunk.getSection(index);
                    for (int i = 0; i < 4096; i++) {
                        BlockState state = then.get(i & 15, i >> 8, i >> 4 & 15);
                        if (now.getBlockState(i & 15, i >> 8, i >> 4 & 15) != state
                                && !state.is(Blocks.FIRE)) {
                            Arena.set(
                                    end,
                                    new BlockPos(
                                            at.getMinBlockX() + (i & 15),
                                            bottom + (i >> 8),
                                            at.getMinBlockZ() + (i >> 4 & 15)),
                                    state);
                        }
                    }
                }
            });
        }

        /** Also those whom a failed test of another class has left here. */
        private void strangers() {
            List.copyOf(end.players()).forEach(end.getServer().getPlayerList()::remove);
        }

        private void advance() {
            if (!ready) {
                if (!chunks().stream().allMatch(c -> end.areEntitiesLoaded(c.toLong()))) {
                    // Ticks of a test don't wait for a slow disk.
                    LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(20));
                    return;
                }
                ready = true;
                Scenes.running(end).forEach(run -> Scenes.stop(end, run));
                ArenaReset.cancel(end);
                end.getDragons().forEach(EnderDragon::discard);
                end.getEntitiesOfClass(ItemEntity.class, ALL).forEach(ItemEntity::discard);
                end.getEntitiesOfClass(Boss.class, ALL).forEach(Boss::discard);
                strangers();
                for (ChunkPos at : chunks()) {
                    List<PalettedContainer<BlockState>> sections = new ArrayList<>();
                    for (var section : end.getChunk(at.x, at.z).getSections()) {
                        sections.add(section.getStates().copy());
                    }
                    stood.put(at, sections);
                }
                stoodCrystals = crystals();
            }
            while (!steps.isEmpty() && steps.getFirst().until.getAsBoolean()) {
                waited = 0;
                steps.removeFirst().then.run();
            }
        }

        /** Runs the step once the one before has run and this is true. */
        Island when(BooleanSupplier until, Runnable then) {
            steps.add(new Step(caller(), until, then));
            return this;
        }

        private static String caller() {
            return StackWalker.getInstance()
                    .walk(frames ->
                            frames.filter(frame ->
                                            !frame.getClassName().equals(Island.class.getName()))
                                    .findFirst()
                                    .map(frame ->
                                            "the step of "
                                                    + frame.getMethodName()
                                                    + ", line "
                                                    + frame.getLineNumber())
                                    .orElse("a step"));
        }

        Island first(Runnable then) {
            return when(() -> true, then);
        }

        /** After so many ticks more. */
        Island after(int ticks, Runnable then) {
            return when(new After(ticks), then);
        }

        void check(boolean that, String message) {
            scene.check(that, message);
        }

        void breakOff(ResourceLocation part, boolean clearsBuilt) {
            IslandBreaks.breakOff(end, part, null, clearsBuilt)
                    .ifPresent(reason -> check(false, reason));
            // Until the test says otherwise.
            IslandBreaks.keep(end, LONG);
        }

        boolean broken(ResourceLocation part) {
            return IslandBreaks.isBroken(end, part);
        }

        boolean whole() {
            return !IslandBreaks.isOpen(end);
        }

        String stage(ResourceLocation part) {
            return IslandBreaks.status(end).stream()
                    .filter(report -> report.shape().equals(part))
                    .map(IslandBreaks.Report::stage)
                    .findFirst()
                    .orElse("");
        }

        long changed(ResourceLocation part) {
            return IslandBreaks.status(end).stream()
                    .filter(report -> report.shape().equals(part))
                    .mapToLong(IslandBreaks.Report::changed)
                    .findFirst()
                    .orElse(0);
        }

        BlockPos surface(int x, int z) {
            return new BlockPos(x, end.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z), z);
        }

        Map<BlockPos, BlockState> blocks() {
            Map<BlockPos, BlockState> found = new HashMap<>();
            for (ChunkPos chunk : chunks()) {
                var loaded = end.getChunk(chunk.x, chunk.z);
                for (int index = 0; index < loaded.getSectionsCount(); index++) {
                    var section = loaded.getSection(index);
                    if (section.hasOnlyAir()) {
                        continue;
                    }
                    int bottom = end.getSectionYFromSectionIndex(index) << 4;
                    for (int i = 0; i < 4096; i++) {
                        BlockState state = section.getBlockState(i & 15, i >> 8, i >> 4 & 15);
                        if (!state.isAir()) {
                            found.put(
                                    new BlockPos(
                                            chunk.getMinBlockX() + (i & 15),
                                            bottom + (i >> 8),
                                            chunk.getMinBlockZ() + (i >> 4 & 15)),
                                    state);
                        }
                    }
                }
            }
            return found;
        }

        Set<String> crystals() {
            return end.getEntitiesOfClass(EndCrystal.class, ALL).stream()
                    .map(Island::name)
                    .collect(Collectors.toCollection(TreeSet::new));
        }

        private static String name(EndCrystal crystal) {
            return crystal.position() + " " + crystal.showsBottom();
        }

        int items() {
            return end.getEntitiesOfClass(ItemEntity.class, ALL).stream()
                    // The End lays one down by itself for the first player who comes.
                    .filter(item -> !item.getItem().is(SkyShard.item()))
                    .mapToInt(item -> item.getItem().getCount())
                    .sum();
        }

        void same(Map<BlockPos, BlockState> before, String when) {
            Map<BlockPos, BlockState> now = blocks();
            List<String> wrong = new ArrayList<>();
            before.forEach((pos, state) -> {
                // Fire on the towers grows older by itself.
                if (!state.is(Blocks.FIRE) && now.get(pos) != state) {
                    wrong.add("not " + state + " at " + pos.toShortString());
                }
            });
            now.forEach((pos, state) -> {
                if (!before.containsKey(pos)) {
                    wrong.add("too much: " + state + " at " + pos.toShortString());
                }
            });
            check(
                    wrong.isEmpty(),
                    when
                            + ", "
                            + wrong.size()
                            + ": "
                            + wrong.subList(0, Math.min(8, wrong.size())));
        }

        ServerPlayer player(double x, double y, double z) {
            ServerPlayer player = scene.player(0, 0);
            player.setGameMode(GameType.SURVIVAL);
            player.teleportTo(end, x, y, z, 0, 0);
            player.hasChangedDimension();
            return player;
        }

        Boss celophane() {
            Boss boss = Bosses.type("celophane").create(end);
            BlockPos at = surface(0, -28);
            boss.moveTo(at.getX(), at.getY(), at.getZ(), 0, 0);
            boss.setNoAi(true);
            quiet(boss);
            end.addFreshEntity(boss);
            return boss;
        }

        /**
         * Without attacks, which she draws by chance: they could kill who stands here for a test.
         */
        static void quiet(Boss boss) {
            ResourceLocation fight = SlopBosses.id(boss.kind().name());
            String off =
                    FightFiles.with(fight, "{}").names().stream()
                            .map(attack -> "\"" + attack + "\": {\"off\": true}")
                            .collect(Collectors.joining(", ", "{\"attacks\": {", "}}"));
            boss.attacks().setRules(FightFiles.with(fight, off));
        }

        /** The world is saved for good, as it is every few minutes. */
        void save() {
            end.getServer().saveEverything(true, true, true);
        }

        /** As if the server had crashed right after that, and started again: all from the disk. */
        void restart(Runnable meanwhile) {
            restart(meanwhile, () -> {});
        }

        /**
         * @param unloaded run once it has started, while none of the island is loaded
         */
        void restart(Runnable meanwhile, Runnable unloaded) {
            // In front of what comes after this step.
            List<Step> next = new ArrayList<>();
            String from = "a restart in " + caller();
            next.add(
                    new Step(
                            from,
                            () -> true,
                            () -> {
                                save();
                                IslandBreaks.reload(end);
                                IslandBreaks.keep(end, LONG);
                                chunks().forEach(c -> end.setChunkForced(c.x, c.z, false));
                            }));
            next.add(
                    new Step(
                            from,
                            () -> waited(chunks().stream().noneMatch(this::isThere)),
                            () -> {
                                meanwhile.run();
                                IslandBreaks.reload(end);
                                IslandBreaks.keep(end, LONG);
                                unloaded.run();
                            }));
            next.add(
                    new Step(
                            from,
                            new After(2),
                            () -> chunks().forEach(c -> end.setChunkForced(c.x, c.z, true))));
            next.add(new Step(from, this::isLoaded, () -> {}));
            steps.addAll(0, next);
        }

        private boolean isLoaded() {
            return waited(
                    chunks().stream()
                            .allMatch(c ->
                                    end.areEntitiesLoaded(c.toLong())
                                            && end.isPositionEntityTicking(c.getWorldPosition())));
        }

        private boolean isThere(ChunkPos at) {
            return end.getChunkSource().getChunkNow(at.x, at.z) != null
                    || end.areEntitiesLoaded(at.toLong());
        }

        private static boolean waited(boolean done) {
            if (!done) {
                // Ticks of a test don't wait for a slow disk.
                LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(20));
            }
            return done;
        }

        <T extends Entity> T put(EntityType<T> type, BlockPos at) {
            T entity = type.create(end);
            entity.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            end.addFreshEntity(entity);
            return entity;
        }

        <T extends Entity> List<T> all(Class<T> type) {
            return end.getEntitiesOfClass(type, ALL);
        }

        Path files() {
            return end.getServer()
                    .getWorldPath(LevelResource.ROOT)
                    .resolve("DIM1/data/slop_bosses_broken");
        }

        void finish() {
            IslandBreaks.restore(end);
            all(Boss.class).forEach(Entity::discard);
            end.getEntitiesOfClass(ItemEntity.class, ALL).forEach(ItemEntity::discard);
            release();
            helper.succeed();
        }

        private void release() {
            // The game holds on to finished tests.
            stood.clear();
            end.setDragonFight(fight);
            chunks().forEach(c -> end.setChunkForced(c.x, c.z, false));
            scene.close();
        }
    }

    static BreakShape shape(ServerLevel level, ResourceLocation id) {
        ResourceLocation file = id.withPath(path -> "arena_break/" + path + ".json");
        try (var in = level.getServer().getResourceManager().getResourceOrThrow(file).open()) {
            return BreakShape.parse(id, new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ChestBlockEntity chest(ServerLevel end, BlockPos pos) {
        return (ChestBlockEntity) end.getBlockEntity(pos);
    }

    private static int diamonds(ServerLevel end, BlockPos pos) {
        return chest(end, pos).countItem(Items.DIAMOND);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "break_both", timeoutTicks = LONG)
    public void bothSidesGoAndComeBackAcrossRestarts(GameTestHelper helper) {
        Island island = new Island(helper, 395);
        ServerLevel end = island.end;
        Map<BlockPos, BlockState> before = new HashMap<>();
        Set<String> crystals = new TreeSet<>();
        BlockPos[] chest = new BlockPos[1];
        BlockPos[] placed = new BlockPos[1];
        ArmorStand[] stand = new ArmorStand[1];
        island.first(
                        () -> {
                            // What stood there before all this comes back too, whoever built it.
                            chest[0] = island.surface(-60, 10);
                            Arena.fill(
                                    end,
                                    chest[0],
                                    Blocks.CHEST
                                            .defaultBlockState()
                                            .setValue(ChestBlock.FACING, Direction.EAST),
                                    new ItemStack(Items.DIAMOND, 2));
                            placed[0] = island.surface(60, -10);
                            PlacedBlocks.placing(() ->
                                    end.setBlockAndUpdate(
                                            placed[0], Blocks.TORCH.defaultBlockState()));
                            stand[0] = EntityType.ARMOR_STAND.create(end);
                            BlockPos at = island.surface(-50, -20);
                            stand[0].moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
                            stand[0].setItemInHand(
                                    InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD));
                            end.addFreshEntity(stand[0]);
                            before.putAll(island.blocks());
                            crystals.addAll(island.crystals());
                            island.check(
                                    crystals.size() == SpikeFeature.getSpikesForLevel(end).size(),
                                    "Crystals " + crystals.size());
                            island.breakOff(WEST, false);
                            island.check(
                                    IslandBreaks.breakOff(end, WEST, null, false).isPresent(),
                                    "Only once");
                        })
                .after(
                        200,
                        () -> {
                            island.same(before, "Only warned");
                            // Taken out during the warning, so it may not come back.
                            chest(end, chest[0]).setItem(0, ItemStack.EMPTY);
                        })
                .when(() -> island.stage(WEST).equals("breaking"), Ticks::start)
                .when(
                        () -> island.changed(WEST) > 5000 || island.broken(WEST),
                        () -> {
                            island.check(!island.broken(WEST), "A wave, not a cut");
                            island.check(end.getBlockState(chest[0]).isAir(), "The chest is gone");
                        })
                // Each tower stands a little longer than the ground around it.
                .when(
                        () -> standsAlone(island) || island.broken(WEST),
                        () -> island.check(!island.broken(WEST), "Towers go with their ground"))
                .when(
                        () -> island.broken(WEST),
                        () -> {
                            Ticks.stop("break");
                            measure(end, "break");
                            // The second side while the first is missing.
                            island.breakOff(EAST, false);
                        })
                .when(
                        () -> island.broken(EAST),
                        () -> {
                            Map<BlockPos, BlockState> now = island.blocks();
                            int gone = 0;
                            for (var block : before.entrySet()) {
                                BlockPos pos = block.getKey();
                                boolean goes =
                                        island.west.contains(pos.getX(), pos.getY(), pos.getZ())
                                                || island.east.contains(
                                                        pos.getX(), pos.getY(), pos.getZ());
                                gone += goes ? 1 : 0;
                                if (!block.getValue().is(Blocks.FIRE)) {
                                    island.check(
                                            goes
                                                    ? !now.containsKey(pos)
                                                    : now.get(pos) == block.getValue(),
                                            (goes ? "Left at " : "Lost at ") + pos.toShortString());
                                }
                            }
                            island.check(gone > 20_000, "Blocks gone: " + gone);
                            island.check(island.items() == 0, "Nothing drops");
                            towers(island, now);
                            // The server stops and starts. The dead game never got to say anything.
                            IslandBreaks.reload(end);
                            island.check(island.broken(WEST) && island.broken(EAST), "Known again");
                            island.check(IslandBreaks.restore(end), "Restored");
                            Ticks.start();
                        })
                // In the middle of growing back, twice.
                .when(() -> island.changed(WEST) > 3000, () -> IslandBreaks.reload(end))
                .first(() -> IslandBreaks.restore(end))
                .when(() -> island.changed(EAST) > 9000, () -> IslandBreaks.reload(end))
                .first(() -> IslandBreaks.restore(end))
                .when(
                        island::whole,
                        () -> {
                            Ticks.stop("restore both");
                            measure(end, "restore");
                            island.same(before, "Back");
                            island.check(
                                    island.crystals().equals(crystals), "" + island.crystals());
                            island.check(island.items() == 0, "Items: " + island.items());
                            island.check(
                                    diamonds(end, chest[0]) == 52,
                                    "Diamonds " + diamonds(end, chest[0]));
                            island.check(
                                    PlacedBlocks.isPlaced(end, placed[0]),
                                    "Whose torch it is, is known");
                            var stands = end.getEntitiesOfClass(ArmorStand.class, ALL);
                            island.check(
                                    stands.size() == 1
                                            && stands.getFirst()
                                                    .getMainHandItem()
                                                    .is(Items.EMERALD),
                                    "Armor stands: " + stands);
                            island.check(
                                    Files.exists(island.files()), "Kept until the world is saved");
                            island.save();
                        })
                .when(
                        () -> IslandBreaks.status(end).isEmpty(),
                        () -> {
                            try (var left = Files.list(island.files())) {
                                List<Path> found = left.toList();
                                island.check(found.isEmpty(), "Files left: " + found);
                            } catch (IOException e) {
                                throw new UncheckedIOException(e);
                            }
                            end.getEntitiesOfClass(ArmorStand.class, ALL)
                                    .forEach(ArmorStand::discard);
                            chest(end, chest[0]).clearContent();
                            Arena.set(end, chest[0], Blocks.AIR.defaultBlockState());
                            Arena.set(end, placed[0], Blocks.AIR.defaultBlockState());
                            island.finish();
                        });
    }

    private static boolean standsAlone(Island island) {
        return SpikeFeature.getSpikesForLevel(island.end).stream()
                .anyMatch(tower -> {
                    BlockPos top =
                            new BlockPos(
                                    tower.getCenterX(), tower.getHeight() - 1, tower.getCenterZ());
                    return island.end.getBlockState(top).is(Blocks.OBSIDIAN)
                            && Direction.Plane.HORIZONTAL.stream()
                                    .map(side -> top.relative(side, tower.getRadius() + 3))
                                    .allMatch(beside ->
                                            island.surface(beside.getX(), beside.getZ()).getY()
                                                    <= island.end.getMinBuildHeight());
                });
    }

    private static void measure(ServerLevel end, String what) {
        for (IslandBreaks.Report report : IslandBreaks.status(end)) {
            SlopBosses.LOGGER.info(
                    "MEASURED {} {}: {} blocks stood there, {}, longest tick {} ms",
                    what,
                    report.shape(),
                    report.blocks(),
                    report.stage(),
                    report.longestNanos() / 1e6);
        }
    }

    /** Each tower is there whole or gone whole. */
    private static void towers(Island island, Map<BlockPos, BlockState> now) {
        int gone = 0;
        for (SpikeFeature.EndSpike tower : SpikeFeature.getSpikesForLevel(island.end)) {
            Set<Boolean> found = new TreeSet<>();
            int radius = tower.getRadius();
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + z * z <= radius * radius + 1) {
                        for (int y = 66; y < tower.getHeight(); y++) {
                            found.add(
                                    now.containsKey(
                                            new BlockPos(
                                                    tower.getCenterX() + x,
                                                    y,
                                                    tower.getCenterZ() + z)));
                        }
                    }
                }
            }
            island.check(
                    found.size() == 1,
                    "Half a tower at " + tower.getCenterX() + ", " + tower.getCenterZ());
            gone += found.contains(false) ? 1 : 0;
        }
        island.check(gone >= 4 && gone <= 8, "Towers gone: " + gone);
    }

    /** The disk has some chunks as they were before the blow and some from after it. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "break_crash", timeoutTicks = LONG)
    public void afterACrashEachChunkIsMendedOnlyIfItNeedsIt(GameTestHelper helper) {
        Island island = new Island(helper, 396);
        ServerLevel end = island.end;
        Map<BlockPos, BlockState> before = new HashMap<>();
        BlockPos[] chests = new BlockPos[2];
        CompoundTag[] held = new CompoundTag[1];
        island.first(
                        () -> {
                            chests[0] = island.surface(-70, 5);
                            chests[1] = island.surface(-40, 5);
                            for (BlockPos pos : chests) {
                                Arena.fill(
                                        end,
                                        pos,
                                        Blocks.CHEST.defaultBlockState(),
                                        new ItemStack(Items.DIAMOND));
                            }
                            before.putAll(island.blocks());
                            held[0] =
                                    chest(end, chests[0])
                                            .saveWithFullMetadata(end.registryAccess());
                            island.breakOff(WEST, false);
                        })
                .when(
                        () -> island.changed(WEST) > 100_000 || island.broken(WEST),
                        () -> {
                            island.check(!island.broken(WEST), "In the middle of the wave");
                            // This chunk was last saved before the blow: whole, and without the
                            // mark.
                            ChunkPos old = new ChunkPos(chests[0]);
                            IslandBreaks.unmark(end, old);
                            before.forEach((pos, state) -> {
                                if (new ChunkPos(pos).equals(old)) {
                                    Arena.set(end, pos, state);
                                }
                            });
                            chest(end, chests[0]).loadWithComponents(held[0], end.registryAccess());
                            // And since the restart somebody has taken something out.
                            chest(end, chests[0]).setItem(0, ItemStack.EMPTY);
                            IslandBreaks.reload(end);
                            // Nobody comes back into the fight: it mends itself.
                        })
                .when(() -> island.stage(WEST).equals("restoring"), () -> {})
                .when(
                        island::whole,
                        () -> {
                            island.same(before, "Back");
                            island.check(island.items() == 0, "Items: " + island.items());
                            island.check(
                                    diamonds(end, chests[0]) == 26,
                                    "Not once more, and nothing lost");
                            island.check(diamonds(end, chests[1]) == 27, "From the file");
                            for (BlockPos pos : chests) {
                                chest(end, pos).clearContent();
                                Arena.set(end, pos, Blocks.AIR.defaultBlockState());
                            }
                            island.finish();
                        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "break_players", timeoutTicks = LONG)
    public void nobodyIsBuriedAndWhatWasBuiltGoesAsWithAReset(GameTestHelper helper) {
        Island island = new Island(helper, 397);
        ServerLevel end = island.end;
        Map<BlockPos, BlockState> before = new HashMap<>();
        BlockPos[] early = new BlockPos[1];
        BlockPos[] late = new BlockPos[1];
        ServerPlayer[] deep = new ServerPlayer[1];
        ServerPlayer[] high = new ServerPlayer[1];
        ServerPlayer[] middle = new ServerPlayer[1];
        island.first(
                        () -> {
                            before.putAll(island.blocks());
                            // Built in the fight, before the blow.
                            early[0] = island.surface(45, 8);
                            PlacedBlocks.placing(() -> {
                                Arena.fill(
                                        end,
                                        early[0],
                                        Blocks.CHEST.defaultBlockState(),
                                        new ItemStack(Items.DIAMOND));
                                return true;
                            });
                            BlockPos safe = island.surface(8, 30);
                            middle[0] = island.player(8.5, safe.getY(), 30.5);
                            island.breakOff(EAST, true);
                        })
                .when(
                        () -> island.broken(EAST),
                        () -> {
                            island.check(island.items() == 27, "Its contents: " + island.items());
                            end.getEntitiesOfClass(ItemEntity.class, ALL)
                                    .forEach(item ->
                                            island.check(
                                                    !island.east.contains(
                                                            item.getBlockX(),
                                                            item.getBlockY() - 1,
                                                            item.getBlockZ()),
                                                    "It lies where the ground stays"));
                            // Where the ground was, with a chest beside, and far above it.
                            BlockPos ground = island.surface(8, 30);
                            late[0] = new BlockPos(45, ground.getY() - 12, 8);
                            PlacedBlocks.placing(() -> {
                                for (BlockPos pos :
                                        BlockPos.betweenClosed(
                                                late[0].offset(-1, -1, -1),
                                                late[0].offset(1, -1, 1))) {
                                    Arena.set(end, pos, Blocks.COBBLESTONE.defaultBlockState());
                                }
                                Arena.fill(
                                        end,
                                        late[0].east(),
                                        Blocks.CHEST.defaultBlockState(),
                                        new ItemStack(Items.EMERALD));
                                Arena.set(
                                        end,
                                        new BlockPos(60, 90, 0),
                                        Blocks.COBBLESTONE.defaultBlockState());
                                return true;
                            });
                            deep[0] = island.player(45.5, late[0].getY(), 8.5);
                            high[0] = island.player(60.5, 91, 0.5);
                            IslandBreaks.restore(end);
                        })
                .when(
                        island::whole,
                        () -> {
                            for (ServerPlayer player : List.of(deep[0], high[0], middle[0])) {
                                island.check(player.isAlive(), "Alive");
                                island.check(
                                        end.noCollision(
                                                player, player.getBoundingBox().deflate(0.01)),
                                        "Stuck at " + player.position());
                            }
                            island.check(
                                    deep[0].getY() >= island.surface(45, 8).getY(),
                                    "Lifted to " + deep[0].position());
                            island.check(
                                    high[0].hasEffect(MobEffects.SLOW_FALLING),
                                    "Comes down gently");
                            island.same(before, "Back, and nothing of theirs");
                            island.check(island.items() == 54, "Each once: " + island.items());
                            island.finish();
                        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "break_fight", timeoutTicks = LONG)
    public void itGrowsBackByItselfOnceHerFightIsOver(GameTestHelper helper) {
        Island island = new Island(helper, 398);
        ServerLevel end = island.end;
        ServerPlayer[] player = new ServerPlayer[1];
        Boss[] her = new Boss[1];
        int[] paused = new int[1];
        island.first(
                        () -> {
                            BlockPos at = island.surface(8, -20);
                            player[0] = island.player(8.5, at.getY(), -19.5);
                            player[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                            player[0].setHealth(1000);
                            her[0] = fighting(island, player[0]);
                            island.check(CelophaneBattle.goesOn(end), "It goes on");
                            IslandBreaks.breakOff(end, WEST, null, true)
                                    .ifPresent(reason -> island.check(false, reason));
                        })
                .when(() -> island.broken(WEST), () -> {})
                .after(
                        900,
                        () -> {
                            island.check(island.broken(WEST), "As long as she fights");
                            strike(island, her[0], player[0]);
                        })
                // She seems dead: it stays broken, and the way out stays shut.
                .when(
                        () -> {
                            island.check(island.broken(WEST), "Between two lives");
                            island.check(CelophaneBattle.blocksExit(end, player[0]), "Shut");
                            if (BetweenLives.of(end).isPaused("celophane")) {
                                paused[0]++;
                            }
                            for (Boss boss : island.all(Boss.class)) {
                                if (!boss.isNoAi()) {
                                    boss.setNoAi(true);
                                    Island.quiet(boss);
                                }
                                if (boss.lifeNumber() == 1 && !boss.isArriving()) {
                                    her[0] = boss;
                                }
                            }
                            return her[0].lifeNumber() == 1
                                    && !BetweenLives.of(end).isPaused("celophane");
                        },
                        () -> island.check(paused[0] > 60, "Paused for " + paused[0]))
                .after(
                        300,
                        () -> {
                            island.check(island.broken(WEST), "In her second life");
                            island.check(CelophaneBattle.blocksExit(end, player[0]), "Shut");
                            strike(island, her[0], player[0]);
                            island.check(!CelophaneBattle.goesOn(end), "Won");
                        })
                .after(220, () -> island.check(!island.broken(WEST), "Nobody had to say so"))
                .when(
                        island::whole,
                        () -> {
                            Boss other = fighting(island, player[0]);
                            strike(island, other, player[0]);
                            island.check(CelophaneBattle.goesOn(end), "Between two lives");
                            other.kill();
                            island.check(!CelophaneBattle.goesOn(end), "Called off");
                            island.finish();
                        });
    }

    /** Her with two lives, which no file of hers has yet. */
    private static Boss fighting(Island island, ServerPlayer player) {
        Boss her = island.celophane();
        her.useLives(ResourceLocation.fromNamespaceAndPath("slop_bosses_test", "celophane_visit"));
        her.setRules(new GroupRules(0, 0, 0, 100_000, 5));
        her.fight().join(player.getUUID(), island.end.getGameTime());
        return her;
    }

    private static void strike(Island island, Boss her, ServerPlayer by) {
        her.invulnerableTime = 0;
        her.hurt(island.end.damageSources().playerAttack(by), 1_000_000);
        island.check(her.isDeadOrDying(), "She falls");
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "break_exit", timeoutTicks = LONG)
    public void theExitIsShutAndNoDragonComes(GameTestHelper helper) {
        Island island = new Island(helper, 399);
        ServerLevel end = island.end;
        BlockPos portal = new BlockPos(2, 120, 0);
        BlockPos rim = new BlockPos(3, 120, 0);
        ServerPlayer[] player = new ServerPlayer[1];
        ItemEntity[] thing = new ItemEntity[1];
        Boss[] her = new Boss[1];
        int[] shut = new int[1];
        island.first(
                        () -> {
                            Arena.set(end, portal, Blocks.END_PORTAL.defaultBlockState());
                            Arena.set(end, rim, Blocks.BEDROCK.defaultBlockState());
                            player[0] = island.player(2.5, 120.2, 0.5);
                            player[0].seenCredits = true;
                            thing[0] =
                                    new ItemEntity(end, 2.5, 120.2, 0.5, new ItemStack(Items.DIRT));
                            her[0] = island.celophane();
                            her[0].setRules(new GroupRules(0, 0, 0, 100_000, 5));
                            her[0].fight().join(player[0].getUUID(), end.getGameTime());
                        })
                .when(
                        () -> {
                            boolean goesOn = CelophaneBattle.goesOn(end);
                            // As the game does for whoever is in it.
                            end.getBlockState(portal).entityInside(end, portal, player[0]);
                            end.getBlockState(portal).entityInside(end, portal, thing[0]);
                            if (goesOn) {
                                shut[0]++;
                                if (shut[0] == 200) {
                                    her[0].discard();
                                }
                                island.check(player[0].portalProcess == null, "Shut");
                                island.check(thing[0].portalProcess == null, "For things too");
                            }
                            return !goesOn;
                        },
                        () -> {
                            island.check(shut[0] == 200, "Shut for " + shut[0]);
                            // No portal takes the dead.
                            island.check(player[0].isAlive(), "They live");
                            island.check(player[0].portalProcess != null, "Open again");
                            player[0].portalProcess = null;
                            String line =
                                    Language.getInstance()
                                            .getOrDefault("message.slop_bosses.celophane.exit");
                            long said =
                                    island.scene.heard(player[0]).stream()
                                            .filter(line::equals)
                                            .count();
                            // At once, and then every three seconds of ten.
                            island.check(said == 4, "Said " + said + " times");

                            // A crystal on the portal's rim, while part of the island is missing.
                            island.breakOff(WEST, false);
                            ItemStack crystal = new ItemStack(Items.END_CRYSTAL, 2);
                            player[0].setItemInHand(InteractionHand.MAIN_HAND, crystal);
                            use(player[0], rim);
                            island.check(crystal.getCount() == 2, "They keep it");
                            IslandBreaks.restore(end);
                            use(player[0], rim);
                            island.check(crystal.getCount() == 1, "Now it can be placed");
                            end.getEntitiesOfClass(EndCrystal.class, new AABB(rim).inflate(3))
                                    .forEach(EndCrystal::discard);

                            // Not with a dragon about, whose towers it would take.
                            EnderDragon dragon = EntityType.ENDER_DRAGON.create(end);
                            dragon.moveTo(0, 128, 0, 0, 0);
                            dragon.setNoAi(true);
                            end.addFreshEntity(dragon);
                            island.check(
                                    IslandBreaks.breakOff(end, EAST, null, true).isPresent(),
                                    "Not during a dragon fight");
                            dragon.discard();
                            Arena.set(end, portal, Blocks.AIR.defaultBlockState());
                            Arena.set(end, rim, Blocks.AIR.defaultBlockState());
                            island.finish();
                        });
    }

    private static SimpleRegionStorage entitiesOnDisk(ServerLevel end) {
        var manager = ((ServerLevelAccessor) end).slopBosses$entityManager();
        var storage = ((EntityManagerAccessor) manager).slopBosses$permanentStorage();
        return ((EntityStorageAccessor) storage).slopBosses$simpleRegionStorage();
    }

    private static void mine(ServerLevel end, BlockPos pos) {
        end.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }

    /** Everything goes to the disk and comes from there, with a crash in the middle of the wave. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "break_disk", timeoutTicks = LONG)
    public void nothingIsLostOrDoubledOnTheDisk(GameTestHelper helper) {
        Island island = new Island(helper, 400);
        ServerLevel end = island.end;
        Map<BlockPos, BlockState> before = new HashMap<>();
        BlockPos[] mined = new BlockPos[4];
        BlockPos[] chest = new BlockPos[1];
        UUID[] pet = new UUID[1];
        ChunkPos[] old = new ChunkPos[1];
        CompoundTag[] oldEntities = new CompoundTag[1];
        BlockPos[] fence = new BlockPos[1];
        ServerPlayer[] player = new ServerPlayer[1];
        island.first(
                        () -> {
                            for (int i = 0; i < mined.length; i++) {
                                mined[i] =
                                        island.surface(
                                                        -60 - 15 * (i % 2) - 15 * (i / 3),
                                                        20 + 4 * i)
                                                .below();
                                Arena.set(end, mined[i], Blocks.GOLD_BLOCK.defaultBlockState());
                            }
                            // Sand that a chest holds up.
                            chest[0] = island.surface(-55, 12);
                            Arena.fill(
                                    end,
                                    chest[0],
                                    Blocks.CHEST.defaultBlockState(),
                                    new ItemStack(Items.DIAMOND));
                            for (int up = 1; up <= 2; up++) {
                                Arena.set(end, chest[0].above(up), Blocks.SAND.defaultBlockState());
                            }
                            BlockPos at = island.surface(-50, -20);
                            old[0] = new ChunkPos(at);
                            // Something that stays, so that the chunk always has entities.
                            island.put(EntityType.MARKER, at);
                            Arena.set(end, at, Blocks.STONE.defaultBlockState());
                            ItemFrame frame = new ItemFrame(end, at.above(), Direction.UP);
                            frame.setItem(new ItemStack(Items.EMERALD));
                            end.addFreshEntity(frame);
                            island.put(EntityType.CHEST_MINECART, island.surface(-50, 0))
                                    .setItem(0, new ItemStack(Items.IRON_INGOT, 5));
                            island.put(EntityType.CHEST_MINECART, island.surface(-60, 0))
                                    .setLootTable(BuiltInLootTables.END_CITY_TREASURE);
                            ChestBoat boat =
                                    island.put(EntityType.CHEST_BOAT, island.surface(-70, 0));
                            boat.setItem(0, new ItemStack(Items.GOLD_INGOT, 5));
                            fence[0] = island.surface(-67, 0);
                            Arena.set(end, fence[0], Blocks.OAK_FENCE.defaultBlockState());
                            boat.setLeashedTo(
                                    LeashFenceKnotEntity.getOrCreateKnot(end, fence[0]), true);
                            Pig pig = island.put(EntityType.PIG, island.surface(-45, 20));
                            pig.setNoAi(true);
                            pig.setCustomName(Component.literal("Rosie"));
                            pet[0] = pig.getUUID();
                            before.putAll(island.blocks());
                            island.save();
                            oldEntities[0] = entitiesOnDisk(end).read(old[0]).join().orElseThrow();
                            island.breakOff(WEST, false);
                        })
                .after(
                        250,
                        () -> {
                            island.check(island.stage(WEST).equals("warning"), "Still warned");
                            mine(end, mined[0]);
                        })
                .when(
                        () -> island.stage(WEST).equals("breaking"),
                        () -> {
                            mine(end, mined[1]);
                            island.check(island.items() == 0, "Items: " + island.items());
                            Entity pig = end.getEntity(pet[0]);
                            island.check(
                                    pig != null
                                            && !island.west.contains(
                                                    pig.getBlockX(),
                                                    pig.getBlockY() - 1,
                                                    pig.getBlockZ()),
                                    "The pet is where the ground stays");
                            island.check(
                                    ArenaReset.start(
                                                    end,
                                                    SlopBosses.id("end_island"),
                                                    new Sweep(List.of(Vec3.ZERO), 0))
                                            .isPresent(),
                                    "No reset meanwhile");
                        })
                .when(
                        () -> island.changed(WEST) > 60_000 || island.broken(WEST),
                        () -> {
                            island.check(!island.broken(WEST), "In the middle of the wave");
                            island.check(
                                    end.getBlockState(mined[3]).is(Blocks.GOLD_BLOCK),
                                    "The wave hasn't come there");
                            // The game had saved the chunks since the blow, and not the entities.
                            island.restart(
                                    () -> entitiesOnDisk(end).write(old[0], oldEntities[0]).join());
                        })
                .after(
                        2,
                        () -> {
                            island.check(island.broken(WEST), "Known again");
                            island.check(
                                    island.all(ItemFrame.class).isEmpty(),
                                    "One from before the blow counts no more");
                            // Still standing, and mined after the start.
                            mine(end, mined[3]);
                            player[0] = island.player(-60.5, 40, 0.5);
                            ServerPlayConnectionEvents.JOIN
                                    .invoker()
                                    .onPlayReady(player[0].connection, null, end.getServer());
                        })
                .after(
                        2,
                        () -> {
                            island.check(
                                    player[0].getX() > -30 && player[0].getY() > 50,
                                    "Who logs in stands on the ground: " + player[0].position());
                            IslandBreaks.restore(end);
                        })
                .when(
                        island::whole,
                        () -> {
                            before.remove(mined[0]);
                            before.remove(mined[1]);
                            before.remove(mined[3]);
                            island.same(before, "Back");
                            things(island, chest[0], 1);
                            // Saving is off: the files are still needed.
                            end.noSave = true;
                            end.getServer().saveEverything(true, true, false);
                        })
                .after(
                        100,
                        () -> {
                            end.noSave = false;
                            island.check(island.stage(WEST).equals("saving"), "Kept");
                            // Destroyed after it was back. It may not come once more.
                            island.all(ItemFrame.class).forEach(Entity::discard);
                            // Or the chunks around them would stay.
                            island.scene.leave(player[0]);
                            island.restart(() -> {});
                        })
                .after(
                        2,
                        () -> {
                            island.check(
                                    IslandBreaks.status(end).isEmpty(),
                                    "The disk has all of it: " + IslandBreaks.status(end));
                            island.same(before, "From the disk");
                            things(island, chest[0], 0);
                            island.check(
                                    island.all(ChestBoat.class).getFirst().isLeashed(),
                                    "Still on its lead");
                            player[0] = island.player(-60.5, 45, 0.5);
                            ServerPlayConnectionEvents.JOIN
                                    .invoker()
                                    .onPlayReady(player[0].connection, null, end.getServer());
                        })
                .after(
                        2,
                        () -> {
                            island.check(
                                    end.noCollision(
                                                    player[0],
                                                    player[0].getBoundingBox().deflate(0.01))
                                            && player[0].getY() > 50,
                                    "Not buried: " + player[0].position());
                            for (Entity entity : island.all(Entity.class)) {
                                if (entity instanceof ContainerEntity container) {
                                    container.setLootTable(null);
                                    container.clearItemStacks();
                                }
                                if (!(entity instanceof ServerPlayer)
                                        && !(entity instanceof EndCrystal)) {
                                    entity.discard();
                                }
                            }
                            Arena.set(end, fence[0], Blocks.AIR.defaultBlockState());
                            chest(end, chest[0]).clearContent();
                            for (BlockPos pos :
                                    List.of(chest[0].above(2), chest[0].above(), chest[0])) {
                                Arena.set(end, pos, Blocks.AIR.defaultBlockState());
                            }
                            island.finish();
                        });
    }

    private static void things(Island island, BlockPos chest, int frames) {
        ServerLevel end = island.end;
        island.check(island.items() == 0, "Items: " + island.items());
        island.check(diamonds(end, chest) == 27, "Diamonds: " + diamonds(end, chest));
        List<ItemFrame> found = island.all(ItemFrame.class);
        island.check(
                found.size() == frames
                        && found.stream().allMatch(frame -> frame.getItem().is(Items.EMERALD)),
                "Frames: " + found);
        List<MinecartChest> carts = island.all(MinecartChest.class);
        // Asking for its items would fill it.
        long filled =
                carts.stream()
                        .filter(cart -> cart.getLootTable() == null)
                        .filter(cart ->
                                cart.getItem(0).is(Items.IRON_INGOT)
                                        && cart.getItem(0).getCount() == 5)
                        .count();
        long unopened = carts.stream().filter(cart -> cart.getLootTable() != null).count();
        island.check(
                carts.size() == 2 && filled == 1 && unopened == 1,
                "Carts: " + carts + ", filled " + filled + ", unopened " + unopened);
        List<ChestBoat> boats = island.all(ChestBoat.class);
        island.check(
                boats.size() == 1 && boats.getFirst().getItem(0).getCount() == 5,
                "Boats: " + boats);
    }

    private static void command(ServerLevel level, String line) {
        level.getServer()
                .getCommands()
                .performPrefixedCommand(level.getServer().createCommandSourceStack(), line);
    }

    /** The game stopped before it had saved everybody where they were brought. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "break_rescue", timeoutTicks = LONG)
    public void whoWasRescuedStaysSoAfterACrash(GameTestHelper helper) {
        Island island = new Island(helper, 402);
        ServerLevel end = island.end;
        Map<BlockPos, BlockState> before = new HashMap<>();
        Set<UUID> pets = new HashSet<>();
        ChunkPos[] home = new ChunkPos[1];
        Map<ChunkPos, CompoundTag> old = new HashMap<>();
        BlockPos[] gold = new BlockPos[1];
        CompoundTag[] oldChunk = new CompoundTag[1];
        ServerPlayer[] player = new ServerPlayer[1];
        int[] mined = new int[1];
        island.first(
                        () -> {
                            BlockPos at = island.surface(-50, -20);
                            home[0] = new ChunkPos(at);
                            Wolf wolf = island.put(EntityType.WOLF, at);
                            wolf.setOwnerUUID(new UUID(3, 95));
                            wolf.setTame(true, true);
                            pets.add(wolf.getUUID());
                            pets.add(island.put(EntityType.VILLAGER, at).getUUID());
                            for (int i = 0; i < 30; i++) {
                                // Not so many in one spot that they hurt each other already.
                                Husk husk =
                                        island.put(
                                                EntityType.HUSK, island.surface(-51 - i % 8, -22));
                                husk.setCustomName(Component.literal("Rosie " + i));
                                pets.add(husk.getUUID());
                            }
                            for (UUID pet : pets) {
                                ((Mob) end.getEntity(pet)).setNoAi(true);
                            }
                            // Something that stays, so that each chunk always has entities.
                            for (ChunkPos chunk : Island.chunks()) {
                                island.put(EntityType.MARKER, chunk.getMiddleBlockPosition(60));
                            }
                            gold[0] = island.surface(-105, 30).below();
                            Arena.set(end, gold[0], Blocks.GOLD_BLOCK.defaultBlockState());
                            before.putAll(island.blocks());
                            island.save();
                            for (ChunkPos chunk : Island.chunks()) {
                                entitiesOnDisk(end)
                                        .read(chunk)
                                        .join()
                                        .ifPresent(tag -> old.put(chunk, tag));
                            }
                            island.breakOff(WEST, false);
                        })
                .when(
                        () -> island.stage(WEST).equals("breaking"),
                        () -> {
                            Set<BlockPos> places = new HashSet<>();
                            for (UUID pet : pets) {
                                Entity entity = end.getEntity(pet);
                                places.add(entity.blockPosition());
                                island.check(
                                        onDisk(end, entity.chunkPosition()).contains(pet),
                                        "Saved where it is now");
                                island.check(
                                        !onDisk(end, home[0]).contains(pet), "Not where it was");
                            }
                            island.check(places.size() == pets.size(), "Not all in one spot");
                            island.save();
                            oldChunk[0] =
                                    end.getChunkSource()
                                            .chunkMap
                                            .read(new ChunkPos(gold[0]))
                                            .join()
                                            .orElseThrow();
                        })
                // Somebody mines all the time, away from the wave.
                .when(
                        () -> {
                            BlockPos at = new BlockPos(-90 - mined[0] % 20, 50, mined[0] / 20);
                            mined[0]++;
                            if (end.getBlockState(at).is(Blocks.END_STONE)) {
                                mine(end, at);
                                before.remove(at);
                            }
                            return mined[0] >= 60;
                        },
                        () -> {
                            island.check(!island.broken(WEST), "In the middle of the wave");
                            island.check(
                                    end.getBlockState(gold[0]).is(Blocks.GOLD_BLOCK),
                                    "The wave hasn't come there");
                            // Mined and written down, but its chunk isn't saved before the crash.
                            mine(end, gold[0]);
                            island.restart(
                                    () -> {
                                        old.forEach((chunk, tag) ->
                                                entitiesOnDisk(end).write(chunk, tag).join());
                                        end.getChunkSource()
                                                .chunkMap
                                                .write(new ChunkPos(gold[0]), oldChunk[0])
                                                .join();
                                    },
                                    () -> {
                                        // The first to log in, before the middle is loaded.
                                        player[0] = island.player(-150.5, 40, 0.5);
                                        island.check(
                                                end.getChunkSource().getChunkNow(-1, 0) == null,
                                                "The middle isn't loaded");
                                        ServerPlayConnectionEvents.JOIN
                                                .invoker()
                                                .onPlayReady(
                                                        player[0].connection,
                                                        null,
                                                        end.getServer());
                                    });
                        })
                .after(
                        100,
                        () -> {
                            island.check(
                                    player[0].getX() > -30 && player[0].getY() > 50,
                                    "On the ground: " + player[0].position());
                            pets(island, pets);
                            island.check(
                                    end.getBlockState(gold[0]).is(Blocks.GOLD_BLOCK),
                                    "Nobody has it");
                            IslandBreaks.restore(end);
                        })
                .when(
                        island::whole,
                        () -> {
                            island.same(before, "Back");
                            island.check(island.items() == 0, "Items: " + island.items());
                            pets(island, pets);
                            island.all(Mob.class).forEach(Entity::discard);
                            island.all(Marker.class).forEach(Entity::discard);
                            Arena.set(end, gold[0], Blocks.END_STONE.defaultBlockState());
                            island.finish();
                        });
    }

    private static void pets(Island island, Set<UUID> pets) {
        for (UUID pet : pets) {
            Entity entity = island.end.getEntity(pet);
            island.check(entity != null && entity.isAlive(), "Lost " + pet);
            island.check(
                    entity.getY() > 50
                            && !island.west.contains(
                                    entity.getBlockX(), entity.getBlockY() - 1, entity.getBlockZ()),
                    "In safety: " + entity);
        }
        island.check(island.all(Husk.class).size() == 30, "Each once");
    }

    private static Set<UUID> onDisk(ServerLevel end, ChunkPos at) {
        return entitiesOnDisk(end)
                .read(at)
                .join()
                .orElseGet(CompoundTag::new)
                .getList("Entities", Tag.TAG_COMPOUND)
                .stream()
                .map(tag -> ((CompoundTag) tag).getUUID("UUID"))
                .collect(Collectors.toSet());
    }

    /**
     * What came back is ridden away, and its new place isn't saved: once the server is killed then,
     * and once it is stopped after somebody has broken their boat there.
     */
    @GameTest(template = EMPTY_STRUCTURE, batch = "break_riders", timeoutTicks = LONG)
    public void whatIsRiddenAwayIsThereOnce(GameTestHelper helper) {
        Island island = new Island(helper, 404);
        ServerLevel end = island.end;
        Path files = island.files().resolve("slop_bosses.end_west");
        Map<BlockPos, BlockState> before = new HashMap<>();
        Map<String, byte[]> killed = new HashMap<>();
        ChestBoat[] boats = new ChestBoat[2];
        ServerPlayer[] players = new ServerPlayer[2];
        BlockPos[] gold = new BlockPos[1];
        island.first(
                        () -> {
                            for (int i = 0; i < 2; i++) {
                                boats[i] =
                                        island.put(
                                                EntityType.CHEST_BOAT, island.surface(-70, 10 * i));
                                boats[i].setItem(0, new ItemStack(Items.GOLD_INGOT, 5));
                            }
                            island.put(EntityType.ARMOR_STAND, island.surface(-50, 0));
                            gold[0] = island.surface(-105, 30).below();
                            Arena.set(end, gold[0], Blocks.GOLD_BLOCK.defaultBlockState());
                            before.putAll(island.blocks());
                            island.save();
                            island.breakOff(WEST, false);
                        })
                .when(
                        () -> island.stage(WEST).equals("breaking"),
                        () -> {
                            // Mined, built over, and then somebody puts back what they had mined.
                            mine(end, gold[0]);
                            Arena.set(end, gold[0], Blocks.DIRT.defaultBlockState());
                            loadedAgain(end, gold[0]);
                            Arena.set(end, gold[0], Blocks.GOLD_BLOCK.defaultBlockState());
                            loadedAgain(end, gold[0]);
                            mine(end, gold[0]);
                            before.remove(gold[0]);
                        })
                .when(() -> island.broken(WEST), () -> IslandBreaks.restore(end))
                .when(
                        island::whole,
                        () -> {
                            island.same(before, "Back");
                            island.check(end.getBlockState(gold[0]).isAir(), "They have it");
                            BlockPos middle = island.surface(8, -10);
                            for (int i = 0; i < 2; i++) {
                                boats[i] = (ChestBoat) end.getEntity(boats[i].getUUID());
                                players[i] = island.player(-70, middle.getY(), 10 * i);
                            }
                            // Saved with the first player, as every few minutes.
                            island.check(players[0].startRiding(boats[0], true), "Rides");
                            end.getServer().getPlayerList().saveAll();
                            // Another stands on something that isn't of the island.
                            Pig pig = island.put(EntityType.PIG, island.surface(8, 0));
                            pig.setNoAi(true);
                            island.check(
                                    island.all(ArmorStand.class).getFirst().startRiding(pig, true),
                                    "Rides");
                            island.check(players[1].startRiding(boats[1], true), "Rides");
                            for (ChestBoat boat : boats) {
                                boat.moveTo(8, middle.getY(), -10);
                            }
                            end.save(null, true, false);
                            UUID stand = island.all(ArmorStand.class).getFirst().getUUID();
                            edit(
                                    files.resolve("changes.dat"),
                                    tag ->
                                            island.check(
                                                    tag.getList("seen", Tag.TAG_COMPOUND).stream()
                                                            .map(seen -> (CompoundTag) seen)
                                                            .anyMatch(seen ->
                                                                    seen.getUUID("entity")
                                                                                    .equals(stand)
                                                                            && seen.getLong("chunk")
                                                                                    == new ChunkPos(
                                                                                                    pig
                                                                                                            .blockPosition())
                                                                                            .toLong()),
                                                    "Known where it rides: " + tag.get("seen")));
                            // The server is killed now. That is looked at later.
                            for (String name : List.of("land.dat", "things.dat", "changes.dat")) {
                                killed.put(name, read(files.resolve(name)));
                            }

                            // Or it goes on, and is stopped right after this.
                            players[1].stopRiding();
                            boats[1].discard();
                            IslandBreaks.reload(end);
                            island.check(
                                    IslandBreaks.status(end).isEmpty(),
                                    "Gone for good: " + IslandBreaks.status(end));
                            island.scene.leave(players[0]);
                            island.scene.leave(players[1]);
                            island.restart(() -> {
                                try {
                                    Files.createDirectories(files);
                                    for (var file : killed.entrySet()) {
                                        Files.write(files.resolve(file.getKey()), file.getValue());
                                    }
                                } catch (IOException e) {
                                    throw new UncheckedIOException(e);
                                }
                            });
                        })
                .after(2, () -> IslandBreaks.restore(end))
                .when(
                        island::whole,
                        () -> {
                            List<ChestBoat> found = island.all(ChestBoat.class);
                            island.check(
                                    found.size() == 1
                                            && found.getFirst()
                                                    .getUUID()
                                                    .equals(boats[1].getUUID()),
                                    "Only the one that nobody was saved with: " + found);
                            List<ArmorStand> stands = island.all(ArmorStand.class);
                            island.check(
                                    stands.size() == 1 && stands.getFirst().isPassenger(),
                                    "Still where it rode: " + stands);
                            found.getFirst().clearItemStacks();
                            found.getFirst().discard();
                            stands.getFirst().discard();
                            island.all(Pig.class).forEach(Entity::discard);
                            Arena.set(end, gold[0], Blocks.END_STONE.defaultBlockState());
                            island.finish();
                        });
    }

    private static void loadedAgain(ServerLevel end, BlockPos at) {
        ServerChunkEvents.CHUNK_LOAD.invoker().onChunkLoad(end, end.getChunkAt(at));
    }

    private static byte[] read(Path file) {
        try {
            return Files.readAllBytes(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** It breaks again before the game has saved that it was whole, and that is called off. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "break_again", timeoutTicks = LONG)
    public void whatGoesWhileItIsWarnedAgainStaysGone(GameTestHelper helper) {
        Island island = new Island(helper, 403);
        ServerLevel end = island.end;
        ItemFrame[] frames = new ItemFrame[3];
        island.first(
                        () -> {
                            for (int i = 0; i < frames.length; i++) {
                                BlockPos at = island.surface(-50 - 20 * i, -20);
                                Arena.set(end, at, Blocks.STONE.defaultBlockState());
                                frames[i] = new ItemFrame(end, at.above(), Direction.UP);
                                frames[i].setItem(new ItemStack(Items.EMERALD, 1));
                                end.addFreshEntity(frames[i]);
                            }
                            island.breakOff(WEST, false);
                        })
                .when(() -> island.broken(WEST), () -> IslandBreaks.restore(end))
                .when(
                        island::whole,
                        () -> {
                            island.breakOff(WEST, false);
                            // Before anything of this time is written.
                            end.getEntity(frames[0].getUUID()).discard();
                            IslandBreaks.restore(end);
                            island.check(island.stage(WEST).equals("saving"), "Called off");
                            island.restart(() -> {});
                        })
                .after(2, () -> frames(island, 2))
                .first(() -> island.breakOff(WEST, false))
                .when(() -> island.broken(WEST), () -> IslandBreaks.restore(end))
                .when(island::whole, () -> island.breakOff(WEST, false))
                .after(
                        200,
                        () -> {
                            island.check(island.stage(WEST).equals("warning"), "Still warned");
                            end.getEntity(frames[1].getUUID()).discard();
                            IslandBreaks.restore(end);
                            island.restart(() -> {});
                        })
                .after(
                        2,
                        () -> {
                            frames(island, 1);
                            island.all(ItemFrame.class).forEach(Entity::discard);
                            for (ItemFrame frame : frames) {
                                mine(end, frame.blockPosition().below());
                            }
                            island.finish();
                        });
    }

    private static void frames(Island island, int left) {
        island.check(
                IslandBreaks.status(island.end).isEmpty(),
                "Nothing is missing: " + IslandBreaks.status(island.end));
        List<ItemFrame> found = island.all(ItemFrame.class);
        island.check(found.size() == left, "Frames: " + found);
    }

    private static void edit(Path file, Consumer<CompoundTag> change) {
        try {
            CompoundTag tag = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            change.accept(tag);
            NbtIo.writeCompressed(tag, file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void rename(CompoundTag land, String from, String to) {
        for (Tag section : land.getList("sections", Tag.TAG_COMPOUND)) {
            for (Tag state : ((CompoundTag) section).getList("palette", Tag.TAG_COMPOUND)) {
                if (((CompoundTag) state).getString("Name").equals(from)) {
                    ((CompoundTag) state).putString("Name", to);
                }
            }
        }
    }

    /** A mod is taken out while its blocks are only in the files, and comes back later. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "break_mods", timeoutTicks = LONG)
    public void whatNobodyKnowsAnyMoreIsKept(GameTestHelper helper) {
        Island island = new Island(helper, 401);
        ServerLevel end = island.end;
        Map<BlockPos, BlockState> before = new HashMap<>();
        BlockPos[] strange = new BlockPos[1];
        Path land = island.files().resolve("slop_bosses.end_west/land.dat");
        Path things = island.files().resolve("slop_bosses.end_west/things.dat");
        Path kept = island.files().resolveSibling("slop_bosses_kept");
        island.first(
                        () -> {
                            strange[0] = island.surface(-60, 10);
                            Arena.set(end, strange[0], Blocks.LAPIS_BLOCK.defaultBlockState());
                            before.putAll(island.blocks());
                            island.breakOff(WEST, false);
                        })
                .when(
                        () -> island.broken(WEST),
                        () -> {
                            // Boxes put where the ground was. Each drops once, one with its
                            // content.
                            BlockPos at = strange[0].offset(3, -4, 0);
                            Arena.set(end, at, Blocks.SHULKER_BOX.defaultBlockState());
                            Arena.set(end, at.east(), Blocks.SHULKER_BOX.defaultBlockState());
                            ((ShulkerBoxBlockEntity) end.getBlockEntity(at))
                                    .setItem(0, new ItemStack(Items.DIAMOND, 3));
                            edit(
                                    land,
                                    tag -> {
                                        rename(tag, "minecraft:lapis_block", "gone:block");
                                        // With a config that lets nothing of the players' go.
                                        tag.getCompound("rules").putString("mode", "off");
                                    });
                            edit(
                                    things,
                                    tag -> {
                                        CompoundTag beast = new CompoundTag();
                                        beast.putString("id", "gone:beast");
                                        beast.putUUID("UUID", new UUID(3, 95));
                                        ListTag pos = new ListTag();
                                        pos.add(DoubleTag.valueOf(-90));
                                        pos.add(DoubleTag.valueOf(60));
                                        pos.add(DoubleTag.valueOf(5));
                                        beast.put("Pos", pos);
                                        tag.getList("entities", Tag.TAG_COMPOUND).add(beast);
                                    });
                            IslandBreaks.reload(end);
                            IslandBreaks.restore(end);
                        })
                .when(
                        island::whole,
                        () -> {
                            ChunkPos hole = new ChunkPos(strange[0]);
                            Map<BlockPos, BlockState> now = island.blocks();
                            before.forEach((pos, state) -> {
                                boolean waits =
                                        new ChunkPos(pos).equals(hole)
                                                && island.west.contains(
                                                        pos.getX(), pos.getY(), pos.getZ());
                                if (!state.is(Blocks.FIRE) && (now.get(pos) == state) == waits) {
                                    island.check(false, "Wrong at " + pos.toShortString());
                                }
                            });
                            try (var files = Files.list(kept)) {
                                island.check(files.count() == 1, "The beast is written down");
                            } catch (IOException e) {
                                throw new UncheckedIOException(e);
                            }
                            island.check(
                                    IslandBreaks.breakOff(end, WEST, null, false).isPresent(),
                                    "Its files aren't written over");
                            island.save();
                        })
                .after(
                        100,
                        () -> {
                            island.check(Files.exists(land), "The files stay");
                            edit(land, tag -> rename(tag, "gone:block", "minecraft:lapis_block"));
                            IslandBreaks.reload(end);
                            island.check(IslandBreaks.restore(end), "Again");
                        })
                .when(
                        island::whole,
                        () -> {
                            island.same(before, "All of it");
                            List<ItemStack> boxes =
                                    island.all(ItemEntity.class).stream()
                                            .map(ItemEntity::getItem)
                                            .toList();
                            island.check(
                                    boxes.size() == 2
                                            && boxes.stream()
                                                    .allMatch(box ->
                                                            box.is(Items.SHULKER_BOX)
                                                                    && box.getCount() == 1),
                                    "Boxes: " + boxes);
                            // Once more, and this time the mod is gone for good.
                            island.breakOff(WEST, false);
                        })
                .when(
                        () -> island.broken(WEST),
                        () -> {
                            edit(land, tag -> rename(tag, "minecraft:lapis_block", "gone:block"));
                            IslandBreaks.reload(end);
                            IslandBreaks.restore(end);
                        })
                .when(
                        island::whole,
                        () -> {
                            command(end, "slop_bosses island give_up slop_bosses:end_west");
                            island.check(island.whole(), "It only asks");
                            command(end, "slop_bosses island give_up slop_bosses:end_west confirm");
                            island.check(!island.whole(), "The rest comes");
                        })
                .when(
                        // It is known after a crash, too.
                        () -> island.changed(WEST) > 100,
                        () -> {
                            IslandBreaks.reload(end);
                            IslandBreaks.restore(end);
                        })
                .when(
                        island::whole,
                        () -> {
                            before.remove(strange[0]);
                            island.same(before, "All but what nobody knows");
                            try (var files = Files.walk(kept)) {
                                island.check(
                                        files.filter(file -> file.endsWith("land.dat")).count()
                                                == 1,
                                        "A copy of the files");
                            } catch (IOException e) {
                                throw new UncheckedIOException(e);
                            }
                            island.finish();
                        });
    }

    private static void use(ServerPlayer player, BlockPos on) {
        player.getMainHandItem()
                .useOn(
                        new UseOnContext(
                                player,
                                InteractionHand.MAIN_HAND,
                                new BlockHitResult(Vec3.atCenterOf(on), Direction.UP, on, false)));
    }
}
