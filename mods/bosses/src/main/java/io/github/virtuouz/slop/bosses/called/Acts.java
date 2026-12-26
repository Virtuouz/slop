package io.github.virtuouz.slop.bosses.called;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.core.impl.gear.TypeRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/** What a creature's file can name under {@code does}. */
public final class Acts {
    private static final TypeRegistry<Act> TYPES = new TypeRegistry<>("act", Act::type);
    static final Codec<Act> CODEC = TYPES.codec();

    private Acts() {}

    static {
        register(Hit.ID, Hit.CODEC);
        register(Burst.ID, Burst.CODEC);
        register(Latch.ID, Latch.CODEC);
    }

    /** While the mod starts. */
    public static void register(ResourceLocation id, MapCodec<? extends Act> codec) {
        TYPES.register(id, codec);
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    /**
     * One blow after another, each shown before it falls.
     *
     * @param reach from its box to theirs
     * @param everySeconds from one blow to the next
     */
    record Hit(double damage, double reach, double warnSeconds, double everySeconds)
            implements Act {
        static final ResourceLocation ID = SlopBosses.id("hit");
        static final ResourceLocation DAMAGE = SlopBosses.id("called_hit");
        static final MapCodec<Hit> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        Moves.number("damage", 0, 1000, 4).forGetter(Hit::damage),
                                        Moves.number("reach", 0, 8, 0.8).forGetter(Hit::reach),
                                        Moves.number("warn_seconds", 0, 10, 0.5)
                                                .forGetter(Hit::warnSeconds),
                                        Moves.number("every_seconds", 0.1, 60, 1.5)
                                                .forGetter(Hit::everySeconds))
                                .apply(i, Hit::new));

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public Doing start(CalledCreature creature) {
            return new Doing() {
                private int rest;

                @Override
                public boolean tick(ServerPlayer prey) {
                    if (rest > 0) {
                        rest--;
                    }
                    if (creature.stage() == CalledCreature.WARNS) {
                        if (creature.stageOver()) {
                            creature.show(CalledMob.READY, 0);
                            if (creature.reaches(prey, reach)) {
                                creature.strike(prey, DAMAGE, damage);
                            }
                        }
                        return true;
                    }
                    if (!creature.reaches(prey, reach * 0.75)) {
                        return false;
                    }
                    if (rest == 0) {
                        rest = ticks(everySeconds);
                        creature.show(CalledCreature.WARNS, ticks(warnSeconds));
                    }
                    return true;
                }

                @Override
                public void stopped() {
                    if (creature.stage() == CalledCreature.WARNS) {
                        creature.show(CalledMob.READY, 0);
                    }
                }
            };
        }
    }

    /**
     * It swells and bursts, once, and hurts everyone near. Once it swells only felling it stops it.
     *
     * @param nearer how near it comes before that
     */
    record Burst(double damage, double radius, double nearer, double fuseSeconds) implements Act {
        static final ResourceLocation ID = SlopBosses.id("burst");
        static final ResourceLocation DAMAGE = SlopBosses.id("called_burst");
        static final MapCodec<Burst> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        Moves.number("damage", 0, 1000, 8).forGetter(Burst::damage),
                                        Moves.number("radius", 0.5, 16, 2.5)
                                                .forGetter(Burst::radius),
                                        Moves.number("nearer", 0, 16, 1.2).forGetter(Burst::nearer),
                                        Moves.number("fuse_seconds", 0.2, 20, 1.2)
                                                .forGetter(Burst::fuseSeconds))
                                .apply(i, Burst::new));

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public Doing start(CalledCreature creature) {
            return prey -> {
                if (creature.stage() == CalledCreature.WARNS) {
                    if (creature.stageOver()) {
                        burst(creature);
                    }
                    return true;
                }
                if (!creature.reaches(prey, nearer)) {
                    return false;
                }
                creature.show(CalledCreature.WARNS, ticks(fuseSeconds));
                creature.playSound(SoundEvents.CREEPER_PRIMED, 1, 1.4F);
                return true;
            };
        }

        private void burst(CalledCreature creature) {
            creature.victims(radius).forEach(one -> creature.strike(one, DAMAGE, damage));
            creature.playSound(SoundEvents.GENERIC_EXPLODE.value(), 1, 1.5F);
            Vec3 at = creature.getBoundingBox().getCenter();
            ((ServerLevel) creature.level())
                    .sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            creature.go(1);
        }
    }

    /**
     * It clings to them, wounds and slows them until it is felled or lets go. The more hold on, the
     * slower they are. Whoever is somewhere else at once has shaken it off.
     *
     * @param holdSeconds it lets go after so long, and rests
     * @param most so many hold on to one player at once; the others wait beside them
     */
    record Latch(
            double damage, double everySeconds, double holdSeconds, double restSeconds, int most)
            implements Act {
        static final ResourceLocation ID = SlopBosses.id("latch");
        static final ResourceLocation DAMAGE = SlopBosses.id("called_latch");
        static final MapCodec<Latch> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        Moves.number("damage", 0, 1000, 1).forGetter(Latch::damage),
                                        Moves.number("every_seconds", 0.1, 60, 1)
                                                .forGetter(Latch::everySeconds),
                                        Moves.number("hold_seconds", 0.5, 600, 6)
                                                .forGetter(Latch::holdSeconds),
                                        Moves.number("rest_seconds", 0, 60, 2)
                                                .forGetter(Latch::restSeconds),
                                        Settings.setting("most", Codec.intRange(1, 8), 3)
                                                .forGetter(Latch::most))
                                .apply(i, Latch::new));

        private static final double REACH = 0.3;
        private static final double TORN_OFF = 4;
        private static final int SLOW_TICKS = 5;

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public Doing start(CalledCreature creature) {
            // Each has its own place around them, down where a player who looks for it can hit it.
            double angle = creature.getId() * 2.4;
            Vec3 place =
                    new Vec3(
                            Math.cos(angle) * 0.6,
                            0.3 + creature.getId() % 3 * 0.3,
                            Math.sin(angle) * 0.6);
            return new Doing() {
                private int rest;
                private Vec3 last = Vec3.ZERO;

                @Override
                public boolean tick(ServerPlayer prey) {
                    if (creature.isHolding()) {
                        hold(prey);
                        return true;
                    }
                    if (rest > 0) {
                        rest--;
                        return creature.reaches(prey, REACH);
                    }
                    if (!creature.reaches(prey, REACH)) {
                        return false;
                    }
                    if (creature.calls().holding(prey) < most) {
                        last = prey.position();
                        creature.show(CalledCreature.HOLDS, ticks(holdSeconds));
                        creature.playSound(SoundEvents.SLIME_ATTACK, 1, 0.6F);
                    }
                    return true;
                }

                private void hold(ServerPlayer prey) {
                    if (creature.stageOver() || prey.position().distanceTo(last) > TORN_OFF) {
                        stopped();
                        return;
                    }
                    last = prey.position();
                    creature.setPos(last.add(place));
                    int age = creature.stageAge();
                    if (age % SLOW_TICKS == 0) {
                        int others = Math.min(3, creature.calls().holding(prey) - 1);
                        // Short, so that nothing of it is left when it lets go.
                        prey.addEffect(
                                new MobEffectInstance(
                                        MobEffects.MOVEMENT_SLOWDOWN,
                                        2 * SLOW_TICKS,
                                        others,
                                        true,
                                        false,
                                        true));
                    }
                    if (age % Math.max(1, ticks(everySeconds)) == 0) {
                        creature.strike(prey, DAMAGE, damage);
                    }
                }

                @Override
                public void stopped() {
                    if (creature.isHolding()) {
                        rest = ticks(restSeconds);
                        creature.show(CalledMob.READY, 0);
                    }
                }
            };
        }
    }
}
