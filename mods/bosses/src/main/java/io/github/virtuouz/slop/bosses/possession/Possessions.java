package io.github.virtuouz.slop.bosses.possession;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.Held;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Takes over a player's body. Their own self is set aside: it can't be hit, touched or targeted and
 * nothing they press counts. A {@link Puppet} with their looks takes its place and attacks the
 * others, and they see through its eyes. Health is shared: what hits the puppet hits the player, so
 * it can be killed. Only the time ends it, or the loss of the caster.
 *
 * <p>Nothing of it is saved. Whoever leaves or is caught by a restart has their body back first.
 */
public final class Possessions {
    /** What still reaches the player's own self: what comes from inside, not from the world. */
    public static final TagKey<DamageType> REACHES =
            TagKey.create(Registries.DAMAGE_TYPE, SlopBosses.id("reaches_possessed"));

    /** What came of a try. */
    public enum Result {
        POSSESSED,
        /** Nobody free is near: whoever fights alone is never possessed. */
        ALONE,
        /** Already held by someone. */
        ALREADY,
        /** Freed a moment ago. */
        PROTECTED,
        /** Dead, spectating, in creative mode or otherwise not to be had. */
        NOT_POSSIBLE
    }

    private static final Map<UUID, Possession> ACTIVE = new HashMap<>();
    // Game time until which someone who was freed is left alone.
    private static final Map<UUID, Long> SPARED = new HashMap<>();

    private Possessions() {}

    /** One body that is held. */
    static final class Possession {
        final ServerPlayer player;
        final Puppet puppet;
        final PossessionType type;
        @Nullable final LivingEntity caster;
        final GameType mode;
        int ticksLeft;
        Vec3 safe;
        // Set while the mod itself hurts or moves the player.
        boolean forwarding;
        boolean moving;

        Possession(
                ServerPlayer player,
                Puppet puppet,
                PossessionType type,
                @Nullable LivingEntity caster) {
            this.player = player;
            this.puppet = puppet;
            this.type = type;
            this.caster = caster;
            this.mode = player.gameMode.getGameModeForPlayer();
            this.ticksLeft = type.ticks();
            this.safe = player.position();
        }
    }

