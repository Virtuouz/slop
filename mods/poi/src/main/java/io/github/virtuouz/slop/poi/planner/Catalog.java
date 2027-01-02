package io.github.virtuouz.slop.poi.planner;

import io.github.virtuouz.slop.poi.planner.data.Check;
import io.github.virtuouz.slop.poi.planner.data.History;
import io.github.virtuouz.slop.poi.planner.data.Inside;
import io.github.virtuouz.slop.poi.planner.data.LootTheme;
import io.github.virtuouz.slop.poi.planner.data.Parts;
import io.github.virtuouz.slop.poi.planner.data.Piece;
import io.github.virtuouz.slop.poi.planner.data.Poi;
import io.github.virtuouz.slop.poi.planner.data.Purpose;
import io.github.virtuouz.slop.poi.planner.data.RoomType;
import io.github.virtuouz.slop.poi.planner.data.Rule;
import io.github.virtuouz.slop.poi.planner.data.Shape;
import io.github.virtuouz.slop.poi.planner.data.SiteRules;
import io.github.virtuouz.slop.poi.planner.data.Style;
import io.github.virtuouz.slop.poi.planner.data.Trial;
import io.github.virtuouz.slop.poi.planner.data.Weighted;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The files that fit together. Built once from everything that could be read, and then only asked
 * for recipes.
 *
 * <p>A file that names a block, mob or loot table that doesn't exist is left out, and so is one
 * that lacks something it can't do without. A choice among several only loses the missing one.
 */
public final class Catalog {
    /** The folders under {@code slop_poi/}. */
    public static final String POI = "poi";

    public static final String PURPOSE = "purpose";
    public static final String ROOM = "room";
    public static final String STYLE = "style";
    public static final String HISTORY = "history";
    public static final String SHAPE = "shape";
    public static final String PIECE = "piece";
    public static final String LOOT_THEME = "loot_theme";
    public static final String PARTS = "parts";
    public static final String TRIAL = "trial";

    /** The piece that gives a goal room without one its chest. */
    static final String CHEST_PIECE = "slop_poi:chest";

    /** Everything that could be read, by id. */
    public record Files(
            Map<String, Poi> pois,
            Map<String, Purpose> purposes,
            Map<String, RoomType> rooms,
            Map<String, Style> styles,
            Map<String, History> histories,
            Map<String, Shape> shapes,
            Map<String, Set<String>> roomTags,
            Map<String, Piece> pieces,
            Map<String, Parts> parts,
            Map<String, LootTheme> themes,
            Map<String, Trial> trials) {
        public Files(
                Map<String, Poi> pois,
                Map<String, Purpose> purposes,
                Map<String, RoomType> rooms,
                Map<String, Style> styles,
                Map<String, History> histories,
                Map<String, Shape> shapes,
                Map<String, Set<String>> roomTags,
                Map<String, Piece> pieces,
                Map<String, Parts> parts,
                Map<String, LootTheme> themes) {
            this(
                    pois, purposes, rooms, styles, histories, shapes, roomTags, pieces, parts,
                    themes, Map.of());
        }

        public Files(
                Map<String, Poi> pois,
                Map<String, Purpose> purposes,
                Map<String, RoomType> rooms,
                Map<String, Style> styles,
                Map<String, History> histories,
                Map<String, Shape> shapes,
                Map<String, Set<String>> roomTags,
                Map<String, Piece> pieces,
                Map<String, Parts> parts) {
            this(
                    pois, purposes, rooms, styles, histories, shapes, roomTags, pieces, parts,
                    Map.of());
        }

        public Files(
                Map<String, Poi> pois,
                Map<String, Purpose> purposes,
                Map<String, RoomType> rooms,
                Map<String, Style> styles,
                Map<String, History> histories,
                Map<String, Shape> shapes,
                Map<String, Set<String>> roomTags,
                Map<String, Piece> pieces) {
            this(pois, purposes, rooms, styles, histories, shapes, roomTags, pieces, Map.of());
        }
    }

