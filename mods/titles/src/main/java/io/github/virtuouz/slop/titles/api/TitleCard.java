package io.github.virtuouz.slop.titles.api;

import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * A card made in code.
 *
 * @param line below the name
 * @param style the ID of a style file, such as {@code slop_titles:iron/card}
 * @param importance see {@link Importance}
 * @param seconds how long it shows, or empty for as long as the style says
 */
public record TitleCard(
        Component name,
        Optional<Component> line,
        ResourceLocation style,
        int importance,
        Optional<Double> seconds) {
    /** The game's name for a style of this mod: {@code iron/card}. */
    public static ResourceLocation ownStyle(String name) {
        return ResourceLocation.fromNamespaceAndPath("slop_titles", name);
    }

    public TitleCard {
        if (importance < 0 || importance > 100) {
            throw new IllegalArgumentException("Importance is from 0 to 100: " + importance);
        }
        if (seconds.filter(length -> !(length >= 0.5 && length <= 60)).isPresent()) {
            throw new IllegalArgumentException("Between half a second and a minute: " + seconds);
        }
    }

    public TitleCard(Component name, ResourceLocation style, int importance) {
        this(name, Optional.empty(), style, importance, Optional.empty());
    }
}
