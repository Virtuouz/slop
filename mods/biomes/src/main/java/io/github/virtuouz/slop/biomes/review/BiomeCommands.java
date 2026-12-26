package io.github.virtuouz.slop.biomes.review;

import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.Command;
import io.github.virtuouz.slop.biomes.SlopBiomes;
import io.github.virtuouz.slop.biomes.assemble.Assembler;
import io.github.virtuouz.slop.biomes.data.Problem;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;

/** {@code /slop_biomes}, for those who write biomes. */
public final class BiomeCommands {
    private BiomeCommands() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                dispatcher.register(
                        literal(SlopBiomes.MOD_ID)
                                .requires(source -> source.hasPermission(2))
                                .then(literal("check").executes(c -> check(c.getSource())))));
    }

    private static int check(CommandSourceStack source) {
        for (String line : check(source.getServer())) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return Command.SINGLE_SUCCESS;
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
        long whole = result.biomes().values().stream().filter(made -> made.own().whole()).count();
        lines.add(whole + " of " + result.biomes().size() + " biomes from files can be used.");
        lines.add("The world takes over changed files when it is started again.");
        return lines;
    }
}
