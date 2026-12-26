package io.github.virtuouz.slop.titles.impl;

import net.minecraft.resources.ResourceLocation;

/** The kinds of triggers that come with the mod. */
public final class Kinds {
    /** Noticed by the player's own game, on any server. */
    public static final ResourceLocation BIOME = id("biome");

    public static final ResourceLocation DIMENSION = id("dimension");
    public static final ResourceLocation BOSS_BAR = id("boss_bar");
    public static final ResourceLocation MOB = id("mob");

    /** Noticed by the server: a structure's piece with the player in it. */
    public static final ResourceLocation PLACE = id("place");

    /** A card that someone asked for. */
    public static final ResourceLocation SHOWN = id("shown");

    private Kinds() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_titles", path);
    }
}
