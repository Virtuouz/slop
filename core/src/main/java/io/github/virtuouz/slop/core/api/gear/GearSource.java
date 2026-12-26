package io.github.virtuouz.slop.core.api.gear;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.core.api.combat.Called;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/** Where an item that may get a roll comes from. See {@link GearDraw}. */
public enum GearSource implements StringRepresentable {
    /** Chests and vaults, and what a brush digs up. */
    CHEST,
    FISHING,
    TRADE,
    /** From a mob: its loot, or what it came with. Never what a player gave it. */
    MOB,
    /** The same from a mob that is well above the usual ones, but no boss. */
    STRONG_MOB,
    BOSS,
    CRAFTED;

    public static final Codec<GearSource> CODEC = StringRepresentable.fromEnum(GearSource::values);

    private static final TagKey<EntityType<?>> STRONG =
            TagKey.create(
                    Registries.ENTITY_TYPE,
                    ResourceLocation.fromNamespaceAndPath("slop_core", "strong_mobs"));
    private static final List<Predicate<LivingEntity>> STRONG_ONES = new CopyOnWriteArrayList<>();

    /**
     * For mods that make single mobs stronger. Whole types belong in the entity tag {@code
     * slop_core:strong_mobs}. What a boss {@linkplain Called called} never counts as strong.
     */
    public static void strongMobs(Predicate<LivingEntity> isStrong) {
        STRONG_ONES.add(isStrong);
    }

    /** What loot from this mob counts as. */
    public static GearSource of(LivingEntity mob) {
        if (Harm.isBoss(mob)) {
            return BOSS;
        }
        if (Called.is(mob)) {
            return MOB;
        }
        return mob.getType().is(STRONG) || STRONG_ONES.stream().anyMatch(is -> is.test(mob))
                ? STRONG_MOB
                : MOB;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
