package io.github.virtuouz.slop.testbed;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehaviors;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Gems that do nothing, to look at them on armor: {@code data/slop_testbed/slop_armor/gem}. */
public final class PlaceholderGems implements ModInitializer {
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("slop_testbed", "nothing");

    @Override
    public void onInitialize() {
        GemBehaviors.register(ID, MapCodec.unit(new Nothing()));
    }

    private record Nothing() implements GemBehavior {
        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public List<Component> describe() {
            return List.of();
        }
    }
}
