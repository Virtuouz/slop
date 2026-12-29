package io.github.virtuouz.slop.vigils.fire;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.event.LastCamp;
import io.github.virtuouz.slop.vigils.SlopVigils;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.BedPart;

/**
 * A fire a player knows, as they last heard of it. It is saved with the player and stays when the
 * fire is gone, so that the list can say so.
 *
 * @param told whether they have been told that it is gone
 */
public record Known(UUID id, String name, String ownerName, GlobalPos at, boolean told) {
    private static final Codec<Known> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    UUIDUtil.CODEC.fieldOf("id").forGetter(Known::id),
                                    Codec.STRING.fieldOf("name").forGetter(Known::name),
                                    Codec.STRING.fieldOf("owner_name").forGetter(Known::ownerName),
                                    GlobalPos.CODEC.fieldOf("at").forGetter(Known::at),
                                    Codec.BOOL
                                            .optionalFieldOf("told", false)
                                            .forGetter(Known::told))
                            .apply(i, Known::new));

    private static final AttachmentType<List<Known>> ALL =
            AttachmentRegistry.create(
                    SlopVigils.id("known"),
                    builder -> builder.persistent(CODEC.listOf()).copyOnDeath());

    public static void register() {
        LastCamp.provideLooks(Known::camp);
        ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> tellOfLost(handler.player));
    }

    private static Optional<LastCamp.Look> camp(ServerPlayer player) {
        Fires fires = Fires.of(player.server);
        for (Known known : of(player).reversed()) {
            Fire fire = fires.get(known.id());
            if (fire != null && fire.belongsTo(player)) return Optional.of(look(player, fire));
        }
        return fires.all().stream()
                .filter(f -> f.belongsTo(player))
                .reduce((a, b) -> b)
                .map(f -> look(player, f));
    }

    private static LastCamp.Look look(ServerPlayer player, Fire fire) {
        var state =
                Vigil.BLOCK
                        .defaultBlockState()
                        .setValue(Vigil.STANCE, fire.open() ? Stance.OPEN : Stance.CLOSED);
        var level = Fires.level(player.server, fire);
        var at = fire.at().pos();
        var bed = BlockPos.ZERO;
        var foot = Direction.SOUTH;
        var chest = BlockPos.ZERO;
        if (level != null) {
            for (var pos : BlockPos.withinManhattan(at, 3, 0, 3)) {
                if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null)
                    continue;
                var block = level.getBlockState(pos);
                if (pos.equals(at) && block.is(Vigil.BLOCK))
                    state = state.setValue(Vigil.FACING, block.getValue(Vigil.FACING));
                if (bed.equals(BlockPos.ZERO)
                        && block.getBlock() instanceof BedBlock
                        && block.getValue(BedBlock.PART) == BedPart.HEAD) {
                    bed = pos.subtract(at);
                    foot = block.getValue(BedBlock.FACING).getOpposite();
                }
                if (chest.equals(BlockPos.ZERO) && block.getBlock() instanceof ChestBlock)
                    chest = pos.subtract(at);
            }
        }
        return new LastCamp.Look(state, bed, foot, chest);
    }

    public static List<Known> of(ServerPlayer player) {
        return player.getAttachedOrElse(ALL, List.of());
    }

    public static boolean knows(ServerPlayer player, UUID fire) {
        return of(player).stream().anyMatch(known -> known.id.equals(fire));
    }

    /**
     * Teaches a player this fire.
     *
     * @return whether they didn't know it before
     */
    public static boolean teach(ServerPlayer player, Fire fire) {
        boolean fresh = !knows(player, fire.id());
        List<Known> all = new ArrayList<>(of(player));
        all.removeIf(known -> known.id.equals(fire.id()));
        all.add(new Known(fire.id(), fire.name(), fire.ownerName(), fire.at(), false));
        player.setAttached(ALL, List.copyOf(all));
        return fresh;
    }

    public static void forget(ServerPlayer player, UUID fire) {
        List<Known> left = of(player).stream().filter(known -> !known.id.equals(fire)).toList();
        if (left.size() < of(player).size()) {
            player.setAttached(ALL, left);
        }
    }

    /** Says once of each fire that has gone out for good. */
    static void tellOfLost(ServerPlayer player) {
        Fires fires = Fires.of(player.server);
        List<Known> all = new ArrayList<>(of(player));
        boolean changed = false;
        for (int i = 0; i < all.size(); i++) {
            Known known = all.get(i);
            Fire fire = fires.get(known.id);
            if (fire != null) {
                // Back after a crash, or called something else.
                Known now = new Known(fire.id(), fire.name(), fire.ownerName(), fire.at(), false);
                changed |= !now.equals(known);
                all.set(i, now);
            } else if (!known.told) {
                all.set(i, new Known(known.id, known.name, known.ownerName, known.at, true));
                changed = true;
                player.sendSystemMessage(
                        Component.translatable("slop_vigils.lost", known.title())
                                .withStyle(ChatFormatting.GRAY));
            }
        }
        if (changed) {
            player.setAttached(ALL, List.copyOf(all));
        }
    }

    public Component title() {
        return Fire.title(name, ownerName);
    }
}
