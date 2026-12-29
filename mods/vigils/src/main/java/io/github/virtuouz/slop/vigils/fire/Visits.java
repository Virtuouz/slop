package io.github.virtuouz.slop.vigils.fire;

import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.journey.Journeys;
import io.github.virtuouz.slop.vigils.net.Messages;
import io.github.virtuouz.slop.vigils.obol.Obol;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What a player does at a fire: resting, looking at the list, setting out, changing their own. */
public final class Visits {
    /** From this far somebody still counts as being at a fire. */
    static final double REACH = 8;

    // As many lines as fit well into one message, far more than anybody reads.
    private static final int LINES = 1000;
    // Every wish costs a look at all fires, so a game that floods the server isn't heard.
    private static final int WISHES = 6;
    private static final int WISHES_WITHIN = 20;
    private static final Map<ServerPlayer, Wishes> WISHED = new WeakHashMap<>();

    /** How many there were since a tick. */
    private record Wishes(int since, int count) {}

    private Visits() {}

    public static void tell(ServerPlayer player, Component what) {
        Messages.tell(player, what);
    }

    /** They used the block. */
    static void use(ServerPlayer player, VigilEntity vigil) {
        if (Held.is(player) || player.isSpectator() || Journeys.isOn(player)) {
            return;
        }
        Fire fire = vigil.fire(player.serverLevel());
        if (!fire.letsIn(player)) {
            tell(player, Component.translatable("slop_vigils.why.private_here", owner(fire)));
        } else if (knows(player, fire)) {
            show(player, fire);
        } else if (BloodMoon.isOver(player.serverLevel())) {
            tell(player, Component.translatable("slop_vigils.why.out_here"));
        } else {
            Journeys.start(player, new RestTrip(player.server, fire))
                    .ifPresent(why -> tell(player, why));
        }
    }

    /**
     * They held something to the block that carries an ember.
     *
     * @return false if they have to rest here first, or may not
     */
    static boolean takeEmber(ServerPlayer player, InteractionHand hand, VigilEntity vigil) {
        if (Held.is(player) || player.isSpectator() || Journeys.isOn(player)) {
            return true;
        }
        Fire fire = vigil.fire(player.serverLevel());
        if (!fire.letsIn(player) || !knows(player, fire)) {
            return false;
        }
        EmberItem.take(player, hand, fire);
        return true;
    }

    static Component owner(Fire fire) {
        return Component.literal(fire.ownerName().isEmpty() ? "?" : fire.ownerName());
    }

    /** Whether they may travel to it, as far as knowing goes. */
    static boolean knows(ServerPlayer player, Fire fire) {
        return !SlopVigils.CONFIG.get().needsResting()
                || fire.belongsTo(player)
                || Known.knows(player, fire.id());
    }

    /** Opens the window at this fire. */
    static void show(ServerPlayer player, Fire here) {
        Messages.send(player, list(player, here, true));
        Obol.giveFirst(player);
    }

    /** The fire they stand at, if it is there and they may use it. */
    private static @Nullable Fire at(ServerPlayer player, UUID id) {
        Fire fire = Fires.of(player.server).get(id);
        return fire != null && isAt(player, fire) && fire.letsIn(player) ? fire : null;
    }

    static boolean isAt(ServerPlayer player, Fire fire) {
        return fire.at().dimension() == player.level().dimension()
                && player.isAlive()
                && player.position().distanceToSqr(Vec3.atCenterOf(fire.at().pos()))
                        <= REACH * REACH
                && player.level().getBlockState(fire.at().pos()).is(Vigil.BLOCK);
    }

    // What their games ask for

    /** Whether this wish is one too many within a second. */
    public static boolean tooFast(ServerPlayer player) {
        int now = player.server.getTickCount();
        Wishes last = WISHED.get(player);
        if (last == null || now - last.since >= WISHES_WITHIN) {
            WISHED.put(player, new Wishes(now, 1));
            return false;
        }
        WISHED.put(player, new Wishes(last.since, last.count + 1));
        return last.count >= WISHES;
    }

