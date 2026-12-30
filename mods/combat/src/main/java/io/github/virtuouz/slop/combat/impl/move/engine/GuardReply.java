package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.move.Beat;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Profile.Response;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import io.github.virtuouz.slop.combat.impl.move.net.MoveHeader;
import io.github.virtuouz.slop.combat.impl.move.travel.Sync;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** A server-earned action. No press, combo, pair, ability or follow-up. */
public final class GuardReply implements Fighter {
    private static final Map<ServerPlayer, GuardReply> WAITING = new LinkedHashMap<>();
    private final ServerPlayer player;
    private final @Nullable InteractionHand shield;
    private final ItemStack main, off;
    private MoveHeader identity;

    private GuardReply(ServerPlayer player, @Nullable InteractionHand shield) {
        this.player = player;
        this.shield = shield;
        main = player.getMainHandItem();
        off = player.getOffhandItem();
        identity = Sync.identity(player);
    }

    public static void queue(ServerPlayer player, @Nullable InteractionHand shield) {
        WAITING.put(player, new GuardReply(player, shield));
    }

    static boolean pending(ServerPlayer player) {
        return WAITING.containsKey(player);
    }

    public static void cancel(ServerPlayer player) {
        WAITING.remove(player);
    }

    static void clear() {
        WAITING.clear();
    }

    /** At the end of a protection group, before the next due time. */
    public static void flush() {
        if (WAITING.isEmpty()) return;
        for (var reply : List.copyOf(WAITING.values())) {
            if (WAITING.remove(reply.player, reply)) {
                Blocks.spent(reply.player);
                reply.start();
            }
        }
    }

    private boolean current() {
        if (!Swings.canFight(player)
                || player.getMainHandItem() != main
                || player.getOffhandItem() != off) return false;
        var now = Sync.identity(player);
        return identity.visit().actor().equals(now.visit().actor())
                && identity.visit().generation() == now.visit().generation()
                && identity.equipment() == now.equipment();
    }

    private void start() {
        if (!current() || Engine.of(player).isPresent()) return;
        boolean face = shield != null;
        if (face
                ? !player.isBlocking() || player.getUsedItemHand() != shield
                : !Blocks.isUp(player) || main.isEmpty()) return;
        Response kind = face ? Response.SHIELD : Response.WEAPON;
        var data = player.registryAccess();
        var weapon = Weapon.of(player).orElse(null);
        if (weapon != null && weapon.refusal().isPresent()) return;
        var custom =
                weapon == null
                                || shield == InteractionHand.MAIN_HAND
                                || shield == null && !off.isEmpty()
                        ? null
                        : weapon.moves().guard().orElse(null);
        var root =
                custom != null
                        ? custom
                        : weapon != null && MoveData.declared(data, weapon.moves().light())
                                ? weapon.moves().light()
                                : ResourceLocation.parse(
                                        shield == InteractionHand.MAIN_HAND
                                                ? "slop_combat:shield_reply"
                                                : "slop_combat:guard_reply");
        var bundle = MoveData.bundle(data, root).result().orElse(null);
        if (bundle == null) return;
        var target = bundle.root().profile().rules().orElseThrow().binding().responses().get(kind);
        if (target == null) return;
        var plan = bundle.plans().get(target.graph());
        var part = plan.node(target.node());
        var node = plan.profile().rules().orElseThrow().nodes().get(target.node());
        double entry = bundle.supports().get(node.motion().support()).entries().get(target.entry());
        int delay = part.ticks() == 7 ? 2 : 0;
        if (entry != part.from()
                || part.ticks() != 5 + delay
                || plan.graph().clock().isPresent()
                || part.blows().size() != 1
                || part.flight().isPresent()
                || part.thrown().isPresent()
                || !node.exits().isEmpty()
                || node.milestone().isPresent()
                || node.budget().stagger() != 0) return;
        var blow = part.blows().getFirst();
        var stroke = node.blows().get(blow.id());
        var hand = shield == InteractionHand.OFF_HAND ? Graph.Side.OFF : Graph.Side.MAIN;
        if (blow.at().first() != 1 + delay
                || blow.at().end() != 2 + delay
                || !face && blow.interrupts()
                || stroke.hand() != hand
                || !stroke.surface().equals(face ? "face" : "edge")) return;
        var wish = Wish.of(player, target.graph(), Steering.NONE, false, true).orElse(null);
        if (wish == null) return;
        var state = PlayerMoves.state(player);
        Run run =
                Run.at(
                        state.action + 1,
                        plan,
                        wish,
                        target.node(),
                        -1,
                        StepWay.NONE,
                        PlayerMoves.now(player),
                        0,
                        0,
                        false);
        if (!run.entersInTime()) return;
        Sync.pin(player, bundle.manifest().revision(), target.entry(), entry, List.of());
        identity = Sync.identity(player);
        state.pinned = true;
        Engine.start(this, run);
    }

    @Override
    public ServerPlayer body() {
        return player;
    }

    @Override
    public boolean able(Run run) {
        return current()
                && (shield == null
                        ? !main.isEmpty()
                        : Blocks.isShield(player.getItemInHand(shield)));
    }

    @Override
    public boolean aims(Entity target) {
        return Targets.sweptUp(player, target)
                && player.level().getWorldBorder().isWithinBounds(target.blockPosition());
    }

    @Override
    public void beat(Run run, Beat beat, String name) {
        if (beat == Beat.NODE) {
            var state = PlayerMoves.state(player);
            state.action = run.action();
            state.body = null;
            state.blockedAt = PlayerMoves.NEVER;
            PlayerStrikes.enter(player, run);
        }
    }

    @Override
    public boolean strike(Run run, Graph.Blow blow, Contact contact, Entity victim) {
        if (shield == null) return PlayerStrikes.strike(player, run, blow, contact, victim);
        PlayerStrikes.shove(player, run, blow, contact, victim);
        return false;
    }
}