    /**
     * What the game has.
     *
     * @param site what is wrong with a poi's site, if anything
     */
    public record Known(
            Predicate<String> block,
            Predicate<String> mob,
            Predicate<String> lootTable,
            Function<SiteRules, Optional<String>> site) {
        /** With only the mod's own kinds of site, their settings unchecked. */
        public Known(Predicate<String> block, Predicate<String> mob, Predicate<String> lootTable) {
            this(
                    block,
                    mob,
                    lootTable,
                    rules ->
                            Poi.SITE_KINDS.contains(rules.kind())
                                    ? Optional.empty()
                                    : Optional.of("there is no kind of site " + rules.kind()));
        }
    }

    /**
     * Something a pack's author should hear about.
     *
     * @param leftOut whether the whole file is ignored
     */
    public record Problem(String folder, String id, String message, boolean leftOut) {
        /** A line for the log, naming the file. */
        public String describe() {
            int colon = id.indexOf(':');
            return "data/"
                    + id.substring(0, colon)
                    + "/slop_poi/"
                    + folder
                    + "/"
                    + id.substring(colon + 1)
                    + ".json"
                    + (leftOut ? " is left out: " : ": ")
                    + message;
        }
    }

    private final SortedMap<String, Recipe> recipes;
    private final List<Problem> problems;
    private final Map<String, Trial> trials;

    private Catalog(
            SortedMap<String, Recipe> recipes, List<Problem> problems, Map<String, Trial> trials) {
        this.recipes = recipes;
        this.trials = Map.copyOf(trials);
        this.problems = List.copyOf(problems);
    }

    public static Catalog empty() {
        return new Catalog(new TreeMap<>(), List.of(), Map.of());
    }

    /** What a trial spawner does that a piece has filled with this. */
    public Optional<Trial> trial(String id) {
        return Optional.ofNullable(trials.get(id));
    }

    /** The places that can be planned, by id. */
    public SortedMap<String, Recipe> recipes() {
        return Collections.unmodifiableSortedMap(recipes);
    }

    public Optional<Recipe> recipe(String poi) {
        return Optional.ofNullable(recipes.get(poi));
    }

    public List<Problem> problems() {
        return problems;
    }

    public static Catalog of(Files given, Known known) {
        List<Problem> problems = new ArrayList<>();
        Files files = filled(given, known, problems);
        SortedMap<String, Style> styles = styles(files, known, problems);
        SortedMap<String, History> histories = histories(files, known, problems);
        SortedMap<String, RoomType> rooms = rooms(files, known, problems);
        SortedMap<String, Purpose> purposes = purposes(files, rooms, problems);
        SortedMap<String, Recipe> recipes = new TreeMap<>();
        new TreeMap<>(files.pois())
                .forEach((id, poi) -> {
                    Purpose purpose = purposes.get(poi.purpose());
                    if (purpose == null) {
                        problems.add(
                                new Problem(
                                        POI, id, "purpose: there is no " + poi.purpose(), true));
                        return;
                    }
                    Optional<String> wrongSite = known.site().apply(poi.site());
                    if (wrongSite.isPresent()) {
                        problems.add(new Problem(POI, id, "site: " + wrongSite.get(), true));
                        return;
                    }
                    List<Weighted> ofStyle =
                            present(poi.styles(), styles.keySet(), POI, id, "styles", problems);
                    List<Weighted> ofHistory =
                            present(
                                    poi.histories(),
                                    histories.keySet(),
                                    POI,
                                    id,
                                    "histories",
                                    problems);
                    if (ofStyle.isEmpty() || ofHistory.isEmpty()) {
                        String field = ofStyle.isEmpty() ? "styles" : "histories";
                        problems.add(new Problem(POI, id, field + ": none is left", true));
                        return;
                    }
                    Function<Purpose, Recipe> building =
                            of ->
                                    recipe(
                                            id,
                                            poi.choosing(ofStyle, ofHistory),
                                            of,
                                            rooms,
                                            files.roomTags(),
                                            files.shapes().get(of.shape()),
                                            styles,
                                            histories,
                                            files.pieces());
                    Recipe single = building.apply(purpose);
                    if (poi.parts().isEmpty()) {
                        recipes.put(id, single);
                        return;
                    }
                    Parts parts = files.parts().get(poi.parts().get());
                    String missing = missing(poi, parts, purposes, rooms);
                    if (missing != null) {
                        problems.add(new Problem(POI, id, "parts: " + missing, true));
                        return;
                    }
                    Map<String, Recipe> of = new LinkedHashMap<>();
                    parts.parts()
                            .forEach((name, part) ->
                                    of.put(name, building.apply(purposes.get(part.purpose()))));
                    recipes.put(id, large(single, parts, of, rooms, files));
                });
        return new Catalog(recipes, problems, files.trials());
    }

