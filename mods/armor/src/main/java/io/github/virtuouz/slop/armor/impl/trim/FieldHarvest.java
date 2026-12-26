package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.effect.Effects;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A click on a ripe crop harvests the ripe ones around it too, and sows them again. */
public record FieldHarvest(List<Double> width) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("harvest_field");
    static final MapCodec<FieldHarvest> CODEC =
            TrimRules.steps("width", 1, 33)
                    .fieldOf("width")
                    .xmap(FieldHarvest::new, FieldHarvest::width);

    private static final Map<ServerPlayer, Wave> WAVES = new WeakHashMap<>();

    /** The harvest runs outwards from the click, one ring of blocks a tick. */
    private static final class Wave {
        private final ServerLevel level;
        private final BlockPos middle;
        private final int reach;
        private int ring;

        private Wave(ServerLevel level, BlockPos middle, int reach) {
            this.level = level;
            this.middle = middle;
            this.reach = reach;
        }
    }

    static void register() {
        TrimRules.register(ID, CODEC);
        // After the others: a mod that protects the field has its say first.
        UseBlockCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, ID);
        UseBlockCallback.EVENT.register(
                ID, (player, level, hand, hit) -> clicked(player, hand, hit));
    }

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        return RuleText.line(ID, value(step));
    }

    @Override
    public Component value(int step) {
        String wide = RuleText.number(width, step);
        return Component.literal(wide + "×" + wide);
    }

    /** Also asked in the player's own game, which then swings the arm and tells the server. */
    private static InteractionResult clicked(
            Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos at = hit.getBlockPos();
        if (hand != InteractionHand.MAIN_HAND
                || player.isSpectator()
                || player.isShiftKeyDown()
                || sownAgain(player.level().getBlockState(at)) == null) {
            return InteractionResult.PASS;
        }
        var rule = Trims.rule(player, FieldHarvest.class);
        if (rule.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server) {
            if (Held.is(server) || !harvest(server, server.serverLevel(), at)) {
                return InteractionResult.FAIL;
            }
            int wide = rule.get().rule().width.get(rule.get().step() - 1).intValue();
            WAVES.put(server, new Wave(server.serverLevel(), at.immutable(), wide / 2));
            server.level().playSound(null, at, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 1, 0.8F);
        }
        return InteractionResult.SUCCESS;
    }

    static void tick(ServerPlayer player) {
        Wave wave = WAVES.get(player);
        if (wave == null) {
            return;
        }
        wave.ring++;
        if (wave.ring > wave.reach
                || player.level() != wave.level
                || !player.isAlive()
                || Trims.rule(player, FieldHarvest.class).isEmpty()) {
            WAVES.remove(player);
            return;
        }
        boolean any = false;
        int ring = wave.ring;
        for (int x = -ring; x <= ring; x++) {
            for (int z = -ring; z <= ring; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) == ring) {
                    any |= harvest(player, wave.level, wave.middle.offset(x, 0, z));
                }
            }
        }
        if (any) {
            wave.level.playSound(
                    null,
                    wave.middle,
                    SoundEvents.CROP_BREAK,
                    SoundSource.BLOCKS,
                    0.7F,
                    0.8F + 0.1F * ring);
        }
    }

    /** The young plant in place of a ripe one, or null for anything else. */
    @Nullable
    private static BlockState sownAgain(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.isMaxAge(state) ? crop.getStateForAge(0) : null;
        }
        return state.getBlock() instanceof NetherWartBlock
                        && state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE
                ? state.setValue(NetherWartBlock.AGE, 0)
                : null;
    }

    private static boolean harvest(ServerPlayer player, ServerLevel level, BlockPos at) {
        if (!level.isLoaded(at)) {
            return false;
        }
        BlockState ripe = level.getBlockState(at);
        BlockState young = sownAgain(ripe);
        if (young == null
                || !level.mayInteract(player, at)
                || player.blockActionRestricted(level, at, player.gameMode.getGameModeForPlayer())
                || !PlayerBlockBreakEvents.BEFORE
                        .invoker()
                        .beforeBlockBreak(level, player, at, ripe, null)) {
            return false;
        }
        List<ItemStack> drops =
                Block.getDrops(ripe, level, at, null, player, player.getMainHandItem());
        level.setBlock(at, young, Block.UPDATE_ALL);
        // One seed goes back into the ground.
        ItemStack seed = ripe.getBlock().getCloneItemStack(level, at, ripe);
        drops.stream()
                .filter(drop -> drop.is(seed.getItem()))
                .findFirst()
                .ifPresent(drop -> drop.shrink(1));
        if (!player.isCreative()) {
            drops.forEach(drop -> Block.popResource(level, at, drop));
        }
        PlayerBlockBreakEvents.AFTER.invoker().afterBlockBreak(level, player, at, ripe, null);
        Effects.cloud(
                level,
                new BlockParticleOption(ParticleTypes.BLOCK, ripe),
                Vec3.atBottomCenterOf(at).add(0, 0.4, 0),
                6,
                new Vec3(0.25, 0.2, 0.25),
                0.05);
        return true;
    }
}
