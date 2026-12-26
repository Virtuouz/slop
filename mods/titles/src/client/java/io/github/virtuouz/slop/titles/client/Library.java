package io.github.virtuouz.slop.titles.client;

import com.google.gson.JsonElement;
import com.mojang.datafixers.util.Either;
import io.github.virtuouz.slop.titles.impl.Kinds;
import io.github.virtuouz.slop.titles.impl.data.BarFile;
import io.github.virtuouz.slop.titles.impl.data.Card;
import io.github.virtuouz.slop.titles.impl.data.TitleFiles;
import io.github.virtuouz.slop.titles.impl.data.TitleFont;
import io.github.virtuouz.slop.titles.impl.data.TitleStyle;
import io.github.virtuouz.slop.titles.impl.data.Trigger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

/** The files of resource packs and mods, as last read. */
public final class Library {
    private static final ResourceLocation USUAL = Kinds.id("iron/card");
    private static final Set<ResourceLocation> KINDS =
            new HashSet<>(Set.of(Kinds.BIOME, Kinds.DIMENSION, Kinds.BOSS_BAR, Kinds.MOB));

    private static Map<ResourceLocation, TitleFont> fonts = Map.of();
    private static Map<ResourceLocation, TitleStyle> styles = Map.of();
    private static Map<ResourceLocation, Card> cards = Map.of();
    private static Map<ResourceLocation, Trigger> triggers = Map.of();
    private static Map<ResourceLocation, BarFile> bars = Map.of();
    private static List<TitleFiles.Problem> problems = List.of();
    // Counts up when files are read again, for whoever remembers something made of them.
    private static int version;

    private Library() {}

    public static void registerKind(ResourceLocation kind) {
        KINDS.add(kind);
    }

    static void load(ResourceManager resources) {
        List<TitleFiles.Problem> found = new ArrayList<>();
        fonts = parse(resources, "font", TitleFont.CODEC, found);
        TitleFiles.drop(fonts, font -> missing(resources, font.texture()), broken("font", found));
        Map<ResourceLocation, JsonElement> whole =
                TitleFiles.withParents(
                        TitleFiles.read(resources, "style", broken("style", found)),
                        broken("style", found));
        styles = TitleFiles.parse(whole, TitleStyle.CODEC, broken("style", found));
        TitleFiles.drop(
                styles,
                style ->
                        style.textures()
                                .map(texture -> missing(resources, texture))
                                .filter(reason -> reason != null)
                                .findFirst()
                                .orElseGet(() ->
                                        style.fonts()
                                                .filter(font -> !fonts.containsKey(font))
                                                .findFirst()
                                                .map(font -> "Missing font " + font)
                                                .orElse(null)),
                broken("style", found));
        cards = parse(resources, "card", Card.CODEC, found);
        TitleFiles.drop(cards, Library::wrong, broken("card", found));
        triggers = parse(resources, "trigger", Trigger.CODEC, found);
        TitleFiles.drop(triggers, Library::wrong, broken("trigger", found));
        bars = parse(resources, "bar", BarFile.CODEC, found);
        TitleFiles.drop(
                bars,
                bar ->
                        style(bar.style()).flatMap(TitleStyle::bar).isPresent()
                                ? null
                                : "Missing style with a bar " + bar.style(),
                broken("bar", found));
        problems = List.copyOf(found);
        TitleFiles.log(problems);
        version++;
    }

    private static <T> Map<ResourceLocation, T> parse(
            ResourceManager resources,
            String kind,
            com.mojang.serialization.Codec<T> codec,
            List<TitleFiles.Problem> found) {
        return TitleFiles.parse(
                TitleFiles.read(resources, kind, broken(kind, found)), codec, broken(kind, found));
    }

    private static BiConsumer<ResourceLocation, String> broken(
            String kind, List<TitleFiles.Problem> found) {
        return (id, why) -> found.add(new TitleFiles.Problem(kind, id, why));
    }

    @Nullable
    private static String missing(ResourceManager resources, ResourceLocation texture) {
        return resources.getResource(texture).isPresent() ? null : "Missing picture " + texture;
    }

    @Nullable
    private static String wrong(Card card) {
        return style(card.style()).flatMap(TitleStyle::card).isPresent()
                ? null
                : "Missing style with a card " + card.style();
    }

    @Nullable
    private static String wrong(Trigger trigger) {
        String wrong = TitleFiles.wrong(trigger, KINDS::contains, cards::containsKey);
        if (wrong != null) {
            return wrong;
        }
        return java.util.stream.Stream.concat(
                        trigger.first().stream(), java.util.stream.Stream.of(trigger.card()))
                .flatMap(either -> either.right().stream())
                .map(Library::wrong)
                .filter(reason -> reason != null)
                .findFirst()
                .orElse(null);
    }

    public static Optional<TitleStyle> style(ResourceLocation id) {
        return Optional.ofNullable(styles.get(id));
    }

    /**
     * The style of a card. One that isn't there, as from a server with other files, looks usual.
     */
    static Optional<TitleStyle> cardStyle(ResourceLocation id) {
        return style(id).filter(style -> style.card().isPresent()).or(() -> style(USUAL));
    }

    @Nullable
    public static TitleFont font(ResourceLocation id) {
        return fonts.get(id);
    }

    static Map<ResourceLocation, Card> cards() {
        return cards;
    }

    static Card card(Either<ResourceLocation, Card> card) {
        return card.map(cards::get, inline -> inline);
    }

    static Map<ResourceLocation, Trigger> triggers() {
        return triggers;
    }

    public static Map<ResourceLocation, BarFile> bars() {
        return bars;
    }

    static List<TitleFiles.Problem> problems() {
        return problems;
    }

    public static int version() {
        return version;
    }
}
