package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.effect.Shape;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.effect.Foes;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grown;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.Running;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.api.SpellActions;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.api.Spells;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Runs the actions inside on everybody within a circle or, with an angle, a cone, the nearest
 * first. It is where the spell is aimed, where a shot struck, or else around the caster.
 *
 * @param angle the whole opening in degrees, ahead of the caster
 * @param most how many it takes at once
 * @param delay seconds of warning before it acts
 * @param seconds how long it goes on, or 0 for once
 * @param every seconds between two times
 */
record Area(
        double radius,
        double angle,
        Who who,
        int most,
        double delay,
        double seconds,
        double every,
        boolean openSky,
        Optional<Holder<SoundEvent>> sound,
        List<SpellAction> inside)
        implements SpellAction {
    enum Who implements StringRepresentable {
        FOES("foes"),
        ENEMIES("enemies"),
        /** The caster and those who help each other with them. */
        FRIENDS("friends");

        static final Codec<Who> CODEC = StringRepresentable.fromEnum(Who::values);

        private final String name;

        Who(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    static final ResourceLocation TYPE = SlopMagic.id("area");

    static final MapCodec<Area> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("radius", 0.5, 16)
                                            .fieldOf("radius")
                                            .forGetter(Area::radius),
                                    DataCodecs.number("angle", 1, 360)
                                            .optionalFieldOf("angle", 360.0)
                                            .forGetter(Area::angle),
                                    Who.CODEC.optionalFieldOf("who", Who.FOES).forGetter(Area::who),
                                    Codec.intRange(1, 32)
                                            .optionalFieldOf("most", 16)
                                            .forGetter(Area::most),
                                    DataCodecs.number("delay", 0, 10)
                                            .optionalFieldOf("delay", 0.0)
                                            .forGetter(Area::delay),
                                    DataCodecs.number("seconds", 0, 60)
                                            .optionalFieldOf("seconds", 0.0)
                                            .forGetter(Area::seconds),
                                    DataCodecs.number("every", 0.25, 60)
                                            .optionalFieldOf("every", 1.0)
                                            .forGetter(Area::every),
                                    Codec.BOOL
                                            .optionalFieldOf("open_sky", false)
                                            .forGetter(Area::openSky),
                                    BuiltInRegistries.SOUND_EVENT
                                            .holderByNameCodec()
                                            .optionalFieldOf("sound")
                                            .forGetter(Area::sound),
                                    SpellActions.list().fieldOf("actions").forGetter(Area::inside))
                            .apply(i, Area::new));

    private static final int REDRAW = 5;

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public void run(Cast cast) {
        if (openSky && !exposed(cast, cast.place())) return;
        Work work = new Work(cast);
        if (work.tick()) {
            Spells.start(cast, work);
        }
    }

    @Override
    public Set<Grows> grows() {
        return seconds > 0 ? Set.of(Grows.SIZE, Grows.TIME) : Set.of(Grows.SIZE);
    }

    @Override
    public int targets() {
        return most;
    }

    @Override
    public double blows(Grown grown, double shots) {
        int times = seconds > 0 ? times(grown) : 1;
        return times * SpellAction.blows(inside, grown, shots);
    }

    private int times(Grown grown) {
        int gap = gap();
        return (grown.ticks(seconds) + gap - 1) / gap;
    }

    private int gap() {
        return (int) Math.round(every * 20);
    }

    @Override
    public List<Shape> outline(Vec3 place, Vec3 ahead, Grown grown) {
        return List.of(edge(place, ahead, grown.of(Grows.SIZE, radius)));
    }

    private Shape edge(Vec3 place, Vec3 ahead, double radius) {
        double open = Math.toRadians(angle);
        double start = Math.atan2(ahead.z, ahead.x) - open / 2;
        int points = (int) Math.ceil(radius * open * 2.5);
        return new Shape.Arc(place.add(0, 0.1, 0), radius, start, open, points);
    }

    List<? extends LivingEntity> found(Cast cast, double radius) {
        Vec3 place = cast.place();
        Stream<? extends LivingEntity> near =
                who == Who.FRIENDS
                        ? friends(cast, radius).stream()
                        : Foes.near(cast.caster(), cast.level(), place, radius, Optional.empty())
                                .stream();
        if (who == Who.ENEMIES) {
            near =
                    Stream.concat(
                            near,
                            cast
                                    .level()
                                    .getPlayers(player ->
                                            player.isAlive()
                                                    && !player.isSpectator()
                                                    && player.getBoundingBox().distanceToSqr(place)
                                                            <= radius * radius
                                                    && Effects.mayHarm(cast.caster(), player)
                                                    && !Effects.areFriends(cast.caster(), player))
                                    .stream());
        }
        Vec3 ahead = cast.ahead();
        double cone = Math.cos(Math.toRadians(angle / 2));
        return near.filter(one -> !openSky || exposed(cast, one.position()))
                .filter(one -> angle >= 360 || inCone(place, ahead, cone, one))
                .filter(one -> who == Who.FRIENDS || sees(cast, one))
                .sorted(Comparator.comparingDouble(one -> one.distanceToSqr(place)))
                .limit(most)
                .toList();
    }

    // Sky light alone would let teeth fall through a glass roof.
    private static boolean exposed(Cast cast, Vec3 at) {
        BlockPos feet = BlockPos.containing(at.add(0, 0.001, 0));
        return cast.level().isLoaded(feet)
                && cast.level().getHeight(Heightmap.Types.MOTION_BLOCKING, feet.getX(), feet.getZ())
                        <= Math.ceil(at.y);
    }

    private static List<ServerPlayer> friends(Cast cast, double radius) {
        return cast.level()
                .getPlayers(player ->
                        player.isAlive()
                                && !player.isSpectator()
                                && !Downed.is(player)
                                && player.distanceToSqr(cast.place()) <= radius * radius
                                && (player == cast.caster()
                                        || io.github.virtuouz.slop.core.api.gear.effect.Effects
                                                .areFriends(cast.caster(), player)));
    }

    private static boolean inCone(Vec3 place, Vec3 ahead, double cone, LivingEntity one) {
        Vec3 way = one.position().subtract(place).multiply(1, 0, 1);
        // Whoever stands right in the middle is in every cone.
        return way.lengthSqr() < 0.25 || way.normalize().dot(ahead) >= cone;
    }

    /** Not through walls. */
    private static boolean sees(Cast cast, LivingEntity one) {
        Vec3 from = cast.place().add(0, 1, 0);
        return clear(cast, from, one.getBoundingBox().getCenter())
                || clear(cast, from, one.getEyePosition());
    }

    private static boolean clear(Cast cast, Vec3 from, Vec3 to) {
        return cast.level()
                        .clip(
                                new ClipContext(
                                        from,
                                        to,
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        cast.caster()))
                        .getType()
                == HitResult.Type.MISS;
    }

    /** First the warning, then the work. */
    private final class Work implements Running {
        final Cast cast;
        final double radius;
        final int number = SpellShape.next();
        final int warning;
        final int lasts;
        int age;

        Work(Cast cast) {
            this.cast = cast;
            radius = cast.grown().of(Grows.SIZE, Area.this.radius);
            warning = (int) Math.round(delay * 20);
            lasts = Math.max(1, seconds > 0 ? cast.grown().ticks(seconds) : 1);
        }

        @Override
        public boolean tick() {
            if (!cast.level().isLoaded(BlockPos.containing(cast.place()))
                    || openSky && !exposed(cast, cast.place())) return false;
            int working = age - warning;
            if (age % REDRAW == 0) {
                draw(warning + lasts - age);
            }
            if (working >= 0 && working % gap() == 0) {
                act();
            }
            age++;
            return age < warning + lasts;
        }

        @Override
        public void end() {
            if (age < warning + lasts) draw(0);
        }

        private void draw(int left) {
            new SpellShape(
                            number,
                            cast.painter("warning"),
                            cast.place(),
                            cast.ahead(),
                            0,
                            (float) radius,
                            (float) angle,
                            1,
                            warning,
                            age,
                            left)
                    .show(cast);
        }

        void act() {
            sound.ifPresent(heard ->
                    cast.level()
                            .playSound(
                                    null,
                                    cast.place().x,
                                    cast.place().y,
                                    cast.place().z,
                                    heard,
                                    SoundSource.PLAYERS,
                                    1,
                                    0.8F));
            for (LivingEntity one : found(cast, radius)) {
                Vec3 away = one.position().subtract(cast.place()).multiply(1, 0, 1);
                Vec3 way = away.lengthSqr() < 0.01 ? cast.ahead() : away.normalize();
                SpellAction.runAll(inside, cast.towards(way).on(one));
            }
        }
    }
}
