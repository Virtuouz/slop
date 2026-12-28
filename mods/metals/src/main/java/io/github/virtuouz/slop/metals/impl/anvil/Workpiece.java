package io.github.virtuouz.slop.metals.impl.anvil;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.metals.SlopMetals;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Hot metal on an anvil while somebody works it. It holds what they paid until the last blow has
 * landed, and from then on what came out, so there is always exactly one of the two. However it
 * ends, that goes to its smith or falls down here.
 */
public final class Workpiece extends Entity {
    static final EntityType<Workpiece> TYPE =
            EntityType.Builder.<Workpiece>of(Workpiece::new, MobCategory.MISC)
                    .sized(0.9F, 0.2F)
                    .clientTrackingRange(4)
                    .updateInterval(Integer.MAX_VALUE)
                    .noSummon()
                    .fireImmune()
                    .build("workpiece");

    private static final Perf.Part PERF = Perf.part(SlopMetals.MOD_ID, "hammering");

    private static final EntityDataAccessor<ItemStack> RESULT =
            SynchedEntityData.defineId(Workpiece.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> SMITH =
            SynchedEntityData.defineId(Workpiece.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BLOWS =
            SynchedEntityData.defineId(Workpiece.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DONE =
            SynchedEntityData.defineId(Workpiece.class, EntityDataSerializers.INT);

    private static final Codec<List<ItemStack>> STACKS = ItemStack.CODEC.listOf();

    // Far from every number the game itself sends.
    private static final byte STRUCK = 100;
    private static final byte MISSED = 101;

    private static final double FAR = 6;
    // Nobody keeps an anvil busy by standing beside it.
    private static final int IDLE = 20 * 60;

    /** How long the finished piece cools before its smith has it. */
    public static final int COOLS = 10;

    // The server's.
    private List<ItemStack> held = List.of();
    @Nullable private UUID smith;
    private boolean byItself;
    private boolean started;
    private int misses;

    // Both sides count in this entity's own ticks. The player's game is right about what is seen,
    // the server about what counts.
    private int base;
    private int landsAt = -1;
    private boolean landsWell;
    private int finishedAt = -1;

    // The player's game.
    private int shown = -1;
    private int clicked = -1;
    private int struckAt = -100;
    private int landedAt = -100;
    private boolean landedWell = true;

    Workpiece(EntityType<? extends Workpiece> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Lays metal on an anvil. What it takes must be taken from the player already. */
    static Workpiece begin(
            ServerPlayer smith,
            ServerLevel level,
            BlockPos anvil,
            Shaping shaping,
            List<ItemStack> paid,
            boolean byItself) {
        Workpiece piece = new Workpiece(TYPE, level);
        BlockState state = level.getBlockState(anvil);
        // Along the anvil, with the tip away from the smith's right hand.
        Direction along = Direction.EAST;
        if (state.hasProperty(AnvilBlock.FACING)
                && state.getValue(AnvilBlock.FACING).getAxis() == Direction.Axis.Z) {
            along = Direction.NORTH;
        }
        piece.moveTo(
                anvil.getX() + 0.5, anvil.getY() + 1, anvil.getZ() + 0.5, along.toYRot(), 0);
        piece.held = paid.stream().filter(stack -> !stack.isEmpty()).toList();
        piece.smith = smith.getUUID();
        piece.byItself = byItself;
        piece.started = true;
        piece.entityData.set(RESULT, shaping.result().copy());
        piece.entityData.set(SMITH, smith.getId());
        piece.entityData.set(BLOWS, shaping.blows());
        level.addFreshEntity(piece);
        // Laying it down. For others it also turns the smith's body to the anvil.
        smith.swing(InteractionHand.MAIN_HAND, true);
        return piece;
    }

    /** What is being worked on this anvil, if anything. */
    static Optional<Workpiece> on(Level level, BlockPos anvil) {
        return level.getEntitiesOfClass(
                        Workpiece.class,
                        new AABB(anvil.above()).deflate(0.1),
                        piece -> piece.anvil().equals(anvil))
                .stream()
                .findFirst();
    }

    public BlockPos anvil() {
        return BlockPos.containing(getX(), getY() - 0.5, getZ());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(RESULT, ItemStack.EMPTY);
        builder.define(SMITH, -1);
        builder.define(BLOWS, 1);
        builder.define(DONE, 0);
    }

    public ItemStack result() {
        return entityData.get(RESULT);
    }

    public int blows() {
        return entityData.get(BLOWS);
    }

    int done() {
        return entityData.get(DONE);
    }

    public boolean isSmith(Player player) {
        return entityData.get(SMITH) == player.getId();
    }

    @Nullable
    UUID smithId() {
        return smith;
    }

    @Override
    public void tick() {
        if (firstTick) {
            base = tickCount;
        }
        super.tick();
        if (level() instanceof ServerLevel level) {
            PERF.enter();
            try {
                work(level);
            } finally {
                PERF.exit();
            }
        } else {
            look();
        }
    }

    private void work(ServerLevel level) {
        ServerPlayer player = present(level);
        if (player == null || !level.getBlockState(anvil()).is(BlockTags.ANVIL)) {
            giveBack(level);
            return;
        }
        if (finishedAt >= 0) {
            if (tickCount - finishedAt >= COOLS) {
                giveBack(level);
            }
            return;
        }
        if (landsAt >= 0 && tickCount >= landsAt) {
            landsAt = -1;
            base = tickCount;
            if (landsWell) {
                misses = 0;
                entityData.set(DONE, done() + 1);
                if (done() >= blows()) {
                    finish(level, player);
                }
            } else {
                misses++;
            }
        } else if (byItself && landsAt < 0 && since() >= Rhythm.BEAT) {
            strike(true);
            // Theirs is seen as they click. It also turns the smith to the anvil.
            player.swing(InteractionHand.MAIN_HAND, true);
        } else if (since() > IDLE) {
            giveBack(level);
        }
    }

    /** The smith, if they are here and still at it. After a restart nobody is. */
    @Nullable
    private ServerPlayer present(ServerLevel level) {
        ServerPlayer player = smith == null || !started ? null : online(level);
        return player != null
                        && player.level() == level
                        && player.isAlive()
                        && !player.isSpectator()
                        && player.distanceToSqr(this) <= FAR * FAR
                ? player
                : null;
    }

    @Nullable
    private ServerPlayer online(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            if (player.getUUID().equals(smith)) {
                return player;
            }
        }
        return level.getServer().getPlayerList().getPlayer(smith);
    }

    private int since() {
        return tickCount - base;
    }

    /** A blow of its smith's, as it arrives. */
    void strike(ServerPlayer player) {
        if (player.getUUID().equals(smith) && !byItself && ready(since())) {
            double late =
                    Rhythm.late(player.connection.latency(), done() == 0 && misses == 0);
            strike(misses >= Rhythm.PATIENCE || Rhythm.onBeat(since() - late));
        }
    }

    private boolean ready(int since) {
        return landsAt < 0 && finishedAt < 0 && since >= Rhythm.REST;
    }

    private void strike(boolean well) {
        landsAt = tickCount + Rhythm.STRIKE;
        landsWell = well;
        level().broadcastEntityEvent(this, well ? STRUCK : MISSED);
    }

    private void finish(ServerLevel level, ServerPlayer player) {
        finishedAt = tickCount;
        ItemStack made = result().copy();
        held = List.of(made);
        made.onCraftedBy(level, player, made.getCount());
    }

    /** Its smith gets what it holds. What they have no room for falls down here. */
    void giveBack(ServerLevel level) {
        List<ItemStack> all = held;
        // First, so that nothing that happens on the way can give it twice.
        held = List.of();
        ServerPlayer player = smith == null ? null : online(level);
        for (ItemStack one : all) {
            ItemStack stack = one.copy();
            if (player != null && player.isAlive() && player.getInventory().add(stack)) {
                level.playSound(
                        null,
                        player.getX(),
                        player.getY(),
                        player.getZ(),
                        SoundEvents.ITEM_PICKUP,
                        SoundSource.PLAYERS,
                        0.2F,
                        1.6F);
            }
            if (!stack.isEmpty()) {
                ItemEntity item =
                        new ItemEntity(level, getX(), getY() + 0.1, getZ(), stack, 0, 0.1, 0);
                item.setDefaultPickUpDelay();
                item.setTarget(smith);
                level.addFreshEntity(item);
            }
        }
        discard();
    }

    /** Also {@code /kill} must not eat what somebody paid. An unloading chunk just saves it. */
    @Override
    public void kill() {
        if (level() instanceof ServerLevel level) {
            giveBack(level);
        }
    }

    // From here on what players see.

    private void look() {
        if (shown < 0) {
            shown = done();
        }
        shown = Math.max(shown, landsAt < 0 ? done() : shown);
        if (clicked >= 0 && landsAt < 0 && tickCount - clicked > 2 * Rhythm.BEAT) {
            // The server didn't take it.
            clicked = -1;
        }
        if (landsAt >= 0 && tickCount >= landsAt) {
            landsAt = -1;
            clicked = -1;
            base = tickCount;
            landedAt = tickCount;
            landedWell = landsWell;
            if (landsWell) {
                shown = Math.min(shown + 1, blows());
            }
            land();
        }
        if (shown >= blows() && finishedAt < 0) {
            finishedAt = tickCount;
        }
        if (finishedAt >= 0 && tickCount == finishedAt + 3) {
            quench();
        } else if (finishedAt < 0 && random.nextInt(9) == 0) {
            spark(1, 0.02);
        }
    }

    /**
     * The own player clicked. Their hammer falls at once, and what it does shows as it lands, if
     * the server has said so by then.
     *
     * @return whether it is a blow at all
     */
    public boolean click() {
        if (clicked >= 0 || shown >= blows() || !ready(since())) {
            return false;
        }
        clicked = tickCount;
        struckAt = tickCount;
        return true;
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event != STRUCK && event != MISSED) {
            super.handleEntityEvent(event);
            return;
        }
        landsWell = event == STRUCK;
        if (clicked < 0) {
            struckAt = tickCount;
        }
        landsAt = Math.max(struckAt + Rhythm.STRIKE, tickCount);
    }

    private void land() {
        RandomSource random = level().random;
        if (landedWell) {
            // Each blow rings a little higher, the last one highest.
            float pitch = 1.25F + 0.45F * shown / blows();
            sound(SoundEvents.ANVIL_LAND, 0.35F, pitch + 0.04F * random.nextFloat());
            sound(SoundEvents.NETHERITE_BLOCK_HIT, 0.9F, 0.9F);
            spark(14, 0.16);
        } else {
            sound(SoundEvents.COPPER_HIT, 1, 0.55F);
            sound(SoundEvents.ANVIL_HIT, 0.5F, 0.6F);
            spark(3, 0.07);
        }
    }

    private void quench() {
        sound(SoundEvents.LAVA_EXTINGUISH, 0.35F, 1.5F);
        for (int i = 0; i < 9; i++) {
            level().addParticle(
                            ParticleTypes.WHITE_SMOKE,
                            getX() + 0.35 * (random.nextDouble() - 0.5),
                            getY() + 0.08,
                            getZ() + 0.35 * (random.nextDouble() - 0.5),
                            0.02 * random.nextGaussian(),
                            0.05 + 0.03 * random.nextDouble(),
                            0.02 * random.nextGaussian());
        }
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        level().playLocalSound(
                        getX(), getY(), getZ(), sound, SoundSource.BLOCKS, volume, pitch, false);
    }

    private void spark(int count, double speed) {
        for (int i = 0; i < count; i++) {
            double way = random.nextDouble() * Math.PI * 2;
            double fast = speed * (0.4 + 0.9 * random.nextDouble());
            level().addParticle(
                            Anvils.SPARK,
                            getX() + 0.12 * random.nextGaussian(),
                            getY() + 0.1,
                            getZ() + 0.12 * random.nextGaussian(),
                            Math.cos(way) * fast,
                            speed * (0.5 + random.nextDouble()),
                            Math.sin(way) * fast);
        }
    }

    /** How many blows have landed, as far as is seen. */
    public int shown() {
        return Math.max(0, shown);
    }

    /** Ticks since the last blow landed, or since it was laid here. */
    public double sinceLanding(float partial) {
        return tickCount - base + partial;
    }

    /** Ticks since a blow last landed at all, large if none has. */
    public double sinceBlow(float partial) {
        return tickCount - landedAt + partial;
    }

    public boolean landedWell() {
        return landedWell;
    }

    /** Ticks since the hammer began to fall, or below 0 if it isn't falling. */
    int falling() {
        return landsAt >= 0 || clicked >= 0 ? tickCount - struckAt : -1;
    }

    /** Ticks since the last blow of all landed, or below 0 before it. */
    public double sinceFinished(float partial) {
        return finishedAt < 0 ? -1 : tickCount - finishedAt + partial;
    }

    // It lies there and nothing else can happen to it.

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public boolean canChangeDimensions(Level from, Level to) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        RegistryOps<Tag> ops =
                registryAccess().createSerializationContext(NbtOps.INSTANCE);
        held =
                STACKS.parse(ops, tag.get("held"))
                        .resultOrPartial(SlopMetals.LOGGER::error)
                        .orElse(List.of());
        smith = tag.hasUUID("smith") ? tag.getUUID("smith") : null;
        // Nobody was here while it was away, so its first tick ends it.
        started = false;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        STACKS.encodeStart(registryAccess().createSerializationContext(NbtOps.INSTANCE), held)
                .resultOrPartial(SlopMetals.LOGGER::error)
                .ifPresent(saved -> tag.put("held", saved));
        if (smith != null) {
            tag.putUUID("smith", smith);
        }
    }
}
