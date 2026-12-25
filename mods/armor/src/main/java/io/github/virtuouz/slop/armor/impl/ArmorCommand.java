package io.github.virtuouz.slop.armor.impl;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.core.api.gear.score.TierRange;
import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import java.util.Optional;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** {@code /sloparmor give <tiers> [type]} gives the operator who runs it a rolled piece. */
final class ArmorCommand {
    private static final String TIERS = "tiers";
    private static final String TYPE = "type";

    private ArmorCommand() {}

    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) ->
                dispatcher.register(
                        Commands.literal("sloparmor")
                                .requires(
                                        source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(
                                        Commands.literal("give")
                                                .then(
                                                        Commands.argument(
                                                                        TIERS,
                                                                        StringArgumentType.word())
                                                                .suggests((context, builder) ->
                                                                        SharedSuggestionProvider
                                                                                .suggest(
                                                                                        new String
                                                                                                [] {
                                                                                            "1",
                                                                                            "2",
                                                                                            "3",
                                                                                            "4",
                                                                                            "5",
                                                                                            "4-5",
                                                                                            "1-5"
                                                                                        },
                                                                                        builder))
                                                                .executes(context ->
                                                                        give(
                                                                                context,
                                                                                Optional.empty()))
                                                                .then(type())))));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> type() {
        return Commands.argument(TYPE, ResourceLocationArgument.id())
                .suggests((context, builder) ->
                        SharedSuggestionProvider.suggestResource(
                                ArmorRoller.TYPES.keySet(), builder))
                .executes(context ->
                        give(context, Optional.of(ResourceLocationArgument.getId(context, TYPE))));
    }

    private static int give(
            CommandContext<CommandSourceStack> context, Optional<ResourceLocation> type)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        Optional<TierRange> tiers = TierRange.parse(StringArgumentType.getString(context, TIERS));
        if (tiers.isEmpty()) {
            source.sendFailure(Component.translatable("commands.slop_armor.give.tiers"));
            return 0;
        }
        Optional<ItemStack> armor =
                ArmorRoller.create(
                        new LootRequest(
                                tiers.get().min(),
                                tiers.get().max(),
                                type,
                                Optional.empty(),
                                Optional.empty()),
                        source.registryAccess(),
                        player.getRandom());
        if (armor.isEmpty()) {
            source.sendFailure(Component.translatable("commands.slop_armor.give.nothing"));
            return 0;
        }
        Component name = armor.get().getDisplayName();
        String tier = GearTooltip.roman(Armor.tier(armor.get()));
        if (!player.getInventory().add(armor.get())) {
            player.drop(armor.get(), false);
        }
        source.sendSuccess(
                () ->
                        Component.translatable(
                                "commands.slop_armor.give", player.getDisplayName(), name, tier),
                true);
        return 1;
    }
}
