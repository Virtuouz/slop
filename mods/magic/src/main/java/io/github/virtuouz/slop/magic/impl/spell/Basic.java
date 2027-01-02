package io.github.virtuouz.slop.magic.impl.spell;

import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.fx.Fx;
import io.github.virtuouz.slop.core.api.gear.Volley;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.impl.Focus;
import io.github.virtuouz.slop.magic.impl.MagicConfig;
import io.github.virtuouz.slop.magic.impl.cast.ForceStaff;
import io.github.virtuouz.slop.magic.impl.cast.Prison;
import io.github.virtuouz.slop.weapons.impl.Enchanting;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** All branches of a release share its weapon and one hit for triggered effects. */
public record Basic(
        ItemStack weapon,
        Volley volley,
        ResourceLocation head,
        double damage,
        double push,
        float scale)
        implements SpellAction {
    public static Basic of(ServerPlayer player, double push, float scale) {
        var stack = player.getMainHandItem();
        return new Basic(
                stack.copy(),
                new Volley(player, stack, false),
                ForceStaff.isForceStaff(stack)
                        ? SlopMagic.id("blast")
                        : Weapons.data(stack).blade().orElse(SlopMagic.id("pronged_crystal")),
                Focus.stats(stack, player.level()).damage(),
                push,
                scale);
    }

    @Override
    public ResourceLocation type() {
        return SlopMagic.id("shot");
    }

    public boolean fire() {
        return head.equals(SlopMagic.id("brazier"));
    }

    public int color() {
        if (fire()) return 0xff672e;
        if (head.equals(SlopMagic.id("halo"))) return 0xffcf65;
        if (head.equals(SlopMagic.id("taloned_orb"))) return 0x72ffe1;
        return 0xc8a1ff;
    }

    public void shoot(Cast cast, MagicConfig.Bolt bolt) {
        if (head.equals(SlopMagic.id("blast"))) blast(cast);
        else if (head.equals(SlopMagic.id("halo")))
            wave(cast, cast.place().add(0, .7, 0), 3, "ring");
        else if (head.equals(SlopMagic.id("taloned_orb"))) wave(cast, cast.from(), 5, "spirits");
        else
            new Bolt(
                            bolt.speed() * (fire() ? .44 : 1.25),
                            bolt.range(),
                            fire() ? 2.5 : .9,
                            List.of(this))
                    .run(cast);
    }

    @Override
    public void run(Cast cast) {
        if (fire()) {
            Fx.play(cast.level(), SlopMagic.id("brazier_burst"), cast.place(), 0, 12);
            wave(cast, cast.place().subtract(cast.look().scale(.05)), 2.5, "flare");
        } else cast.target().ifPresent(target -> hit(cast, target));
    }

    private void blast(Cast cast) {
        var ray = Sight.firstBody(cast, 24, .125);
        var end = ray.end();
        var target = Sight.body(ray.hit());
        boolean heavy = scale > 1.5f;
        new SpellShape(
                        SpellShape.next(),
                        head,
                        cast.from(),
                        end.subtract(cast.from()),
                        0,
                        .25f,
                        0,
                        scale,
                        0,
                        0,
                        4)
                .show(cast);
        new SpellShape(
                        SpellShape.next(),
                        SlopMagic.id("splinters"),
                        end,
                        cast.look(),
                        target == null ? 0 : target.getId(),
                        1,
                        0,
                        scale,
                        0,
                        0,
                        8)
                .show(cast);
        Fx.play(cast.level(), SlopMagic.id(heavy ? "rupture_heavy" : "rupture"), end, 0, 20);
        cast.level()
                .playSound(
                        null,
                        cast.caster().blockPosition(),
                        SoundEvents.FIREWORK_ROCKET_BLAST,
                        SoundSource.PLAYERS,
                        1f,
                        .8f);
        if (target != null
                && Sight.mayHit(cast, ray.hit())
                && (!(target instanceof ServerPlayer p) || Sight.opponent(cast, p)))
            hit(cast.at(end).on(target), target);
    }

    private void wave(Cast cast, Vec3 center, double radius, String painter) {
        new SpellShape(
                        SpellShape.next(),
                        SlopMagic.id(painter),
                        center,
                        cast.look(),
                        0,
                        (float) radius,
                        0,
                        1,
                        0,
                        0,
                        9)
                .show(cast);
        int left = 16;
        for (var target :
                cast.level()
                        .getEntitiesOfClass(
                                LivingEntity.class, new AABB(center, center).inflate(radius))) {
            if (target == cast.caster() || !Sight.mayHit(cast, target)) continue;
            Vec3 at = target.getBoundingBox().getCenter();
            Vec3 delta = at.subtract(center);
            if (delta.lengthSqr() > radius * radius
                    || painter.equals("spirits") && delta.normalize().dot(cast.look()) < .8)
                continue;
            if (cast.level()
                            .clip(
                                    new ClipContext(
                                            center,
                                            at,
                                            ClipContext.Block.COLLIDER,
                                            ClipContext.Fluid.NONE,
                                            cast.caster()))
                            .getType()
                    != HitResult.Type.MISS) continue;
            hit(cast, target);
            if (--left == 0) break;
        }
    }

    private void hit(Cast cast, LivingEntity target) {
        var source = target.damageSources().source(BuiltIn.DAMAGE, cast.caster());
        float amount =
                Enchanting.damage(
                        cast.level().registryAccess(),
                        weapon,
                        (float) damage,
                        base ->
                                EnchantmentHelper.modifyDamage(
                                        cast.level(), weapon, target, source, base));
        if (head.equals(SlopMagic.id("blast")) && Effects.isBoss(target))
            amount *= (float) MagicConfig.get().force().bossDamage();
        float before = target.getHealth();
        Effects.damage(cast.caster(), target, cast.damage(amount), BuiltIn.DAMAGE);
        float lost = before - target.getHealth();
        if (lost > 0) {
            if (head.equals(SlopMagic.id("blast")) && !Prison.holds(target)) {
                if (target instanceof Mob mob)
                    Stagger.add(mob, cast.caster(), cast.source().blow() * 6);
                if (Effects.isBoss(target)) {
                    double shove = MagicConfig.get().force().boss();
                    if (shove > 0) {
                        target.setDeltaMovement(
                                target.getDeltaMovement()
                                        .add(
                                                Cast.ahead(cast.look(), target.getYRot())
                                                        .scale(shove * .45)));
                        target.hurtMarked = true;
                    }
                } else new Throw(push, List.of()).run(cast);
            }
            EnchantmentHelper.doPostAttackEffectsWithItemSource(
                    cast.level(), target, source, weapon);
            volley.hit(cast.caster(), target, lost);
        }
    }
}
