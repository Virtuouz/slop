package io.github.virtuouz.slop.combat.impl.weapon.battleaxe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.combat.impl.ability.States;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponSettings;
import io.github.virtuouz.slop.combat.impl.weapon.Wounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;

public final class BattleAxe implements WeaponRule {
    private record Settings(int duration, float portion, float main, float special) {}

    private final WeaponSettings<Settings> settings =
            new WeaponSettings<>(
                    kind(),
                    RecordCodecBuilder.create(i ->
                            i.group(
                                            Codec.intRange(1, 72000)
                                                    .fieldOf("duration")
                                                    .forGetter(Settings::duration),
                                            Codec.floatRange(0, 1)
                                                    .fieldOf("portion")
                                                    .forGetter(Settings::portion),
                                            Codec.floatRange(0, 1024)
                                                    .fieldOf("main_payment")
                                                    .forGetter(Settings::main),
                                            Codec.floatRange(0, 1024)
                                                    .fieldOf("special_payment")
                                                    .forGetter(Settings::special))
                                    .apply(i, Settings::new)));
    private final java.util.Map<ServerPlayer, Run> paid = new java.util.WeakHashMap<>();
    private static final ResourceLocation FRENZY = ResourceLocation.parse("slop_combat:frenzy");

    private static final class Rhythm {
        int last = -100, rushed, trade;
        java.util.UUID attacker;
    }

    private final java.util.Map<ServerPlayer, Rhythm> players = new java.util.WeakHashMap<>();

    @Override
    public void pressed(ServerPlayer player, Run current, PressResult result) {
        var r = players.computeIfAbsent(player, k -> new Rhythm());
        if (current != null && player.tickCount - r.last < 6) r.rushed = player.tickCount + 12;
        r.last = player.tickCount;
    }

    private boolean rushed(ServerPlayer player) {
        var r = players.get(player);
        return r != null && r.rushed > player.tickCount;
    }

    @Override
    public double force(ServerPlayer player, Run run, Entity victim) {
        if (rushed(player)) return .38;
        var r = players.get(player);
        boolean counter =
                r != null
                        && r.trade >= player.tickCount
                        && victim.getUUID().equals(r.attacker)
                        && Wounds.view(player).debt() > 0;
        // Leave room for the head on a counter. Crowding the target catches the haft.
        double reach = player.position().distanceTo(victim.position());
        double room = Math.clamp((reach - 1.65) / .40, 0, 1);
        return counter ? .59 + .80 * room : .56;
    }

    @Override
    public String kind() {
        return "slop_combat:battle_axe";
    }

    @Override
    public float incoming(ServerPlayer player, DamageSource source, float amount) {
        float loss = Wounds.split(player, source, amount, settings.get(player).portion);
        if (loss < amount && source.getEntity() != null) {
            var r = players.computeIfAbsent(player, k -> new Rhythm());
            r.trade = player.tickCount + 16;
            r.attacker = source.getEntity().getUUID();
        }
        return loss;
    }

    @Override
    public void hit(ServerPlayer player, Run run, Graph.Blow blow, Entity victim) {
        if (!player.isAlive() || !(victim instanceof net.minecraft.world.entity.LivingEntity))
            return;
        Run last = paid.put(player, run);
        if (last != null && last.sameVisit(run) && last.start() == run.start()) return;
        boolean release = run.node().equals("release");
        int links =
                run.node().startsWith("follow_") ? Math.min(4, Wounds.view(player).links() + 1) : 1;
        if (release || run.node().endsWith("_4") || run.part().links().isEmpty()) links = 0;
        var data = settings.get(player);
        Wounds.contact(
                player,
                data.duration,
                rushed(player) ? .25f : release ? data.special : data.main,
                links);
        States.give(player, FRENZY, player, null, false);
    }
}
