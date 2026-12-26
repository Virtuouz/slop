package io.github.virtuouz.slop.bosses.called;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.core.impl.gear.TypeRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** The ways of moving that a creature's file can name under {@code moves}. */
public final class Moves {
    private static final TypeRegistry<Move> TYPES = new TypeRegistry<>("move", Move::type);
    static final Codec<Move> CODEC = TYPES.codec();

    private Moves() {}

    static {
        register(Walk.ID, Walk.CODEC);
        register(Hop.ID, Hop.CODEC);
        register(FlyLow.ID, FlyLow.CODEC);
    }

    /** While the mod starts. */
    public static void register(ResourceLocation id, MapCodec<? extends Move> codec) {
        TYPES.register(id, codec);
    }

    static MapCodec<Double> number(String name, double min, double max, double usual) {
        return Settings.setting(name, Codec.doubleRange(min, max), usual);
    }

    private static void face(CalledCreature creature, Vec3 way) {
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        creature.setYRot(yaw);
        creature.setYBodyRot(yaw);
        creature.setYHeadRot(yaw);
    }

    /**
     * On the ground, around what is in its way.
     *
     * @param speed as the game's attribute: a zombie has 0.23
     */
    record Walk(double speed) implements Move {
        static final ResourceLocation ID = SlopBosses.id("walk");
        static final MapCodec<Walk> CODEC =
                number("speed", 0.01, 1, 0.28).xmap(Walk::new, Walk::speed);

        // Finding a way costs the most by far, so an old one has to do for a while.
        private static final int WAY_TICKS = 20;

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public Steps start(CalledCreature creature) {
            creature.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed);
            return new Steps() {
                private int wait = creature.getId() % WAY_TICKS;

                @Override
                public void towards(ServerPlayer prey) {
                    boolean near = creature.distanceToSqr(prey) < 9;
                    if (--wait <= 0 || creature.getNavigation().isDone() && wait < WAY_TICKS / 2) {
                        wait = near ? WAY_TICKS / 2 : WAY_TICKS;
                        creature.getNavigation().moveTo(prey, 1);
                    }
                }

                @Override
                public void stop() {
                    creature.getNavigation().stop();
                }
            };
        }
    }

    /**
     * In leaps, straight at them. After one that a wall stopped it tries to the side.
     *
     * @param length of a leap in blocks, on even ground
     * @param pauseSeconds on the ground between two
     */
    record Hop(double length, double pauseSeconds) implements Move {
        static final ResourceLocation ID = SlopBosses.id("hop");
        static final MapCodec<Hop> CODEC =
                RecordCodecBuilder.mapCodec(i ->
                        i.group(
                                        number("length", 0.5, 8, 2.5).forGetter(Hop::length),
                                        number("pause_seconds", 0, 10, 0.4)
                                                .forGetter(Hop::pauseSeconds))
                                .apply(i, Hop::new));

        private static final double UP = 0.42;
        // The game slows what flies by 9 % a tick, and this leap takes 12: it goes 7.5 times as
        // far as in its first tick.
        private static final double FAR = 7.5;
        private static final float ASIDE = 1.1F;

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public Steps start(CalledCreature creature) {
            int pause = (int) Math.round(pauseSeconds * 20);
            return new Steps() {
                private int wait = creature.getId() % (pause + 1);
                private int stopped;

                @Override
                public void towards(ServerPlayer prey) {
                    if (creature.horizontalCollision && !creature.onGround()) {
                        stopped = 4;
                    }
                    if (!creature.onGround() || --wait > 0) {
                        return;
                    }
                    wait = pause;
                    Vec3 way = prey.position().subtract(creature.position()).multiply(1, 0, 1);
                    double far = Math.min(length, way.length());
                    way = way.normalize();
                    if (stopped > 0) {
                        stopped--;
                        // Each goes around its own side.
                        way = way.yRot(creature.getId() % 2 == 0 ? ASIDE : -ASIDE);
                        far = length;
                    }
                    face(creature, way);
                    creature.setDeltaMovement(way.x * far / FAR, UP, way.z * far / FAR);
                    creature.hasImpulse = true;
                }

                @Override
                public void stop() {}
            };
        }
    }

    /**
     * Through the air at the height of their chest, over what is in its way.
     *
     * @param speed in blocks a second
     */
    record FlyLow(double speed) implements Move {
        static final ResourceLocation ID = SlopBosses.id("fly_low");
        static final MapCodec<FlyLow> CODEC =
                number("speed", 0.5, 20, 4.5).xmap(FlyLow::new, FlyLow::speed);

        private static final double TURN = 0.12;
        private static final double RISE = 0.25;

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public Steps start(CalledCreature creature) {
            creature.setNoGravity(true);
            return new Steps() {
                @Override
                public void towards(ServerPlayer prey) {
                    Vec3 to =
                            prey.position()
                                    .add(0, prey.getBbHeight() * 0.5, 0)
                                    .subtract(creature.position());
                    Vec3 wanted = to.normalize().scale(Math.min(speed / 20, to.length()));
                    if (creature.horizontalCollision) {
                        wanted = new Vec3(wanted.x, RISE, wanted.z);
                    }
                    creature.setDeltaMovement(creature.getDeltaMovement().lerp(wanted, TURN));
                    face(creature, to);
                }

                @Override
                public void stop() {
                    creature.setDeltaMovement(creature.getDeltaMovement().scale(0.8));
                }
            };
        }
    }
}
