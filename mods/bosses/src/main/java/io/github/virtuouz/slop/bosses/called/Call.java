package io.github.virtuouz.slop.bosses.called;

import io.github.virtuouz.slop.bosses.attack.Terrain;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Footing;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One call of a boss: its portal, if it has one, and wave after wave. It goes on by itself when the
 * attack that began it is long over.
 */
final class Call {
    private static final int TRIES = 32;
    // Out of a portal they come quickly, as that has been announced.
    private static final int OUT_TICKS = 12;
    private static final double FREE_OF_PLAYERS = 3;

    private final Calls calls;
    private final CallSettings settings;
    private final Map<CreatureType, Integer> kinds;
    @Nullable private CalledPortal portal;
    private int next;
    private int wave;
    private boolean over;

    private Call(Calls calls, CallSettings settings, Map<CreatureType, Integer> kinds) {
        this.calls = calls;
        this.settings = settings;
        this.kinds = kinds;
    }

    Calls calls() {
        return calls;
    }

    CallSettings settings() {
        return settings;
    }

    /** No more come. Those that are there may still be. */
    boolean isOver() {
        return over;
    }

    @Nullable
    CalledPortal portal() {
        return portal;
    }

    /** Null if one of its creatures can't be called. */
    @Nullable
    static Call of(Calls calls, CallSettings settings) {
        Map<CreatureType, Integer> kinds = new LinkedHashMap<>();
        for (var entry : settings.creatures().entrySet()) {
            CreatureType kind = CreatureTypes.get(entry.getKey());
            if (kind == null) {
                calls.missing(entry.getKey());
                return null;
            }
            if (entry.getValue() > 0) {
                kinds.put(kind, entry.getValue());
            }
        }
        return new Call(calls, settings, kinds);
    }

    /**
     * @param at for the portal, if there is one
     */
    void begin(@Nullable Vec3 at) {
        if (at == null) {
            return;
        }
        Boss boss = calls.boss();
        CallSettings.Portal numbers = settings.portal();
        double more = numbers.healthPerPlayer() / 100 * (calls.players() - 1);
        portal = CalledMobs.portal().create(boss.level());
        portal.belongTo(
                this,
                CalledMobs.PORTAL,
                numbers.rim(),
                numbers.width(),
                numbers.height(),
                Math.min(1024, numbers.health() * (1 + more)));
        // It opens towards whom it is for.
        ServerPlayer first = calls.prey().stream().findFirst().orElse(null);
        Vec3 to = (first == null ? boss : first).position().subtract(at);
        portal.moveTo(at.x, at.y, at.z, yaw(to), 0);
        portal.setYBodyRot(portal.getYRot());
        portal.setYHeadRot(portal.getYRot());
        portal.open(ticks(settings.warnSeconds()));
        boss.level().addFreshEntity(portal);
    }

