package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.bosses.attack.Attack;
import io.github.virtuouz.slop.bosses.entity.Bula;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import io.github.virtuouz.slop.core.api.config.Settings;

/** One of Bula's attacks: a page of his book. */
abstract class BulaAttack<S> extends Attack<S> {
    BulaAttack(Start<S> start) {
        super(start);
    }

    /** Wakes an instrument, which falls asleep when the attack is over, whichever way it ends. */
    final void wake(Instrument instrument) {
        Bula.wake(boss, instrument);
        own(() -> Bula.sleep(boss, instrument));
    }

    static MapCodec<Double> number(String name, double min, double max, double usual) {
        return Settings.setting(name, Codec.doubleRange(min, max), usual);
    }

    static MapCodec<Integer> count(String name, int min, int max, int usual) {
        return Settings.setting(name, Codec.intRange(min, max), usual);
    }
}
