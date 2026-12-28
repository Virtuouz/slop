package io.github.virtuouz.slop.bosses.celophane;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.Attack;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.attack.Targets;
import io.github.virtuouz.slop.bosses.config.DoomSettings;
import io.github.virtuouz.slop.bosses.entity.BossPart;
import io.github.virtuouz.slop.bosses.field.FieldMotion;
import io.github.virtuouz.slop.bosses.field.FieldType;
import io.github.virtuouz.slop.bosses.field.FieldTypes;
import io.github.virtuouz.slop.bosses.field.ForceField;
import io.github.virtuouz.slop.bosses.field.ForceFields;
import io.github.virtuouz.slop.bosses.hole.BlackHole;
import io.github.virtuouz.slop.bosses.hole.BlackHoles;
import io.github.virtuouz.slop.bosses.hole.HoleLook;
import io.github.virtuouz.slop.core.api.config.Settings;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Doom. She raises both hands and holds a black hole open that pulls players to their death, until
 * each hand has been brought down. The {@link FaceBeamAttack} comes during it, once the hole is
 * open. Where her hands are and how they show their hits is up to {@link DoomHands}.
 */
final class DoomAttack extends Attack<DoomAttack.Numbers> {
    /**
     * @param hitsPerHand hits that bring one raised hand down
     * @param hitsFrom whether only what is shot or thrown counts as one
     * @param oneHandStrength what is left of the pull with one hand down
     * @param warningSeconds from the star going out to the hole
     * @param killsAfterSeconds so long after the hole opened everyone in the fight dies, and it
     *     ends; 0 for never
     * @param height of the hole above the ground, in blocks
     * @param distance of the hole from the middle of the arena, on the side away from her
     */
    record Numbers(
            int hitsPerHand,
            Targets.From hitsFrom,
            double oneHandStrength,
            double warningSeconds,
            double killsAfterSeconds,
            double height,
            double distance) {
        private static final Numbers USUAL = usual(DoomSettings.DEFAULT);

        static final Codec<Numbers> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Settings.setting(
                                                        "hits_per_hand",
                                                        Codec.intRange(1, 100),
                                                        USUAL.hitsPerHand)
                                                .forGetter(Numbers::hitsPerHand),
                                        Settings.setting(
                                                        "hits_from",
                                                        Targets.From.CODEC,
                                                        USUAL.hitsFrom)
                                                .forGetter(Numbers::hitsFrom),
                                        number("one_hand_strength", 0, 1, USUAL.oneHandStrength)
                                                .forGetter(Numbers::oneHandStrength),
                                        number("warning_seconds", 0, 30, USUAL.warningSeconds)
                                                .forGetter(Numbers::warningSeconds),
                                        number(
                                                        "kills_after_seconds",
                                                        0,
                                                        3600,
                                                        USUAL.killsAfterSeconds)
                                                .forGetter(Numbers::killsAfterSeconds),
                                        number("height", 8, 100, USUAL.height)
                                                .forGetter(Numbers::height),
                                        number("distance", 0, 100, USUAL.distance)
                                                .forGetter(Numbers::distance))
                                .apply(i, Numbers::new));

        private static Numbers usual(DoomSettings old) {
            return new Numbers(
                    old.hitsPerHand(),
                    Targets.From.RANGED,
                    old.oneHandStrength(),
                    old.warningSeconds(),
                    0,
                    old.height(),
                    old.distance());
        }

        private static MapCodec<Double> number(String name, double min, double max, double usual) {
            return Settings.setting(name, Codec.doubleRange(min, max), usual);
        }
    }

    private static final ResourceLocation FIELD = SlopBosses.id("doom");

    private final CelophaneFight hers = (CelophaneFight) boss.behavior();
    private final Targets hands =
            new Targets(DoomHands.PARTS, settings.hitsPerHand(), settings.hitsFrom());
    private DoomFight.State state = DoomFight.State.IDLE;
    private int warning;
    private float yaw;
    // Set as it begins, before anything else can ask for it.
    private DoomSpot spot;
    @Nullable private BlackHole hole;
    @Nullable private ForceField field;
    // Both hands came down, so that they stay broken while she is weak.
    private boolean broken;

    DoomAttack(Start<Numbers> start) {
        super(start);
    }

    DoomFight.State state() {
        return state;
    }

    Targets hands() {
        return hands;
    }

    @Nullable
    ForceField field() {
        return field;
    }

    @Nullable
    BlackHole hole() {
        return hole;
    }

    // Starting

    @Override
    protected boolean begin() {
        // Whoever watches in creative mode counts too.
        if (!isOrdered() && boss.fight().present(boss, boss.settings().calmRange()).isEmpty()) {
            return false;
        }
        spot = DoomSpot.find(boss, settings.distance(), settings.height());
        if (spot == null) {
            return false;
        }
        DoomHands.restore(boss);
        yaw = boss.getYRot();
        warn();
        boss.play("doom_start", DoomFight.RAISE_TICKS);
        return true;
    }

    /**
     * The hole and its pull aren't saved. They come back with a new warning, and her hands as they
     * were.
     */
    @Override
    protected boolean resume(CompoundTag tag) {
        Vec3 ground = new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
        spot = new DoomSpot(ground.add(0, tag.getDouble("height"), 0), ground);
        hands.load(tag);
        yaw = tag.getFloat("yaw");
        warn();
        return true;
    }

    @Override
    protected void save(CompoundTag tag) {
        hands.save(tag);
        tag.putDouble("x", spot.ground().x);
        tag.putDouble("y", spot.ground().y);
        tag.putDouble("z", spot.ground().z);
        tag.putDouble("height", spot.at().y - spot.ground().y);
        tag.putFloat("yaw", yaw);
    }

    private void warn() {
        hers.doom().begins(this);
        // What still waits to strike goes with it.
        hers.lightning().drop();
        state = DoomFight.State.WARNING;
        warning = Math.max(1, ticks(settings.warningSeconds()));
        boss.hideBone(DoomHands.STAR, true);
        boss.loop(clip());
        DoomHands.place(boss, hands);
        cry(boss.position(), SoundEvents.BEACON_DEACTIVATE, 0.5F);
    }

    private void openHole() {
        state = DoomFight.State.CASTING;
        keepOpen();
        cry(spot.ground(), SoundEvents.END_PORTAL_SPAWN, 0.6F);
        // Now the beam can come.
        open();
        if (settings.killsAfterSeconds() > 0) {
            at(tick + ticks(settings.killsAfterSeconds()), this::killAll);
        }
    }

    /** The hole and its pull, made anew if something took them away. */
    private void keepOpen() {
        if (hole == null || hole.isRemoved() || hole.isCollapsing()) {
            hole = BlackHoles.open(level, spot.at(), look(), 0);
        }
        if (field == null || !field.isActive()) {
            field =
                    FieldTypes.get(FIELD)
                            .map(type -> ForceFields.start(level, spot.at(), type, boss, 72000))
                            .orElse(null);
            weaken();
        }
    }

    private boolean oneDown() {
        return hands.isDown(DoomHands.LEFT) || hands.isDown(DoomHands.RIGHT);
    }

    /** Its disk turned for who looks up at it from where they stand, between her and it. */
    private HoleLook look() {
        Vec3 home = boss.home() == null ? boss.position() : boss.home();
        Vec3 toward = new Vec3(home.x - spot.ground().x, 0, home.z - spot.ground().z);
        Vec3 viewer = spot.ground().add(toward.normalize().scale(24)).add(0, 2, 0);
        HoleLook look = HoleLook.DOOM.aimedAt(viewer.subtract(spot.at()), 8, 12);
        return oneDown() ? look.withUneven(1) : look;
    }

    private void weaken() {
        if (field != null) {
            field.setStrength(oneDown() ? settings.oneHandStrength() : 1);
        }
    }

    // Each tick

    @Override
    protected void act() {
        if (state == DoomFight.State.WARNING) {
            face(spot.ground());
            gather();
            if (--warning <= 0) {
                openHole();
            }
            return;
        }
        keepOpen();
        dust();
        // During a beam she looks where that goes.
        if (!hers.doom().isBeaming()) {
            face(spot.ground());
        }
    }

    /** She turns slowly to where she casts, and so do her hands. */
    void face(Vec3 to) {
        Vec3 way = to.subtract(boss.position());
        if (way.horizontalDistanceSqr() > 1) {
            float goal = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
            yaw = Mth.approachDegrees(yaw, goal, boss.kind().turnDegrees());
        }
        boss.setYRot(yaw);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
        boss.setXRot(0);
    }

    Vec3 ground() {
        return spot.ground();
    }

    /** Light bends toward the point where the hole will be. */
    private void gather() {
        Vec3 at = spot.at();
        for (int i = 0; i < 6; i++) {
            Vec3 from =
                    new Vec3(
                                    boss.getRandom().nextGaussian(),
                                    boss.getRandom().nextGaussian(),
                                    boss.getRandom().nextGaussian())
                            .normalize()
                            .scale(9);
            for (ServerPlayer player : level.players()) {
                level.sendParticles(
                        player,
                        ParticleTypes.END_ROD,
                        true,
                        at.x + from.x,
                        at.y + from.y,
                        at.z + from.z,
                        0,
                        -from.x,
                        -from.y,
                        -from.z,
                        0.07);
            }
        }
        if (warning % 10 == 0) {
            cry(spot.ground(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.5F);
        }
    }

    /**
     * What shows the pull's zones: thin streaks round every player that run the way it carries, the
     * faster the stronger, and a ring rising from the ground where the grasp begins. The center is
     * the hole itself.
     */
    private void dust() {
        if (field == null || boss.tickCount % 2 != 0) {
            return;
        }
        FieldMotion.Placed placed = new FieldMotion.Placed(field.type(), field.center());
        double grasp =
                field.type().zones().stream()
                        .filter(zone -> zone.holds() && zone.kills().isEmpty())
                        .mapToDouble(FieldType.Zone::radius)
                        .max()
                        .orElse(0);
        for (ServerPlayer player : level.players()) {
            for (int i = 0; i < 4; i++) {
                // Not right before their eyes.
                double angle = boss.getRandom().nextDouble() * Math.PI * 2;
                double out = 4 + boss.getRandom().nextDouble() * 9;
                Vec3 from =
                        player.position()
                                .add(
                                        Math.cos(angle) * out,
                                        0.2 + boss.getRandom().nextDouble(),
                                        Math.sin(angle) * out);
                Vec3 drift =
                        FieldMotion.pull(level, new AABB(from, from), placed, null)
                                .drift()
                                .scale(field.strength());
                if (drift.lengthSqr() > 1.0E-4) {
                    streak(level, player, from, drift.scale(0.6));
                }
            }
            if (grasp > 0 && boss.tickCount % 4 == 0) {
                for (int i = 0; i < 12; i++) {
                    double angle = boss.getRandom().nextDouble() * Math.PI * 2;
                    Vec3 at =
                            spot.ground()
                                    .add(Math.cos(angle) * grasp, 0.2, Math.sin(angle) * grasp);
                    streak(level, player, at, new Vec3(0, 0.05, 0));
                }
            }
        }
    }

    private static void streak(ServerLevel level, ServerPlayer to, Vec3 from, Vec3 speed) {
        level.sendParticles(
                to,
                ParticleTypes.REVERSE_PORTAL,
                false,
                from.x,
                from.y,
                from.z,
                0,
                speed.x,
                speed.y,
                speed.z,
                1);
    }

    // Her hands

    @Override
    protected void projectileHit(String part, Projectile projectile) {
        if (state == DoomFight.State.CASTING) {
            strike(hands.shotAt(part, projectile));
        }
    }

    @Override
    protected void bossHurt(@Nullable String part, DamageSource source, float lost) {
        if (state == DoomFight.State.CASTING) {
            strike(hands.struckAt(part, source));
        }
    }

    /** One hit on a raised hand, or none if it isn't one. */
    void strike(int side) {
        if (side == Targets.NONE || hands.isDown(side)) {
            return;
        }
        hands.hit(side);
        DoomHands.show(boss, side, DoomHands.stage(hands.hits(side), hands.needed()));
        BossPart hand = boss.part(DoomHands.part(side));
        Vec3 at = hand == null ? boss.position() : hand.position().add(0, 3, 0);
        cry(at, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.5F + 0.15F * hands.hits(side));
        if (hands.isDown(side)) {
            fall(side, at);
        } else if (!hers.doom().isBeaming()) {
            boss.play(
                    (oneDown() ? "doom_last_hit_" : "doom_hit_") + DoomHands.SIDES[side],
                    DoomFight.HIT_TICKS);
        }
    }

    private void fall(int side, Vec3 at) {
        cry(at, SoundEvents.GLASS_BREAK, 0.5F);
        cry(at, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 0.6F);
        if (hands.allDown()) {
            collapse(side);
            return;
        }
        // Her face stays open for a beam that isn't over.
        boolean beaming = hers.doom().isBeaming();
        boss.play(
                "doom_down_" + DoomHands.SIDES[side] + (beaming ? "_beam" : ""),
                DoomFight.DOWN_TICKS);
        boss.loop(clip() + (beaming ? "_beam_wait" : ""));
        DoomHands.place(boss, hands);
        weaken();
        if (hole != null) {
            hole.setLook(look());
        }
    }

    /** Both are down: the hole collapses and she falls into her weak state. */
    private void collapse(int last) {
        broken = true;
        finishNow();
        boss.play("doom_broken_" + DoomHands.SIDES[last], DoomFight.BROKEN_TICKS);
        boss.loop("bowed");
        boss.expose();
    }

    /** The name of the loop that fits her hands. */
    String clip() {
        if (hands.isDown(DoomHands.LEFT)) {
            return "doom_limp_left";
        }
        return hands.isDown(DoomHands.RIGHT) ? "doom_limp_right" : "doom";
    }

    // Ending

    /** Her hands were not brought down in time. */
    private void killAll() {
        for (ServerPlayer player : CelophaneFight.fighters(boss)) {
            player.hurt(DoomDeath.source(player), Float.MAX_VALUE);
        }
        finish();
    }

    /** As if it had not been. */
    void stop() {
        breakOff();
    }

    @Override
    protected void ended(Ending ending) {
        if (state == DoomFight.State.IDLE) {
            // It found no place to begin.
            return;
        }
        state = DoomFight.State.IDLE;
        if (field != null) {
            field.end();
            field = null;
        }
        if (hole != null) {
            if (ending == Ending.UNLOADED) {
                takeAway(ending, hole::discard);
            } else {
                hole.collapse();
            }
            hole = null;
        }
        // Then she herself has been reset already, or is saved as she is.
        if (ending == Ending.GAVE_UP || ending == Ending.UNLOADED) {
            return;
        }
        DoomHands.release(boss);
        if (!broken) {
            boss.loop("");
            DoomHands.restore(boss);
        }
    }

    /** Heard in all the arena. */
    private void cry(Vec3 at, SoundEvent sound, float pitch) {
        sound(at, sound, 6, pitch);
    }
}
