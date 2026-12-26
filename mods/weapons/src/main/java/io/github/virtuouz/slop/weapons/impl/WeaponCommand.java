package io.github.virtuouz.slop.weapons.impl;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.virtuouz.slop.core.api.gear.GearCommands;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.weapons.impl.data.Kinds;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * {@code /slopweapons give <from> [type] [rarity]} gives the operator who runs it a rolled weapon
 * from a source such as {@code boss}, or with a score such as {@code 150-200}, and {@code
 * /slopweapons named <id>} a named one. {@code /slopweapons score} says the score of what they
 * hold. {@code /slopweapons size <size>} sets the size the weapon in their main hand is held at.
 * {@code /slopweapons kinds} says which heads and handles make which kind, and which make none.
 */
public final class WeaponCommand {
    private static final String FROM = "from";
    private static final String TYPE = "type";
    private static final String RARITY = "rarity";
    private static final String NAMED = "id";
    private static final String SIZE = "size";
    private static final String DEFAULT_SIZE = "default";

    private WeaponCommand() {}

    static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) ->
                dispatcher.register(
                        Commands.literal("slopweapons")
                                .requires(
                                        source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(Commands.literal("give").then(from()))
                                .then(Commands.literal("named").then(named()))
                                .then(
                                        Commands.literal("score")
                                                .executes(context ->
                                                        GearCommands.score(
                                                                context.getSource(),
                                                                Weapons::score)))
                                .then(Commands.literal("size").then(size()))
                                .then(
                                        Commands.literal("kinds")
                                                .executes(context -> kinds(context.getSource())))));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> from() {
        return Commands.argument(FROM, StringArgumentType.word())
                .suggests((context, builder) ->
                        SharedSuggestionProvider.suggest(GearCommands.SUGGESTED, builder))
                .executes(context -> give(context, Optional.empty(), Optional.empty()))
                .then(
                        Commands.argument(TYPE, ResourceLocationArgument.id())
                                .suggests((context, builder) ->
                                        SharedSuggestionProvider.suggestResource(
                                                context.getSource()
                                                        .registryAccess()
                                                        .lookupOrThrow(WeaponRegistries.TYPES)
                                                        .listElementIds()
                                                        .map(ResourceKey::location),
                                                builder))
                                .executes(context ->
                                        give(
                                                context,
                                                Optional.of(
                                                        ResourceLocationArgument.getId(
                                                                context, TYPE)),
                                                Optional.empty()))
                                .then(rarity()));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> rarity() {
        return Commands.argument(RARITY, ResourceLocationArgument.id())
                .suggests((context, builder) ->
                        SharedSuggestionProvider.suggestResource(
                                context.getSource()
                                        .registryAccess()
                                        .lookupOrThrow(WeaponRegistries.RARITIES)
                                        .listElementIds()
                                        .map(ResourceKey::location),
                                builder))
                .executes(context ->
                        give(
                                context,
                                Optional.of(ResourceLocationArgument.getId(context, TYPE)),
                                Optional.of(ResourceLocationArgument.getId(context, RARITY))));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> named() {
        return Commands.argument(NAMED, ResourceLocationArgument.id())
                .suggests((context, builder) ->
                        SharedSuggestionProvider.suggestResource(
                                context.getSource()
                                        .registryAccess()
                                        .lookupOrThrow(WeaponRegistries.NAMED)
                                        .listElementIds()
                                        .map(ResourceKey::location),
                                builder))
                .executes(context ->
                        giveNamed(context, ResourceLocationArgument.getId(context, NAMED)));
    }

    private static int kinds(CommandSourceStack source) {
        Kinds kinds = Kinds.of(source.registryAccess());
        kinds.table()
                .forEach((head, row) -> {
                    MutableComponent line = Component.literal(Kinds.shown(head) + ": ");
                    String between = "";
                    for (var entry : row.entrySet()) {
                        line.append(between + Kinds.shown(entry.getKey()) + " = ");
                        line.append(
                                entry.getValue().isEmpty()
                                        ? Component.translatable("commands.slop_weapons.kinds.none")
                                                .withStyle(ChatFormatting.RED)
                                        : Component.literal(
                                                entry.getValue().stream()
                                                        .map(Kinds::shown)
                                                        .collect(Collectors.joining(", "))));
                        between = ", ";
                    }
                    source.sendSuccess(() -> line, false);
                });
        return kinds.all().size();
    }

    private static ArgumentBuilder<CommandSourceStack, ?> size() {
        // Not an ID argument, which would read a bare name as one of vanilla's.
        return Commands.argument(SIZE, StringArgumentType.greedyString())
                .suggests((context, builder) ->
                        SharedSuggestionProvider.suggest(
                                Stream.concat(
                                        Stream.of(DEFAULT_SIZE, Sizes.NORMAL.toString()),
                                        sizes(context.getSource())),
                                builder))
                .executes(WeaponCommand::resize);
    }

    private static Stream<String> sizes(CommandSourceStack source) {
        return source.registryAccess()
                .lookupOrThrow(WeaponRegistries.SIZES)
                .listElementIds()
                .map(key -> key.location().toString());
    }

    private static int resize(CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        ItemStack held = player.getMainHandItem();
        if (!(held.getItem() instanceof WeaponItem)) {
            source.sendFailure(Component.translatable("commands.slop_weapons.size.no_weapon"));
            return 0;
        }
        String name = StringArgumentType.getString(context, SIZE);
        if (name.equals(DEFAULT_SIZE)) {
            held.remove(WeaponComponent.SIZE);
        } else {
            String full = Sizes.full(name);
            if (!full.equals(Sizes.NORMAL.toString()) && sizes(source).noneMatch(full::equals)) {
                source.sendFailure(
                        Component.translatable("commands.slop_weapons.size.unknown", name));
                return 0;
            }
            held.set(WeaponComponent.SIZE, full);
        }
        Component weapon = held.getDisplayName();
        source.sendSuccess(
                () ->
                        Component.translatable(
                                "commands.slop_weapons.size",
                                weapon,
                                Sizes.wanted(held, source.registryAccess())),
                true);
        return 1;
    }

    private static int giveNamed(CommandContext<CommandSourceStack> context, ResourceLocation id)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        Optional<ItemStack> weapon =
                NamedWeapons.create(id, source.registryAccess(), player.getRandom());
        if (weapon.isEmpty()) {
            source.sendFailure(Component.translatable("commands.slop_weapons.give.nothing"));
            return 0;
        }
        Component name = weapon.get().getDisplayName();
        long score = score(source, weapon.get());
        if (!player.getInventory().add(weapon.get())) {
            player.drop(weapon.get(), false);
        }
        source.sendSuccess(
                () ->
                        Component.translatable(
                                "commands.slop_weapons.give", player.getDisplayName(), name, score),
                true);
        return 1;
    }

    private static int give(
            CommandContext<CommandSourceStack> context,
            Optional<ResourceLocation> type,
            Optional<ResourceLocation> rarity)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        Optional<LootRequest> request =
                GearCommands.request(StringArgumentType.getString(context, FROM), type);
        if (request.isEmpty()) {
            source.sendFailure(Component.translatable("commands.slop_weapons.give.from"));
            return 0;
        }
        Optional<ItemStack> weapon =
                WeaponRoller.roll(request.get(), source.registryAccess(), player.getRandom());
        if (weapon.isEmpty()) {
            source.sendFailure(Component.translatable("commands.slop_weapons.give.nothing"));
            return 0;
        }
        if (rarity.isPresent()) {
            Optional<WeaponData> rolled =
                    WeaponRoller.reroll(
                            weapon.get(),
                            source.registryAccess(),
                            player.getRandom(),
                            rarity.get());
            if (rolled.isEmpty()) {
                source.sendFailure(Component.translatable("commands.slop_weapons.rarity"));
                return 0;
            }
            Weapons.write(weapon.get(), rolled.get());
            Weapons.refresh(weapon.get(), source.registryAccess());
        }
        WeaponData data = Weapons.data(weapon.get());
        Component name = weapon.get().getDisplayName();
        // Before the inventory takes it, which leaves this stack empty.
        long score = score(source, weapon.get());
        if (!player.getInventory().add(weapon.get())) {
            player.drop(weapon.get(), false);
        }
        source.sendSuccess(
                () ->
                        data.rarity()
                                .map(rolled ->
                                        Component.translatable(
                                                "commands.slop_weapons.give.rare",
                                                player.getDisplayName(),
                                                name,
                                                score,
                                                WeaponItem.name("rarity", rolled, true)))
                                .orElseGet(() ->
                                        Component.translatable(
                                                "commands.slop_weapons.give",
                                                player.getDisplayName(),
                                                name,
                                                score)),
                true);
        return 1;
    }

    private static long score(CommandSourceStack source, ItemStack weapon) {
        return Math.round(Weapons.score(weapon, source.registryAccess()).orElse(0));
    }
}
