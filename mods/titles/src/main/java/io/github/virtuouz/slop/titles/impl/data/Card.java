package io.github.virtuouz.slop.titles.impl.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.titles.api.Importance;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;

/**
 * What a card says: {@code titles/card/}, or written into a trigger.
 *
 * @param name if missing, that of what set the trigger off
 * @param line below the name
 * @param importance from 0 to 100. See {@link Importance}.
 * @param seconds instead of the style's
 * @param sounds instead of the style's, silent for now
 */
public record Card(
        Optional<Component> name,
        Optional<Component> line,
        ResourceLocation style,
        int importance,
        Optional<Double> seconds,
        Optional<CardLook.Sounds> sounds) {
    public static final Codec<Card> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ComponentSerialization.CODEC
                                            .optionalFieldOf("name")
                                            .forGetter(Card::name),
                                    ComponentSerialization.CODEC
                                            .optionalFieldOf("line")
                                            .forGetter(Card::line),
                                    ResourceLocation.CODEC.fieldOf("style").forGetter(Card::style),
                                    Codec.intRange(0, 100)
                                            .optionalFieldOf("importance", Importance.NOTABLE)
                                            .forGetter(Card::importance),
                                    Codec.doubleRange(0.5, 60)
                                            .optionalFieldOf("seconds")
                                            .forGetter(Card::seconds),
                                    CardLook.Sounds.CODEC
                                            .optionalFieldOf("sounds")
                                            .forGetter(Card::sounds))
                            .apply(i, Card::new));

    /** A card's id, or the card itself. */
    public static final Codec<Either<ResourceLocation, Card>> ID_OR_CARD =
            Codec.either(ResourceLocation.CODEC, CODEC);

    /** The same card with a name, if it had none. */
    public Card named(Component other) {
        return name.isPresent()
                ? this
                : new Card(Optional.of(other), line, style, importance, seconds, sounds);
    }

    /**
     * With a name that carries its own second line, such as "Celophane, She Who Outlived the
     * Stars", divided into the two. Only if neither was given.
     */
    public Card split() {
        if (line.isPresent() || name.isEmpty()) {
            return this;
        }
        String[] parts = Names.split(name.get().getString());
        return parts.length < 2
                ? this
                : new Card(
                        Optional.of(Component.literal(parts[0])),
                        Optional.of(Component.literal(parts[1])),
                        style,
                        importance,
                        seconds,
                        sounds);
    }
}
