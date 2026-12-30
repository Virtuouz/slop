package io.github.virtuouz.slop.poi.locate;

import com.mojang.datafixers.util.Pair;
import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.impl.Settings;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The search beside the server thread against the game's own, in the nether and the end, which have
 * real terrain here. The test data adds places on the ground and under it to the end, as the flat
 * overworld has none. This mod is tested without the Slop core, so the command uses its own thread.
 */
public final class LocateGameTest implements FabricGameTest {
    private static final Searches.Cancel NEVER = cancelAfter(Integer.MAX_VALUE);

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiLocate1", timeoutTicks = 6000)
    public void findsWhatLocateFindsBelowACeiling(GameTestHelper helper) {
        same(helper, Level.NETHER, one(helper, "slop_poi", "below_ceiling"), 1000);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiLocate2", timeoutTicks = 6000)
    public void findsWhatLocateFindsOnAFloatingIsland(GameTestHelper helper) {
        same(helper, Level.END, one(helper, "slop_poi", "floating_island"), 3000);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiLocate3", timeoutTicks = 6000)
    public void findsWhatLocateFindsOnAndUnderTheGround(GameTestHelper helper) {
        same(helper, Level.END, one(helper, "slop_poi_test", "end_surface"), 9000);
        same(helper, Level.END, one(helper, "slop_poi_test", "end_underground"), 15000);
        helper.succeed();
    }

    /** Several kinds in two structure sets, of which the nearest counts. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiLocate4", timeoutTicks = 6000)
    public void findsWhatLocateFindsForATag(GameTestHelper helper) {
        Registry<Structure> registry = registry(helper);
        HolderSet<Structure> tag =
                registry.getTag(
                                TagKey.create(
                                        Registries.STRUCTURE,
                                        ResourceLocation.fromNamespaceAndPath(
                                                "slop_poi_test", "end")))
                        .orElseThrow();
        same(helper, Level.END, tag, 21000);
        helper.succeed();
    }

    /** Both searches from a few spots: before the chunks exist and after. */
    private static void same(
            GameTestHelper helper,
            ResourceKey<Level> dimension,
            HolderSet<Structure> structures,
            int start) {
        ServerLevel level = helper.getLevel().getServer().getLevel(dimension);
        for (int i = 0; i < 3; i++) {
            BlockPos from = new BlockPos(start + i * 1700, 64, -start);
            Pair<BlockPos, Holder<Structure>> before = search(level, structures, from);
            Pair<BlockPos, Holder<Structure>> game = vanilla(level, structures, from);
            Pair<BlockPos, Holder<Structure>> after = search(level, structures, from);
            helper.assertTrue(game != null, "The game found nothing from " + from);
            helper.assertTrue(
                    matches(game, before), "From " + from + ": " + before + ", not " + game);
            helper.assertTrue(
                    matches(game, after), "Later from " + from + ": " + after + ", not " + game);
        }
    }

    /** A chunk on disk says what it has, whatever would be made there today. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiLocate5", timeoutTicks = 6000)
    public void aSavedPlaceIsFoundAsTheGameFindsIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
        HolderSet<Structure> structures = one(helper, "slop_poi", "below_ceiling");
        BlockPos from = new BlockPos(-9000, 64, 9000);
        Pair<BlockPos, Holder<Structure>> made = vanilla(level, structures, from);
        // Only a finished chunk is saved before it is unloaded.
        ChunkPos chunk = new ChunkPos(made.getFirst());
        level.getChunk(chunk.x, chunk.z, ChunkStatus.FULL);
        level.getChunkSource().save(true);
        Settings before = SlopPoi.settings();
        try {
            set(new Settings(false, before.distance(), List.of()));
            Pair<BlockPos, Holder<Structure>> game = vanilla(level, structures, from);
            Pair<BlockPos, Holder<Structure>> mine = search(level, structures, from);
            helper.assertTrue(matches(made, game), "The game lost it: " + game);
            helper.assertTrue(matches(game, mine), mine + ", not " + game);
        } finally {
            set(before);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiLocate6", timeoutTicks = 6000)
    public void nothingNewIsFoundThatTheSettingsForbid(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
        HolderSet<Structure> structures = one(helper, "slop_poi", "below_ceiling");
        BlockPos from = new BlockPos(20000, 64, 20000);
        Settings before = SlopPoi.settings();
        helper.assertTrue(search(level, structures, from) != null, "Nothing to forbid");
        try {
            for (Settings off :
                    List.of(
                            new Settings(false, before.distance(), List.of()),
                            new Settings(
                                    true,
                                    before.distance(),
                                    List.of("slop_poi_test:nether_hall")))) {
                set(off);
                // Still looking after far more spots than it takes without them.
                Locate.Answer answer =
                        Locate.search(Locate.copy(level, structures, from), cancelAfter(600));
                helper.assertTrue(answer == null, "With " + off + ": " + answer);
            }
        } finally {
            set(before);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiLocate7")
    public void aCancelledSearchReadsNothingAndEnds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
        Locate.Input input =
                Locate.copy(level, one(helper, "slop_poi", "below_ceiling"), BlockPos.ZERO);
        helper.assertTrue(Locate.search(input, cancelAfter(0)) == null, "It went on");
        helper.succeed();
    }

    /** A dimension without any spot answers at once. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiLocate7")
    public void nothingWhereNothingCanBe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Locate.Answer answer =
                Locate.search(
                        Locate.copy(level, one(helper, "slop_poi", "below_ceiling"), BlockPos.ZERO),
                        NEVER);
        helper.assertTrue(answer != null && answer.found() == null, "Found: " + answer);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiLocate8", timeoutTicks = 6000)
    public void theCommandSaysItSearchesAndAnswersOnlyTheLast(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel level = server.getLevel(Level.NETHER);
        List<Component> said = new ArrayList<>();
        var source =
                server.createCommandSourceStack()
                        .withSource(listener(said))
                        .withLevel(level)
                        .withPosition(new Vec3(-20000, 64, -20000));
        server.getCommands()
                .performPrefixedCommand(source, "slop_poi locate slop_poi:below_ceiling");
        server.getCommands()
                .performPrefixedCommand(source, "slop_poi locate slop_poi:below_ceiling");
        helper.assertTrue(
                said.size() == 2 && said.get(1).getString().startsWith("Searching for "),
                "Not told at once: " + said);
        AtomicInteger waited = new AtomicInteger();
        helper.succeedWhen(() -> {
            helper.assertTrue(said.size() > 2, "No answer yet");
            // Time for a second answer, which must not come.
            helper.assertTrue(waited.incrementAndGet() > 40, "waiting");
            helper.assertTrue(said.size() == 3, "Answered twice: " + said);
            helper.assertTrue(
                    said.get(2).getContents() instanceof TranslatableContents text
                            && text.getKey().equals("commands.locate.structure.success"),
                    "Not the answer of /locate: " + said.get(2));
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiLocate7")
    public void theCommandRefusesOtherStructures(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        List<Component> said = new ArrayList<>();
        server.getCommands()
                .performPrefixedCommand(
                        server.createCommandSourceStack().withSource(listener(said)),
                        "slop_poi locate minecraft:fortress");
        helper.assertTrue(
                said.size() == 1
                        && said.get(0)
                                .getString()
                                .contains("minecraft:fortress isn’t a Slop POI structure."),
                "Said: " + said);
        helper.succeed();
    }

    private record Nothing() {}

    @GameTest(template = EMPTY_STRUCTURE, batch = "slopPoiLocate7", timeoutTicks = 4000)
    public void theOwnThreadDropsAndReports(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Searches searches = new OwnThread();
        List<String> got = new ArrayList<>();
        Supplier<Nothing> nothing = Nothing::new;
        searches.search(
                server, "unwanted", () -> false, nothing, (in, c) -> "x", got::add, () -> {});
        searches.search(
                server, "replaced", () -> true, nothing, (in, c) -> "old", got::add, () -> {});
        searches.search(
                server, "replaced", () -> true, nothing, (in, c) -> "new", got::add, () -> {});
        searches.search(
                server,
                "broken",
                () -> true,
                nothing,
                (in, c) -> {
                    throw new IllegalStateException("A test of a failing search");
                },
                (String answer) -> got.add(answer),
                () -> got.add("failed"));
        // Test ticks race ahead of a busy computer's other threads. Which is seen first can differ.
        helper.succeedWhen(() ->
                helper.assertTrue(
                        got.size() == 2 && got.contains("new") && got.contains("failed"),
                        "Got " + got));
    }

    private static CommandSource listener(List<Component> said) {
        return new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                said.add(message);
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
    }

    private static Searches.Cancel cancelAfter(int asked) {
        AtomicInteger left = new AtomicInteger(asked);
        return new Searches.Cancel() {
            @Override
            public boolean cancelled() {
                return left.getAndDecrement() <= 0;
            }

            @Override
            @Nullable
            public <T> T unlessCancelled(Supplier<T> start) {
                return left.get() <= 0 ? null : start.get();
            }
        };
    }

    private static Registry<Structure> registry(GameTestHelper helper) {
        return helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
    }

    private static HolderSet<Structure> one(GameTestHelper helper, String namespace, String path) {
        return HolderSet.direct(
                registry(helper)
                        .getHolderOrThrow(
                                ResourceKey.create(
                                        Registries.STRUCTURE,
                                        ResourceLocation.fromNamespaceAndPath(namespace, path))));
    }

    @Nullable
    private static Pair<BlockPos, Holder<Structure>> search(
            ServerLevel level, HolderSet<Structure> structures, BlockPos from) {
        return Locate.search(Locate.copy(level, structures, from), NEVER).found();
    }

    @Nullable
    private static Pair<BlockPos, Holder<Structure>> vanilla(
            ServerLevel level, HolderSet<Structure> structures, BlockPos from) {
        return level.getChunkSource()
                .getGenerator()
                .findNearestMapStructure(level, structures, from, Locate.RINGS, false);
    }

    private static boolean matches(
            Pair<BlockPos, Holder<Structure>> one, Pair<BlockPos, Holder<Structure>> other) {
        return one != null
                && other != null
                && one.getFirst().equals(other.getFirst())
                && one.getSecond().value() == other.getSecond().value();
    }

    private static void set(Settings settings) {
        try {
            Field field = SlopPoi.class.getDeclaredField("settings");
            field.setAccessible(true);
            field.set(null, settings);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
