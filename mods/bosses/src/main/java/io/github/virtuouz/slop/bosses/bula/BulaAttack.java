package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.Attack;
import io.github.virtuouz.slop.bosses.entity.Bula;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import io.github.virtuouz.slop.core.api.config.Settings;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** One of Bula's attacks: a page of his book. */
abstract class BulaAttack<S> extends Attack<S> {
    private static final ResourceLocation HELD = SlopBosses.id("held_by_bula");

    BulaAttack(Start<S> start) {
        super(start);
    }

    /** Wakes an instrument, which falls asleep when the attack is over, whichever way it ends. */
    final void wake(Instrument instrument) {
        Bula.wake(boss, instrument);
        own(() -> Bula.sleep(boss, instrument));
    }

    /** What he threw or grew is still a part of him: a blow against it goes through to him. */
    final void wound(DamageSource source, float amount) {
        if (boss.isAlive() && !boss.isDying()) {
            boss.hurt(source, amount);
        }
    }

    static MapCodec<Double> number(String name, double min, double max, double usual) {
        return Settings.setting(name, Codec.doubleRange(min, max), usual);
    }

    static MapCodec<Integer> count(String name, int min, int max, int usual) {
        return Settings.setting(name, Codec.intRange(min, max), usual);
    }

    /** They can't walk or jump for so long, but strike. The attack has to last until then. */
    final void hold(LivingEntity one, int time) {
        if (time <= 0) {
            return;
        }
        root(one, Attributes.MOVEMENT_SPEED);
        root(one, Attributes.JUMP_STRENGTH);
        Runnable free =
                () -> {
                    unroot(one, Attributes.MOVEMENT_SPEED);
                    unroot(one, Attributes.JUMP_STRENGTH);
                };
        own(free);
        at(tick + time, free);
    }

    private static void root(LivingEntity one, Holder<Attribute> attribute) {
        AttributeInstance value = one.getAttribute(attribute);
        if (value != null) {
            value.addOrUpdateTransientModifier(
                    new AttributeModifier(
                            HELD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void unroot(LivingEntity one, Holder<Attribute> attribute) {
        AttributeInstance value = one.getAttribute(attribute);
        if (value != null) {
            value.removeModifier(HELD);
        }
    }
}
