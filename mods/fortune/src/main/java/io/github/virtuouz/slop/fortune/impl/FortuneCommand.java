package io.github.virtuouz.slop.fortune.impl;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.github.virtuouz.slop.core.api.fortune.Fortune;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.commands.LootCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** For operators: whose score is what, and what a score brings. */
public final class FortuneCommand {
    private static final ResourceLocation USUAL_TABLE =
            ResourceLocation.withDefaultNamespace("chests/village/village_weaponsmith");
    private static final int MOST = 10_000;

    private FortuneCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                literal("slopfortune")
                        .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(forPlayer("score", FortuneCommand::score))
                        .then(forPlayer("group", FortuneCommand::group))
                        .then(
                                literal("chests")
                                        .then(
                                                score().then(
                                                                count().executes(c ->
                                                                                chests(
                                                                                        c,
                                                                                        USUAL_TABLE))
                                                                        .then(table()))))
                        .then(
                                literal("spawns")
                                        .then(
                                                score().then(
                                                                count().executes(
                                                                                FortuneCommand
                                                                                        ::spawns)))));
    }

    @FunctionalInterface
    private interface About {
        String tell(ServerPlayer player);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> forPlayer(String name, About about) {
        return literal(name)
                .executes(c -> tell(c, about.tell(c.getSource().getPlayerOrException())))
                .then(
                        argument("player", EntityArgument.player())
                                .executes(c ->
                                        tell(
                                                c,
                                                about.tell(
                                                        EntityArgument.getPlayer(c, "player")))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Double> score() {
        return argument("score", DoubleArgumentType.doubleArg(0, 1000));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Integer> count() {
        return argument("count", IntegerArgumentType.integer(1, MOST));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> table() {
        return argument("table", ResourceLocationArgument.id())
                .suggests(LootCommand.SUGGEST_LOOT_TABLE)
                .executes(c -> chests(c, ResourceLocationArgument.getId(c, "table")));
    }

    private static String score(ServerPlayer player) {
        if (!Players.counts(player)) {
            return player.getScoreboardName() + " doesn't count in this game mode";
        }
        Players.update(player, 0);
        return String.format(
                Locale.ROOT,
                "%s: %.1f, with %.1f on now",
                player.getScoreboardName(),
                Players.score(player),
                Players.worn(player));
    }

    private static String group(ServerPlayer player) {
        List<ServerPlayer> group = Players.group(player.serverLevel(), player.position(), player);
        if (group.isEmpty()) {
            return "Nobody there counts, so the odds are the usual ones";
        }
        return String.format(
                Locale.ROOT,
                "%.1f on average %s: %s",
                Players.average(group).orElseThrow(),
                Players.place(player).isPresent() ? "in this place" : "nearby",
                group.stream()
                        .map(one ->
                                String.format(
                                        Locale.ROOT,
                                        "%s %.1f",
                                        one.getScoreboardName(),
                                        Players.score(one)))
                        .collect(Collectors.joining(", ")));
    }

    /** What finds of weapons and armor from a table are worth next to a score. */
    record Finds(int gear, double worse, double same, double better, double far, String items) {
        static Finds of(List<ItemStack> found, double score, HolderLookup.Provider registries) {
            int[] counts = new int[4];
            Map<String, Integer> items = new TreeMap<>();
            for (ItemStack stack : found) {
                double worth = Worth.of(stack, registries).orElseThrow();
                items.merge(
                        BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(), 1, Integer::sum);
                counts[worth < score - 10 ? 0 : worth <= score + 10 ? 1 : 2]++;
                counts[3] += worth > score + 25 ? 1 : 0;
            }
            double all = Math.max(1, found.size()) / 100.0;
            return new Finds(
                    found.size(),
                    counts[0] / all,
                    counts[1] / all,
                    counts[2] / all,
                    counts[3] / all,
                    items.entrySet().stream()
                            .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                            .limit(12)
                            .map(entry -> entry.getKey() + " " + entry.getValue())
                            .collect(Collectors.joining(", ")));
        }
    }

    /** Weapons and armor from that many chests, as they are for players of this score. */
    static List<ItemStack> open(
            ServerLevel level, Vec3 at, LootTable table, double score, int chests) {
        LootParams params =
                new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, at)
                        .create(LootContextParamSets.CHEST);
        List<ItemStack> found = new ArrayList<>();
        return Odds.with(
                score,
                () -> {
                    for (int i = 0; i < chests; i++) {
                        table.getRandomItems(
                                params,
                                stack -> {
                                    if (Worth.of(stack, level.registryAccess()).isPresent()) {
                                        found.add(stack);
                                    }
                                });
                    }
                    return found;
                });
    }

    private static int chests(CommandContext<CommandSourceStack> context, ResourceLocation id) {
        CommandSourceStack source = context.getSource();
        double score = DoubleArgumentType.getDouble(context, "score");
        int count = IntegerArgumentType.getInteger(context, "count");
        LootTable table =
                source.getServer()
                        .reloadableRegistries()
                        .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
        List<ItemStack> found = open(source.getLevel(), source.getPosition(), table, score, count);
        if (found.isEmpty()) {
            source.sendFailure(Component.literal("No weapons or armor in " + id));
            return 0;
        }
        Finds finds = Finds.of(found, score, source.registryAccess());
        tell(
                context,
                String.format(
                        Locale.ROOT,
                        "%d weapons and pieces of armor: %.1f%% worse, %.1f%% about as good, %.1f%%"
                                + " better, of these %.1f%% much better. %s",
                        finds.gear,
                        finds.worse,
                        finds.same,
                        finds.better,
                        finds.far,
                        finds.items));
        return found.size();
    }

    private static int spawns(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Optional<Fortune.Dice> dice = Fortune.dice();
        if (dice.isEmpty()) {
            source.sendFailure(Component.literal("No mod with tiers of mobs is here"));
            return 0;
        }
        int count = IntegerArgumentType.getInteger(context, "count");
        ToDoubleFunction<String> factors =
                FortuneFiles.get().mobs().factors(DoubleArgumentType.getDouble(context, "score"));
        Map<String, Integer> tiers = new TreeMap<>();
        for (int i = 0; i < count; i++) {
            tiers.merge(dice.get().roll(factors, source.getLevel().getRandom()), 1, Integer::sum);
        }
        return tell(
                context,
                tiers.entrySet().stream()
                        .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                        .map(entry ->
                                String.format(
                                        Locale.ROOT,
                                        "%s %.2f%%",
                                        entry.getKey(),
                                        100.0 * entry.getValue() / count))
                        .collect(Collectors.joining(", ")));
    }

    private static int tell(CommandContext<CommandSourceStack> context, String text) {
        context.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }
}
