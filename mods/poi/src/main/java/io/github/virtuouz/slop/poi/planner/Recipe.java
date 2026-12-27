package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.data.Parts;
import io.github.virtuouz.slop.poi.planner.data.Piece;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Shape;
import io.github.virtuouz.slop.poi.planner.data.Style;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Everything about one kind of place, with every name in it resolved. Only {@link Catalog} makes
 * them.
 *
 * @param purpose with the rooms that joined it
 * @param rooms only those the purpose names
 * @param roomTags the rooms of this place in each tag
 * @param assembly for a place made of several buildings, whose rooms are all among {@code rooms}
 */
public record Recipe(
        String id,
        Poi poi,
        Purpose purpose,
        Shape shape,
        Map<String, RoomType> rooms,
        Map<String, Set<String>> roomTags,
        Map<String, Style> styles,
        Map<String, History> histories,
        Map<String, Piece> pieces,
        Optional<Assembly> assembly) {
    /**
     * The buildings of a large place.
     *
     * @param of what each part is planned with, by the part's name
     */
    public record Assembly(Parts file, Map<String, Recipe> of) {}

    public Recipe(
            String id,
            Poi poi,
            Purpose purpose,
            Shape shape,
            Map<String, RoomType> rooms,
            Map<String, Set<String>> roomTags,
            Map<String, Style> styles,
            Map<String, History> histories,
            Map<String, Piece> pieces) {
        this(id, poi, purpose, shape, rooms, roomTags, styles, histories, pieces, Optional.empty());
    }

    public Recipe(
            String id,
            Poi poi,
            Purpose purpose,
            Shape shape,
            Map<String, RoomType> rooms,
            Map<String, Set<String>> roomTags,
            Map<String, Style> styles,
            Map<String, History> histories) {
        this(id, poi, purpose, shape, rooms, roomTags, styles, histories, Map.of());
    }
}
