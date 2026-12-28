package io.github.virtuouz.slop.bosses.attack;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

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

    /**
     * Shows something to the players for so many ticks. An attack uses {@link Attack#show}, which
     * also takes it away again.
     *
     * @param boss whose it is, or null for nobody's
     */
    public static AttackEffect show(
            ServerLevel level,
            @Nullable Boss boss,
            ResourceLocation kind,
            Vec3 at,
            int ticks,
            CompoundTag shape) {
        AttackEffect effect = type.create(level);
        effect.set(boss, kind, shape, ticks);
        effect.moveTo(at.x, at.y, at.z, 0, 0);
        level.addFreshEntity(effect);
        return effect;
    }
}
