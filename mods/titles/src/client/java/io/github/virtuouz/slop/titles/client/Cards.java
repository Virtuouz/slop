package io.github.virtuouz.slop.titles.client;

import io.github.virtuouz.slop.titles.client.draw.Bars;
import io.github.virtuouz.slop.titles.impl.CardQueue;
import io.github.virtuouz.slop.titles.impl.Kinds;
import io.github.virtuouz.slop.titles.impl.Settings;
import io.github.virtuouz.slop.titles.impl.Visits;
import io.github.virtuouz.slop.titles.impl.data.Card;
import io.github.virtuouz.slop.titles.impl.data.CardLook;
import io.github.virtuouz.slop.titles.impl.data.TitleStyle;
import io.github.virtuouz.slop.titles.impl.data.Trigger;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;

/** The cards of this player's game: what is offered, what shows, and what was seen before. */
public final class Cards {
    /** What the queue holds. */
    public record Shown(Card card, CardLook look, ResourceLocation subject) {}

    // How long after a hit it still counts as a fight.
    private static final int FIGHT_TICKS = 160;

    // How long a bar waits for its card to begin, which may have to end another one first.
    private static final int ROOM_TICKS = 10;

    private static final CardQueue<Shown> QUEUE = new CardQueue<>();
    private static Settings settings = Settings.DEFAULTS;
    @Nullable private static Visits visits;
    private static String world = "";
    private static long now;
    private static long hurtAt = -FIGHT_TICKS;

    private Cards() {}

    static void loadSettings() {
        settings = Settings.load(file("slop_titles.json"));
        if (visits == null) {
            visits = new Visits(file("slop_titles_visited.json"));
        }
    }

    private static Path file(String name) {
        return FabricLoader.getInstance().getConfigDir().resolve(name);
    }

    public static Settings settings() {
        return settings;
    }

    static void joined(Minecraft client) {
        QUEUE.clear();
        hurtAt = now - FIGHT_TICKS;
        ServerData server = client.getCurrentServer();
        world =
                client.getSingleplayerServer() != null
                        ? "world/"
                                + client.getSingleplayerServer()
                                        .getWorldPath(LevelResource.ROOT)
                                        .toAbsolutePath()
                                        .normalize()
                                        .getFileName()
                        : server != null ? "server/" + server.ip : "";
    }

    static void left() {
        QUEUE.clear();
    }

    static void tick(Minecraft client) {
        now++;
        if (client.player != null && client.player.hurtTime > 0) {
            hurtAt = now;
        }
        QUEUE.tick(now, inFight());
    }

    private static boolean inFight() {
        return Bars.anyStyled() || now - hurtAt < FIGHT_TICKS;
    }

    /** Ticks since the game started in which it wasn't paused. */
    public static long now() {
        return now;
    }

    /** Something has happened: shows the card of the trigger that fits best. */
    public static void moment(
            ResourceLocation kind,
            ResourceLocation subject,
            Component name,
            Predicate<ResourceLocation> hasTag) {
        Trigger.select(Library.triggers(), kind, subject, hasTag)
                .map(java.util.Map.Entry::getValue)
                .ifPresent(trigger ->
                        moment(
                                kind,
                                subject,
                                trigger.first().map(card -> Library.card(card).named(name)),
                                Library.card(trigger.card()).named(name),
                                trigger.againAfterSeconds()));
    }

    /** The same with the cards at hand, as from a server. */
    static void moment(
            ResourceLocation kind,
            ResourceLocation subject,
            Optional<Card> first,
            Card card,
            double againAfter) {
        if (!settings.allows(kind.toString())) {
            return;
        }
        String thing = kind + " " + subject;
        boolean fresh = first.isPresent() && !visits.knows(world, thing);
        double again = kind.equals(Kinds.SHOWN) ? 0 : Math.max(againAfter, settings.seconds());
        if (offer(kind, subject, fresh ? first.get() : card, again) && first.isPresent()) {
            visits.add(world, thing);
        }
    }

    /**
     * @param subject cards for the same one don't come twice within the time
     */
    public static boolean offer(
            ResourceLocation kind, ResourceLocation subject, Card given, double againAfter) {
        Card card = given.split();
        Optional<TitleStyle> style = Library.cardStyle(card.style());
        if (style.isEmpty() || card.name().isEmpty()) {
            return false;
        }
        CardLook look = style.get().card().orElseThrow();
        double seconds = card.seconds().orElse(look.seconds()) * settings.duration();
        int leave = look.leave().ticks();
        int ticks = (int) Math.round(seconds * 20) + leave;
        // A boss's arrival and a scene that shows the same boss are one thing.
        String key = subject.equals(Kinds.SHOWN) ? "shown " + now : subject.toString();
        return QUEUE.offer(
                new CardQueue.Entry<>(
                        new Shown(card, look, subject),
                        key,
                        kind.toString(),
                        card.importance(),
                        ticks,
                        leave,
                        Math.round(againAfter * 20)),
                now,
                inFight());
    }

    /** What waits for this kind is no longer true. */
    public static void withdraw(ResourceLocation kind) {
        QUEUE.withdraw(kind.toString());
    }

    /** The boss of this bar is being fought already. */
    public static void hurry(ResourceLocation bar) {
        QUEUE.hurry(bar.toString(), now);
    }

    /** This bar is on the screen. */
    public static void stillThere(ResourceLocation bar) {
        QUEUE.stillThere(bar.toString(), now);
    }

    static void forget() {
        visits.forget(world);
    }

    @Nullable
    public static CardQueue.Showing<Shown> showing() {
        return QUEUE.showing();
    }

    /**
     * How much of a boss bar shows while the card of the same boss does: it stays away until the
     * card makes room for it.
     *
     * @param since when the bar came
     */
    public static double barShare(ResourceLocation bar, double since, double time) {
        CardQueue.Showing<Shown> showing = QUEUE.showing();
        if (showing != null && showing.entry().shown().subject().equals(bar)) {
            return showing.leaving(time);
        }
        return time - since < ROOM_TICKS && QUEUE.has(bar.toString()) ? 0 : 1;
    }
}
