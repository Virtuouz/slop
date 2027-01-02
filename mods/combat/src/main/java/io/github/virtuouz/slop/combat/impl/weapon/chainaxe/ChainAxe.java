package io.github.virtuouz.slop.combat.impl.weapon.chainaxe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.weapon.*;
import io.github.virtuouz.slop.core.api.combat.EnemyHitboxes;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** The head is the only source of a new anchor. A pressed key can never supply a target. */
public final class ChainAxe implements WeaponRule {
    public interface View {
        void register();
    }

    public ChainAxe() {
        if (net.fabricmc.loader.api.FabricLoader.getInstance().getEnvironmentType()
                == net.fabricmc.api.EnvType.CLIENT)
            ServiceLoader.load(View.class, View.class.getClassLoader()).forEach(View::register);
    }

    private record Settings(double reach, double damage, double largeBite, int hold) {}

    private final WeaponSettings<Settings> settings =
            new WeaponSettings<>(
                    kind(),
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Codec.doubleRange(1, 8)
                                                    .fieldOf("reach")
                                                    .forGetter(Settings::reach),
                                            Codec.doubleRange(1, 50)
                                                    .fieldOf("damage")
                                                    .forGetter(Settings::damage),
                                            Codec.doubleRange(1, 2)
                                                    .fieldOf("large_bite")
                                                    .forGetter(Settings::largeBite),
                                            Codec.intRange(1, 60)
                                                    .fieldOf("hold")
                                                    .forGetter(Settings::hold))
                                    .apply(i, Settings::new)));

    public String kind() {
        return "slop_combat:chain_axe";
    }

    private enum Phase {
        READY,
        THROWN,
        BITTEN,
        PULL,
        HANG,
        SWING,
        FREE,
        FALLING
    }

    private static final class Ride {
        WeaponSession session;
        Phase phase = Phase.READY;
        Head head;
        Tether tether;
        LivingEntity victim;
        Entity box;
        Vec3 offset;
        Vec3 aim, start, previous, owner, destination;
        int launch, bite, push, links, impact, springUntil = -1, lastPress = -100;
        double scale = 1;
        boolean rushed, large, committed, boots, killed, chop;
        String next;
        Steering keys = Steering.NONE;
    }

    // A fresh main attack can start between two victims. Remember the first
    // target across casts until the player pauses or puts away this axe.
    private final Map<WeaponSession, Crowd> crowds = new WeakHashMap<>();
    private final Map<UUID, Ride> rides = new HashMap<>();

    private static int now(ServerPlayer player) {
        return player.server.getTickCount();
    }

    private void clear(ServerPlayer player) {
        var r = rides.remove(player.getUUID());
        if (r == null) return;
        if (r.tether != null) Tether.clear(player);
        if (r.head != null) r.head.release();
        Cables.span(player, 0, Vec3.ZERO, Vec3.ZERO, 0);
    }

    @Override
    public void over(ServerPlayer player, Run run) {
        clear(player);
    }

    @Override
    public float incoming(ServerPlayer player, DamageSource source, float loss) {
        if (loss > 0) clear(player);
        return loss;
    }

    @Override
    public void entered(ServerPlayer p, Run run) {
        switch (run.node()) {
            case "main", "release" -> {
                clear(p);
                Ride r = new Ride();
                r.session = WeaponSession.of(p);
                r.committed = run.node().equals("release");
                rides.put(p.getUUID(), r);
            }
            case "chop" -> {
                var r = rides.get(p.getUUID());
                if (r != null) r.chop = true;
            }
            case "returning" -> clear(p);
        }
    }

    @Override
    public Choice choose(ServerPlayer p, Run run, Steering keys) {
        Ride r = rides.get(p.getUUID());
        if (r != null) r.keys = keys;
        return null;
    }

    @Override
    public void pressed(ServerPlayer p, Run run, PressResult result) {
        Ride r = rides.get(p.getUUID());
        if (r == null || run == null) return;
        int t = now(p);
        int interval = t - r.lastPress;
        r.lastPress = t;
        if (result == PressResult.DISCARDED || interval < 5) {
            if (r.phase == Phase.READY) r.rushed = true;
            return;
        }
        if (r.next != null) return;
        switch (r.phase) {
            case THROWN, BITTEN -> r.committed = true;
            case PULL -> {
                // One tick to meet the chest. A longer lead is wasted.
                if (!r.large) r.springUntil = t + 1;
            }
            case HANG -> {
                if (r.large
                        && !p.isShiftKeyDown()
                        && r.keys.along() != io.github.virtuouz.slop.combat.api.StepWay.BACK)
                    r.next = "chop";
                else kick(p, r);
            }
            case FREE -> {
                if (t - r.push <= 10) r.next = "cast";
            }
            case FALLING -> {
                if (!p.onGround() && t - r.push <= 14 && t - r.launch >= 4) r.next = "retry";
            }
            default -> {}
        }
    }

    @Override
    public String redirect(ServerPlayer p, Run run) {
        var r = rides.get(p.getUUID());
        if (r == null) return null;
        String result = r.next;
        // A real tap releases on the tick after the press. Finish that queue
        // before switching clips, or release occupies the new clip’s next input.
        if (("kick".equals(result) || "spring".equals(result) || "chop".equals(result))
                && now(p) <= r.lastPress + 1) return null;
        r.next = null;
        return result;
    }

    private void strike(ServerPlayer p, Ride r, double factor, double points) {
        if (r.killed || !r.victim.isAlive()) return;
        if (!r.large) points = Math.min(3, points);
        if (r.box != null) {
            if (EnemyHitboxes.owner(r.box) == r.victim
                    && Targets.sweptUp(p, r.box)
                    && r.box.hurt(
                            p.damageSources().playerAttack(p),
                            (float) (settings.get(p).damage * factor * r.scale))
                    && r.victim instanceof Mob mob) Stagger.add(mob, p, points);
            return;
        }
        var part = new LivePass.Part("axe", 1, .01, factor, 1);
        new LivePass.Hit(r.victim, part, r.destination, 1)
                .apply(p, settings.get(p).damage * r.scale, points);
    }

    private void kick(ServerPlayer p, Ride r) {
        if (r.phase != Phase.HANG || r.victim instanceof Player) return;
        Vec3 normal = p.position().subtract(r.destination).multiply(1, 0, 1).normalize();
        strike(p, r, p.isShiftKeyDown() ? 2 : 1.45, 20);
        if (!r.large && !WeaponSession.fixed(r.victim)) {
            // Transfer the boot stroke on the contact tick, before the next melee check.
            // The remaining impulse carries the victim out to about one block.
            r.victim.move(MoverType.SELF, normal.scale(-.66));
            r.victim.push(-normal.x * .16, .09, -normal.z * .16);
            r.victim.hurtMarked = true;
        }
        r.head.release();
        r.head.show(0, 0);
        r.head = null;
        r.victim = null;
        r.push = now(p);
        r.phase = Phase.FREE;
        // Back is relative to the player's look, even when the boss steps past the pin.
        if (r.large && r.keys.along() == io.github.virtuouz.slop.combat.api.StepWay.BACK)
            normal = p.getLookAngle().multiply(-1, 0, -1).normalize();
        double side =
                switch (r.keys.across()) {
                    case LEFT -> .13;
                    case RIGHT -> -.13;
                    default -> 0;
                };
        p.setDeltaMovement(
                normal.scale(r.large ? .19 : .09).add(-normal.z * side, .42, normal.x * side));
        p.hurtMarked = true;
        r.next = r.large ? "kick" : "spring";
    }

    private void cast(ServerPlayer p, Ride r) {
        r.launch = now(p);
        r.start = p.getEyePosition();
        r.aim = p.getLookAngle().normalize();
        r.box = null;
        r.head = new Head(p, r.start);
        r.phase = Phase.THROWN;
        r.killed = r.boots = false;
    }

    private void advance(ServerPlayer p, Ride r) {
        int elapsed = now(p) - r.launch + 1;
        Vec3 point = r.start.add(r.aim.scale(settings.get(p).reach * Math.min(1, elapsed / 4.0)));
        // Head covers living bodies and blocks. Compare nonliving parts against
        // that same clipped segment before committing a hook.
        Vec3 from = r.head.position();
        var c = Head.trace(p, from, point, 0);
        for (Entity part :
                p.level()
                        .getEntities(
                                p, new AABB(from, c.point()).inflate(.001), EnemyHitboxes::is)) {
            if (!(EnemyHitboxes.owner(part) instanceof LivingEntity body)
                    || body == part
                    || !Targets.sweptUp(p, part)
                    || !EnemyHitboxes.canLock(part)) continue;
            var bounds = part.getBoundingBox();
            Vec3 hit = bounds.contains(from) ? from : bounds.clip(from, point).orElse(null);
            if (hit == null || hit.distanceToSqr(from) >= c.point().distanceToSqr(from)) continue;
            r.box = part;
            r.offset =
                    new Vec3(
                            (hit.x - bounds.minX) / bounds.getXsize(),
                            (hit.y - bounds.minY) / bounds.getYsize(),
                            (hit.z - bounds.minZ) / bounds.getZsize());
            c = new Head.Contact(hit, body, null);
        }
        if (r.box == null) c = r.head.advance(point, 0, true);
        else r.head = new Head(p, c.point());
        if (c.body() != null && !p.isAlliedTo(c.body())) {
            r.victim = c.body();
            r.previous = r.victim.position();
            r.destination = c.point();
            r.large = r.victim.getBbHeight() > 2.6 && !(r.victim instanceof Player);
            r.bite = now(p);
            r.links++;
            r.scale =
                    r.large
                            ? 1 + .1 * (r.links - 1)
                            : crowds.computeIfAbsent(r.session, unused -> new Crowd())
                                    .bite(r.victim.getUUID(), now(p));
            // Give the head room to build speed. A point-blank throw has little leverage.
            double flight = Math.clamp((r.start.distanceTo(c.point()) - 1.8) / 1.2, 0, 1);
            double force =
                    r.large ? settings.get(p).largeBite * (1.21 + flight) : .68 + .51 * flight;
            strike(p, r, r.rushed ? .46 : force, 12);
            r.rushed = false;
            r.killed = !r.victim.isAlive();
            r.phase = Phase.BITTEN;
        } else if (c.block() != null && r.head.attached()) {
            r.links = 0;
            r.victim = null;
            r.large = false;
            r.destination = c.point();
            r.bite = now(p);
            r.phase = Phase.BITTEN;
        } else if (c.hit() || elapsed >= 4) {
            r.head.release();
            r.links = 0;
            r.phase = Phase.FALLING;
            r.next = r.push == 0 || c.hit() ? "returning" : "fall";
        }
    }

    private boolean swing(ServerPlayer p, Ride r) {
        double reach = settings.get(p).reach;
        double radius = p.getEyePosition().distanceTo(r.destination);
        if (r.tether == null) {
            if (radius < .68) return false;
            var line = new Winch.Line(Math.min(radius, reach), reach, .15);
            r.tether = new Tether(p.level().getGameTime(), r.destination, r.destination, line);
            r.phase = Phase.SWING;
            r.next = "brace";
        } else if (Tether.of(p) == null) {
            // Jump releases the shared predictor. Keep its tangential velocity.
            r.tether = null;
            r.head.release();
            r.head.show(0, 0);
            r.head = null;
            r.victim = null;
            r.phase = Phase.FREE;
            r.push = now(p);
            r.next = "kick";
            return true;
        } else if (!r.destination.equals(r.tether.pin())) {
            r.tether = new Tether(r.tether.start(), r.destination, r.destination, r.tether.line());
        }
        if (r.tether.blocked(p)
                || !r.tether
                        .line()
                        .valid(
                                radius,
                                r.owner.distanceTo(p.position()),
                                (int) (p.level().getGameTime() - r.tether.start()))) return false;
        if (Tether.of(p) != r.tether) r.tether.sync(p);
        return true;
    }

    // Only a rider still bearing weight on the same bite can be struck.
    // Keep the mob's ordinary AI and its current attack running throughout.
    private void answer(ServerPlayer p, Ride r) {
        if (!(r.victim instanceof Mob mob) || mob.isNoAi() || !mob.canAttack(p)) return;
        int held = now(p) - r.impact;
        if (held == 0 && mob.getTarget() == null) mob.setTarget(p);
        if (held == 16 || held == 24) {
            mob.getLookControl().setLookAt(p, 30, 30);
            mob.swing(InteractionHand.MAIN_HAND, true);
            mob.playSound(SoundEvents.CHAIN_HIT, 1.4f, held == 16 ? .65f : 1.15f);
        }
        if (held == 32 && p.getBoundingBox().getCenter().distanceTo(r.destination) < 1) {
            mob.swing(InteractionHand.MAIN_HAND, true);
            if (mob.getAttribute(Attributes.ATTACK_DAMAGE) != null) mob.doHurtTarget(p);
            else p.hurt(mob.damageSources().mobAttack(mob), 4);
        }
    }

    private boolean follow(ServerPlayer p, Ride r) {
        if (now(p) - r.bite >= settings.get(p).hold) return false;
        if (r.victim == null) {
            if (!r.head.attached()) return false;
            return !r.committed || swing(p, r);
        }
        if (!r.killed && !(r.victim instanceof Player)) {
            if (!r.victim.isAlive() || r.previous.distanceTo(r.victim.position()) > 2.5)
                return false;
            if (r.box != null) {
                if (EnemyHitboxes.owner(r.box) != r.victim || !EnemyHitboxes.canLock(r.box))
                    return false;
                var b = r.box.getBoundingBox();
                var contact =
                        new Vec3(b.minX, b.minY, b.minZ)
                                .add(r.offset.multiply(b.getXsize(), b.getYsize(), b.getZsize()));
                if (contact.distanceTo(r.destination) > 2.5) return false;
                r.head = new Head(p, contact);
            } else if (!r.head.attached()) return false;
            r.previous = r.victim.position();
            r.destination = r.head.position();
        }
        if (p.getEyePosition().distanceTo(r.destination) > settings.get(p).reach + 1) return false;
        var wall =
                p.level()
                        .clip(
                                new ClipContext(
                                        p.getEyePosition(),
                                        r.destination,
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        p));
        if (wall.getType() == HitResult.Type.BLOCK) return false;
        if (r.phase == Phase.BITTEN) {
            if (!r.committed || now(p) - r.bite < (r.push == 0 ? 4 : 1)) return true;
            if (r.large && r.keys.across() != Steering.NONE.across()) return swing(p, r);
            r.phase = Phase.PULL;
            r.next = r.large ? "climb" : "pull";
        }
        if (r.phase == Phase.SWING) return swing(p, r);
        Vec3 before = p.position();
        if (!r.head.tow(.44, r.large ? .46 : 1.18)) return false;
        if (!before.equals(p.position())) {
            p.connection.resetPosition();
            p.setDeltaMovement(p.position().subtract(before));
            p.hurtMarked = true;
        }
        if (r.phase == Phase.PULL
                && now(p) - r.bite >= (r.large ? 9 : r.push == 0 ? 8 : 4)
                && p.getBoundingBox().getCenter().distanceTo(r.destination)
                        < (r.large ? .81 : 1.37)) {
            r.phase = Phase.HANG;
            r.impact = now(p);
            if (r.victim instanceof Player || r.killed) return false;
        }
        if (r.phase == Phase.HANG && r.large) {
            answer(p, r);
            if (rides.get(p.getUUID()) != r) return false;
        }
        if (r.phase == Phase.HANG && !r.large) {
            if (!r.boots && now(p) - r.bite >= 10) {
                r.boots = true;
                strike(p, r, .55, 20);
            }
            if (now(p) <= r.springUntil) {
                kick(p, r);
                return true;
            }
            if (now(p) - r.impact >= 10) return false;
        }
        return true;
    }

    @Override
    public void tick(ServerPlayer p, Run run) {
        Ride r = rides.get(p.getUUID());
        if (r == null) return;
        if (!r.session.active()
                || p.isInWater()
                || r.owner != null && r.owner.distanceTo(p.position()) > 3) {
            clear(p);
            return;
        }
        if (r.owner == null) r.owner = p.position();
        double age = run.tick(now(p));
        int wind =
                switch (run.node()) {
                    case "main" -> 13;
                    case "release" -> 15;
                    case "cast" -> 6;
                    case "retry" -> 2;
                    default -> -1;
                };
        if (wind >= 0
                && age >= wind
                && (r.phase == Phase.READY
                        || r.phase == Phase.FREE
                        || r.phase == Phase.FALLING && run.node().equals("retry"))) {
            if (r.push != 0 && now(p) - r.push > 16) {
                clear(p);
                return;
            }
            cast(p, r);
        }
        switch (r.phase) {
            case THROWN -> advance(p, r);
            case BITTEN, PULL, HANG, SWING -> {
                if (!follow(p, r)) {
                    r.next = "returning";
                    return;
                }
                if (r.phase == Phase.SWING && r.next == null && age >= run.part().ticks() - 2)
                    r.next = run.node().equals("brace") ? "rest" : "brace";
                if (r.phase == Phase.HANG && r.large) {
                    if (r.chop && age >= 10) {
                        r.chop = false;
                        strike(p, r, 1.25, 20);
                    }
                    if (r.next == null && age >= run.part().ticks() - 2)
                        r.next = run.node().equals("brace") ? "rest" : "brace";
                }
            }
            case FALLING -> {
                int left = 12 - (now(p) - r.launch);
                r.head.recall(Math.max(1, left));
                if (left <= 1) {
                    r.head.show(0, 0);
                    r.next = "returning";
                    return;
                }
            }
            case FREE -> {
                if (now(p) - r.push > 16) r.next = "fall";
            }
            default -> {}
        }
        r.owner = p.position();
        if (r.head != null) {
            Vec3 hand =
                    run.track("wrist_r") == null
                            ? null
                            : run.world(
                                    "wrist_r",
                                    Vec3.ZERO,
                                    new Stand(p.position(), p.getYRot(), p.getXRot()),
                                    now(p));
            if (hand == null) hand = p.getRopeHoldPosition(1);
            Cables.socket(
                    p,
                    0,
                    "wrist_r",
                    hand,
                    r.head.position(),
                    (float) Math.max(.05, .82 * hand.distanceTo(r.head.position()) - .22));
        }
    }
}
