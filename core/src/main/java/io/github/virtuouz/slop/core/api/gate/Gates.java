package io.github.virtuouz.slop.core.api.gate;

import io.github.virtuouz.slop.core.impl.GateRules;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;

/**
 * Something is closed until its conditions hold. A gate is a data file, {@code
 * data/<namespace>/slop_gate/<path>.json}, with its conditions and a hint for the player. A gate
 * nobody defined is open, and so is one whose file is broken.
 */
public final class Gates {
    /**
     * @param hint for a closed gate, what to tell the player
     */
    public record Answer(boolean open, Optional<Component> hint) {
        public static final Answer OPEN = new Answer(true, Optional.empty());
    }

    private Gates() {}

    /** Whether a data pack supplied a readable gate of this name. */
    public static boolean exists(ResourceLocation id) {
        return GateRules.loaded().contains(id);
    }

    /** Is this open in this world? On the server thread; cheap enough for every spawn attempt. */
    public static Answer check(MinecraftServer server, ResourceLocation gate) {
        return check(server, gate, null);
    }

    /**
     * @param player who is trying, for gates that ask a player's record
     */
    public static Answer check(
            MinecraftServer server, ResourceLocation gate, @Nullable UUID player) {
        return GateRules.check(server, gate, player);
    }

    /**
     * The gate that whoever brings this entity into the world asks first: {@code
     * <namespace>:spawn/<path>}.
     */
    public static ResourceLocation spawnGate(EntityType<?> entity) {
        return EntityType.getKey(entity).withPrefix("spawn/");
    }

    /**
     * Tells which facts can't happen any more, such as for a miniboss that a mod's config has
     * switched off. A gate that can't open for that reason is named in the log when the server
     * starts. Call it once, when the mod loads.
     */
    public static void neverHappens(Predicate<ResourceLocation> facts) {
        GateRules.neverHappens(facts);
    }

    /** Shows a closed gate's hint to a player, above the hotbar. Does nothing for an open one. */
    public static void tell(ServerPlayer player, Answer answer) {
        // A style of the data file's own wins over this one.
        answer.hint()
                .ifPresent(hint ->
                        player.displayClientMessage(
                                Component.empty()
                                        .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)
                                        .append(hint),
                                true));
    }
}
