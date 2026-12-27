package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.effect.Shape;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grown;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.api.Standing;
import io.github.virtuouz.slop.magic.impl.cast.GroundAim;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A row of ribs across the view. Ordinary enemies can't pass it and their shots stop at it; players
 * and all else go through, as do bosses and what is theirs. Enemies that press against it strike
 * it.
 *
 * @param toughness how many blows it takes
 */
record Fence(double width, double height, double seconds, double toughness) implements SpellAction {
    static final ResourceLocation TYPE = SlopMagic.id("fence");

    static final MapCodec<Fence> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("width", 1, 16)
                                            .fieldOf("width")
                                            .forGetter(Fence::width),
                                    DataCodecs.number("height", 1, 8)
                                            .fieldOf("height")
                                            .forGetter(Fence::height),
                                    DataCodecs.number("seconds", 0.5, 60)
                                            .fieldOf("seconds")
                                            .forGetter(Fence::seconds),
                                    DataCodecs.number("toughness", 0, 1000)
                                            .fieldOf("toughness")
                                            .forGetter(Fence::toughness))
                            .apply(i, Fence::new));

    private static final int REDRAW = 5;

    /** Half its thickness. */
    private static final double HALF = 0.25;

    /** So far around it mobs are watched, more than any of them moves in a tick. */
    private static final double WATCHED = 2;

    /** A shot flies up to so many blocks in a tick. */
    private static final double SHOT = 6;

    private static final int STRIKES_EVERY = 20;

    /** How far up and down a rib looks for the ground. */
    private static final double UNEVEN = 2;

    private static final ParticleOptions SPLINTERS =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState());

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public void run(Cast cast) {
        Spells.start(cast, new Ribs(cast));
    }

    @Override
    public Set<Grows> grows() {
        return Set.of(Grows.SIZE, Grows.TIME, Grows.TOUGHNESS);
    }

    @Override
    public List<Shape> outline(Vec3 place, Vec3 ahead, Grown grown) {
        Vec3 side = new Vec3(-ahead.z, 0, ahead.x).scale(grown.of(Grows.SIZE, width) / 2);
        Vec3 at = place.add(0, 0.1, 0);
        return List.of(new Shape.Line(at.subtract(side), at.add(side), 0.25));
    }

    private final class Ribs extends Standing {
        final Vec3 ahead;
        final Vec3 side;
        final double half;
        final Vec3[] feet;
        final double low;
        final double high;
        final DustParticleOptions dust;
        // On which side of it each mob near it is, 1 or -1.
        private Map<Mob, Integer> sides = new HashMap<>();
        private final Map<Mob, Integer> strikes = new HashMap<>();

        Ribs(Cast cast) {
            super(
                    cast,
                    cast.place(),
                    cast.grown().ticks(seconds),
                    cast.grown().of(Grows.TOUGHNESS, toughness) * cast.source().blow());
            ahead = cast.ahead();
            side = new Vec3(-ahead.z, 0, ahead.x);
            half = cast.grown().of(Grows.SIZE, width) / 2;
            dust = cast.dust(1.1F);
            int ribs = (int) Math.round(half * 2) + 1;
            feet = new Vec3[ribs];
            double lowest = at.y;
            double highest = at.y;
            for (int i = 0; i < ribs; i++) {
                Vec3 foot = at.add(side.scale(half * (2.0 * i / (ribs - 1) - 1)));
                feet[i] = GroundAim.near(cast.caster(), foot, UNEVEN);
                lowest = Math.min(lowest, feet[i].y);
                highest = Math.max(highest, feet[i].y);
            }
            low = lowest;
            high = highest + height;
            sound(SoundEvents.BONE_BLOCK_PLACE, 1.2F, 0.6F);
        }

        @Override
        protected void stand() {
            AABB box = new AABB(at.subtract(side.scale(half)), at.add(side.scale(half)));
            box = new AABB(box.minX, low, box.minZ, box.maxX, high, box.maxZ);
            stopMobs(box.inflate(WATCHED, 0, WATCHED));
            stopShots(box.inflate(SHOT));
            if (age() % REDRAW == 0) {
                draw();
            }
        }

        /** How far in front of it, or behind it if less than 0. */
        private double before(Vec3 place) {
            return place.subtract(at).dot(ahead);
        }

        private double along(Vec3 place) {
            return Math.abs(place.subtract(at).dot(side));
        }

        private void stopMobs(AABB around) {
            Map<Mob, Integer> now = new HashMap<>();
            for (Mob mob :
                    cast.level()
                            .getEntitiesOfClass(
                                    Mob.class, around, mob -> Ordinary.enemy(cast.caster(), mob))) {
                double before = before(mob.position());
                int known = sides.getOrDefault(mob, before(old(mob)) >= 0 ? 1 : -1);
                double wide = mob.getBbWidth() / 2;
                double gap = HALF + wide;
                if (along(mob.position()) >= half + wide || before * known >= gap) {
                    // Around its end the side changes, through it never.
                    now.put(mob, along(mob.position()) >= half + wide ? sign(before) : known);
                    continue;
                }
                now.put(mob, known);
                push(mob, known * gap - before, known);
                strikes(mob);
            }
            sides = now;
            strikes.keySet().retainAll(now.keySet());
        }

        private static Vec3 old(Entity entity) {
            return new Vec3(entity.xo, entity.yo, entity.zo);
        }

        private static int sign(double before) {
            return before >= 0 ? 1 : -1;
        }

        private void push(Mob mob, double back, int known) {
            Vec3 way = ahead.scale(back);
            Entity moved = mob.getRootVehicle();
            if (cast.level().noBlockCollision(moved, moved.getBoundingBox().move(way))) {
                moved.setPos(moved.position().add(way));
            }
            Vec3 speed = moved.getDeltaMovement();
            double into = speed.dot(ahead);
            if (into * known < 0) {
                moved.setDeltaMovement(speed.subtract(ahead.scale(into)));
            }
        }

        private void strikes(Mob mob) {
            int rests = strikes.getOrDefault(mob, STRIKES_EVERY / 2) - 1;
            if (rests > 0 || mob.getTarget() == null || mob.isNoAi()) {
                strikes.put(mob, Math.max(rests, 0));
                return;
            }
            strikes.put(mob, STRIKES_EVERY);
            if (mob.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)) {
                mob.swing(InteractionHand.MAIN_HAND);
                struck(
                        mob.position().add(0, mob.getBbHeight() * 0.7, 0),
                        mob.getAttributeValue(Attributes.ATTACK_DAMAGE));
            }
        }

        /** Looks a tick ahead, or a shot would strike who stands right behind it. */
        private void stopShots(AABB around) {
            for (Projectile shot :
                    cast.level().getEntitiesOfClass(Projectile.class, around, this::isStopped)) {
                Vec3 from = shot.position();
                Vec3 to = from.add(shot.getDeltaMovement());
                double start = before(from);
                double end = before(to);
                if (start * end > 0 && Math.min(Math.abs(start), Math.abs(end)) > HALF) {
                    continue;
                }
                double part = start == end ? 0 : Math.clamp(start / (start - end), 0, 1);
                Vec3 cross = from.lerp(to, part);
                if (along(cross) > half + HALF || cross.y < low || cross.y > high) {
                    continue;
                }
                struck(cross, damage(shot));
                shot.discard();
            }
        }

        private boolean isStopped(Projectile shot) {
            if (!shot.isAlive() || shot.getDeltaMovement().lengthSqr() < 0.01) {
                return false;
            }
            if (shot.getOwner() instanceof ServerPlayer player) {
                return player != cast.caster()
                        && cast.caster().canHarmPlayer(player)
                        && !io.github.virtuouz.slop.core.api.gear.effect.Effects.areFriends(
                                cast.caster(), player);
            }
            return shot.getOwner() instanceof LivingEntity owner
                    && Ordinary.enemy(cast.caster(), owner);
        }

        private double damage(Projectile shot) {
            return shot instanceof AbstractArrow arrow
                    ? arrow.getBaseDamage() * arrow.getDeltaMovement().length()
                    : cast.source().blow();
        }

        private void struck(Vec3 where, double damage) {
            strike(damage);
            Effects.cloud(cast.level(), SPLINTERS, where, 8, new Vec3(0.2, 0.2, 0.2), 0);
            sound(SoundEvents.BONE_BLOCK_HIT, 1, 0.8F);
        }

        private void draw() {
            // It grows out of the ground, and breaks from the top down.
            double grown = Math.min(1, (age() + REDRAW) / 10.0);
            double whole = Math.ceil(wholeness() * 6) / 6;
            for (int i = 0; i < feet.length; i++) {
                double tall = height * grown * (i % 2 == 0 ? whole : Math.min(1, whole + 0.25));
                rib(feet[i], tall, i * 2 < feet.length ? 1 : -1);
            }
        }

        /** Bent, as from a chest: out at half its height, and in at the top. */
        private void rib(Vec3 foot, double tall, int lean) {
            Vec3 last = foot;
            for (int part = 1; part <= 4; part++) {
                double up = tall * part / 4;
                double out = 0.35 * Math.sin(Math.PI * 1.25 * up / height);
                Vec3 next = foot.add(side.scale(-lean * out)).add(0, up, 0);
                Effects.line(cast.level(), dust, last, next, 0.25);
                last = next;
            }
        }

        private void sound(SoundEvent sound, float volume, float pitch) {
            cast.level()
                    .playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
        }

        @Override
        public void end() {
            for (Vec3 foot : feet) {
                Effects.cloud(
                        cast.level(),
                        SPLINTERS,
                        foot.add(0, 0.8, 0),
                        6,
                        new Vec3(0.15, 0.5, 0.15),
                        0);
            }
            sound(SoundEvents.BONE_BLOCK_BREAK, 1.2F, 0.6F);
        }
    }
}
