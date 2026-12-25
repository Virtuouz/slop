package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Clip;
import io.github.virtuouz.slop.bosses.attack.Cue;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Procession of the Dead. The skulls leave him, two for each player, and follow them slower than
 * anyone sprints. One stops and glows before it dives, and only the dive hurts. A single blow or
 * arrow breaks one, and hurts him.
 */
final class ProcessionAttack extends BulaAttack<ProcessionAttack.Numbers> {
    /**
     * @param most of them at once, however many players there are
     * @param seconds they follow
     * @param speed while they follow, blocks a second
     * @param diveSpeed blocks a second
     * @param glowSeconds one stands still before its dive
     */
    record Numbers(
            int perPlayer,
            int most,
            double seconds,
            double speed,
            double diveSpeed,
            double glowSeconds,
            double damage) {
        static final Numbers USUAL = new Numbers(2, 10, 9, 4.6, 13, 0.6, 15);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        count("per_player", 1, 10, USUAL.perPlayer)
                                                .forGetter(Numbers::perPlayer),
                                        count("most", 1, 40, USUAL.most).forGetter(Numbers::most),
                                        number("seconds", 1, 40, USUAL.seconds)
                                                .forGetter(Numbers::seconds),
                                        number("speed", 0.5, 20, USUAL.speed)
                                                .forGetter(Numbers::speed),
                                        number("dive_speed", 1, 60, USUAL.diveSpeed)
                                                .forGetter(Numbers::diveSpeed),
                                        number("glow_seconds", 0.2, 5, USUAL.glowSeconds)
                                                .forGetter(Numbers::glowSeconds),
                                        number("damage", 0, 1000, USUAL.damage)
                                                .forGetter(Numbers::damage))
                                .apply(i, Numbers::new));
    }

    static final ResourceLocation DAMAGE = SlopBosses.id("procession_of_the_dead");

    // What their painter knows them by.
    static final int FOLLOWS = 0;
    static final int GLOWS = 1;
    static final int DIVES = 2;
    static final int BROKEN = 3;
    static final int BREAK_TICKS = 10;

    /** Its moment is when they leave him. */
    private static final Clip CLIP = Clip.of("bula", "procession");

    private static final double DIVES_FROM = 4.5;
    private static final int DIVE_TICKS = 11;
    private static final double TURN = 0.12;
    private static final double OVER_GROUND = 0.7;
    private static final double APART = 1.4;
    private static final float SIZE = 0.8F;

    private static final class Skull {
        final AttackEffect effect;
        final LivingEntity prey;
        Vec3 way = Vec3.ZERO;

        Skull(AttackEffect effect, LivingEntity prey) {
            this.effect = effect;
            this.prey = prey;
        }
    }

    private final List<Skull> skulls = new ArrayList<>();
    private int out;
    private int end;

    ProcessionAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        wake(Instrument.SKULLS);
        Cue leave = cue(CLIP.moment()).clip(CLIP).hit(this::release);
        out = leave.hitTick();
        end = out + ticks(settings.seconds());
        at(leave.clipEnd(), () -> letGo(Instrument.SKULLS.id()));
        sound(boss.position(), SoundEvents.SKELETON_AMBIENT, 4, 0.5F);
        return true;
    }

    private void release() {
        List<LivingEntity> prey = everyone();
        int count = Math.min(settings.most(), prey.size() * settings.perPlayer());
        Vec3 ahead = Vec3.directionFromRotation(0, boss.yBodyRot);
        for (int i = 0; i < count; i++) {
            LivingEntity one = prey.get(i % prey.size());
            // From his chest, to the right and to the left in turn.
            double side = (i % 2 == 0 ? 1 : -1) * (1.5 + 0.6 * (i / 2 % 3));
            Vec3 from =
                    boss.position()
                            .add(
                                    new Vec3(-ahead.z * side, 9 - i / 2 % 3, ahead.x * side)
                                            .add(ahead.scale(3))
                                            .scale(boss.getScale()));
            CompoundTag shape = new CompoundTag();
            shape.putInt("prey", one.getId());
            Skull skull =
                    new Skull(
                            show(BulaAttacks.SKULL, from, end - tick + 2 * BREAK_TICKS, shape),
                            one);
            skull.effect.hittable(
                    SIZE,
                    SIZE,
                    (effect, source, amount) -> {
                        boolean broke = shatter(skull);
                        if (broke) {
                            wound(source, amount);
                        }
                        return broke;
                    });
            skulls.add(skull);
        }
        sound(boss.position(), SoundEvents.WITHER_SHOOT, 3, 0.6F);
    }

    private boolean shatter(Skull skull) {
        if (!skulls.remove(skull)) {
            return false;
        }
        sound(skull.effect.position(), SoundEvents.SKELETON_HURT, 1.5F, 0.6F);
        skull.effect.breakUp(BROKEN, BREAK_TICKS);
        return true;
    }

    @Override
    protected void act() {
        for (Skull skull : List.copyOf(skulls)) {
            if (tick >= end || !skull.prey.isAlive() || skull.prey.level() != level) {
                shatter(skull);
            } else {
                move(skull);
            }
        }
        if (isFree() && tick > out && skulls.isEmpty()) {
            finish();
        }
    }

    private void move(Skull skull) {
        AttackEffect effect = skull.effect;
        Vec3 at = effect.position();
        Vec3 to = skull.prey.position().add(0, OVER_GROUND, 0).subtract(at);
        switch (effect.stage()) {
            case FOLLOWS -> {
                Vec3 wanted = to.normalize().scale(settings.speed() / 20);
                skull.way = skull.way.lerp(wanted, TURN).add(apart(skull));
                if (to.length() < DIVES_FROM && sees(at, skull)) {
                    skull.way = Vec3.ZERO;
                    effect.stage(GLOWS);
                    sound(at, SoundEvents.WITHER_SKELETON_AMBIENT, 1.5F, 1.6F);
                }
            }
            case GLOWS -> {
                if (effect.stageAge() >= ticks(settings.glowSeconds())) {
                    // At where they are now: whoever moves on isn't hit.
                    skull.way = to.normalize().scale(settings.diveSpeed() / 20);
                    effect.stage(DIVES);
                }
            }
            default -> {
                if (effect.stageAge() >= DIVE_TICKS) {
                    skull.way = skull.way.normalize().scale(settings.speed() / 20);
                    effect.stage(FOLLOWS);
                }
            }
        }
        Vec3 next = at.add(skull.way);
        effect.setPos(next.x, next.y, next.z);
        // Never by drifting into someone from behind.
        if (effect.stage() == DIVES) {
            victims(effect.getBoundingBox().expandTowards(skull.way.scale(-1)).inflate(0.15))
                    .stream()
                    .findFirst()
                    .ifPresent(one -> {
                        hurt(one, DAMAGE, settings.damage(), effect);
                        shatter(skull);
                    });
        }
    }

    /** Two of them never fly in the same place. */
    private Vec3 apart(Skull skull) {
        Vec3 push = Vec3.ZERO;
        for (Skull other : skulls) {
            Vec3 way = skull.effect.position().subtract(other.effect.position());
            double far = way.length();
            if (other != skull && far > 0.01 && far < APART) {
                push = push.add(way.scale(0.03 / far));
            }
        }
        return push;
    }

    private boolean sees(Vec3 at, Skull skull) {
        ClipContext way =
                new ClipContext(
                        at.add(0, SIZE / 2, 0),
                        skull.prey.getBoundingBox().getCenter(),
                        ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,
                        skull.effect);
        return level.clip(way).getType() == HitResult.Type.MISS;
    }
}
