package io.github.virtuouz.slop.weapons.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * {@code slop_weapons:weapon} for loot tables: replaces the entry's item with a rolled weapon, or
 * with nothing if none can be made.
 */
public final class WeaponLootFunction extends LootItemConditionalFunction {
    private static final String ANY = "any";

    private static final Codec<TierRange> TIERS =
            Codec.INT
                    .listOf()
                    .comapFlatMap(
                            list ->
                                    list.size() == 2 && TierRange.isValid(list.get(0), list.get(1))
                                            ? DataResult.success(
                                                    new TierRange(list.get(0), list.get(1)))
                                            : DataResult.error(() ->
                                                    "tiers: must be [lowest, highest] from 1 to"
                                                            + " 5, but is "
                                                            + list),
                            range -> List.of(range.min(), range.max()));

    private static final Codec<Optional<ResourceLocation>> WEAPON_TYPE =
            Codec.STRING.comapFlatMap(
                    text -> {
                        if (text.equals(ANY)) {
                            return DataResult.success(Optional.empty());
                        }
                        ResourceLocation id = ResourceLocation.tryParse(text);
                        return id == null
                                ? DataResult.error(() -> "type: not a weapon type: " + text)
                                : DataResult.success(Optional.of(id));
                    },
                    type -> type.map(ResourceLocation::toString).orElse(ANY));

    private static final MapCodec<WeaponLootFunction> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    commonFields(i)
                            .and(
                                    i.group(
                                            TIERS.fieldOf("tiers").forGetter(f -> f.tiers),
                                            WEAPON_TYPE
                                                    .optionalFieldOf("type", Optional.empty())
                                                    .forGetter(f -> f.type),
                                            ResourceLocation.CODEC
                                                    .optionalFieldOf("named")
                                                    .forGetter(f -> f.named),
                                            Codec.STRING
                                                    .optionalFieldOf("size")
                                                    .forGetter(f -> f.size)))
                            .apply(i, WeaponLootFunction::new));

    private static final LootItemFunctionType<WeaponLootFunction> TYPE =
            new LootItemFunctionType<>(CODEC);

    private final TierRange tiers;
    private final Optional<ResourceLocation> type;

    private final Optional<ResourceLocation> named;
    private final Optional<String> size;

    private WeaponLootFunction(
            List<LootItemCondition> conditions,
            TierRange tiers,
            Optional<ResourceLocation> type,
            Optional<ResourceLocation> named,
            Optional<String> size) {
        super(conditions);
        this.tiers = tiers;
        this.type = type;
        this.named = named;
        this.size = size;
    }

    static void register() {
        Registry.register(
                BuiltInRegistries.LOOT_FUNCTION_TYPE,
                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "weapon"),
                TYPE);
    }

    @Override
    public LootItemFunctionType<WeaponLootFunction> getType() {
        return TYPE;
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        return WeaponRoller.roll(
                        new LootRequest(tiers.min(), tiers.max(), type, Optional.empty(), named),
                        context.getLevel().registryAccess(),
                        context.getRandom())
                .map(weapon ->
                        Enchanting.found(
                                weapon, context.getLevel().registryAccess(), context.getRandom()))
                .map(weapon -> {
                    size.ifPresent(name -> weapon.set(WeaponComponent.SIZE, name));
                    return weapon;
                })
                .orElse(ItemStack.EMPTY);
    }
}
