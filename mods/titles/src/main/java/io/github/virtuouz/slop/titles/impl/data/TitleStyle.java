package io.github.virtuouz.slop.titles.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;

/** A look, for cards, for boss bars or for both: {@code assets/<namespace>/titles/style/}. */
public record TitleStyle(Optional<CardLook> card, Optional<BarLook> bar) {
    public static final Codec<TitleStyle> CODEC =
            RecordCodecBuilder.<TitleStyle>create(i ->
                            i.group(
                                            CardLook.CODEC
                                                    .optionalFieldOf("card")
                                                    .forGetter(TitleStyle::card),
                                            BarLook.CODEC
                                                    .optionalFieldOf("bar")
                                                    .forGetter(TitleStyle::bar))
                                    .apply(i, TitleStyle::new))
                    .validate(style ->
                            style.card.isEmpty() && style.bar.isEmpty()
                                    ? com.mojang.serialization.DataResult.error(
                                            () -> "Has neither a card nor a bar")
                                    : com.mojang.serialization.DataResult.success(style));

    /** Every picture it needs, to check that they exist. */
    public Stream<ResourceLocation> textures() {
        return Stream.concat(
                Stream.concat(
                                card.stream().flatMap(CardLook::pictures),
                                bar.stream().flatMap(BarLook::pictures))
                        .map(Picture::texture),
                bar.stream().flatMap(BarLook::otherTextures));
    }

    public Stream<ResourceLocation> fonts() {
        return Stream.concat(card.stream().map(CardLook::name), bar.stream().map(BarLook::name))
                .flatMap(ink -> ink.fonts().stream());
    }
}