    /** The files with every loot theme in them resolved into its tables. */
    private static Files filled(Files files, Known known, List<Problem> problems) {
        Map<String, LootTheme> themes = new TreeMap<>();
        new TreeMap<>(files.themes())
                .forEach((id, theme) -> {
                    List<String> missing = new ArrayList<>();
                    for (String table : Set.of(theme.table(), theme.of(false))) {
                        if (!known.lootTable().test(table)) {
                            missing.add("there is no loot table " + table);
                        }
                    }
                    if (missing.isEmpty()) {
                        themes.put(id, theme);
                    } else {
                        problems.add(new Problem(LOOT_THEME, id, String.join("; ", missing), true));
                    }
                });
        Map<String, Trial> trials = new TreeMap<>();
        new TreeMap<>(files.trials())
                .forEach((id, trial) -> {
                    List<String> missing = new ArrayList<>();
                    for (Weighted mob : trial.mobs()) {
                        if (!known.mob().test(mob.id())) {
                            missing.add("there is no mob " + mob.id());
                        }
                    }
                    for (Weighted table : trial.rewards()) {
                        if (!known.lootTable().test(table.id())) {
                            missing.add("there is no loot table " + table.id());
                        }
                    }
                    if (missing.isEmpty()) {
                        trials.put(id, trial);
                    } else {
                        problems.add(new Problem(TRIAL, id, String.join("; ", missing), true));
                    }
                });
        Map<String, RoomType> rooms = new LinkedHashMap<>();
        files.rooms()
                .forEach((id, room) -> {
                    if (room.refusesItsBoss().isPresent()) {
                        problems.add(new Problem(ROOM, id, room.refusesItsBoss().get(), true));
                        return;
                    }
                    Inside inside = room.inside();
                    if (inside.theme().isEmpty()) {
                        rooms.put(id, room);
                        return;
                    }
                    LootTheme theme = themes.get(inside.theme().get());
                    if (theme == null) {
                        problems.add(
                                new Problem(
                                        ROOM,
                                        id,
                                        "inside.theme: there is no loot theme "
                                                + inside.theme().get(),
                                        true));
                        return;
                    }
                    rooms.put(id, room.with(inside.with(theme)));
                });
        Map<String, Piece> pieces = new LinkedHashMap<>();
        files.pieces()
                .forEach((id, piece) -> {
                    List<Piece.Fill> fills = new ArrayList<>();
                    for (Piece.Fill fill : piece.fill()) {
                        String wrong = wrong(fill, themes, trials, known);
                        if (wrong != null) {
                            problems.add(new Problem(PIECE, id, "fill: " + wrong, false));
                        } else {
                            fills.add(fill.theme().map(t -> fill.with(themes.get(t))).orElse(fill));
                        }
                    }
                    pieces.put(
                            id,
                            new Piece(
                                    piece.at(),
                                    piece.count(),
                                    piece.light(),
                                    piece.keep(),
                                    piece.variants(),
                                    fills));
                });
        return new Files(
                files.pois(),
                files.purposes(),
                rooms,
                files.styles(),
                files.histories(),
                files.shapes(),
                files.roomTags(),
                pieces,
                files.parts(),
                themes,
                trials);
    }

    private static String wrong(
            Piece.Fill fill,
            Map<String, LootTheme> themes,
            Map<String, Trial> trials,
            Known known) {
        if (!known.block().test(fill.block())) {
            return "there is no block " + fill.block();
        }
        if (fill.theme().isPresent() && !themes.containsKey(fill.theme().get())) {
            return "there is no loot theme " + fill.theme().get();
        }
        if (fill.trial().isPresent() && !trials.containsKey(fill.trial().get())) {
            return "there is no trial " + fill.trial().get();
        }
        return fill.table().isPresent() && !known.lootTable().test(fill.table().get())
                ? "there is no loot table " + fill.table().get()
                : null;
    }

