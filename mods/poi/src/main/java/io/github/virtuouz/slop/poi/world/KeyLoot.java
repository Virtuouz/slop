package io.github.virtuouz.slop.poi.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.poi.SlopPoi;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * The loot function {@code slop_poi:key}: turns any item into the key of the {@code place} it
 * names, such as for the reward of a trial spawner.
 */
final class KeyLoot extends LootItemConditionalFunction {
    private static final MapCodec<KeyLoot> CODEC =
            RecordCodecBuilder.mapCodec(instance ->
                    commonFields(instance)
                            .and(
                                    ResourceLocation.CODEC
                                            .fieldOf("place")
                                            .forGetter(function -> function.place))
                            .apply(instance, KeyLoot::new));

    private static final LootItemFunctionType<KeyLoot> TYPE = new LootItemFunctionType<>(CODEC);

    private final ResourceLocation place;

    private KeyLoot(List<LootItemCondition> conditions, ResourceLocation place) {
        super(conditions);
        this.place = place;
    }

    static void register() {
        Registry.register(
                BuiltInRegistries.LOOT_FUNCTION_TYPE,
                ResourceLocation.fromNamespaceAndPath(SlopPoi.MOD_ID, "key"),
                TYPE);
    }

    @Override
    public LootItemFunctionType<KeyLoot> getType() {
        return TYPE;
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        return KeyItem.of(place.toString())
                .map(key -> key.copyWithCount(stack.getCount()))
                .orElse(ItemStack.EMPTY);
    }
}
