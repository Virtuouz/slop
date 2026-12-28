package io.github.virtuouz.slop.biomes.review;

import static com.mojang.brigadier.arguments.IntegerArgumentType.getInteger;
import static com.mojang.brigadier.arguments.IntegerArgumentType.integer;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.virtuouz.slop.biomes.SlopBiomes;
import io.github.virtuouz.slop.biomes.assemble.Assembler;
import io.github.virtuouz.slop.biomes.data.Problem;
import io.github.virtuouz.slop.biomes.growth.GrowCommand;
import io.github.virtuouz.slop.biomes.layer.Layer;
import io.github.virtuouz.slop.biomes.layer.LayerMaker;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;

/** {@code /slop_biomes}, for those who write biomes. */
public final class BiomeCommands {
    /** How many points a map has across. */
    private static final int SIDE = 1024;

    private static final int USUAL_SIZE = 8 * SIDE;
    private static final int LARGEST = 128 * SIDE;

    private BiomeCommands() {}

    /** What whoever changed a file should know, as neither {@code /reload} nor we can do it. */
    private static final String NO_RELOAD =
            "Biomes can't be reloaded while a world runs: the game fixes them when it starts. Start"
                    + " the server (or leave and open the world) again for changed files and"
                    + " settings. /slop_biomes check reads the files as they are now and lists what"
                    + " is wrong.";

    public static void register() {
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            if (!SlopBiomes.all(server.registryAccess()).isEmpty()) {
                SlopBiomes.LOGGER.info("{}", NO_RELOAD);
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                dispatcher.register(
                        literal(SlopBiomes.MOD_ID)
                                .requires(source -> source.hasPermission(2))
                                .then(literal("check").executes(c -> check(c.getSource())))
                                .then(
                                        literal("reload")
                                                .executes(c ->
                                                        say(c.getSource(), List.of(NO_RELOAD))))
                                .then(literal("list").executes(c -> list(c.getSource())))
                                .then(literal("here").executes(c -> here(c.getSource())))
                                .then(GrowCommand.command())
                                .then(nearest())
                                .then(
                                        literal("map")
                                                .executes(c -> map(c.getSource(), USUAL_SIZE))
                                                .then(
                                                        argument("blocks", integer(SIDE, LARGEST))
                                                                .executes(c ->
                                                                        map(
                                                                                c.getSource(),
                                                                                getInteger(
                                                                                        c,
                                                                                        "blocks")))))));
    }

    private static int list(CommandSourceStack source) {
        return say(source, BiomeList.lines(source.getServer()));
    }

