package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.armor.impl.ArmorConfig;
import io.github.virtuouz.slop.core.api.combat.Held;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Whoever mines an ore sees more of its kind through the stone for a moment. */
public record OreSense(List<Double> blocks) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("show_ores");
    static final MapCodec<OreSense> CODEC =
            TrimRules.steps("blocks", 1, 24)
                    .fieldOf("blocks")
                    .xmap(OreSense::new, OreSense::blocks);

    // The offsets within a distance, nearest first.
    private static final Map<Integer, List<Vec3i>> AROUND = new HashMap<>();
    private static final Map<ServerPlayer, Search> RUNNING = new WeakHashMap<>();

    private static final class Search {
        private final ServerLevel level;
        private final BlockPos from;
        private final Block ore;
        private final List<TagKey<Block>> kinds;
        private final List<Vec3i> around;
        private final List<BlockPos> found = new ArrayList<>();
        private int next;

        private Search(ServerLevel level, BlockPos from, BlockState mined, int reach) {
            this.level = level;
            this.from = from;
            this.ore = mined.getBlock();
            this.kinds =
                    mined.getTags()
                            .filter(tag ->
                                    tag.location().getNamespace().equals("c")
                                            && tag.location().getPath().startsWith("ores/"))
                            .toList();
            this.around = AROUND.computeIfAbsent(reach, OreSense::around);
        }

        private boolean alike(BlockState state) {
            return state.is(ore) || kinds.stream().anyMatch(state::is);
        }
    }

    static void register() {
        TrimRules.register(ID, CODEC);
        PayloadTypeRegistry.playS2C().register(OresMessage.TYPE, OresMessage.CODEC);
        // Not BEFORE: that is also asked by those who only want to know.
        PlayerBlockBreakEvents.AFTER.register((level, player, at, state, entity) -> {
            if (player instanceof ServerPlayer server
                    && state.is(ConventionalBlockTags.ORES)
                    && !Held.is(server)) {
                Trims.rule(server, OreSense.class)
                        .ifPresent(sense ->
                                RUNNING.put(
                                        server,
                                        new Search(
                                                server.serverLevel(),
                                                at.immutable(),
                                                state,
                                                sense.rule()
                                                        .blocks
                                                        .get(sense.step() - 1)
                                                        .intValue())));
            }
        });
    }

    private static List<Vec3i> around(int reach) {
        List<Vec3i> all = new ArrayList<>();
        for (int x = -reach; x <= reach; x++) {
            for (int y = -reach; y <= reach; y++) {
                for (int z = -reach; z <= reach; z++) {
                    int far = x * x + y * y + z * z;
                    if (far > 0 && far <= reach * reach) {
                        all.add(new Vec3i(x, y, z));
                    }
                }
            }
        }
        all.sort(Comparator.comparingDouble(offset -> offset.distSqr(Vec3i.ZERO)));
        return all;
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
        return Component.literal(RuleText.number(blocks, step));
    }

    static void tick(ServerPlayer player) {
        Search search = RUNNING.get(player);
        if (search == null) {
            return;
        }
        if (player.level() != search.level || Trims.rule(player, OreSense.class).isEmpty()) {
            RUNNING.remove(player);
            return;
        }
        ArmorConfig.Trims limits = ArmorConfig.file().get().trims();
        int end = Math.min(search.around.size(), search.next + limits.searchBlocks());
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        while (search.next < end && search.found.size() < limits.mostOresShown()) {
            at.setWithOffset(search.from, search.around.get(search.next++));
            LevelChunk chunk =
                    search.level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
            if (chunk != null && search.alike(chunk.getBlockState(at))) {
                search.found.add(at.immutable());
            }
        }
        if (search.next < search.around.size() && search.found.size() < limits.mostOresShown()) {
            return;
        }
        RUNNING.remove(player);
        if (!search.found.isEmpty() && ServerPlayNetworking.canSend(player, OresMessage.TYPE)) {
            ServerPlayNetworking.send(
                    player, new OresMessage(search.from, List.copyOf(search.found)));
            player.playNotifySound(
                    SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, 1.4F);
        }
    }
}
