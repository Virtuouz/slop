package io.github.virtuouz.slop.downed.impl;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.downed.SlopDowned;
import io.github.virtuouz.slop.downed.api.Way;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;

/** Ways to get up from data packs: {@code data/<namespace>/slop_way_up/<name>.json}. */
public final class WayFiles extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    public static final ResourceLocation ID = SlopDowned.id("ways_up");

    /** What sets it off. */
    enum How implements StringRepresentable {
        /** Somebody else holds the use key on them, with the item in their hand. */
        HELP,
        /** They hold the use key themselves, with the item in their hand. */
        USE,
        /** They drop the item. */
        DROP;

        private static final Codec<How> CODEC = StringRepresentable.fromEnum(How::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    record Entry(How how, ItemPredicate item, double seconds, double healthPercent, boolean usesUp)
            implements Way {
        static final Codec<Entry> CODEC =
                RecordCodecBuilder.<Entry>create(i ->
                                i.group(
                                                How.CODEC.fieldOf("how").forGetter(Entry::how),
                                                ItemPredicate.CODEC
                                                        .fieldOf("item")
                                                        .forGetter(Entry::item),
                                                Codec.doubleRange(0, 60)
                                                        .optionalFieldOf("seconds", 0.0)
                                                        .forGetter(Entry::seconds),
                                                Codec.doubleRange(1, 100)
                                                        .fieldOf("health_percent")
                                                        .forGetter(Entry::healthPercent),
                                                Codec.BOOL
                                                        .optionalFieldOf("uses_up", true)
                                                        .forGetter(Entry::usesUp))
                                        .apply(i, Entry::new))
                        .validate(entry ->
                                entry.how == How.DROP && entry.seconds > 0
                                        ? DataResult.error(() -> "Dropping something takes no time")
                                        : DataResult.success(entry));

        boolean takes(ItemStack stack) {
            return !stack.isEmpty() && item.test(stack);
        }

        @Override
        public int ticks(Attempt attempt) {
            return (int) Math.round(seconds * 20);
        }

        @Override
        public float health(Attempt attempt) {
            return (float) healthPercent / 100;
        }

        @Override
        public boolean possible(Attempt attempt) {
            return takes(attempt.with()) && attempt.alone() == (how != How.HELP);
        }

        @Override
        public boolean pay(Attempt attempt) {
            if (usesUp) {
                attempt.with().consume(1, attempt.helper());
            }
            return true;
        }
    }

    private final HolderLookup.Provider registries;

    public WayFiles(HolderLookup.Provider registries) {
        super(new Gson(), "slop_way_up");
        this.registries = registries;
    }

    @Override
    public ResourceLocation getFabricId() {
        return ID;
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager manager,
            ProfilerFiller profiler) {
        Map<ResourceLocation, Entry> read = new HashMap<>();
        RegistryOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
        files.forEach((id, json) -> {
            DataResult<Entry> entry = Entry.CODEC.parse(ops, json);
            // Not what could be read of one with a mistake: it might heal at once.
            entry.result().ifPresent(way -> read.put(id, way));
            entry.error()
                    .ifPresent(error ->
                            SlopDowned.LOGGER.error(
                                    "The way up {} can't be loaded: {}", id, error.message()));
        });
        Ways.load(read);
    }
}
