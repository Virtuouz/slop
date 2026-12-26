package io.github.virtuouz.slop.armor.impl;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.score.TierRange;
import io.github.virtuouz.slop.core.api.gear.tooltip.GearTooltip;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import java.util.ArrayList;
import java.util.List;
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

/**
 * {@code /sloparmor give <tiers> [type] [rarity]} gives the operator who runs it a rolled piece,
 * and {@code /sloparmor gem <gem> [place]} sets a gem in the armor they hold.
 */
final class ArmorCommand {
    private static final String TIERS = "tiers";
    private static final String TYPE = "type";
    private static final String RARITY = "rarity";
    private static final String GEM = "gem";
    private static final String PLACE = "place";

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
                                                                                Optional.empty(),
                                                                                Optional.empty()))
                                                                .then(type())))
                                .then(gem())));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> type() {
        return Commands.argument(TYPE, ResourceLocationArgument.id())
                .suggests((context, builder) ->
                        SharedSuggestionProvider.suggestResource(
                                ArmorRoller.TYPES.keySet(), builder))
                .executes(context ->
                        give(
                                context,
                                Optional.of(ResourceLocationArgument.getId(context, TYPE)),
                                Optional.empty()))
                .then(
                        Commands.argument(RARITY, ResourceLocationArgument.id())
                                .suggests((context, builder) ->
                                        SharedSuggestionProvider.suggestResource(
                                                context.getSource()
                                                        .registryAccess()
                                                        .lookupOrThrow(ArmorRegistries.RARITIES)
                                                        .listElementIds()
                                                        .map(key -> key.location()),
                                                builder))
                                .executes(context ->
                                        give(
                                                context,
                                                Optional.of(
                                                        ResourceLocationArgument.getId(
                                                                context, TYPE)),
                                                Optional.of(
                                                        ResourceLocationArgument.getId(
                                                                context, RARITY)))));
    }

    private static int give(
            CommandContext<CommandSourceStack> context,
            Optional<ResourceLocation> type,
            Optional<ResourceLocation> rarity)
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
        if (rarity.isPresent()
                && !ArmorRoller.roll(
                        armor.get(), source.registryAccess(), player.getRandom(), rarity.get())) {
            source.sendFailure(Component.translatable("commands.slop_armor.rarity"));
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

    private static ArgumentBuilder<CommandSourceStack, ?> gem() {
        return Commands.literal("gem")
                .then(
                        Commands.argument(GEM, ResourceLocationArgument.id())
                                .suggests((context, builder) ->
                                        SharedSuggestionProvider.suggestResource(
                                                context.getSource()
                                                        .registryAccess()
                                                        .lookupOrThrow(ArmorRegistries.GEMS)
                                                        .listElementIds()
                                                        .map(key -> key.location()),
                                                builder))
                                .executes(context -> gem(context, 1))
                                .then(
                                        Commands.argument(PLACE, IntegerArgumentType.integer(1, 4))
                                                .executes(context ->
                                                        gem(
                                                                context,
                                                                IntegerArgumentType.getInteger(
                                                                        context, PLACE)))));
    }

    /** Without a price, and it may be the same gem twice: a workbench has rules, this is a tool. */
    private static int gem(CommandContext<CommandSourceStack> context, int place)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ItemStack armor = source.getPlayerOrException().getMainHandItem();
        ResourceLocation id = ResourceLocationArgument.getId(context, GEM);
        int slots = Armor.gemSlots(armor, source.registryAccess(), ArmorConfig.file().get());
        if (slots == 0) {
            source.sendFailure(Component.translatable("commands.slop_armor.gem.no_armor"));
            return 0;
        }
        if (place > slots) {
            source.sendFailure(Component.translatable("commands.slop_armor.gem.no_slot", slots));
            return 0;
        }
        boolean fits =
                Gear.gem(source.registryAccess(), id)
                        .filter(gem ->
                                Armor.slot(armor)
                                        .filter(slot -> gem.slots().contains(Armor.gearSlot(slot)))
                                        .isPresent())
                        .isPresent();
        if (!fits) {
            source.sendFailure(
                    Component.translatable("commands.slop_armor.gem.unknown", id.toString()));
            return 0;
        }
        ArmorRoll roll = Armor.roll(armor);
        List<ResourceLocation> gems = new ArrayList<>(roll.gems());
        if (place <= gems.size()) {
            gems.set(place - 1, id);
        } else {
            gems.add(id);
        }
        new ArmorRoll(roll.tier(), roll.rarity(), roll.effects(), gems).write(armor);
        source.sendSuccess(
                () ->
                        Component.translatable(
                                "commands.slop_armor.gem",
                                GearTooltip.gemName(id),
                                armor.getDisplayName()),
                true);
        return 1;
    }
}
