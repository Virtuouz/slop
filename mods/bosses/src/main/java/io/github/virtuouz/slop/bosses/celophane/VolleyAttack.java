package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.wound.WoundAttack;
import io.github.virtuouz.slop.bosses.wound.WoundLook;
import io.github.virtuouz.slop.bosses.wound.Wounds;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * A volley of her fists, which can end with uppercuts: as its last fist strikes, Wounds open in the
 * ground, and one after the other her fists punch up out of them. They have given all they had, so
 * they stand there limp and open for a long while. That is the players' reward: what hits them hits
 * her.
 */
abstract class VolleyAttack<S> extends WoundAttack<S> {
    /**
     * @param fists how many, one after the other; 0 for none
     * @param wound how a Wound in the ground looks, and how long it warns
     * @param damage of one, before armor
     * @param throwsUp how high it throws whom it hits, in blocks
     * @param gapSeconds from one ring to the next
     * @param staysSeconds how long each is stuck
     * @param wornAfter hits, after which one is as badly hurt as it can be; 0 for never
     * @param hurries how many times as fast as usual it then goes home
     * @param apart free ground between two rings, in blocks
     * @param lead how far ahead of a running player: 1 is where they are when it strikes
     */
    record Uppercuts(
            int fists,
            ResourceLocation wound,
            double damage,
            double throwsUp,
            double gapSeconds,
            double staysSeconds,
            int wornAfter,
            double hurries,
            double apart,
            double lead) {
        static final Uppercuts NONE =
                new Uppercuts(0, SlopBosses.id("uppercut"), 48, 7, 0.7, 7, 12, 2.5, 1.5, 0.5);

        /** Two, as {@link #NONE} has them. */
        static final Uppercuts TWO =
                new Uppercuts(
                        2,
                        NONE.wound,
                        NONE.damage,
                        NONE.throwsUp,
                        NONE.gapSeconds,
                        NONE.staysSeconds,
                        NONE.wornAfter,
                        NONE.hurries,
                        NONE.apart,
                        NONE.lead);

        static MapCodec<Uppercuts> setting(Uppercuts usual) {
            return Settings.setting("uppercuts", codec(usual), usual);
        }

        private static Codec<Uppercuts> codec(Uppercuts usual) {
            return RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("fists", Codec.intRange(0, 8), usual.fists)
                                            .forGetter(Uppercuts::fists),
                                    Settings.setting("wound", ResourceLocation.CODEC, usual.wound)
                                            .forGetter(Uppercuts::wound),
                                    number("damage", 0, 1000, usual.damage)
                                            .forGetter(Uppercuts::damage),
                                    number("throws_up", 0, 64, usual.throwsUp)
                                            .forGetter(Uppercuts::throwsUp),
                                    number("gap_seconds", 0.1, 10, usual.gapSeconds)
                                            .forGetter(Uppercuts::gapSeconds),
                                    number("stays_seconds", 0.1, 60, usual.staysSeconds)
                                            .forGetter(Uppercuts::staysSeconds),
                                    Settings.setting(
                                                    "worn_after",
                                                    Codec.intRange(0, 100),
                                                    usual.wornAfter)
                                            .forGetter(Uppercuts::wornAfter),
                                    number("hurries", 1, 10, usual.hurries)
                                            .forGetter(Uppercuts::hurries),
                                    number("apart", 1, 16, usual.apart).forGetter(Uppercuts::apart),
                                    number("lead", 0, 3, usual.lead).forGetter(Uppercuts::lead))
                            .apply(i, Uppercuts::new));
        }

        private static MapCodec<Double> number(String name, double min, double max, double usual) {
            return Settings.setting(name, Codec.doubleRange(min, max), usual);
        }
    }

    // Beside what the ring and the one before it need themselves: with less, the second often finds
    // no room.
    private static final double FARTHEST = 6;

    // Those whose ring has not shown yet.
    private int toCome;
    private int turn;

    protected VolleyAttack(Start<S> start) {
        super(start);
    }

    /** An operator who isn't in the fight can look at it too. */
    protected final List<? extends LivingEntity> targets() {
        return CelophaneFight.targets(boss, isOrdered() ? everyone() : List.of());
    }

    /** From a target to where a ring for it is wished for. */
    protected final Vec3 ahead(LivingEntity target, WoundLook look, double lead) {
        return ((CelophaneFight) boss.behavior())
                .lightning()
                .heading(target.getUUID())
                .scale(look.warnTicks() * lead);
    }

    /** Whether uppercuts are still to come. */
    protected final boolean isPunching() {
        return toCome > 0;
    }

    /** Those that have not shown yet never will. */
    protected final void noMorePunches() {
        toCome = 0;
    }

    /**
     * The first ring shows now.
     *
     * @param left whether that is her left fist. After it she takes turns
     * @return how many come
     */
    protected final int punchUp(Uppercuts numbers, Map<String, String> skins, boolean left) {
        WoundLook look = Wounds.look(numbers.wound).orElse(null);
        if (look == null || targets().isEmpty()) {
            return 0;
        }
        toCome = numbers.fists;
        for (int i = 0; i < numbers.fists; i++) {
            boolean other = i % 2 == 1;
            at(
                    tick + i * ticks(numbers.gapSeconds),
                    () -> punch(numbers, look, Wounds.skinOf(boss, skins), left != other));
        }
        return numbers.fists;
    }

    private void punch(Uppercuts numbers, WoundLook look, String skin, boolean left) {
        List<? extends LivingEntity> targets = targets();
        if (toCome == 0 || targets.isEmpty()) {
            toCome = 0;
            return;
        }
        toCome--;
        LivingEntity target = targets.get(turn++ % targets.size());
        double radius = look.ring().radius();
        Vec3 at =
                room(
                        target.position().add(ahead(target, look, numbers.lead)),
                        radius,
                        numbers.apart,
                        2 * (radius + numbers.apart) + FARTHEST);
        if (at != null) {
            strike(
                    look,
                    at,
                    yawTo(at),
                    new Blow(
                            skin,
                            left,
                            numbers.damage,
                            ticks(numbers.staysSeconds),
                            0,
                            numbers.throwsUp,
                            numbers.wornAfter,
                            numbers.hurries));
        }
    }
}
