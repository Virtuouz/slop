package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.core.api.event.WorldEvents;
import io.github.virtuouz.slop.core.impl.loot.Bags;
import io.github.virtuouz.slop.vigils.fire.Fire;
import io.github.virtuouz.slop.vigils.fire.Fires;
import io.github.virtuouz.slop.vigils.fire.Known;
import io.github.virtuouz.slop.vigils.fire.Vigil;
import io.github.virtuouz.slop.vigils.fire.Visits;
import io.github.virtuouz.slop.vigils.journey.Journeys;
import io.github.virtuouz.slop.vigils.obol.Asks;
import io.github.virtuouz.slop.vigils.obol.Obol;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Steps with the campfires of Slop Vigils, all on the server. {@code vigil place <x> <y> <z>
 * <facing> <open|closed> <name>} puts one there that belongs to the player, with _ for spaces.
 * {@code vigil visit <name>} asks another player with the coin, who says yes at once. {@code vigil
 * asks <name>} only asks, {@code vigil companions <name>} makes both companions. {@code vigil use}
 * and the place uses it, {@code vigil know} teaches the player every fire, {@code vigil go} and the
 * places of two fires sets out from one to the other. {@code vigil moon <on|off>} says whether a
 * blood moon is over the player. {@code vigil coin} logs the coins of the player. {@code vigil
 * ember <x> <y> <z>} holds what is in the player's hand to a fire, {@code vigil breathe} uses it,
 * and {@code vigil hand <name>} throws it to another player. {@code vigil bag <boss>} hands the
 * player a bag, {@code vigil opens} opens it.
 */
final class Vigils {
    private static final Logger LOGGER = LoggerFactory.getLogger("vigil-shots");

    private static boolean watches;
    private static long began;
    private static long ended;
    private static long longestTick;
    private static long longestStep;

    private Vigils() {}

