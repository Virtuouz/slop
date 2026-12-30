package io.github.virtuouz.slop.weapons.impl.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The mod's own heads and handles: every pair makes a kind, or is a gap that we know of. */
class KindsTest {
    private static final Path DATA = Path.of("../../../src/main/resources/data/slop_weapons");

    /** Take one out once there is a kind for it. */
    private static final Set<String> KNOWN_GAPS =
            Set.of(
                    "straight + long",
                    "short + long",
                    "hammer + short",
                    "great_blade + short",
                    "short + great",
                    "straight + great",
                    "great_hammer + long",
                    "great_blade + great",
                    "great_hammer + short",
                    "hammer + great");

    private static Kinds ours;

    @BeforeAll
    static void read() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        ours =
                kinds(
                        read("slop_weapons/weapon_type", WeaponType.CODEC),
                        read("slop_weapons/part", Part.CODEC));
    }

    @Test
    void trialPartsAreIsolatedFromRollsAndSwaps() {
        var kind = ours.of(id("great_hammer")).orElseThrow();
        assertTrue(kind.twoHanded());
        assertEquals(0, kind.type().weight());
        assertEquals(List.of("great_haft"), names(kind, Part.Slot.HANDLE));
        assertEquals(List.of("great_hammer_c"), names(kind, Part.Slot.BLADE));
        for (var fitting : List.of(kind.blades().getFirst(), kind.handles().getFirst())) {
            assertEquals(0, fitting.part().weight());
            assertTrue(fitting.part().foundOnly());
        }
    }

    @Test
    void heldSizeAllowsAFullScaleHammer() throws IOException {
        var json =
                JsonParser.parseString(
                                Files.readString(
                                        DATA.resolve("slop_weapons/weapon_type/hammer.json")))
                        .getAsJsonObject();
        for (double size : new double[] {4.7, 5}) {
            json.addProperty("held_size", size);
            assertEquals(
                    size, WeaponType.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().heldSize());
        }
        json.addProperty("held_size", 5.01);
        assertTrue(WeaponType.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent());
    }

    @Test
    void everyHeadAndHandleMakesAKindOrIsAKnownGap() {
        StringBuilder table = new StringBuilder("Kinds by head and handle:\n");
        ours.table()
                .forEach((head, row) ->
                        row.forEach((length, made) ->
                                table.append("  ")
                                        .append(Kinds.shown(head))
                                        .append(" + ")
                                        .append(Kinds.shown(length))
                                        .append(": ")
                                        .append(made.isEmpty() ? "none" : made)
                                        .append('\n')));
        System.out.print(table);
        assertEquals(KNOWN_GAPS, new HashSet<>(ours.gaps()), table.toString());
        assertEquals(List.of(), ours.problems());
    }

    @Test
    void aPartIsForTheKindsOfItsClassOrLength() {
        Kinds.Kind sword = ours.of(id("sword")).orElseThrow();
        Kinds.Kind dagger = ours.of(id("dagger")).orElseThrow();
        Kinds.Kind hammer = ours.of(id("hammer")).orElseThrow();
        Kinds.Kind ultra = ours.of(id("ultra_greatsword")).orElseThrow();
        assertTrue(ultra.twoHanded());
        assertTrue(names(ultra, Part.Slot.BLADE).contains("coulter"));
        assertEquals(names(hammer, Part.Slot.HANDLE), names(ultra, Part.Slot.HANDLE));
        assertEquals(
                Optional.of(ultra),
                ours.with(hammer, Optional.of(id("coulter")), Optional.of(id("long_handle"))));
        assertEquals(List.of("cleaver_blade", "straight_blade"), names(sword, Part.Slot.BLADE));
        assertEquals(List.of("hook_blade", "shiv_blade"), names(dagger, Part.Slot.BLADE));
        assertEquals(List.of("long_handle", "short_haft"), names(hammer, Part.Slot.HANDLE));
        assertEquals(names(sword, Part.Slot.HANDLE), names(dagger, Part.Slot.HANDLE));
        assertTrue(hammer.twoHanded() && !sword.twoHanded() && !dagger.twoHanded());

        // Another blade makes another kind, a wrong handle none.
        assertEquals(
                Optional.of(dagger),
                ours.with(sword, Optional.of(id("shiv_blade")), Optional.of(id("long_grip"))));
        assertEquals(
                Optional.empty(),
                ours.with(
                        sword, Optional.of(id("straight_blade")), Optional.of(id("long_handle"))));
        // A handle that no data describes any more: the weapon stays what it is.
        assertEquals(
                Optional.of(sword),
                ours.with(sword, Optional.of(id("cleaver_blade")), Optional.of(id("gone"))));
        assertEquals(
                Optional.empty(),
                ours.with(sword, Optional.of(id("shiv_blade")), Optional.of(id("gone"))));
    }

    @Test
    void mistakesNameTheFile() throws IOException {
        Map<ResourceLocation, WeaponType> types =
                new TreeMap<>(read("slop_weapons/weapon_type", WeaponType.CODEC));
        Map<ResourceLocation, Part> parts = new TreeMap<>(read("slop_weapons/part", Part.CODEC));
        types.put(
                id("twin"),
                parse(
                        WeaponType.CODEC,
                        "{item:'a:twin',head:'slop_weapons:hammer',handle:'slop_weapons:long',"
                                + "attack_speed:1,damage_factor:1}"));
        types.put(
                id("typo"),
                parse(
                        WeaponType.CODEC,
                        "{item:'slop_weapons:sword',head:'slop_weapons:strait',"
                                + "handle:'slop_weapons:long',attack_speed:1,damage_factor:1}"));
        parts.put(id("lost"), parse(Part.CODEC, "{slot:'blade',class:'slop_weapons:axe'}"));
        String problems = String.join("\n", kinds(types, parts).problems());
        for (String wanted :
                List.of(
                        "[slop_weapons:hammer, slop_weapons:twin] are all",
                        "weapon_type/typo.json: head: there is no head class slop_weapons:strait",
                        "weapon_type/typo.json: item: slop_weapons:sword is that of",
                        "weapon_type/typo.json: there is no blade for it",
                        "part/lost.json: class: there is no slop_weapons:axe",
                        "part/lost.json: no kind of weapon has it")) {
            assertTrue(problems.contains(wanted), wanted + " in\n" + problems);
        }
        assertTrue(
                Part.CODEC.parse(JsonOps.INSTANCE, json("{slot:'blade',length:'a:b'}")).isError());
    }

    private static List<String> names(Kinds.Kind kind, Part.Slot slot) {
        return kind.parts(slot).stream().map(part -> part.id().getPath()).toList();
    }

    private static Kinds kinds(
            Map<ResourceLocation, WeaponType> types, Map<ResourceLocation, Part> parts)
            throws IOException {
        Kinds.Links links = new Kinds.Links();
        links.classes = read("slop_weapons/head_class", HeadClass.CODEC).keySet();
        links.lengths = read("slop_weapons/handle_length", HandleLength.CODEC);
        Map<ResourceLocation, List<ResourceLocation>> tags =
                read(
                        "tags/slop_weapons/part",
                        ResourceLocation.CODEC.listOf().fieldOf("values").codec());
        links.partTags = tag -> Set.copyOf(tags.getOrDefault(tag, List.of()));
        return new Kinds(types, parts, links);
    }

    private static <T> Map<ResourceLocation, T> read(String folder, Codec<T> codec)
            throws IOException {
        Map<ResourceLocation, T> found = new TreeMap<>();
        try (Stream<Path> files = Files.list(DATA.resolve(folder))) {
            for (Path file : files.toList()) {
                found.put(
                        id(file.getFileName().toString().replace(".json", "")),
                        parse(codec, Files.readString(file)));
            }
        }
        return found;
    }

    private static <T> T parse(Codec<T> codec, String text) {
        return codec.parse(JsonOps.INSTANCE, json(text)).getOrThrow();
    }

    private static JsonElement json(String text) {
        return JsonParser.parseString(text);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }
}
