package io.github.virtuouz.slop.core.api.combat;

import io.github.virtuouz.slop.core.impl.Guard;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Whether a player may be moved in an unusual way just now, such as thrown high into the air or
 * taken through a wall. Whoever does that asks here first; walking, rolling, ender pearls and
 * chorus fruit don't. Only on the server thread.
 */
public final class MayMove {
    /**
     * @param by what wants to move them, such as {@code slop_armor:flow}, so that a rule can refuse
     *     some and allow others
     * @param to where to, if that is known already
     */
    public record Request(ServerPlayer player, ResourceLocation by, Optional<Vec3> to) {}

    private static final Component BROKEN = Component.translatable("slop_core.may_move.broken");
    private static final Component HELD = Component.translatable("slop_core.may_move.held");
    private static final int TELL_AGAIN = 20;

    // By ID, so that the first refusal doesn't depend on the order in which mods start.
    private static final Map<ResourceLocation, Function<Request, Optional<Component>>> RULES =
            new TreeMap<>();
    private static final Map<ServerPlayer, Integer> TOLD = new WeakHashMap<>();

    private MayMove() {}

    /**
     * Adds a rule. Call it once, while the mod starts.
     *
     * @param rule why not, for the player to read, or empty if it has no objection
     * @throws IllegalStateException if the ID is taken
     */
    public static void rule(ResourceLocation id, Function<Request, Optional<Component>> rule) {
        if (RULES.putIfAbsent(id, rule) != null) {
            throw new IllegalStateException("There is already a rule " + id);
        }
    }

    /**
     * Why not, or empty if the player may be moved. A rule that fails counts as a refusal: a leap
     * less is no harm. Whoever is {@link Held} is never moved.
     */
    public static Optional<Component> refusal(Request request) {
        if (Held.is(request.player())) {
            return Optional.of(HELD);
        }
        for (Function<Request, Optional<Component>> rule : RULES.values()) {
            Optional<Component> refusal =
                    Guard.get(rule, () -> rule.apply(request), Optional.of(BROKEN));
            if (refusal.isPresent()) {
                return refusal;
            }
        }
        return Optional.empty();
    }

    /** Whether the player may be moved. If not they are told why, at most once a second. */
    public static boolean ask(Request request) {
        Optional<Component> refusal = refusal(request);
        refusal.ifPresent(reason -> {
            ServerPlayer player = request.player();
            int now = player.server.getTickCount();
            Integer told = TOLD.get(player);
            if (told == null || now - told >= TELL_AGAIN) {
                TOLD.put(player, now);
                player.displayClientMessage(reason.copy().withStyle(ChatFormatting.GRAY), true);
            }
        });
        return refusal.isEmpty();
    }
}
