package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.wound.WoundLook;
import io.github.virtuouz.slop.bosses.wound.Wounds;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Fists rain out of the sky to the beat of a {@link Waltz}. A ring shows a whole bar before it is
 * struck, so each bar strikes what the one before it has shown. After the last one her {@link
 * Uppercuts} come.
 *
 * <p>It doesn't move her. It is meant for when she looks down through the broken sky, which is not
 * part of it: until then it only comes when it is ordered.
 */
final class BarrageAttack extends VolleyAttack<BarrageAttack.Numbers> {
    /**
     * @param wound how a Wound looks at size 1, and how long it warns
     * @param skins of the fists, by her form
     * @param bars how many bars of three beats
     * @param beatSeconds from one beat to the next
     * @param large size of the fist on one
     * @param small size of those on two and three
     * @param damage of one fist, before armor
     * @param staysSeconds how long each is stuck in the ground
     * @param playersAtOnce how many it falls on in one bar; more of them take turns
     * @param apart free ground between two rings, in blocks
     * @param lead how far ahead of a running player: 1 is where they are when it strikes
     * @param uppercuts what comes as its last fist strikes
     */
    record Numbers(
            ResourceLocation wound,
            Map<String, String> skins,
            int bars,
            double beatSeconds,
            double large,
            double small,
            double damage,
            double staysSeconds,
            int playersAtOnce,
            double apart,
            double lead,
            Uppercuts uppercuts) {
        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting(
                                                        "wound",
                                                        ResourceLocation.CODEC,
                                                        SlopBosses.id("sky_fist"))
                                                .forGetter(Numbers::wound),
                                        Settings.setting(
                                                        "skins",
                                                        Wounds.SKINS_BY_FORM,
                                                        Map.of(Wounds.USUAL, Wounds.PORCELAIN))
                                                .forGetter(Numbers::skins),
                                        Settings.setting("bars", Codec.intRange(1, 100), 9)
                                                .forGetter(Numbers::bars),
                                        number("beat_seconds", 0.2, 10, 0.6)
                                                .forGetter(Numbers::beatSeconds),
                                        number("large", 0.2, 4, 1.9).forGetter(Numbers::large),
                                        number("small", 0.2, 4, 1.5).forGetter(Numbers::small),
                                        number("damage", 0, 1000, 32).forGetter(Numbers::damage),
                                        number("stays_seconds", 0.1, 30, 0.5)
                                                .forGetter(Numbers::staysSeconds),
                                        Settings.setting(
                                                        "players_at_once", Codec.intRange(1, 20), 4)
                                                .forGetter(Numbers::playersAtOnce),
                                        number("apart", 1, 16, 1.5).forGetter(Numbers::apart),
                                        number("lead", 0, 3, 0.5).forGetter(Numbers::lead),
                                        Uppercuts.setting(Uppercuts.TWO)
                                                .forGetter(Numbers::uppercuts))
                                .apply(i, Numbers::new));

        private static MapCodec<Double> number(String name, double min, double max, double usual) {
            return Settings.setting(name, Codec.doubleRange(min, max), usual);
        }
    }

    // Beside what the ring needs itself.
    private static final double FARTHEST = 6;

    private WoundLook large;
    private WoundLook small;
    private int left;
    private int turn;
    // Until its last fist strikes.
    private boolean ending;
    // The large rings of this bar.
    private final List<Vec3> ones = new ArrayList<>();

    BarrageAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        WoundLook look = Wounds.look(settings.wound()).orElse(null);
        if (look == null || targets().isEmpty()) {
            return false;
        }
        large = look.sized(settings.large());
        small = look.sized(settings.small());
        left = settings.bars() * Waltz.BEATS;
        for (int i = 0; i < left; i++) {
            int beat = i % Waltz.BEATS;
            at(1 + ticks(i * settings.beatSeconds()), () -> beat(beat));
        }
        ending = true;
        at(
                1 + ticks((left - 1) * settings.beatSeconds()) + look.warnTicks(),
                () -> {
                    ending = false;
                    punchUp(settings.uppercuts(), settings.skins(), false);
                });
        return true;
    }

    private void beat(int beat) {
        left--;
        if (beat > 0) {
            double away = large.ring().radius() + small.ring().radius() + settings.apart();
            for (Vec3 one : ones) {
                fall(small, Waltz.beside(one, boss.position(), beat, away), beat);
            }
            return;
        }
        ones.clear();
        List<? extends LivingEntity> targets = targets();
        for (int i = 0; i < Math.min(targets.size(), settings.playersAtOnce()); i++) {
            LivingEntity target = targets.get(turn++ % targets.size());
            Vec3 ahead = ahead(target, large, settings.lead());
            Vec3 one = fall(large, target.position().add(ahead), beat);
            if (one != null) {
                ones.add(one);
            }
        }
    }

    /** One more ring near there, if there is room. */
    @Nullable
    private Vec3 fall(WoundLook look, Vec3 wish, int beat) {
        double radius = look.ring().radius();
        Vec3 at = room(wish, radius, settings.apart(), radius + settings.apart() + FARTHEST);
        if (at != null) {
            strike(
                    look,
                    at,
                    yawTo(at),
                    new Blow(
                            Wounds.skinOf(boss, settings.skins()),
                            beat == 2,
                            settings.damage(),
                            ticks(settings.staysSeconds()),
                            0));
            // The beat to hear: low on one, then higher.
            sound(at, SoundEvents.BELL_BLOCK, 4, 0.6F + 0.3F * beat);
        }
        return at;
    }

    @Override
    protected void act() {
        if (left <= 0 && !ending && !isPunching() && fists().isEmpty()) {
            finish();
        }
    }
}