    /** What the parts file names that isn't there, or null. */
    private static String missing(
            Poi poi, Parts parts, Map<String, Purpose> purposes, Map<String, RoomType> rooms) {
        if (parts == null) {
            return "there is no " + poi.parts().orElseThrow();
        }
        for (Map.Entry<String, Parts.Part> part : parts.parts().entrySet()) {
            if (!purposes.containsKey(part.getValue().purpose())) {
                return part.getKey() + ": there is no purpose " + part.getValue().purpose();
            }
        }
        for (String room : openRooms(parts)) {
            if (!rooms.containsKey(room)) {
                return "there is no room " + room;
            }
        }
        return null;
    }

    private static Set<String> openRooms(Parts parts) {
        Set<String> open = new TreeSet<>(Set.of(parts.yard().room()));
        parts.wall().flatMap(Parts.Wall::walk).ifPresent(open::add);
        parts.parts().values().forEach(part -> part.top().ifPresent(open::add));
        return open;
    }

    /** The recipe of a whole place of parts: all rooms of its parts, its yard and its wall. */
    private static Recipe large(
            Recipe single,
            Parts parts,
            Map<String, Recipe> of,
            Map<String, RoomType> rooms,
            Files files) {
        Map<String, RoomType> all = new TreeMap<>();
        of.values().forEach(part -> all.putAll(part.rooms()));
        openRooms(parts).forEach(room -> all.put(room, rooms.get(room)));
        Map<String, Set<String>> tags = new TreeMap<>();
        files.roomTags()
                .forEach((tag, members) -> {
                    Set<String> here = new TreeSet<>(members);
                    here.retainAll(all.keySet());
                    if (!here.isEmpty()) {
                        tags.put(tag, here);
                    }
                });
        return new Recipe(
                single.id(),
                single.poi(),
                single.purpose(),
                single.shape(),
                Collections.unmodifiableMap(all),
                Collections.unmodifiableMap(tags),
                single.styles(),
                single.histories(),
                ofRooms(all, single.styles(), files.pieces()),
                Optional.of(new Recipe.Assembly(parts, Collections.unmodifiableMap(of))));
    }

    private static SortedMap<String, Style> styles(
            Files files, Known known, List<Problem> problems) {
        SortedMap<String, Style> styles = new TreeMap<>();
        files.styles()
                .forEach((id, style) -> {
                    List<String> missing =
                            new TreeMap<>(style.blocks())
                                    .entrySet().stream()
                                            .flatMap(role ->
                                                    role.getValue().stream()
                                                            .filter(block ->
                                                                    !known.block().test(block.id()))
                                                            .map(block ->
                                                                    "blocks."
                                                                            + role.getKey()
                                                                            + ": there is no block "
                                                                            + block.id()))
                                            .toList();
                    if (missing.isEmpty()) {
                        styles.put(id, style);
                    } else {
                        problems.add(new Problem(STYLE, id, String.join("; ", missing), true));
                    }
                });
        return styles;
    }

    private static SortedMap<String, History> histories(
            Files files, Known known, List<Problem> problems) {
        SortedMap<String, History> histories = new TreeMap<>();
        files.histories()
                .forEach((id, history) -> {
                    List<String> missing = new ArrayList<>();
                    for (Weighted mob : history.mobs()) {
                        if (!known.mob().test(mob.id())) {
                            missing.add("mobs: there is no mob " + mob.id());
                        }
                    }
                    for (Weighted table : history.loot()) {
                        if (!known.lootTable().test(table.id())) {
                            missing.add("loot: there is no loot table " + table.id());
                        }
                    }
                    if (missing.isEmpty()) {
                        histories.put(id, history);
                    } else {
                        problems.add(new Problem(HISTORY, id, String.join("; ", missing), true));
                    }
                });
        return histories;
    }

