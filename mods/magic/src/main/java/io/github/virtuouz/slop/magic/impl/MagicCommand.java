package io.github.virtuouz.slop.magic.impl;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.magic.api.Source;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.impl.cast.Cooldowns;
import io.github.virtuouz.slop.magic.impl.data.MagicData;
import io.github.virtuouz.slop.magic.impl.data.Spell;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /slopmagic cast <spell> [strength] [blow]} casts where the player who runs it looks,
 * whatever they hold and without a rest. {@code /slopmagic rest} ends all their rests.
 */
public final class MagicCommand {
    private static final String SPELL = "spell";
    private static final String STRENGTH = "strength";
    private static final String BLOW = "blow";

    private MagicCommand() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) ->
                dispatcher.register(
                        Commands.literal("slopmagic")
                                .requires(
                                        source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(Commands.literal("cast").then(spell()))
                                .then(Commands.literal("rest").executes(MagicCommand::rest))));
    }

    private static com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack, ?> spell() {
        return Commands.argument(SPELL, ResourceLocationArgument.id())
                .suggests((context, builder) ->
                        SharedSuggestionProvider.suggestResource(
                                context.getSource()
                                        .registryAccess()
                                        .lookupOrThrow(MagicData.SPELLS)
                                        .listElementIds()
                                        .map(ResourceKey::location),
                                builder))
                .executes(context -> cast(context, 1, MagicConfig.get().blow()))
                .then(
                        Commands.argument(STRENGTH, DoubleArgumentType.doubleArg(0, 10))
                                .executes(context ->
                                        cast(
                                                context,
                                                DoubleArgumentType.getDouble(context, STRENGTH),
                                                MagicConfig.get().blow()))
                                .then(
                                        Commands.argument(
                                                        BLOW, DoubleArgumentType.doubleArg(0, 1000))
                                                .executes(context ->
                                                        cast(
                                                                context,
                                                                DoubleArgumentType.getDouble(
                                                                        context, STRENGTH),
                                                                DoubleArgumentType.getDouble(
                                                                        context, BLOW)))));
    }

    private static int cast(
            CommandContext<CommandSourceStack> context, double strength, double blow)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ResourceLocation spell = ResourceLocationArgument.getId(context, SPELL);
        if (MagicData.spell(player.registryAccess(), spell).isEmpty()) {
            context.getSource()
                    .sendFailure(
                            Component.translatable(
                                    "commands.slop_magic.unknown", spell.toString()));
            return 0;
        }
        if (!Spells.cast(player, spell, new Source(Source.COMMAND, strength, blow, false))) {
            context.getSource().sendFailure(Component.translatable("commands.slop_magic.not_now"));
            return 0;
        }
        context.getSource()
                .sendSuccess(
                        () ->
                                Component.translatable(
                                        "commands.slop_magic.cast",
                                        Spell.name(spell),
                                        Math.round(strength * 100)),
                        false);
        return 1;
    }

    private static int rest(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        Cooldowns.end(context.getSource().getPlayerOrException());
        context.getSource()
                .sendSuccess(() -> Component.translatable("commands.slop_magic.rested"), false);
        return 1;
    }
}