    public static void travel(ServerPlayer player, UUID from, UUID to) {
        if (tooFast(player)) {
            return;
        }
        Fire here = at(player, from);
        Fire there = Fires.of(player.server).get(to);
        if (here == null) {
            tell(player, Component.translatable("slop_vigils.why.not_at_fire"));
        } else if (there == null) {
            tell(player, Component.translatable("slop_vigils.why.gone"));
            Messages.send(player, list(player, here, false));
        } else {
            Optional<Component> why = Journeys.start(player, new FireTrip(player, here, there));
            why.ifPresent(reason -> {
                tell(player, reason);
                Messages.send(player, list(player, here, false));
            });
        }
    }

    public static void change(ServerPlayer player, UUID id, String name, boolean open) {
        if (tooFast(player)) {
            return;
        }
        Fire fire = at(player, id);
        if (fire == null
                || !fire.belongsTo(player)
                || !(player.serverLevel().getBlockEntity(fire.at().pos())
                        instanceof VigilEntity vigil)) {
            tell(player, Component.translatable("slop_vigils.not_yours"));
            return;
        }
        vigil.change(player.serverLevel(), Fire.clean(name), open);
        Messages.send(player, list(player, vigil.fire(player.serverLevel()), false));
    }

    /** The owner takes back every invitation. */
    public static void sendGuestsAway(ServerPlayer player, UUID id) {
        if (tooFast(player)) {
            return;
        }
        Fire fire = at(player, id);
        if (fire == null || !fire.belongsTo(player)) {
            tell(player, Component.translatable("slop_vigils.not_yours"));
            return;
        }
        Fires fires = Fires.of(player.server);
        fires.sendGuestsAway(id);
        Messages.send(player, list(player, fires.get(id), false));
    }

    public static void forget(ServerPlayer player, UUID at, UUID id) {
        if (tooFast(player)) {
            return;
        }
        Known.forget(player, id);
        Fire here = at(player, at);
        if (here != null) {
            Messages.send(player, list(player, here, false));
        }
    }

    // The list

    /** What this player reads at a fire. */
    public static Messages.FireList listFor(ServerPlayer player, Fire here) {
        return list(player, here, false);
    }

    private static Messages.FireList list(ServerPlayer player, Fire here, boolean opens) {
        List<Messages.Entry> others = new ArrayList<>();
        Fires fires = Fires.of(player.server);
        Set<UUID> known = new HashSet<>();
        Known.of(player).forEach(entry -> known.add(entry.id()));
        for (Fire fire : fires.all()) {
            boolean shown =
                    known.contains(fire.id())
                            || fire.belongsTo(player)
                            || fire.open() && !SlopVigils.CONFIG.get().needsResting();
            if (shown && !fire.id().equals(here.id()) && others.size() < LINES) {
                others.add(entry(player, fire));
            }
        }
        for (Known lost : Known.of(player)) {
            if (fires.get(lost.id()) == null && others.size() < LINES) {
                others.add(
                        new Messages.Entry(
                                lost.id(),
                                lost.name(),
                                lost.ownerName(),
                                lost.at(),
                                Messages.State.GONE,
                                false));
            }
        }
        return new Messages.FireList(
                opens,
                entry(player, here),
                here.open(),
                here.belongsTo(player) && Guests.invited()
                        ? here.guests().all().size()
                        : Messages.FireList.NO_GUESTS,
                (int) Journeys.rest(player),
                others);
    }

    private static Messages.Entry entry(ServerPlayer player, Fire fire) {
        var level = Fires.level(player.server, fire);
        GlobalPos at = fire.at();
        Messages.State state =
                level == null
                        ? Messages.State.GONE
                        : !fire.letsIn(player)
                                ? Messages.State.PRIVATE
                                : BloodMoon.isOver(level)
                                        ? Messages.State.OUT
                                        : Messages.State.READY;
        return new Messages.Entry(
                fire.id(), fire.name(), fire.ownerName(), at, state, fire.belongsTo(player));
    }
}