    /** The purposes with the rooms that joined them, and without rooms that don't exist. */
    private static SortedMap<String, Purpose> purposes(
            Files files, SortedMap<String, RoomType> rooms, List<Problem> problems) {
        rooms.forEach((id, room) ->
                room.joins().stream()
                        .filter(join -> !files.purposes().containsKey(join.purpose()))
                        .forEach(join ->
                                problems.add(
                                        new Problem(
                                                ROOM,
                                                id,
                                                "joins: there is no purpose " + join.purpose(),
                                                false))));
        SortedMap<String, Purpose> purposes = new TreeMap<>();
        new TreeMap<>(files.purposes())
                .forEach((id, purpose) -> {
                    List<String> missing =
                            purpose.rooms().required().stream()
                                    .map(Purpose.Needed::id)
                                    .filter(room -> !rooms.containsKey(room))
                                    .toList();
                    if (!missing.isEmpty()) {
                        problems.add(
                                new Problem(
                                        PURPOSE,
                                        id,
                                        "rooms.required: there is no room "
                                                + String.join(", ", missing),
                                        true));
                        return;
                    }
                    List<Purpose.Needed> required = new ArrayList<>(purpose.rooms().required());
                    List<Weighted> optional =
                            new ArrayList<>(
                                    present(
                                            purpose.rooms().optional(),
                                            rooms.keySet(),
                                            PURPOSE,
                                            id,
                                            "rooms.optional",
                                            problems));
                    List<Weighted> rare =
                            new ArrayList<>(
                                    present(
                                            purpose.rooms().rare(),
                                            rooms.keySet(),
                                            PURPOSE,
                                            id,
                                            "rooms.rare",
                                            problems));
                    join(id, rooms, required, optional, rare);
                    Purpose joined =
                            new Purpose(
                                    new Purpose.Rooms(
                                            List.copyOf(required),
                                            List.copyOf(optional),
                                            List.copyOf(rare)),
                                    purpose.shape(),
                                    purpose.roomCount(),
                                    purpose.routeLength(),
                                    purpose.branches(),
                                    purpose.loops(),
                                    purpose.rules());
                    joined = placeable(id, joined, rooms, files.roomTags(), problems);
                    if (joined == null) {
                        return;
                    }
                    Shape shape = files.shapes().get(purpose.shape());
                    if (shape == null) {
                        problems.add(
                                new Problem(
                                        PURPOSE,
                                        id,
                                        "shape: there is no " + purpose.shape(),
                                        true));
                    } else if (MapSize.options(joined, ofPurpose(joined, rooms), shape).isEmpty()) {
                        problems.add(
                                new Problem(
                                        PURPOSE,
                                        id,
                                        "room_count, route_length, branches and the required rooms"
                                                + " don't fit together in the shape "
                                                + purpose.shape(),
                                        true));
                    } else {
                        purposes.put(id, joined);
                    }
                });
        return purposes;
    }

    private static Map<String, RoomType> ofPurpose(
            Purpose purpose, SortedMap<String, RoomType> rooms) {
        Map<String, RoomType> listed = new TreeMap<>();
        purpose.rooms().required().forEach(room -> listed.put(room.id(), rooms.get(room.id())));
        purpose.rooms().optional().forEach(room -> listed.put(room.id(), rooms.get(room.id())));
        purpose.rooms().rare().forEach(room -> listed.put(room.id(), rooms.get(room.id())));
        return listed;
    }

    /**
     * The purpose without the rooms that could never be placed in it, or null if one that it needs
     * is among them.
     */
    private static Purpose placeable(
            String id,
            Purpose purpose,
            SortedMap<String, RoomType> rooms,
            Map<String, Set<String>> tags,
            List<Problem> problems) {
        Map<String, RoomType> listed = ofPurpose(purpose, rooms);
        Map<String, Integer> needed = RoomCounts.needed(purpose, listed);
        Set<String> never = new TreeSet<>();
        boolean usable = true;
        int atEntrance = 0;
        for (Map.Entry<String, RoomType> entry : listed.entrySet()) {
            String room = entry.getKey();
            RoomType type = entry.getValue();
            RoomRules rules = RoomRules.of(room, type, purpose, tags);
            int count = needed.getOrDefault(room, 0);
            String why = contradiction(rules, listed.keySet(), tags);
            if (why == null && count > type.count().max()) {
                why = count + " are needed, but its count allows " + type.count().max();
            }
            if (why == null && count > 0 && onlyHidden(rules)) {
                why = "it has to be there, but only fits in a hidden spot";
            }
            if (rules.requires().containsKey("entrance_only")) {
                atEntrance += count;
            }
            if (why != null) {
                problems.add(
                        new Problem(
                                PURPOSE,
                                id,
                                "rooms: " + room + " can't be placed: " + why,
                                count > 0));
                never.add(room);
                usable &= count == 0;
            }
        }
        if (atEntrance > 1) {
            problems.add(
                    new Problem(
                            PURPOSE,
                            id,
                            "rooms: "
                                    + atEntrance
                                    + " rooms are needed at the entrance, which is one spot",
                            true));
            usable = false;
        }
        if (!usable) {
            return null;
        }
        return new Purpose(
                new Purpose.Rooms(
                        purpose.rooms().required(),
                        purpose.rooms().optional().stream()
                                .filter(room -> !never.contains(room.id()))
                                .toList(),
                        purpose.rooms().rare().stream()
                                .filter(room -> !never.contains(room.id()))
                                .toList()),
                purpose.shape(),
                purpose.roomCount(),
                purpose.routeLength(),
                purpose.branches(),
                purpose.loops(),
                purpose.rules());
    }

