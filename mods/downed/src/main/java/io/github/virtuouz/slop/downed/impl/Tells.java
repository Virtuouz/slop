package io.github.virtuouz.slop.downed.impl;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/** The same in words, for players without the mod. The others see it on their screen. */
final class Tells {
    private static final double HEARD = 64;
    private static final int MARKS = 8;

    private Tells() {}

    static void down(ServerPlayer player) {
        if (!Messages.knows(player)) {
            player.sendSystemMessage(
                    text("message.slop_downed.down", "You’re downed and bleeding out.")
                            .withStyle(ChatFormatting.DARK_RED)
                            .append(" ")
                            .append(
                                    text("message.slop_downed.give_up", "[Give up]")
                                            .withStyle(style ->
                                                    style.withColor(ChatFormatting.GRAY)
                                                            .withClickEvent(
                                                                    new ClickEvent(
                                                                            ClickEvent.Action
                                                                                    .RUN_COMMAND,
                                                                            "/downed give_up")))));
        }
        for (ServerPlayer other : player.serverLevel().players()) {
            if (other != player
                    && !Messages.knows(other)
                    && other.distanceToSqr(player) <= HEARD * HEARD) {
                other.sendSystemMessage(
                        text(
                                        "message.slop_downed.other_down",
                                        "%s is downed. Aim at them and hold Use to revive them.",
                                        player.getDisplayName())
                                .withStyle(ChatFormatting.GRAY));
            }
        }
    }

    static void left(ServerPlayer player, double seconds) {
        if (!Messages.knows(player)) {
            bar(
                    player,
                    text("message.slop_downed.left", "Bleeding out: %s s", (int) Math.ceil(seconds))
                            .withStyle(ChatFormatting.DARK_RED));
        }
    }

    static void helping(ServerPlayer player, DownState.Try now, ServerPlayer first) {
        int marks = MARKS * now.ticks / now.whole;
        String bar = "\u25a0".repeat(marks) + "\u25a1".repeat(MARKS - marks);
        if (!Messages.knows(player) && first != player) {
            bar(
                    player,
                    text(
                            "message.slop_downed.helped",
                            "%s is reviving you %s",
                            first.getDisplayName(),
                            bar));
        }
        for (var id : now.helpers.keySet()) {
            ServerPlayer helper = player.server.getPlayerList().getPlayer(id);
            if (helper != null && helper != player && !Messages.knows(helper)) {
                bar(
                        helper,
                        text(
                                "message.slop_downed.helping",
                                "Reviving %s %s",
                                player.getDisplayName(),
                                bar));
            }
        }
    }

    static void up(ServerPlayer player) {
        if (!Messages.knows(player)) {
            bar(player, text("message.slop_downed.up", "You are back on your feet."));
        }
    }

    private static void bar(ServerPlayer player, Component text) {
        player.displayClientMessage(text, true);
    }

    private static MutableComponent text(String key, String words, Object... values) {
        return Component.translatableWithFallback(key, words, values);
    }
}
