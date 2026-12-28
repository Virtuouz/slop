package io.github.virtuouz.slop.magic.test;

import static io.github.virtuouz.slop.magic.test.Casters.*;
import static io.github.virtuouz.slop.magic.test.SpellGameTest.arrow;
import static io.github.virtuouz.slop.magic.test.SpellGameTest.dummy;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Source;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.cast.Casting;
import io.github.virtuouz.slop.magic.impl.cast.Channel;
import io.github.virtuouz.slop.magic.impl.cast.Cooldowns;
import io.github.virtuouz.slop.magic.impl.cast.Runs;
import io.github.virtuouz.slop.magic.impl.data.MagicData;
import io.github.virtuouz.slop.magic.impl.spell.Wick;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

public final class DamageGameTest implements FabricGameTest {
    private static final String MOUTH = "second_mouth";
    private static final String CANDLE = "corpse_candle";
    private static final String RAIN = "rain_of_teeth";
    private static final String LOOK = "long_look";
    private static final Vec3 START = new Vec3(3.5, 2, 0.5);
    private static final Vec3 NEAR = new Vec3(3.5, 2, 3);
    private static final Vec3 SIDE = new Vec3(5, 2, 4.5);

    private static ServerPlayer setup(GameTestHelper h) {
        floor(h);
        return player(h, START);
    }

    private static void ground(ServerPlayer caster) {
        caster.setXRot((float) Math.toDegrees(Math.atan2(caster.getEyeHeight(), 4)));
    }

    private static void damage(GameTestHelper h, LivingEntity mob, double expected) {
        double lost = mob.getMaxHealth() - mob.getHealth();
        h.assertTrue(
                Math.abs(lost - expected) < 0.02,
                "Expected " + expected + " damage to " + mob.getType() + ", got " + lost);
    }

