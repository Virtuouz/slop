package io.github.virtuouz.slop.bosses.bula;

import io.github.virtuouz.slop.bosses.SlopBosses;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** The entity type of what his attacks look like. */
public final class BulaSpells {
    private static EntityType<Spell> type;

    private BulaSpells() {}

    public static void register() {
        type =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        SlopBosses.id("bula_spell"),
                        EntityType.Builder.<Spell>of(Spell::new, MobCategory.MISC)
                                .sized(0.5F, 0.5F)
                                .noSave()
                                .noSummon()
                                .fireImmune()
                                .clientTrackingRange(10)
                                .updateInterval(1)
                                .build("bula_spell"));
    }

    public static EntityType<Spell> type() {
        return type;
    }
}
