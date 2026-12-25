package io.github.virtuouz.slop.bosses.attack;

import io.github.virtuouz.slop.bosses.SlopBosses;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** The entity type of all {@link AttackEffect}s. */
public final class AttackEffects {
    private static EntityType<AttackEffect> type;

    private AttackEffects() {}

    public static void register() {
        type =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        SlopBosses.id("attack_effect"),
                        EntityType.Builder.<AttackEffect>of(AttackEffect::new, MobCategory.MISC)
                                .sized(0.5F, 0.5F)
                                .noSave()
                                .noSummon()
                                .fireImmune()
                                .clientTrackingRange(10)
                                .updateInterval(1)
                                .build("attack_effect"));
    }

    public static EntityType<AttackEffect> type() {
        return type;
    }
}
