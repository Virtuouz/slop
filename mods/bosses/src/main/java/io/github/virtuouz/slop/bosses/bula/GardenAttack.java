package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.AttackEffect;
import io.github.virtuouz.slop.bosses.attack.Clip;
import io.github.virtuouz.slop.bosses.attack.Cue;
import io.github.virtuouz.slop.bosses.attack.Terrain;
import io.github.virtuouz.slop.bosses.entity.Bula.Instrument;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Garden of Ruin. Buds come up around the players, open, and wait. Whoever steps close makes
 * one close: a moment later it bites and holds. Blows and arrows cut them down.
 */
final class GardenAttack extends BulaAttack<GardenAttack.Numbers> {
    /**
     * @param flowers in all; half as many more in the last phase
     * @param growSeconds before they are open
     * @param seconds they stay open
     * @param notices how close they feel someone, which is also how far they bite
     * @param closeSeconds from then to the bite
     * @param holdSeconds whoever is bitten can't walk
     */
    record Numbers(
            int flowers,
            double growSeconds,
            double seconds,
            double notices,
            double closeSeconds,
            double damage,
            double holdSeconds) {
        // Eight seconds, so that swords don't wait too long for the hand.
        static final Numbers USUAL = new Numbers(10, 1.5, 8, 1.3, 0.4, 14, 1.2);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        count("flowers", 1, 60, USUAL.flowers)
                                                .forGetter(Numbers::flowers),
                                        number("grow_seconds", 0.5, 10, USUAL.growSeconds)
                                                .forGetter(Numbers::growSeconds),
                                        number("seconds", 1, 40, USUAL.seconds)
                                                .forGetter(Numbers::seconds),
                                        number("notices", 0.5, 1.7, USUAL.notices)
                                                .forGetter(Numbers::notices),
                                        number("close_seconds", 0.2, 5, USUAL.closeSeconds)
                                                .forGetter(Numbers::closeSeconds),
                                        number("damage", 0, 1000, USUAL.damage)
                                                .forGetter(Numbers::damage),
                                        number("hold_seconds", 0, 10, USUAL.holdSeconds)
                                                .forGetter(Numbers::holdSeconds))
                                .apply(i, Numbers::new));
    }

    static final ResourceLocation DAMAGE = SlopBosses.id("garden_of_ruin");

    // What their painter knows them by.
    static final int OPEN = 0;
    static final int CLOSES = 1;
    static final int WITHERS = 2;
    static final int WITHER_TICKS = 14;

    /** Its moment is when the hand casts them. */
    private static final Clip CLIP = Clip.of("bula", "garden");

    private static final double NEAREST = 3;
    private static final double FARTHEST = 11;
    // Two circles of the widest "notices" never touch: there is always a way between them.
    private static final double APART = 4.2;
    private static final int TRIES = 12;

    private final List<AttackEffect> flowers = new ArrayList<>();
    private int open;
    private int end;

    GardenAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        wake(Instrument.FLOWERS);
        Cue cast = cue(CLIP.moment()).clip(CLIP).hit(this::sow);
        open = cast.hitTick() + ticks(settings.growSeconds());
        end = open + ticks(settings.seconds());
        at(cast.clipEnd(), () -> letGo(Instrument.FLOWERS.id()));
        at(end, () -> List.copyOf(flowers).forEach(this::wither));
        // Whoever is still held is let go by then.
        at(end + WITHER_TICKS + ticks(settings.holdSeconds()), this::finish);
        sound(boss.position(), SoundEvents.AZALEA_LEAVES_PLACE, 4, 0.5F);
        return true;
    }

    private void sow() {
        List<LivingEntity> prey = everyone();
        if (prey.isEmpty()) {
            return;
        }
        int count = settings.flowers() * (phase >= 3 ? 3 : 2) / 2;
        List<Vec3> places = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Vec3 middle = prey.get(i % prey.size()).position();
            for (int attempt = 0; attempt < TRIES; attempt++) {
                Vec3 place = near(middle);
                // Never under someone's feet, never where there is no ground.
                if (place != null
                        && prey.stream().noneMatch(one -> across(one.position(), place) < NEAREST)
                        && places.stream().noneMatch(one -> across(one, place) < APART)) {
                    places.add(place);
                    break;
                }
            }
        }
        for (Vec3 place : places) {
            CompoundTag shape = new CompoundTag();
            shape.putInt("open", open - tick);
            shape.putInt("close", ticks(settings.closeSeconds()));
            shape.putFloat("notices", (float) settings.notices());
            AttackEffect flower =
                    show(BulaAttacks.FLOWER, place, end - tick + 2 * WITHER_TICKS, shape);
            flower.hittable(
                    1,
                    1.2F,
                    (effect, source, amount) -> {
                        boolean cut = wither(effect);
                        if (cut) {
                            wound(source, amount);
                        }
                        return cut;
                    });
            flowers.add(flower);
        }
        sound(prey.get(0).position(), SoundEvents.SWEET_BERRY_BUSH_PLACE, 3, 0.5F);
    }

    private Vec3 near(Vec3 middle) {
        double turn = boss.getRandom().nextDouble() * Math.PI * 2;
        double far = Mth.lerp(boss.getRandom().nextDouble(), NEAREST, FARTHEST);
        Vec3 at = middle.add(Math.cos(turn) * far, 0, Math.sin(turn) * far);
        double height = Terrain.height(level, at.x, at.z, at.y);
        return Double.isNaN(height) ? null : new Vec3(at.x, height, at.z);
    }

    private static double across(Vec3 a, Vec3 b) {
        return a.subtract(b).horizontalDistance();
    }

    private boolean wither(AttackEffect flower) {
        if (!flowers.remove(flower)) {
            return false;
        }
        sound(flower.position(), SoundEvents.AZALEA_LEAVES_BREAK, 1.5F, 0.6F);
        flower.breakUp(WITHERS, WITHER_TICKS);
        return true;
    }

    @Override
    protected void act() {
        if (tick < open) {
            return;
        }
        for (AttackEffect flower : List.copyOf(flowers)) {
            if (flower.stage() == OPEN) {
                if (!reached(flower).isEmpty()) {
                    flower.stage(CLOSES);
                    sound(flower.position(), SoundEvents.CAVE_VINES_PICK_BERRIES, 1.5F, 0.5F);
                }
            } else if (flower.stageAge() >= ticks(settings.closeSeconds())) {
                sound(flower.position(), SoundEvents.EVOKER_FANGS_ATTACK, 1.2F, 0.8F);
                for (LivingEntity one : reached(flower)) {
                    if (hurt(one, DAMAGE, settings.damage(), flower)) {
                        hold(one, ticks(settings.holdSeconds()));
                    }
                }
                wither(flower);
            }
        }
    }

    private List<LivingEntity> reached(AttackEffect flower) {
        double most = settings.notices();
        Vec3 at = flower.position();
        return victims(new AABB(at, at).inflate(most + 0.5, 1.2, most + 0.5)).stream()
                .filter(one -> across(one.position(), at) <= most)
                .toList();
    }
}
