package io.github.virtuouz.slop.biomes.growth;

import static com.mojang.brigadier.arguments.LongArgumentType.getLong;
import static com.mojang.brigadier.arguments.LongArgumentType.longArg;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.virtuouz.slop.biomes.assemble.Assembler;
import io.github.virtuouz.slop.biomes.data.Mistake;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * {@code /slop_biomes grow}: puts a thing where one stands, as its file is now. So a tree can be
 * tried out without a new world.
 */
public final class GrowCommand {
    private GrowCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        var seed = argument("seed", longArg()).executes(c -> grow(c, getLong(c, "seed")));
        var thing =
                argument("thing", ResourceLocationArgument.id())
                        .executes(c ->
                                grow(c, c.getSource().getLevel().getRandom().nextInt(1_000_000)));
        return literal("grow").then(thing.then(seed));
    }

    private static int grow(CommandContext<CommandSourceStack> context, long seed) {
        CommandSourceStack source = context.getSource();
        String id = ResourceLocationArgument.getId(context, "thing").toString();
        try {
            Kind kind = Assembler.thing(source.getServer().getResourceManager(), id);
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
}