    static void run(ServerPlayer player, String[] parts) {
        ServerLevel level = player.serverLevel();
        switch (parts[1]) {
            case "place" -> {
                ItemStack item = new ItemStack(Vigil.ITEM);
                item.set(DataComponents.CUSTOM_NAME, Component.literal(parts[7].replace('_', ' ')));
                if (parts[6].equals("closed")) {
                    item.set(Vigil.CLOSED, true);
                }
                var state =
                        Vigil.BLOCK
                                .defaultBlockState()
                                .setValue(Vigil.FACING, Direction.byName(parts[5]));
                level.setBlockAndUpdate(at(parts, 2), state);
                Vigil.BLOCK.setPlacedBy(level, at(parts, 2), state, player, item);
            }
            case "use" ->
                    player.gameMode.useItemOn(
                            player,
                            level,
                            ItemStack.EMPTY,
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(
                                    Vec3.atCenterOf(at(parts, 2)),
                                    Direction.UP,
                                    at(parts, 2),
                                    false));
            case "ember" ->
                    player.gameMode.useItemOn(
                            player,
                            level,
                            player.getMainHandItem(),
                            InteractionHand.MAIN_HAND,
                            new BlockHitResult(
                                    Vec3.atCenterOf(at(parts, 2)),
                                    Direction.UP,
                                    at(parts, 2),
                                    false));
            case "breathe" ->
                    player.gameMode.useItem(
                            player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
            case "hand" -> {
                ServerPlayer to = player.server.getPlayerList().getPlayerByName(parts[2]);
                ItemEntity thrown = player.drop(player.getMainHandItem().split(1), false, true);
                if (thrown != null) {
                    Vec3 way = to.position().subtract(player.position());
                    thrown.setDeltaMovement(way.x * 0.09, 0.2, way.z * 0.09);
                    thrown.setPickUpDelay(9);
                    // Not back into the hand it came from.
                    thrown.setTarget(to.getUUID());
                }
            }
            case "know" -> Fires.of(player.server).all().forEach(fire -> Known.teach(player, fire));
            case "go" -> {
                // Else only the player's own game says so.
                player.setOnGround(true);
                Visits.travel(
                        player, fire(player, at(parts, 2)).id(), fire(player, at(parts, 5)).id());
            }
            case "asks" -> Asks.ask(player, named(player, parts[2]).getUUID());
            case "askable" -> Asks.setAskable(player, parts[2].equals("on"));
            case "window" -> Obol.ITEM.use(player.level(), player, InteractionHand.MAIN_HAND);
            case "visit" -> {
                player.setOnGround(true);
                ServerPlayer host = named(player, parts[2]);
                Asks.ask(player, host.getUUID());
                Asks.answer(host, player.getUUID(), true);
            }
            case "bag" -> {
                var kind = ResourceLocation.parse("slop_bosses:" + parts[2]);
                player.setItemInHand(InteractionHand.MAIN_HAND, Bags.stack(kind).orElseThrow());
            }
            case "opens" ->
                    player.gameMode.useItem(
                            player,
                            player.level(),
                            player.getMainHandItem(),
                            InteractionHand.MAIN_HAND);
            case "companions" -> {
                ServerPlayer other = named(player, parts[2]);
                for (ServerPlayer one : List.of(player, other)) {
                    one.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Obol.ITEM));
                }
                player.interactOn(other, InteractionHand.MAIN_HAND);
                other.interactOn(player, InteractionHand.MAIN_HAND);
            }
            case "coin" ->
                    LOGGER.info(
                            "{} at {} has {} coins, rests for {} ticks, is on the way: {}",
                            player.getScoreboardName(),
                            player.position(),
                            player.getInventory().countItem(Obol.ITEM),
                            Journeys.rest(player),
                            Journeys.isOn(player));
            case "watch" -> watch(parts[2]);
            case "many" -> many(player, Integer.parseInt(parts[2]));
            case "list" -> {
                var list = Visits.listFor(player, fire(player, at(parts, 2)));
                LOGGER.info(
                        "{} is on the way: {}, rests for {} ticks, and reads:",
                        player.getScoreboardName(),
                        Journeys.isOn(player),
                        list.restTicks());
                list.others()
                        .forEach(entry ->
                                LOGGER.info(
                                        "  {} at {}: {}",
                                        entry.name(),
                                        entry.at().pos().toShortString(),
                                        entry.state()));
            }
            case "change" -> {
                Fire fire = fire(player, at(parts, 2));
                Visits.change(player, fire.id(), fire.name(), parts[5].equals("open"));
            }
            case "moon" -> {
                // Instead of the event engine, which only has one at the full moon.
                boolean on = parts[2].equals("on");
                WorldEvents.offer((in, event, pos) ->
                        on && in == level && event.equals(WorldEvents.BLOOD_MOON));
            }
            default -> throw new IllegalArgumentException("No such step: " + parts[1]);
        }
    }

    private static ServerPlayer named(ServerPlayer player, String name) {
        return player.server.getPlayerList().getPlayerByName(name);
    }

    /** Logs the longest tick since the last time, and the longest from one tick to the next. */
    private static void watch(String what) {
        if (!watches) {
            watches = true;
            ServerTickEvents.START_SERVER_TICK.register(server -> began = System.nanoTime());
            ServerTickEvents.END_SERVER_TICK.register(server -> {
                long now = System.nanoTime();
                longestTick = Math.max(longestTick, now - began);
                longestStep = Math.max(longestStep, ended == 0 ? 0 : now - ended);
                ended = now;
            });
        }
        LOGGER.info(
                "{}: longest tick {} ms, longest from tick to tick {} ms",
                what,
                longestTick / 1e6,
                longestStep / 1e6);
        longestTick = 0;
        longestStep = 0;
    }

    /** Far away, some of them in other dimensions. */
    private static void many(ServerPlayer player, int count) {
        String[] of = {"Hollow", "Harrow", "Old", "Grey", "Lower", "Raven", "Salt", "Widow's"};
        String[] what = {"Mill", "Bridge", "Ford", "Chapel", "Quarry", "Stair", "Gate"};
        for (int i = 0; i < count; i++) {
            ServerLevel level =
                    i % 6 == 4 ? player.server.getLevel(Level.NETHER) : player.server.overworld();
            BlockPos pos = new BlockPos(200 + i * 37 % 400, 100, 200 + i * 53 % 300);
            ItemStack item = new ItemStack(Vigil.ITEM);
            String name = of[i % of.length] + " " + what[i % what.length];
            item.set(DataComponents.CUSTOM_NAME, Component.literal(name));
            var state = Vigil.BLOCK.defaultBlockState();
            level.setBlockAndUpdate(pos, state);
            Vigil.BLOCK.setPlacedBy(level, pos, state, player, item);
        }
    }

    private static BlockPos at(String[] parts, int from) {
        return new BlockPos(
                Integer.parseInt(parts[from]),
                Integer.parseInt(parts[from + 1]),
                Integer.parseInt(parts[from + 2]));
    }

    private static Fire fire(ServerPlayer player, BlockPos pos) {
        return Fires.of(player.server).all().stream()
                .filter(fire -> fire.at().pos().equals(pos))
                .findFirst()
                .orElseThrow();
    }
}
