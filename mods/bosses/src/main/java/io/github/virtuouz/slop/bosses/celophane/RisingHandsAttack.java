package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.Ending;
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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/** The Wounds hold Doom for her. Bringing both hands down lets the fight go on. */
final class RisingHandsAttack extends WoundAttack<RisingHandsAttack.Numbers>
        implements DoomCast.Hands {
    /**
     * @param wound how the Wounds in the ground look, and how long they warn
     * @param skins of the hands, by her form
     * @param damage of the blow as they come up, before armor
     * @param hitsPerHand hits that bring one down, however strong they are
     * @param killsAfterSeconds so long after they came up everyone dies
     * @param distance from her to the middle between them, in blocks
     * @param between from one to the other
     * @param height of the hole above the ground
     * @param oneHandStrength share of the pull that one hand can keep up
     */
    record Numbers(
            ResourceLocation wound,
            Map<String, String> skins,
            double damage,
            int hitsPerHand,
            double killsAfterSeconds,
            double distance,
            double between,
            double height,
            double oneHandStrength) {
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
                                        number("between", 4, 100, 24).forGetter(Numbers::between),
                                        number("height", 8, 100, 30).forGetter(Numbers::height),
                                        number("one_hand_strength", 0, 1, 2.0 / 3)
                                                .forGetter(Numbers::oneHandStrength))
                                .apply(i, Numbers::new));

        private static MapCodec<Double> number(String name, double min, double max, double usual) {
            return Settings.setting(name, Codec.doubleRange(min, max), usual);
        }
    }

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
    private List<Fist> hands = List.of();
    private DoomCast cast;
    private boolean watching;

    RisingHandsAttack(Start<Numbers> start) {
        super(start);
    }

    @Override
    protected boolean begin() {
        WoundLook look = Wounds.castingHand(settings.wound()).orElse(null);
        watching = isOrdered() && CelophaneFight.fighters(boss).isEmpty();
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
        DoomSpot spot = DoomSpot.between(boss, left, right, settings.height());
        if (spot == null) {
            return false;
        }
        int stays = ticks(settings.killsAfterSeconds());
        cast = new DoomCast(boss, this, spot, settings.oneHandStrength(), stays);
        // Check both Wounds before either punches through.
        at(tick + look.warnTicks(), this::castDoom);
        for (Vec3 at : List.of(left, right)) {
            strike(
                    look,
                    at,
                    (float) Math.toDegrees(Math.atan2(at.x - spot.at().x, spot.at().z - at.z)),
                    new Blow(
                            Wounds.skinOf(boss, settings.skins()),
                            at == left,
                            settings.damage(),
                            stays,
                            settings.hitsPerHand()),
                    spot.at());
        }
        hands = fists();
        timeUp = tick + look.warnTicks() + stays;
        // Before the cues that send them home, on the very same tick.
        at(timeUp, this::timeUp);
        return true;
    }

    private List<? extends LivingEntity> targets() {
        List<ServerPlayer> fighters = CelophaneFight.fighters(boss);
        if (!fighters.isEmpty()) {
            watching = false;
        }
        return watching ? everyone() : fighters;
    }

    @Override
    protected boolean hosts(String name) {
        return super.hosts(name) || CelophaneAttacks.DOOM.equals(name);
    }

    private void castDoom() {
        if (interrupted()) {
            finishNow();
            return;
        }
        cast.open();
        if (cast.hole == null || cast.field == null) {
            finishNow();
            return;
        }
        open();
    }

    @Override
    public String clip() {
        return "";
    }

    @Override
    public int hits(int side) {
        return hands.get(side).hits();
    }

    @Override
    public boolean isDown(int side) {
        return hits(side) >= settings.hitsPerHand();
    }

    @Override
    public void strike(int side) {
        Fist hand = hands.get(side);
        if (!hand.isHome() && hand.hasStruck()) {
            count(hand);
        }
    }

    @Override
    public void stop() {
        breakOff();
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
        List<Fist> left = fists();
        if (left.isEmpty()) {
            finishNow();
        } else {
            cast.lostHand();
            var other = left.getFirst().wound();
            CompoundTag shape = other.shape().copy();
            shape.putInt("alone", other.age());
            other.reshape(shape);
        }
    }

    private void timeUp() {
        if (!interrupted()) {
            cast.killAll();
        }
        finishNow();
    }

    @Override
    protected void ended(Ending ending) {
        super.ended(ending);
        if (cast != null) {
            cast.end(ending);
            if (boss.loop().startsWith("ground_beam_")) {
                boss.loop("");
            }
            if (boss.animation().startsWith("ground_beam_")) {
                boss.stopAnimation();
            }
        }
    }

    private boolean interrupted() {
        return targets().isEmpty()
                || hands.stream().anyMatch(hand -> !hand.isHome() && hand.wound().isRemoved());
    }

    @Override
    protected void act() {
        if (interrupted()) {
            finish();
            return;
        }
        if (cast.state == DoomFight.State.CASTING) {
            cast.tick();
            if (cast.hole == null || cast.field == null) {
                finish();
                return;
            }
        }
        int ticks = timeUp - tick;
        int seconds = ticks / 20;
        if (ticks % 20 == 0 && (seconds <= LOUD_SECONDS || seconds % 5 == 0)) {
            for (Fist fist : fists()) {
                sound(
                        fist.wound().position(),
                        SoundEvents.BELL_BLOCK,
                        6,
                        seconds <= LOUD_SECONDS ? 0.5F : 0.8F);
            }
        }
    }
}
