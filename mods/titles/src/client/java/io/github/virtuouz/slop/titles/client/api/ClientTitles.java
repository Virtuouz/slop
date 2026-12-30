package io.github.virtuouz.slop.titles.client.api;

import io.github.virtuouz.slop.titles.api.TitleCard;
import io.github.virtuouz.slop.titles.client.Cards;
import io.github.virtuouz.slop.titles.client.Library;
import io.github.virtuouz.slop.titles.client.draw.Bars;
import io.github.virtuouz.slop.titles.impl.Kinds;
import io.github.virtuouz.slop.titles.impl.data.Card;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Titles from another mod's client code, which need nothing on the server. To keep Slop Titles
 * optional, call this from a class that is only loaded if the mod is there.
 */
public final class ClientTitles {
    /**
     * A thin second bar under a boss bar.
     *
     * @param filled from 0 to 1, or {@link SecondBar#LOCKED} while closed
     * @param full whether it is full and has its effect now
     */
    public record SecondBar(float filled, boolean full) {
        public static final float LOCKED = -1F;
    }

    private ClientTitles() {}

    /**
     * Shows a card.
     *
     * @param subject what it is about: the ID of a boss bar's file if it is that boss's card, so
     *     that its bar waits for the card and the two don't announce it twice
     * @param againAfterSeconds how long further cards for the subject stay away
     * @return whether it shows or waits for its turn
     */
    public static boolean show(ResourceLocation subject, TitleCard card, double againAfterSeconds) {
        return Cards.settings().allows("")
                && Cards.offer(
                        Kinds.SHOWN,
                        subject,
                        new Card(
                                Optional.of(card.name()),
                                card.line(),
                                card.style(),
                                card.importance(),
                                card.seconds(),
                                Optional.empty()),
                        againAfterSeconds);
    }

    /** Lets the card for this subject go early, as when a scene is broken off. */
    public static void hide(ResourceLocation subject) {
        Cards.hurry(subject);
    }

    /**
     * Whether resource packs and mods have a style with this ID. They change while the game runs.
     */
    public static boolean hasStyle(ResourceLocation id) {
        return Library.style(id).isPresent();
    }

    /** Adds a kind of trigger, so that resource packs can write triggers for it. */
    public static void registerKind(ResourceLocation kind) {
        Library.registerKind(kind);
    }

    /**
     * Something of a registered kind has happened. Shows the card of the trigger that fits best, if
     * there is any.
     *
     * @param subject what it was, which triggers name under {@code of}
     * @param name for cards without a name of their own
     * @param hasTag whether the subject is in a tag, for triggers that name one
     */
    public static void moment(
            ResourceLocation kind,
            ResourceLocation subject,
            Component name,
            Predicate<ResourceLocation> hasTag) {
        Cards.moment(kind, subject, name, hasTag);
    }

    /** Takes back a card of this kind that still waits, since it is no longer true. */
    public static void withdraw(ResourceLocation kind) {
        Cards.withdraw(kind);
    }

    /**
     * Gives styled boss bars a second bar, such as stagger. Asked for each bar in every frame.
     *
     * @param source gives the second bar by the boss bar's ID, or null if it has none
     */
    public static void secondBars(Function<UUID, SecondBar> source) {
        Bars.secondBars(source);
    }

    /** Whether this boss bar was drawn in a style in the last frame. */
    public static boolean isStyled(UUID bossBar) {
        return Bars.isStyled(bossBar);
    }

    /** Where the last boss bar of the last frame ended, in pixels of the interface. */
    public static int bossBarsEnd() {
        return Bars.end();
    }
}
