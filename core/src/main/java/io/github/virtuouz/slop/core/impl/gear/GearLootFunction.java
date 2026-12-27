package io.github.virtuouz.slop.core.impl.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.GearLoot;
import io.github.virtuouz.slop.core.api.gear.GearSource;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/** The loot function behind {@link GearLoot#register}. */
public final class GearLootFunction extends LootItemConditionalFunction {
    private static final String ANY = "any";

    private static final Codec<Optional<ResourceLocation>> ITEM_TYPE =
            Codec.STRING.comapFlatMap(
                    text -> {
                        if (text.equals(ANY)) {
                            return DataResult.success(Optional.empty());
                        }
                        ResourceLocation id = ResourceLocation.tryParse(text);
                        return id == null
                                ? DataResult.error(() -> "type: not an item type: " + text)
                                : DataResult.success(Optional.of(id));
                    },
                    type -> type.map(ResourceLocation::toString).orElse(ANY));

    private final Optional<ScoreRange> score;
    private final Optional<ResourceLocation> type;
    private final Optional<ResourceLocation> named;
    private final Optional<String> size;
    private final Optional<GearSource> source;
    private final Registration registration;

    private GearLootFunction(
            Registration registration,
            List<LootItemCondition> conditions,
            Optional<ScoreRange> score,
            Optional<ResourceLocation> type,
            Optional<ResourceLocation> named,
            Optional<String> size,
            Optional<GearSource> source) {
        super(conditions);
        this.registration = registration;
        this.score = score;
        this.type = type;
        this.named = named;
        this.size = size;
        this.source = source;
    }

    /** Each mod's function is a type of its own, so that it is written under its own ID. */
    private static final class Registration {
        private final GearLoot.Roller roller;
        private final Optional<DataComponentType<String>> size;
        private LootItemFunctionType<GearLootFunction> type;

        private Registration(GearLoot.Roller roller, Optional<DataComponentType<String>> size) {
            this.roller = roller;
            this.size = size;
        }
    }

    public static void register(
            ResourceLocation id,
            GearLoot.Roller roller,
            Optional<DataComponentType<String>> component) {
        Registration registration = new Registration(roller, component);
        MapCodec<GearLootFunction> codec =
                RecordCodecBuilder.mapCodec(i ->
                        commonFields(i)
                                .and(
                                        i.group(
                                                ScoreRange.FIELD.forGetter(f -> f.score),
                                                ITEM_TYPE
                                                        .optionalFieldOf("type", Optional.empty())
                                                        .forGetter(f -> f.type),
                                                ResourceLocation.CODEC
                                                        .optionalFieldOf("named")
                                                        .forGetter(f -> f.named),
                                                Codec.STRING
                                                        .optionalFieldOf("size")
                                                        .forGetter(f -> f.size),
                                                GearSource.CODEC
                                                        .optionalFieldOf("source")
                                                        .forGetter(f -> f.source)))
                                .apply(
                                        i,
                                        (conditions, score, type, named, size, source) ->
                                                new GearLootFunction(
                                                        registration,
                                                        conditions,
                                                        score,
                                                        type,
                                                        named,
                                                        size,
                                                        source)));
        registration.type = new LootItemFunctionType<>(codec);
        Registry.register(BuiltInRegistries.LOOT_FUNCTION_TYPE, id, registration.type);
    }

    @Override
    public LootItemFunctionType<GearLootFunction> getType() {
        return registration.type;
    }

    /** A killed mob, or else a chest or the like. Whoever opens a chest is no such mob. */
    private static GearSource source(LootContext context) {
        return context.hasParam(LootContextParams.DAMAGE_SOURCE)
                        && context.getParamOrNull(LootContextParams.THIS_ENTITY)
                                instanceof LivingEntity mob
                ? GearSource.of(mob)
                : GearSource.CHEST;
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        GearSource from = source.orElseGet(() -> source(context));
        return registration
                .roller
                .roll(
                        new LootRequest(
                                // A named item is as good as its file says.
                                named.isPresent() ? score : GearDraws.asked(context, from, score),
                                type,
                                Optional.empty(),
                                named,
                                Optional.of(from)),
                        context.getLevel(),
                        context.getRandom())
                .map(gear -> {
                    registration.size.ifPresent(
                            component -> size.ifPresent(name -> gear.set(component, name)));
                    return gear;
                })
                .orElse(ItemStack.EMPTY);
    }
}
