package io.github.virtuouz.slop.combat.impl.dual;

import static io.github.virtuouz.slop.combat.impl.data.DataCodecs.named;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.DualStyle;
import io.github.virtuouz.slop.combat.impl.CombatConfig;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;
import io.github.virtuouz.slop.combat.impl.data.WeaponEntry;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * What the server's config says about items and pairs, without a data pack. It wins over data
 * packs, which win over the guess. A player's game uses what its server sent.
 */
public final class Overrides {
    /** What is said about an item or a tag. An empty field leaves that to the data. */
    public record Item(
            Optional<ResourceLocation> moveset,
            Optional<Boolean> twoHanded,
            Optional<Boolean> dualWield) {
        static final Item NOTHING = new Item(Optional.empty(), Optional.empty(), Optional.empty());

        static final Codec<Item> CODEC =
                DataCodecs.strict(
                                RecordCodecBuilder.<Item>mapCodec(i ->
                                        i.group(
                                                        named("moveset", ResourceLocation.CODEC)
                                                                .optionalFieldOf("moveset")
                                                                .forGetter(Item::moveset),
                                                        named("two_handed", Codec.BOOL)
                                                                .optionalFieldOf("two_handed")
                                                                .forGetter(Item::twoHanded),
                                                        named("dual_wield", Codec.BOOL)
                                                                .optionalFieldOf("dual_wield")
                                                                .forGetter(Item::dualWield))
                                                .apply(i, Item::new)))
                        .codec();
    }

    /** A pair's style: a pair file's ID, or written out. */
    public record Pair(
            WeaponEntry.ItemRef main,
            WeaponEntry.ItemRef off,
            Either<ResourceLocation, DualStyle> style) {
        static final Codec<Pair> CODEC =
                DataCodecs.strict(
                                RecordCodecBuilder.<Pair>mapCodec(i ->
                                        i.group(
                                                        named("main", WeaponEntry.ItemRef.CODEC)
                                                                .fieldOf("main")
                                                                .forGetter(Pair::main),
                                                        named("off", WeaponEntry.ItemRef.CODEC)
                                                                .fieldOf("off")
                                                                .forGetter(Pair::off),
                                                        named(
                                                                        "style",
                                                                        Codec.either(
                                                                                ResourceLocation
                                                                                        .CODEC,
                                                                                DualStyle.CODEC))
                                                                .fieldOf("style")
                                                                .forGetter(Pair::style))
                                                .apply(i, Pair::new)))
                        .codec();
    }

    private final Map<WeaponEntry.ItemRef, Item> items;
    private final List<Pair> pairs;

    private Overrides(Map<WeaponEntry.ItemRef, Item> items, List<Pair> pairs) {
        this.items = items;
        this.pairs = pairs;
    }

    private record Read(DualSettings from, Overrides overrides) {}

    // What the server sent, in a player's game.
    @Nullable private static volatile DualSettings synced;
    @Nullable private static volatile Read last;

    /** Back to one's own config, after leaving a server. */
    public static void forget() {
        synced = null;
    }

    /** The values in force: the server's in a player's game. */
    public static DualSettings settings() {
        DualSettings settings = synced;
        return settings != null ? settings : CombatConfig.get().dual();
    }

    /** The values as text, to send, and {@link #synced(String)} on the other side. */
    public static String written(DualSettings settings) {
        return DualSettings.CODEC.encodeStart(JsonOps.INSTANCE, settings).getOrThrow().toString();
    }

    public static void synced(String json) {
        DualSettings.CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString(json))
                .resultOrPartial(SlopCombat.LOGGER::warn)
                .ifPresent(settings -> synced = settings);
    }

    public static Overrides current() {
        DualSettings settings = settings();
        Read read = last;
        if (read == null || read.from() != settings) {
            List<String> problems = new ArrayList<>();
            read = new Read(settings, read(settings, problems));
            last = read;
            problems.forEach(
                    problem -> SlopCombat.LOGGER.warn("config/slop_combat.json: {}", problem));
        }
        return read.overrides();
    }

    /** Reads what can be read and names the rest in {@code problems}. */
    public static Overrides read(DualSettings settings, List<String> problems) {
        Map<WeaponEntry.ItemRef, Item> items = new LinkedHashMap<>();
        settings.items()
                .forEach((name, value) -> {
                    String at = "dual.items." + name;
                    Optional<WeaponEntry.ItemRef> ref =
                            WeaponEntry.ItemRef.CODEC
                                    .parse(JsonOps.INSTANCE, new JsonPrimitive(name))
                                    .result();
                    DataResult<Item> item = parse(Item.CODEC, value);
                    if (ref.isEmpty()) {
                        problems.add(at + " is skipped: not an item ID or #tag");
                    } else if (item.result().isEmpty()) {
                        problems.add(at + " is skipped: " + item.error().orElseThrow().message());
                    } else {
                        items.put(ref.get(), item.result().get());
                    }
                });
        List<Pair> pairs = new ArrayList<>();
        for (int i = 0; i < settings.pairs().size(); i++) {
            DataResult<Pair> pair = parse(Pair.CODEC, settings.pairs().get(i));
            if (pair.result().isPresent()) {
                pairs.add(pair.result().get());
            } else {
                problems.add(
                        "dual.pairs["
                                + i
                                + "] is skipped: "
                                + pair.error().orElseThrow().message());
            }
        }
        return new Overrides(items, pairs);
    }

    private static <A> DataResult<A> parse(Codec<A> codec, Dynamic<?> value) {
        return codec.parse(value.convert(JsonOps.INSTANCE));
    }

    private static boolean matches(WeaponEntry.ItemRef ref, ItemStack stack) {
        return ref.tag()
                ? stack.is(TagKey.create(Registries.ITEM, ref.id()))
                : ref.id().equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** What is said about this item. Its ID wins over its tags. */
    public Item item(ItemStack stack) {
        Item found = Item.NOTHING;
        for (boolean tags : new boolean[] {true, false}) {
            for (Map.Entry<WeaponEntry.ItemRef, Item> entry : items.entrySet()) {
                if (entry.getKey().tag() == tags && matches(entry.getKey(), stack)) {
                    Item more = entry.getValue();
                    found =
                            new Item(
                                    more.moveset().or(found::moveset),
                                    more.twoHanded().or(found::twoHanded),
                                    more.dualWield().or(found::dualWield));
                }
            }
        }
        return found;
    }

    /** The pair named most exactly, the first of equals. */
    public Optional<Pair> pair(ItemStack main, ItemStack off) {
        Pair best = null;
        int exactness = -1;
        for (Pair pair : pairs) {
            if (matches(pair.main(), main) && matches(pair.off(), off)) {
                int exact = (pair.main().tag() ? 1 : 2) + (pair.off().tag() ? 1 : 2);
                if (exact > exactness) {
                    best = pair;
                    exactness = exact;
                }
            }
        }
        return Optional.ofNullable(best);
    }
}
