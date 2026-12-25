package io.github.virtuouz.slop.core.api.gear;

import com.google.common.collect.MapMaker;
import com.mojang.serialization.Codec;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/**
 * The roll of an item that exists without the mod. It lives in vanilla's custom data and nothing
 * else of the item changes, so the item is still there, as it was, without the mod.
 */
public final class StoredRoll<T> {
    private final String key;
    private final Codec<T> codec;

    // What is worn is asked for every tick. Custom data never changes, it is only replaced; so each
    // is read once, and forgotten with its item. The keys are compared by identity.
    private final Map<CustomData, Optional<T>> read = new MapMaker().weakKeys().makeMap();

    /**
     * @param key its name in the custom data, such as {@code slop_weapons:roll}
     */
    public StoredRoll(String key, Codec<T> codec) {
        this.key = key;
        this.codec = codec;
    }

    /** Whether the item was rolled, even if what is stored can't be read. */
    public boolean present(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains(key);
    }

    public Optional<T> read(ItemStack stack) {
        return present(stack)
                ? read.computeIfAbsent(stack.get(DataComponents.CUSTOM_DATA), this::parse)
                : Optional.empty();
    }

    private Optional<T> parse(CustomData data) {
        return codec.parse(NbtOps.INSTANCE, data.copyTag().get(key)).result();
    }

    public void write(ItemStack stack, T roll) {
        Tag tag = codec.encodeStart(NbtOps.INSTANCE, roll).getOrThrow();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> data.put(key, tag));
    }
}