    private static float yaw(Vec3 way) {
        return (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    void tick() {
        if (over) {
            return;
        }
        if (portal != null) {
            if (portal.isRemoved() || portal.isGoing()) {
                over = true;
                if (portal.isBroken() && settings.portal().takesThemAlong()) {
                    calls.sendAway(this);
                }
                return;
            }
            if (!portal.isOpen()) {
                return;
            }
        }
        // With nobody there a wave waits.
        if (--next > 0 || calls.prey().isEmpty()) {
            return;
        }
        next = ticks(settings.waves().seconds());
        come();
        wave++;
        if (settings.waves().count() > 0 && wave >= settings.waves().count()) {
            end();
        }
    }

    /** No more come. */
    void end() {
        over = true;
        if (portal != null) {
            portal.close();
        }
    }

    private void come() {
        int players = calls.players();
        int room =
                Math.min(
                        settings.waves().room(players) - calls.count(this),
                        Calls.MOST - calls.count());
        // One of each in turn, so that too little room doesn't leave out a whole kind.
        List<CreatureType> coming = new ArrayList<>();
        for (int round = 0; round < Calls.MOST; round++) {
            for (var kind : kinds.entrySet()) {
                if (round < settings.waves().size(kind.getValue(), wave, players)) {
                    coming.add(kind.getKey());
                }
            }
        }
        List<ServerPlayer> prey = calls.prey();
        for (int i = 0; i < Math.min(room, coming.size()); i++) {
            CreatureType kind = coming.get(i);
            Vec3 at =
                    switch (settings.from()) {
                        case PORTAL -> outOfPortal(kind);
                        case GROUND -> onGround(calls.boss().position(), kind);
                        case AROUND_PLAYERS -> onGround(prey.get(i % prey.size()).position(), kind);
                    };
            if (at != null) {
                add(kind, at);
            }
        }
    }

    private void add(CreatureType kind, Vec3 at) {
        CalledCreature creature = CalledMobs.creature().create(calls.boss().level());
        boolean out = settings.from() == CallSettings.From.PORTAL;
        creature.begin(this, kind, out ? OUT_TICKS : ticks(settings.warnSeconds()));
        float yaw = out ? portal.getYRot() : calls.boss().getRandom().nextFloat() * 360;
        creature.moveTo(at.x, at.y, at.z, yaw, 0);
        creature.setYBodyRot(yaw);
        creature.setYHeadRot(yaw);
        calls.add(creature);
        calls.boss().level().addFreshEntity(creature);
    }

    // Places

    private Vec3 outOfPortal(CreatureType kind) {
        Vec3 front = Vec3.directionFromRotation(0, portal.getYRot());
        double side =
                (calls.boss().getRandom().nextDouble() - 0.5)
                        * Math.max(0, portal.getBbWidth() - kind.width());
        Vec3 at = portal.position().add(-front.z * side, 0.1, front.x * side);
        Vec3 ahead = at.add(front.scale(0.8));
        return isFree(ahead, kind.width(), kind.height()) ? ahead : at;
    }

    /** Null if there is none. */
    @Nullable
    private Vec3 onGround(Vec3 middle, CreatureType kind) {
        for (int i = 0; i < TRIES; i++) {
            Vec3 at = somewhere(middle);
            if (at != null && isFree(at, kind.width(), kind.height())) {
                return at;
            }
        }
        return null;
    }

    /**
     * Where its portal can stand: on firm ground, in sight of the boss and not on top of a player.
     * Null if there is no such place.
     */
    @Nullable
    Vec3 portalPlace() {
        Boss boss = calls.boss();
        CallSettings.Portal numbers = settings.portal();
        for (int i = 0; i < TRIES; i++) {
            Vec3 at = somewhere(boss.position());
            if (at != null
                    && isFree(at, numbers.width(), numbers.height())
                    && Footing.firm(boss.level(), at, numbers.width() / 2)
                    && inSight(boss, at.add(0, numbers.height() / 2, 0))
                    && boss.level().getNearestPlayer(at.x, at.y, at.z, FREE_OF_PLAYERS, false)
                            == null) {
                return at;
            }
        }
        return null;
    }

    private static boolean inSight(Boss boss, Vec3 at) {
        ClipContext way =
                new ClipContext(
                        boss.getEyePosition(),
                        at,
                        ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE,
                        boss);
        return boss.level().clip(way).getType() == HitResult.Type.MISS;
    }

    @Nullable
    private Vec3 somewhere(Vec3 middle) {
        var random = calls.boss().getRandom();
        double angle = random.nextDouble() * Math.PI * 2;
        double far = Mth.lerp(random.nextDouble(), settings.nearest(), settings.farthest());
        double x = middle.x + Math.cos(angle) * far;
        double z = middle.z + Math.sin(angle) * far;
        double y = Terrain.height(calls.boss().level(), x, z, middle.y, 3, 6);
        return Double.isNaN(y) ? null : new Vec3(x, y, z);
    }

    private boolean isFree(Vec3 at, float width, float height) {
        ServerLevel level = (ServerLevel) calls.boss().level();
        AABB box =
                new AABB(
                        at.x - width / 2,
                        at.y + 0.01,
                        at.z - width / 2,
                        at.x + width / 2,
                        at.y + height,
                        at.z + width / 2);
        return level.getFluidState(BlockPos.containing(at.x, at.y - 0.1, at.z)).isEmpty()
                && level.noBlockCollision(null, box);
    }
}
