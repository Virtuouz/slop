package io.github.virtuouz.slop.poi.impl;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.SlopPoi;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctions;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * The loot function {@code slop_poi:fitting}: gear from another mod's own loot function, of one of
 * the types named, or the plain item of that name while it has no type yet. What isn't there is
 * skipped without a word, and with nothing left there is no item, so a table can name what a mod
 * may have one day, and works without the mod.
 */
public final class FittingLoot extends LootItemConditionalFunction {
    private static final MapCodec<FittingLoot> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    commonFields(i)
                            .and(
                                    i.group(
                                            ResourceLocation.CODEC
                                                    .fieldOf("from")
                                                    .forGetter(f -> f.from),
                                            ResourceLocation.CODEC
                                                    .fieldOf("registry")
                                                    .forGetter(f -> f.registry),
                                            ResourceLocation.CODEC
                                                    .listOf(1, 64)
                                                    .fieldOf("types")
                                                    .forGetter(f -> f.types),
                                            Codec.INT
                                                    .listOf(2, 2)
                                                    .optionalFieldOf("score")
                                                    .forGetter(f -> f.score)))
                            .apply(i, FittingLoot::new));

    private static final LootItemFunctionType<FittingLoot> TYPE = new LootItemFunctionType<>(CODEC);

    private final ResourceLocation from;
    private final ResourceLocation registry;
    private final List<ResourceLocation> types;
    private final Optional<List<Integer>> score;
    private final Map<ResourceLocation, Optional<LootItemFunction>> made =
            new ConcurrentHashMap<>();

    private FittingLoot(
            List<LootItemCondition> conditions,
            ResourceLocation from,
            ResourceLocation registry,
            List<ResourceLocation> types,
            Optional<List<Integer>> score) {
        super(conditions);
        this.from = from;
        this.registry = registry;
        this.types = List.copyOf(types);
        this.score = score;
    }

    public static void register() {
        Registry.register(
                BuiltInRegistries.LOOT_FUNCTION_TYPE,
                ResourceLocation.fromNamespaceAndPath(SlopPoi.MOD_ID, "fitting"),
                TYPE);
    }

    @Override
    public LootItemFunctionType<FittingLoot> getType() {
        return TYPE;
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        if (!BuiltInRegistries.LOOT_FUNCTION_TYPE.containsKey(from)) {
            return ItemStack.EMPTY;
        }
        Optional<? extends Registry<?>> known =
                context.getLevel()
                        .registryAccess()
                        .registry(ResourceKey.createRegistryKey(registry));
        List<ResourceLocation> there =
                types.stream()
                        .filter(type ->
                                known.filter(of -> of.containsKey(type)).isPresent()
                                        || BuiltInRegistries.ITEM.containsKey(type))
                        .toList();
        if (there.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ResourceLocation type = there.get(context.getRandom().nextInt(there.size()));
        if (known.filter(of -> of.containsKey(type)).isEmpty()) {
            return new ItemStack(BuiltInRegistries.ITEM.get(type));
        }
        return made.computeIfAbsent(type, of -> function(of, context))
                .map(function -> function.apply(stack, context))
                .orElse(ItemStack.EMPTY);
    }

    /** The other mod's function, as its own file would have it. */
    private Optional<LootItemFunction> function(ResourceLocation type, LootContext context) {
        JsonObject json = new JsonObject();
        json.addProperty("function", from.toString());
        json.addProperty("type", type.toString());
        score.ifPresent(range -> {
            JsonArray both = new JsonArray();
            range.forEach(both::add);
            json.add("score", both);
        });
        RegistryOps<JsonElement> ops =
                context.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        return LootItemFunctions.ROOT_CODEC
                .parse(ops, json)
                .resultOrPartial(
                        why -> SlopPoi.LOGGER.warn("Can't ask {} for a {}: {}", from, type, why));
    }
}
