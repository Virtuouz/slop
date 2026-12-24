package io.github.virtuouz.slop.mobaffixes.body;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.HitProxy;
import io.github.virtuouz.slop.mobaffixes.mob.MobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.Sizes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Which mobs have a body of parts, and the parts themselves. They are interaction entities, so that
 * players without the mod can hit them. Every hit on one goes to its mob, once. They are never
 * saved: a mob gets them on its first tick, and loses them when it dies or unloads.
 */
public final class Bodies {
    private static final AttachmentType<Body> BODY =
            AttachmentRegistry.create(SlopMobAffixes.id("body"));
    private static final AttachmentType<Mob> PART_OF =
            AttachmentRegistry.create(SlopMobAffixes.id("part_of"));

    // At most this often, while it changes.
    private static final int TELL_TICKS = 2;

    // By title. Only the Nether Star tier: Netherite keeps walking.
    private static final Map<Keyword, Supplier<Body>> KINDS =
            Map.of(
                    Keywords.ARCHSUMMONER, Hover::new,
                    Keywords.SILK_TYRANT, Stilts::new,
                    Keywords.GRAVELORD, Centipede::new,
                    Keywords.BONE_SOVEREIGN, Leviathan::new);

    // Parts of mobs that unloaded. Removing them right then would upset the unloading.
    private static final List<Interaction> ORPHANS = new ArrayList<>();
    // The part a player's blow landed on, while it is passed on.
    @Nullable private static Entity struck;

    private Bodies() {}

