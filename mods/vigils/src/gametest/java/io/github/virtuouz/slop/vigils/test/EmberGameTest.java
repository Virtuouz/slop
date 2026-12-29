package io.github.virtuouz.slop.vigils.test;

import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.VigilsConfig;
import io.github.virtuouz.slop.vigils.fire.Ember;
import io.github.virtuouz.slop.vigils.fire.EmberItem;
import io.github.virtuouz.slop.vigils.fire.Fire;
import io.github.virtuouz.slop.vigils.fire.Fires;
import io.github.virtuouz.slop.vigils.fire.Known;
import io.github.virtuouz.slop.vigils.fire.Vigil;
import io.github.virtuouz.slop.vigils.fire.Visits;
import io.github.virtuouz.slop.vigils.journey.Journeys;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Embers: taking, giving, using them, and who may use a private fire because of one. */
public final class EmberGameTest implements FabricGameTest {
    private static void hold(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
    }

    /** Uses what they hold on the fire. */
    private static void touch(ServerPlayer player, Fire fire) {
        BlockPos pos = fire.at().pos();
        player.gameMode.useItemOn(
                player,
                player.serverLevel(),
                player.getMainHandItem(),
                InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    /** What they get for a coal. */
    private static ItemStack take(ServerPlayer player, Fire fire) {
        hold(player, new ItemStack(Items.COAL));
        touch(player, fire);
        return player.getMainHandItem().copy();
    }

    private static void breathe(ServerPlayer player, int ticks) {
        player.gameMode.useItem(
                player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        for (int i = 0; i < ticks; i++) {
            player.doTick();
        }
    }

    private static void breathe(ServerPlayer player, ItemStack ember) {
        hold(player, ember.copy());
        breathe(player, EmberItem.BREATH + 2);
    }

    @GameTest(template = Stage.EMPTY)
    public void anEmberTeachesOnce(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        ServerPlayer bob = stage.join(5.5, 5.5);
        ServerPlayer carol = stage.join(5.5, 1.5);
        Fire fire = stage.place(alice, 3, 3);

        hold(bob, new ItemStack(Items.COAL, 2));
        touch(bob, fire);
        helper.assertTrue(
                bob.getMainHandItem().is(Items.COAL) && bob.getMainHandItem().getCount() == 2,
                "Took an ember of a fire he doesn't know");

        hold(alice, new ItemStack(Items.CHARCOAL, 2));
        touch(alice, fire);
        helper.assertTrue(alice.getMainHandItem().getCount() == 1, "It cost no coal, or both");
        int slot = alice.getInventory().findSlotMatchingItem(find(alice));
        ItemStack ember = alice.getInventory().removeItemNoUpdate(slot);
        helper.assertTrue(alice.getInventory().countItem(EmberItem.ITEM) == 0, "More than one");

        hold(bob, ember);
        breathe(bob, EmberItem.BREATH / 2);
        helper.assertTrue(
                !Known.knows(bob, fire.id()) && !bob.getMainHandItem().isEmpty(), "Too early");
        // Handed on in the middle of it.
        ItemStack handed = bob.getMainHandItem();
        hold(bob, ItemStack.EMPTY);
        for (int i = 0; i < EmberItem.BREATH; i++) {
            bob.doTick();
        }
        helper.assertTrue(!Known.knows(bob, fire.id()), "Learned from an ember he gave away");
        hold(carol, handed);
        breathe(carol, EmberItem.BREATH + 2);
        stage.told(carol, "known");
        helper.assertTrue(Known.knows(carol, fire.id()), "Learned nothing");
        helper.assertTrue(carol.getMainHandItem().isEmpty(), "Not used up");

        // One that would teach nothing stays.
        breathe(alice, take(alice, fire));
        stage.told(alice, "ember.known");
        helper.assertTrue(alice.getMainHandItem().is(EmberItem.ITEM), "Used up for nothing");
        stage.close();
        helper.succeed();
    }

    private static ItemStack find(ServerPlayer player) {
        return player.getInventory().items.stream()
                .filter(stack -> stack.is(EmberItem.ITEM))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No ember"));
    }

    @GameTest(template = Stage.EMPTY)
    public void onlyGuestsUseAPrivateFire(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        ServerPlayer guest = stage.join(5.5, 5.5);
        ServerPlayer stranger = stage.join(5.5, 1.5);
        Fire here = stage.place(alice, 3, 3);
        Fire home = stage.far(alice);
        // They learn it while it is public, the stranger by an ember of somebody else.
        Known.teach(guest, here);
        Known.teach(guest, home);
        Known.teach(stranger, here);
        ItemStack passed = take(guest, home);
        helper.assertTrue(passed.is(EmberItem.ITEM), "A public fire gives everybody embers");
        breathe(stranger, passed);
        ItemStack late = take(guest, home);
        helper.assertTrue(Known.knows(stranger, home.id()), "Learned nothing");

        alice.setPos(Vec3.atBottomCenterOf(home.at().pos().offset(1, 0, 1)));
        Visits.change(alice, home.id(), "Home", false);
        home = Fires.of(alice.server).get(home.id());
        helper.assertTrue(!home.open(), "Still public");
        helper.assertTrue(!home.letsIn(stranger) && !home.letsIn(guest), "Knowing it lets one in");
        stage.travel(stranger, here, home);
        stage.told(stranger, "why.private");
        breathe(stranger, late);
        stage.told(stranger, "ember.closed");
        helper.assertTrue(!home.letsIn(stranger), "Somebody else's ember lets one in");

        ItemStack invitation = take(alice, home);
        ItemStack unused = take(alice, home);
        breathe(guest, invitation);
        home = Fires.of(alice.server).get(home.id());
        helper.assertTrue(home.letsIn(guest) && !home.letsIn(stranger), "Not just the guest");
        helper.assertTrue(guest.getMainHandItem().isEmpty(), "Not used up");
        helper.assertTrue(Visits.listFor(alice, home).guests() == 1, "She doesn't see one guest");
        helper.assertTrue(Visits.listFor(guest, home).guests() < 0, "He has a say in it");
        stage.travel(guest, here, home);
        helper.assertTrue(Journeys.isOn(guest), "The guest can't travel there");

        // A guest can't pass it on, or send others away.
        guest.setPos(alice.position());
        Journeys.stop(guest, null);
        ItemStack tried = take(guest, home);
        helper.assertTrue(!tried.is(EmberItem.ITEM), "A guest took an ember");
        stage.told(guest, "ember.only_owner");
        Visits.sendGuestsAway(guest, home.id());
        stage.told(guest, "not_yours");
        // Whoever restarts the server keeps their guests.
        CompoundTag saved =
                Fires.of(alice.server).save(new CompoundTag(), alice.server.registryAccess());
        helper.assertTrue(saved.toString().contains("guests"), "Guests aren't saved");

        Visits.sendGuestsAway(alice, home.id());
        home = Fires.of(alice.server).get(home.id());
        helper.assertTrue(!home.letsIn(guest), "Sent away, and still let in");
        breathe(stranger, unused);
        home = Fires.of(alice.server).get(home.id());
        helper.assertTrue(!home.letsIn(stranger), "An ember from before still invites");
        helper.assertTrue(stranger.getMainHandItem().is(EmberItem.ITEM), "Used up for nothing");
        breathe(guest, take(alice, home));
        home = Fires.of(alice.server).get(home.id());
        helper.assertTrue(home.letsIn(guest), "Can't be invited again");

        // Taken along, it is another fire, with no guests.
        ItemStack old = take(alice, home);
        BlockPos pos = home.at().pos();
        helper.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        Fire moved = stage.place(alice, 5, 3);
        helper.assertTrue(
                moved.guests().all().isEmpty() && !Known.knows(guest, moved.id()),
                "Guests moved along");
        breathe(stranger, old);
        stage.told(stranger, "ember.gone");
        helper.assertTrue(stranger.getMainHandItem().is(EmberItem.ITEM), "Used up without a word");
        stage.close();
        helper.succeed();
    }

    /** With the setting off a private fire is its owner's alone. */
    @GameTest(template = Stage.EMPTY)
    public void withoutInvitationsItOnlyShowsTheWay(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        ServerPlayer bob = stage.join(5.5, 5.5);
        ServerPlayer carol = stage.join(5.5, 1.5);
        Fire fire = stage.place(alice, 3, 3);
        Visits.change(alice, fire.id(), "Home", false);
        breathe(carol, take(alice, fire));
        VigilsConfig before = SlopVigils.CONFIG.get();
        try {
            var embers = before.embers();
            SlopVigils.CONFIG.save(
                    before.with(new VigilsConfig.Embers(embers.minutes(), false, embers.chests())));
            fire = Fires.of(alice.server).get(fire.id());
            helper.assertTrue(!fire.letsIn(carol), "A guest from before is let in");
            breathe(bob, take(alice, fire));
            helper.assertTrue(Known.knows(bob, fire.id()), "Learned nothing");
            stage.told(bob, "ember.learned_private");
            helper.assertTrue(
                    !Fires.of(bob.server).get(fire.id()).letsIn(bob), "It invites nevertheless");
        } finally {
            SlopVigils.CONFIG.save(before);
        }
        stage.close();
        helper.succeed();
    }

    /** As after a crash: the list knows a fire that the world doesn't. */
    @GameTest(template = Stage.EMPTY)
    public void itNeverTeachesAFireThatIsGone(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        ServerPlayer bob = stage.join(5.5, 5.5);
        Fire fire = stage.place(alice, 3, 3);
        ItemStack ember = take(alice, fire);
        // In the middle of the breath.
        hold(bob, ember.copy());
        breathe(bob, EmberItem.BREATH / 2);
        helper.getLevel().removeBlockEntity(fire.at().pos());
        helper.getLevel().setBlockAndUpdate(fire.at().pos(), Blocks.AIR.defaultBlockState());
        helper.assertTrue(Fires.of(bob.server).get(fire.id()) != null, "Struck too early");
        for (int i = 0; i < EmberItem.BREATH; i++) {
            bob.doTick();
        }
        stage.told(bob, "ember.gone");
        helper.assertTrue(!Known.knows(bob, fire.id()), "Taught a fire that is gone");
        helper.assertTrue(bob.getMainHandItem().is(EmberItem.ITEM), "Used up");
        helper.assertTrue(Fires.of(bob.server).get(fire.id()) == null, "Still on the list");
        stage.close();
        helper.succeed();
    }

    @GameTest(template = Stage.EMPTY)
    public void itGoesOutAndIsLitAgain(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        ServerPlayer bob = stage.join(5.5, 5.5);
        Fire fire = stage.place(alice, 3, 3);
        ItemStack stack = take(alice, fire);
        Ember ember = EmberItem.ember(stack);
        long now = helper.getLevel().getGameTime();
        long life = ember.until() - ember.since();
        helper.assertTrue(life == 60 * 1200, "Lasts " + life + " ticks");
        helper.assertTrue(
                ember.glow(now) > 0.99F
                        && Math.abs(ember.glow(now + life / 2) - 0.5F) < 0.01F
                        && !ember.isCold(now + life - 1)
                        && ember.isCold(now + life),
                "Doesn't fade evenly");
        stack.set(
                Ember.TYPE,
                new Ember(
                        ember.fire(),
                        ember.name(),
                        ember.ownerName(),
                        true,
                        ember.round(),
                        now - life,
                        now));
        breathe(bob, stack);
        stage.told(bob, "ember.is_cold");
        helper.assertTrue(!Known.knows(bob, fire.id()), "A cold one teaches");
        hold(alice, bob.getMainHandItem());
        touch(alice, fire);
        ItemStack again = alice.getMainHandItem();
        helper.assertTrue(
                again.getCount() == 1 && !EmberItem.ember(again).isCold(now + life - 1),
                "Isn't lit again");
        stage.close();
        helper.succeed();
    }

    @GameTest(template = Stage.EMPTY, timeoutTicks = 200, batch = "slop_vigils_ember_moon")
    public void noneFromAFireThatIsOut(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerPlayer alice = stage.join(1.5, 1.5);
        Fire fire = stage.place(alice, 3, 3);
        Staged.bloodMoon = true;
        helper.runAfterDelay(
                30,
                () -> {
                    boolean taken = take(alice, fire).is(EmberItem.ITEM);
                    Staged.bloodMoon = false;
                    helper.assertTrue(!taken, "Took an ember from a fire that is out");
                    stage.told(alice, "why.out_here");
                });
        // The next tests want them to burn.
        helper.runAfterDelay(
                60,
                () -> {
                    stage.close();
                    helper.succeed();
                });
    }

    /** Chests lead to fires of the world, never to those of players. */
    @GameTest(template = Stage.EMPTY, timeoutTicks = 200)
    public void chestsKnowDistantFires(GameTestHelper helper) {
        Stage stage = new Stage(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer alice = stage.join(1.5, 1.5);
        BlockPos near = helper.absolutePos(new BlockPos(5, 2, 5));
        BlockPos far = near.offset(20_000, 0, 0);
        level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, true);
        level.setBlockAndUpdate(near, Vigil.BLOCK.defaultBlockState());
        level.setBlockAndUpdate(far, Vigil.BLOCK.defaultBlockState());
        BlockPos home = far.offset(3, 0, 0);
        level.setBlockAndUpdate(home, Vigil.BLOCK.defaultBlockState());
        Vigil.BLOCK.setPlacedBy(
                level, home, level.getBlockState(home), alice, new ItemStack(Vigil.ITEM));
        helper.runAfterDelay(
                60,
                () -> {
                    Fire distant = stage.at(level, far);
                    Fire close = stage.at(level, near);
                    Fire placed = stage.at(level, home);
                    Set<UUID> found = found(level, near, null, "slop_vigils:distant_ember");
                    helper.assertTrue(found.contains(distant.id()), "Not the distant one");
                    helper.assertTrue(
                            !found.contains(close.id()) && !found.contains(placed.id()),
                            "One close by, or a player's");
                    helper.assertTrue(
                            found(level, near, null, "minecraft:chests/simple_dungeon")
                                    .contains(distant.id()),
                            "Not in a dungeon's chest");
                    Known.teach(alice, distant);
                    helper.assertTrue(
                            !found(level, near, alice, "slop_vigils:distant_ember")
                                    .contains(distant.id()),
                            "One the finder knows");
                    level.setBlockAndUpdate(far, Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(home, Blocks.AIR.defaultBlockState());
                    level.setBlockAndUpdate(near, Blocks.AIR.defaultBlockState());
                    level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, false);
                    helper.assertTrue(
                            !found(level, near, null, "slop_vigils:distant_ember")
                                    .contains(distant.id()),
                            "One that is gone");
                    stage.close();
                    helper.succeed();
                });
    }

    /** The fires of all embers in a thousand such chests, always the same thousand. */
    private static Set<UUID> found(ServerLevel level, BlockPos at, ServerPlayer by, String table) {
        LootParams.Builder params =
                new LootParams.Builder(level)
                        .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(at))
                        .withOptionalParameter(LootContextParams.THIS_ENTITY, by);
        var loot =
                level.getServer()
                        .reloadableRegistries()
                        .getLootTable(
                                ResourceKey.create(
                                        Registries.LOOT_TABLE, ResourceLocation.parse(table)));
        Set<UUID> fires = new HashSet<>();
        for (int seed = 1; seed <= 1000; seed++) {
            // The first number of neighboring seeds is nearly the same.
            List<ItemStack> items =
                    loot.getRandomItems(
                            params.create(LootContextParamSets.CHEST), seed * 0x9E3779B97F4A7C15L);
            for (ItemStack item : items) {
                if (item.is(EmberItem.ITEM)) {
                    fires.add(EmberItem.ember(item).fire());
                }
            }
        }
        return fires;
    }
}
