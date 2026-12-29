package io.github.virtuouz.slop.graves.impl;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Variant;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The merchant of the graves: a war horse that looks for its rider. For players without the mod it
 * is one of the game's own horses, black and without a sound. It holds nothing and is never saved,
 * so whoever called it has to call it again after a restart or when its area was unloaded.
 *
 * <p>Nothing harms or moves it.
 */
public final class Sorrow extends Horse {
    /** Its body without the head and the lamp. */
    public static final EntityDimensions SIZE =
            EntityDimensions.fixed(1.4F, 2.8F).withEyeHeight(2.4F);

    /** Ticks from its first moment until it can be dealt with. The rest of it still arrives. */
    static final int OPENS = 80;

    // A customer who walks further away than this is no longer one.
    static final double NEAR = 10;
    private static final int SECOND = 20;

    /** What happens when somebody uses it. */
    @FunctionalInterface
    public interface Dealing {
        /**
         * @return whether it has anything for them. If not, it smells their hand.
         */
        boolean use(Sorrow sorrow, ServerPlayer player);
    }

    private final Dealing dealing;
    private final Set<UUID> customers = new HashSet<>();
    private final Set<ServerPlayer> watching = new HashSet<>();
    private Clip clip = Clip.ARRIVE;
    // Ticks since the clip began.
    private int clock;
    private boolean leaves;
    private boolean bows;

    private Sorrow(ServerLevel level, Dealing dealing) {
        super(EntityType.HORSE, level);
        this.dealing = dealing;
        setVariant(Variant.BLACK);
        setSilent(true);
        setPersistenceRequired();
        setCustomName(Words.text("entity.slop_graves.sorrow", "Sorrow"));
        refreshDimensions();
    }

    /**
     * It steps out of the air behind this place, 2 blocks and more, and stops there.
     *
     * @param pos on the ground
     * @param yaw where it looks
     * @return it, or null if it couldn't be put there, such as into an area that isn't loaded
     */
    @Nullable
    public static Sorrow come(ServerLevel level, Vec3 pos, float yaw, Dealing dealing) {
        Sorrow sorrow = new Sorrow(level, dealing);
        sorrow.moveTo(pos.x, pos.y, pos.z, yaw, 0);
        sorrow.setYBodyRot(yaw);
        sorrow.setYHeadRot(yaw);
        return level.addFreshEntity(sorrow) ? sorrow : null;
    }

    public Clip clip() {
        return clip;
    }

    /** Whether it can be dealt with now. */
    public boolean isOpen() {
        return !isRemoved() && !leaves && (clip != Clip.ARRIVE || clock >= OPENS);
    }

    /** Somebody begins to deal with it: it kneels for them, once it has arrived. */
    public void begin(ServerPlayer player) {
        if (isOpen()) {
            customers.add(player.getUUID());
        }
    }

    /** They are done. It rises when all are. */
    public void end(ServerPlayer player) {
        customers.remove(player.getUUID());
    }

    /** Something changed hands: it bows, once it kneels. */
    public void traded() {
        bows = true;
    }

    /** It rises if it kneels, turns round and walks out of the world. */
    public void leave() {
        leaves = true;
        customers.clear();
    }

    private void play(Clip next) {
        clip = next;
        clock = 0;
        watching.forEach(this::tell);
    }

    private void tell(ServerPlayer player) {
        Messages.send(player, new Messages.Merchant(getId(), clip, clock));
    }

    @Override
    public void tick() {
        super.tick();
        if (isRemoved()) {
            return;
        }
        // Whatever turned it.
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
        clock++;
        if (clock % SECOND == 0) {
            customers.removeIf(id -> !isNear(level().getPlayerByUUID(id)));
        }
        if (clip.loops()) {
            decide();
        } else if (clock >= clip.ticks()) {
            if (clip == Clip.LEAVE) {
                discard();
            } else {
                play(clip.next());
                decide();
            }
        }
    }

    boolean isLeaving() {
        return leaves;
    }

    /** Near enough to deal with it. */
    boolean isNear(@Nullable Player player) {
        return player != null
                && player.isAlive()
                && player.level() == level()
                && distanceToSqr(player) < NEAR * NEAR;
    }

    /** What to do while nothing else goes on. */
    private void decide() {
        if (clip == Clip.KNEEL_IDLE) {
            if (bows) {
                bows = false;
                play(Clip.TRADE);
            } else if (customers.isEmpty()) {
                play(Clip.RISE);
            }
        } else if (leaves) {
            play(Clip.LEAVE);
        } else if (!customers.isEmpty()) {
            play(Clip.KNEEL);
        } else {
            bows = false;
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer server) {
            if (isOpen() && !dealing.use(this, server) && clip == Clip.IDLE) {
                play(Clip.SMELL);
            }
            // A game without the mod believes that it has fed or mounted a horse.
            server.containerMenu.sendAllDataToRemote();
        }
        return InteractionResult.CONSUME;
    }

    /** A blow feels like heels: it looks round whether its rider is back. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() != null && clip == Clip.IDLE && !leaves) {
            play(Clip.HURT);
        }
        return false;
    }

    // ---------------------------------------------------------------- what its game is told

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        watching.add(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        watching.remove(player);
    }

    /** Before their game hears of the horse itself, so that it is never drawn as one. */
    static void startTracking(Entity entity, ServerPlayer player) {
        if (entity instanceof Sorrow sorrow) {
            sorrow.tell(player);
        }
    }

    // ---------------------------------------------------------------- what it is not

    @Override
    protected void registerGoals() {}

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        return SIZE;
    }

    @Override
    public void kill() {
        discard();
    }

    @Override
    protected void onBelowWorld() {
        discard();
    }

    @Override
    public void thunderHit(ServerLevel level, LightningBolt bolt) {}

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {}

    /** Whatever pushes it, such as an explosion: it only falls. */
    @Override
    public void setDeltaMovement(Vec3 movement) {
        super.setDeltaMovement(new Vec3(0, Math.min(0, movement.y), 0));
    }

    @Override
    public void move(MoverType type, Vec3 movement) {
        if (type == MoverType.SELF) {
            super.move(type, movement);
        }
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean canEatGrass() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        return false;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean passengers) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