    public static void register() {
        PayloadTypeRegistry.playS2C().register(BodyPose.TYPE, BodyPose.CODEC);
        EntityTrackingEvents.START_TRACKING.register((entity, player) -> {
            if (entity instanceof Mob mob
                    && mob.getAttached(BODY) instanceof Body body
                    && body.told != null
                    && ServerPlayNetworking.canSend(player, BodyPose.TYPE)) {
                ServerPlayNetworking.send(player, body.told);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            ORPHANS.forEach(Entity::discard);
            ORPHANS.clear();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> ORPHANS.clear());
    }

    /** Called every tick for loaded mobs with a tier. */
    public static void tick(Mob mob) {
        Body body = mob.getAttached(BODY);
        if (!fits(mob)) {
            if (body != null) {
                remove(mob);
            }
            return;
        }
        if (body == null) {
            Supplier<Body> kind = kind(mob);
            if (kind == null) {
                return;
            }
            body = give(mob, kind.get());
        }
        boolean changed = body.tick(mob);
        boolean moved =
                !mob.position().equals(body.placedAt)
                        || mob.yBodyRot != body.placedYaw
                        || body.parts.stream().anyMatch(Entity::isRemoved);
        if (changed || moved) {
            place(mob, body);
            body.untold = true;
        }
        if (body.untold && mob.tickCount % TELL_TICKS == 0) {
            tell(mob, body);
        }
    }

    /** Sends how it lies to those who see it and have the mod. */
    private static void tell(Mob mob, Body body) {
        body.untold = false;
        BodyPose pose = pose(mob, body);
        // A body of hit parts only has nothing for a model.
        if (pose.equals(body.told)
                || body.told == null
                        && pose.sink() == 0
                        && pose.drop() == 0
                        && pose.path().isEmpty()) {
            return;
        }
        body.told = pose;
        for (ServerPlayer player : PlayerLookup.tracking(mob)) {
            if (ServerPlayNetworking.canSend(player, BodyPose.TYPE)) {
                ServerPlayNetworking.send(player, pose);
            }
        }
    }

    private static BodyPose pose(Mob mob, Body body) {
        return new BodyPose(mob.getId(), body.sink(), body.drop(), body.path(mob));
    }

    /** Gives a mob this body, in place of any it had. For the kinds here and for tests. */
    public static Body give(Mob mob, Body body) {
        remove(mob);
        mob.setAttached(BODY, body);
        body.attach(mob);
        return body;
    }

    /** Takes the body and its parts away at once. */
    public static void remove(Mob mob) {
        Body body = mob.removeAttached(BODY);
        if (body != null) {
            body.detach(mob);
            body.parts.forEach(Entity::discard);
        }
    }

    /** For a mob that is being unloaded. Its parts go at the end of the tick. */
    public static void unload(Mob mob) {
        Body body = mob.removeAttached(BODY);
        if (body != null) {
            body.detach(mob);
            ORPHANS.addAll(body.parts);
        }
    }

    @Nullable
    public static Body of(Mob mob) {
        return mob.getAttached(BODY);
    }

    /** The ground under a floating mob, and where any other stands. For marks on the floor. */
    public static Vec3 foot(Mob mob) {
        if (mob.getAttached(BODY) instanceof Hover hover && !Double.isNaN(hover.ground())) {
            return new Vec3(mob.getX(), hover.ground(), mob.getZ());
        }
        return mob.position();
    }

    private static boolean fits(Mob mob) {
        return mob.isAlive() && !Behaviors.isSkull(mob);
    }

    /** A body by its title, if the mob has one and nothing speaks against it. */
    @Nullable
    private static Supplier<Body> kind(Mob mob) {
        MobAffixes affixes = AffixedMobs.get(mob);
        if (affixes.tier() != Tier.NETHER_STAR
                // A test gave it another size, and works with a single box.
                || Sizes.isPinned(mob)
                || !SlopMobAffixes.CONFIG.get().bodies().enabled()) {
            return null;
        }
        for (Keyword keyword : affixes.keywords()) {
            Supplier<Body> kind = KINDS.get(keyword);
            if (kind != null) {
                return kind;
            }
        }
        return null;
    }

    private static void place(Mob mob, Body body) {
        body.placedAt = mob.position();
        body.placedYaw = mob.yBodyRot;
        List<Slot> slots = body.layout(mob);
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            Vec3 at = slot.foot();
            Interaction part = i < body.parts.size() ? body.parts.get(i) : null;
            if (part == null || part.isRemoved()) {
                part = EntityType.INTERACTION.create(mob.level());
                part.setAttached(PART_OF, mob);
                part.moveTo(at.x, at.y, at.z);
                if (i < body.parts.size()) {
                    body.parts.set(i, part);
                } else {
                    body.parts.add(part);
                }
                fit(part, slot);
                mob.level().addFreshEntity(part);
            } else {
                fit(part, slot);
                if (!part.position().equals(at)) {
                    part.setPos(at);
                }
            }
        }
    }

    private static void fit(Interaction part, Slot slot) {
        float width = (float) slot.width();
        float height = (float) slot.height();
        if (part.getWidth() != width || part.getHeight() != height) {
            part.setWidth(width);
            part.setHeight(height);
        }
    }

    /** The parts of a mob, in the order of its body's layout. */
    public static List<Interaction> parts(Mob mob) {
        Body body = mob.getAttached(BODY);
        return body == null ? List.of() : List.copyOf(body.parts);
    }

    /** The mob that a part of a body belongs to, or null for anything else. */
    @Nullable
    public static Mob owner(Entity entity) {
        return entity instanceof Interaction ? entity.getAttached(PART_OF) : null;
    }

    /** The mob that a click on this entity is meant for: a part of a body, or a hit proxy. */
    @Nullable
    public static Mob target(Entity entity) {
        if (HitProxy.is(entity)) {
            return entity.getVehicle() instanceof Mob mob ? mob : null;
        }
        return owner(entity);
    }

    /** Whether a part's mob is still there and still has it. */
    public static boolean holds(Entity part) {
        Mob mob = owner(part);
        if (mob == null || !mob.isAlive() || mob.isRemoved() || mob.level() != part.level()) {
            return false;
        }
        Body body = mob.getAttached(BODY);
        return body != null && body.parts.contains(part);
    }

    /** Passes a player's blow on, remembering where it landed. */
    public static void strike(Entity part, Runnable blow) {
        struck = part;
        try {
            blow.run();
        } finally {
            struck = null;
        }
    }

    /** The box that a sweeping blow spreads from: the part it landed on, if on one. */
    public static AABB sweepFrom(AABB around) {
        return struck == null ? around : struck.getBoundingBox().inflate(1, 0.25, 1);
    }

    /** Adds every mob with a part in the area that isn't in the list yet. */
    public static <T extends Entity> List<T> withOwners(
            Class<T> type, net.minecraft.world.level.Level level, AABB area, List<T> found) {
        List<T> result = found;
        for (Interaction part : level.getEntitiesOfClass(Interaction.class, area)) {
            if (type.isInstance(owner(part)) && !result.contains(owner(part))) {
                if (result == found) {
                    result = new ArrayList<>(found);
                }
                result.add(type.cast(owner(part)));
            }
        }
        return result;
    }

    /** The distance to the nearest of a mob and its parts, squared. */
    public static double distanceSqr(Entity from, Entity to, double toMob) {
        if (to instanceof Mob mob && mob.level() instanceof ServerLevel) {
            Body body = mob.getAttached(BODY);
            if (body != null) {
                for (Interaction part : body.parts) {
                    toMob = Math.min(toMob, from.distanceToSqr(part));
                }
            }
        }
        return toMob;
    }
}
