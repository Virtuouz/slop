package io.github.virtuouz.slop.magic.impl.spell;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** What a spell does once it is released. */
public interface SpellAction {
    /**
     * @param strength 1 for a clean cast. What it changes is up to the action
     * @param color the spell's
     */
    record Cast(ServerPlayer caster, double strength, int color) {}

    ResourceLocation type();

    /** On the server, aimed where the caster looks. */
    void cast(Cast cast);
}
