package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.api.Stamina;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.GuardReply;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponSession;
import io.github.virtuouz.slop.combat.impl.weapon.odachi.Odachi;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class OdachiGameTest implements FabricGameTest {
    private static ServerPlayer player(GameTestHelper h, String id) {
        var p =
                SwingEffectGameTest.player(
                        h,
                        new ItemStack(
                                BuiltInRegistries.ITEM.get(
                                        ResourceLocation.parse("slop_weapons:" + id))));
        p.setYHeadRot(0);
        WeaponRule.held(p);
        return p;
    }

    private record Fight(GameTestHelper h, ServerPlayer p, Mob z) {
        Fight(GameTestHelper h) {
            this(
                    h,
                    player(h, "large_katana"),
                    h.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3.1)));
        }

        void at(int t, Runnable step) {
            h.runAfterDelay(
                    t,
                    () -> {
                        try {
                            step.run();
                        } catch (RuntimeException | Error e) {
                            remove(p);
                            throw e;
                        }
                    });
        }

        void done() {
            remove(p);
            h.succeed();
        }

        boolean hit(Mob mob) {
            return Blocks.hit(
                    p,
                    p.damageSources().mobAttack(mob),
                    false,
                    new Blocks.Amount() {
                        float left = 4;

                        public float get() {
                            return left;
                        }

                        public void set(float n) {
                            left = n;
                        }
                    });
        }

        void mark(int count) {
            for (int i = 0; i < count; i++)
                WeaponSession.of(p).defer(z, z.position(), 3, 0, 48, 4, 12);
        }
    }

    private static void remove(ServerPlayer p) {
        p.server.getPlayerList().remove(p);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyCatches(GameTestHelper h) {
        for (int i = 0; i < 14; i++)
            h.assertTrue(Odachi.catchAt("main", i).isEmpty(), "Committed " + i);
        h.assertTrue(Odachi.catchAt("main", 14).equals("low"), "Low");
        h.assertTrue(Odachi.catchAt("follow_1", 30).equals("high"), "High");
        h.assertTrue(Odachi.catchAt("follow_2", 45).equals("wide"), "Wide");
        h.assertTrue(
                Odachi.catchAt("back", 20).equals("fold") && Odachi.catchAt("back", 21).isEmpty(),
                "Back");
        h.assertTrue(Odachi.catchAt("lower", 7).equals(Odachi.catchAt("lower", 17)), "Shared fold");
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void committed(GameTestHelper h) {
        var f = new Fight(h);
        f.at(3, () -> h.assertTrue(Cuts.tap(f.p), "Open"));
        f.at(
                9,
                () -> {
                    Blocks.raise(f.p, 1);
                    h.assertTrue(!Blocks.isUp(f.p) && !f.hit(f.z), "No guard in a cut");
                });
        f.at(
                19,
                () -> {
                    h.assertTrue(
                            WeaponSession.of(f.p).bank().size() == 1,
                            "Finish committed cut exactly once");
                    f.done();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void earlyHeldLateAndRear(GameTestHelper h) {
        var f = new Fight(h);
        f.at(
                3,
                () -> {
                    h.assertTrue(!f.hit(f.z), "Late");
                    Blocks.raise(f.p, 1);
                    f.z.setPos(f.p.position().add(0, 0, -1));
                    h.assertTrue(!f.hit(f.z), "Rear");
                    f.z.setPos(f.p.position().add(0, 0, 1.6));
                });
        f.at(
                9,
                () -> {
                    Blocks.raise(f.p, 2);
                    f.hit(f.z);
                    GuardReply.flush();
                    h.assertTrue(!Engine.replying(f.p), "Held never gets a reply");
                    Blocks.lower(f.p);
                });
        f.at(10, () -> h.assertTrue(Cuts.tap(f.p), "Tap"));
        f.at(
                27,
                () -> {
                    h.assertTrue(
                            !WeaponSession.of(f.p).bank().isEmpty(), "Early raise earned counter");
                    f.done();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void interruptionAndOwners(GameTestHelper h) {
        var f = new Fight(h);
        var other = player(h, "large_katana");
        try {
            f.mark(6);
            var s = WeaponSession.of(f.p);
            var b = WeaponSession.of(other);
            b.defer(f.z, f.z.position(), 1, 0, 48, 4, 12);
            h.assertTrue(s.bank().size() == 4 && b.bank().size() == 1, "Independent cap");
            WeaponRule.held(f.p).incoming(f.p, f.p.damageSources().mobAttack(f.z), 3);
            h.assertTrue(
                    s.bank().size() == 4 && b.bank().size() == 1,
                    "Interruption preserves both owners’ marks");
            f.p.getInventory().setItem(f.p.getInventory().selected, ItemStack.EMPTY);
            h.assertTrue(s.bank().isEmpty(), "Unequip");
            f.z.kill();
            h.assertTrue(b.bank().isEmpty(), "Dead target");
        } finally {
            remove(other);
            remove(f.p);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void exactAndTwoAttackers(GameTestHelper h) {
        var f = new Fight(h);
        var second = h.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(4.5, 2, 3));
        f.at(
                3,
                () -> {
                    f.mark(1);
                    Blocks.raise(f.p, 1);
                });
        f.at(
                8,
                () -> {
                    double stamina = Stamina.get(f.p);
                    h.assertTrue(f.hit(f.z), "Exact five");
                    h.assertTrue(!f.hit(second), "Guard is spent");
                    GuardReply.flush();
                    h.assertTrue(
                            Engine.of(f.p).orElseThrow().node().equals("slash_guard"),
                            "Automatic slash");
                    h.assertTrue(Stamina.get(f.p) == stamina, "Free");
                });
        f.at(9, () -> h.assertTrue(f.z.getHealth() == f.z.getMaxHealth(), "Too soon"));
        f.at(
                10,
                () -> {
                    h.assertTrue(f.z.getHealth() < f.z.getMaxHealth(), "Hit by two");
                    h.assertTrue(WeaponSession.of(f.p).bank().isEmpty(), "Paid immediately");
                });
        f.at(
                16,
                () -> {
                    h.assertTrue(
                            second.getHealth() < second.getMaxHealth(),
                            "Sweep missed second enemy");
                    h.assertTrue(Engine.of(f.p).isEmpty(), "Recovery");
                    f.done();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void interrupted(GameTestHelper h) {
        var f = new Fight(h);
        f.at(
                3,
                () -> {
                    Blocks.raise(f.p, 1);
                    f.hit(f.z);
                });
        f.at(4, () -> WeaponRule.held(f.p).incoming(f.p, f.p.damageSources().mobAttack(f.z), 4));
        f.at(
                9,
                () -> {
                    h.assertTrue(
                            Engine.of(f.p).isEmpty() && f.z.getHealth() == f.z.getMaxHealth(),
                            "Interrupted slash hit");
                    f.done();
                });
    }

    private void continuation(GameTestHelper h, int cuts, boolean left) {
        var f = new Fight(h);
        int contact = 3 + new int[] {0, 14, 30, 45}[cuts] + 2;
        for (int i = 0; i < cuts; i++)
            f.at(new int[] {3, 16, 32}[i], () -> h.assertTrue(Cuts.tap(f.p), "Chain"));
        f.at(
                contact,
                () -> {
                    f.z.setPos(f.p.position().add(0, 0, 1.5));
                    Blocks.raise(f.p, 1);
                    h.assertTrue(f.hit(f.z), "Catch");
                });
        f.at(
                contact + 5,
                () -> {
                    int code = left ? Steering.of(0, 1).code() : 0;
                    h.assertTrue(
                            PlayerMoves.input(
                                    f.p, new InputMessage(100001, InputMessage.Kind.PRESS, code)),
                            "Press");
                    h.assertTrue(
                            PlayerMoves.input(
                                    f.p, new InputMessage(100002, InputMessage.Kind.RELEASE, code)),
                            "Release");
                });
        f.at(
                contact + 12,
                () -> {
                    String node = Engine.of(f.p).orElseThrow().node();
                    h.assertTrue(
                            left ? node.endsWith("left") : node.equals("follow_" + cuts),
                            "Buffered into " + node);
                    f.done();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void heldGuardKeepsBuffer(GameTestHelper h) {
        var f = new Fight(h);
        f.at(3, () -> h.assertTrue(Cuts.tap(f.p), "First cut"));
        f.at(
                19,
                () -> {
                    f.z.setPos(f.p.position().add(0, 0, 1.45));
                    Blocks.raise(f.p, 1);
                    h.assertTrue(f.hit(f.z), "Perfect");
                });
        f.at(24, () -> h.assertTrue(Cuts.tap(f.p), "Buffered press"));
        f.at(25, () -> Blocks.raise(f.p, 2));
        f.at(
                32,
                () -> {
                    h.assertTrue(
                            Engine.of(f.p).orElseThrow().node().equals("follow_1"),
                            "Lost queue on held guard");
                    f.done();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void newTapAfterRejectedRaise(GameTestHelper h) {
        var f = new Fight(h);
        f.at(3, () -> h.assertTrue(Cuts.tap(f.p), "First cut"));
        f.at(
                19,
                () -> {
                    f.z.setPos(f.p.position().add(0, 0, 1.45));
                    Blocks.raise(f.p, 1);
                    h.assertTrue(f.hit(f.z), "Perfect");
                });
        f.at(24, () -> h.assertTrue(Cuts.tap(f.p), "Buffered press"));
        f.at(23, () -> h.assertTrue(!Blocks.raise(f.p, 2), "Guard interrupted slash"));
        f.at(
                32,
                () -> {
                    h.assertTrue(
                            Engine.of(f.p).orElseThrow().node().equals("follow_1"),
                            "Lost queue on held guard");
                    f.done();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void low(GameTestHelper h) {
        continuation(h, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void high(GameTestHelper h) {
        continuation(h, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wide(GameTestHelper h) {
        continuation(h, 3, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void directional(GameTestHelper h) {
        continuation(h, 2, true);
    }

    private static Projectile launch(Fight f, EntityType<?> type, double z) {
        var shot = (Projectile) type.create(f.h.getLevel());
        shot.setOwner(f.z);
        shot.setPos(f.p.position().add(0, 1.25, z));
        shot.setDeltaMovement(0, 0, -z);
        f.h.getLevel().addFreshEntity(shot);
        return shot;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aimedFlight(GameTestHelper h) {
        var f = new Fight(h);
        try {
            f.p.setYRot(35);
            f.p.setXRot(-12);
            for (var type :
                    new EntityType<?>[] {
                        EntityType.ARROW,
                        EntityType.SPECTRAL_ARROW,
                        EntityType.TRIDENT,
                        EntityType.POTION,
                        EntityType.SNOWBALL,
                        EntityType.FIREBALL,
                        EntityType.SMALL_FIREBALL,
                        EntityType.WITHER_SKULL,
                        EntityType.SHULKER_BULLET
                    }) {
                var shot = launch(f, type, 1.7);
                shot = Odachi.reflect(f.p, shot, shot.position());
                h.assertTrue(
                        shot.getOwner() == f.p
                                && shot.getDeltaMovement()
                                                .distanceTo(
                                                        f.p.getLookAngle().normalize().scale(1.7))
                                        < .0001,
                        "Flight " + type);
                shot.discard();
            }
        } finally {
            remove(f.p);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void multishot(GameTestHelper h) {
        var f = new Fight(h);
        f.at(
                3,
                () -> {
                    h.assertTrue(Blocks.raise(f.p, 1), "Fresh guard");
                    var a =
                            (net.minecraft.world.entity.projectile.AbstractArrow)
                                    launch(f, EntityType.ARROW, 1.1);
                    var data = a.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                    data.putByte("PierceLevel", (byte) 2);
                    a.load(data);
                    var b =
                            (net.minecraft.world.entity.projectile.AbstractArrow)
                                    launch(f, EntityType.SPECTRAL_ARROW, 1.2);
                    var c = launch(f, EntityType.SNOWBALL, -1.1);
                    var rule = WeaponRule.held(f.p);
                    // Exercise the exact same contact tick, independent of entity tick ordering.
                    var point = f.p.position().add(0, 1.25, .5);
                    h.assertTrue(
                            rule.intercept(
                                    f.p,
                                    new WeaponRule.Impact(
                                            f.p.damageSources().arrow(a, f.z),
                                            a,
                                            point,
                                            a.getPierceLevel(),
                                            4)),
                            "Piercing contact");
                    var reply = Engine.of(f.p).orElseThrow();
                    h.assertTrue(
                            rule.intercept(
                                    f.p,
                                    new WeaponRule.Impact(
                                            f.p.damageSources().arrow(b, f.z), b, point, 0, 4)),
                            "Second contact");
                    h.assertTrue(
                            !rule.intercept(
                                    f.p,
                                    new WeaponRule.Impact(
                                            f.p.damageSources().thrown(c, f.z),
                                            c,
                                            c.position(),
                                            0,
                                            1)),
                            "Rear contact");
                    var outgoing =
                            f.p.serverLevel()
                                    .getEntitiesOfClass(
                                            Projectile.class,
                                            f.p.getBoundingBox().inflate(4),
                                            shot ->
                                                    shot.getOwner() == f.p
                                                            && shot.getDeltaMovement()
                                                                            .dot(f.p.getLookAngle())
                                                                    > 0);
                    h.assertTrue(
                            outgoing.size() == 2 && c.getOwner() != f.p,
                            "Expected two outgoing shafts");
                    h.assertTrue(
                            reply.node().startsWith("slash_")
                                    && Engine.of(f.p).filter(reply::sameVisit).isPresent(),
                            "One reply for the volley");
                    f.done();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void liveVolley(GameTestHelper h) {
        var f = new Fight(h);
        f.at(
                3,
                () -> {
                    h.assertTrue(Blocks.raise(f.p, 1), "Raise");
                    f.z.setPos(f.p.position().add(0, 0, 4));
                    for (int i = -1; i <= 1; i++) {
                        var shaft = launch(f, EntityType.ARROW, 1.25);
                        shaft.setPos(f.p.position().add(i * .18, 1.25, 1.25));
                    }
                    f.at(
                            1,
                            () -> {
                                var returned =
                                        f.p.serverLevel()
                                                .getEntitiesOfClass(
                                                        Projectile.class,
                                                        f.p.getBoundingBox().inflate(4),
                                                        shot ->
                                                                shot.getOwner() == f.p
                                                                        && shot.getDeltaMovement()
                                                                                        .dot(
                                                                                                f.p
                                                                                                        .getLookAngle())
                                                                                > 0);
                                h.assertTrue(
                                        returned.size() == 3,
                                        "Returned " + returned.size() + " of three arrows");
                                h.assertTrue(
                                        Engine.of(f.p).orElseThrow().node().startsWith("slash_"),
                                        "Free slash");
                                f.done();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void earlyArrow(GameTestHelper h) {
        var f = new Fight(h);
        f.at(65, () -> Blocks.raise(f.p, 1));
        f.at(
                73,
                () -> {
                    var a = launch(f, EntityType.ARROW, 1.2);
                    f.at(
                            2,
                            () -> {
                                h.assertTrue(
                                        a.getOwner() != f.p && Engine.of(f.p).isEmpty(), "Early");
                                f.done();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bossProjectileNeedsTag(GameTestHelper h) {
        var f = new Fight(h);
        var boss =
                BuiltInRegistries.ENTITY_TYPE
                        .get(ResourceLocation.parse("slop_bosses:aveline"))
                        .create(h.getLevel());
        boss.setPos(f.p.position().add(0, 0, 4));
        h.getLevel().addFreshEntity(boss);
        f.at(
                65,
                () -> {
                    Blocks.raise(f.p, 1);
                    var arrow = launch(f, EntityType.ARROW, 1.15);
                    arrow.setOwner(boss);
                    f.at(
                            2,
                            () -> {
                                h.assertTrue(arrow.getOwner() != f.p, "Untagged boss arrow");
                                boss.discard();
                                f.done();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void stillnessPaysEveryone(GameTestHelper h) {
        var f = new Fight(h);
        var second = h.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(6, 2, 3));
        f.at(
                3,
                () -> {
                    f.mark(1);
                    WeaponSession.of(f.p).defer(second, second.position(), 3, 0, 48, 4, 12);
                });
        f.at(
                20,
                () -> {
                    Blocks.raise(f.p, 1);
                    f.hit(f.z);
                });
        f.at(
                25,
                () -> {
                    h.assertTrue(
                            second.getHealth() < second.getMaxHealth(),
                            "Other lines stayed closed");
                    f.done();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void swordStillReplies(GameTestHelper h) {
        var f =
                new Fight(
                        h,
                        player(h, "sword"),
                        h.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, 3)));
        f.at(
                3,
                () -> {
                    Blocks.raise(f.p, 1);
                    h.assertTrue(f.hit(f.z), "Sword guard");
                    GuardReply.flush();
                    h.assertTrue(Engine.replying(f.p), "Missing automatic sword reply");
                    f.done();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void idlePaysOnce(GameTestHelper h) {
        var f = new Fight(h);
        f.at(3, () -> h.assertTrue(Cuts.tap(f.p), "Open"));
        f.at(
                22,
                () -> {
                    h.assertTrue(f.z.getHealth() == f.z.getMaxHealth(), "Premature damage");
                    h.assertTrue(
                            Engine.of(f.p).orElseThrow().node().startsWith("lower"),
                            "Missing drawn rest");
                });
        f.at(
                42,
                () -> {
                    h.assertTrue(
                            f.z.getHealth() < f.z.getMaxHealth()
                                    && WeaponSession.of(f.p).open(.2) == 0,
                            "One payout");
                    f.done();
                });
    }
}