    public static void register() {
        PossessionTypes.register();
        Puppet.register();
        PossessCommand.register();
        Held.when(Possessions::isPossessed);
        // Whoever is struck down as a puppet is dead, as nobody would know them on the ground.
        Downed.neverInsteadOf((player, source) -> isPossessed(player));
        ServerTickEvents.END_SERVER_TICK.register(Possessions::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(Possessions::releaseAll);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            ACTIVE.clear();
            SPARED.clear();
        });
    }

    /**
     * Takes over a player's body.
     *
     * @param caster who holds it: it is let go when they die or are gone. Without one, only the
     *     time ends it
     * @param type how, such as {@code PossessionTypes.get(PossessionTypes.DEFAULT)}
     */
    public static Result possess(
            ServerPlayer player, @Nullable LivingEntity caster, PossessionType type) {
        return possess(player, caster, type, false);
    }

    /**
     * @param evenAlone for trying it out: also without anyone free nearby
     */
    static Result possess(
            ServerPlayer player,
            @Nullable LivingEntity caster,
            PossessionType type,
            boolean evenAlone) {
        if (ACTIVE.containsKey(player.getUUID())) {
            return Result.ALREADY;
        }
        if (!free(player) || Downed.is(player)) {
            return Result.NOT_POSSIBLE;
        }
        ServerLevel level = player.serverLevel();
        if (caster != null && (caster == player || !caster.isAlive() || caster.level() != level)) {
            return Result.NOT_POSSIBLE;
        }
        Long until = SPARED.get(player.getUUID());
        if (until != null && level.getGameTime() < until) {
            return Result.PROTECTED;
        }
        if (!evenAlone && !accompanied(player, type.companyRadius())) {
            return Result.ALONE;
        }
        Puppet puppet = Puppet.type().create(level);
        if (puppet == null) {
            return Result.NOT_POSSIBLE;
        }
        letGoOfEverything(player);
        Possession possession = new Possession(player, puppet, type, caster);
        puppet.take(player, type, caster);
        if (!level.addFreshEntity(puppet)) {
            return Result.NOT_POSSIBLE;
        }
        ACTIVE.put(player.getUUID(), possession);
        ((Possessed) player).slop_bosses$setPossessed(true);
        player.clearFire();
        player.setTicksFrozen(0);
        moving(possession, () -> player.setCamera(puppet));
        sound(level, puppet.position());
        return Result.POSSESSED;
    }

    /** Whether this player's body is held. */
    public static boolean isPossessed(ServerPlayer player) {
        return ACTIVE.containsKey(player.getUUID());
    }

    /**
     * Where a player is to be hit: the puppet while their body is held, else they themselves. For
     * attacks that only go through players.
     */
    public static LivingEntity body(ServerPlayer player) {
        Possession possession = ACTIVE.get(player.getUUID());
        return possession == null ? player : possession.puppet;
    }

    public static Optional<Puppet> puppetOf(ServerPlayer player) {
        return Optional.ofNullable(ACTIVE.get(player.getUUID())).map(p -> p.puppet);
    }

    /** Who holds this player, for the death message. */
    public static Optional<Component> deathMessage(ServerPlayer player, Component usual) {
        Possession possession = ACTIVE.get(player.getUUID());
        if (possession == null) {
            return Optional.empty();
        }
        return Optional.of(
                possession.caster == null
                        ? Component.translatableWithFallback(
                                "death.slop_bosses.possessed", "%1$s while possessed", usual)
                        : Component.translatableWithFallback(
                                "death.slop_bosses.possessed_by",
                                "%1$s while possessed by %2$s",
                                usual,
                                possession.caster.getDisplayName()));
    }

    /** Whether someone else could be turned on: the rule against holding someone alone. */
    private static boolean accompanied(ServerPlayer player, double radius) {
        return player.serverLevel().players().stream()
                .anyMatch(other ->
                        other != player
                                && free(other)
                                && !Downed.is(other)
                                && !isPossessed(other)
                                && other.distanceToSqr(player) <= radius * radius);
    }

    /** Alive and playing, not only looking on. */
    static boolean free(ServerPlayer player) {
        return player.isAlive()
                && !player.isRemoved()
                && !player.isCreative()
                && !player.isSpectator()
                && !player.hasDisconnected();
    }

    /** Whatever the player was in the middle of ends. */
    private static void letGoOfEverything(ServerPlayer player) {
        // Also the own inventory, whose crafting grid and cursor go back.
        player.closeContainer();
        player.stopUsingItem();
        if (player.isSleeping()) {
            player.stopSleepInBed(true, true);
        }
        player.stopRiding();
        player.ejectPassengers();
        player.stopFallFlying();
        player.setSprinting(false);
        player.setShiftKeyDown(false);
        player.setPose(Pose.STANDING);
        if (player.fishing != null) {
            player.fishing.discard();
        }
    }

    /** Gives a player their body back at once. Does nothing if nobody holds it. */
    public static void release(ServerPlayer player) {
        Possession possession = ACTIVE.remove(player.getUUID());
        if (possession == null) {
            return;
        }
        Puppet puppet = possession.puppet;
        ((Possessed) player).slop_bosses$setPossessed(false);
        ServerLevel level = player.serverLevel();
        SPARED.put(
                player.getUUID(),
                level.getGameTime() + Math.round(possession.type.protectionSeconds() * 20));
        boolean alive = player.isAlive();
        boolean here = puppet.level() == level;
        Vec3 at = player.position();
        float fall = 0;
        float yRot = player.getYRot();
        float xRot = player.getXRot();
        if (alive && here) {
            yRot = puppet.getYHeadRot();
            xRot = puppet.getXRot();
            if (safe(level, player, puppet.position())) {
                at = puppet.position();
                fall = puppet.fallDistance;
                player.setRemainingFireTicks(puppet.getRemainingFireTicks());
                player.setTicksFrozen(puppet.getTicksFrozen());
            } else {
                at = possession.safe;
            }
            player.setAirSupply(puppet.getAirSupply());
        }
        Vec3 to = at;
        float yaw = yRot;
        float pitch = xRot;
        float fallen = fall;
        moving(
                possession,
                () -> {
                    player.setPos(to);
                    // Tells their game to look through their own eyes again.
                    player.setCamera(player);
                    if (alive) {
                        player.connection.teleport(to.x, to.y, to.z, yaw, pitch);
                        player.connection.resetPosition();
                    }
                });
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = fallen;
        // Their game may have gone its own way meanwhile.
        player.connection.send(new ClientboundSetCarriedItemPacket(player.getInventory().selected));
        player.containerMenu.sendAllDataToRemote();
        player.onUpdateAbilities();
        if (alive && !puppet.isRemoved()) {
            sound(level, to);
        }
        puppet.discard();
    }

    private static void releaseAll(MinecraftServer server) {
        List.copyOf(ACTIVE.values()).forEach(possession -> release(possession.player));
    }

    /** Hurts the player for what hit the puppet. The one way damage from the world takes. */
    static boolean forward(ServerPlayer player, Puppet puppet, DamageSource source, float amount) {
        Possession possession = ACTIVE.get(player.getUUID());
        if (possession == null || possession.puppet != puppet) {
            return false;
        }
        // Where the body is: for drops, death messages and what a shield or roll asks.
        player.setPos(puppet.position());
        player.fallDistance = puppet.fallDistance;
        // The puppet carries the moment of safety after a hit, so that whatever a fighting mod
        // does to it counts.
        player.invulnerableTime = puppet.invulnerableTime;
        boolean fresh = puppet.invulnerableTime <= 10;
        possession.forwarding = true;
        boolean hurt;
        try {
            hurt = player.hurt(source, amount);
        } finally {
            possession.forwarding = false;
        }
        if (!puppet.isRemoved()) {
            puppet.invulnerableTime = player.invulnerableTime;
            puppet.mirrorHealth(player);
            if (hurt) {
                puppet.flinch(source, fresh);
            }
        }
        return hurt;
    }

    /** From the mixin: whether this damage on the player's own self counts for nothing. */
    public static boolean refuses(ServerPlayer player, DamageSource source) {
        Possession possession = ACTIVE.get(player.getUUID());
        return possession != null && !possession.forwarding && !source.is(REACHES);
    }

    /** From the mixin: whether a hit is being passed on, which no rule against PvP stops. */
    public static boolean forwarding(ServerPlayer player) {
        Possession possession = ACTIVE.get(player.getUUID());
        return possession != null && possession.forwarding;
    }

    /** From the mixin: whether someone else tries to move the player's view, which waits. */
    public static boolean keepsCamera(ServerPlayer player) {
        Possession possession = ACTIVE.get(player.getUUID());
        return possession != null && !possession.moving;
    }

    /** From the mixin: a command or another mod teleports the player, so the body goes there. */
    public static void teleported(ServerPlayer player, double x, double y, double z) {
        Possession possession = ACTIVE.get(player.getUUID());
        if (possession != null && !possession.moving) {
            possession.puppet.moveTo(x, y, z, possession.puppet.getYRot(), 0);
            possession.puppet.getNavigation().stop();
            possession.puppet.resetFallDistance();
        }
    }

    private static void moving(Possession possession, Runnable what) {
        boolean before = possession.moving;
        possession.moving = true;
        try {
            what.run();
        } finally {
            possession.moving = before;
        }
    }

    private static void tick(MinecraftServer server) {
        if (!server.tickRateManager().runsNormally()) {
            return;
        }
        for (Possession possession : List.copyOf(ACTIVE.values())) {
            tick(possession);
        }
    }

    private static void tick(Possession possession) {
        ServerPlayer player = possession.player;
        Puppet puppet = possession.puppet;
        LivingEntity caster = possession.caster;
        if (puppet.isRemoved()
                || !player.isAlive()
                || player.isRemoved()
                || player.level() != puppet.level()
                || player.gameMode.getGameModeForPlayer() != possession.mode
                || caster != null && (!caster.isAlive() || caster.isRemoved())
                || --possession.ticksLeft <= 0) {
            release(player);
            return;
        }
        // The game moves whoever looks through another's eyes along too; this is for what doesn't
        // wait for that, and for what happens to the player's own self meanwhile.
        player.setPos(puppet.position());
        player.serverLevel().getChunkSource().move(player);
        player.resetFallDistance();
        player.clearFire();
        player.setTicksFrozen(0);
        player.setAirSupply(puppet.getAirSupply());
        puppet.mirror(player);
        if (puppet.onGround() && safe(player.serverLevel(), player, puppet.position())) {
            possession.safe = puppet.position();
        }
    }

    /** Whether a player can be left standing, swimming or a short drop above this place. */
    private static boolean safe(ServerLevel level, ServerPlayer player, Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        if (!level.isLoaded(pos) || at.y < level.getMinBuildHeight()) {
            return false;
        }
        AABB box = player.getDimensions(Pose.STANDING).makeBoundingBox(at).deflate(1.0E-3);
        if (!level.noCollision(box)
                || BlockPos.betweenClosedStream(box)
                        .anyMatch(each ->
                                level.getFluidState(each).is(FluidTags.LAVA)
                                        || level.getBlockState(each).getBlock()
                                                instanceof BaseFireBlock)) {
            return false;
        }
        return !level.noCollision(box.expandTowards(0, -3, 0))
                || level.getFluidState(pos.below()).is(FluidTags.WATER);
    }

    private static void sound(ServerLevel level, Vec3 at) {
        level.playSound(
                null,
                at.x,
                at.y + 1,
                at.z,
                SoundEvents.SOUL_ESCAPE.value(),
                SoundSource.HOSTILE,
                2,
                0.6F);
    }
}