    private static int here(CommandSourceStack source) {
        return say(
                source, Here.lines(source.getLevel(), BlockPos.containing(source.getPosition())));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> nearest() {
        return literal("nearest")
                .then(
                        argument("biome", ResourceLocationArgument.id())
                                .suggests((c, builder) ->
                                        SharedSuggestionProvider.suggestResource(
                                                SlopBiomes.all(c.getSource().registryAccess())
                                                        .stream()
                                                        .map(OwnBiome::id),
                                                builder))
                                .executes(c -> nearest(c, Nearest.USUAL_WITHIN))
                                .then(
                                        argument("within", integer(SIDE, Nearest.LARGEST_WITHIN))
                                                .executes(
                                                        c -> nearest(c, getInteger(c, "within")))));
    }

    private static int nearest(CommandContext<CommandSourceStack> c, int within) {
        return Nearest.search(c.getSource(), ResourceLocationArgument.getId(c, "biome"), within);
    }

    private static int say(CommandSourceStack source, List<String> lines) {
        for (String line : lines) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    /** Draws the dimension around the one who asks, and says what is on the map. */
    private static int map(CommandSourceStack source, int blocks) {
        ServerLevel level = source.getLevel();
        String dimension = level.dimension().location().toString();
        Layer layer = Layer.of(level.getChunkSource().randomState().sampler());
        if (layer == null) {
            source.sendFailure(Component.literal("No biome from files is in " + dimension + "."));
            return 0;
        }
        int x = (int) source.getPosition().x;
        int z = (int) source.getPosition().z;
        source.sendSuccess(() -> Component.literal("Drawing " + dimension + " ..."), false);
        // Takes seconds, which the world shouldn't wait for.
        Thread.ofPlatform()
                .daemon()
                .name("Slop Biomes map")
                .start(() -> {
                    Survey survey = Survey.of(layer, x, z, SIDE, blocks / SIDE);
                    Path file =
                            FabricLoader.getInstance()
                                    .getGameDir()
                                    .resolve(SlopBiomes.MOD_ID)
                                    .resolve(
                                            String.join(
                                                            "_",
                                                            dimension.replaceAll("[:/]", "_"),
                                                            "" + level.getSeed(),
                                                            "" + x,
                                                            "" + z,
                                                            "" + blocks)
                                                    + ".png");
                    List<Component> lines = new ArrayList<>(describe(survey));
                    try {
                        survey.draw(file);
                        lines.add(Component.literal(file.toString()));
                    } catch (IOException e) {
                        SlopBiomes.LOGGER.error("Could not write {}", file, e);
                        lines.add(Component.literal("Could not write " + file));
                    }
                    source.getServer()
                            .execute(() -> lines.forEach(l -> source.sendSuccess(() -> l, false)));
                });
        return Command.SINGLE_SUCCESS;
    }

    /** One line per biome of ours, in its color on the map. */
    static List<Component> describe(Survey survey) {
        List<Component> lines = new ArrayList<>();
        for (Survey.Found found : survey.found()) {
            String nearest =
                    found.nearest() < 0
                            ? "not on this map"
                            : "nearest " + found.nearest() + " blocks from its middle";
            lines.add(
                    Component.literal("\u25A0 ")
                            .withColor(survey.color(found.biome()))
                            .append(
                                    Component.literal(
                                                    Survey.name(found.biome())
                                                            + ": "
                                                            + Survey.percent(found.ofAll())
                                                            + " of the map, "
                                                            + Survey.percent(found.ofItsLand())
                                                            + " of the land it may take (file: "
                                                            + survey.layer().asked(found.biome())
                                                            + "), "
                                                            + nearest)
                                            .withStyle(ChatFormatting.WHITE)));
        }
        lines.add(
                Component.literal(
                        "All of ours: " + Survey.percent(survey.ours()) + " of the land."));
        survey.layer().notes().forEach(note -> lines.add(Component.literal(note)));
        return lines;
    }

    private static int check(CommandSourceStack source) {
        return say(source, check(source.getServer()));
    }

    /** Reads the files as they are now. After {@code /reload} that includes changed ones. */
    public static List<String> check(MinecraftServer server) {
        Assembler.Result result =
                Assembler.assemble(
                        server.getResourceManager(),
                        new Assembler.Game() {
                            @Override
                            public <T> MappedRegistry<T> registry(
                                    ResourceKey<? extends Registry<T>> key) {
                                return (MappedRegistry<T>)
                                        server.registryAccess().<T>registryOrThrow(key);
                            }
                        });
        List<String> lines = new ArrayList<>();
        result.problems().stream().map(Problem::describe).forEach(lines::add);
        Registry<Biome> registry = server.registryAccess().registryOrThrow(Registries.BIOME);
        result.biomes().values().stream()
                .filter(made -> made.own().whole())
                .map(made -> LayerMaker.cutsIslands(registry, made.own()))
                .filter(Objects::nonNull)
                .forEach(lines::add);
        long whole = result.biomes().values().stream().filter(made -> made.own().whole()).count();
        lines.add(whole + " of " + result.biomes().size() + " biomes from files can be used.");
        lines.add("The world takes over changed files when it is started again.");
        return lines;
    }
}
