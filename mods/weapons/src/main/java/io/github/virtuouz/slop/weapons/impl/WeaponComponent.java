package io.github.virtuouz.slop.weapons.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import java.util.Optional;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;

/**
 * The {@code slop_weapons:weapon} component. Minecraft deletes an item whose component can't be
 * read, so reading never fails: what is wrong is kept as it was, to be saved again, with the
 * reason.
 */
public record WeaponComponent(Optional<WeaponData> data, Optional<Tag> broken, String error) {
    public static final Codec<WeaponComponent> CODEC =
            Codec.PASSTHROUGH.flatXmap(
                    dynamic -> DataResult.success(read(dynamic)), WeaponComponent::write);

    public static final DataComponentType<WeaponComponent> TYPE =
            DataComponentType.<WeaponComponent>builder()
                    .persistent(CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(CODEC))
                    .build();

    /** Marks the anvil's stand-in for a re-roll that hasn't happened yet. */
    public static final DataComponentType<Unit> PREVIEW =
            DataComponentType.<Unit>builder()
                    .persistent(Unit.CODEC)
                    .networkSynchronized(StreamCodec.unit(Unit.INSTANCE))
                    .build();

    /**
     * The name of the size a weapon is held at, over its type's. A value that is no text is kept as
     * text, so that the item stays.
     */
    public static final DataComponentType<String> SIZE =
            DataComponentType.<String>builder()
                    .persistent(
                            Codec.PASSTHROUGH.xmap(
                                    value ->
                                            value.asString()
                                                    .result()
                                                    .orElseGet(
                                                            () -> String.valueOf(value.getValue())),
                                    name ->
                                            new Dynamic<>(
                                                    NbtOps.INSTANCE, StringTag.valueOf(name))))
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8)
                    .build();

    public static WeaponComponent of(WeaponData data) {
        return new WeaponComponent(Optional.of(data), Optional.empty(), "");
    }

    static void register() {
        Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "weapon"),
                TYPE);
        Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "reroll_preview"),
                PREVIEW);
        Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "size"),
                SIZE);
        Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "undrawn"),
                Joined.UNDRAWN);
        Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, "after_roll"),
                BowWeapon.AFTER_ROLL);
    }

    private static WeaponComponent read(Dynamic<?> dynamic) {
        DataResult<WeaponData> result = WeaponData.CODEC.parse(dynamic);
        return result.error()
                .map(e ->
                        new WeaponComponent(
                                Optional.empty(),
                                Optional.of(dynamic.convert(NbtOps.INSTANCE).getValue()),
                                e.message()))
                .orElseGet(() -> of(result.result().orElseThrow()));
    }

    private static DataResult<Dynamic<?>> write(WeaponComponent component) {
        if (component.data.isPresent()) {
            return WeaponData.CODEC
                    .encodeStart(NbtOps.INSTANCE, component.data.get())
                    .map(tag -> new Dynamic<>(NbtOps.INSTANCE, tag));
        }
        return DataResult.success(
                new Dynamic<>(NbtOps.INSTANCE, component.broken.orElseThrow().copy()));
    }
}