    /** Rules that no map and no choice of rooms can meet, as far as that is plain to see. */
    private static String contradiction(
            RoomRules rules, Set<String> listed, Map<String, Set<String>> tags) {
        Set<String> zones = new TreeSet<>(Set.of("entrance", "public", "private", "core"));
        Map<String, String> flags = new TreeMap<>();
        for (Rule rule : rules.requires().values()) {
            if (rule.name().equals("zone")) {
                Set<String> allowed = new TreeSet<>();
                rule.value().getAsJsonArray().forEach(zone -> allowed.add(zone.getAsString()));
                zones.retainAll(allowed);
            }
            String value = rule.value().toString();
            if ((value.equals("true") || value.equals("false"))
                    && !value.equals(flags.merge(rule.name(), value, (first, second) -> first))) {
                return rule.name() + " is required both true and false";
            }
            if (rule.check().looks() == Check.Looks.FOR_ROOMS
                    && listed.stream()
                            .noneMatch(
                                    room -> RoomRules.matches(room, rule.check().rooms(), tags))) {
                return rule.name() + ": the purpose has none of " + rule.check().rooms();
            }
        }
        return zones.isEmpty() ? "its rules leave no zone" : null;
    }

    private static boolean onlyHidden(RoomRules rules) {
        return rules.requires().values().stream()
                .anyMatch(rule -> rule.name().equals("hidden") && rule.value().getAsBoolean());
    }

    /** Adds the rooms that name this purpose. What the purpose's own file says wins. */
    private static void join(
            String purpose,
            SortedMap<String, RoomType> rooms,
            List<Purpose.Needed> required,
            List<Weighted> optional,
            List<Weighted> rare) {
        Set<String> listed = new TreeSet<>();
        required.forEach(room -> listed.add(room.id()));
        optional.forEach(room -> listed.add(room.id()));
        rare.forEach(room -> listed.add(room.id()));
        rooms.forEach((id, room) -> {
            for (RoomType.Join join : room.joins()) {
                if (join.purpose().equals(purpose) && listed.add(id)) {
                    switch (join.group()) {
                        case REQUIRED -> required.add(new Purpose.Needed(id, join.count()));
                        case OPTIONAL -> optional.add(new Weighted(id, join.weight()));
                        case RARE -> rare.add(new Weighted(id, join.weight()));
                    }
                }
            }
        });
    }

    private static List<Weighted> present(
            List<Weighted> choices,
            Set<String> there,
            String folder,
            String id,
            String field,
            List<Problem> problems) {
        choices.stream()
                .filter(choice -> !there.contains(choice.id()))
                .forEach(choice ->
                        problems.add(
                                new Problem(
                                        folder,
                                        id,
                                        field + ": there is no " + choice.id(),
                                        false)));
        return choices.stream().filter(choice -> there.contains(choice.id())).toList();
    }

