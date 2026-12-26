package io.github.virtuouz.slop.biomes.growth;

import static com.mojang.brigadier.arguments.LongArgumentType.getLong;
import static com.mojang.brigadier.arguments.LongArgumentType.longArg;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import io.github.virtuouz.slop.biomes.SlopBiomes;
import io.github.virtuouz.slop.biomes.assemble.Assembler;
import io.github.virtuouz.slop.biomes.data.Mistake;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;

/**
 * {@code /slop_biomes grow}: puts a thing where one stands, as its file is now. So a tree can be
 * tried out without a new world.
 */
public final class GrowCommand {
    private GrowCommand() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> {
            var seed =
                    argument("seed", longArg())
                            .executes(c -> grow(c.getSource(), id(c), getLong(c, "seed")));
            var thing =
                    argument("thing", ResourceLocationArgument.id())
                            .executes(c -> grow(c.getSource(), id(c), anySeed(c.getSource())))
                            .then(seed);
            dispatcher.register(
                    literal(SlopBiomes.MOD_ID)
                            .requires(source -> source.hasPermission(2))
                            .then(literal("grow").then(thing)));
        });
    }

    private static String id(CommandContext<CommandSourceStack> context) {
        return ResourceLocationArgument.getId(context, "thing").toString();
    }

    private static long anySeed(CommandSourceStack source) {
        return source.getLevel().getRandom().nextInt(1_000_000);
    }

    private static int grow(CommandSourceStack source, String id, long seed) {
        try {
            Kind kind = thing(source.getServer(), id);
            BlockPos foot = BlockPos.containing(source.getPosition());
            if (!Grower.place(source.getLevel(), kind, foot, seed)) {
                source.sendFailure(Component.literal("There is no room for " + id + " here."));
                return 0;
            }
        } catch (Mistake e) {
            source.sendFailure(Component.literal(id + ": " + e.getMessage()));
            return 0;
        }
        source.sendSuccess(
                () -> Component.literal(id + " with the seed " + seed + " stands here."), false);
        return Command.SINGLE_SUCCESS;
    }

    private static Kind thing(MinecraftServer server, String id) {
        return Assembler.thing(
                server.getResourceManager(),
                new Assembler.Game() {
                    @Override
                    public <T> MappedRegistry<T> registry(ResourceKey<? extends Registry<T>> key) {
                        return (MappedRegistry<T>) server.registryAccess().<T>registryOrThrow(key);
                    }
                },
                id);
    }
}