    private static Wick wick(ServerPlayer caster) {
        return caster.serverLevel()
                .getEntitiesOfClass(Wick.class, caster.getBoundingBox().inflate(6))
                .getFirst();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theBiteTakesOneAndOnlyAKillShortensTheRest(GameTestHelper h) {
        ServerPlayer caster = setup(h);
        Mob first = dummy(h, NEAR);
        Mob second = dummy(h, new Vec3(3.5, 2, 3.9));
        for (double strength : new double[] {.7, 1, 1.25}) {
            Spells.cast(caster, spell(MOUTH), Source.book(strength, 1, BLOW));
            damage(h, first, 3.5 * BLOW * strength);
            damage(h, second, 0);
            h.assertTrue(Spells.rest(caster, spell(MOUTH)) == 280, "Short rest without a kill");
            first.setHealth(first.getMaxHealth());
            Cooldowns.end(caster);
        }
        first.setHealth(20);
        Spells.cast(caster, spell(MOUTH), Source.book(1, 1, BLOW));
        h.assertTrue(
                first.isDeadOrDying() && Spells.rest(caster, spell(MOUTH)) == 60, "No kill bonus");
        damage(h, second, 0);
        end(h, caster);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void outOfReachOrBehindStone(GameTestHelper h) {
        ServerPlayer caster = setup(h);
        Mob far = dummy(h, new Vec3(3.5, 2, 6));
        cast(caster, MOUTH, 1);
        damage(h, far, 0);
        Mob near = dummy(h, NEAR);
        for (int x = 2; x <= 4; x++) h.setBlock(x, 3, 1, Blocks.STONE);
        cast(caster, MOUTH, 1);
        cast(caster, LOOK, 1);
        h.runAfterDelay(
                9,
                () -> {
                    damage(h, near, 0);
                    damage(h, far, 0);
                    end(h, caster);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aFriendCanStrikeFreshWaxOnce(GameTestHelper h) {
        ServerPlayer caster = setup(h);
        ServerPlayer friend = player(h, new Vec3(2, 2, 4.5));
        Mob target = dummy(h, SIDE);
        Mob beyond = dummy(h, new Vec3(.5, 2, 1));
        ground(caster);
        cast(caster, CANDLE, 1);
        Wick wax = wick(caster);
        friend.attack(wax);
        h.assertTrue(
                !wax.hurt(friend.damageSources().playerAttack(friend), 8), "A second hit counted");
        damage(h, target, 0);
        h.runAfterDelay(
                8,
                () -> {
                    damage(h, target, 9);
                    damage(h, beyond, 0);
                    damage(h, friend, 0);
                    h.assertTrue(wax.isRemoved() && Runs.count(caster) == 0, "Wax left behind");
                    end(h, caster, friend);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void aFriendsArrowBurstsWhiteWax(GameTestHelper h) {
        ServerPlayer caster = setup(h);
        ServerPlayer friend = player(h, new Vec3(1, 2, 2));
        Mob target = dummy(h, SIDE);
        ground(caster);
        cast(caster, CANDLE, 1);
        caster.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.runAfterDelay(
                123,
                () -> {
                    damage(h, target, 0);
                    arrow(h, friend, new Vec3(3.5, 2.6, 2), 2);
                });
        h.runAfterDelay(
                132,
                () -> {
                    damage(h, target, 33);
                    h.assertTrue(target.getLastHurtByMob() == caster, "The shooter got the damage");
                    end(h, caster, friend);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aWandShotCanBurstHalfBurnedWax(GameTestHelper h) {
        ServerPlayer caster = setup(h);
        Mob target = dummy(h, SIDE);
        ground(caster);
        cast(caster, CANDLE, 1);
        h.runAfterDelay(
                59,
                () -> {
                    caster.setXRot(14);
                    Casting.attack(caster);
                });
        h.runAfterDelay(
                66,
                () -> {
                    damage(h, target, 21);
                    end(h, caster);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aNailBurstsWaxAndDoesNotStick(GameTestHelper h) {
        floor(h);
        Listener<SpellShape.View> viewer = new Listener<>(h, START, SpellShape.View.TYPE);
        ServerPlayer caster = viewer.player;
        caster.setNoGravity(true);
        arm(caster);
        Mob target = dummy(h, SIDE);
        ground(caster);
        cast(caster, CANDLE, 1);
        Wick wax = wick(caster);
        caster.setXRot(14);
        cast(caster, "long_nail", 1);
        h.runAfterDelay(
                8,
                () -> {
                    // It has burned for a tick or two.
                    float lost = target.getMaxHealth() - target.getHealth();
                    h.assertTrue(
                            wax.isRemoved() && lost >= 9 && lost < 10, "Flew through: " + lost);
                    h.assertTrue(
                            viewer.told().stream()
                                    .filter(view -> view.owner() == caster.getId())
                                    .map(view -> view.shape().painter())
                                    .noneMatch(SlopMagic.id("embedded")::equals),
                            "Sticks where the candle was");
                    end(h, caster);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 260)
    public void aCandleGoesOutWithoutABurst(GameTestHelper h) {
        ServerPlayer caster = setup(h);
        ground(caster);
        Mob target = dummy(h, SIDE);
        cast(caster, CANDLE, 1);
        Wick wax = wick(caster);
        h.runAfterDelay(239, () -> h.assertTrue(!wax.isRemoved(), "Early expiry"));
        h.runAfterDelay(
                243,
                () -> {
                    h.assertTrue(wax.isRemoved(), "Burns forever");
                    damage(h, target, 0);
                    end(h, caster);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, skyAccess = true, timeoutTicks = 150)
    public void rainWarnsAndEachToothChecksTheRoofAndTheCircle(GameTestHelper h) {
        ServerPlayer caster = setup(h);
        ground(caster);
        Mob target = dummy(h, SIDE);
        Mob runner = dummy(h, new Vec3(2, 2, 4));
        Mob sheltered = dummy(h, new Vec3(5.5, 2, 6.5));
        for (int x = 5; x <= 6; x++) for (int z = 6; z <= 7; z++) h.setBlock(x, 5, z, Blocks.GLASS);
        cast(caster, RAIN, 1);
        caster.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.runAfterDelay(7, () -> damage(h, target, 0));
        h.runAfterDelay(
                15,
                () -> {
                    damage(h, runner, 3.5);
                    runner.setPos(caster.position().add(-3, 0, 0));
                });
        h.runAfterDelay(
                134,
                () -> {
                    damage(h, sheltered, 0);
                    damage(h, runner, 3.5);
                    damage(h, target, 42);
                    h.assertTrue(Runs.count(caster) == 0, "Rain never ends");
                    end(h, caster);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, skyAccess = true)
    public void noRainUnderARoof(GameTestHelper h) {
        ServerPlayer caster = setup(h);
        ground(caster);
        for (int x = 3; x <= 4; x++) for (int z = 4; z <= 5; z++) h.setBlock(x, 5, z, Blocks.STONE);
        h.assertTrue(
                !Spells.cast(caster, SlopMagic.id(RAIN), new Source(Source.BOOK, 1, 6, true)),
                "Lost under a roof");
        h.assertTrue(Spells.rest(caster, SlopMagic.id(RAIN)) == 0, "Rests for nothing");
        h.assertTrue(Runs.count(caster) == 0, "Rain through a roof");
        end(h, caster);
    }

    @GameTest(template = EMPTY_STRUCTURE, skyAccess = true)
    public void waterIsNoRoof(GameTestHelper h) {
        ServerPlayer caster = setup(h);
        ground(caster);
        for (int x = 2; x <= 5; x++) for (int z = 3; z <= 6; z++) h.setBlock(x, 2, z, Blocks.WATER);
        h.assertTrue(
                Spells.cast(caster, SlopMagic.id(RAIN), new Source(Source.BOOK, 1, 6, true)),
                "Kept by water");
        h.assertTrue(Runs.count(caster) == 1, "No rain on water");
        end(h, caster);
    }

    @GameTest(template = EMPTY_STRUCTURE, skyAccess = true)
    public void lookReachesTwentyBlocksAndSwitchingBodiesResetsHeat(GameTestHelper h) {
        ServerPlayer caster = setup(h);
        Mob far = dummy(h, NEAR);
        Mob near = dummy(h, SIDE);
        far.setNoGravity(true);
        near.setNoGravity(true);
        // The room is short. Use the open sky for an unobstructed twenty-block ray.
        Vec3 eye = caster.getEyePosition();
        caster.setXRot(-90);
        far.setPos(eye.add(0, 20.1, 0));
        cast(caster, LOOK, 1);
        h.runAfterDelay(
                5,
                () -> {
                    damage(h, far, 0);
                    far.setPos(eye.add(0, 19.9, 0));
                });
        h.runAfterDelay(
                15,
                () -> {
                    damage(h, far, 66 * 3.0 / 136);
                    near.setPos(eye.add(0, 8, 0));
                });
        h.runAfterDelay(
                21,
                () -> {
                    damage(h, far, 66 * 3.0 / 136);
                    damage(h, near, 66.0 / 136);
                    far.discard();
                    near.discard();
                    end(h, caster);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBossShotLightsTheWaxAndKeepsFlying(GameTestHelper h) {
        ServerPlayer caster = setup(h);
        ground(caster);
        Mob boss = enemy(h, EntityType.WARDEN, SIDE);
        cast(caster, CANDLE, 1);
        var shot = arrow(h, boss, new Vec3(3.5, 2.6, 2), 1);
        h.runAfterDelay(
                5,
                () -> {
                    h.assertTrue(
                            !shot.isRemoved()
                                    && shot.position().z > caster.position().z + 5
                                    && shot.getDeltaMovement().z > .8,
                            "Boss shot stopped or turned");
                });
        h.runAfterDelay(
                9,
                () -> {
                    h.assertTrue(boss.getHealth() < boss.getMaxHealth(), "No burst");
                    end(h, caster);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theLastSecondAndAHalfBurnsHardest(GameTestHelper h) {
        ServerPlayer caster = setup(h);
        Mob boss = enemy(h, EntityType.WARDEN, NEAR);
        Vec3 at = boss.position();
        double speed = caster.getAttributeValue(Attributes.MOVEMENT_SPEED);
        cast(caster, LOOK, 1);
        h.assertTrue(
                caster.getAttributeValue(Attributes.MOVEMENT_SPEED) < speed * .41, "No slow walk");
        h.assertTrue(
                !Casting.attack(caster) && !Casting.begin(caster, 7, spell("long_nail")),
                "Cast over the channel");
        h.runAfterDelay(51, () -> damage(h, boss, 66 * 55.0 / 136));
        h.runAfterDelay(
                83,
                () -> {
                    damage(h, boss, 66);
                    h.assertTrue(
                            !Channel.active(caster) && boss.position().distanceTo(at) < .1,
                            "Still slowed or boss moved");
                    end(h, caster);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void oneTickOffResetsHeatAndRollingEndsIt(GameTestHelper h) {
        ServerPlayer caster = setup(h);
        Mob target = dummy(h, NEAR);
        cast(caster, LOOK, 1);
        h.runAfterDelay(20, () -> caster.setYRot(90));
        h.runAfterDelay(21, () -> caster.setYRot(0));
        h.runAfterDelay(
                31,
                () -> CombatSignals.ROLL.invoker().onRoll(caster, caster.position(), Vec3.ZERO));
        h.runAfterDelay(
                50,
                () -> {
                    damage(h, target, 66 * (10 + 2.6) / 136);
                    h.assertTrue(!Channel.active(caster), "Still staring");
                    end(h, caster);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void swappingEitherHandBreaksTheChannel(GameTestHelper h) {
        ServerPlayer caster = setup(h);
        Mob target = dummy(h, NEAR);
        cast(caster, LOOK, 1);
        caster.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagicItems.WAND));
        h.runAfterDelay(
                7,
                () -> {
                    h.assertTrue(!Channel.active(caster), "Switched wands");
                    cast(caster, LOOK, 1);
                    caster.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                });
        h.runAfterDelay(
                15,
                () -> {
                    h.assertTrue(!Channel.active(caster), "Put the book away");
                    damage(h, target, 0);
                    end(h, caster);
                });
    }

    private static Wick startAll(ServerPlayer caster) {
        ground(caster);
        cast(caster, CANDLE, 1);
        cast(caster, RAIN, 1);
        caster.setXRot(0);
        cast(caster, LOOK, 1);
        return wick(caster);
    }

    @GameTest(template = EMPTY_STRUCTURE, skyAccess = true)
    public void deathLogoutAndDimensionEndEvenAnAlreadyStruckCandle(GameTestHelper h) {
        ServerPlayer dead = setup(h);
        ServerPlayer gone = player(h, START.add(-1, 0, 0));
        ServerPlayer away = player(h, START.add(1, 0, 0));
        Mob target = dummy(h, SIDE);
        for (ServerPlayer player : List.of(dead, gone, away)) {
            startAll(player);
            h.assertTrue(Runs.count(player) == 3, "Missing spell");
        }
        var wax = h.getLevel().getEntitiesOfClass(Wick.class, dead.getBoundingBox().inflate(6));
        h.assertTrue(wax.size() == 3, "Missing wax");
        wax.forEach(w -> w.hurt(dead.damageSources().playerAttack(dead), 1));
        dead.kill();
        remove(gone);
        away.teleportTo(away.server.getLevel(Level.NETHER), 0, 100, 0, 0, 0);
        h.runAfterDelay(
                16,
                () -> {
                    for (ServerPlayer player : List.of(dead, gone, away)) {
                        h.assertTrue(
                                Runs.count(player) == 0 && !Channel.active(player),
                                "Spell left behind");
                    }
                    h.assertTrue(wax.stream().allMatch(Entity::isRemoved), "Wick still present");
                    damage(h, target, 0);
                    end(h, dead, away);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void unloadingAndRestartLeaveOnlyTheRest(GameTestHelper h) throws IOException {
        ServerPlayer owner = setup(h);
        Mob target = dummy(h, SIDE);
        ground(owner);
        Spells.cast(owner, spell(CANDLE), Source.book(1, 1, BLOW));
        Wick wax = wick(owner);
        h.assertTrue(!wax.shouldBeSaved() && !wax.save(new CompoundTag()), "Wax persisted");
        wax.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        h.assertTrue(!wax.hurt(owner.damageSources().playerAttack(owner), 1), "Hit unloaded wax");
        owner.setXRot(0);
        Spells.cast(owner, spell(LOOK), Source.book(1, 1, BLOW));
        Path disk = Files.createTempFile("magic-player", ".dat");
        ServerPlayer again;
        try {
            NbtIo.writeCompressed(owner.saveWithoutId(new CompoundTag()), disk);
            remove(owner);
            again = player(h, START);
            again.load(NbtIo.readCompressed(disk, NbtAccounter.unlimitedHeap()));
        } finally {
            Files.deleteIfExists(disk);
        }
        h.assertTrue(!Channel.active(again) && Runs.count(again) == 0, "A saved channel");
        h.assertTrue(
                Spells.rest(again, spell(CANDLE)) == 360 && Spells.rest(again, spell(LOOK)) == 600,
                "Lost cooldowns");
        h.runAfterDelay(
                6,
                () -> {
                    damage(h, target, 0);
                    end(h, again);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void villagersPetsAndPlayersWithPvpOffAreSafe(GameTestHelper h) {
        ServerPlayer owner = setup(h);
        ServerPlayer other = player(h, NEAR);
        var pet = h.spawnWithNoFreeWill(EntityType.WOLF, NEAR.add(0, 0, -1));
        pet.tame(owner);
        var villager = enemy(h, EntityType.VILLAGER, NEAR.add(0, 0, .6));
        var server = owner.server;
        boolean pvp = server.isPvpAllowed();
        try {
            server.setPvpAllowed(false);
            cast(owner, MOUTH, 1);
            other.setPos(other.position().add(2, 0, 0));
            cast(owner, MOUTH, 1);
            owner.setXRot(27);
            cast(owner, MOUTH, 1);
            damage(h, pet, 0);
            damage(h, villager, 0);
            damage(h, other, 0);
        } finally {
            server.setPvpAllowed(pvp);
        }
        end(h, owner, other);
    }

    @GameTest(template = EMPTY_STRUCTURE, skyAccess = true, timeoutTicks = 160)
    public void friendsPetsAndVillagersStandInsideBothCirclesAndInTheBeam(GameTestHelper h) {
        ServerPlayer owner = setup(h);
        ServerPlayer friend = player(h, NEAR);
        var pet = h.spawnWithNoFreeWill(EntityType.WOLF, NEAR.add(-1, 0, 1));
        pet.tame(owner);
        Mob villager = enemy(h, EntityType.VILLAGER, NEAR.add(1, 0, 1));
        Mob enemy = dummy(h, SIDE);
        h.runAfterDelay(
                65,
                () -> {
                    ground(owner);
                    cast(owner, CANDLE, 1);
                    cast(owner, RAIN, 1);
                    friend.attack(wick(owner));
                    owner.setXRot(0);
                    cast(owner, LOOK, 1);
                });
        h.runAfterDelay(81, () -> owner.lookAt(Anchor.EYES, pet.getEyePosition()));
        h.runAfterDelay(94, () -> owner.lookAt(Anchor.EYES, villager.getEyePosition()));
        h.runAfterDelay(
                101,
                () -> {
                    damage(h, friend, 0);
                    damage(h, pet, 0);
                    damage(h, villager, 0);
                    damage(h, enemy, 9 + 3 * 3.5);
                    end(h, owner, friend);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyEnemiesWithPvpOnTakeTheBite(GameTestHelper h) {
        ServerPlayer caster = setup(h);
        ServerPlayer other = player(h, NEAR);
        // Wait out the protection the game gives new players.
        h.runAfterDelay(
                65,
                () -> {
                    var server = caster.server;
                    boolean before = server.isPvpAllowed();
                    try {
                        server.setPvpAllowed(true);
                        cast(caster, MOUTH, .5);
                        damage(h, other, 0);
                        caster.hurt(other.damageSources().playerAttack(other), 1);
                        server.setPvpAllowed(false);
                        cast(caster, MOUTH, .5);
                        damage(h, other, 0);
                        server.setPvpAllowed(true);
                        cast(caster, MOUTH, .5);
                        damage(h, other, 10.5);
                    } finally {
                        server.setPvpAllowed(before);
                    }
                    end(h, caster, other);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void forgedAndQueuedTracesDoNotCrossWorlds(GameTestHelper h) {
        ServerPlayer owner = setup(h);
        var trace =
                MagicData.spell(owner.registryAccess(), spell(LOOK))
                        .orElseThrow()
                        .sigil()
                        .course()
                        .traced(700);
        Casting.trace(owner, 1, trace);
        h.assertTrue(Casting.waiting(owner).isEmpty(), "Unrequested spell");
        owner.getOffhandItem().set(MagicItems.PAGES, List.of(spell(LOOK)));
        h.assertTrue(
                !Casting.begin(owner, 1, spell("long_nail"))
                        && Casting.begin(owner, 1, spell(LOOK)),
                "Wrong page");
        Casting.trace(owner, 2, trace);
        h.assertTrue(!Casting.attack(owner), "Wrong trace number");
        Casting.trace(owner, 1, trace);
        Casting.attack(owner);
        h.assertTrue(!Channel.active(owner), "Ignored drawing time");
        owner.teleportTo(owner.server.getLevel(Level.NETHER), 0, 100, 0, 0, 0);
        h.assertTrue(!Casting.attack(owner), "Released in another dimension");
        h.runAfterDelay(
                18,
                () -> {
                    h.assertTrue(
                            !Channel.active(owner) && Casting.waiting(owner).isEmpty(),
                            "Queued cross-world cast");
                    end(h, owner);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void allFourBooksTurnUpInLoot(GameTestHelper h) {
        var level = h.getLevel();
        var params =
                new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                        .create(LootContextParamSets.CHEST);
        var table =
                level.getServer()
                        .reloadableRegistries()
                        .getLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
        Set<String> found = new HashSet<>();
        for (int seed = 1; seed <= 250; seed++) {
            for (var stack : table.getRandomItems(params, seed)) {
                if (stack.is(MagicItems.SPELL_BOOK)) {
                    var pages = stack.get(MagicItems.PAGES);
                    h.assertTrue(pages.size() == 1, "A whole book");
                    found.add(pages.getFirst().getPath());
                }
            }
        }
        h.assertTrue(found.equals(Set.of(MOUTH, CANDLE, RAIN, LOOK)), found.toString());
        h.succeed();
    }
}