    private static Recipe recipe(
            String id,
            Poi poi,
            Purpose purpose,
            SortedMap<String, RoomType> rooms,
            Map<String, Set<String>> roomTags,
            Shape shape,
            SortedMap<String, Style> styles,
            SortedMap<String, History> histories,
            Map<String, Piece> pieces) {
        Set<String> used = new TreeSet<>();
        purpose.rooms().required().forEach(room -> used.add(room.id()));
        purpose.rooms().optional().forEach(room -> used.add(room.id()));
        purpose.rooms().rare().forEach(room -> used.add(room.id()));
        Map<String, RoomType> ofPlace = new LinkedHashMap<>();
        used.forEach(room -> ofPlace.put(room, rooms.get(room)));
        Map<String, Set<String>> tags = new TreeMap<>();
        roomTags.forEach((tag, members) -> {
            Set<String> here = new TreeSet<>(members);
            here.retainAll(used);
            if (!here.isEmpty()) {
                tags.put(tag, here);
            }
        });
        Map<String, Style> ofStyle = new LinkedHashMap<>();
        poi.styles().forEach(style -> ofStyle.put(style.id(), styles.get(style.id())));
        Map<String, History> ofHistory = new LinkedHashMap<>();
        poi.histories()
                .forEach(history -> ofHistory.put(history.id(), histories.get(history.id())));
        return new Recipe(
                id,
                poi,
                purpose,
                shape,
                Collections.unmodifiableMap(ofPlace),
                Collections.unmodifiableMap(tags),
                Collections.unmodifiableMap(ofStyle),
                Collections.unmodifiableMap(ofHistory),
                ofRooms(ofPlace, ofStyle, pieces));
    }

    private static Map<String, Piece> ofRooms(
            Map<String, RoomType> rooms, Map<String, Style> styles, Map<String, Piece> pieces) {
        Set<String> used = new TreeSet<>();
        styles.values().stream()
                .flatMap(style -> style.outside().stream())
                .flatMap(look -> look.around().stream())
                .flatMap(around -> around.things().stream())
                .forEach(thing -> used.add(thing.piece()));
        used.add(CHEST_PIECE);
        rooms.values().forEach(room -> room.pieces().values().forEach(used::addAll));
        Map<String, Piece> here = new TreeMap<>();
        used.stream()
                .filter(pieces::containsKey)
                .forEach(piece -> here.put(piece, pieces.get(piece)));
        return Collections.unmodifiableMap(here);
    }

    /** The rooms that name only what exists. A missing piece is just missing from them. */
    private static SortedMap<String, RoomType> rooms(
            Files files, Known known, List<Problem> problems) {
        SortedMap<String, RoomType> rooms = new TreeMap<>();
        new TreeMap<>(files.rooms())
                .forEach((id, room) -> {
                    List<String> missing = new ArrayList<>();
                    Inside inside = room.inside();
                    inside.mobs().stream()
                            .filter(mob -> !known.mob().test(mob.id()))
                            .forEach(
                                    mob -> missing.add("inside.mobs: there is no mob " + mob.id()));
                    inside.loot().stream()
                            .filter(loot -> !known.lootTable().test(loot.id()))
                            .forEach(loot ->
                                    missing.add(
                                            "inside.loot: there is no loot table " + loot.id()));
                    inside.small()
                            .filter(table -> !known.lootTable().test(table))
                            .ifPresent(table ->
                                    missing.add("inside.small: there is no loot table " + table));
                    inside.captives().stream()
                            .filter(mob -> !known.mob().test(mob.id()))
                            .forEach(mob ->
                                    missing.add("inside.captives: there is no mob " + mob.id()));
                    inside.carpet()
                            .filter(block -> !known.block().test(block))
                            .ifPresent(block ->
                                    missing.add("inside.carpet: there is no block " + block));
                    room.needs().stream()
                            .filter(piece ->
                                    room.pieces().isEmpty()
                                            || !room.pieces().values().stream()
                                                    .allMatch(of -> of.contains(piece)))
                            .forEach(piece ->
                                    missing.add("needs: " + piece + " isn't one of its pieces"));
                    if (!missing.isEmpty()) {
                        problems.add(new Problem(ROOM, id, String.join("; ", missing), true));
                        return;
                    }
                    room.pieces().values().stream()
                            .flatMap(List::stream)
                            .distinct()
                            .filter(piece -> !files.pieces().containsKey(piece))
                            .forEach(piece ->
                                    problems.add(
                                            new Problem(
                                                    ROOM,
                                                    id,
                                                    "pieces: there is no " + piece,
                                                    false)));
                    rooms.put(id, room);
                });
        return rooms;
    }
}
