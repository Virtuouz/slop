package io.github.virtuouz.slop.titles.test;

import io.github.virtuouz.slop.titles.api.Titles;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;

/** Registers a kind of trigger as another mod would. */
public final class TestKind implements ModInitializer {
    static final ResourceLocation EVENT = id("event");

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_titles_test", path);
    }

    @Override
    public void onInitialize() {
        Titles.registerKind(EVENT);
    }
}
