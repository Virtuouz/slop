package io.github.virtuouz.slop.combat.test;

import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.ability.*;
import io.github.virtuouz.slop.combat.impl.weapon.*;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class QuirksGameTest implements FabricGameTest {
    private static final ResourceLocation KEY = ResourceLocation.parse("slop_combat_test:token");

    private static class Pair {
        final ServerPlayer a, b;
        final GameTestHelper t;

        Pair(GameTestHelper test) {
            t = test;
            a = StaggerGameTest.player(t);
            b = StaggerGameTest.player(t);
            for (int z = 1; z <= 6; z++)
                for (int x = 1; x <= 5; x++) t.setBlock(x, 1, z, Blocks.STONE);
            a.setPos(t.absoluteVec(new Vec3(2.5, 2, 1.5)));
            b.setPos(t.absoluteVec(new Vec3(4.5, 2, 1.5)));
            a.setXRot(0);
            a.setYRot(0);
        }

        void end() {
            var players = t.getLevel().getServer().getPlayerList();
            if (!a.isRemoved()) players.remove(a);
            if (!b.isRemoved()) players.remove(b);
            t.succeed();
        }

        Mob mob(int z) {
            return t.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(2.5, 2, z + .5));
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "quirks")
    public void edgesAndBanks(GameTestHelper t) {
        var p = new Pair(t);
        var target = p.mob(3);
        t.runAfterDelay(
                3,
                () -> {
                    Vec3 at = target.getBoundingBox().getCenter();
                    Vec3 from = at.add(-1, 0, 0), to = at.add(1, 0, 0);
                    var chain = new LivePass.Part("chain", 1, .04, .5, 2);
                    var blade = new LivePass.Part("blade", 2, .04, 1, 1);
                    var parts =
                            List.of(
                                    new LivePass.Segment(chain, from, from, to, to),
                                    new LivePass.Segment(blade, from, from, to, to));
                    var pass = new LivePass();
                    var late = new LivePass();
                    late.collect(p.a, List.of(parts.getFirst()));
                    late.collect(p.a, List.of(parts.getLast()));
                    t.assertTrue(
                            late.finish().getFirst().part() == blade && late.finish().isEmpty(),
                            "Later edge wins");
                    var hits = pass.sweep(p.a, parts);
                    t.assertTrue(
                            hits.size() == 1 && hits.getFirst().part() == blade, "Blade priority");
                    t.assertTrue(pass.sweep(p.a, parts).isEmpty(), "Once in this pass");
                    t.assertTrue(new LivePass().sweep(p.a, parts).size() == 1, "New pass");
                    var a = WeaponSession.of(p.a);
                    var b = WeaponSession.of(p.b);
                    float health = target.getHealth();
                    for (int i = 1; i <= 3; i++) a.defer(target, at, i, 1, 10, 2, 4);
                    b.defer(target, at, 2, 1, 3, 1, 1);
                    t.assertTrue(
                            a.bank().size() == 2
                                    && a.bank().getFirst().damage() == 2
                                    && target.getHealth() == health,
                            "Store without damaging");
                    t.assertTrue(
                            a.open(.2) == 1 && a.open(.2) == 0 && target.getHealth() < health,
                            "Atomic payout");
                    t.assertTrue(b.bank().size() == 1, "Independent lines");
                });
        t.runAfterDelay(
                7,
                () -> {
                    t.assertTrue(WeaponSession.of(p.b).bank().isEmpty(), "Expired");
                    p.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "quirks")
    public void headAndBrace(GameTestHelper t) {
        var p = new Pair(t);
        var boss = t.spawnWithNoFreeWill(EntityType.PIG, new Vec3(2.5, 2, 4.5));
        t.runAfterDelay(
                3,
                () -> {
                    var h = new Head(p.a, p.a.getEyePosition());
                    Vec3 start = boss.position();
                    var contact = h.advance(boss.getBoundingBox().getCenter(), 0, true);
                    t.assertTrue(contact.body() == boss && h.attached(), "Boss anchor");
                    t.assertTrue(!WeaponSession.of(p.b).hold(boss, 3, 1), "Boss cannot be carried");
                    t.assertTrue(Head.vault(p.a, contact, 5, new Vec3(0, .4, 0), 1), "Push off");
                    t.assertTrue(boss.position().equals(start), "No boss displacement");
                    var last = h.position();
                    boss.setPos(start.add(.5, 0, 0));
                    t.assertTrue(
                            Math.abs(h.position().x - last.x - .5) < .001, "Local point follows");
                    t.assertTrue(h.tow(.2, .1), "Boots follow independently");
                    h.show(0, 4);
                    t.assertTrue(
                            Cables.view(p.a).size() == 1 && Cables.view(p.b).isEmpty(),
                            "Owner cable");
                    h.release();
                    t.assertTrue(
                            !h.attached() && h.recall(1).equals(p.a.getEyePosition()),
                            "Release and catch");
                    var floor =
                            Head.trace(p.b, p.b.getEyePosition(), p.b.position().add(0, -1, 0), 0);
                    t.assertTrue(Head.vault(p.b, floor, 2, new Vec3(0, .5, 0), 0), "Ground brace");
                    p.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "quirks")
    public void collideAndNail(GameTestHelper t) {
        var p = new Pair(t);
        var body = p.mob(3);
        var other = p.mob(5);
        t.runAfterDelay(
                3,
                () -> {
                    var a = WeaponSession.of(p.a);
                    var b = WeaponSession.of(p.b);
                    t.assertTrue(!a.nail(body, 10, 0), "Needs prior stagger");
                    t.assertTrue(a.hold(body, 10, 0) && !b.hold(body, 10, 0), "Only one carrier");
                    var hit = a.drive(body, other.position(), 3, 2, 1);
                    t.assertTrue(
                            hit.other() == other
                                    && body.getHealth() < body.getMaxHealth()
                                    && other.getHealth() < other.getMaxHealth(),
                            "Moving body strikes another");
                    t.setBlock(2, 2, 2, Blocks.STONE);
                    t.assertTrue(b.hold(body, 10, 0), "Released after impact");
                    t.assertTrue(b.drive(body, p.a.position(), 4, 1, 0).wall(), "Wall collision");
                    other.setOnGround(true);
                    Stagger.add(other, p.b, 100);
                    t.assertTrue(a.nail(other, 5, 1) && !b.nail(other, 5, 1), "One nail");
                    p.a.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                    t.assertTrue(!WeaponSession.nailed(other), "Unequip frees victim");
                    p.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "quirks")
    public void dashAndGrants(GameTestHelper t) {
        var p = new Pair(t);
        var target = p.mob(5);
        var gated = new Ability(Ability.Sort.ALONE, 0, Optional.empty(), List.of(), 1, 6);
        var two = new Ability(Ability.Sort.ALONE, .4, Optional.empty(), List.of(), 2, 0);
        var id = KEY.withSuffix("_pair");
        Cooldowns.spend(p.b, id, two);
        t.runAfterDelay(
                3,
                () -> {
                    t.assertTrue(Cooldowns.available(p.b, id, two) == 1, "One left");
                    Cooldowns.spend(p.b, id, two);
                    t.assertTrue(Cooldowns.left(p.b, id, two) > 0, "Both resting");
                    t.assertTrue(Cooldowns.left(p.a, KEY, gated) > 0, "Starts dark");
                    Grants.arm(p.a, KEY, 6);
                    t.assertTrue(
                            Cooldowns.left(p.a, KEY, gated) == 0 && !Grants.active(p.b, KEY),
                            "One owner");
                    var a = WeaponSession.of(p.a);
                    t.setBlock(2, 3, 3, Blocks.STONE);
                    t.assertTrue(!a.dash(7, 3, false), "Wall blocks aim");
                    t.setBlock(2, 3, 3, Blocks.AIR);
                    t.setBlock(2, 1, 3, Blocks.AIR);
                    t.assertTrue(a.dash(7, 3, true), "Visible target");
                    Cooldowns.spend(p.a, KEY, gated);
                    t.assertTrue(!Grants.active(p.a, KEY), "Spent");
                });
        t.runAfterDelay(
                9,
                () -> {
                    t.assertTrue(Cooldowns.available(p.b, id, two) == 1, "First clock done");
                    t.assertTrue(
                            p.a.getZ() < target.getZ() - 1 && p.a.getZ() > p.b.getZ(),
                            "Gap stops dash");
                });
        t.runAfterDelay(
                12,
                () -> {
                    t.assertTrue(Cooldowns.available(p.b, id, two) == 2, "Second clock done");
                    p.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "quirks", timeoutTicks = 130)
    public void realGearStaysPut(GameTestHelper t) {
        var p = new Pair(t);
        var mob = p.mob(3);
        var helmet = new ItemStack(Items.DIAMOND_HELMET);
        var shield = new ItemStack(Items.SHIELD);
        mob.setItemSlot(EquipmentSlot.HEAD, helmet);
        p.a.setItemSlot(EquipmentSlot.OFFHAND, shield);
        t.runAfterDelay(
                3,
                () -> {
                    t.assertTrue(mob.getArmorValue() >= 3, "Wearing helmet");
                    int before = mob.getArmorValue();
                    t.assertTrue(
                            Torn.tear(mob, EquipmentSlot.HEAD, new Vec3(.1, 0, 0))
                                    && Torn.tear(p.a, EquipmentSlot.OFFHAND, Vec3.ZERO),
                            "Tear");
                    t.assertTrue(
                            mob.getArmorValue() == before - 3
                                    && mob.getItemBySlot(EquipmentSlot.HEAD) == helmet
                                    && Torn.inactive(p.a, EquipmentSlot.OFFHAND),
                            "Disabled in slot");
                    p.a.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                });
        t.runAfterDelay(
                52,
                () ->
                        t.assertTrue(
                                Torn.inactive(mob, EquipmentSlot.HEAD)
                                        && !Torn.hidden(p.a, EquipmentSlot.OFFHAND),
                                "Still disabled, replacement visible"));
        t.runAfterDelay(
                54,
                () ->
                        t.assertTrue(
                                !Torn.inactive(mob, EquipmentSlot.HEAD)
                                        && Torn.hidden(mob, EquipmentSlot.HEAD)
                                        && mob.getArmorValue() >= 3
                                        && !Torn.tear(mob, EquipmentSlot.HEAD, Vec3.ZERO),
                                "Recovered while hidden"));
        t.runAfterDelay(
                104,
                () -> {
                    t.assertTrue(
                            !Torn.hidden(mob, EquipmentSlot.HEAD)
                                    && mob.getItemBySlot(EquipmentSlot.HEAD) == helmet
                                    && helmet.getDamageValue() == 0
                                    && shield.getDamageValue() == 0,
                            "Original undamaged");
                    p.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "quirks")
    public void disconnectAndDeath(GameTestHelper t) {
        var p = new Pair(t);
        var body = p.mob(3);
        var a = WeaponSession.of(p.a);
        var b = WeaponSession.of(p.b);
        var mark = ResourceLocation.parse("slop_combat_test:opening");
        t.runAfterDelay(
                3,
                () -> {
                    a.hold(body, 10, 0);
                    for (var player : List.of(p.a, p.b)) {
                        Grants.arm(player, KEY, 20);
                        t.assertTrue(
                                WeaponSession.of(player).mark(body, mark) == 1, "Mark created");
                        WeaponSession.of(player).defer(body, body.position(), 1, 1, 20, 1, 1);
                        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                        Torn.tear(player, EquipmentSlot.HEAD, Vec3.ZERO);
                    }
                    p.a.kill();
                    t.getLevel().getServer().getPlayerList().remove(p.b);
                });
        t.runAfterDelay(
                6,
                () -> {
                    t.assertTrue(
                            !a.active() && !b.active() && a.bank().isEmpty() && b.bank().isEmpty(),
                            "Released");
                    for (var player : List.of(p.a, p.b)) {
                        t.assertTrue(
                                !Grants.active(player, KEY)
                                        && !Torn.hidden(player, EquipmentSlot.HEAD)
                                        && States.count(body, mark, player) == 0,
                                "Cleared");
                    }
                    p.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "quirks")
    public void creditedKill(GameTestHelper t) {
        var p = new Pair(t);
        var body = p.mob(3);
        p.a.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BRICK));
        p.b.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BRICK));
        t.runAfterDelay(
                3,
                () -> {
                    t.assertTrue(AbilityData.slot(p.a, 1).equals(Optional.of(KEY)), "Bound event");
                    body.hurt(p.a.damageSources().playerAttack(p.a), 200);
                    t.assertTrue(
                            Grants.active(p.a, KEY) && !Grants.active(p.b, KEY), "Killer only");
                });
        t.runAfterDelay(
                10,
                () -> {
                    t.assertTrue(!Grants.active(p.a, KEY), "Unused event expired");
                    p.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "quirks")
    public void tradesPayAfterIncomingDamage(GameTestHelper t) {
        var p = new Pair(t);
        Wounds.renew(p.a, 20, 0, 1);
        Wounds.renew(p.b, 20, 0, 1);
        t.runAfterDelay(
                3,
                () -> {
                    Wounds.contact(p.a, 5, 2, 2);
                    Wounds.contact(p.b, 5, 0, 2);
                    Wounds.split(p.b, p.a.damageSources().playerAttack(p.a), 4, .5f);
                    Wounds.split(p.a, p.b.damageSources().playerAttack(p.b), 8, .5f);
                    t.assertTrue(
                            Wounds.view(p.a).debt() == 4 && Wounds.view(p.b).debt() == 2,
                            "Before payment");
                    t.assertTrue(
                            Wounds.split(p.a, p.a.damageSources().fall(), 5, .5f) == 5,
                            "Environmental");
                });
        t.runAfterDelay(
                5,
                () -> {
                    t.assertTrue(
                            Wounds.view(p.a).debt() == 2 && Wounds.view(p.b).debt() == 2,
                            "After payment");
                    p.b.kill();
                    t.assertTrue(Wounds.view(p.b).debt() == 0, "Death clears debt");
                });
        t.runAfterDelay(
                10,
                () -> {
                    t.assertTrue(
                            Wounds.recovering(p.a) && p.a.getHealth() == p.a.getMaxHealth() - 2,
                            "Settled once");
                    p.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "quirks")
    public void socketsAndFreeEnds(GameTestHelper t) {
        var p = new Pair(t);
        WeaponSession.of(p.a);
        var first = p.a.position();
        var second = p.b.position();
        Cables.socket(p.a, 0, "muzzle", first, second, 3);
        Cables.span(p.a, 1, second, first, 4);
        t.runAfterDelay(
                1,
                () -> {
                    Cables.span(p.a, 1, second.add(0, 1, 0), first.add(0, 0, 1), 4);
                    var ends = Cables.view(p.a);
                    t.assertTrue(ends.size() == 2 && Cables.view(p.b).isEmpty(), "Wrong owner");
                    t.assertTrue(ends.getFirst().start().socket().equals("muzzle"), "Socket lost");
                    var free = ends.getLast();
                    t.assertTrue(
                            free.before().equals(first) && free.start().before().equals(second),
                            "Jumped");
                    WeaponSession.of(p.a).close();
                    t.assertTrue(Cables.view(p.a).isEmpty(), "Leaked cable");
                    p.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "quirks")
    public void finishProneBeforeFirstDeathTick(GameTestHelper t) {
        var pair = new Pair(t);
        var mob = pair.mob(3);
        BodyPose.prone(mob, 20);
        t.runAfterDelay(
                5,
                () -> {
                    t.assertFalse(BodyPose.renderDeath(mob), "Living pose");
                    mob.kill();
                    t.assertTrue(mob.deathTime == 0, "Expected the first frame");
                    t.assertTrue(BodyPose.renderDeath(mob), "Use the grounded pivot immediately");
                    t.assertTrue(BodyPose.deathProgress(mob, 0) == 1, "Stay flat");
                    pair.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "quirks")
    public void kneelThenDrive(GameTestHelper t) {
        var p = new Pair(t);
        p.a.setItemSlot(EquipmentSlot.MAINHAND, Items.BRICK.getDefaultInstance());
        var mob = p.mob(3);
        var other = p.mob(5);
        t.runAfterDelay(
                3,
                () -> {
                    Stagger.add(mob, p.a, 40);
                    Stagger.add(other, p.b, 40);
                    t.assertTrue(
                            Knockdown.kneeling(mob) && Knockdown.motion(mob).ticks() == 40,
                            "No opening");
                    t.assertTrue(
                            !Knockdown.kneeling(other) && Knockdown.active(other),
                            "Changed default");
                });
        t.runAfterDelay(
                10,
                () -> {
                    t.assertTrue(BodyPose.sample(mob, 0).z == 1, "Knees never reached floor");
                    t.assertTrue(
                            WeaponSession.of(p.a).nail(mob, 20, 0) && !Knockdown.active(mob),
                            "Still kneeling");
                    t.assertFalse(WeaponSession.of(p.b).nail(mob, 20, 0), "Second conversion");
                });
        t.runAfterDelay(
                15,
                () -> {
                    t.assertTrue(
                            BodyPose.sample(mob, 0).x < -.8 && mob.getY() >= p.a.getY() - .1,
                            "Moved world box");
                    WeaponSession.of(p.a).release(mob);
                    BodyPose.eject(mob, new Vec3(.1, .5, 0));
                    t.assertTrue(mob.getDeltaMovement().y == .5, "Launch lost");
                    p.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "quirks")
    public void plantedWoundsAndLanding(GameTestHelper t) {
        var pair = new Pair(t);
        var mob = pair.mob(4);
        t.runAfterDelay(
                4,
                () -> {
                    Wounds.renew(pair.a, 16, 0, 1);
                    Wounds.split(pair.a, pair.b.damageSources().playerAttack(pair.b), 16, .5f);
                    t.assertTrue(
                            Wounds.weight(pair.a, 0) == 0 && Wounds.weight(pair.a, 1) > 0,
                            "Instant lean");
                    mob.kill();
                    BodyPose.eject(mob, new Vec3(0, .45, 0));
                });
        t.runAfterDelay(
                8,
                () -> {
                    t.assertTrue(
                            Wounds.weight(pair.a, 0) == 1 && Wounds.weight(pair.b, 0) == 0,
                            "Wrong bearer");
                    var delta = Wounds.offset(1, 0);
                    t.assertTrue(
                            delta.z > .15 && delta.y < -.07, "Expected lowered and pitched sweep");
                });
        t.runAfterDelay(25, () -> t.assertFalse(mob.isRemoved(), "Removed immediately on landing"));
        t.runAfterDelay(
                43,
                () -> {
                    t.assertTrue(mob.isRemoved(), "Corpse remained");
                    pair.end();
                });
    }
}
