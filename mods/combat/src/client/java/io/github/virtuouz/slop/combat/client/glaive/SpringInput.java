package io.github.virtuouz.slop.combat.client.glaive;

import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.client.move.OwnMove;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.weapon.glaive.Glaive;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class SpringInput implements Glaive.Client {
    private boolean registered;
    private int sent = -1;

    @Override
    public void install() {
        io.github.virtuouz.slop.combat.impl.clip.DrawnMotion.braces(
                "slop_combat:glaive/main",
                node ->
                        node.equals("main_launch")
                                        || node.startsWith("spring_")
                                        || node.startsWith("rush_")
                                ? 7
                                : Glaive.replant(node) ? 6 : 0);
        io.github.virtuouz.slop.combat.impl.clip.DrawnMotion.contacts(
                "slop_combat:glaive/main",
                node -> {
                    if (Glaive.loading(node) || node.equals("main_launch")) return 1;
                    if (Glaive.replant(node)) return 0;
                    if (node.startsWith("spring_") || node.startsWith("rush_"))
                        return node.endsWith("_0") ? 0 : 2.5;
                    return Double.POSITIVE_INFINITY;
                });
        ClientTickEvents.END_CLIENT_TICK.register(game -> {
            if (!registered) {
                io.github.virtuouz.slop.core.client.look.HeldCurve.Registry.register(
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                                net.minecraft.resources.ResourceLocation.parse(
                                        "slop_weapons:glaive")),
                        GlaiveCurve::sample);
                registered = true;
            }
            var run = game.player == null ? null : OwnMove.predicted(game.player);
            if (run == null
                    || !Glaive.loading(run.node())
                    || !run.plan().id().toString().equals("slop_combat:glaive/main")) {
                sent = -1;
                return;
            }
            if (sent == run.action() || ClientRuns.now() < run.start() + 2) return;
            if (game.screen != null
                    || !game.options.keyAttack.isDown()
                    || ClientRuns.now() >= run.start() + 37) {
                sent = run.action();
                OwnMove.send(
                        InputMessage.Kind.RELEASE,
                        OwnMove.steering(),
                        game.screen == null ? 1 : -1);
            }
        });
    }
}
