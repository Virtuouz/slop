package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.api.Grave;
import io.github.virtuouz.slop.graves.api.Graves;
import io.github.virtuouz.slop.graves.impl.DealMessages.Deal;
import io.github.virtuouz.slop.graves.impl.DealMessages.Goods;
import io.github.virtuouz.slop.graves.impl.DealMessages.Offer;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Buying graves back from Sorrow. Each player sees and gets only their own. Nothing is kept here
 * but who is dealing with it: a purchase is over within one call, see {@link Taking#redeem}.
 */
final class Deals {
    /** Newer ones first. The others show as these are bought. */
    private static final int LISTED = 64;

    private static final int LINES = 10;
    // For those who deal in the chat, as nobody sees when they are done.
    private static final int CHAT_SECONDS = 30;

    private static final class Session {
        final Sorrow sorrow;
        // Counts down in the chat only.
        int left;

        Session(Sorrow sorrow, int left) {
            this.sorrow = sorrow;
            this.left = left;
        }
    }

    private static final Map<UUID, Session> OPEN = new HashMap<>();

    private Deals() {}

    static void forget() {
        OPEN.clear();
    }

    /** {@link Sorrow.Dealing} for every Sorrow that comes. */
    static boolean use(Sorrow sorrow, ServerPlayer player) {
        if (!isAble(player)) {
            return true;
        }
        if (saved(player).isEmpty()) {
            return false;
        }
        begin(sorrow, player);
        tell(player, sorrow, CommonComponents.EMPTY);
        return true;
    }

    static boolean isCustomer(ServerPlayer player) {
        return OPEN.containsKey(player.getUUID());
    }

    /** Whether anybody still deals with this one. */
    static boolean isBusy(Sorrow sorrow) {
        return OPEN.values().stream().anyMatch(session -> session.sorrow == sorrow);
    }

    static void end(ServerPlayer player) {
        Session session = OPEN.remove(player.getUUID());
        if (session != null) {
            session.sorrow.end(player);
        }
    }

    /** Once a second: who went away, died or left, or whose Sorrow leaves, is no longer here. */
    static void look(MinecraftServer server) {
        OPEN.entrySet()
                .removeIf(open -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(open.getKey());
                    Session session = open.getValue();
                    boolean chats = player != null && !shows(player);
                    if (player != null
                            && isAble(player)
                            && session.sorrow.isOpen()
                            && session.sorrow.isNear(player)
                            && !(chats && --session.left <= 0)) {
                        return false;
                    }
                    if (player != null) {
                        session.sorrow.end(player);
                        shut(player);
                    }
                    return true;
                });
    }

    static void look(ServerPlayer player, UUID id) {
        if (near(player) == null || !shows(player)) {
            return;
        }
        Grave grave = find(player, id);
        if (grave != null) {
            List<ItemStack> stacks =
                    DealMessages.fitting(
                            grave.items(), ItemStack.STREAM_CODEC, player.registryAccess());
            ServerPlayNetworking.send(
                    player, new Goods(id, stacks, grave.items().size() - stacks.size()));
        }
    }

    /**
     * @param seen the price they were shown. If it is another by now, they are asked again
     */
    static void buy(ServerPlayer player, UUID id, int seen) {
        Sorrow sorrow = near(player);
        if (sorrow == null) {
            shut(player);
            if (!shows(player)) {
                say(player, words("nobody", "Nobody is here to sell it."));
            }
            return;
        }
        begin(sorrow, player);
        tell(player, sorrow, bought(player, sorrow, id, seen));
        if (saved(player).isEmpty()) {
            end(player);
        }
    }

    /** What came of it. */
    private static Component bought(ServerPlayer player, Sorrow sorrow, UUID id, int seen) {
        Grave grave = find(player, id);
        if (grave == null) {
            return words("gone", "That grave is no longer here.");
        }
        int price = price(grave);
        if (price != seen) {
            return words("changed", "The price has changed.");
        }
        var inventory = player.getInventory();
        Purse.Plan plan = Purse.pay(Purse.slots(inventory), inventory.items.size(), price);
        if (plan.slots() == null) {
            return plan.poor()
                    ? words("poor", "You don't have enough emeralds with you.")
                    : words("no_change", "Your hands are full. There is no room for the change.");
        }
        return switch (Graves.redeem(player, id, () -> plan.apply(inventory))) {
            case ALL -> {
                traded(sorrow);
                yield words("all", "It is all yours again.");
            }
            case PART -> {
                traded(sorrow);
                yield words(
                        "part",
                        "Your hands are full. The rest is paid for, and waits for you here.");
            }
            case NOTHING ->
                    grave.paid()
                            ? words("full", "Your hands are full.")
                            : words("full_unpaid", "Your hands are full. You have paid nothing.");
            case NOT_POSSIBLE ->
                    words("not_possible", "That can't be done now. You have paid nothing.");
        };
    }

    private static void traded(Sorrow sorrow) {
        sorrow.traded();
        sorrow.level()
                .playSound(
                        null,
                        sorrow.getX(),
                        sorrow.getY() + 1,
                        sorrow.getZ(),
                        SoundEvents.SOUL_ESCAPE.value(),
                        SoundSource.PLAYERS,
                        1,
                        0.8F);
    }

    private static void begin(Sorrow sorrow, ServerPlayer player) {
        Session before = OPEN.put(player.getUUID(), new Session(sorrow, CHAT_SECONDS));
        if (before != null && before.sorrow != sorrow) {
            before.sorrow.end(player);
        }
        sorrow.begin(player);
    }

    private static boolean isAble(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !Held.is(player);
    }

    /** The one they deal with, or else the nearest that they could. */
    @Nullable
    private static Sorrow near(ServerPlayer player) {
        if (!isAble(player)) {
            return null;
        }
        Session session = OPEN.get(player.getUUID());
        if (session != null && session.sorrow.isOpen() && session.sorrow.isNear(player)) {
            return session.sorrow;
        }
        return player
                .serverLevel()
                .getEntitiesOfClass(
                        Sorrow.class,
                        player.getBoundingBox().inflate(Sorrow.NEAR),
                        one -> one.isOpen() && one.isNear(player))
                .stream()
                .min(Comparator.comparingDouble(one -> one.distanceToSqr(player)))
                .orElse(null);
    }

    private static List<Grave> saved(ServerPlayer player) {
        return Graves.saved(player.server, player.getUUID());
    }

    @Nullable
    private static Grave find(ServerPlayer player, UUID id) {
        return saved(player).stream()
                .filter(grave -> grave.id().equals(id))
                .findFirst()
                .orElse(null);
    }

    static int price(Grave grave) {
        return grave.paid() ? 0 : SlopGraves.CONFIG.get().merchant().priceOf(grave.worth());
    }

    // ---------------------------------------------------------------- what they see

    /** Whether their game has the screen. */
    private static boolean shows(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, Deal.TYPE);
    }

    private static MutableComponent words(String key, String english, Object... values) {
        return Words.text("deal.slop_graves." + key, english, values);
    }

    private static void shut(ServerPlayer player) {
        Messages.send(player, new Deal(Deal.NOBODY, List.of(), 0, CommonComponents.EMPTY));
    }

    private static void tell(ServerPlayer player, Sorrow sorrow, Component says) {
        List<Grave> saved = saved(player);
        if (shows(player)) {
            List<Offer> offers =
                    DealMessages.fitting(
                            saved.stream().limit(LISTED).map(Deals::offer).toList(),
                            Offer.CODEC,
                            player.registryAccess());
            ServerPlayNetworking.send(
                    player, new Deal(sorrow.getId(), offers, saved.size() - offers.size(), says));
        } else {
            chat(player, saved, says);
        }
    }

    private static Offer offer(Grave grave) {
        return new Offer(
                grave.id(),
                grave.cause(),
                where(grave),
                Math.clamp((System.currentTimeMillis() - grave.diedAt()) / 60_000, 0, 1 << 30),
                price(grave),
                grave.paid(),
                grave.experience());
    }

    private static Component where(Grave grave) {
        return words(
                "where",
                "%s, %s %s %s",
                CompassItem.dimension(grave.level()),
                (int) Math.floor(grave.position().x),
                (int) Math.floor(grave.position().y),
                (int) Math.floor(grave.position().z));
    }

    private static void say(ServerPlayer player, Component text) {
        player.sendSystemMessage(text.copy().withStyle(ChatFormatting.GRAY));
    }

    /** For games without the mod: a line for each grave, with something to click. */
    private static void chat(ServerPlayer player, List<Grave> saved, Component says) {
        if (!says.getString().isEmpty()) {
            say(player, says);
        }
        if (saved.isEmpty()) {
            return;
        }
        player.sendSystemMessage(
                Words.text("entity.slop_graves.sorrow", "Sorrow").withStyle(ChatFormatting.GOLD));
        for (Grave grave : saved.subList(0, Math.min(LINES, saved.size()))) {
            player.sendSystemMessage(line(grave));
        }
        if (saved.size() > LINES) {
            say(player, words("more_graves", "And %s older graves.", saved.size() - LINES));
        }
    }

    private static Component line(Grave grave) {
        int price = price(grave);
        MutableComponent button =
                (grave.paid()
                                ? words("chat_fetch", "[Take the rest]")
                                : words("chat_buy", "[Buy back for %s emeralds]", price))
                        .withStyle(style ->
                                style.withColor(ChatFormatting.GREEN)
                                        .withClickEvent(
                                                new ClickEvent(
                                                        ClickEvent.Action.RUN_COMMAND,
                                                        "/slop_graves buy "
                                                                + grave.id()
                                                                + " "
                                                                + price)));
        return Component.empty()
                .append(grave.cause())
                .append(" ")
                .append(
                        words("chat_what", "[What is in it]")
                                .withStyle(style ->
                                        style.withColor(ChatFormatting.GRAY)
                                                .withHoverEvent(
                                                        new HoverEvent(
                                                                HoverEvent.Action.SHOW_TEXT,
                                                                contents(grave)))))
                .append(" ")
                .append(button);
    }

    private static Component contents(Grave grave) {
        MutableComponent all = where(grave).copy();
        List<ItemStack> items = grave.items();
        for (ItemStack stack : items.subList(0, Math.min(LINES * 2, items.size()))) {
            all.append("\n").append(stack.getCount() + " ").append(stack.getHoverName());
        }
        if (items.size() > LINES * 2) {
            all.append("\n").append(words("more", "and %s more", items.size() - LINES * 2));
        }
        return all;
    }
}
