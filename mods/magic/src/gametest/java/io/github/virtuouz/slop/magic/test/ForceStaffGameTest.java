package io.github.virtuouz.slop.magic.test;

import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.impl.Focus;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.cast.Casting;
import io.github.virtuouz.slop.magic.impl.cast.Prison;
import io.github.virtuouz.slop.magic.impl.cast.Recoil;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.Kinds;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class ForceStaffGameTest implements FabricGameTest {
    private static final Vec3 START = new Vec3(3.5, 2, .5);

    private static ServerPlayer caster(GameTestHelper h) {
        Casters.floor(h);
        var player = Casters.player(h, START);
        var staff = new ItemStack(MagicItems.FORCE_STAFF);
        player.setItemInHand(InteractionHand.MAIN_HAND, staff);
        return player;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void ironStaffHasItsOwnKit(GameTestHelper h) {
        var p = caster(h);
        var staff = p.getMainHandItem();
        var legacy = new ItemStack(MagicItems.STAFF);
        var kinds = Kinds.of(p.registryAccess());
        var kind = kinds.of(staff.getItem()).orElseThrow();
        var data = Weapons.data(staff);
        h.assertTrue(!staff.has(DataComponents.CUSTOM_DATA), "Unexpected staff marker");
        h.assertTrue(
                data.material().orElseThrow().equals(ResourceLocation.parse("slop_weapons:iron")),
                "Expected iron");
        h.assertTrue(
                kind.type().weight() == 0 && kind.type().head().isEmpty(),
                "Random or crafted staff");
        h.assertTrue(
                kinds.with(
                                        kinds.of(MagicItems.PART_WAND).orElseThrow(),
                                        data.blade(),
                                        data.handle())
                                .orElseThrow()
                                .item()
                        == MagicItems.STAFF,
                "Changed the original staff assembly");
        legacy.set(MagicItems.PAGES, java.util.List.of(SlopMagic.id("shed_skin")));
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(MagicItems.SPELL_BOOK));
        h.assertTrue(MagicItems.pages(p).isEmpty(), "Book took over staff controls");
        p.setItemInHand(InteractionHand.MAIN_HAND, legacy);
        h.assertTrue(
                !Casting.skill(p, 10) && Focus.page(legacy).equals(SlopMagic.id("shed_skin")),
                "Lost original staff spell");
        Casters.end(h, p);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void observerSeesTheBurstAndShell(GameTestHelper h) {
        var player = caster(h);
        var viewer = new Listener<>(h, START.add(2, 0, 0), SpellShape.View.TYPE);
        SpellGameTest.dummy(h, START.add(0, 0, 3));
        Casting.attack(player);
        h.runAfterDelay(
                55,
                () -> {
                    long blasts =
                            viewer.told().stream()
                                    .filter(view ->
                                            view.owner() == player.getId()
                                                    && view.shape()
                                                            .painter()
                                                            .equals(SlopMagic.id("blast")))
                                    .map(view -> view.shape().number())
                                    .distinct()
                                    .count();
                    h.assertTrue(blasts == 3, "Observer saw " + blasts + " blasts");
                    player.getMainHandItem().use(h.getLevel(), player, InteractionHand.MAIN_HAND);
                });
        h.runAfterDelay(
                70,
                () -> {
                    var arrow = new Arrow(h.getLevel(), 0, 0, 0, new ItemStack(Items.ARROW), null);
                    var hit = player.damageSources().arrow(arrow, null);
                    for (int i = 3; i >= 0; i--) {
                        int left = i;
                        h.assertTrue(
                                viewer.told().stream()
                                        .anyMatch(view ->
                                                view.owner() == player.getId()
                                                        && view.shape()
                                                                .painter()
                                                                .equals(SlopMagic.id("bubble"))
                                                        && view.shape().hits() == left
                                                        && (view.shape().left() > 0) == (left > 0)),
                                "Missing shell update " + left);
                        h.assertTrue(player.hurt(hit, 2) == (i == 0), "Protection at " + i);
                    }
                    Casters.end(h, player, viewer.player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void threeBlasts(GameTestHelper h) {
        var player = caster(h);
        var staff = player.getMainHandItem();
        var target = SpellGameTest.dummy(h, START.add(0, 0, 2));
        h.assertTrue(Casting.attack(player) && !Casting.attack(player), "Double start");
        h.assertTrue(target.getHealth() == 500, "Early damage");
        double base = Focus.stats(staff, player.level()).damage();
        h.runAfterDelay(
                14,
                () ->
                        h.assertTrue(
                                Math.abs(500 - target.getHealth() - base * 2.4) < .01,
                                "Wrong first hit"));

        for (int i = 0; i < 3; i++) {
            int prior = i;
            h.runAfterDelay(
                    12 + i * 20 - 1,
                    () -> h.assertTrue(staff.getDamageValue() == prior, "Early cast " + prior));
            h.runAfterDelay(
                    12 + i * 20 + 1,
                    () -> h.assertTrue(staff.getDamageValue() == prior + 1, "Late cast " + prior));
        }
        h.runAfterDelay(
                58,
                () -> {
                    h.assertTrue(staff.getDamageValue() == 3, "Extra cast");
                    Casters.end(h, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void changingHandsEndsTheBurst(GameTestHelper h) {
        var player = caster(h);
        var staff = player.getMainHandItem();
        Casting.attack(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.runAfterDelay(2, () -> player.setItemInHand(InteractionHand.MAIN_HAND, staff));
        h.runAfterDelay(
                15,
                () -> {
                    h.assertTrue(staff.getDamageValue() == 0, "Cast after swap");
                    Casters.end(h, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void bubble(GameTestHelper h) {
        var player = caster(h);
        var staff = player.getMainHandItem();
        staff.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        h.assertTrue(player.isUsingItem() && !Casting.attack(player), "Casting through shell");
        var damage = ServerLivingEntityEvents.ALLOW_DAMAGE.invoker();
        var sources = player.damageSources();
        h.assertTrue(damage.allowDamage(player, sources.fall(), 4), "Blocked fall");
        h.assertTrue(damage.allowDamage(player, sources.onFire(), 4), "Blocked fire");
        var boss = EntityType.WITHER.create(h.getLevel());
        boss.setPos(player.position().add(2, 0, 0));
        h.assertTrue(
                !damage.allowDamage(player, sources.mobAttack(boss), 4)
                        && boss.getDeltaMovement().lengthSqr() == 0,
                "Boss pushed or unblocked");
        var arrow = new Arrow(h.getLevel(), 0, 0, 0, new ItemStack(Items.ARROW), null);
        h.assertTrue(
                !damage.allowDamage(player, sources.arrow(arrow, null), 4), "Arrow got through");
        for (int i = 0; i < Focus.charge(h.getLevel().registryAccess(), staff); i++)
            player.doTick();
        player.releaseUsingItem();
        h.assertTrue(Spells.rest(player, Focus.page(staff)) == 0, "Copied spell cast");
        staff.use(h.getLevel(), player, InteractionHand.MAIN_HAND);
        // Leave six clear blocks before the test structure boundary.
        var attacker = SpellGameTest.dummy(h, START.add(0, 0, .75));
        attacker.setOnGround(true);
        var from = attacker.position();
        var hit = sources.mobAttack(attacker);
        h.assertTrue(!damage.allowDamage(player, hit, 4), "Third got through");
        h.assertTrue(damage.allowDamage(player, hit, 4), "Fourth blocked");
        h.runAfterDelay(
                15,
                () -> {
                    double distance = attacker.position().subtract(from).horizontalDistance();
                    h.assertTrue(Math.abs(distance - 6) < .1, "Thrown " + distance);
                });
        h.runAfterDelay(
                159, () -> h.assertTrue(damage.allowDamage(player, hit, 4), "Reformed early"));
        h.runAfterDelay(
                161,
                () -> {
                    h.assertTrue(!damage.allowDamage(player, hit, 4), "Did not reform");
                    Casters.end(h, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aimAtRelease(GameTestHelper h) {
        var p = caster(h);
        var first = SpellGameTest.dummy(h, START.add(0, 0, 3));
        var next = SpellGameTest.dummy(h, START.add(0, 0, 6));
        p.setYRot(90);
        Casting.attack(p);
        h.runAfterDelay(7, () -> p.setYRot(0));
        h.runAfterDelay(
                14,
                () -> {
                    h.assertTrue(
                            first.getHealth() < 500 && next.getHealth() == 500,
                            "Did not stop at first body");
                    h.setBlock(3, 3, 1, Blocks.STONE);
                    first.discard();
                });
        h.runAfterDelay(
                36,
                () -> {
                    h.assertTrue(next.getHealth() == 500, "Shot through stone");
                    Casters.end(h, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void interrupted(GameTestHelper h) {
        var p = caster(h);
        var attacker = SpellGameTest.dummy(h, START.add(0, 0, 3));
        // A newly joined player ignores the first three seconds of incoming damage.
        h.runAfterDelay(65, () -> h.assertTrue(Casting.attack(p), "Attack refused"));
        h.runAfterDelay(
                71,
                () ->
                        h.assertTrue(
                                p.hurt(p.damageSources().mobAttack(attacker), 3), "Hit ignored"));
        h.runAfterDelay(
                81,
                () -> {
                    h.assertTrue(p.getMainHandItem().getDamageValue() == 0, "Released after hit");
                    Casters.end(h, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void teleport(GameTestHelper h) {
        var p = caster(h);
        h.assertTrue(!Casting.skill(p, -1) && !Casting.skill(p, 12), "Bad direction accepted");
        p.setOnGround(true);
        for (int y = 2; y < 6; y++) h.setBlock(3, y, 5, Blocks.STONE);
        h.setBlock(3, 2, 2, Blocks.STONE);
        Vec3 start = p.position();
        h.assertTrue(Casting.skill(p, 7), "Blocked by step");
        double distance = p.getZ() - start.z;
        h.assertTrue(distance > 4 && distance < 4.3, "Stopped at " + distance);
        h.assertTrue(!Casting.skill(p, 4), "No cooldown");
        Casters.end(h, p);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void prison(GameTestHelper h) {
        var p = caster(h);
        var other = Casters.player(h, START.add(0, 0, 2));
        h.assertTrue(!Casting.skill(p, 9), "Held player");
        Casters.remove(other);
        var boss = h.spawnWithNoFreeWill(EntityType.WITHER, START.add(0, 0, 4));
        h.assertTrue(!Casting.skill(p, 9), "Held boss");
        boss.discard();
        var victim = SpellGameTest.dummy(h, START.add(0, 0, 4));
        Vec3 spot = victim.position();
        h.assertTrue(Casting.skill(p, 9), "Could not imprison");
        victim.hurt(p.damageSources().playerAttack(p), 4);
        h.assertTrue(victim.getHealth() == 494, "Critical lost " + (500 - victim.getHealth()));
        victim.setDeltaMovement(1, 0, 0);
        h.assertTrue(
                !ServerLivingEntityEvents.ALLOW_DAMAGE
                        .invoker()
                        .allowDamage(p, p.damageSources().mobAttack(victim), 2),
                "Prisoner attacked");
        h.runAfterDelay(
                75, () -> h.assertTrue(spot.distanceTo(victim.position()) < .01, "Prisoner moved"));
        h.runAfterDelay(
                82,
                () -> {
                    h.assertTrue(!Prison.holds(victim), "Still held");
                    h.assertTrue(!Casting.skill(p, 9), "No cooldown");
                    Casters.end(h, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void reconnect(GameTestHelper h) {
        var p = caster(h);
        var attacker = SpellGameTest.dummy(h, START.add(0, 0, 3));
        h.assertTrue(Casting.skill(p, 9) && Casting.skill(p, 7), "Could not start cooldowns");
        var arrow = new Arrow(h.getLevel(), 0, 0, 0, new ItemStack(Items.ARROW), null);
        var hit = p.damageSources().arrow(arrow, null);
        p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        h.assertTrue(
                !ServerLivingEntityEvents.ALLOW_DAMAGE.invoker().allowDamage(p, hit, 1),
                "First hit");
        p.releaseUsingItem();
        var saved = p.saveWithoutId(new CompoundTag());
        var again = caster(h);
        again.load(saved);
        h.assertTrue(
                Spells.rest(again, SlopMagic.id("force_blink")) == 120
                        && Spells.rest(again, SlopMagic.id("force_prison")) == 360,
                "Lost rests");
        again.getMainHandItem().use(h.getLevel(), again, InteractionHand.MAIN_HAND);
        h.assertTrue(
                !ServerLivingEntityEvents.ALLOW_DAMAGE.invoker().allowDamage(again, hit, 1)
                        && !ServerLivingEntityEvents.ALLOW_DAMAGE
                                .invoker()
                                .allowDamage(again, hit, 1)
                        && ServerLivingEntityEvents.ALLOW_DAMAGE
                                .invoker()
                                .allowDamage(again, hit, 1),
                "Refilled shell");
        Casters.end(h, p, again);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void edgeAndAir(GameTestHelper h) {
        var p = caster(h);
        h.setBlock(3, 5, 0, Blocks.STONE);
        var high = p.position().add(0, 4, 0);
        p.teleportTo(high.x, high.y, high.z);
        p.setOnGround(true);
        h.assertTrue(Casting.skill(p, 7), "Could not move up to edge");
        h.assertTrue(p.getZ() - high.z < 1 && p.getY() == high.y, "Crossed a four block drop");
        var flying = caster(h);
        flying.teleportTo(high.x, high.y, high.z);
        flying.setOnGround(false);
        h.assertTrue(
                Casting.skill(flying, 7) && Math.abs(flying.getZ() - high.z - 7) < .01,
                "Could not cross in air");
        Casters.end(h, p, flying);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void committedRelease(GameTestHelper h) {
        var p = caster(h);
        Casting.attack(p);
        h.runAfterDelay(
                11,
                () -> {
                    p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
                    h.assertTrue(
                            !p.isUsingItem() && !Casting.skill(p, 7), "Cancelled committed cast");
                });
        h.runAfterDelay(
                15,
                () -> {
                    h.assertTrue(p.getMainHandItem().getDamageValue() == 1, "Release lost");
                    Casters.end(h, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bufferAndCancel(GameTestHelper h) {
        var p = caster(h);
        var staff = p.getMainHandItem();
        Casting.attack(p);
        h.runAfterDelay(56, () -> h.assertTrue(Casting.attack(p), "Dropped buffered attack"));
        h.runAfterDelay(
                73,
                () -> {
                    h.assertTrue(staff.getDamageValue() == 4, "Buffered release missed");
                    Casters.end(h, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void defendDuringGather(GameTestHelper h) {
        var p = caster(h);
        var staff = p.getMainHandItem();
        Casting.attack(p);
        h.runAfterDelay(7, () -> staff.use(h.getLevel(), p, InteractionHand.MAIN_HAND));
        h.runAfterDelay(
                14,
                () -> {
                    h.assertTrue(
                            p.isUsingItem() && staff.getDamageValue() == 0,
                            "Bubble failed to cancel");
                    Casters.end(h, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void beamThroughPrison(GameTestHelper h) {
        var p = caster(h);
        var first = SpellGameTest.dummy(h, START.add(0, 0, 2));
        var second = SpellGameTest.dummy(h, START.add(0, 0, 4));
        var covered = SpellGameTest.dummy(h, START.add(0, 0, 6));
        h.setBlock(3, 3, 5, Blocks.STONE);
        double base = Focus.stats(p.getMainHandItem(), p.level()).damage();
        h.assertTrue(Casting.skill(p, 9) && Casting.skill(p, 10), "No beam");
        h.assertTrue(!Casting.skill(p, 11) && !Casting.attack(p), "Channel overlap");
        h.runAfterDelay(10, () -> h.assertTrue(first.getHealth() == 500, "Warning hurt"));
        h.runAfterDelay(
                15,
                () ->
                        h.assertTrue(
                                Math.abs(500 - first.getHealth() - base * 1.5) < .01,
                                "First critical"));
        h.runAfterDelay(
                24,
                () -> {
                    h.assertTrue(
                            Math.abs(500 - first.getHealth() - 3 * base) < .01, "Critical pair");
                    h.assertTrue(
                            Math.abs(500 - second.getHealth() - 2 * base) < .01,
                            "Second body missed");
                    h.assertTrue(covered.getHealth() == 500, "Shot through wall");
                    h.assertTrue(!Casting.skill(p, 10), "No beam rest");
                    Casters.end(h, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 130, batch = "staff_field")
    public void friendsAndContact(GameTestHelper h) {
        var p = caster(h);
        h.setBlock(3, 3, 6, Blocks.STONE);
        var ally = SpellGameTest.dummy(h, START.add(2, 0, 4));
        var foe = SpellGameTest.dummy(h, START.add(0, 0, 5));
        var board = h.getLevel().getScoreboard();
        var team = board.addPlayerTeam("staff_test");
        board.addPlayerToTeam(p.getScoreboardName(), team);
        board.addPlayerToTeam(ally.getScoreboardName(), team);
        double base = Focus.stats(p.getMainHandItem(), p.level()).damage();
        var place = ally.position();
        h.assertTrue(Casting.skill(p, 11) && !Casting.skill(p, 11), "No field or no rest");
        h.runAfterDelay(14, () -> h.assertTrue(foe.getHealth() == 500, "Growth hurt"));
        h.runAfterDelay(
                22,
                () -> {
                    h.assertTrue(ally.distanceToSqr(place) > .02, "Ally stayed still");
                    h.assertTrue(
                            Math.abs(500 - foe.getHealth() - base * .5) < .01,
                            "Wrong contact damage");
                });
        h.runAfterDelay(
                104,
                () -> {
                    board.removePlayerTeam(team);
                    h.assertTrue(ally.getHealth() == 500, "Ally damaged");
                    h.assertTrue(
                            foe.getHealth() < 500 && 500 - foe.getHealth() <= 4 * base + .01,
                            "Contact too frequent");
                    h.assertTrue(!Casting.skill(p, 11), "Field reset");
                    Casters.end(h, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void powerRefusals(GameTestHelper h) {
        var p = caster(h);
        h.setBlock(3, 3, 1, Blocks.STONE);
        p.setPos(p.position().add(0, 0, .2));
        h.assertTrue(!Casting.skill(p, 10) && !Casting.skill(p, 11), "Cast in wall");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagicItems.STAFF));
        h.assertTrue(!Casting.skill(p, 10) && !Casting.skill(p, 11), "Plain staff");
        Casters.end(h, p);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "staff_load", timeoutTicks = 230)
    public void fieldCost(GameTestHelper h) {
        sample(h, 1, false);
        h.runAfterDelay(108, () -> sample(h, 5, false));
        h.runAfterDelay(216, h::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "staff_beam_load", timeoutTicks = 80)
    public void beamCost(GameTestHelper h) {
        sample(h, 1, true);
        h.runAfterDelay(34, () -> sample(h, 5, true));
        h.runAfterDelay(68, h::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void beamAtCliff(GameTestHelper h) {
        var p = caster(h);
        h.setBlock(3, 5, 0, Blocks.STONE);
        Vec3 high = p.position().add(0, 4, 0);
        p.teleportTo(high.x, high.y, high.z);
        p.setOnGround(true);
        h.assertTrue(Casting.skill(p, 10), "No beam");
        h.runAfterDelay(
                14,
                () -> {
                    double push = -Recoil.clear(p, new Vec3(0, 0, -2.5)).z;
                    h.assertTrue(push > 0 && push <= .5, "Unsafe push at cliff " + push);
                    Casters.end(h, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void recoilDistances(GameTestHelper h) {
        var p = caster(h);
        var center = h.absoluteVec(START.add(0, 0, 4));
        var config = io.github.virtuouz.slop.magic.impl.MagicConfig.get().force();
        for (double distance :
                new double[] {config.first(), config.second(), config.third(), config.beam()}) {
            int ticks = distance == config.beam() ? 10 : 5;
            for (double walking : new double[] {0, .04, -.04}) {
                p.setPos(center);
                p.setOnGround(true);
                Vec3 push = Recoil.clear(p, new Vec3(0, 0, -distance));
                for (int i = 0; i < ticks; i++) {
                    p.setPos(p.position().add(0, 0, walking));
                    Recoil.slide(p, push, i, ticks);
                }
                h.assertTrue(
                        Math.abs(p.getZ() - center.z + distance - walking * ticks) < .001,
                        "Wrong travel with walking " + walking);
            }
        }
        p.setPos(center);
        h.setBlock(3, 2, 3, Blocks.STONE);
        double wall = -Recoil.clear(p, new Vec3(0, 0, -2.5)).z;
        h.assertTrue(wall > 0 && wall <= .21, "Wall not respected");
        Casters.end(h, p);
    }

    // Two sentinels bracket the powers in the server's ordered list of running spells.
    private static void sample(GameTestHelper h, int count, boolean beam) {
        int first = beam ? 12 : 16, end = beam ? 22 : 96;
        ServerPlayer[] players = new ServerPlayer[count];
        for (int i = 0; i < count; i++) players[i] = caster(h);
        var p = players[0];
        h.setBlock(3, 3, 6, Blocks.STONE);
        var targets = new net.minecraft.world.entity.Mob[5];
        for (int i = 0; i < 5; i++)
            targets[i] =
                    SpellGameTest.dummy(h, beam ? START.add(0, 0, i + 1) : START.add(i - 2, 0, 3));
        var timer =
                new io.github.virtuouz.slop.magic.api.Cast(
                        p,
                        h.getLevel(),
                        SlopMagic.id("measure"),
                        0,
                        io.github.virtuouz.slop.magic.api.Source.staff(1, 1),
                        new io.github.virtuouz.slop.magic.api.Grown(java.util.Set.of(), 1),
                        p.getEyePosition(),
                        p.getLookAngle(),
                        p.position(),
                        java.util.Optional.empty());
        long[] stamp = new long[1], samples = new long[end - first];
        int start = p.server.getTickCount();
        Spells.start(
                timer,
                () -> {
                    stamp[0] = System.nanoTime();
                    return p.server.getTickCount() - start < end;
                });
        for (var caster : players) h.assertTrue(Casting.skill(caster, beam ? 10 : 11), "No cast");
        Spells.start(
                timer,
                () -> {
                    int age = p.server.getTickCount() - start;
                    if (age >= first && age < end)
                        samples[age - first] = System.nanoTime() - stamp[0];
                    return age < end;
                });
        h.runAfterDelay(
                end + 7,
                () -> {
                    java.util.Arrays.sort(samples);
                    h.assertTrue(samples[0] > 0, "Missing sample");
                    SlopMagic.LOGGER.info(
                            "Staff {} {} median {} ms, mean {} ms",
                            beam ? "beams" : "fields",
                            count,
                            samples[samples.length / 2] / 1e6,
                            java.util.Arrays.stream(samples).average().orElseThrow() / 1e6);
                    for (var mob : targets) mob.discard();
                    for (var caster : players) Casters.remove(caster);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "staff_players")
    public void fieldPlayerProtection(GameTestHelper h) {
        var caster = caster(h);
        var ally = Casters.player(h, START.add(1, 0, 2));
        var down = Casters.player(h, START.add(-1, 0, 2));
        var downId = down.getUUID();
        io.github.virtuouz.slop.core.api.combat.Downed.when(p -> p.getUUID().equals(downId));
        h.setBlock(3, 3, 5, Blocks.STONE);
        var server = caster.server;
        boolean before = server.isPvpAllowed();
        h.assertTrue(Casting.skill(caster, 11), "Field refused");
        h.runAfterDelay(
                15,
                () -> {
                    server.setPvpAllowed(false);
                    for (var p : new ServerPlayer[] {caster, ally, down}) {
                        p.setOnGround(true);
                        p.setDeltaMovement(Vec3.ZERO);
                    }
                });
        h.runAfterDelay(
                21,
                () -> {
                    try {
                        h.assertTrue(caster.getDeltaMovement().z > 0, "Caster excluded");
                        h.assertTrue(
                                ally.getDeltaMovement().horizontalDistance() == 0,
                                "Player pulled with PvP off");
                    } finally {
                        server.setPvpAllowed(before);
                    }
                    server.setPvpAllowed(true);
                });
        h.runAfterDelay(
                26,
                () -> {
                    server.setPvpAllowed(before);
                    h.assertTrue(ally.getDeltaMovement().z > 0, "Player ally excluded");
                    h.assertTrue(
                            down.getDeltaMovement().horizontalDistance() == 0,
                            "Downed player pulled");
                    Casters.end(h, caster, ally, down);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twoContacts(GameTestHelper h) {
        var p = caster(h);
        p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        var a = SpellGameTest.dummy(h, START.add(-.8, 0, 1.4));
        var b = SpellGameTest.dummy(h, START.add(.8, 0, 1.4));
        Vec3 x = a.position(), y = b.position();
        var watcher = new Listener<>(h, START.add(3, 0, 0), SpellShape.View.TYPE);
        h.assertTrue(
                !ServerLivingEntityEvents.ALLOW_DAMAGE
                                .invoker()
                                .allowDamage(p, p.damageSources().mobAttack(a), 2)
                        && !ServerLivingEntityEvents.ALLOW_DAMAGE
                                .invoker()
                                .allowDamage(p, p.damageSources().mobAttack(b), 2),
                "Missed second guard");
        var contacts =
                watcher.told().stream()
                        .map(SpellShape.View::shape)
                        .filter(s -> s.painter().equals(SlopMagic.id("counter")))
                        .toList();
        h.assertTrue(
                contacts.size() == 2
                        && contacts.getFirst().way().x < 0
                        && contacts.getLast().way().x > 0,
                "Merged or reordered contacts");
        var chest = a.getBoundingBox().getCenter().subtract(p.position().add(0, 1, 0)).normalize();
        h.assertTrue(contacts.getFirst().way().distanceTo(chest) < .001, "Missed chest");
        h.assertTrue(
                a.getDeltaMovement().lengthSqr() == 0 && b.getDeltaMovement().lengthSqr() == 0,
                "Early throw");
        h.runAfterDelay(4, () -> h.assertTrue(a.getY() > x.y && b.getY() > y.y, "No lift"));
        h.runAfterDelay(
                15,
                () -> {
                    double first = a.position().subtract(x).horizontalDistance(),
                            second = b.position().subtract(y).horizontalDistance();
                    h.assertTrue(
                            Math.abs(first - 4) < .12 && Math.abs(second - 5) < .12,
                            "Wrong distances " + first + " " + second);
                    h.assertTrue(
                            a.getHealth() == 500 && b.getHealth() == 500,
                            "Reaction damaged attacker");
                    Casters.end(h, p, watcher.player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void lowShieldContact(GameTestHelper h) {
        var p = caster(h);
        p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        var watcher = new Listener<>(h, START.add(3, 0, 0), SpellShape.View.TYPE);
        var mob = h.spawnWithNoFreeWill(EntityType.CHICKEN, START.add(0, 0, 1));
        ServerLivingEntityEvents.ALLOW_DAMAGE
                .invoker()
                .allowDamage(p, p.damageSources().mobAttack(mob), 2);
        var contact =
                watcher.told().stream()
                        .map(SpellShape.View::shape)
                        .filter(s -> s.painter().equals(SlopMagic.id("counter")))
                        .findFirst()
                        .orElseThrow();
        h.assertTrue(
                Math.abs(contact.way().y + Math.sin(Math.toRadians(15))) < .001,
                "Low contact not clamped");
        Casters.end(h, p, watcher.player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void shatterRadius(GameTestHelper h) {
        var p = caster(h);
        p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        var enemy = SpellGameTest.dummy(h, START.add(0, 0, 2));
        var ally = SpellGameTest.dummy(h, START.add(2, 0, 1));
        var far = SpellGameTest.dummy(h, START.add(-2, 0, 5));
        var boss = EntityType.WITHER.create(h.getLevel());
        boss.setPos(p.position().add(-2, 0, 0));
        Vec3 a = enemy.position(), b = ally.position(), c = far.position();
        var board = h.getLevel().getScoreboard();
        var team = board.addPlayerTeam("shield_test");
        board.addPlayerToTeam(p.getScoreboardName(), team);
        board.addPlayerToTeam(ally.getScoreboardName(), team);
        for (int i = 0; i < 3; i++)
            h.assertTrue(
                    !ServerLivingEntityEvents.ALLOW_DAMAGE
                            .invoker()
                            .allowDamage(p, p.damageSources().mobAttack(boss), 2),
                    "Boss blow");
        h.runAfterDelay(
                9,
                () -> {
                    board.removePlayerTeam(team);
                    h.assertTrue(enemy.getZ() > a.z + 3, "Missed nearby bystander");
                    h.assertTrue(
                            ally.distanceToSqr(b) < .01 && far.distanceToSqr(c) < .01,
                            "Ally or distant mob thrown");
                    h.assertTrue(boss.getDeltaMovement().lengthSqr() == 0, "Boss thrown");
                    Casters.end(h, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void bubbleResistance(GameTestHelper h) {
        var p = caster(h);
        p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        var mob = SpellGameTest.dummy(h, START.add(0, 0, 1.5));
        mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE)
                .setBaseValue(.5);
        double from = mob.getZ();
        h.assertTrue(
                !ServerLivingEntityEvents.ALLOW_DAMAGE
                        .invoker()
                        .allowDamage(p, p.damageSources().mobAttack(mob), 2),
                "Missed resistant hit");
        h.runAfterDelay(
                12,
                () -> {
                    h.assertTrue(Math.abs(mob.getZ() - from - 2) < .1, "Ignored resistance");
                    Casters.end(h, p);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void reflectAndStop(GameTestHelper h) {
        var p = caster(h);
        p.getMainHandItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        var attacker = SpellGameTest.dummy(h, START.add(0, 0, 1.6));
        var shooter = SpellGameTest.dummy(h, START.add(2, 0, 3));
        Vec3 start = shooter.position();
        var arrow =
                new Arrow(
                        h.getLevel(),
                        p.getX(),
                        p.getY() + 1,
                        p.getZ() + 1,
                        new ItemStack(Items.ARROW),
                        null);
        arrow.setOwner(shooter);
        arrow.setDeltaMovement(0, 0, -1);
        h.assertTrue(
                Casting.reflect(p, arrow)
                        && arrow.getOwner() == null
                        && arrow.getDeltaMovement().z > 0,
                "Arrow retained owner or direction");
        for (int y = 2; y < 5; y++) h.setBlock(3, y, 4, Blocks.STONE);
        h.assertTrue(
                !ServerLivingEntityEvents.ALLOW_DAMAGE
                        .invoker()
                        .allowDamage(p, p.damageSources().mobAttack(attacker), 2),
                "Second hit");
        h.runAfterDelay(
                13,
                () -> {
                    double gone = attacker.getZ() - p.getZ();
                    h.assertTrue(gone > 2 && gone < 3.5, "Went through wall " + gone);
                    h.assertTrue(shooter.distanceToSqr(start) < .01, "Shooter thrown");
                    Casters.end(h, p);
                });
    }
}
