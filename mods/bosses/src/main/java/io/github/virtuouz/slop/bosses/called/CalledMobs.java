package io.github.virtuouz.slop.bosses.called;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackKind;
import io.github.virtuouz.slop.bosses.attack.AttackKinds;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * Their two entity types, whatever the creatures' files say. Both are in the core's tag {@code
 * slop_core:called}, by which other mods know them.
 */
public final class CalledMobs {
    static final ResourceLocation PORTAL = SlopBosses.id("called_portal");

    private static EntityType<CalledCreature> creature;
    private static EntityType<CalledPortal> portal;

    private CalledMobs() {}

    public static void register() {
        creature =
                type(
                        "called_creature",
                        EntityType.Builder.of(CalledCreature::new, MobCategory.MONSTER));
        portal =
                type(
                        "called_portal",
                        EntityType.Builder.of(CalledPortal::new, MobCategory.MONSTER));
        registerAttack();
        CreatureTypes.register();
    }

    /** The attack of any boss that calls creatures. */
    public static void registerAttack() {
        AttackKinds.register(
                new AttackKind<>(SlopBosses.id("call"), CallSettings.CODEC, CallAttack::new)
                        .when((boss, settings) -> boss.followers().called().isReady(settings))
                        .checked(CallSettings::problem)
                        .hurtsWith(Acts.Hit.DAMAGE, Acts.Burst.DAMAGE, Acts.Latch.DAMAGE));
    }

    private static <T extends CalledMob> EntityType<T> type(
            String name, EntityType.Builder<T> builder) {
        EntityType<T> type =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        SlopBosses.id(name),
                        // The real size is its file's.
                        builder.sized(0.8F, 0.8F)
                                .noSave()
                                .noSummon()
                                .clientTrackingRange(8)
                                .updateInterval(2)
                                .build(name));
        FabricDefaultAttributeRegistry.register(type, CalledMob.attributes());
        return type;
    }

    public static EntityType<CalledCreature> creature() {
        return creature;
    }

    public static EntityType<CalledPortal> portal() {
        return portal;
    }
}
