package io.github.virtuouz.slop.mobaffixes.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.mobaffixes.Parts;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Cobwebs that remove themselves. The list is saved with the world, so a restart loses none. */
public final class TemporaryWebs {
    private record Web(BlockPos pos, long until) {
        private static final Codec<Web> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        BlockPos.CODEC.fieldOf("pos").forGetter(Web::pos),
                                        Codec.LONG.fieldOf("until").forGetter(Web::until))
                                .apply(i, Web::new));
    }

    private static final AttachmentType<List<Web>> WEBS =
            AttachmentRegistry.createPersistent(
                    SlopMobAffixes.id("temporary_webs"), Web.CODEC.listOf());

    private TemporaryWebs() {}

    static void register() {
        ServerTickEvents.END_WORLD_TICK.register(Parts.WEBS.world(TemporaryWebs::tick));
    }

    /** Places a web if there is only air there, and says whether it did. */
    public static boolean place(ServerLevel level, BlockPos pos, int ticks) {
        if (!level.isInWorldBounds(pos) || !level.getBlockState(pos).isAir()) {
            return false;
        }
        List<Web> webs = new ArrayList<>(level.getAttachedOrElse(WEBS, List.of()));
        webs.add(new Web(pos.immutable(), level.getGameTime() + ticks));
        level.setAttached(WEBS, List.copyOf(webs));
        level.setBlockAndUpdate(pos, Blocks.COBWEB.defaultBlockState());
        return true;
    }

    /** Whether a web here is one of these. */
    static boolean contains(ServerLevel level, BlockPos pos) {
        return level.getAttachedOrElse(WEBS, List.of()).stream()
                .anyMatch(web -> web.pos.equals(pos));
    }

    private static void tick(ServerLevel level) {
        List<Web> webs = level.getAttachedOrElse(WEBS, List.of());
        if (webs.isEmpty()) {
            return;
        }
        List<Web> kept = new ArrayList<>();
        for (Web web : webs) {
            // A web in an unloaded chunk waits until the chunk is back.
            if (web.until > level.getGameTime() || !level.isLoaded(web.pos)) {
                kept.add(web);
            } else if (level.getBlockState(web.pos).is(Blocks.COBWEB)) {
                level.removeBlock(web.pos, false);
            }
        }
        if (kept.size() != webs.size()) {
            level.setAttached(WEBS, kept.isEmpty() ? null : List.copyOf(kept));
        }
    }
}
