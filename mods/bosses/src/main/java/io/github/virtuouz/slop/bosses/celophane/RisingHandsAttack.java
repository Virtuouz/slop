package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.wound.WoundAttack;
import io.github.virtuouz.slop.bosses.wound.WoundLook;
import io.github.virtuouz.slop.bosses.wound.Wounds;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/**
 * Her two hands punch up out of the ground, open, and stand there until each has been hit often
 * enough, from near or far. If one still stands when the time is up, everyone in the fight dies.
 *
 * <p>These are the hands that are to cast Doom out of the ground. The hole itself is not part of
 * it: until the two are brought together it only comes when it is ordered.
 */
final class RisingHandsAttack extends WoundAttack<RisingHandsAttack.Numbers> {
    /**
     * @param wound how the Wounds in the ground look, and how long they warn
     * @param skins of the hands, by her form
     * @param damage of the blow as they come up, before armor
     * @param hitsPerHand hits that bring one down, however strong they are
     * @param killsAfterSeconds so long after they came up everyone dies
     * @param distance from her to the middle between them, in blocks
     * @param between from one to the other
     */
    record Numbers(
            ResourceLocation wound,
            Map<String, String> skins,
            double damage,
            int hitsPerHand,
            double killsAfterSeconds,
            double distance,
            double between) {
        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting(
                                                        "wound",
                                                        ResourceLocation.CODEC,
                                                        SlopBosses.id("ground_hand"))
                                                .forGetter(Numbers::wound),
                                        Settings.setting(
                                                        "skins",
                                                        Wounds.SKINS_BY_FORM,
                                                        Map.of(Wounds.USUAL, Wounds.GALAXY))
                                                .forGetter(Numbers::skins),
                                        number("damage", 0, 1000, 60).forGetter(Numbers::damage),
                                        Settings.setting(
                                                        "hits_per_hand",
                                                        Codec.intRange(1, 1000),
                                                        10)
                                                .forGetter(Numbers::hitsPerHand),
                                        number("kills_after_seconds", 1, 3600, 45)
                                                .forGetter(Numbers::killsAfterSeconds),
                                        number("distance", 0, 100, 22).forGetter(Numbers::distance),
                                        number("between", 4, 100, 24).forGetter(Numbers::between))
                                .apply(i, Numbers::new));

        private static MapCodec<Double> number(String name, double min, double max, double usual) {
            return Settings.setting(name, Codec.doubleRange(min, max), usual);
        }
    }

    static final ResourceLocation TIME_UP = SlopBosses.id("risen_hands");

    // Free ground between the two at least, and how far from its place one may come up.
    private static final double APART = 2;
    private static final double FARTHEST = 8;
    // Blows of one player count this often, as fast as anything can be hurt.
    private static final int BLOW_TICKS = 10;
    // The last seconds are counted aloud.
    private static final int LOUD_SECONDS = 10;

    private record Shot(UUID owner, long fired) {}

    private final Set<Shot> shots = new HashSet<>();
    private final Map<UUID, Integer> blows = new HashMap<>();
    private int timeUp;

    RisingHandsAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        WoundLook look = Wounds.look(settings.wound()).orElse(null);
        List<? extends LivingEntity> targets = targets();
        if (look == null || targets.isEmpty()) {
            return false;
        }
        Vec3 way = Vec3.directionFromRotation(0, yawTo(targets.getFirst().position()));
        Vec3 aside = new Vec3(way.z, 0, -way.x).scale(settings.between() / 2);
        Vec3 middle = boss.position().add(way.scale(settings.distance()));
        double radius = look.ring().radius();
        Vec3 left = room(middle.add(aside), radius, APART, FARTHEST);
        Vec3 right = room(middle.subtract(aside), radius, APART, FARTHEST);
        if (left == null
                || right == null
                || left.subtract(right).horizontalDistance() < radius * 2 + APART) {
            return false;
        }
        int stays = ticks(settings.killsAfterSeconds());
        for (Vec3 at : List.of(left, right)) {
            strike(
                    look,
                    at,
                    yawTo(at),
                    new Blow(
                            Wounds.skinOf(boss, settings.skins()),
                            at == left,
                            settings.damage(),
                            stays,
                            settings.hitsPerHand()));
        }
        timeUp = tick + look.warnTicks() + stays;
        // Before they would go home by themselves.
        at(timeUp - 1, this::killAll);
        return true;
    }

    private List<? extends LivingEntity> targets() {
        return CelophaneFight.targets(boss, isOrdered() ? everyone() : List.of());
    }

    /** What she feels of it is hers. It counts however little that is. */
    @Override
    protected boolean hit(Fist fist, DamageSource source, float amount) {
        if (!(source.getEntity() instanceof ServerPlayer player) || !isNew(player, source)) {
            return false;
        }
        boss.hurt(source, amount);
        // That may have ended the fight, and this with it.
        if (!fist.isHome()) {
            count(fist);
        }
        return true;
    }

    /** All arrows of one shot are one hit, and a blow counts as often as it could hurt. */
    private boolean isNew(ServerPlayer player, DamageSource source) {
        if (source.getDirectEntity() instanceof Projectile projectile) {
            long fired = level.getGameTime() - projectile.tickCount;
            return !(projectile instanceof FishingHook)
                    && shots.add(new Shot(player.getUUID(), fired));
        }
        Integer last = blows.get(player.getUUID());
        if (last != null && tick - last < BLOW_TICKS) {
            return false;
        }
        blows.put(player.getUUID(), tick);
        return true;
    }

    @Override
    protected void wentHome(Fist fist) {
        sound(fist.wound().position(), SoundEvents.GLASS_BREAK, 6, 0.5F);
    }

    private void killAll() {
        if (fists().isEmpty()) {
            return;
        }
        for (LivingEntity one : targets()) {
            hurt(one, TIME_UP, Float.MAX_VALUE, null);
        }
        fists().forEach(this::sendHome);
    }

    @Override
    protected void act() {
        List<Fist> standing = fists();
        if (standing.isEmpty()) {
            finish();
            return;
        }
        int ticks = timeUp - tick;
        int seconds = ticks / 20;
        if (ticks % 20 == 0 && (seconds <= LOUD_SECONDS || seconds % 5 == 0)) {
            for (Fist fist : standing) {
                sound(
                        fist.wound().position(),
                        SoundEvents.BELL_BLOCK,
                        6,
                        seconds <= LOUD_SECONDS ? 0.5F : 0.8F);
            }
        }
    }
}
