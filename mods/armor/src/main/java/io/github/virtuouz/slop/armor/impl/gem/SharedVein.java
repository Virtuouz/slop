package io.github.virtuouz.slop.armor.impl.gem;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.mixin.HitProtection;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.api.gear.gem.GemContext;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;

/**
 * A part of what friends nearby lose goes to its owner instead, as long as they have more than half
 * of their health.
 *
 * @param range how near the friend has to be, in blocks
 * @param part the part it takes over
 * @param kept the part of its owner's health it never goes below
 */
public record SharedVein(double range, double part, double kept) implements GemBehavior {
    public static final ResourceLocation ID = SlopArmor.id("shared_vein");
    static final MapCodec<SharedVein> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("range", 1, 64)
                                            .fieldOf("range")
                                            .forGetter(SharedVein::range),
                                    DataCodecs.number("part", 0, 0.9)
                                            .fieldOf("part")
                                            .forGetter(SharedVein::part),
                                    DataCodecs.number("kept", 0, 1)
                                            .fieldOf("kept")
                                            .forGetter(SharedVein::kept))
                            .apply(i, SharedVein::new));

    @Override
    public ResourceLocation type() {
        return ID;
    }

    static final int COLOR = 0xA3142B;

    private static final ResourceKey<DamageType> DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, ID);

    /** Damage taken over from a friend. It is still the true attacker's. */
    static final class Shared extends DamageSource {
        private final Component friend;

        private Shared(ServerPlayer owner, ServerPlayer friend, DamageSource source) {
            super(
                    owner.damageSources().source(DAMAGE).typeHolder(),
                    source.getDirectEntity(),
                    source.getEntity());
            this.friend = friend.getDisplayName();
        }

        @Override
        public Component getLocalizedDeathMessage(LivingEntity dead) {
            String key = "death.attack.slop_armor.shared_vein";
            return getEntity() == null
                    ? Component.translatable(key, dead.getDisplayName(), friend)
                    : Component.translatable(
                            key + ".by",
                            dead.getDisplayName(),
                            friend,
                            getEntity().getDisplayName());
        }
    }

    @Override
    public List<Component> describe() {
        return List.of(
                GemSigns.line(ID, 1, GemSigns.percent(part), GemSigns.text(range)),
                GemSigns.line(ID, 2, GemSigns.percent(kept)));
    }

    private float spare(ServerPlayer owner) {
        return (float) (owner.getHealth() - owner.getMaxHealth() * kept);
    }

    @Override
    public float friendDamaged(
            GemContext gem, ServerPlayer friend, DamageSource source, float amount) {
        ServerPlayer owner = gem.owner();
        float share = (float) Math.min(amount * part, spare(owner));
        if (!(share > 0)
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                // Whoever strikes a friend doesn't bleed for it.
                || source.getEntity() == owner
                || owner.distanceToSqr(friend) > range * range
                || !hurt(owner, new Shared(owner, friend, source), share)) {
            return amount;
        }
        Effects.line(
                owner.serverLevel(),
                GemSigns.dust(COLOR, 0.9F),
                friend.position().add(0, 1.1, 0),
                owner.position().add(0, 1.1, 0),
                0.4);
        GemSigns.sound(owner, SoundEvents.HONEY_BLOCK_BREAK, 0.8F, 0.6F);
        GemSigns.message(owner, ID, "bled", GemSigns.text(share), friend.getDisplayName());
        GemSigns.message(friend, ID, "saved", GemSigns.text(share), owner.getDisplayName());
        return amount - share;
    }

    /** What they take for a friend is no shield against what hits them next. */
    private static boolean hurt(ServerPlayer owner, DamageSource source, float amount) {
        HitProtection access = (HitProtection) owner;
        int protection = owner.invulnerableTime;
        float last = access.slopArmor$lastHurt();
        try {
            return owner.hurt(source, amount);
        } finally {
            owner.invulnerableTime = protection;
            access.slopArmor$setLastHurt(last);
        }
    }

    /** Whatever else raises damage, what comes from a friend takes nothing that is to be kept. */
    @Override
    public float damaged(GemContext gem, DamageSource source, float amount) {
        return source instanceof Shared
                ? Math.min(amount, Math.max(0, spare(gem.owner())))
                : amount;
    }
}
