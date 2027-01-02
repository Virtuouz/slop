package io.github.virtuouz.slop.combat.impl.weapon.sword;

import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponActions;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.core.api.combat.Abilities;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;

/** Routes the two inputs outside Graph.From. No passive damage or status mechanic. */
public final class Sword implements WeaponRule {
    // Ordinary sword swings cut through a crowd, but spend most of their force
    // on the first body. A separate entry per actor isolates simultaneous cuts.
    private final java.util.Map<ServerPlayer, Integer> struck = new java.util.WeakHashMap<>();

    @Override
    public double force(ServerPlayer player, Run run, Entity victim) {
        return struck.getOrDefault(player, -1) == run.action() ? .75 : 1;
    }

    @Override
    public void hit(ServerPlayer player, Run run, Graph.Blow blow, Entity victim) {
        if (run.part().blows().size() == 1 && run.plan().id().getPath().equals("sword_kit/main"))
            struck.put(player, run.action());
    }

    public Sword() {
        var skills =
                List.of(
                        ResourceLocation.parse("slop_combat:answer"),
                        ResourceLocation.parse("slop_combat:feint"));
        Abilities.own(
                Abilities.GEM + 1, (data, stack) -> stack.is(ItemTags.SWORDS) ? skills : List.of());
    }

    @Override
    public String kind() {
        return "slop_combat:sword_kit";
    }

    @Override
    public String redirect(ServerPlayer player, Run run) {
        if (run.node().equals("main") && run.ask().held().code() == 3) return "forward";
        if (run.node().equals("jump") && player.isSprinting()) return "wheel";
        return null;
    }

    @Override
    public void entered(ServerPlayer player, Run run) {
        struck.remove(player);
        if (run.node().equals("answer")) WeaponActions.guard(player, 0, 10, 14);
    }

    @Override
    public Resolution beforeHit(
            ServerPlayer player, Run run, Graph.Blow blow, Contact contact, Entity victim) {
        if (run.node().equals("answer") && !WeaponActions.counter(player, victim.getUUID()))
            return Resolution.MISS;
        return Resolution.NORMAL;
    }

    @Override
    public void over(ServerPlayer player, Run run) {
        struck.remove(player);
        if (run.node().equals("answer")) WeaponActions.cancelGuard(player);
    }
}
