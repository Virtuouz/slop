package io.github.virtuouz.slop.vigils.fire;

import io.github.virtuouz.slop.vigils.SlopVigils;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** What a campfire knows of itself. */
public final class VigilEntity extends BlockEntity {
    private @Nullable UUID id;
    private UUID owner = Util.NIL_UUID;
    private String ownerName = "";
    private String name = "";
    private boolean open = true;
    // Only for looks: which stance it comes from, and since when.
    private Stance from = Stance.OPEN;
    private long since = -Stance.MOVES;
    // In players' games: whether the server lets others take it.
    private boolean guarded = true;
    private @Nullable UUID taker;

    VigilEntity(BlockPos pos, BlockState state) {
        super(Vigil.ENTITY, pos, state);
    }

    public Stance from() {
        return from;
    }

    /** When it began to move, in the time of its level. */
    public long since() {
        return since;
    }

    boolean isOpen() {
        return open;
    }

    /** Whether they may take it away. On both sides, but the server's word counts. */
    boolean mayTake(Player player) {
        boolean guards =
                player instanceof ServerPlayer
                        ? SlopVigils.CONFIG.get().onlyOwnerBreaks()
                        : guarded;
        return !guards
                || owner.equals(Util.NIL_UUID)
                || owner.equals(player.getUUID())
                || player.isCreative() && player.hasPermissions(2);
    }

    // On the server

    /** The fire that this is. One that no player placed becomes one here. */
    Fire fire(ServerLevel level) {
        Fires fires = Fires.of(level.getServer());
        if (id == null) {
            id = UUID.randomUUID();
            setChanged();
        }
        Fire known = fires.get(id);
        Fire fire =
                new Fire(
                        id,
                        owner,
                        ownerName,
                        name,
                        GlobalPos.of(level.dimension(), worldPosition),
                        open,
                        known == null ? Guests.NONE : known.guests());
        fires.put(fire);
        return fire;
    }

    void placed(ServerLevel level, @Nullable ServerPlayer by, ItemStack stack) {
        id = UUID.randomUUID();
        owner = by == null ? Util.NIL_UUID : by.getUUID();
        ownerName = by == null ? "" : by.getGameProfile().getName();
        Component custom = stack.get(DataComponents.CUSTOM_NAME);
        name = custom == null ? "" : Fire.clean(custom.getString());
        open = !stack.getOrDefault(Vigil.CLOSED, false);
        changed(level);
        Fire fire = fire(level);
        if (by != null) {
            Known.teach(by, fire);
            Visits.show(by, fire);
        }
    }

    /** The part of the world it stands in was loaded, or it was just put there. */
    void loaded(ServerLevel level) {
        // Events are read after the first land.
        level.scheduleTick(worldPosition, Vigil.BLOCK, 30);
        if (id == null) {
            // Built by the world and not by a player. It joins the list with that tick.
            return;
        }
        Fire same = Fires.of(level.getServer()).get(id);
        if (same != null && !same.at().equals(GlobalPos.of(level.dimension(), worldPosition))) {
            // A copy, made by a command or a structure.
            id = null;
        }
        fire(level);
    }

    void change(ServerLevel level, String name, boolean open) {
        this.name = name;
        this.open = open;
        changed(level);
        fire(level);
        Vigil.refresh(level, worldPosition);
    }

    /** Somebody is about to take it along, so nobody has to tell them where it went. */
    void takenBy(Player player) {
        taker = player.getUUID();
    }

    void gone(ServerLevel level) {
        if (id != null) {
            ServerPlayer by =
                    taker == null ? null : level.getServer().getPlayerList().getPlayer(taker);
            if (by != null) {
                Known.forget(by, id);
            }
            Fires.of(level.getServer()).remove(level.getServer(), id);
        }
    }

    void moves(Stance from, long now) {
        this.from = from;
        since = now;
        setChanged();
    }

    private void changed(ServerLevel level) {
        setChanged();
        level.sendBlockUpdated(
                worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // Taken along

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!name.isEmpty()) {
            components.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        }
        if (!open) {
            components.set(Vigil.CLOSED, true);
        }
    }

    // Saved and sent

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (id != null) {
            tag.putUUID("id_of_fire", id);
        }
        tag.putUUID("owner", owner);
        tag.putString("owner_name", ownerName);
        tag.putString("name", name);
        tag.putBoolean("open", open);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        id = tag.hasUUID("id_of_fire") ? tag.getUUID("id_of_fire") : null;
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : Util.NIL_UUID;
        ownerName = tag.getString("owner_name");
        name = tag.getString("name");
        open = !tag.contains("open") || tag.getBoolean("open");
        if (tag.contains("since")) {
            since = tag.getLong("since");
            from = Stance.values()[Math.clamp(tag.getInt("from"), 0, 2)];
            guarded = tag.getBoolean("guarded");
        }
    }

    /** Players' games only hear what they show. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("owner", owner);
        tag.putLong("since", since);
        tag.putInt("from", from.ordinal());
        tag.putBoolean("guarded", SlopVigils.CONFIG.get().onlyOwnerBreaks());
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
