package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.field.FieldMotion;
import io.github.virtuouz.slop.bosses.field.FieldType;
import io.github.virtuouz.slop.bosses.field.FieldTypes;
import io.github.virtuouz.slop.bosses.field.ForceField;
import io.github.virtuouz.slop.bosses.field.ForceFields;
import io.github.virtuouz.slop.bosses.hole.BlackHole;
import io.github.virtuouz.slop.bosses.hole.BlackHoles;
import io.github.virtuouz.slop.bosses.hole.HoleLook;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** One hole, kept open by her own hands or by the two that come out of the ground. */
final class DoomCast {
    interface Hands {
        int hits(int side);

        boolean isDown(int side);

        void strike(int side);

        void stop();

        /** The pose to return to after a beam, empty for standing. */
        String clip();
    }

    private static final ResourceLocation FIELD = SlopBosses.id("doom");

    final Hands hands;
    final DoomSpot spot;
    private final Boss boss;
    private final ServerLevel level;
    private final double oneHandStrength;
    private final int growthTicks;
    DoomFight.State state = DoomFight.State.WARNING;
    float yaw;
    @Nullable ForceField field;
    @Nullable BlackHole hole;
    private long opened;
    private long weakened = -1;

    DoomCast(Boss boss, Hands hands, DoomSpot spot, double oneHandStrength, int growthTicks) {
        this.boss = boss;
        this.hands = hands;
        this.spot = spot;
        this.oneHandStrength = oneHandStrength;
        this.growthTicks = growthTicks;
        level = (ServerLevel) boss.level();
        yaw = boss.getYRot();
        CelophaneFight hers = (CelophaneFight) boss.behavior();
        hers.doom().begins(this);
        hers.lightning().drop();
    }

    void open() {
        state = DoomFight.State.CASTING;
        opened = level.getGameTime();
        keepOpen();
        Vec3 at = spot.ground();
        level.playSound(
                null, at.x, at.y, at.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 6, 0.6F);
    }

    void tick() {
        keepOpen();
        dust();
        if (!((CelophaneFight) boss.behavior()).doom().isBeaming()) {
            face(spot.ground());
        }
    }

    boolean oneDown() {
        return hands.isDown(DoomHands.LEFT) || hands.isDown(DoomHands.RIGHT);
    }

    void lostHand() {
        weakened = level.getGameTime();
        weaken();
        if (hole != null) {
            hole.setLook(look());
            grow();
        }
    }

    private void grow() {
        if (growthTicks > 0 && hole != null) {
            hole.grow(opened, growthTicks, weakened);
        }
    }

    /** The ground hands have to be reachable even from directly under the hole. */
    static FieldType aboveGround(FieldType type) {
        var zones =
                type.zones().stream()
                        .map(zone ->
                                zone.holds() && zone.shape() == FieldType.Shape.COLUMN
                                        ? new FieldType.Zone(
                                                zone.radius(),
                                                FieldType.Shape.SPHERE,
                                                zone.strength(),
                                                zone.swirl(),
                                                zone.control(),
                                                zone.flat(),
                                                zone.direction(),
                                                zone.kills())
                                        : zone)
                        .toList();
        return new FieldType(type.duration(), zones, type.affects(), type.escapes(), type.cover());
    }

    /** The hole and its pull, made anew if something took them away. */
    private void keepOpen() {
        if (hole == null || hole.isRemoved() || hole.isCollapsing()) {
            hole = BlackHoles.open(level, spot.at(), look(), 0);
            grow();
        }
        if (field == null || !field.isActive()) {
            field =
                    FieldTypes.get(FIELD)
                            .map(type -> growthTicks > 0 ? aboveGround(type) : type)
                            .map(type -> ForceFields.start(level, spot.at(), type, boss, 72000))
                            .orElse(null);
            weaken();
        }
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
            field.setStrength(oneDown() ? oneHandStrength : 1);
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
            if (grasp > 0 && growthTicks == 0 && boss.tickCount % 4 == 0) {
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

    void killAll() {
        for (ServerPlayer player : CelophaneFight.fighters(boss)) {
            player.hurt(DoomDeath.source(player), Float.MAX_VALUE);
        }
    }

    void end(Ending ending) {
        state = DoomFight.State.IDLE;
        if (field != null) {
            field.end();
            field = null;
        }
        if (hole != null) {
            if (ending == Ending.UNLOADED) {
                hole.discard();
            } else {
                hole.collapse();
            }
            hole = null;
        }
    }
}
