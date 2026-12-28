package io.github.virtuouz.slop.graves.impl;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.score.GearWorth;
import io.github.virtuouz.slop.graves.SlopGraves;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;

/**
 * What a grave is worth, by a list of judges from data packs: {@code
 * data/<namespace>/slop_graves/judge}. Each looks at everything in the grave and says how far it
 * comes toward its own mark, 1 being there. The one that says the most counts.
 *
 * <p>{@code slop_graves:gear} judges the best set of weapon and armor against crafted diamond.
 * {@code slop_graves:items} adds up values that a file gives to items and tags, such as ores, and
 * has a mark of its own.
 */
public final class Judges extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    private interface Judge {
        double worth(List<ItemStack> items, HolderLookup.Provider registries);

        MapCodec<? extends Judge> codec();
    }

    private record OfGear() implements Judge {
        static final MapCodec<OfGear> CODEC = MapCodec.unit(new OfGear());

        @Override
        public double worth(List<ItemStack> items, HolderLookup.Provider registries) {
            return GearWorth.set(items, registries) / GearWorth.diamondSet(registries);
        }

        @Override
        public MapCodec<OfGear> codec() {
            return CODEC;
        }
    }

    /**
     * @param mark the sum of values that is as good as diamond gear
     * @param values of one item each, by item or tag. An item counts its best
     */
    private record OfItems(double mark, Map<ExtraCodecs.TagOrElementLocation, Double> values)
            implements Judge {
        static final MapCodec<OfItems> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        Codec.doubleRange(0.001, 1e9)
                                                .fieldOf("mark")
                                                .forGetter(OfItems::mark),
                                        Codec.unboundedMap(
                                                        ExtraCodecs.TAG_OR_ELEMENT_ID,
                                                        Codec.doubleRange(0, 1e9))
                                                .fieldOf("values")
                                                .forGetter(OfItems::values))
                                .apply(i, OfItems::new));

        @Override
        public double worth(List<ItemStack> items, HolderLookup.Provider registries) {
            double sum = 0;
            for (ItemStack stack : items) {
                double best = 0;
                for (var value : values.entrySet()) {
                    if (is(stack, value.getKey())) {
                        best = Math.max(best, value.getValue());
                    }
                }
                sum += best * stack.getCount();
            }
            return sum / mark;
        }

        private static boolean is(ItemStack stack, ExtraCodecs.TagOrElementLocation of) {
            return of.tag()
                    ? stack.is(TagKey.create(Registries.ITEM, of.id()))
                    : BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(of.id());
        }

        @Override
        public MapCodec<OfItems> codec() {
            return CODEC;
        }
    }

    private static final Map<ResourceLocation, MapCodec<? extends Judge>> TYPES =
            Map.of(SlopGraves.id("gear"), OfGear.CODEC, SlopGraves.id("items"), OfItems.CODEC);

    private static final Codec<Judge> CODEC =
            ResourceLocation.CODEC.dispatch(
                    "type",
                    judge ->
                            TYPES.entrySet().stream()
                                    .filter(type -> type.getValue() == judge.codec())
                                    .findFirst()
                                    .orElseThrow()
                                    .getKey(),
                    type -> TYPES.get(type));

    private static volatile List<Map.Entry<ResourceLocation, Judge>> loaded = List.of();

    private Judges() {
        super(new Gson(), "slop_graves/judge");
    }

    public static void register() {
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new Judges());
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopGraves.id("judges");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager manager,
            ProfilerFiller profiler) {
        List<Map.Entry<ResourceLocation, Judge>> judges = new ArrayList<>();
        files.forEach((id, json) ->
                CODEC.parse(JsonOps.INSTANCE, json)
                        .resultOrPartial(error ->
                                SlopGraves.LOGGER.error(
                                        "The judge {} can't be loaded and is left out: {}",
                                        id,
                                        error))
                        .ifPresent(judge -> judges.add(Map.entry(id, judge))));
        loaded = List.copyOf(judges);
    }

    /** How far these come toward being saved: 1 is as good as crafted diamond. */
    static double worth(List<ItemStack> kept, HolderLookup.Provider registries) {
        List<ItemStack> all = new ArrayList<>();
        kept.forEach(stack -> CompassItem.everything(stack, all::add));
        double best = 0;
        for (var judge : loaded) {
            try {
                best = Math.max(best, judge.getValue().worth(all, registries));
            } catch (RuntimeException e) {
                SlopGraves.LOGGER.error("The judge {} failed", judge.getKey(), e);
            }
        }
        return best;
    }
}
