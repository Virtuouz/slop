package io.github.virtuouz.slop.combat.impl.move.creature;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Beat;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import java.util.EnumSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Lets other mods' bosses and creatures do moves, through the core. */
public final class CreatureMoves implements MoveDriver.Engine {
    private int actions;

    private CreatureMoves() {}

    public static void register() {
        MoveDriver.provide(new CreatureMoves());
    }

    @Override
    public boolean start(
            Mob mob,
            ResourceLocation move,
            double speed,
            MoveDriver.Entry entry,
            MoveDriver.Doer doer) {
        EnumSet<Graph.From> from = EnumSet.of(mob.onGround() ? Graph.From.GROUND : Graph.From.AIR);
        Ask ask = new Ask(move, speed, 1, 1, mob.isLeftHanded(), from, Steering.NONE, entry);
        float faced = mob.getYRot();
        mob.setYRot(Mth.wrapDegrees(faced + (float) entry.turn()));
        boolean started = Engine.start(new Creature(mob, doer), ++actions, ask).isPresent();
        if (!started) {
            mob.setYRot(faced);
        }
        return started;
    }

    @Override
    public boolean busy(Mob mob) {
        return Engine.of(mob).isPresent();
    }

    @Override
    public void stop(Mob mob) {
        Engine.stop(mob);
    }

    private record Creature(Mob mob, MoveDriver.Doer doer) implements Fighter {
        @Override
        public LivingEntity body() {
            return mob;
        }

        @Override
        public boolean able(Run run) {
            return doer.goesOn();
        }

        @Override
        public boolean aims(Entity target) {
            return target.isAlive() && !target.isSpectator() && doer.mayHit(target);
        }

        @Override
        public boolean strike(Run run, Graph.Blow blow, Contact contact, Entity victim) {
            return doer.strike(
                    new MoveDriver.Strike(
                            victim,
                            blow.id(),
                            blow.damage() * contact.power(),
                            blow.stagger() * contact.power(),
                            contact.place()));
        }

        @Override
        public void beat(Run run, Beat beat, String name) {
            switch (beat) {
                case NODE -> doer.begins(name);
                case STRIKE -> doer.strikes(name);
                case LEAVE -> doer.leaves(name);
                case BACK -> doer.returns(name);
            }
        }

        @Override
        public void over(Run run, End end) {
            doer.over(end == End.DONE);
        }
    }
}
