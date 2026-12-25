package io.github.virtuouz.slop.bosses.morwenna;

import io.github.virtuouz.slop.bosses.SlopBosses;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** What the nuns' spells put into the world. */
public final class Spells {
    private static EntityType<EmberBall> ember;
    private static EntityType<VeilThread> thread;

    private Spells() {}

    public static void register() {
        ember =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        SlopBosses.id("ember_ball"),
                        EntityType.Builder.<EmberBall>of(EmberBall::new, MobCategory.MISC)
                                .sized(0.5F, 0.5F)
                                .noSave()
                                .noSummon()
                                .fireImmune()
                                .clientTrackingRange(6)
                                .updateInterval(10)
                                .build("ember_ball"));
        thread =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        SlopBosses.id("veil_thread"),
                        EntityType.Builder.<VeilThread>of(VeilThread::new, MobCategory.MISC)
                                .sized(0.25F, 0.25F)
                                .noSave()
                                .noSummon()
                                .fireImmune()
                                .clientTrackingRange(8)
                                .updateInterval(2)
                                .build("veil_thread"));
    }

    public static EntityType<EmberBall> ember() {
        return ember;
    }

    public static EntityType<VeilThread> thread() {
        return thread;
    }
}
