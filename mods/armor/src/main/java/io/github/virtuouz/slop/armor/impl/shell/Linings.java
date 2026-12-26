package io.github.virtuouz.slop.armor.impl.shell;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.combat.Downed;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What linings do. How a player moves is worked out by their own game, so that part runs on both
 * sides and asks only what both know.
 */
public final class Linings {
    private static final int FULL = 20;
    private static final int DAY = 24000;
    private static final int DUSK = 13000;
    private static final int DAWN = 23000;
    // Of the part of the speed that braking leaves after a tick.
    private static final double BRAKES = 0.4;
    private static final double SINKS = -0.25;

    /** What was eaten beyond full, in points of hunger. */
    private static final AttachmentType<Float> STORED =
            AttachmentRegistry.create(
                    SlopArmor.id("stored_food"), builder -> builder.persistent(Codec.FLOAT));

    // How long a player hangs already since they last stood, in ticks. It is kept on the player, as
    // in
    // singleplayer the server and the player's own game each move theirs at the same time.
    private static final AttachmentType<Integer> HUNG =
            AttachmentRegistry.create(SlopArmor.id("hung"));

    private Linings() {}

    static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !source.is(DamageTypes.FLY_INTO_WALL) || amount(entity, Lining.Does.BRAKE) <= 0);
        ServerPlayerEvents.COPY_FROM.register(Linings::rise);
    }

    /**
     * How much of this somebody's linings give together. The same lining counts half on a second
     * piece, a quarter on a third.
     */
    public static double amount(LivingEntity wearer, Lining.Does does) {
        if (Downed.is(wearer)) {
            return 0;
        }
        double sum = 0;
        Map<ResourceLocation, Double> next = null;
        for (ShellArmor piece : Shells.PIECES) {
            ItemStack stack = wearer.getItemBySlot(piece.getEquipmentSlot());
            if (!stack.is(piece)) {
                continue;
            }
            Optional<ResourceLocation> id = ShellArmor.fit(stack).lining();
            if (id.isEmpty()) {
                continue;
            }
            Optional<Lining> lining = Shells.lining(wearer.registryAccess(), id.get());
            if (lining.isPresent() && lining.get().does() == does) {
                if (next == null) {
                    next = new HashMap<>();
                }
                double part = next.getOrDefault(id.get(), 1.0);
                sum += lining.get().amount() * part;
                next.put(id.get(), part / 2);
            }
        }
        return sum;
    }

    /** Every tick on the server. */
    static void tick(ServerPlayer player) {
        if (player.tickCount % 20 != 0) {
            return;
        }
        if (amount(player, Lining.Does.NIGHT_WORK) > 0) {
            player.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
        }
        float stored = player.getAttachedOrElse(STORED, 0F);
        if (stored >= 1 && player.getFoodData().getFoodLevel() <= FULL - 1) {
            player.setAttached(STORED, stored - 1);
            player.getFoodData().eat(1, 0.6F);
        }
    }

    /** Before the player eats: keeps what will be too much. */
    public static void eat(Player player, FoodProperties food) {
        double room = amount(player, Lining.Does.STORE_FOOD);
        if (player instanceof ServerPlayer && room > 0) {
            float stored = player.getAttachedOrElse(STORED, 0F);
            int over = player.getFoodData().getFoodLevel() + food.nutrition() - FULL;
            // Never less than there is: the lining may have been thicker when it was filled.
            float now = (float) Math.max(stored, Math.min(room, stored + Math.max(0, over)));
            player.setAttached(STORED, now);
        }
    }

    public static float stored(Player player) {
        return player.getAttachedOrElse(STORED, 0F);
    }

    /** Between dusk and dawn, in worlds that have them. The same on both sides. */
    public static boolean isNight(Level level) {
        long time = Math.floorMod(level.getDayTime(), DAY);
        return !level.dimensionType().hasFixedTime() && time >= DUSK && time < DAWN;
    }

    /** How fast somebody still is where the ground or a web holds them, 0 to 1. */
    public static double freed(LivingEntity wearer, double speed) {
        if (speed >= 1) {
            return speed;
        }
        double free = Math.min(1, amount(wearer, Lining.Does.FREE_FEET));
        return speed + (1 - speed) * free;
    }

    /** Before a player moves, on both sides. */
    public static void move(Player player) {
        if (player.onGround() || player.isInWater() || player.onClimbable()) {
            player.removeAttached(HUNG);
            return;
        }
        if (!player.isShiftKeyDown() || player.getAbilities().flying || player.isPassenger()) {
            return;
        }
        Vec3 moves = player.getDeltaMovement();
        if (player.isFallFlying()) {
            double brake = Math.min(1, amount(player, Lining.Does.BRAKE));
            if (brake > 0) {
                double left = 1 - brake * BRAKES;
                player.setDeltaMovement(
                        moves.x * left, Math.max(moves.y * left, SINKS), moves.z * left);
            }
            return;
        }
        if (moves.y >= 0) {
            return;
        }
        double seconds = amount(player, Lining.Does.HANG);
        int hung = player.getAttachedOrElse(HUNG, 0);
        if (hung < seconds * 20) {
            player.setAttached(HUNG, hung + 1);
            player.setDeltaMovement(moves.x * 0.8, 0, moves.z * 0.8);
            if (hung % 4 == 0) {
                player.level()
                        .addParticle(
                                ParticleTypes.REVERSE_PORTAL,
                                player.getX(),
                                player.getY() + 2.2,
                                player.getZ(),
                                0,
                                0.05,
                                0);
            }
        }
    }

    /** Whether this piece stays on its wearer when they die. */
    public static boolean stays(Player player, ItemStack stack) {
        return stack.getItem() instanceof ShellArmor piece
                && player.getItemBySlot(piece.getEquipmentSlot()) == stack
                && ShellArmor.fit(stack)
                        .lining()
                        .flatMap(id -> Shells.lining(player.registryAccess(), id))
                        .filter(lining -> lining.does() == Lining.Does.STAY_IN_DEATH)
                        .isPresent();
    }

    /** The player is another entity after a death. What stayed on the old one is still there. */
    private static void rise(ServerPlayer dead, ServerPlayer player, boolean alive) {
        if (alive) {
            return;
        }
        for (ShellArmor piece : Shells.PIECES) {
            ItemStack stack = dead.getItemBySlot(piece.getEquipmentSlot());
            // With the rule to keep everything the game has put it on already.
            if (stays(dead, stack) && player.getItemBySlot(piece.getEquipmentSlot()).isEmpty()) {
                ItemStack kept = stack.copy();
                kept.set(Fit.TYPE, ShellArmor.fit(kept).withLining(Optional.empty()));
                player.setItemSlot(piece.getEquipmentSlot(), kept);
                dead.setItemSlot(piece.getEquipmentSlot(), ItemStack.EMPTY);
            }
        }
    }

    /** By chance, an arrow or a pearl goes into the player's inventory. */
    public static boolean spare(ServerPlayer player, Lining.Does does, ItemStack stack) {
        double chance = amount(player, does);
        if (stack.isEmpty() || player.isDeadOrDying() || player.hasInfiniteMaterials()) {
            return false;
        }
        if (!(player.getRandom().nextDouble() < chance)) {
            return false;
        }
        boolean added = player.getInventory().add(stack.copy());
        if (added) {
            player.serverLevel()
                    .playSound(
                            null,
                            player.blockPosition(),
                            SoundEvents.ITEM_PICKUP,
                            SoundSource.PLAYERS,
                            0.2F,
                            0.8F);
        }
        return added;
    }
}
