package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.armor.impl.ArmorConfig;
import io.github.virtuouz.slop.core.api.combat.Held;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Whoever chops one log of a tree fells what stands on it. Each log is broken as if by hand, so
 * drops, wear and what other mods forbid hold for each.
 */
public record TreeFelling(List<Double> logs) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("fell_trees");
    static final MapCodec<TreeFelling> CODEC =
            TrimRules.steps("logs", 1, 4096)
                    .fieldOf("logs")
                    .xmap(TreeFelling::new, TreeFelling::logs);

    private static final int PER_TICK = 8;
    // How far the search goes on for the leaves of a tree with more logs than may fall.
    private static final int MOST_SEARCHED = 1024;
    // So many leaves that grew by themselves make it a tree. A house may touch one or two.
    private static final int LEAVES = 5;
    // Whoever walks off leaves the rest standing, squared.
    private static final double FAR = 48 * 48;

    private static final Map<ServerPlayer, Felling> RUNNING = new WeakHashMap<>();

    private static final class Felling {
        private final Deque<BlockPos> logs = new ArrayDeque<>();
        private final Level level;
        private final Item tool;
        private Block kind;
        // While this breaks a log, the break isn't the player's own.
        private boolean breaking;

        private Felling(ServerPlayer player) {
            this.level = player.level();
            this.tool = player.getMainHandItem().getItem();
        }
    }

    static void register() {
        TrimRules.register(ID, CODEC);
        // Not BEFORE: that is also asked by those who only want to know.
        PlayerBlockBreakEvents.AFTER.register((level, player, at, state, entity) -> {
            if (state.is(BlockTags.LOGS) && player instanceof ServerPlayer server) {
                chopped(server, at, state.getBlock());
            }
        });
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
        return Component.literal(RuleText.number(logs, step));
    }

    private static boolean may(ServerPlayer player) {
        return player.isAlive()
                && player.gameMode.isSurvival()
                && !player.isShiftKeyDown()
                && !Held.is(player);
    }

    private static void chopped(ServerPlayer player, BlockPos at, Block kind) {
        Felling running = RUNNING.get(player);
        var rule = Trims.rule(player, TreeFelling.class);
        if (running != null && running.breaking || rule.isEmpty() || !may(player)) {
            return;
        }
        int most =
                Math.min(
                        rule.get().rule().logs.get(rule.get().step() - 1).intValue(),
                        ArmorConfig.file().get().trims().mostLogs());
        List<BlockPos> tree = tree(player.serverLevel(), at, kind, most);
        if (!tree.isEmpty()) {
            Felling felling = new Felling(player);
            felling.kind = kind;
            felling.logs.addAll(tree);
            RUNNING.put(player, felling);
        }
    }

    /**
     * The logs of the tree this one was part of, nearest first: those of the same kind that hang
     * together and aren't further down. Nothing if too few leaves hang on them that grew there.
     */
    private static List<BlockPos> tree(ServerLevel level, BlockPos from, Block kind, int most) {
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>(Set.of(from));
        Set<BlockPos> leaves = new HashSet<>();
        Deque<BlockPos> next = new ArrayDeque<>(List.of(from));
        while (!next.isEmpty()
                && found.size() < Math.max(most, MOST_SEARCHED)
                && (found.size() < most || leaves.size() < LEAVES)) {
            BlockPos log = next.poll();
            for (Direction side : Direction.values()) {
                BlockPos beside = log.relative(side);
                if (leaves.size() < LEAVES && level.isLoaded(beside)) {
                    BlockState state = level.getBlockState(beside);
                    if (state.is(BlockTags.LEAVES)
                            && state.hasProperty(BlockStateProperties.PERSISTENT)
                            && !state.getValue(BlockStateProperties.PERSISTENT)) {
                        leaves.add(beside);
                    }
                }
            }
            for (BlockPos near :
                    BlockPos.betweenClosed(log.offset(-1, 0, -1), log.offset(1, 1, 1))) {
                if (!seen.contains(near) && level.isLoaded(near)) {
                    BlockPos kept = near.immutable();
                    seen.add(kept);
                    if (level.getBlockState(kept).is(kind)) {
                        found.add(kept);
                        next.add(kept);
                    }
                }
            }
        }
        if (leaves.size() < LEAVES) {
            return List.of();
        }
        return found.subList(0, Math.min(most, found.size()));
    }

    static void tick(ServerPlayer player) {
        Felling felling = RUNNING.get(player);
        if (felling == null) {
            return;
        }
        for (int i = 0; i < PER_TICK; i++) {
            BlockPos log = felling.logs.poll();
            if (log == null || !fell(player, felling, log)) {
                RUNNING.remove(player);
                return;
            }
        }
    }

    /** False ends the felling. */
    private static boolean fell(ServerPlayer player, Felling felling, BlockPos log) {
        ItemStack tool = player.getMainHandItem();
        if (!may(player)
                || Trims.rule(player, TreeFelling.class).isEmpty()
                || player.level() != felling.level
                || !tool.is(felling.tool)
                // The last bit of a tool is for the player to use up.
                || tool.isDamageableItem() && tool.getMaxDamage() - tool.getDamageValue() <= 1
                || player.distanceToSqr(log.getCenter()) > FAR) {
            return false;
        }
        if (!felling.level.isLoaded(log)) {
            return true;
        }
        BlockState state = felling.level.getBlockState(log);
        if (!state.is(felling.kind)) {
            return true;
        }
        if (!felling.level.mayInteract(player, log)) {
            return false;
        }
        felling.breaking = true;
        try {
            if (!player.gameMode.destroyBlock(log)) {
                return false;
            }
        } finally {
            felling.breaking = false;
        }
        // The game leaves out whoever breaks a block, as theirs has shown it already.
        player.connection.send(
                new ClientboundLevelEventPacket(
                        LevelEvent.PARTICLES_DESTROY_BLOCK, log, Block.getId(state), false));
        return true;
    }
}
